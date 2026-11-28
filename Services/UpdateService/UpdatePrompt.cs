using System.Text.Json;
using Nelian.Api.NelianAPI;
using Nelian.Helper;
using Nelian.Platform;
using Nelian.Services.LogService;
using Nelian.Services.UI.LanguageService;

namespace Nelian.Services.UpdateService
{
    /// <summary>
    /// Splash-time update check: launcher, Nelian Client 1.8.9 and 1.21 together. When anything is new the
    /// shell's sheet grows out of the splash logo and asks once:
    /// <code>
    /// Launcher Update - version 8.1.21
    /// Nelian Client 4.7.10 update for Minecraft 1.8.9
    /// Nelian Client 4.7.7 update for Minecraft 1.21
    /// Do you want to install now?
    /// </code>
    /// Client versions come from the changelog (channels "client" and "client-1.21"); the launcher version
    /// from the server's manifest. A client that is not installed yet is not an update (Play downloads it).
    /// <c>NELIAN_UPDATE_PROMPT=1</c> shows the question without updates, for testing (installing does nothing then).
    /// </summary>
    internal static class UpdatePrompt
    {
        public sealed record Found(bool Launcher, bool Client189, bool Client121, bool Test = false)
        {
            public bool Any => Launcher || Client189 || Client121 || Test;
        }

        private static long _seq;

        public static async Task<Found> CheckAsync()
        {
            bool test = Environment.GetEnvironmentVariable("NELIAN_UPDATE_PROMPT") == "1";
            if (BuildInfo.isbeta == true && !test)
                return new Found(false, false, false);

            var launcher = UpdateManager.CheckLauncherUpdateAsync();
            var c189 = UpdateManager.CheckClientUpdateAsync();
            var c121 = Nelian121.HasUpdateAsync();
            try { await Task.WhenAll(launcher, c189, c121).ConfigureAwait(false); } catch { }

            bool Ok(Task<bool> t) => t.IsCompletedSuccessfully && t.Result;
            return new Found(Ok(launcher), Ok(c189), Ok(c121), test);
        }

        /// <summary>Shows the question; true = install now.</summary>
        public static async Task<bool> AskAsync(Found f)
        {
            var lines = new List<string>();
            string? lv = null, v189 = null, v121 = null;
            try
            {
                string lang = LanguageManager.CurrentLanguage;
                var tasks = new List<Task>();
                Task<string?>? tl = f.Launcher || f.Test ? UpdateManager.GetRemoteLauncherVersionAsync() : null;
                Task<string?>? t1 = f.Client189 || f.Test ? LatestAsync(lang, "client") : null;
                Task<string?>? t2 = f.Client121 || f.Test ? LatestAsync(lang, "client-1.21") : null;
                var all = new Task?[] { tl, t1, t2 }.Where(t => t != null).Cast<Task>();
                await Task.WhenAny(Task.WhenAll(all), Task.Delay(6000)).ConfigureAwait(false);
                lv = tl is { IsCompletedSuccessfully: true } ? tl.Result : null;
                v189 = t1 is { IsCompletedSuccessfully: true } ? t1.Result : null;
                v121 = t2 is { IsCompletedSuccessfully: true } ? t2.Result : null;
            }
            catch { }

            if (f.Launcher || f.Test)
                lines.Add(string.IsNullOrWhiteSpace(lv) ? T("Update.LauncherNoVer") : LanguageManager.GetFormatted("Update.Launcher", lv));
            if (f.Client189 || f.Test)
                lines.Add(Client(v189, "1.8.9"));
            if (f.Client121 || f.Test)
                lines.Add(Client(v121, "1.21"));

            long id = Interlocked.Increment(ref _seq);
            var tcs = new TaskCompletionSource<bool>(TaskCreationOptions.RunContinuationsAsynchronously);
            void On(string type, JsonElement r)
            {
                if (type == "qs" && r.TryGetProperty("a", out var a) && a.GetString() == "answer"
                    && r.TryGetProperty("id", out var i) && i.TryGetInt64(out long n) && n == id)
                    tcs.TrySetResult(r.TryGetProperty("v", out var v) && v.ValueKind == JsonValueKind.True);
            }

            AppHost.ShellEvent += On;
            AppHost.Closed += Cancel;
            void Cancel() => tcs.TrySetResult(false);
            try
            {
                AppHost.Post(new
                {
                    t = "qs_ask",
                    id,
                    title = T("Update.Title"),
                    sub = T("Update.Sub"),
                    lines,
                    q = T("Update.Question"),
                    yes = T("Update.Install"),
                    no = T("Update.Later")
                });
                bool yes = await tcs.Task.ConfigureAwait(false);
                Logger.LogInfo($"Update prompt: {string.Join(" | ", lines)} -> {(yes ? "install" : "later")}");
                return yes;
            }
            finally
            {
                AppHost.ShellEvent -= On;
                AppHost.Closed -= Cancel;
            }
        }

        /// <summary>Downloads the client updates, then hands over to Nelian Setup for the launcher (which restarts it).
        /// Returns false when the launcher is being replaced and the splash must stop.</summary>
        public static async Task<bool> InstallAsync(Found f, Action<string> status)
        {
            if (f.Client189)
            {
                status(LanguageManager.GetFormatted("Update.Downloading", "Nelian Client 1.8.9"));
                await UpdateManager.ApplyClientUpdateAsync().ConfigureAwait(false);
            }

            if (f.Client121)
            {
                status(LanguageManager.GetFormatted("Update.Downloading", "Nelian Client 1.21"));
                try
                {
                    await Nelian121.EnsureClientAsync(new Progress<string>(status)).ConfigureAwait(false);
                }
                catch (Exception ex)
                {
                    Logger.LogError($"1.21 update failed: {ex.Message}");
                }
            }

            if (f.Launcher)
            {
                status(T("Splash.InstallingUpdates"));
                Ui.Post(UpdateManager.ApplyLauncherUpdate);
                return false;
            }
            return true;
        }

        private static string Client(string? version, string mc) =>
            string.IsNullOrWhiteSpace(version)
                ? LanguageManager.GetFormatted("Update.ClientNoVer", mc)
                : LanguageManager.GetFormatted("Update.Client", version, mc);

        private static async Task<string?> LatestAsync(string lang, string channel)
        {
            var (entries, _) = await UpdateManager.GetChangelogEntriesAsync(lang, channel, 1).ConfigureAwait(false);
            return entries.Count > 0 ? entries[0].version : null;
        }

        private static string T(string key) => LanguageManager.Get(key);
    }
}

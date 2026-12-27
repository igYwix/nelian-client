using System.Text.Json;
using Nelian.Api.NelianAPI;
using Nelian.Helper;
using Nelian.Platform;
using Nelian.Services.LogService;
using Nelian.Services.UI.LanguageService;

namespace Nelian.Services.UpdateService
{
    // I hate this class so much
    /// <summary>
    /// Splash-time update check: launcher, Nelian Client 1.8.9 and 1.21 together. When anything is new the
    /// shell's sheet grows out of the splash logo and asks once:
    /// <code>
    /// Launcher Update - version 8.1.21
    /// Nelian Client 4.7.10 update for Minecraft 1.8.9
    /// Nelian Client 4.7.7 update for Minecraft 1.21
    /// Install the selected updates now?
    /// </code>
    /// Every line has a checkbox, all checked at first; only the checked updates are installed. The arrow next to a
    /// line shows that version's changelog (in the launcher's language) inside the same panel.
    /// Client versions come from the changelog (channels "client" and "client-1.21"); the launcher version
    /// from the server's manifest. A client that is not installed yet is not an update (Play downloads it).
    /// "force-update" in the manifest makes the launcher update a condition: its line can't be unchecked and the other
    /// button closes the launcher. "min-supported" only adds a warning.
    /// <c>NELIAN_UPDATE_PROMPT=1</c> shows the question without updates, for testing (installing does nothing then).
    /// </summary>
    internal static class UpdatePrompt
    {
        public sealed record Found(bool Launcher, bool Client189, bool Client121, bool Test = false, UpdateManager.Policy? Policy = null)
        {
            /// <summary>The launcher can't be used without its update.</summary>
            public bool Force => Launcher && Policy is { Force: true };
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
            var policy = Ok(launcher) ? await UpdateManager.GetPolicyAsync().ConfigureAwait(false) : null;
            return new Found(Ok(launcher), Ok(c189), Ok(c121), test, policy);
        }

        /// <summary>Shows the question; the updates the user left checked, or null for "Later" (or nothing checked).
        /// With <see cref="Found.Force"/> null means "Exit": the caller has to close the launcher.</summary>
        public static async Task<Found?> AskAsync(Found f)
        {
            var lines = new List<object>();
            var log = new List<string>();
            // notes: changelog entries in the launcher's language, newest first (the row's arrow shows them)
            void Line(string k, string text, IEnumerable<Changelog.Entry?> notes)
            {
                var n = notes.Where(e => e != null).Select(e => new { e!.version, e.date, e.sections }).ToList();
                lines.Add(new { k, text, notes = n });
                log.Add(text);
            }
            string? lv = null, cur = null;
            Changelog.Entry? n189 = null, n121 = null;
            List<Changelog.Entry> nl = new();
            try
            {
                string lang = LanguageManager.CurrentLanguage;
                Task<string?>? tl = f.Launcher || f.Test ? UpdateManager.GetRemoteLauncherVersionAsync() : null;
                Task<List<Changelog.Entry>>? tn = f.Launcher || f.Test ? EntriesAsync(lang, "launcher", 20) : null;
                Task<string?>? tc = f.Launcher || f.Test ? UpdateManager.GetLocalLauncherVersionAsync() : null;
                Task<Changelog.Entry?>? t1 = f.Client189 || f.Test ? LatestAsync(lang, "client") : null;
                Task<Changelog.Entry?>? t2 = f.Client121 || f.Test ? LatestAsync(lang, "client-1.21") : null;
                var all = new Task?[] { tl, tn, tc, t1, t2 }.Where(t => t != null).Cast<Task>();
                await Task.WhenAny(Task.WhenAll(all), Task.Delay(6000)).ConfigureAwait(false);
                lv = tl is { IsCompletedSuccessfully: true } ? tl.Result : null;
                nl = tn is { IsCompletedSuccessfully: true } ? tn.Result : new();
                cur = tc is { IsCompletedSuccessfully: true } ? tc.Result : null;
                n189 = t1 is { IsCompletedSuccessfully: true } ? t1.Result : null;
                n121 = t2 is { IsCompletedSuccessfully: true } ? t2.Result : null;
            }
            catch { }

            // launcher: everything since the installed version (it may have skipped some), else the newest entry
            var launcherNotes = nl.Where(e => Newer(e.version, cur)).Take(5).ToList();
            if (launcherNotes.Count == 0 && nl.Count > 0)
                launcherNotes.Add(nl[0]);

            if (f.Launcher || f.Test)
                Line("launcher", string.IsNullOrWhiteSpace(lv) ? T("Update.LauncherNoVer") : LanguageManager.GetFormatted("Update.Launcher", lv), launcherNotes);
            if (f.Client189 || f.Test)
                Line("c189", Client(n189?.version, "1.8.9"), new[] { n189 });
            if (f.Client121 || f.Test)
                Line("c121", Client(n121?.version, "1.21.11"), new[] { n121 });

            long id = Interlocked.Increment(ref _seq);
            // null = later; otherwise the keys of the checked lines
            var tcs = new TaskCompletionSource<HashSet<string>?>(TaskCreationOptions.RunContinuationsAsynchronously);
            void On(string type, JsonElement r)
            {
                if (type != "qs" || !r.TryGetProperty("a", out var a) || a.GetString() != "answer"
                    || !r.TryGetProperty("id", out var i) || !i.TryGetInt64(out long n) || n != id)
                    return;
                if (!r.TryGetProperty("v", out var v) || v.ValueKind != JsonValueKind.True)
                {
                    tcs.TrySetResult(null);
                    return;
                }
                var sel = new HashSet<string>();
                if (r.TryGetProperty("sel", out var arr) && arr.ValueKind == JsonValueKind.Array)
                    foreach (var e in arr.EnumerateArray())
                        if (e.GetString() is string k) sel.Add(k);
                tcs.TrySetResult(sel);
            }

            AppHost.ShellEvent += On;
            AppHost.Closed += Cancel;
            void Cancel() => tcs.TrySetResult(null);
            try
            {
                AppHost.Post(new
                {
                    t = "qs_ask",
                    id,
                    title = T(f.Force ? "Update.ForceTitle" : "Update.Title"),
                    sub = T(f.Force ? "Update.ForceSub" : "Update.Sub"),
                    lines,
                    force = f.Force,
                    warn = !f.Force && f.Policy?.MinSupported is { } min ? LanguageManager.GetFormatted("Update.OldWarning", f.Policy.Current, min) : null,
                    q = T(f.Force ? "Update.ForceQuestion" : "Update.Question"),
                    yes = T(f.Force ? "Update.Download" : "Update.Install"),
                    no = T(f.Force ? "Update.Exit" : "Update.Later"),
                    notes = T("Update.WhatsNew"),
                    back = T("Tutorial.Back")
                });
                var sel = await tcs.Task.ConfigureAwait(false);
                // The test prompt (NELIAN_UPDATE_PROMPT=1) never installs anything.
                var chosen = sel == null ? null : new Found(
                    f.Force || f.Launcher && sel.Contains("launcher"),
                    f.Client189 && sel.Contains("c189"),
                    f.Client121 && sel.Contains("c121"));
                Logger.LogInfo($"Update prompt: {string.Join(" | ", log)} -> "
                    + (f.Force ? "(forced) " : "") + (sel == null ? f.Force ? "exit" : "later" : sel.Count == 0 ? "nothing selected" : "install " + string.Join(", ", sel)));
                return chosen is { Any: true } ? chosen : null;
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
                status(LanguageManager.GetFormatted("Update.Downloading", "Nelian Client 1.21.11"));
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

        /// <summary>The newest changelog entry of a channel ("launcher", "client", "client-1.21") in that language.</summary>
        private static async Task<Changelog.Entry?> LatestAsync(string lang, string channel)
        {
            var entries = await EntriesAsync(lang, channel, 1).ConfigureAwait(false);
            return entries.Count > 0 ? entries[0] : null;
        }

        private static async Task<List<Changelog.Entry>> EntriesAsync(string lang, string channel, int max)
        {
            var (entries, _) = await UpdateManager.GetChangelogEntriesAsync(lang, channel, max).ConfigureAwait(false);
            return entries;
        }

        /// <summary>True when <paramref name="v"/> is newer than <paramref name="than"/> (unknown "than" = false).</summary>
        private static bool Newer(string v, string? than) =>
            Version.TryParse(v?.Trim().TrimStart('v'), out var a) && Version.TryParse(than?.Trim().TrimStart('v'), out var b) && a > b;

        private static string T(string key) => LanguageManager.Get(key);
    }
}

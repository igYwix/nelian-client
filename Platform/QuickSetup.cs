using System.Globalization;
using System.Text.Json;
using Nelian.Helper;
using Nelian.Services;
using Nelian.Services.LogService;
using Nelian.Services.UI.Backend;
using Nelian.Services.UI.LanguageService;

namespace Nelian.Platform
{
    /// <summary>
    /// First launch after a fresh install: a short setup in the shell's sheet, which grows out of the splash
    /// logo (language, Nelian version, memory, wallpaper + theme, Discord status, launch behavior).
    /// Runs while the splash keeps installing Java underneath. An existing install (the launcher settings file
    /// is already there) never sees it. <c>NELIAN_SETUP=1</c> forces it for testing.
    /// </summary>
    internal static class QuickSetup
    {
        private static string Marker => Path.Combine(Os.NelianData, "setup.done");
        private static readonly TaskCompletionSource Done = new(TaskCreationOptions.RunContinuationsAsynchronously);
        private static bool _running;

        /// <summary>The setup still has to be shown on this launch.</summary>
        public static bool Pending { get; private set; }

        /// <summary>Completes once the setup is finished (immediately when there is none).</summary>
        public static Task Completed => Done.Task;

        private static readonly string[] Keys =
        {
            "Setup.WelcomeTitle", "Setup.WelcomeText", "Setup.Language", "Setup.VersionTitle", "Setup.VersionText", "Setup.Version",
            "Setup.Ver189", "Setup.Ver121", "Setup.MemoryTitle", "Setup.MemoryText", "Setup.MemoryFor", "Setup.MemoryHint",
            "Setup.Recommended", "Setup.LookTitle", "Setup.LookText", "Setup.Wallpaper", "Setup.Default", "Setup.AddWallpaper",
            "Setup.Theme", "Setup.ThemeDefault", "Setup.ThemeOled", "Setup.ThemeGraphite", "Setup.PrefsTitle", "Setup.PrefsText",
            "Setup.RpcTitle", "Setup.RpcText", "Setup.Behavior", "Setup.KeepOpen", "Setup.Minimize", "Setup.Close",
            "Setup.DoneTitle", "Setup.DoneText", "Setup.Back", "Setup.Continue", "Setup.Start"
        };

        /// <summary>Call once at startup, before anything writes the settings file.</summary>
        public static void Detect()
        {
            try
            {
                if (Environment.GetEnvironmentVariable("NELIAN_SETUP") == "1")
                {
                    Pending = true;
                    return;
                }

                if (!File.Exists(Marker))
                {
                    if (!File.Exists(SettingsHelper.ConfigPath))
                    {
                        Pending = true;
                        return;
                    }
                    Mark(); // installed before quick setup existed
                }
            }
            catch (Exception ex)
            {
                Logger.LogWarning($"Quick setup detection failed: {ex.Message}");
            }

            Done.TrySetResult();
        }

        private static void Mark()
        {
            try
            {
                Directory.CreateDirectory(Os.NelianData);
                File.WriteAllText(Marker, DateTime.UtcNow.ToString("o"));
            }
            catch (Exception ex) { Logger.LogWarning($"Quick setup marker: {ex.Message}"); }
        }

        /// <summary>Opens the setup in the shell; the task completes when the user finishes it.</summary>
        public static Task RunAsync()
        {
            if (!Pending || _running)
                return Done.Task;

            _running = true;
            AppHost.ShellEvent += OnEvent;

            var (total, max, rec) = MemoryAdvice();
            string lang = File.Exists(SettingsHelper.ConfigPath)
                ? LanguageManager.CurrentLanguage
                : CultureInfo.CurrentUICulture.TwoLetterISOLanguageName == "tr" ? "tr" : "en";
            var cur = SettingsHelper.Load();

            AppHost.Post(new
            {
                t = "qs_setup",
                strings = new { en = Strings("en"), tr = Strings("tr") },
                totalMb = total,
                maxMb = max,
                recMb = rec,
                wp = WallpaperService.Snapshot(),
                state = new
                {
                    lang,
                    ver = cur.NelianVersion,
                    mem = File.Exists(SettingsHelper.ConfigPath) ? Math.Min(cur.Memory, max) : rec,
                    wp = "",
                    theme = cur.Theme,
                    rpc = cur.DiscordRpc,
                    lb = cur.LaunchBehavior.ToString()
                }
            });
            return Done.Task;
        }

        private static Dictionary<string, string> Strings(string lang) =>
            Keys.ToDictionary(k => k, k => LanguageManager.GetIn(k, lang));

        /// <summary>Total RAM, the most worth giving the game, and the suggested amount (MB).
        /// Shared by quick setup and the Memory setting.</summary>
        public static (int TotalMb, int MaxMb, int RecMb) MemoryAdvice()
        {
            int total = TotalMemoryMb();
            int max = Math.Clamp((total - 1024) / 512 * 512, 1024, 16384);
            int rec = Math.Min(max, total <= 4096 ? 2048 : total <= 8192 ? 3072 : total <= 16384 ? 4096 : 6144);
            return (total, max, rec);
        }

        private static int TotalMemoryMb()
        {
            try
            {
                long b = GC.GetGCMemoryInfo().TotalAvailableMemoryBytes;
                if (b > 0)
                    return (int)Math.Min(int.MaxValue, b / (1024 * 1024));
            }
            catch { }
            return 8192;
        }

        private static void OnEvent(string type, JsonElement r)
        {
            if (type != "qs")
                return;

            switch (Str(r, "a"))
            {
                case "lang":
                    // the splash status underneath follows right away
                    if (Str(r, "v") is string l && (l == "tr" || l == "en"))
                        LanguageManager.SetLanguage(l);
                    break;

                case "wp_add":
                    _ = Task.Run(AddWallpaper);
                    break;

                case "done":
                    if (r.TryGetProperty("v", out var v) && v.ValueKind == JsonValueKind.Object)
                        Finish(v);
                    break;
            }
        }

        private static void AddWallpaper()
        {
            try
            {
                string[] files;
                using (var dlg = new OpenFileDialog
                {
                    Title = LanguageManager.Get("Main.WpChoose"),
                    Filter = LanguageManager.Get("Main.WpFilter") + "|*.png;*.webp;*.jpg;*.jpeg;*.mp4",
                    Multiselect = true,
                    CheckFileExists = true
                })
                {
                    if (dlg.ShowDialog() != DialogResult.OK)
                        return;
                    files = dlg.FileNames;
                }

                var (last, _) = WallpaperService.Import(files);
                AppHost.Post(new { t = "qs_wp", wp = WallpaperService.Snapshot(), select = last });
            }
            catch (Exception ex)
            {
                Logger.LogError($"Quick setup wallpaper: {ex.Message}");
            }
        }

        private static void Finish(JsonElement v)
        {
            try
            {
                var s = SettingsHelper.Load();
                string lang = Str(v, "lang") == "tr" ? "tr" : "en";
                s.Language = lang;
                s.VersionType = "Nelian";
                s.VanillaMode = false;
                s.NelianVersion = Str(v, "ver") == "1.21" ? "1.21" : "1.8.9";
                if (v.TryGetProperty("mem", out var m) && m.TryGetInt32(out int mem))
                    s.Memory = Math.Clamp(mem, 1024, 16384);
                s.Theme = SettingsHelper.NormalizeTheme(Str(v, "theme"));
                if (v.TryGetProperty("rpc", out var rpc) && (rpc.ValueKind == JsonValueKind.True || rpc.ValueKind == JsonValueKind.False))
                    s.DiscordRpc = rpc.GetBoolean();
                if (Enum.TryParse<LaunchBehavior>(Str(v, "lb"), true, out var lb))
                    s.LaunchBehavior = lb;

                LanguageManager.SetLanguage(lang);
                SettingsHelper.Save(s);
                WallpaperService.Select(Str(v, "wp"));
                try { DiscordPresence.Refresh(); } catch { }

                Logger.LogInfo($"Quick setup: {lang}, Nelian {s.NelianVersion}, {s.Memory} MB, theme {s.Theme}, RPC {s.DiscordRpc}, {s.LaunchBehavior}");
            }
            catch (Exception ex)
            {
                Logger.LogError($"Quick setup save failed: {ex.Message}");
            }

            Mark();
            Pending = false;
            _running = false;
            AppHost.ShellEvent -= OnEvent;
            Done.TrySetResult();
        }

        private static string? Str(JsonElement r, string n) =>
            r.TryGetProperty(n, out var x) && x.ValueKind == JsonValueKind.String ? x.GetString() : null;
    }
}

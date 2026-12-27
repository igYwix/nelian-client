using System.Globalization;
using System.Text.Json;
using Nelian.Helper;
using Nelian.Pages;
using Nelian.Services;
using Nelian.Services.LogService;
using Nelian.Services.UI.Backend;
using Nelian.Services.UI.LanguageService;

namespace Nelian.Platform
{
    /// <summary>
    /// First launch after a fresh install: a short setup in a panel (Pages/SetupPanel) that grows out of the splash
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

        /// <summary>Shows the setup on the splash; the task completes when the user finishes it.</summary>
        public static Task RunAsync()
        {
            if (!Pending || _running)
                return Done.Task;

            _running = true;
            _ = ShowAsync();
            return Done.Task;
        }

        private static async Task ShowAsync()
        {
            var (total, max, rec) = MemoryAdvice();
            bool existing = File.Exists(SettingsHelper.ConfigPath);
            string lang = existing ? LanguageManager.CurrentLanguage
                : CultureInfo.CurrentUICulture.TwoLetterISOLanguageName == "tr" ? "tr" : "en";
            var cur = SettingsHelper.Load();
            var start = new SetupChoices(lang, cur.NelianVersion, existing ? Math.Min(cur.Memory, max) : rec, "", cur.Theme, cur.DiscordRpc, cur.LaunchBehavior);

            var chosen = await SplashScreen.AskAsync<SetupPanel, SetupChoices?>(() =>
            {
                UseLanguage(lang);
                return new("setupPanel");
            }, p =>
            {
                p.LanguagePicked += l => { UseLanguage(l); p.RefreshTexts(); };
                p.ColorChanged += SplashScreen.SetPanelColor;
                p.BackgroundChanged += SplashScreen.SetBackground;
                p.AddWallpaperRequested += () => _ = Task.Run(() => AddWallpaper(p));
                p.Show(start, total, max, rec);
                FillWallpapers(p, null);
            }, none: null);

            // the launcher was closed in the middle: the setup comes back on the next launch
            if (chosen != null)
                Finish(chosen);
            else if (AppHost.ShellReady)
                Done.TrySetResult();   // the panel couldn't be shown: start without it
        }

        /// <summary>The splash status underneath follows right away.</summary>
        private static void UseLanguage(string lang)
        {
            LanguageManager.SetLanguage(lang);
            FormView.UseLauncherStrings();
        }

        private static void FillWallpapers(SetupPanel panel, string? select)
        {
            var items = JsonSerializer.SerializeToElement(WallpaperService.Snapshot()).GetProperty("items").EnumerateArray()
                .Select(i => (Name: i.GetProperty("name").GetString()!, Url: i.GetProperty("url").GetString()!, Video: i.GetProperty("video").GetBoolean(), V: i.GetProperty("v").GetString()!)).ToList();
            panel.SetWallpapers(items.Select(i => (i.Name, i.Video ? null : (string?)i.Url)).Prepend(("", Nelian.Services.UI.HTML.UiBase.BgUrl)), select);
            foreach (var i in items.Where(i => i.Video))
                _ = LoadFrame(panel, i.Name, i.Url, i.V);
        }

        /// <summary>A video's still picture, for its tile and the background.</summary>
        private static async Task LoadFrame(SetupPanel panel, string name, string url, string v)
        {
            if (await SplashScreen.WallpaperInfoAsync(name, url, true, v) is not { } json)
                return;
            using var doc = JsonDocument.Parse(json);
            if (doc.RootElement.GetProperty("t").GetString() is { Length: > 0 } picture)
                Ui.Post(() => panel.SetPicture(name, picture));
        }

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

        private static void AddWallpaper(SetupPanel panel)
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
                Ui.Post(() => FillWallpapers(panel, last));
            }
            catch (Exception ex)
            {
                Logger.LogError($"Quick setup wallpaper: {ex.Message}");
            }
        }

        private static void Finish(SetupChoices v)
        {
            try
            {
                var s = SettingsHelper.Load();
                string lang = v.Language == "tr" ? "tr" : "en";
                s.Language = lang;
                s.VersionType = "Nelian";
                s.VanillaMode = false;
                s.NelianVersion = v.Version == "1.21" ? "1.21" : "1.8.9";
                s.Memory = Math.Clamp(v.MemoryMb, 1024, 16384);
                s.Theme = SettingsHelper.NormalizeTheme(v.Theme);
                s.DiscordRpc = v.DiscordRpc;
                s.LaunchBehavior = v.Behavior;

                LanguageManager.SetLanguage(lang);
                SettingsHelper.Save(s);
                WallpaperService.Select(v.Wallpaper);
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
            Done.TrySetResult();
        }

    }
}

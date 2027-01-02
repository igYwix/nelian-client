namespace Nelian.Helper
{
    public enum LaunchBehavior
    {
        KeepOpen,
        Minimize,
        Close
    }

    public static class SettingsHelper
    {
        public static string ConfigPath => Path.Combine(
            Os.AppData,
            ".minecraft",
            "NelianLauncherProperties.txt"
        );

        private static string LanguageFilePath => Path.Combine(
            Os.AppData,
            "Microsoft",
            "Game",
            "Nelian",
            "index.language"
        );

        private static readonly object _fileLock = new object();

        private static Dictionary<string, string> LoadRaw()
        {
            var dict = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
            try
            {
                if (!File.Exists(ConfigPath))
                    return dict;

                foreach (var line in File.ReadAllLines(ConfigPath))
                {
                    if (string.IsNullOrWhiteSpace(line)) continue;
                    int idx = line.IndexOf('=');
                    if (idx <= 0) continue;

                    string key = line.Substring(0, idx).Trim();
                    string value = line.Substring(idx + 1).Trim();

                    dict[key] = value;
                }
            }
            catch
            {
                return new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
            }
            return dict;
        }

        private static bool SaveRaw(Dictionary<string, string> values)
        {
            lock (_fileLock)
            {
                try
                {
                    string directory = Path.GetDirectoryName(ConfigPath);
                    if (!string.IsNullOrEmpty(directory))
                        Directory.CreateDirectory(directory);

                    var lines = values.Select(kv => $"{kv.Key}={kv.Value}");
                    File.WriteAllLines(ConfigPath, lines);
                    return true;
                }
                catch
                {
                    return false;
                }
            }
        }

        private static string Get(string key, string fallback)
        {
            var dict = LoadRaw();
            return dict.TryGetValue(key, out var value) && !string.IsNullOrWhiteSpace(value)
                ? value
                : fallback;
        }

        private static bool GetBool(string key, bool fallback)
        {
            var dict = LoadRaw();
            if (dict.TryGetValue(key, out var value))
                return value.Trim().Equals("true", StringComparison.OrdinalIgnoreCase);
            return fallback;
        }

        private static int GetInt(string key, int fallback)
        {
            var dict = LoadRaw();
            if (dict.TryGetValue(key, out var value) && int.TryParse(value, out int result))
                return result;
            return fallback;
        }

        private static void Set(string key, string value)
        {
            var dict = LoadRaw();
            dict[key] = value;
            SaveRaw(dict);
        }

        public static bool IsVanillaModeEnabled() => GetBool("VanillaMode", false);
        public static bool IsLiveAnimationsEnabled() => GetBool("LiveAnimations", false);
        public static bool IsDiscordRpcEnabled() => GetBool("DiscordRPC", true);
        public static bool IsFullscreenEnabled() => GetBool("Fullscreen", false);
        public static bool IsOpenLoggerEnabled() => GetBool("OpenLogger", false);
        /// <summary>Crash / freeze detection while the game runs (Services/GameWatchdog). Off by default.</summary>
        public static bool IsCrashWatchdogEnabled() => GetBool("CrashWatchdog", false);
        public static bool IsGpuAccelerationEnabled() => GetBool("GpuAcceleration", true);
        public static bool IsPerformanceModeEnabled() => GetBool("PerformanceMode", false);
        public static string GetServerIp() => Get("ServerIP", "");
        public static string GetTheme() => NormalizeTheme(Get("Theme", "default"));
        /// <summary>Home page dock labels: "hover" (default, shown on hover), "open" (always) or "closed" (icons only).</summary>
        public static string GetDock() => NormalizeDock(Get("Dock", "hover"));
        public static string NormalizeDock(string? v) => v == "open" || v == "closed" ? v : "hover";
        /// <summary>Backdrop blur strength in percent: 0 = off, 100 = default, up to 200.</summary>
        public static int GetUiBlurLevel() => Math.Clamp(GetInt("UiBlurLevel", GetBool("UiBlur", true) ? 100 : 0), 0, 200);

        /// <summary>Panel transparency in percent: 0 = solid, 100 = default glass.</summary>
        public static int GetUiTransparencyLevel() => Math.Clamp(GetInt("UiTransparencyLevel", GetBool("UiTransparency", true) ? 100 : 0), 0, 100);
        public static bool IsUiSkin3DEnabled() => GetBool("UiSkin3D", true);
        public static string GetAccent() => NormalizeAccent(Get("Accent", "auto"));

        /// <summary>Launcher theme: "default", "oled" or "graphite" (the old "Newgen" value maps to default).</summary>
        public static string NormalizeTheme(string? v) => v == "oled" || v == "graphite" ? v : "default";

        /// <summary>"auto" (follow the wallpaper) or a #rrggbb color.</summary>
        public static string NormalizeAccent(string? v) =>
            v != null && System.Text.RegularExpressions.Regex.IsMatch(v, "^#[0-9a-fA-F]{6}$") ? v.ToLowerInvariant() : "auto";

        /// <summary>Set by Quick Join for the launch in progress; replaces the Server IP setting for that launch.</summary>
        public static string? ServerOverride { get; set; }

        /// <summary>The server the current launch connects to (Quick Join, else the Server IP setting).</summary>
        public static string GetLaunchServer() => ServerOverride ?? GetServerIp();
        public static string GetSelectedVersion() => Get("SelectedVersion", "1.8.8");

        public static int GetWindowWidth() => GetInt("WindowWidth", 1600);
        public static int GetWindowHeight() => GetInt("WindowHeight", 900);

        public static string GetVersionType() => Get("VersionType", "Nelian");
        public static void SetVersionType(string versionType) => Set("VersionType", versionType);

        /// <summary>Nelian Client version when VersionType is Nelian: "1.8.9" (default) or "1.21".</summary>
        public static string GetNelianVersion() => Get("NelianVersion", "1.8.9") == "1.21" ? "1.21" : "1.8.9";

        /// <summary>Minecraft version shown to the user for a Nelian version value ("1.21" -> "1.21.11"); the stored value stays "1.21".</summary>
        public static string NelianVersionLabel(string? v = null) => (v ?? GetNelianVersion()) == "1.21" ? "1.21.11" : "1.8.9";

        public static int GetMemory() => GetInt("Memory", 4096);

        /// <summary>Java binary picked in settings; "" = automatic. Checked by Services/Java/JavaSelection.</summary>
        public static string GetJavaPath() => Get("JavaPath", "");
        public static void SetJavaPath(string path) { lock (_fileLock) Set("JavaPath", path ?? ""); }

        /// <summary>The "support Forge" question was answered; it is asked only once (Services/Modrinth/ForgeSupport).</summary>
        public static bool IsForgeSupportAsked() => GetBool("ForgeSupportAsked", false);
        public static void SetForgeSupportAsked() { lock (_fileLock) Set("ForgeSupportAsked", "true"); }

        public static LaunchBehavior GetLaunchBehavior()
        {
            string value = Get("LaunchBehavior", "Minimize");
            if (Enum.TryParse<LaunchBehavior>(value, true, out var result))
                return result;
            return LaunchBehavior.Minimize;
        }

        public static string GetLanguage()
        {
            try
            {
                if (File.Exists(LanguageFilePath))
                    return File.ReadAllText(LanguageFilePath).Trim().ToLower();
            }
            catch { }
            return "en";
        }

        public static string BuildBrowserArgs()
        {
            if (!IsGpuAccelerationEnabled())
                return "";

            return "--ignore-gpu-blocklist --enable-gpu-rasterization --enable-zero-copy --enable-accelerated-video-decode --enable-features=CanvasOopRasterization";
        }

        public class SettingsSnapshot
        {
            public string Language { get; set; } = "en";
            public int Memory { get; set; }
            public bool VanillaMode { get; set; }
            public string SelectedVersion { get; set; } = "1.8.8";
            public string VersionType { get; set; } = "Nelian";
            public string NelianVersion { get; set; } = "1.8.9";
            public bool LiveAnimations { get; set; }
            public string Theme { get; set; } = "default";
            public string Dock { get; set; } = "hover";
            public string Accent { get; set; } = "auto";
            public int UiBlurLevel { get; set; } = 100;
            public int UiTransparencyLevel { get; set; } = 100;
            public bool UiSkin3D { get; set; } = true;
            public bool DiscordRpc { get; set; }
            public bool Fullscreen { get; set; }
            public string ServerIp { get; set; } = "";
            public LaunchBehavior LaunchBehavior { get; set; } = LaunchBehavior.Minimize;
            public int WindowWidth { get; set; } = 1600;
            public int WindowHeight { get; set; } = 900;
            public bool OpenLogger { get; set; } = false;
            public bool CrashWatchdog { get; set; } = false;
            public bool GpuAcceleration { get; set; } = true;
            public bool PerformanceMode { get; set; } = false;
        }

        public static SettingsSnapshot Load() => new SettingsSnapshot
        {
            Language = GetLanguage(),
            Memory = GetMemory(),
            VanillaMode = IsVanillaModeEnabled(),
            SelectedVersion = GetSelectedVersion(),
            VersionType = GetVersionType(),
            NelianVersion = GetNelianVersion(),
            LiveAnimations = IsLiveAnimationsEnabled(),
            Theme = GetTheme(),
            Dock = GetDock(),
            Accent = GetAccent(),
            UiBlurLevel = GetUiBlurLevel(),
            UiTransparencyLevel = GetUiTransparencyLevel(),
            UiSkin3D = IsUiSkin3DEnabled(),
            DiscordRpc = IsDiscordRpcEnabled(),
            Fullscreen = IsFullscreenEnabled(),
            ServerIp = GetServerIp(),
            LaunchBehavior = GetLaunchBehavior(),
            WindowWidth = GetWindowWidth(),
            WindowHeight = GetWindowHeight(),
            OpenLogger = IsOpenLoggerEnabled(),
            CrashWatchdog = IsCrashWatchdogEnabled(),
            GpuAcceleration = IsGpuAccelerationEnabled(),
            PerformanceMode = IsPerformanceModeEnabled()
        };

        public static bool Save(SettingsSnapshot s)
        {
            var dict = LoadRaw();

            dict["Memory"] = s.Memory.ToString();
            dict["VanillaMode"] = s.VanillaMode ? "true" : "false";
            dict["SelectedVersion"] = s.SelectedVersion ?? "26.2";
            dict["VersionType"] = s.VersionType ?? "Nelian";
            dict["NelianVersion"] = s.NelianVersion == "1.21" ? "1.21" : "1.8.9";
            dict["LiveAnimations"] = s.LiveAnimations ? "true" : "false";
            dict["Theme"] = NormalizeTheme(s.Theme);
            dict["Dock"] = NormalizeDock(s.Dock);
            dict["Accent"] = NormalizeAccent(s.Accent);
            dict.Remove("UiBlur");
            dict.Remove("UiTransparency");
            dict["UiBlurLevel"] = Math.Clamp(s.UiBlurLevel, 0, 200).ToString();
            dict["UiTransparencyLevel"] = Math.Clamp(s.UiTransparencyLevel, 0, 100).ToString();
            dict["UiSkin3D"] = s.UiSkin3D ? "true" : "false";
            dict["DiscordRPC"] = s.DiscordRpc ? "true" : "false";
            dict["Fullscreen"] = s.Fullscreen ? "true" : "false";
            dict["ServerIP"] = s.ServerIp ?? "";
            dict["LaunchBehavior"] = s.LaunchBehavior.ToString();
            dict["WindowWidth"] = (s.WindowWidth > 0 ? s.WindowWidth : 1600).ToString();
            dict["WindowHeight"] = (s.WindowHeight > 0 ? s.WindowHeight : 900).ToString();
            dict["OpenLogger"] = s.OpenLogger ? "true" : "false";
            dict["CrashWatchdog"] = s.CrashWatchdog ? "true" : "false";
            dict["GpuAcceleration"] = s.GpuAcceleration ? "true" : "false";
            dict["PerformanceMode"] = s.PerformanceMode ? "true" : "false";

            bool ok = SaveRaw(dict);

            if (ok && !string.IsNullOrEmpty(s.Language))
            {
                try
                {
                    string dir = Path.GetDirectoryName(LanguageFilePath);
                    if (!string.IsNullOrEmpty(dir))
                        Directory.CreateDirectory(dir);
                    File.WriteAllText(LanguageFilePath, s.Language.ToLower().Trim());
                }
                catch { }
            }

            if (ok)
                SettingsChanged?.Invoke(null, EventArgs.Empty);
            return ok;
        }

        public static event EventHandler SettingsChanged;
    }
}
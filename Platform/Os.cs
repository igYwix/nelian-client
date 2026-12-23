using System.Diagnostics;
using System.Runtime.InteropServices;
using Nelian.Services.LogService;

namespace Nelian.Platform
{
    /// <summary>Operating-system specific paths and helpers.</summary>
    public static class Os
    {
        [System.Runtime.Versioning.SupportedOSPlatformGuard("windows")]
        public static bool IsWindows => OperatingSystem.IsWindows();
        public static bool IsMac => OperatingSystem.IsMacOS();
        public static bool IsLinux => OperatingSystem.IsLinux();

        /// <summary>Runtime identifier launcher builds are published for (win-x64, osx-arm64, linux-x64, ...).</summary>
        public static string Rid
        {
            get
            {
                if (IsWindows) return "win-x64";
                string arch = RuntimeInformation.OSArchitecture == Architecture.Arm64 ? "arm64" : "x64";
                return (IsMac ? "osx-" : "linux-") + arch;
            }
        }

        /// <summary>Nelian Setup (installer/updater) file name inside the launcher folder.</summary>
        public static string SetupFileName => IsWindows ? "Updater.exe" : "NelianSetup";

        /// <summary>Name used by Minecraft version manifests ("rules"/"natives").</summary>
        public static string MinecraftOsName => IsWindows ? "windows" : IsMac ? "osx" : "linux";

        /// <summary>Roaming application data (Windows: %AppData%, macOS: ~/Library/Application Support, Linux: ~/.config).</summary>
        public static string AppData { get; } = FindAppData();

        private static string FindAppData()
        {
#if DEBUG
            // debug builds only: a clean, separate world for tests (Nelian data, .minecraft, accounts)
            if (Environment.GetEnvironmentVariable("NELIAN_DEV_APPDATA") is { Length: > 0 } dev)
            {
                Directory.CreateDirectory(dev);
                // the game looks for bridge.json and its settings there too
                Environment.SetEnvironmentVariable(OperatingSystem.IsWindows() ? "APPDATA" : "XDG_CONFIG_HOME", Path.GetFullPath(dev));
                return Path.GetFullPath(dev);
            }
#endif
            return Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData);
        }

        /// <summary>Nelian's own data folder. The Windows layout is kept so existing installs keep their data.</summary>
        public static string NelianData => Path.Combine(AppData, "Microsoft", "Game", "Nelian");

        /// <summary>
        /// The shared Minecraft folder (versions, assets, libraries, worlds) every mode uses; the Nelian data
        /// folder keeps only the launcher's own files, instances and Java runtimes.
        /// </summary>
        public static string MinecraftDir => Path.Combine(AppData, ".minecraft");

        /// <summary>
        /// Folder for the client runtime, guard and updater. It lives in the user's own data folder
        /// on every platform so nothing needs administrator rights.
        /// </summary>
        public static string InstallRoot => Path.Combine(NelianData, "bin");

        /// <summary>
        /// Folder of the installed launcher itself (its manifest.json and Nelian Setup live there).
        /// Development builds have no manifest next to them, so the installed launcher is used: first
        /// Nelian Setup's location, then the old Program Files folder, but only one that really has a
        /// manifest (an empty leftover Program Files folder used to win and broke the updater check).
        /// </summary>
        public static string LauncherRoot
        {
            get
            {
                string baseDir = AppContext.BaseDirectory;
                if (File.Exists(Path.Combine(baseDir, "manifest.json")) || !IsWindows)
                    return baseDir;

                foreach (string dir in new[] { SetupInstallRoot, LegacyInstallRoot })
                {
                    if (File.Exists(Path.Combine(dir, "manifest.json")))
                        return dir;
                }
                return baseDir;
            }
        }

        /// <summary>Where Nelian Setup installs the launcher on Windows.</summary>
        public static string SetupInstallRoot => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs", "Nelian");

        /// <summary>Where older Windows builds kept these files (needed admin rights to write).</summary>
        public static string LegacyInstallRoot => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Nelian");

        /// <summary>
        /// One-time copy of runtime files from the old "Program Files (x86)\Nelian" folder so existing
        /// installs don't have to download everything again. Reading that folder needs no admin rights.
        /// </summary>
        public static void MigrateLegacyInstall()
        {
            if (!IsWindows)
                return;

            try
            {
                string src = LegacyInstallRoot;
                if (!Directory.Exists(src))
                    return;

                // That folder also holds the old launcher install itself; only the client files move.
                Directory.CreateDirectory(InstallRoot);
                foreach (string name in new[] { "Nelian.runtime" })
                {
                    string file = Path.Combine(src, name);
                    string dst = Path.Combine(InstallRoot, name);
                    // not needed any more once the client overlay is there (UpdateManager.LocalClientPath)
                    if (File.Exists(file) && !File.Exists(dst) && !File.Exists(Path.Combine(InstallRoot, "Nelian-1.8.9.overlay")))
                    {
                        try { File.Copy(file, dst); } catch { }
                    }
                }
            }
            catch (Exception ex)
            {
                Logger.LogWarning($"Legacy install migration skipped: {ex.Message}");
            }
        }

        /// <summary>The GUI-less Java launcher binary name ("javaw.exe" on Windows, "java" elsewhere).</summary>
        public static string JavaBinaryName => IsWindows ? "javaw.exe" : "java";

        /// <summary>macOS/Linux: makes an existing file readable by its owner only (0600). No-op on Windows,
        /// where per-user AppData is already private.</summary>
        public static void RestrictToUser(string file)
        {
            if (OperatingSystem.IsWindows() || !File.Exists(file))
                return;
            try { File.SetUnixFileMode(file, UnixFileMode.UserRead | UnixFileMode.UserWrite); }
            catch (Exception ex) { Logger.LogError($"chmod '{file}' failed: {ex.Message}"); }
        }

        /// <summary>Opens a folder in the system file manager.</summary>
        public static void OpenFolder(string path) => Open(path);

        /// <summary>Opens a file, folder or URL with the system default handler.</summary>
        public static void Open(string target)
        {
            try
            {
                if (IsWindows)
                {
                    Process.Start(new ProcessStartInfo { FileName = target, UseShellExecute = true });
                }
                else
                {
                    var psi = new ProcessStartInfo(IsMac ? "open" : "xdg-open") { UseShellExecute = false };
                    psi.ArgumentList.Add(target);
                    Process.Start(psi);
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"Open '{target}' failed: {ex.Message}");
            }
        }

        /// <summary>Restarts the current executable.</summary>
        public static void Restart()
        {
            try
            {
                string? exe = Environment.ProcessPath;
                if (!string.IsNullOrEmpty(exe))
                {
                    var psi = new ProcessStartInfo(exe) { UseShellExecute = false };
                    // When started through "dotnet Nelian.dll" the process path is dotnet itself.
                    if (Path.GetFileNameWithoutExtension(exe).Equals("dotnet", StringComparison.OrdinalIgnoreCase))
                    {
                        string? dll = typeof(Os).Assembly.Location;
                        if (!string.IsNullOrEmpty(dll))
                            psi.ArgumentList.Add(dll);
                    }
                    // the new process waits for this one to release the single-instance lock
                    psi.ArgumentList.Add("--restart");
                    Process.Start(psi);
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"Restart failed: {ex.Message}");
            }
        }

        /// <summary>True when the machine runs on battery-capable hardware (laptop).</summary>
        public static bool IsLaptop()
        {
            try
            {
                if (IsWindows)
                    return GetSystemPowerStatus(out var s) && s.BatteryFlag != 128 && s.BatteryFlag != 255;

                if (IsLinux)
                {
                    const string dir = "/sys/class/power_supply";
                    return Directory.Exists(dir) && Directory.EnumerateDirectories(dir, "BAT*").Any();
                }

                if (IsMac)
                {
                    var psi = new ProcessStartInfo("pmset", "-g batt") { RedirectStandardOutput = true, UseShellExecute = false };
                    using var p = Process.Start(psi);
                    string output = p?.StandardOutput.ReadToEnd() ?? "";
                    p?.WaitForExit(2000);
                    return output.Contains("InternalBattery", StringComparison.OrdinalIgnoreCase);
                }
            }
            catch { }

            return false;
        }

        /// <summary>A stable per-user machine identifier (Windows keeps the historical SID based value).</summary>
        public static string UserIdentity()
        {
            if (IsWindows)
            {
                try
                {
#pragma warning disable CA1416
                    return System.Security.Principal.WindowsIdentity.GetCurrent().User?.Value ?? "UNKNOWN_SID";
#pragma warning restore CA1416
                }
                catch { return "UNKNOWN_SID"; }
            }

            return Environment.UserName;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct SystemPowerStatus
        {
            public byte ACLineStatus;
            public byte BatteryFlag;
            public byte BatteryLifePercent;
            public byte SystemStatusFlag;
            public int BatteryLifeTime;
            public int BatteryFullLifeTime;
        }

        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("kernel32.dll")]
        private static extern bool GetSystemPowerStatus(out SystemPowerStatus status);
    }
}

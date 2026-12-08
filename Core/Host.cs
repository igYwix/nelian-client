using System.Diagnostics;
using System.Runtime.InteropServices;

namespace Nelian.Installer.Core
{
    /// <summary>Platform facts and default locations. Nothing here needs administrator rights.</summary>
    public static class Host
    {
        public static bool IsWindows => OperatingSystem.IsWindows();
        public static bool IsMac => OperatingSystem.IsMacOS();
        public static bool IsLinux => OperatingSystem.IsLinux();

        /// <summary>Runtime identifier the launcher packages are published for (win-x64, osx-arm64, linux-x64, ...).</summary>
        public static string Rid
        {
            get
            {
                string os = IsWindows ? "win" : IsMac ? "osx" : "linux";
                string arch = RuntimeInformation.OSArchitecture switch
                {
                    Architecture.Arm64 => "arm64",
                    _ => "x64",
                };
                // Only an x64 Windows build is published; it runs on Windows ARM through emulation.
                if (IsWindows) arch = "x64";
                return $"{os}-{arch}";
            }
        }

        /// <summary>Launcher executable inside the files folder.</summary>
        public static string LauncherExe => IsWindows ? "Nelian.exe" : "Nelian";

        /// <summary>Name this tool is kept under inside the launcher folder (older launchers look for Updater.exe).</summary>
        public static string SetupExe => IsWindows ? "Updater.exe" : "NelianSetup";

        public static string Home => Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);

        /// <summary>Nelian's data folder (accounts, settings, runtime, games). Same layout the launcher uses.</summary>
        public static string NelianData => Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "Microsoft", "Game", "Nelian");

        /// <summary>
        /// Default install location shown to the user.
        /// Windows: %LocalAppData%\Programs\Nelian, macOS: /Applications/Nelian.app (or ~/Applications when
        /// /Applications is not writable), Linux: ~/.local/share/Nelian.
        /// </summary>
        public static string DefaultLocation
        {
            get
            {
                if (IsWindows)
                    return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs", "Nelian");

                if (IsMac)
                    return Path.Combine(CanWrite("/Applications") ? "/Applications" : Path.Combine(Home, "Applications"), "Nelian.app");

                return Path.Combine(XdgDataHome, "Nelian");
            }
        }

        public static string XdgDataHome
        {
            get
            {
                string? x = Environment.GetEnvironmentVariable("XDG_DATA_HOME");
                return string.IsNullOrWhiteSpace(x) ? Path.Combine(Home, ".local", "share") : x;
            }
        }

        /// <summary>Folder that holds the launcher files for a location (on macOS the location is the .app bundle).</summary>
        public static string FilesDir(string location) =>
            IsMac ? Path.Combine(location, "Contents", "MacOS") : location;

        /// <summary>
        /// Turns whatever path we were given (a launcher folder, Contents/MacOS, a .app) into a location.
        /// </summary>
        public static string NormalizeLocation(string path)
        {
            path = Path.GetFullPath(path.Trim().Trim('"')).TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar);
            if (IsMac)
            {
                if (path.EndsWith("/Contents/MacOS", StringComparison.Ordinal))
                    return Path.GetDirectoryName(Path.GetDirectoryName(path))!;
                if (!path.EndsWith(".app", StringComparison.OrdinalIgnoreCase))
                    return Path.Combine(path, "Nelian.app");
            }
            return path;
        }

        /// <summary>True when a launcher is installed at <paramref name="location"/>.</summary>
        public static bool IsInstalled(string location) =>
            File.Exists(Path.Combine(FilesDir(location), LauncherExe));

        /// <summary>Finds an existing installation, preferring the registered one.</summary>
        public static string? FindExisting()
        {
            var candidates = new List<string>();

            if (IsWindows && Integration.RegisteredLocation() is string reg)
                candidates.Add(reg);

            candidates.Add(DefaultLocation);

            if (IsWindows)
                candidates.Add(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Nelian"));
            if (IsMac)
            {
                candidates.Add("/Applications/Nelian.app");
                candidates.Add(Path.Combine(Home, "Applications", "Nelian.app"));
            }

            return candidates.FirstOrDefault(IsInstalled);
        }

        /// <summary>Tries to create a file in <paramref name="dir"/> (or its nearest existing parent).</summary>
        public static bool CanWrite(string dir)
        {
            try
            {
                string probeDir = dir;
                while (!Directory.Exists(probeDir))
                {
                    string? parent = Path.GetDirectoryName(probeDir);
                    if (parent == null || parent == probeDir) return false;
                    probeDir = parent;
                }

                string probe = Path.Combine(probeDir, $".nelian-write-{Environment.ProcessId}");
                File.WriteAllText(probe, "");
                File.Delete(probe);
                return true;
            }
            catch
            {
                return false;
            }
        }

        public static bool IsElevated
        {
            get
            {
                if (!IsWindows) return Environment.UserName == "root";
#pragma warning disable CA1416
                using var id = System.Security.Principal.WindowsIdentity.GetCurrent();
                return new System.Security.Principal.WindowsPrincipal(id).IsInRole(System.Security.Principal.WindowsBuiltInRole.Administrator);
#pragma warning restore CA1416
            }
        }

        /// <summary>
        /// Re-launches this tool with administrator rights (Windows UAC). Returns false if the user declined.
        /// </summary>
        public static bool RelaunchElevated(IEnumerable<string> args)
        {
            if (!IsWindows || Environment.ProcessPath is not string exe)
                return false;

            try
            {
                var psi = new ProcessStartInfo(exe)
                {
                    UseShellExecute = true,
                    Verb = "runas",
                    Arguments = string.Join(' ', args.Select(Quote)),
                };
                Process.Start(psi);
                return true;
            }
            catch
            {
                return false;
            }
        }

        public static string Quote(string a) =>
            a.Length > 0 && !a.Any(c => char.IsWhiteSpace(c) || c == '"') ? a : "\"" + a.Replace("\"", "\\\"") + "\"";

        /// <summary>Starts the installed launcher, de-elevated on Windows when this process runs as admin.</summary>
        public static void StartLauncher(string location)
        {
            string exe = Path.Combine(FilesDir(location), LauncherExe);

            if (IsWindows)
            {
                // explorer.exe starts the program with the normal (non-admin) user token.
                if (IsElevated)
                    Process.Start(new ProcessStartInfo("explorer.exe") { ArgumentList = { exe }, UseShellExecute = false });
                else
                    Process.Start(new ProcessStartInfo(exe) { UseShellExecute = true, WorkingDirectory = FilesDir(location) });
            }
            else if (IsMac)
            {
                Process.Start(new ProcessStartInfo("open") { ArgumentList = { location }, UseShellExecute = false });
            }
            else
            {
                Process.Start(new ProcessStartInfo(exe) { UseShellExecute = false, WorkingDirectory = location });
            }
        }

        /// <summary>Runs a helper program and waits for it; failures are ignored (best effort).</summary>
        public static int Run(string file, params string[] args)
        {
            try
            {
                var psi = new ProcessStartInfo(file)
                {
                    UseShellExecute = false,
                    CreateNoWindow = true,
                    RedirectStandardOutput = true,
                    RedirectStandardError = true,
                };
                foreach (var a in args) psi.ArgumentList.Add(a);
                using var p = Process.Start(psi);
                if (p == null) return -1;
                p.StandardOutput.ReadToEnd();
                p.StandardError.ReadToEnd();
                p.WaitForExit(60_000);
                return p.HasExited ? p.ExitCode : -1;
            }
            catch
            {
                return -1;
            }
        }

        /// <summary>Launcher processes running from <paramref name="location"/>.</summary>
        public static List<Process> RunningLaunchers(string location)
        {
            string exe = Path.GetFullPath(Path.Combine(FilesDir(location), LauncherExe));
            var list = new List<Process>();
            foreach (var p in Process.GetProcessesByName("Nelian"))
            {
                try
                {
                    string? path = p.MainModule?.FileName;
                    if (path != null && string.Equals(Path.GetFullPath(path), exe, IsWindows ? StringComparison.OrdinalIgnoreCase : StringComparison.Ordinal))
                    {
                        list.Add(p);
                        continue;
                    }
                }
                catch { }
                p.Dispose();
            }
            return list;
        }
    }
}

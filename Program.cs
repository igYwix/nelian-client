using Avalonia;
using Nelian.Installer.Core;

namespace Nelian.Installer
{
    public enum Mode { Auto, Install, Maintain, Update, Uninstall }

    /// <summary>
    /// Command line:
    ///   (none)                     install, or the maintenance page when Nelian is already installed
    ///   --update --dir D [--wait PID] [--no-launch]
    ///                              update D (used by the launcher), then start the launcher again
    ///   --maintain [--dir D]       update / repair / uninstall page
    ///   --uninstall [--dir D] [--quiet]
    ///   --install --dir D [--desktop] [--menu]
    ///                              install without the first page (used after elevation)
    /// For older launchers: "Updater.exe" started without arguments next to Nelian.exe updates that folder.
    /// </summary>
    public sealed class Options
    {
        public Mode Mode { get; set; } = Mode.Auto;
        public string? Dir { get; set; }
        public int? WaitPid { get; set; }
        public bool NoLaunch { get; set; }
        public bool Quiet { get; set; }
        public bool Desktop { get; set; }
        public bool Menu { get; set; }
        public bool Elevated { get; set; }
        /// <summary>"tr" or "en": the choice made before elevation (the elevated user may have another profile).</summary>
        public string? Lang { get; set; }
        public string[] Raw { get; set; } = Array.Empty<string>();

        public static Options Parse(string[] args)
        {
            var o = new Options { Raw = args };
            for (int i = 0; i < args.Length; i++)
            {
                string a = args[i];
                string? Next() => i + 1 < args.Length ? args[++i] : null;

                switch (a.ToLowerInvariant())
                {
                    case "--update": o.Mode = Mode.Update; break;
                    case "--maintain": o.Mode = Mode.Maintain; break;
                    case "--uninstall": o.Mode = Mode.Uninstall; break;
                    case "--install": o.Mode = Mode.Install; break;
                    case "--dir": o.Dir = Next(); break;
                    case "--wait": if (int.TryParse(Next(), out int pid)) o.WaitPid = pid; break;
                    case "--no-launch": o.NoLaunch = true; break;
                    case "--quiet": o.Quiet = true; break;
                    case "--desktop": o.Desktop = true; break;
                    case "--menu": o.Menu = true; break;
                    case "--elevated": o.Elevated = true; break;
                    case "--lang": o.Lang = Next(); break;
                }
            }

            if (args.Length == 0 && LegacyUpdaterBesideLauncher() is string legacyDir)
            {
                o.Mode = Mode.Update;
                o.Dir = legacyDir;
            }

            return o;
        }

        /// <summary>Launchers before this tool started "Updater.exe" from their own folder with no arguments.</summary>
        private static string? LegacyUpdaterBesideLauncher()
        {
            string? self = Environment.ProcessPath;
            if (self == null || !Path.GetFileNameWithoutExtension(self).Equals("Updater", StringComparison.OrdinalIgnoreCase))
                return null;
            string dir = Path.GetDirectoryName(self)!;
            return File.Exists(Path.Combine(dir, Host.LauncherExe)) ? dir : null;
        }

        /// <summary>The folder (or .app on macOS) this copy of Setup belongs to, if it sits inside an install.</summary>
        public static string? OwnLocation()
        {
            string? self = Environment.ProcessPath;
            if (self == null) return null;
            string loc = Host.NormalizeLocation(Path.GetDirectoryName(self)!);
            return Host.IsInstalled(loc) ? loc : null;
        }
    }

    internal static class Program
    {
        public static Options Options { get; private set; } = new();

        [STAThread]
        public static int Main(string[] args)
        {
            Options = Options.Parse(args);
            if (Options.Lang != null) Strings.Turkish = Options.Lang.Equals("tr", StringComparison.OrdinalIgnoreCase);

            BuildAvaloniaApp().StartWithClassicDesktopLifetime(args);
            return 0;
        }

        public static AppBuilder BuildAvaloniaApp() =>
            AppBuilder.Configure<App>()
                .UsePlatformDetect()
                .With(new MacOSPlatformOptions { ShowInDock = true })
                .LogToTrace();
    }
}

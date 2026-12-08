using System.Reflection;
using System.Runtime.InteropServices;
using System.Runtime.Versioning;
using System.Text;

namespace Nelian.Installer.Core
{
    /// <summary>
    /// Makes an installed launcher feel like a regular app on each OS:
    ///  - Windows: Start menu / desktop shortcuts and an "Apps &amp; features" entry (per user, HKCU).
    ///  - macOS:   a proper Nelian.app bundle (Info.plist, icon, ad-hoc signature).
    ///  - Linux:   a .desktop entry, icon and optional desktop shortcut.
    /// </summary>
    public static class Integration
    {
        public const string AppName = "Nelian Launcher";
        private const string UninstallKey = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\Nelian";

        public sealed record Options(bool DesktopShortcut, bool MenuShortcut);

        public static byte[] Resource(string name)
        {
            using var s = Assembly.GetExecutingAssembly().GetManifestResourceStream(name)
                ?? throw new InvalidOperationException($"Missing resource {name}");
            using var ms = new MemoryStream();
            s.CopyTo(ms);
            return ms.ToArray();
        }

        // ------------------------------------------------------------------ apply / remove

        public static void Apply(string location, string version, Options options)
        {
            if (Host.IsWindows) ApplyWindows(location, version, options);
            else if (Host.IsMac) ApplyMac(location, version);
            else ApplyLinux(location, options);
        }

        /// <summary>
        /// Keeps whatever integration already exists in sync after an update (shortcuts are only
        /// refreshed if they exist, so a shortcut the user deleted does not come back).
        /// </summary>
        public static void Refresh(string location, string version)
        {
            if (Host.IsWindows)
            {
                ApplyWindows(location, version, new Options(File.Exists(DesktopLink) || File.Exists(OldDesktopLink), File.Exists(StartMenuLink) || File.Exists(OldStartMenuLink)));
            }
            else if (Host.IsMac)
            {
                ApplyMac(location, version);
            }
            else
            {
                MakeExecutable(Path.Combine(location, Host.LauncherExe));
                MakeExecutable(Path.Combine(location, Host.SetupExe));
                ApplyLinux(location, new Options(File.Exists(LinuxDesktopShortcut), File.Exists(LinuxMenuEntry)));
            }
        }

        public static void Remove(string location)
        {
            if (Host.IsWindows)
            {
                TryDelete(DesktopLink);
                TryDelete(StartMenuLink);
                TryDelete(OldDesktopLink);
                TryDelete(OldStartMenuLink);
#pragma warning disable CA1416
                try { Microsoft.Win32.Registry.CurrentUser.DeleteSubKeyTree(UninstallKey, false); } catch { }
#pragma warning restore CA1416
            }
            else if (Host.IsLinux)
            {
                TryDelete(LinuxMenuEntry);
                TryDelete(LinuxDesktopShortcut);
                TryDelete(LinuxIcon);
                Host.Run("update-desktop-database", Path.Combine(Host.XdgDataHome, "applications"));
            }
        }

        private static void TryDelete(string file)
        {
            try { if (File.Exists(file)) File.Delete(file); } catch { }
        }

        // ------------------------------------------------------------------ Windows

        private static string DesktopLink => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "Nelian Launcher.lnk");
        private static string StartMenuLink => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "Nelian Launcher.lnk");
        // shortcuts made before the app was renamed to "Nelian Launcher"
        private static string OldDesktopLink => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "Nelian.lnk");
        private static string OldStartMenuLink => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "Nelian.lnk");

        public static string? RegisteredLocation()
        {
            if (!Host.IsWindows) return null;
#pragma warning disable CA1416
            try
            {
                using var key = Microsoft.Win32.Registry.CurrentUser.OpenSubKey(UninstallKey);
                return key?.GetValue("InstallLocation") as string;
            }
            catch { return null; }
#pragma warning restore CA1416
        }

        [SupportedOSPlatform("windows")]
        private static void ApplyWindows(string location, string version, Options o)
        {
            string exe = Path.Combine(location, Host.LauncherExe);

            TryDelete(OldDesktopLink);
            TryDelete(OldStartMenuLink);

            if (o.DesktopShortcut) CreateShortcut(DesktopLink, exe, location);
            else TryDelete(DesktopLink);

            if (o.MenuShortcut) CreateShortcut(StartMenuLink, exe, location);
            else TryDelete(StartMenuLink);

            long sizeKb = 0;
            try { sizeKb = new DirectoryInfo(location).EnumerateFiles("*", SearchOption.AllDirectories).Sum(f => f.Length) / 1024; } catch { }

            using var key = Microsoft.Win32.Registry.CurrentUser.CreateSubKey(UninstallKey);
            string setup = Path.Combine(location, Host.SetupExe);
            key.SetValue("DisplayName", "Nelian Launcher");
            key.SetValue("DisplayVersion", version);
            key.SetValue("Publisher", "Nelian");
            key.SetValue("DisplayIcon", exe + ",0");
            key.SetValue("InstallLocation", location);
            key.SetValue("UninstallString", $"\"{setup}\" --uninstall");
            key.SetValue("QuietUninstallString", $"\"{setup}\" --uninstall --quiet");
            key.SetValue("ModifyPath", $"\"{setup}\" --maintain");
            key.SetValue("URLInfoAbout", "https://github.com/igYwix/nelian-client");
            key.SetValue("NoRepair", 1, Microsoft.Win32.RegistryValueKind.DWord);
            key.SetValue("EstimatedSize", (int)Math.Min(int.MaxValue, sizeKb), Microsoft.Win32.RegistryValueKind.DWord);
            key.SetValue("InstallDate", DateTime.Now.ToString("yyyyMMdd"));
        }

        [SupportedOSPlatform("windows")]
        private static void CreateShortcut(string linkPath, string target, string workDir)
        {
            Directory.CreateDirectory(Path.GetDirectoryName(linkPath)!);
            var link = (IShellLinkW)new ShellLink();
            link.SetPath(target);
            link.SetWorkingDirectory(workDir);
            link.SetIconLocation(target, 0);
            link.SetDescription("Nelian Launcher");
            ((IPersistFile)link).Save(linkPath, true);
            Marshal.ReleaseComObject(link);
        }

        [ComImport, Guid("00021401-0000-0000-C000-000000000046")]
        private class ShellLink { }

        [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("000214F9-0000-0000-C000-000000000046")]
        private interface IShellLinkW
        {
            void GetPath([Out, MarshalAs(UnmanagedType.LPWStr)] StringBuilder pszFile, int cch, IntPtr pfd, int fFlags);
            void GetIDList(out IntPtr ppidl);
            void SetIDList(IntPtr pidl);
            void GetDescription([Out, MarshalAs(UnmanagedType.LPWStr)] StringBuilder pszName, int cch);
            void SetDescription([MarshalAs(UnmanagedType.LPWStr)] string pszName);
            void GetWorkingDirectory([Out, MarshalAs(UnmanagedType.LPWStr)] StringBuilder pszDir, int cch);
            void SetWorkingDirectory([MarshalAs(UnmanagedType.LPWStr)] string pszDir);
            void GetArguments([Out, MarshalAs(UnmanagedType.LPWStr)] StringBuilder pszArgs, int cch);
            void SetArguments([MarshalAs(UnmanagedType.LPWStr)] string pszArgs);
            void GetHotkey(out short pwHotkey);
            void SetHotkey(short wHotkey);
            void GetShowCmd(out int piShowCmd);
            void SetShowCmd(int iShowCmd);
            void GetIconLocation([Out, MarshalAs(UnmanagedType.LPWStr)] StringBuilder pszIconPath, int cch, out int piIcon);
            void SetIconLocation([MarshalAs(UnmanagedType.LPWStr)] string pszIconPath, int iIcon);
            void SetRelativePath([MarshalAs(UnmanagedType.LPWStr)] string pszPathRel, int dwReserved);
            void Resolve(IntPtr hwnd, int fFlags);
            void SetPath([MarshalAs(UnmanagedType.LPWStr)] string pszFile);
        }

        [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("0000010b-0000-0000-C000-000000000046")]
        private interface IPersistFile
        {
            void GetClassID(out Guid pClassID);
            [PreserveSig] int IsDirty();
            void Load([MarshalAs(UnmanagedType.LPWStr)] string pszFileName, uint dwMode);
            void Save([MarshalAs(UnmanagedType.LPWStr)] string pszFileName, [MarshalAs(UnmanagedType.Bool)] bool fRemember);
            void SaveCompleted([MarshalAs(UnmanagedType.LPWStr)] string pszFileName);
            void GetCurFile([MarshalAs(UnmanagedType.LPWStr)] out string ppszFileName);
        }

        // ------------------------------------------------------------------ macOS

        private static void ApplyMac(string app, string version)
        {
            string contents = Path.Combine(app, "Contents");
            string resources = Path.Combine(contents, "Resources");
            Directory.CreateDirectory(resources);

            File.WriteAllText(Path.Combine(contents, "Info.plist"), $"""
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                <plist version="1.0">
                <dict>
                    <key>CFBundleName</key><string>Nelian Launcher</string>
                    <key>CFBundleDisplayName</key><string>Nelian Launcher</string>
                    <key>CFBundleIdentifier</key><string>com.nelian.launcher</string>
                    <key>CFBundleExecutable</key><string>Nelian</string>
                    <key>CFBundleIconFile</key><string>Nelian.icns</string>
                    <key>CFBundlePackageType</key><string>APPL</string>
                    <key>CFBundleVersion</key><string>{Xml(version)}</string>
                    <key>CFBundleShortVersionString</key><string>{Xml(version)}</string>
                    <key>LSApplicationCategoryType</key><string>public.app-category.games</string>
                    <key>LSMinimumSystemVersion</key><string>11.0</string>
                    <key>NSHighResolutionCapable</key><true/>
                    <key>NSSupportsAutomaticGraphicsSwitching</key><true/>
                </dict>
                </plist>
                """);

            File.WriteAllBytes(Path.Combine(resources, "Nelian.icns"), BuildIcns());

            string macos = Path.Combine(contents, "MacOS");
            MakeExecutable(Path.Combine(macos, Host.LauncherExe));
            MakeExecutable(Path.Combine(macos, Host.SetupExe));
            MakeExecutable(Path.Combine(macos, "createdump"));

            // Builds published from Windows are not signed. Apple Silicon refuses unsigned code,
            // so give the bundle an ad-hoc signature and drop the quarantine flag.
            Host.Run("xattr", "-cr", app);
            Host.Run("codesign", "--force", "--deep", "--sign", "-", app);
            Host.Run("touch", app);
        }

        private static string Xml(string s) => System.Security.SecurityElement.Escape(s) ?? s;

        /// <summary>An .icns file made of PNG images (supported since macOS 10.7).</summary>
        private static byte[] BuildIcns()
        {
            var chunks = new (string Type, byte[] Data)[]
            {
                ("ic08", Resource("logo-256.png")),
                ("ic09", Resource("logo-512.png")),
            };

            using var ms = new MemoryStream();
            void WriteBE(int v) { ms.WriteByte((byte)(v >> 24)); ms.WriteByte((byte)(v >> 16)); ms.WriteByte((byte)(v >> 8)); ms.WriteByte((byte)v); }

            ms.Write("icns"u8);
            WriteBE(8 + chunks.Sum(c => 8 + c.Data.Length));
            foreach (var (type, data) in chunks)
            {
                ms.Write(Encoding.ASCII.GetBytes(type));
                WriteBE(8 + data.Length);
                ms.Write(data);
            }
            return ms.ToArray();
        }

        // ------------------------------------------------------------------ Linux

        private static string LinuxMenuEntry => Path.Combine(Host.XdgDataHome, "applications", "nelian.desktop");
        private static string LinuxIcon => Path.Combine(Host.XdgDataHome, "icons", "hicolor", "256x256", "apps", "nelian.png");

        private static string LinuxDesktopShortcut
        {
            get
            {
                string dir = Path.Combine(Host.Home, "Desktop");
                try
                {
                    var psi = new System.Diagnostics.ProcessStartInfo("xdg-user-dir", "DESKTOP") { RedirectStandardOutput = true, UseShellExecute = false };
                    using var p = System.Diagnostics.Process.Start(psi);
                    string? o = p?.StandardOutput.ReadToEnd().Trim();
                    p?.WaitForExit(3000);
                    if (!string.IsNullOrEmpty(o) && Directory.Exists(o)) dir = o;
                }
                catch { }
                return Path.Combine(dir, "nelian.desktop");
            }
        }

        private static void ApplyLinux(string location, Options o)
        {
            MakeExecutable(Path.Combine(location, Host.LauncherExe));
            MakeExecutable(Path.Combine(location, Host.SetupExe));
            MakeExecutable(Path.Combine(location, "createdump"));

            Directory.CreateDirectory(Path.GetDirectoryName(LinuxIcon)!);
            File.WriteAllBytes(LinuxIcon, Resource("logo-256.png"));

            string exe = Path.Combine(location, Host.LauncherExe);
            string setup = Path.Combine(location, Host.SetupExe);
            string entry = $"""
                [Desktop Entry]
                Type=Application
                Name=Nelian Launcher
                GenericName=Minecraft Launcher
                Comment=Minecraft launcher with Nelian Client, Vanilla and Modrinth
                Exec={DesktopQuote(exe)}
                Path={location}
                Icon=nelian
                Terminal=false
                Categories=Game;
                StartupWMClass=Nelian
                Actions=update;uninstall;

                [Desktop Action update]
                Name=Update / Repair Nelian
                Name[tr]=Nelian'ı güncelle / onar
                Exec={DesktopQuote(setup)} --maintain

                [Desktop Action uninstall]
                Name=Uninstall Nelian
                Name[tr]=Nelian'ı kaldır
                Exec={DesktopQuote(setup)} --uninstall

                """;

            if (o.MenuShortcut)
            {
                Directory.CreateDirectory(Path.GetDirectoryName(LinuxMenuEntry)!);
                File.WriteAllText(LinuxMenuEntry, entry);
                Host.Run("update-desktop-database", Path.Combine(Host.XdgDataHome, "applications"));
            }
            else TryDelete(LinuxMenuEntry);

            string desktop = LinuxDesktopShortcut;
            if (o.DesktopShortcut)
            {
                File.WriteAllText(desktop, entry);
                MakeExecutable(desktop);
                // GNOME only launches desktop files it trusts.
                Host.Run("gio", "set", desktop, "metadata::trusted", "true");
            }
            else TryDelete(desktop);
        }

        private static string DesktopQuote(string path) =>
            "\"" + path.Replace("\\", "\\\\").Replace("\"", "\\\"").Replace("$", "\\$").Replace("`", "\\`") + "\"";

        public static void MakeExecutable(string file)
        {
            if (Host.IsWindows || !File.Exists(file)) return;
            try
            {
#pragma warning disable CA1416
                File.SetUnixFileMode(file, File.GetUnixFileMode(file)
                    | UnixFileMode.UserExecute | UnixFileMode.GroupExecute | UnixFileMode.OtherExecute
                    | UnixFileMode.UserRead | UnixFileMode.UserWrite);
#pragma warning restore CA1416
            }
            catch { }
        }
    }
}

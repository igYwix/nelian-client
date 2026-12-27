using Nelian.Helper;

namespace Nelian.Services.UpdateService
{
    internal class NelianNetworks
    {
        public static string LauncherVersion()
        {
            return BuildInfo.getversion();
        }
        //Just links my love, nothin much :D

        //INSTALL LINKS
        // GitHub (igYwix/nelian-client). Source is on the launcher / client-1.8.9 / client-1.21 branches;
        // builds are assets of three fixed "channel" releases whose files are replaced on every publish,
        // so these addresses never change and no GitHub API call (rate limit) is needed.
        public const string Repo = "https://github.com/igYwix/nelian-client";
        private const string LauncherRelease = Repo + "/releases/download/launcher-latest/";
        private const string Client189Release = Repo + "/releases/download/client-1.8.9-latest/";
        private const string Client121Release = Repo + "/releases/download/client-1.21-latest/";

        public static string GetRepoLink()
        {
            return Repo;
        }
         /// <summary> You don't need a summary for ts, it literally just returns 25565.
        public int getvanillaport()
        {
            return  25565;
        }
        /// <summary>Nelian Setup (installer + updater) for this platform.</summary>
        public static string GetUpdaterLink()
        {
            if (OperatingSystem.IsWindows())
                return LauncherRelease + "Updater.exe";
            return $"{LauncherRelease}NelianSetup-{Platform.Os.Rid}";
        }
        // The clients are overlays without any Minecraft in them (see ClientOverlay). Nelian.jar + Client.hash in the
        // same releases were the complete jars that launchers up to 8.1.43 download.
        public static string GetClientOverlayLink()
        {
            return Client189Release + "Nelian-overlay.jar";
        }

        //Java
        public static string GetJava21Link()
        {
            string os = OperatingSystem.IsWindows() ? "windows" : OperatingSystem.IsMacOS() ? "mac" : "linux";
            // Nelian Client (1.8.9 / LWJGL 2) only has x64 natives, so Apple Silicon Macs use an x64 JDK through Rosetta.
            bool arm = System.Runtime.InteropServices.RuntimeInformation.OSArchitecture == System.Runtime.InteropServices.Architecture.Arm64;
            string arch = arm && !OperatingSystem.IsMacOS() ? "aarch64" : "x64";
            return $"https://api.adoptium.net/v3/binary/latest/21/ga/{os}/{arch}/jdk/hotspot/normal/eclipse";
        }

        //HASH LINKS

        /// <summary>Launcher manifest for this platform.</summary>
        public static string GetManifestLink()
        {
            return $"{LauncherRelease}manifest-{Platform.Os.Rid}.json";
        }

        public static string GetClientHashLink()
        {
            return Client189Release + "Overlay.hash";
        }

        // Nelian Client 1.21 (overlay and its SHA-256 side by side)
        public static string GetClient121Link()
        {
            return Client121Release + "Nelian-overlay.jar";
        }

        public static string GetClient121HashLink()
        {
            return Client121Release + "Overlay.hash";
        }

        // Celeritas renderer (LGPL-3.0) for 1.21: its own unobfuscated jar next to the client jar
        public static string GetCeleritas121Link()
        {
            return Client121Release + "celeritas.jar";
        }

        public static string GetCeleritas121HashLink()
        {
            return Client121Release + "celeritas.hash";
        }


        //CHANGE LOG

        public static string GetChangelog()
        {
            return "https://nelianclient.com/changelog.txt";
        }

        // Site erişilemezse eski düz metin changelog.
        public static string GetChangelogFallback()
        {
            return "https://raw.githubusercontent.com/igYwix/nelian-client/main/CHANGELOG.md";
        }
    }
}
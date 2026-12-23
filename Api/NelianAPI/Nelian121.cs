using Nelian.Services.UI.LanguageService;
using System.Diagnostics;
using System.Security.Cryptography;
using System.Text.Json;
using CmlLib.Core;
using CmlLib.Core.Auth;
using CmlLib.Core.ProcessBuilder;
using Nelian.Platform;
using Nelian.Services;
using Nelian.Services.UpdateService;

namespace Nelian.Api.NelianAPI
{
    /// <summary>
    /// Nelian Client 1.21. CmlLib installs vanilla <see cref="BaseVersion"/> into .minecraft (libraries,
    /// natives, assets, its Java 21 runtime); the game then runs as a per-launch version that inherits it,
    /// with the Nelian jar as its client jar (versions/&lt;token&gt;/&lt;token&gt;.jar, removed by DelToken
    /// after the game ends, like the 1.8.9 launch). <see cref="ClientOverlay"/> makes that jar from vanilla
    /// 1.21.11 and the published overlay (<see cref="RuntimePath"/>, no Minecraft in it) and checks it before each launch.
    /// The Celeritas renderer (LGPL-3.0) is a separate, unobfuscated jar (<see cref="CeleritasPath"/>,
    /// Updates/Client/1.21/celeritas.jar + celeritas.hash); the per-launch version lists it as a library.
    /// </summary>
    internal static class Nelian121
    {
        public const string BaseVersion = "1.21.11";

        public static string RuntimePath => Path.Combine(Os.InstallRoot, "Nelian-1.21.overlay");

        /// <summary>The complete client jar that launchers up to 8.1.43 installed.</summary>
        private static string LegacyPath => Path.Combine(Os.InstallRoot, "Nelian-1.21.runtime");

        public static string CeleritasPath => Path.Combine(Os.InstallRoot, "Celeritas-1.21.runtime");

        /// <summary>Maven name of the Celeritas library entry; CmlLib maps it to libraries/org/taumc/celeritas/nelian/celeritas-nelian.jar.</summary>
        private const string CeleritasLibrary = "org.taumc:celeritas:nelian";

        /// <summary>Shared Minecraft folder: libraries, assets and versions (same as the 1.8.9 launch).</summary>
        public static string SharedDir => Path.Combine(Os.AppData, ".minecraft");

        /// <summary>
        /// The 1.21 game folder (options.txt, saves, resource packs, logs). Separate from .minecraft because 1.21
        /// rewrites options.txt in a format 1.8.9 cannot read (key bindings by name). Nelian's own settings
        /// (optionsnl.txt, nelian_mods.properties, accounts) stay in .minecraft, so both versions share them.
        /// </summary>
        public static string GameDir => Path.Combine(Os.NelianData, "minecraft-1.21");

        /// <summary>Downloads the 1.21 jar and the Celeritas jar when missing or when their SHA-256 differs from the server's.</summary>
        // shared: a new HttpClient per call opens new connections (and TLS handshakes) every time
        private static readonly HttpClient Http = new();
        private static readonly HttpClient QuickHttp = new() { Timeout = TimeSpan.FromSeconds(10) };

        public static async Task EnsureClientAsync(IProgress<string>? status = null)
        {
            var http = Http;
            await EnsureFileAsync(http, RuntimePath, NelianNetworks.GetClient121Link(), NelianNetworks.GetClient121HashLink(),
                LanguageManager.Get("Main.DownloadingClient121"), status);
            await EnsureFileAsync(http, CeleritasPath, NelianNetworks.GetCeleritas121Link(), NelianNetworks.GetCeleritas121HashLink(),
                LanguageManager.Get("Main.DownloadingCeleritas"), status);
        }

        /// <summary>
        /// True when the installed 1.21 jar or its Celeritas jar differs from the server's hash (or Celeritas is
        /// missing next to an installed jar). Not installed at all is not an update: Play downloads it.
        /// </summary>
        public static async Task<bool> HasUpdateAsync()
        {
            if (!File.Exists(RuntimePath))
                return false;

            try
            {
                var http = QuickHttp;
                foreach (var (path, hashLink) in new[] { (RuntimePath, NelianNetworks.GetClient121HashLink()), (CeleritasPath, NelianNetworks.GetCeleritas121HashLink()) })
                {
                    if (!File.Exists(path))
                        return true;
                    string expected = (await http.GetStringAsync(NoCache(hashLink))).Trim();
                    if (expected.Length > 0 && !string.Equals(await Sha256Async(path), expected, StringComparison.OrdinalIgnoreCase))
                        return true;
                }
            }
            catch { }
            return false;
        }

        private static async Task EnsureFileAsync(HttpClient http, string path, string link, string hashLink, string message, IProgress<string>? status)
        {
            string expected = (await http.GetStringAsync(NoCache(hashLink))).Trim();
            if (File.Exists(path) && string.Equals(await Sha256Async(path), expected, StringComparison.OrdinalIgnoreCase))
                return;

            status?.Report(message);
            Directory.CreateDirectory(Os.InstallRoot);
            string temp = path + ".download";
            await using (var src = await http.GetStreamAsync(NoCache(link)))
            await using (var dst = File.Create(temp))
                await src.CopyToAsync(dst);

            string got = await Sha256Async(temp);
            if (!string.Equals(got, expected, StringComparison.OrdinalIgnoreCase))
            {
                try { File.Delete(temp); } catch { }
                throw new InvalidOperationException(LanguageManager.Get("Splash.HashVerificationFailed"));
            }
            File.Move(temp, path, true);
        }

        /// <summary>
        /// GitLab raw files sit behind Cloudflare for up to ~2 minutes after a push; a unique query string
        /// makes the edge fetch from GitLab so a fresh hash and the matching jar are always seen together.
        /// </summary>
        private static string NoCache(string url) =>
            url + (url.Contains('?') ? "&" : "?") + "nc=" + DateTime.UtcNow.Ticks;

        /// <summary>Installs the base version and builds the game process (not started).</summary>
        public static async Task<Process> CreateProcessAsync(string versionId, MLaunchOption option, IProgress<string>? status = null)
        {
            Directory.CreateDirectory(GameDir);
            // first run: start from the player's .minecraft settings and server list. 1.21 upgrades an old
            // options.txt itself (language, key bindings, FOV ...) and only ever writes its own copy.
            foreach (string file in new[] { "options.txt", "servers.dat" })
            {
                string mine = Path.Combine(GameDir, file), theirs = Path.Combine(SharedDir, file);
                if (!File.Exists(mine) && File.Exists(theirs))
                {
                    try { File.Copy(theirs, mine); } catch { }
                }
            }

            var shared = new MinecraftPath(SharedDir);
            var path = new MinecraftPath(GameDir)
            {
                Library = shared.Library,
                Versions = shared.Versions,
                Assets = shared.Assets,
                Resource = shared.Resource,
                // Java runtimes are shared launcher-wide (Vanilla mode and 1.8.9 use the same folder)
                Runtime = Path.Combine(Os.NelianData, "runtime")
            };
            var launcher = new MinecraftLauncher(path);

            status?.Report(string.Format(LanguageManager.Get("Main.PreparingMinecraft"), BaseVersion));
            ClientOverlay.UseOwnCopy(BaseVersion);
            // offline: keeps going with the installed 1.21.11 instead of failing on Mojang's version list
            await LocalVersions.TryInstallAsync(launcher, BaseVersion);

            string jar = await ClientOverlay.PrepareOrLegacyAsync(RuntimePath, LegacyPath,
                () => EnsureClientAsync(status), () => JavaAsync(path, option), status);
            if (!File.Exists(CeleritasPath))
                await EnsureClientAsync(status);

            // per-launch version: inherits everything from vanilla, but runs the Nelian jar
            string dir = Path.Combine(path.Versions, versionId);
            Directory.CreateDirectory(dir);
            var json = new Dictionary<string, object>
            {
                ["id"] = versionId,
                ["inheritsFrom"] = BaseVersion,
                ["jar"] = versionId,
                ["type"] = "release",
                ["mainClass"] = "net.minecraft.client.main.Main",
                // Celeritas next to the Nelian jar on the classpath (no url: CmlLib uses the local file)
                ["libraries"] = new object[] { new Dictionary<string, object> { ["name"] = CeleritasLibrary } }
            };
            await File.WriteAllTextAsync(Path.Combine(dir, versionId + ".json"), JsonSerializer.Serialize(json));
            File.Copy(jar, Path.Combine(dir, versionId + ".jar"), true);
            string celeritasLib = Path.Combine(path.Library, "org", "taumc", "celeritas", "nelian", "celeritas-nelian.jar");
            Directory.CreateDirectory(Path.GetDirectoryName(celeritasLib)!);
            File.Copy(CeleritasPath, celeritasLib, true);

            // BuildProcessAsync does not install, so CmlLib never "repairs" the jar back to vanilla
            // local versions only: works offline (everything it needs was just written or installed)
            return await LocalVersions.Launcher(path).BuildProcessAsync(versionId, option);
        }

        /// <summary>The Java that makes the client jar: the one picked for the game, Nelian's JDK, or the one CmlLib just installed.</summary>
        private static async Task<string> JavaAsync(MinecraftPath path, MLaunchOption option)
        {
            if (option.JavaPath != null)
                return option.JavaPath;
            if (Nelian.Services.Java.JavaUtil.GetJavawPath() is { } own)
                return own;
            var local = LocalVersions.Launcher(path);
            return local.GetJavaPath(await local.GetVersionAsync(BaseVersion))
                ?? throw new FileNotFoundException(LanguageManager.Get("Main.JavaMissing"));
        }

        private static Task<string> Sha256Async(string file) => Task.Run(() =>
        {
            using var sha = SHA256.Create();
            using var stream = File.OpenRead(file);
            return Convert.ToHexString(sha.ComputeHash(stream));
        });
    }
}

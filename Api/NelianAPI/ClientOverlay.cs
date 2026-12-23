using System.Diagnostics;
using System.IO.Compression;
using System.Security.Cryptography;
using System.Text.Json;
using Nelian.Platform;
using Nelian.Services;
using Nelian.Services.Java;
using Nelian.Services.LogService;
using Nelian.Services.UI.LanguageService;

namespace Nelian.Api.NelianAPI
{
    /// <summary>
    /// Nelian Client is published as an "overlay": Nelian's own files plus patches, with no Minecraft code or
    /// assets in it. This class makes the jar the game runs from it, on the player's machine:
    /// <list type="number">
    /// <item>the vanilla client jar of that version comes from versions/ in .minecraft, or from Mojang when it is
    ///       missing (it is only read, never changed); other Mojang files the overlay names (mappings, a second
    ///       version's textures, two sounds) come from Mojang too. All are checked by SHA-1;</item>
    /// <item>the overlay (a runnable jar, see E:\Projects\Nelian\Overlay) applies its patches with the player's
    ///       Java and writes the finished jar into <see cref="Dir"/>;</item>
    /// <item>the finished jar must have the SHA-256 the overlay was built with. That is checked again before every
    ///       launch, so a changed or broken jar is never started but made again.</item>
    /// </list>
    /// The overlay itself is checked against the hash on the server when it is downloaded.
    /// </summary>
    internal static class ClientOverlay
    {
        /// <summary>Finished client jars and Mojang files that have no place in .minecraft.</summary>
        private static string Dir => Path.Combine(Os.NelianData, "clients");

        private const string VersionManifest = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
        private const string AssetServer = "https://resources.download.minecraft.net/";

        private static readonly HttpClient Http = new() { Timeout = TimeSpan.FromMinutes(10) };
        private static readonly SemaphoreSlim Gate = new(1, 1);

        /// <summary>The verified client jar for this overlay, made first when needed.</summary>
        /// <param name="java">Any Java 8 or newer.</param>
        public static async Task<string> PrepareAsync(string overlay, string java, IProgress<string>? status = null)
        {
            await Gate.WaitAsync();
            try
            {
                return await Task.Run(() => Prepare(overlay, java, status));
            }
            finally { Gate.Release(); }
        }

        private static async Task<string> Prepare(string overlay, string java, IProgress<string>? status)
        {
            var (info, objects) = Read(overlay);
            string version = info["minecraft"], expected = info["output.sha256"];
            string output = Path.Combine(Dir, $"{version}-{expected[..16]}.jar");
            if (File.Exists(output))
            {
                if (Same(Sha256(output), expected))
                    return output;
                Logger.LogWarning($"{Path.GetFileName(output)} was changed or is damaged; making it again.");
                File.Delete(output);
            }

            var sw = Stopwatch.StartNew();
            Directory.CreateDirectory(Dir);
            status?.Report(LanguageManager.GetFormatted("Main.PreparingMinecraft", version));
            var args = new List<string> { "--base", await VanillaJarAsync(version, info["base.sha1"], true) };
            if (info.TryGetValue("mappings.sha1", out string? mappings))
            {
                args.Add("--mappings");
                args.Add(await MojangFileAsync(Path.Combine(Dir, "vanilla", version + "-mappings.txt"), version, "client_mappings", mappings));
            }
            foreach (string v in info.GetValueOrDefault("sources", "").Split(' ', StringSplitOptions.RemoveEmptyEntries))
            {
                status?.Report(LanguageManager.GetFormatted("Main.PreparingMinecraft", v));
                args.Add("--source");
                args.Add(v + "=" + await VanillaJarAsync(v, info[$"source.{v}.sha1"], false));
            }
            if (objects.Count > 0)
            {
                string store = Path.Combine(Os.MinecraftDir, "assets", "objects");
                foreach (string hash in objects)
                {
                    string file = Path.Combine(store, hash[..2], hash);
                    if (!File.Exists(file) || !Same(Sha1(file), hash))
                        await DownloadAsync($"{AssetServer}{hash[..2]}/{hash}", file, hash);
                }
                args.Add("--objects");
                args.Add(store);
            }

            status?.Report(LanguageManager.Get("Main.BuildingClient"));
            await RunAsync(java, overlay, args, output);
            if (!Same(Sha256(output), expected))
            {
                File.Delete(output);
                throw new InvalidOperationException(LanguageManager.Get("Splash.HashVerificationFailed"));
            }
            Logger.LogInfo($"Nelian Client {version} made from the vanilla jar in {sw.ElapsedMilliseconds} ms.");

            // clients made from older overlays (one that is still running stays until the next time)
            foreach (string old in Directory.EnumerateFiles(Dir, version + "-*.jar"))
                if (!Same(old, output))
                    try { File.Delete(old); } catch (Exception ex) { Logger.LogWarning($"Old client jar stays for now: {ex.Message}"); }
            return output;
        }

        /// <summary>overlay.properties, and the asset server files (SHA-1) in objects.txt.</summary>
        private static (Dictionary<string, string> Info, List<string> Objects) Read(string overlay)
        {
            using var zip = ZipFile.OpenRead(overlay);
            string[] Lines(string name)
            {
                var entry = zip.GetEntry(name);
                if (entry == null) return Array.Empty<string>();
                using var r = new StreamReader(entry.Open());
                return r.ReadToEnd().Split('\n', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries);
            }

            var info = Lines("overlay.properties").Select(l => l.Split('=', 2)).Where(p => p.Length == 2).ToDictionary(p => p[0], p => p[1]);
            if (info.GetValueOrDefault("format") != "1")
                throw new InvalidOperationException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.NewerLauncher"));
            var objects = Lines("objects.txt").Select(l => l.Split('\t')[1]).ToList();
            // these become file names
            if (!Version.TryParse(info["minecraft"], out _) || objects.Any(h => h.Length != 40 || !h.All(Uri.IsHexDigit)))
                throw new InvalidDataException(Path.GetFileName(overlay));
            return (info, objects);
        }

        /// <summary>
        /// Mojang's client jar: the player's own in .minecraft/versions when it is the original one. When there is
        /// none, <paramref name="install"/> puts it there (jar and version json, like any launcher would); a jar
        /// somebody has changed is left alone and the original goes into our own folder.
        /// </summary>
        private static async Task<string> VanillaJarAsync(string version, string sha1, bool install)
        {
            string folder = Path.Combine(Os.MinecraftDir, "versions", version);
            string jar = Path.Combine(folder, version + ".jar"), own = Path.Combine(Dir, "vanilla", version + ".jar");
            bool exists = File.Exists(jar);
            if (exists && Same(Sha1(jar), sha1))
                return jar;
            if (File.Exists(own) && Same(Sha1(own), sha1))
                return own;
            if (exists)
                Logger.LogWarning($"versions/{version}/{version}.jar is not Mojang's original file; Nelian uses its own copy.");
            if (exists || !install)
                return await MojangFileAsync(own, version, "client", sha1);

            string json = Path.Combine(folder, version + ".json");
            if (!File.Exists(json))
            {
                var (url, hash) = await VersionJsonAsync(version);
                await DownloadAsync(url, json, hash);
            }
            return await MojangFileAsync(jar, version, "client", sha1);
        }

        /// <summary>Before a version is installed into .minecraft: gives it the jar we already have instead of a second download.</summary>
        public static void UseOwnCopy(string version)
        {
            string jar = Path.Combine(Os.MinecraftDir, "versions", version, version + ".jar"), own = Path.Combine(Dir, "vanilla", version + ".jar");
            if (File.Exists(jar) || !File.Exists(own))
                return;
            try
            {
                Directory.CreateDirectory(Path.GetDirectoryName(jar)!);
                File.Move(own, jar);
            }
            catch (Exception ex) { Logger.LogWarning($"{version}.jar: {ex.Message}"); }
        }

        /// <summary>A file from the "downloads" of a version json. The overlay says which one it was made for.</summary>
        private static async Task<string> MojangFileAsync(string file, string version, string download, string sha1)
        {
            if (File.Exists(file) && Same(Sha1(file), sha1))
                return file;
            var (jsonUrl, _) = await VersionJsonAsync(version);
            using var json = JsonDocument.Parse(await Http.GetStringAsync(jsonUrl));
            var d = json.RootElement.GetProperty("downloads").GetProperty(download);
            if (!Same(d.GetProperty("sha1").GetString()!, sha1))
                throw new InvalidOperationException(Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.MojangFileChanged", version));
            await DownloadAsync(d.GetProperty("url").GetString()!, file, sha1);
            return file;
        }

        private static async Task<(string Url, string Sha1)> VersionJsonAsync(string version)
        {
            using var manifest = JsonDocument.Parse(await Http.GetStringAsync(VersionManifest));
            foreach (var v in manifest.RootElement.GetProperty("versions").EnumerateArray())
                if (v.GetProperty("id").GetString() == version)
                    return (v.GetProperty("url").GetString()!, v.GetProperty("sha1").GetString()!);
            throw new InvalidOperationException(Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.NotInMojangList", version));
        }

        private static async Task DownloadAsync(string url, string file, string sha1)
        {
            Directory.CreateDirectory(Path.GetDirectoryName(file)!);
            string temp = file + ".download";
            try
            {
                await using (var src = await Http.GetStreamAsync(url))
                await using (var dst = File.Create(temp))
                    await src.CopyToAsync(dst);
                if (!Same(Sha1(temp), sha1))
                    throw new InvalidOperationException(LanguageManager.Get("Splash.HashVerificationFailed"));
                File.Move(temp, file, true);
            }
            finally
            {
                try { File.Delete(temp); } catch { }
            }
        }

        private static async Task RunAsync(string java, string overlay, List<string> args, string output)
        {
            var psi = new ProcessStartInfo(java)
            {
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
                WorkingDirectory = Dir
            };
            foreach (string a in new[] { "-Xmx1G", "-cp", overlay, "nelian.overlay.Main" }.Concat(args).Concat(new[] { "--out", output }))
                psi.ArgumentList.Add(a);

            using var p = Process.Start(psi) ?? throw new InvalidOperationException(java);
            Task<string> text = p.StandardOutput.ReadToEndAsync(), errors = p.StandardError.ReadToEndAsync();
            using var limit = new CancellationTokenSource(TimeSpan.FromMinutes(5));
            try { await p.WaitForExitAsync(limit.Token); }
            catch (OperationCanceledException)
            {
                try { p.Kill(true); } catch { }
                throw new TimeoutException(LanguageManager.Get("Main.BuildingClientFailed"));
            }
            await text;
            if (p.ExitCode == 0 && File.Exists(output))
                return;
            foreach (string line in (await errors).Split('\n', StringSplitOptions.RemoveEmptyEntries).Take(12))
                Logger.LogError("Client build: " + line.TrimEnd());
            throw new InvalidOperationException(LanguageManager.Get("Main.BuildingClientFailed"));
        }

        // ------------------------------------------------------------------ older full jars

        /// <summary>
        /// Launchers up to 8.1.43 kept a complete client jar (Minecraft included) as *.runtime. It is still played
        /// when the overlay cannot be downloaded or built (first start after the update without internet), and
        /// deleted once the overlay has worked.
        /// </summary>
        public static async Task<string> PrepareOrLegacyAsync(string overlay, string legacy, Func<Task> download, Func<Task<string>> java, IProgress<string>? status)
        {
            try
            {
                // updates come from the splash question; Play only downloads what is missing
                if (!File.Exists(overlay))
                    await download();
                string jar = await PrepareAsync(overlay, await java(), status);
                if (File.Exists(legacy))
                {
                    try { File.Delete(legacy); Logger.LogInfo($"{Path.GetFileName(legacy)} (old full client jar) removed."); }
                    catch (Exception ex) { Logger.LogWarning($"{Path.GetFileName(legacy)}: {ex.Message}"); }
                }
                return jar;
            }
            catch (Exception ex) when (File.Exists(legacy))
            {
                Logger.LogError($"Client overlay: {ex.Message}; starting the client installed before.");
                return legacy;
            }
        }

        // ------------------------------------------------------------------ helpers

        private static bool Same(string a, string b) => string.Equals(a, b, StringComparison.OrdinalIgnoreCase);

        private static string Sha1(string file)
        {
            using var s = File.OpenRead(file);
            return Convert.ToHexString(SHA1.HashData(s));
        }

        private static string Sha256(string file)
        {
            using var s = File.OpenRead(file);
            return Convert.ToHexString(SHA256.HashData(s));
        }
    }
}

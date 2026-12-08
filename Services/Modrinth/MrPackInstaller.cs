using System.Security.Cryptography;
using Nelian.Services.UI.LanguageService;
using System.IO.Compression;
using System.Text.Json;

namespace Nelian.Services.Modrinth
{
    public static class MrPackInstaller
    {
        private const int MaxParallelDownloads = 8;
        private const int ProgressThrottleMs = 150;

        private static readonly HttpClient Http = CreateClient();
        private static readonly string[] Prefixes = { "overrides/", "client-overrides/" };

        private static HttpClient CreateClient()
        {
            var handler = new SocketsHttpHandler
            {
                MaxConnectionsPerServer = MaxParallelDownloads,
                PooledConnectionLifetime = TimeSpan.FromMinutes(5),
                AutomaticDecompression = System.Net.DecompressionMethods.All
            };
            return new HttpClient(handler) { Timeout = TimeSpan.FromMinutes(30) };
        }

        private static string CleanName(string? name)
        {
            if (string.IsNullOrWhiteSpace(name))
                return "Modpack";

            var bad = Path.GetInvalidFileNameChars();
            string s = new string(name.Where(c => !bad.Contains(c)).ToArray()).Trim();

            while (s.Contains("  "))
                s = s.Replace("  ", " ");

            return s.Length == 0 ? "Modpack" : s;
        }

        private static string SafePath(string root, string relative)
        {
            string rootFull = Path.GetFullPath(root);
            string full = Path.GetFullPath(Path.Combine(rootFull, relative));

            if (!full.StartsWith(rootFull + Path.DirectorySeparatorChar, StringComparison.OrdinalIgnoreCase))
                throw new InvalidDataException(LanguageManager.GetFormatted("Modrinth.InvalidPackPath", relative));

            return full;
        }

        private static void Report(Action<string, int, int>? cb, string status, int value) =>
            cb?.Invoke(status, Math.Clamp(value, 0, 100), 100);

        public static bool ReadIndex(string mrpackPath, out ModrinthIndex? index, out string? error)
        {
            index = null;
            error = null;

            try
            {
                using var zip = ZipFile.OpenRead(mrpackPath);
                var entry = zip.GetEntry("modrinth.index.json");

                if (entry == null)
                {
                    error = LanguageManager.Get("Modrinth.PackIndexMissing");
                    return false;
                }

                using var reader = new StreamReader(entry.Open());
                index = JsonSerializer.Deserialize<ModrinthIndex>(reader.ReadToEnd());

                if (index == null)
                {
                    error = LanguageManager.Get("Modrinth.PackIndexUnreadable");
                    return false;
                }

                return true;
            }
            catch (Exception ex)
            {
                error = ex.Message;
                return false;
            }
        }

        public static async Task<bool> InstallAsync(string mrpackPath, Action<string, int, int>? onProgress = null, string? iconUrl = null)
        {
            if (!File.Exists(mrpackPath))
                throw new FileNotFoundException(LanguageManager.Get("Modrinth.PackFileMissing"), mrpackPath);

            Report(onProgress, "Paket okunuyor", 0);

            if (!ReadIndex(mrpackPath, out var index, out var error) || index == null)
                throw new InvalidDataException(error);

            string mcVersion = index.Dependencies?.Minecraft ?? "Unknown";
            string loader = "unknown";
            string loaderVersion = "unknown";

            if (!string.IsNullOrEmpty(index.Dependencies?.FabricLoader))
            {
                loader = "fabric";
                loaderVersion = index.Dependencies.FabricLoader;
            }
            else if (!string.IsNullOrEmpty(index.Dependencies?.NeoForge))
            {
                loader = "neoforge";
                loaderVersion = index.Dependencies.NeoForge;
            }
            else if (!string.IsNullOrEmpty(index.Dependencies?.Forge))
            {
                loader = "forge";
                loaderVersion = index.Dependencies.Forge;
            }
            else if (!string.IsNullOrEmpty(index.Dependencies?.QuiltLoader))
            {
                loader = "quilt";
                loaderVersion = index.Dependencies.QuiltLoader;
            }

            string baseName = CleanName(index.Name ?? index.VersionId);
            string name = baseName;
            int counter = 1;
            var existing = InstanceManager.GetAll();

            while (existing.Any(i => i.Name == name))
                name = $"{baseName} ({counter++})";

            Report(onProgress, LanguageManager.Get("Modrinth.CreatingInstance"), 5);
            var instance = InstanceManager.Create(name, mcVersion, loader, loaderVersion);

            try
            {
                Report(onProgress, "Loader kuruluyor", 10);

                string versionId = loader switch
                {
                    "fabric" => await FabricInstaller.InstallAsync(instance.Path, mcVersion, loaderVersion),
                    "forge" => await ForgeInstaller.InstallAsync(instance.Path, mcVersion, loaderVersion),
                    "neoforge" => await NeoForgeInstaller.InstallAsync(instance.Path, mcVersion, loaderVersion),
                    _ => mcVersion
                };

                instance.VersionId = versionId;
                if (await SaveIconAsync(iconUrl, instance.Path))
                    instance.Icon = InstanceManager.IconFile;
                InstanceManager.SaveInstance(instance);

                Report(onProgress, "Loader kuruldu", 30);

                await DownloadFilesAsync(index, instance.Path, onProgress);
                await Task.Run(() => CopyOverrides(mrpackPath, instance.Path, onProgress));

                Report(onProgress, LanguageManager.Get("Modrinth.InstallComplete"), 100);
                return true;
            }
            catch
            {
                try { InstanceManager.Delete(instance.Name); } catch { }
                throw;
            }
        }

        /// <summary>Saves the modpack's Modrinth icon next to the instance; failures are ignored.</summary>
        private static async Task<bool> SaveIconAsync(string? url, string folder)
        {
            if (string.IsNullOrWhiteSpace(url) || !Uri.TryCreate(url, UriKind.Absolute, out var uri) || uri.Scheme != Uri.UriSchemeHttps)
                return false;
            try
            {
                using var cts = new CancellationTokenSource(TimeSpan.FromSeconds(20));
                byte[] data = await Http.GetByteArrayAsync(uri, cts.Token);
                if (data.Length == 0 || data.Length > InstanceManager.MaxIconBytes)
                    return false;
                await File.WriteAllBytesAsync(Path.Combine(folder, InstanceManager.IconFile), data);
                return true;
            }
            catch
            {
                return false;
            }
        }

        private static async Task DownloadFilesAsync(ModrinthIndex index, string root, Action<string, int, int>? onProgress)
        {
            // server-only files (env.client "unsupported") are not installed on the client
            var files = index.Files?.Where(f => f.Downloads != null && f.Downloads.Count > 0
                            && !string.Equals(f.Env?.Client, "unsupported", StringComparison.OrdinalIgnoreCase)).ToList()
                        ?? new List<ModrinthFile>();

            if (files.Count == 0)
                return;

            long total = files.Sum(f => (long)f.FileSize);
            long[] fileProgress = new long[files.Count];
            int completedCount = 0;

            int lastPct = -1;
            long lastTick = 0;
            object progressLock = new();

            void ReportProgress(bool force = false)
            {
                long now = Environment.TickCount64;
                long sum;
                int done;
                int pct;

                lock (progressLock)
                {
                    if (!force && now - lastTick < ProgressThrottleMs)
                        return;
                    lastTick = now;

                    sum = 0;
                    for (int j = 0; j < fileProgress.Length; j++)
                        sum += Interlocked.Read(ref fileProgress[j]);

                    done = Volatile.Read(ref completedCount);
                    pct = Pct(sum, total, done, files.Count);

                    if (!force && pct == lastPct && done < files.Count)
                        return;

                    lastPct = pct;
                }

                Report(onProgress, $"Dosyalar indiriliyor {done}/{files.Count}", pct);
            }

            using var semaphore = new SemaphoreSlim(MaxParallelDownloads, MaxParallelDownloads);

            var tasks = new List<Task>(files.Count);
            for (int i = 0; i < files.Count; i++)
            {
                int idx = i;
                tasks.Add(Task.Run(async () =>
                {
                    var file = files[idx];
                    await semaphore.WaitAsync();
                    try
                    {
                        string target = SafePath(root, file.Path);
                        Directory.CreateDirectory(Path.GetDirectoryName(target)!);

                        bool ok = false;
                        foreach (string url in file.Downloads)
                        {
                            // .mrpack files can come from anywhere: only HTTPS, and only content matching the pack's hash
                            if (!Uri.TryCreate(url, UriKind.Absolute, out var uri) || uri.Scheme != Uri.UriSchemeHttps)
                                continue;
                            try
                            {
                                Interlocked.Exchange(ref fileProgress[idx], 0);
                                await DownloadFileAsync(uri, target, file.Hashes, n =>
                                {
                                    Interlocked.Add(ref fileProgress[idx], (long)n);
                                    ReportProgress();
                                });
                                ok = true;
                                break;
                            }
                            catch
                            {
                                try { File.Delete(target); } catch { }
                            }
                        }

                        if (!ok)
                            throw new IOException(LanguageManager.GetFormatted("Modrinth.FileDownloadFailed", file.Path));

                        Interlocked.Increment(ref completedCount);
                        ReportProgress(force: true);
                    }
                    finally
                    {
                        semaphore.Release();
                    }
                }));
            }

            await Task.WhenAll(tasks);
        }

        private static async Task DownloadFileAsync(Uri url, string target, ModrinthHashes? hashes, Action<int> onChunk)
        {
            // the format requires sha1 and sha512; prefer the stronger one
            string? expected = hashes?.Sha512;
            var algorithm = HashAlgorithmName.SHA512;
            if (string.IsNullOrWhiteSpace(expected))
            {
                expected = hashes?.Sha1;
                algorithm = HashAlgorithmName.SHA1;
            }
            if (string.IsNullOrWhiteSpace(expected))
                throw new InvalidDataException("missing hash");

            using var res = await Http.GetAsync(url, HttpCompletionOption.ResponseHeadersRead);
            res.EnsureSuccessStatusCode();

            using var hash = IncrementalHash.CreateHash(algorithm);
            await using (var src = await res.Content.ReadAsStreamAsync())
            await using (var dst = File.Create(target))
            {
                var buffer = new byte[81920];
                int n;

                while ((n = await src.ReadAsync(buffer)) > 0)
                {
                    hash.AppendData(buffer, 0, n);
                    await dst.WriteAsync(buffer.AsMemory(0, n));
                    onChunk(n);
                }
            }

            if (!Convert.ToHexString(hash.GetHashAndReset()).Equals(expected.Trim(), StringComparison.OrdinalIgnoreCase))
                throw new InvalidDataException("hash mismatch");
        }

        private static int Pct(long bytes, long total, int completed, int count)
        {
            double fraction = total > 0
                ? Math.Min(1.0, (double)bytes / total)
                : (double)completed / Math.Max(1, count);
            return 30 + (int)(fraction * 60);
        }

        private static void CopyOverrides(string mrpackPath, string root, Action<string, int, int>? onProgress)
        {
            using var zip = ZipFile.OpenRead(mrpackPath);

            var entries = zip.Entries
                .Where(e => !e.FullName.EndsWith("/") && Prefixes.Any(p => e.FullName.StartsWith(p)))
                .ToList();

            for (int i = 0; i < entries.Count; i++)
            {
                var entry = entries[i];
                string prefix = Prefixes.First(p => entry.FullName.StartsWith(p));
                string target = SafePath(root, entry.FullName.Substring(prefix.Length));

                Directory.CreateDirectory(Path.GetDirectoryName(target)!);
                entry.ExtractToFile(target, true);

                Report(onProgress, LanguageManager.GetFormatted("Modrinth.CopyingOverrides", i + 1, entries.Count), 90 + 9 * (i + 1) / entries.Count);
            }
        }
    }
}
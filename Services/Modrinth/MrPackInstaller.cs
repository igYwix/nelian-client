using System.Security.Cryptography;
using Nelian.Services.UI.LanguageService;
using System.IO.Compression;
using System.Text.Json;
using Nelian.Services.LogService;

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

        /// <summary>The pack's name for a question: one short line, without characters that could reorder or hide text.</summary>
        public static string DisplayName(ModrinthIndex index)
        {
            string s = new string(CleanName(index.Name ?? index.VersionId)
                .Where(c => char.GetUnicodeCategory(c) is not (System.Globalization.UnicodeCategory.Format
                    or System.Globalization.UnicodeCategory.Control or System.Globalization.UnicodeCategory.LineSeparator
                    or System.Globalization.UnicodeCategory.ParagraphSeparator)).ToArray()).Trim();
            return s.Length == 0 ? "Modpack" : s.Length <= 80 ? s : s[..79] + "…";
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

            Report(onProgress, LanguageManager.Get("Modrinth.ReadingPack"), 0);

            if (!ReadIndex(mrpackPath, out var index, out var error) || index == null)
                throw new InvalidDataException(error);

            // ask before anything is created: files from outside Modrinth and code in the overrides
            var plan = Plan(mrpackPath, index);
            if (plan.Unverified.Count > 0)
            {
                var choice = await PackSafety.AskPackAsync(LanguageManager.Get("Safety.PackTitle"),
                    LanguageManager.GetFormatted("Safety.PackIntro", CleanName(index.Name ?? index.VersionId)),
                    plan.Unverified);
                if (choice == PackSafety.Decision.Cancel)
                    throw new PackSafety.DeclinedException();
                if (choice == PackSafety.Decision.Skip)
                {
                    // install the rest of the pack, without the files that were listed
                    plan.Files.RemoveAll(f => f.Unverified);
                    plan.Overrides.RemoveAll(o => o.Unverified);
                    Logger.LogInfo($"mrpack: installing without {plan.Unverified.Count} unverified file(s)");
                }
            }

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

            // these go into loader download URLs and version folder names
            foreach (string v in new[] { mcVersion, loaderVersion })
                if (v != "unknown" && !System.Text.RegularExpressions.Regex.IsMatch(v, @"^[A-Za-z0-9][A-Za-z0-9._+-]{0,63}$"))
                    throw new InvalidDataException(LanguageManager.GetFormatted("Modrinth.InvalidPackPath", v));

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
                Report(onProgress, LanguageManager.Get("Modrinth.InstallingLoader"), 10);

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

                Report(onProgress, LanguageManager.Get("Modrinth.LoaderInstalled"), 30);

                await DownloadFilesAsync(plan.Files, instance.Path, onProgress);
                await Task.Run(() => CopyOverrides(mrpackPath, instance.Path, plan.Overrides, onProgress));

                Report(onProgress, LanguageManager.Get("Modrinth.InstallComplete"), 100);
                _ = ForgeSupport.AskAsync();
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

        /// <summary>A file of the pack's index to download: where it goes and the addresses to try, in order.</summary>
        private sealed record PlannedFile(string Path, string Target, List<Uri> Urls, ModrinthFile Source, bool Unverified);

        private sealed record InstallPlan(List<PlannedFile> Files, List<(string Entry, string Relative, bool Unverified)> Overrides, List<string> Unverified);

        /// <summary>
        /// Checks every path of the pack before anything is written. Invalid paths fail the install;
        /// paths over the launcher's own files (<see cref="PackSafety.IsReserved"/>) are skipped. Collects
        /// what the user must confirm: downloads from outside Modrinth and code shipped in the overrides.
        /// </summary>
        private static InstallPlan Plan(string mrpackPath, ModrinthIndex index)
        {
            var unverified = new List<string>();
            var files = new List<PlannedFile>();

            // server-only files (env.client "unsupported") are not installed on the client
            foreach (var f in index.Files ?? new List<ModrinthFile>())
            {
                if (f.Downloads == null || f.Downloads.Count == 0
                    || string.Equals(f.Env?.Client, "unsupported", StringComparison.OrdinalIgnoreCase))
                    continue;

                string[] seg = PackSafety.Segments(f.Path)
                    ?? throw new InvalidDataException(LanguageManager.GetFormatted("Modrinth.InvalidPackPath", f.Path));
                string rel = string.Join('/', seg);
                if (PackSafety.IsReserved(seg))
                {
                    Logger.LogWarning($"mrpack: skipped {rel} (launcher file)");
                    continue;
                }

                // only HTTPS; when Modrinth's CDN has the file, never fall back to another host unasked
                var urls = f.Downloads
                    .Select(u => Uri.TryCreate(u, UriKind.Absolute, out var uri) && uri.Scheme == Uri.UriSchemeHttps ? uri : null)
                    .Where(u => u != null).Select(u => u!)
                    .ToList();
                bool outside = false;
                if (urls.Any(PackSafety.IsTrusted))
                    urls = urls.Where(PackSafety.IsTrusted).ToList();
                else if (urls.Count > 0)
                {
                    outside = true;
                    unverified.Add($"{rel}  ({LanguageManager.GetFormatted("Safety.From", string.Join(", ", urls.Select(u => u.IdnHost).Distinct()))})");
                }

                files.Add(new PlannedFile(rel, string.Join(Path.DirectorySeparatorChar, seg), urls, f, outside));
            }

            var overrides = new List<(string, string, bool)>();
            using (var zip = ZipFile.OpenRead(mrpackPath))
            {
                foreach (var e in zip.Entries)
                {
                    string? prefix = Prefixes.FirstOrDefault(p => e.FullName.StartsWith(p, StringComparison.Ordinal));
                    if (prefix == null || e.FullName.EndsWith('/'))
                        continue;

                    string[] seg = PackSafety.Segments(e.FullName[prefix.Length..])
                        ?? throw new InvalidDataException(LanguageManager.GetFormatted("Modrinth.InvalidPackPath", e.FullName));
                    string rel = string.Join('/', seg);
                    if (PackSafety.IsReserved(seg))
                    {
                        Logger.LogWarning($"mrpack: skipped {e.FullName} (launcher file)");
                        continue;
                    }
                    bool code = PackSafety.IsCode(seg);
                    if (code)
                        unverified.Add($"{rel}  ({LanguageManager.Get("Safety.InPack")})");
                    overrides.Add((e.FullName, string.Join(Path.DirectorySeparatorChar, seg), code));
                }
            }

            return new InstallPlan(files, overrides, unverified.Distinct().ToList());
        }

        private static async Task DownloadFilesAsync(List<PlannedFile> files, string root, Action<string, int, int>? onProgress)
        {
            if (files.Count == 0)
                return;

            long total = files.Sum(f => (long)f.Source.FileSize);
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

                Report(onProgress, LanguageManager.GetFormatted("Modrinth.DownloadingFiles", done, files.Count), pct);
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
                        string target = SafePath(root, file.Target);
                        Directory.CreateDirectory(Path.GetDirectoryName(target)!);

                        bool ok = false;
                        // hosts outside Modrinth were confirmed in Plan; the content must still match the pack's hash
                        foreach (Uri uri in file.Urls)
                        {
                            try
                            {
                                Interlocked.Exchange(ref fileProgress[idx], 0);
                                await DownloadFileAsync(uri, target, file.Source.Hashes, n =>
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
                throw new InvalidDataException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.NoChecksum"));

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
                throw new InvalidDataException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.Checksum"));
        }

        private static int Pct(long bytes, long total, int completed, int count)
        {
            double fraction = total > 0
                ? Math.Min(1.0, (double)bytes / total)
                : (double)completed / Math.Max(1, count);
            return 30 + (int)(fraction * 60);
        }

        /// <summary>Copies the overrides checked in <see cref="Plan"/> (client-overrides after overrides, so they win).</summary>
        private static void CopyOverrides(string mrpackPath, string root, List<(string Entry, string Relative, bool Unverified)> entries,
            Action<string, int, int>? onProgress)
        {
            using var zip = ZipFile.OpenRead(mrpackPath);

            for (int i = 0; i < entries.Count; i++)
            {
                var entry = zip.GetEntry(entries[i].Entry)
                    ?? throw new InvalidDataException(LanguageManager.GetFormatted("Modrinth.InvalidPackPath", entries[i].Entry));
                string target = SafePath(root, entries[i].Relative);

                Directory.CreateDirectory(Path.GetDirectoryName(target)!);
                entry.ExtractToFile(target, true);

                Report(onProgress, LanguageManager.GetFormatted("Modrinth.CopyingOverrides", i + 1, entries.Count), 90 + 9 * (i + 1) / entries.Count);
            }
        }
    }
}
using Nelian.Helper;
using Nelian.Platform;
using Nelian.Services.LogService;
using Nelian.Services.UI.LanguageService;
using System.Diagnostics;
using System.Net;
using System.Security.Cryptography;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace Nelian.Services.UpdateService
{
    public static class UpdateManager
    {
        private static string _expectedHash;
        public static string ExpectedHash => _expectedHash;
        public static bool LastCheckFailed { get; private set; }

        private static readonly string MANIFEST_URL = NelianNetworks.GetManifestLink();
        private static readonly string HASH_CHECK_URL = NelianNetworks.GetClientHashLink();
        private static readonly string CLIENT_DOWNLOAD_URL = NelianNetworks.GetClientOverlayLink();
        private static readonly string UPDATER_DOWNLOAD_URL = NelianNetworks.GetUpdaterLink();

        private static readonly TimeSpan CacheTtl = TimeSpan.FromMinutes(5);

        private static readonly HttpClient _http = BuildClient(TimeSpan.FromSeconds(30));
        private static readonly HttpClient _dl = BuildClient(TimeSpan.FromMinutes(5));
        private static readonly SemaphoreSlim _lock = new(1, 1);   // _cache and its file
        // one request at a time per address; different addresses never wait for each other (the splash's update check
        // used to stand behind the home page's changelog)
        private static readonly System.Collections.Concurrent.ConcurrentDictionary<string, SemaphoreSlim> _urlLocks = new();
        private static readonly Dictionary<string, CacheEntry> _cache = new();
        private static bool _diskLoaded;
        private static bool _repoOk;
        private static DateTime _repoCheckedAt = DateTime.MinValue;

        private static string ProgramFilesRoot => Os.InstallRoot;

        private static string TempFolder => Path.Combine(
            Os.AppData,
            "Microsoft", "Game", "Nelian", "temp");

        private static string DiskCachePath => Path.Combine(TempFolder, "httpcache.json");
        private static string LocalManifestPath => Path.Combine(Os.LauncherRoot, "manifest.json");
        /// <summary>The 1.8.9 client overlay (Nelian without Minecraft; <see cref="Nelian.Api.NelianAPI.ClientOverlay"/> makes the game jar from it).</summary>
        public static string LocalClientPath => Path.Combine(ProgramFilesRoot, "Nelian-1.8.9.overlay");
        /// <summary>The complete client jar that launchers up to 8.1.43 installed.</summary>
        public static string LegacyClientPath => Path.Combine(ProgramFilesRoot, "Nelian.runtime");
        /// <summary>Nelian Setup next to the launcher ("Updater.exe" on Windows, "NelianSetup" elsewhere).</summary>
        private static string UpdaterPath => Path.Combine(Os.LauncherRoot, Os.SetupFileName);

        public static event Action<int>? ProgressChanged;

        private static HttpClient BuildClient(TimeSpan timeout)
        {
            var c = new HttpClient { Timeout = timeout };
            c.DefaultRequestHeaders.UserAgent.ParseAdd("Nelian-Client");
            return c;
        }

        private static void ReportProgress(int value) => ProgressChanged?.Invoke(value);

        private static async Task<HttpResponseMessage?> SendAsync(
            HttpClient client, string url, string? etag, HttpCompletionOption option)
        {
            string target = url;

            for (int attempt = 0; attempt < 3; attempt++)
            {
                var req = new HttpRequestMessage(HttpMethod.Get, target);
                if (etag != null)
                    req.Headers.TryAddWithoutValidation("If-None-Match", etag);

                var res = await client.SendAsync(req, option);
                if ((int)res.StatusCode != 429)
                    return res;

                TimeSpan wait = res.Headers.RetryAfter?.Delta
                    ?? (res.Headers.RetryAfter?.Date - DateTimeOffset.UtcNow)
                    ?? TimeSpan.FromSeconds(2 << attempt);
                res.Dispose();

                if (wait < TimeSpan.FromSeconds(1)) wait = TimeSpan.FromSeconds(1);
                if (wait > TimeSpan.FromSeconds(20) || attempt == 2)
                {
                    Logger.LogError($"Rate limited (429): {target}");
                    return null;
                }

                await Task.Delay(wait);
            }

            return null;
        }

        private static void LoadDiskCache()
        {
            if (_diskLoaded) return;
            _diskLoaded = true;
            try
            {
                if (!File.Exists(DiskCachePath)) return;
                var loaded = JsonSerializer.Deserialize<Dictionary<string, CacheEntry>>(
                    File.ReadAllText(DiskCachePath));
                if (loaded == null) return;
                foreach (var kv in loaded)
                    _cache[kv.Key] = kv.Value;
            }
            catch { }
        }

        private static void SaveDiskCache()
        {
            try
            {
                Directory.CreateDirectory(TempFolder);
                File.WriteAllText(DiskCachePath, JsonSerializer.Serialize(_cache));
            }
            catch { }
        }

        private static async Task<string?> GetTextAsync(string url, TimeSpan? ttl = null)
        {
            TimeSpan maxAge = ttl ?? CacheTtl;

            var gate = _urlLocks.GetOrAdd(url, _ => new SemaphoreSlim(1, 1));
            await gate.WaitAsync();
            try
            {
                CacheEntry? entry;
                await _lock.WaitAsync();
                try
                {
                    LoadDiskCache();
                    _cache.TryGetValue(url, out entry);
                }
                finally { _lock.Release(); }

                if (entry != null && DateTime.UtcNow - entry.Time < maxAge)
                    return entry.Body;

                try
                {
                    using var res = await SendAsync(_http, url, entry?.Etag, HttpCompletionOption.ResponseContentRead);

                    if (res == null)
                        return entry?.Body;

                    if (res.StatusCode == HttpStatusCode.NotModified && entry != null)
                    {
                        await StoreAsync(url, entry.Body, entry.Etag);
                        return entry.Body;
                    }

                    res.EnsureSuccessStatusCode();

                    string body = await res.Content.ReadAsStringAsync();
                    await StoreAsync(url, body, res.Headers.ETag?.Tag);
                    return body;
                }
                catch (Exception ex)
                {
                    Logger.LogError($"Fetch failed: {ex.Message}");
                    return entry?.Body;
                }
            }
            finally
            {
                gate.Release();
            }
        }

        private static async Task StoreAsync(string url, string? body, string? etag)
        {
            await _lock.WaitAsync();
            try
            {
                LoadDiskCache();
                _cache[url] = new CacheEntry { Body = body, Etag = etag, Time = DateTime.UtcNow };
                SaveDiskCache();
            }
            finally { _lock.Release(); }
        }

        /// <summary>
        /// Always asks the server (no cache, no stale copy on failure); null when the request fails.
        /// Used for the client hash on Play: a stale hash would make an outdated runtime look current.
        /// </summary>
        private static async Task<string?> GetFreshTextAsync(string url)
        {
            try
            {
                using var res = await SendAsync(_http, url, null, HttpCompletionOption.ResponseContentRead);
                if (res == null || !res.IsSuccessStatusCode)
                {
                    Logger.LogError($"Fetch failed ({(res == null ? "rate limited" : ((int)res.StatusCode).ToString())}): {url}");
                    return null;
                }

                string body = await res.Content.ReadAsStringAsync();
                await StoreAsync(url, body, res.Headers.ETag?.Tag);
                return body;
            }
            catch (Exception ex)
            {
                Logger.LogError($"Fetch failed: {url}: {ex.Message}");
                return null;
            }
        }

        private static async Task<Manifest?> GetManifestAsync()
        {
            string? json = null;
#if DEBUG
            // tests: a manifest file instead of the server's ("force-update", "min-supported")
            if (Environment.GetEnvironmentVariable("NELIAN_DEV_MANIFEST") is { Length: > 0 } dev)
                json = await File.ReadAllTextAsync(dev);
#endif
            json ??= await GetTextAsync(MANIFEST_URL);
            if (string.IsNullOrWhiteSpace(json))
                return null;
            try { return JsonSerializer.Deserialize<Manifest>(json); }
            catch { return null; }
        }

        private static Dictionary<string, string> ToMap(Manifest m) =>
            (m.files ?? new List<FileEntry>())
                .Where(x => !RuntimeFilter.IsDotNetRuntimeFile(x.path))
                .GroupBy(x => x.path)
                .ToDictionary(g => g.Key, g => g.First().sha1);

        public static async Task<bool> IsNelianRepoReachableAsync()
        {
            if (DateTime.UtcNow - _repoCheckedAt < CacheTtl)
                return _repoOk;
        if (BuildInfo.isbeta == false)
            {
                try
                {
                    using var req = new HttpRequestMessage(HttpMethod.Head, NelianNetworks.GetRepoLink());
                    using var cts = new CancellationTokenSource(TimeSpan.FromSeconds(8));
                    using var res = await _http.SendAsync(req, cts.Token);
                    _repoOk = res.IsSuccessStatusCode || (int)res.StatusCode == 429;
                }
                catch
                {
                    _repoOk = false;
                }

                _repoCheckedAt = DateTime.UtcNow;
                return _repoOk;
            }else { return _repoOk = false; }

           
        }

        public static string GetChangelog()
        {
            try
            {
                return Task.Run(GetChangelogAsync).GetAwaiter().GetResult();
            }
            catch (Exception ex)
            {
                Logger.LogError($"Failed to fetch changelog: {ex.Message}");
                return null;
            }
        }

        public static async Task<string?> GetChangelogAsync()
        {
            string? text = await GetTextAsync(NelianNetworks.GetChangelog());
            return text?.Trim();
        }

        /// <summary>
        /// Seçili dildeki changelog kayıtları (nelianclient.com/changelog.txt). Site erişilemezse
        /// entries boş, fallback GitHub'daki eski düz metnin ilk bölümü.
        /// </summary>
        public static async Task<(List<Changelog.Entry> entries, string fallback)> GetChangelogEntriesAsync(string lang, string channel, int max)
        {
            try
            {
                string? text = await GetTextAsync(NelianNetworks.GetChangelog());
                var entries = Changelog.Parse(text ?? "", lang, channel);
                if (entries.Count > 0)
                    return (entries.Take(max).ToList(), "");
            }
            catch (Exception ex)
            {
                Logger.LogError($"Failed to fetch changelog.txt: {ex.Message}");
            }

            try
            {
                string? old = await GetTextAsync(NelianNetworks.GetChangelogFallback());
                return (new List<Changelog.Entry>(), string.IsNullOrWhiteSpace(old) ? "" : GetLatestChangelog(old));
            }
            catch (Exception ex)
            {
                Logger.LogError($"Failed to fetch fallback changelog: {ex.Message}");
                return (new List<Changelog.Entry>(), "");
            }
        }

        public static string GetLatestChangelog(string changelog)
        {
            if (string.IsNullOrWhiteSpace(changelog))
                return string.Empty;

            int separatorIndex = changelog.IndexOf("---", StringComparison.Ordinal);

            if (separatorIndex >= 0)
                return changelog.Substring(0, separatorIndex).Trim();

            return changelog.Trim();
        }

        /// <summary>The launcher version on the server (manifest.json "version"), or null when it can't be read.</summary>
        public static async Task<string?> GetRemoteLauncherVersionAsync() => (await GetManifestAsync())?.version;

        /// <summary>Version in the installed launcher's manifest.json, or null.</summary>
        public static async Task<string?> GetLocalLauncherVersionAsync()
        {
            try
            {
                if (!File.Exists(LocalManifestPath))
                    return null;
                return JsonSerializer.Deserialize<Manifest>(await File.ReadAllTextAsync(LocalManifestPath))?.version;
            }
            catch
            {
                return null;
            }
        }

        /// <summary>What the server's manifest says about this launcher's version. Nothing without a connection.</summary>
        /// <param name="Force">"force-update": the launcher can't be used without this update.</param>
        /// <param name="Current">The installed version.</param>
        /// <param name="MinSupported">"min-supported" when the installed version is older than it, else null.</param>
        public sealed record Policy(bool Force, string Current, string? MinSupported);

        public static async Task<Policy> GetPolicyAsync()
        {
            string current = await GetLocalLauncherVersionAsync() ?? Nelian.Helper.BuildInfo.LauncherVersion;
            try
            {
                if (await GetManifestAsync() is { } remote)
                    return Evaluate(current, remote.version, remote.forceUpdate, remote.minSupported);
            }
            catch (Exception ex) { Logger.LogWarning("Update policy: " + ex.Message); }
            return new Policy(false, current, null);
        }

        private static Policy Evaluate(string current, string? remote, JsonElement force, string? min)
        {
            static Version? V(string? s) => Version.TryParse(s?.Trim().TrimStart('v'), out var v) ? v : null;
            // an unreadable version never locks anyone out
            if (V(current) is not { } cur)
                return new Policy(false, current, null);
            bool newer = V(remote) is { } r && cur < r; // there has to be something to update to
            bool forced = newer && (force.ValueKind == JsonValueKind.True
                || force.ValueKind == JsonValueKind.String && V(force.GetString()) is { } below && cur < below);
            return new Policy(forced, current, newer && V(min) is { } m && cur < m ? min!.Trim() : null);
        }

        public static async Task<bool> CheckLauncherUpdateAsync()
        {
            try
            {
                var remote = await GetManifestAsync();
                if (remote == null)
                {
                    LastCheckFailed = true;
                    return false;
                }

                if (!File.Exists(LocalManifestPath))
                    return true;

                var local = JsonSerializer.Deserialize<Manifest>(await File.ReadAllTextAsync(LocalManifestPath));
                if (local == null)
                    return true;

                if (remote.version != local.version)
                    return true;

                var remoteFiles = ToMap(remote);
                var localFiles = ToMap(local);

                if (remoteFiles.Count != localFiles.Count)
                    return true;

                foreach (var file in remoteFiles)
                {
                    if (!localFiles.TryGetValue(file.Key, out string? sha1))
                        return true;
                    if (!string.Equals(file.Value, sha1, StringComparison.OrdinalIgnoreCase))
                        return true;
                }

                return false;
            }
            catch
            {
                LastCheckFailed = true;
                return false;
            }
        }

        public static async Task<bool> CheckClientUpdateAsync()
        {
            try
            {
                string? remoteHash = (await GetTextAsync(HASH_CHECK_URL))?.Trim();

                if (string.IsNullOrWhiteSpace(remoteHash))
                {
                    LastCheckFailed = true;
                    return false;
                }

                _expectedHash = remoteHash;

                // not installed yet is not an update: Play downloads the selected version's runtime
                if (!File.Exists(LocalClientPath))
                    return false;

                string localHash = await CalculateFileHashAsync(LocalClientPath);
                return !string.Equals(localHash, _expectedHash, StringComparison.OrdinalIgnoreCase);
            }
            catch
            {
                LastCheckFailed = true;
                return false;
            }
        }

        public static async Task<bool> CheckUpdaterUpdateAsync()
        {
            try
            {
                var remote = await GetManifestAsync();
                var entry = remote?.files?.FirstOrDefault(x =>
                    string.Equals(x.path, Os.SetupFileName, StringComparison.OrdinalIgnoreCase));

                if (entry == null)
                    return !File.Exists(UpdaterPath);

                if (!File.Exists(UpdaterPath))
                    return true;

                string localHash = await CalculateFileSha1Async(UpdaterPath);
                return !string.Equals(localHash, entry.sha1, StringComparison.OrdinalIgnoreCase);
            }
            catch
            {
                return !File.Exists(UpdaterPath);
            }
        }

        public static async Task<UpdateCheckResult> CheckAllUpdatesAsync()
        {
      
           if (BuildInfo.isbeta == false)
            {
                LastCheckFailed = false;

                if (await CheckLauncherUpdateAsync())
                    return UpdateCheckResult.LauncherUpdate;

                if (await CheckClientUpdateAsync())
                    return UpdateCheckResult.ClientUpdate;
                return UpdateCheckResult.NoUpdate;
            }
            else {
                Debug.WriteLine("BETA ENABLED; DID NOT CHECK UPDATES");
                LastCheckFailed = false; return UpdateCheckResult.NoUpdate;
    
            }
           

        }

        public static async Task<bool> ApplyUpdaterUpdateAsync()
        {
            try
            {
                ReportProgress(10);

                var manifest = await GetManifestAsync();
                var entry = manifest?.files?.FirstOrDefault(x =>
                    string.Equals(x.path, Os.SetupFileName, StringComparison.OrdinalIgnoreCase));

                if (entry == null)
                    return false;

                Directory.CreateDirectory(TempFolder);
                string tempPath = Path.Combine(TempFolder, "Updater.tmp");

                ReportProgress(20);
                await DownloadFileWithProgressAsync(UPDATER_DOWNLOAD_URL, tempPath);
                ReportProgress(70);

                string downloadedHash = await CalculateFileSha1Async(tempPath);
                if (!string.Equals(downloadedHash, entry.sha1, StringComparison.OrdinalIgnoreCase))
                {
                    try { File.Delete(tempPath); } catch { }
                    MessageBox.Show(
                        LanguageManager.Get("Splash.HashVerificationFailed"),
                        LanguageManager.Get("Splash.Error"),
                        MessageBoxButtons.OK,
                        MessageBoxIcon.Error);
                    ReportProgress(0);
                    return false;
                }

                if (File.Exists(UpdaterPath))
                    File.Delete(UpdaterPath);
                File.Move(tempPath, UpdaterPath);

                if (!Os.IsWindows)
                {
#pragma warning disable CA1416
                    File.SetUnixFileMode(UpdaterPath, File.GetUnixFileMode(UpdaterPath)
                        | UnixFileMode.UserExecute | UnixFileMode.GroupExecute | UnixFileMode.OtherExecute);
#pragma warning restore CA1416
                }

                ReportProgress(100);
                return true;
            }
            catch (Exception ex)
            {
                MessageBox.Show(
                    LanguageManager.GetFormatted("Main.SetupUpdateFailed", Os.SetupFileName, ex.Message),
                    LanguageManager.Get("Main.UpdateErrorTitle"),
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error);
                ReportProgress(0);
                return false;
            }
        }

        public static void ApplyLauncherUpdate()
        {
            if (!File.Exists(UpdaterPath))
            {
                MessageBox.Show(
                    LanguageManager.Get("Splash.UpdaterNotFound"),
                    LanguageManager.Get("Splash.Error"),
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error);
                return;
            }

            // Nelian Setup waits for this process to exit, replaces the changed files and starts the launcher again.
            var psi = new ProcessStartInfo(UpdaterPath) { UseShellExecute = false, WorkingDirectory = Path.GetTempPath() };
            psi.ArgumentList.Add("--update");
            psi.ArgumentList.Add("--dir");
            psi.ArgumentList.Add(Os.LauncherRoot);
            psi.ArgumentList.Add("--wait");
            psi.ArgumentList.Add(Environment.ProcessId.ToString());

            try
            {
                Process.Start(psi);
            }
            catch (Exception ex)
            {
                Logger.LogError($"Starting {Os.SetupFileName} failed: {ex.Message}");
                MessageBox.Show(
                    LanguageManager.Get("Splash.UpdaterNotFound"),
                    LanguageManager.Get("Splash.Error"),
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error);
                return;
            }

            AppHost.Window?.Close();
        }

        /// <summary>
        /// Makes sure the 1.8.9 client runtime is installed and matches the server's hash, downloading it when
        /// it is missing or outdated. Offline, an installed runtime is used as it is.
        /// </summary>
        public static async Task<bool> EnsureClientAsync()
        {
            string? remoteHash = (await GetFreshTextAsync(HASH_CHECK_URL))?.Trim();
            if (string.IsNullOrWhiteSpace(remoteHash))
            {
                // offline / GitHub down: launch what is installed, but say so in the log
                Logger.LogWarning("Client hash could not be fetched; launching the installed runtime without an update check.");
                return File.Exists(LocalClientPath);
            }

            _expectedHash = remoteHash;
            if (File.Exists(LocalClientPath)
                && string.Equals(await CalculateFileHashAsync(LocalClientPath), remoteHash, StringComparison.OrdinalIgnoreCase))
                return true;

            return await ApplyClientUpdateAsync();
        }

        public static async Task<bool> ApplyClientUpdateAsync()
        {
            try
            {
                if (string.IsNullOrWhiteSpace(_expectedHash))
                    _expectedHash = (await GetFreshTextAsync(HASH_CHECK_URL))?.Trim();
                if (string.IsNullOrWhiteSpace(_expectedHash))
                    throw new HttpRequestException(LanguageManager.Get("Main.ClientHashUnavailable"));

                ReportProgress(10);

                Directory.CreateDirectory(TempFolder);
                string tempPath = Path.Combine(TempFolder, "Secure.tmp");

                ReportProgress(20);
                await DownloadFileWithProgressAsync(CLIENT_DOWNLOAD_URL, tempPath);
                ReportProgress(70);

                string downloadedHash = await CalculateFileHashAsync(tempPath);
                if (!string.Equals(downloadedHash, _expectedHash, StringComparison.OrdinalIgnoreCase))
                {
                    try { File.Delete(tempPath); } catch { }
                    MessageBox.Show(
                        LanguageManager.Get("Splash.HashVerificationFailed"),
                        LanguageManager.Get("Splash.Error"),
                        MessageBoxButtons.OK,
                        MessageBoxIcon.Error);
                    ReportProgress(0);
                    return false;
                }

                ReportProgress(85);

                if (File.Exists(LocalClientPath))
                    File.Delete(LocalClientPath);
                File.Move(tempPath, LocalClientPath);

                ReportProgress(100);
                return true;
            }
            catch (Exception ex)
            {
                MessageBox.Show(
                    string.Format(LanguageManager.Get("Splash.DownloadError"), ex.Message),
                    LanguageManager.Get("Splash.Error"),
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error);
                ReportProgress(0);
                return false;
            }
        }

        private static async Task DownloadFileWithProgressAsync(string url, string destPath)
        {
            using var response = await SendAsync(_dl, url, null, HttpCompletionOption.ResponseHeadersRead)
                ?? throw new HttpRequestException(LanguageManager.Get("Main.RateLimited"));

            response.EnsureSuccessStatusCode();

            long totalBytes = response.Content.Headers.ContentLength ?? -1;
            bool canReport = totalBytes > 0;

            using var contentStream = await response.Content.ReadAsStreamAsync();
            using var fileStream = new FileStream(destPath, FileMode.Create, FileAccess.Write, FileShare.None);

            var buffer = new byte[81920];
            long totalRead = 0;
            int bytesRead;
            while ((bytesRead = await contentStream.ReadAsync(buffer, 0, buffer.Length)) > 0)
            {
                await fileStream.WriteAsync(buffer, 0, bytesRead);
                totalRead += bytesRead;

                if (canReport)
                {
                    int progress = (int)((totalRead * 100) / totalBytes);
                    progress = Math.Min(100, Math.Max(0, progress));
                    ReportProgress(20 + (progress * 50 / 100));
                }
            }
        }

        private static Task<string> CalculateFileHashAsync(string filePath) => Task.Run(() =>
        {
            using var sha = SHA256.Create();
            using var stream = File.OpenRead(filePath);
            return BitConverter.ToString(sha.ComputeHash(stream)).Replace("-", "");
        });

        private static Task<string> CalculateFileSha1Async(string filePath) => Task.Run(() =>
        {
            using var sha = SHA1.Create();
            using var stream = File.OpenRead(filePath);
            return BitConverter.ToString(sha.ComputeHash(stream)).Replace("-", "");
        });

        private class CacheEntry
        {
            public string Body { get; set; } = "";
            public string? Etag { get; set; }
            public DateTime Time { get; set; }
        }

        private class Manifest
        {
            public string version { get; set; }
            /// <summary>true, or a version: launchers older than it have to update before they can be used.</summary>
            [System.Text.Json.Serialization.JsonPropertyName("force-update")] public JsonElement forceUpdate { get; set; }
            /// <summary>Launchers older than this are told that they will stop being supported.</summary>
            [System.Text.Json.Serialization.JsonPropertyName("min-supported")] public string minSupported { get; set; }
            public List<FileEntry> files { get; set; }
        }

        private class FileEntry
        {
            public string path { get; set; }
            public string sha1 { get; set; }
        }
    }

    public enum UpdateCheckResult
    {
        NoUpdate,
        LauncherUpdate,
        ClientUpdate,
    }
}
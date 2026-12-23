using System.Net;
using System.Text.Json;

namespace Nelian.Installer.Core
{
    /// <summary>
    /// Where launcher builds are downloaded from: assets of the "launcher-latest" release on GitHub
    /// (igYwix/nelian-client). Nelian Publisher writes them with these names:
    ///   manifest-&lt;rid&gt;.json
    ///   Nelian-&lt;rid&gt;.zip      (Windows)
    ///   Nelian-&lt;rid&gt;.tar.gz   (macOS / Linux, keeps the execute bits)
    ///   update-&lt;rid&gt;.json + Nelian-&lt;rid&gt;-update.zip|tar.gz
    ///                           (only the files that changed since the previous release; see <see cref="UpdateListUrl"/>)
    /// </summary>
    public static class Sources
    {
#if DEBUG
        // Test hook (debug builds only): NELIAN_SETUP_RELEASE=http://127.0.0.1:port/ serves a fake release.
        private static readonly string Release =
            Environment.GetEnvironmentVariable("NELIAN_SETUP_RELEASE") is { Length: > 0 } r ? r.TrimEnd('/') + "/"
            : "https://github.com/igYwix/nelian-client/releases/download/launcher-latest/";
#else
        private const string Release = "https://github.com/igYwix/nelian-client/releases/download/launcher-latest/";
#endif

        public static string ManifestUrl(string rid) => $"{Release}manifest-{rid}.json";

        public static string PackageUrl(string rid) =>
            rid.StartsWith("win", StringComparison.Ordinal)
                ? $"{Release}Nelian-{rid}.zip"
                : $"{Release}Nelian-{rid}.tar.gz";

        /// <summary>
        /// Update package list: same format as the manifest, listing only the files whose sha1 changed since the
        /// previous release (Publisher compares with the manifest that was on the release before). Its package
        /// (<see cref="UpdatePackageUrl"/>) holds exactly those files. Optional: missing on older releases.
        /// </summary>
        public static string UpdateListUrl(string rid) => $"{Release}update-{rid}.json";

        public static string UpdatePackageUrl(string rid) =>
            rid.StartsWith("win", StringComparison.Ordinal)
                ? $"{Release}Nelian-{rid}-update.zip"
                : $"{Release}Nelian-{rid}-update.tar.gz";

        public static readonly HttpClient Http = CreateClient();

        private static HttpClient CreateClient()
        {
            var c = new HttpClient(new SocketsHttpHandler
            {
                AutomaticDecompression = DecompressionMethods.All,
                ConnectTimeout = TimeSpan.FromSeconds(20),
            })
            {
                Timeout = Timeout.InfiniteTimeSpan,
            };
            c.DefaultRequestHeaders.UserAgent.ParseAdd("Nelian-Setup/1.0");
            return c;
        }

        /// <summary>The newest manifest for this platform plus the package that goes with it.</summary>
        public static async Task<RemoteRelease> GetLatestAsync(CancellationToken ct)
        {
            string rid = Host.Rid;
            using var timeout = CancellationTokenSource.CreateLinkedTokenSource(ct);
            timeout.CancelAfter(TimeSpan.FromSeconds(30));

            string? json = await TryGetStringAsync(ManifestUrl(rid), timeout.Token);
            string package = PackageUrl(rid);

            if (json == null)
                throw new InstallerException(Strings.Get("Err.NoRelease", rid));

            Manifest manifest;
            try
            {
                manifest = Manifest.Parse(json);
            }
            catch (Exception ex)
            {
                throw new InstallerException(Strings.Get("Err.BadManifest", ex.Message));
            }

            if (manifest.Files.Count == 0)
                throw new InstallerException(Strings.Get("Err.BadManifest", "empty file list"));

            return new RemoteRelease(manifest, json, package);
        }

        /// <summary>The update package's file list, or null when there is none or it cannot be read.</summary>
        public static async Task<Manifest?> TryGetUpdateListAsync(CancellationToken ct)
        {
            using var timeout = CancellationTokenSource.CreateLinkedTokenSource(ct);
            timeout.CancelAfter(TimeSpan.FromSeconds(30));
            try
            {
                string? json = await TryGetStringAsync(UpdateListUrl(Host.Rid), timeout.Token);
                return json == null ? null : Manifest.Parse(json);
            }
            catch (Exception) when (!ct.IsCancellationRequested)
            {
                return null;
            }
        }

        private static async Task<string?> TryGetStringAsync(string url, CancellationToken ct)
        {
            using var res = await Http.GetAsync(url, ct);
            if (res.StatusCode == HttpStatusCode.NotFound)
                return null;
            res.EnsureSuccessStatusCode();
            string body = await res.Content.ReadAsStringAsync(ct);
            // GitLab answers missing raw files on some paths with an HTML sign-in page.
            return body.TrimStart().StartsWith('{') ? body : null;
        }
    }

    public sealed record RemoteRelease(Manifest Manifest, string Json, string PackageUrl);

    /// <summary>manifest.json: { version, platform, files: [ { path, sha1 } ] }.</summary>
    public sealed class Manifest
    {
        public string Version { get; init; } = "";
        public string? Platform { get; init; }
        public List<(string Path, string Sha1)> Files { get; init; } = new();

        public static Manifest Parse(string json)
        {
            using var doc = JsonDocument.Parse(json);
            var root = doc.RootElement;
            var files = new List<(string, string)>();

            if (root.TryGetProperty("files", out var arr) && arr.ValueKind == JsonValueKind.Array)
            {
                foreach (var f in arr.EnumerateArray())
                {
                    string? path = f.TryGetProperty("path", out var p) ? p.GetString() : null;
                    string? sha = f.TryGetProperty("sha1", out var s) ? s.GetString() : null;
                    if (string.IsNullOrWhiteSpace(path) || string.IsNullOrWhiteSpace(sha))
                        continue;

                    path = path.Replace('\\', '/');
                    // relative, inside the install folder: no root, no drive ("C:/..."), no "..", no streams (":")
                    if (path.StartsWith('/') || path.Contains(':') || Path.IsPathRooted(path)
                        || path.Split('/').Any(x => x == ".." || x == "."))
                        throw new FormatException($"unsafe path '{path}'");

                    files.Add((path, sha));
                }
            }

            return new Manifest
            {
                Version = root.TryGetProperty("version", out var v) ? v.GetString() ?? "" : "",
                Platform = root.TryGetProperty("platform", out var pl) ? pl.GetString() : null,
                Files = files,
            };
        }

        public static Manifest? TryLoad(string file)
        {
            try { return File.Exists(file) ? Parse(File.ReadAllText(file)) : null; }
            catch { return null; }
        }
    }

    /// <summary>An error with a message that can be shown to the user as is.</summary>
    public sealed class InstallerException(string message) : Exception(message);
}

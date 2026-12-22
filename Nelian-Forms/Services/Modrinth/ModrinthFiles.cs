using System.Collections.Concurrent;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;

namespace Nelian.Services.Modrinth
{
    /// <summary>
    /// Which Modrinth project/version each file in an instance folder (mods, resourcepacks,
    /// shaderpacks) belongs to, found by SHA-1 through Modrinth's version_files API, and the
    /// newest compatible version for them. File names say nothing reliable about the project.
    /// </summary>
    internal static class ModrinthFiles
    {
        public sealed record LocalFile(string Path, string Sha1, string ProjectId, string VersionId);

        // sha1 per file, keyed by path + size + write time so changed files are hashed again
        private static readonly ConcurrentDictionary<string, string> _hashes = new();
        // version per sha1 ("" = not a Modrinth file)
        private static readonly ConcurrentDictionary<string, (string Project, string Version)> _versions = new();

        private static bool IsContent(string path)
        {
            string p = path.EndsWith(".disabled", StringComparison.OrdinalIgnoreCase)
                ? path[..^".disabled".Length] : path;
            return p.EndsWith(".jar", StringComparison.OrdinalIgnoreCase) ||
                   p.EndsWith(".zip", StringComparison.OrdinalIgnoreCase);
        }

        private static string Sha1Of(string path)
        {
            var fi = new FileInfo(path);
            string key = $"{fi.FullName}|{fi.Length}|{fi.LastWriteTimeUtc.Ticks}";
            if (_hashes.TryGetValue(key, out string? h)) return h;

            using var fs = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.ReadWrite | FileShare.Delete);
            h = Convert.ToHexString(SHA1.HashData(fs)).ToLowerInvariant();
            _hashes[key] = h;
            return h;
        }

        /// <summary>Modrinth files in <paramref name="dir"/> (enabled and .disabled ones).</summary>
        public static async Task<List<LocalFile>> ScanAsync(HttpClient http, string dir, CancellationToken ct = default)
        {
            var result = new List<LocalFile>();
            if (!Directory.Exists(dir)) return result;

            var files = new List<(string Path, string Sha1)>();
            foreach (string f in Directory.EnumerateFiles(dir))
            {
                if (!IsContent(f)) continue;
                try { files.Add((f, Sha1Of(f))); } catch { }
            }

            var unknown = files.Select(f => f.Sha1).Where(h => !_versions.ContainsKey(h)).Distinct().ToList();
            if (unknown.Count > 0)
            {
                using JsonDocument? doc = await PostAsync(http, "https://api.modrinth.com/v2/version_files",
                    new { hashes = unknown, algorithm = "sha1" }, ct);
                if (doc != null)
                {
                    foreach (string h in unknown)
                    {
                        if (doc.RootElement.TryGetProperty(h, out JsonElement v))
                            _versions[h] = (Str(v, "project_id"), Str(v, "id"));
                        else
                            _versions[h] = ("", "");
                    }
                }
            }

            foreach (var (path, sha1) in files)
                if (_versions.TryGetValue(sha1, out var pv) && pv.Project.Length > 0)
                    result.Add(new LocalFile(path, sha1, pv.Project, pv.Version));
            return result;
        }

        /// <summary>
        /// Newest version id per project for the given local files, limited to the loaders and
        /// game version of the instance. Projects with no newer compatible version map to their
        /// current version.
        /// </summary>
        public static async Task<Dictionary<string, string>> LatestAsync(HttpClient http, IReadOnlyList<LocalFile> files,
            IReadOnlyList<string>? loaders, string? gameVersion, CancellationToken ct = default)
        {
            var latest = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
            if (files.Count == 0) return latest;

            var body = new Dictionary<string, object> { ["hashes"] = files.Select(f => f.Sha1).Distinct().ToList(), ["algorithm"] = "sha1" };
            if (loaders is { Count: > 0 }) body["loaders"] = loaders;
            if (!string.IsNullOrEmpty(gameVersion)) body["game_versions"] = new[] { gameVersion };

            using JsonDocument? doc = await PostAsync(http, "https://api.modrinth.com/v2/version_files/update", body, ct);
            if (doc == null) return latest;

            foreach (LocalFile f in files)
                if (doc.RootElement.TryGetProperty(f.Sha1, out JsonElement v))
                    latest[f.ProjectId] = Str(v, "id");
            return latest;
        }

        private static async Task<JsonDocument?> PostAsync(HttpClient http, string url, object body, CancellationToken ct)
        {
            try
            {
                using var content = new StringContent(JsonSerializer.Serialize(body), Encoding.UTF8, "application/json");
                using HttpResponseMessage res = await http.PostAsync(url, content, ct);
                if (!res.IsSuccessStatusCode) return null;
                return JsonDocument.Parse(await res.Content.ReadAsStringAsync(ct));
            }
            catch (OperationCanceledException) { throw; }
            catch { return null; }
        }

        private static string Str(JsonElement e, string name) =>
            e.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() ?? "" : "";
    }
}

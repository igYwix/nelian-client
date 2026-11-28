using System.Text.Json;

namespace Nelian.Services.Modrinth
{
    public sealed record LoaderVersion(string V, bool S);

    /// <summary>
    /// Instance oluşturma penceresi için Minecraft ve loader sürüm listeleri.
    /// Sonuçlar oturum boyunca önbellekte tutulur; hata olursa bir sonraki çağrıda tekrar denenir.
    /// </summary>
    public static class LoaderVersions
    {
        private const string MojangManifest = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
        private const string FabricGames = "https://meta.fabricmc.net/v2/versions/game";
        private const string FabricLoaders = "https://meta.fabricmc.net/v2/versions/loader/";
        private const string ForgeMeta = "https://files.minecraftforge.net/net/minecraftforge/forge/maven-metadata.json";
        private const string NeoForgeMeta = "https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge";

        private static readonly HttpClient Http = CreateClient();

        private static Task<List<string>>? _releases;
        private static Task<HashSet<string>>? _fabric;
        private static Task<Dictionary<string, List<string>>>? _forge;
        private static Task<Dictionary<string, List<string>>>? _neo;
        private static readonly object Gate = new();

        private static HttpClient CreateClient()
        {
            var c = new HttpClient { Timeout = TimeSpan.FromSeconds(30) };
            c.DefaultRequestHeaders.UserAgent.ParseAdd("Nelian-Launcher");
            return c;
        }

        private static Task<T> Once<T>(ref Task<T>? slot, Func<Task<T>> factory)
        {
            lock (Gate)
            {
                var t = slot;
                if (t == null || t.IsFaulted || t.IsCanceled)
                    slot = t = factory();
                return t;
            }
        }

        public static async Task<List<string>> GetGameVersionsAsync(string loader)
        {
            var releases = await Once(ref _releases, LoadReleasesAsync);

            switch (loader)
            {
                case "fabric":
                    var fabric = await Once(ref _fabric, LoadFabricGamesAsync);
                    return releases.Where(fabric.Contains).ToList();
                case "forge":
                    var forge = await Once(ref _forge, LoadForgeAsync);
                    return releases.Where(forge.ContainsKey).ToList();
                case "neoforge":
                    var neo = await Once(ref _neo, LoadNeoForgeAsync);
                    return releases.Where(neo.ContainsKey).ToList();
                default:
                    return releases;
            }
        }

        public static async Task<List<LoaderVersion>> GetLoaderVersionsAsync(string loader, string mc)
        {
            switch (loader)
            {
                case "fabric":
                {
                    string json = await Http.GetStringAsync(FabricLoaders + Uri.EscapeDataString(mc));
                    using var doc = JsonDocument.Parse(json);
                    return doc.RootElement.EnumerateArray()
                        .Select(e => e.GetProperty("loader"))
                        .Select(l => new LoaderVersion(
                            l.GetProperty("version").GetString() ?? "",
                            l.TryGetProperty("stable", out var s) && s.ValueKind == JsonValueKind.True))
                        .Where(v => v.V.Length > 0)
                        .ToList();
                }
                case "forge":
                {
                    var forge = await Once(ref _forge, LoadForgeAsync);
                    return forge.TryGetValue(mc, out var list)
                        ? list.Select(v => new LoaderVersion(v, true)).ToList()
                        : new List<LoaderVersion>();
                }
                case "neoforge":
                {
                    var neo = await Once(ref _neo, LoadNeoForgeAsync);
                    return neo.TryGetValue(mc, out var list)
                        ? list.Select(v => new LoaderVersion(v, !v.Contains("beta") && !v.Contains("alpha"))).ToList()
                        : new List<LoaderVersion>();
                }
                default:
                    return new List<LoaderVersion>();
            }
        }

        private static async Task<List<string>> LoadReleasesAsync()
        {
            string json = await Http.GetStringAsync(MojangManifest);
            using var doc = JsonDocument.Parse(json);
            return doc.RootElement.GetProperty("versions").EnumerateArray()
                .Where(v => v.GetProperty("type").GetString() == "release")
                .Select(v => v.GetProperty("id").GetString() ?? "")
                .Where(v => v.Length > 0)
                .ToList();
        }

        private static async Task<HashSet<string>> LoadFabricGamesAsync()
        {
            string json = await Http.GetStringAsync(FabricGames);
            using var doc = JsonDocument.Parse(json);
            return doc.RootElement.EnumerateArray()
                .Select(v => v.GetProperty("version").GetString() ?? "")
                .ToHashSet();
        }

        private static async Task<Dictionary<string, List<string>>> LoadForgeAsync()
        {
            string json = await Http.GetStringAsync(ForgeMeta);
            using var doc = JsonDocument.Parse(json);
            var map = new Dictionary<string, List<string>>();

            foreach (var p in doc.RootElement.EnumerateObject())
            {
                string prefix = p.Name + "-";
                var list = p.Value.EnumerateArray()
                    .Select(v => v.GetString() ?? "")
                    .Select(v => v.StartsWith(prefix) ? v.Substring(prefix.Length) : v)
                    .Where(v => v.Length > 0)
                    .ToList();
                list.Sort((a, b) => CompareVersions(b, a));
                if (list.Count > 0)
                    map[p.Name] = list;
            }

            return map;
        }

        private static async Task<Dictionary<string, List<string>>> LoadNeoForgeAsync()
        {
            string json = await Http.GetStringAsync(NeoForgeMeta);
            using var doc = JsonDocument.Parse(json);
            var map = new Dictionary<string, List<string>>();

            foreach (var e in doc.RootElement.GetProperty("versions").EnumerateArray())
            {
                string v = e.GetString() ?? "";
                string? mc = NeoForgeToMinecraft(v);
                if (mc == null)
                    continue;
                if (!map.TryGetValue(mc, out var list))
                    map[mc] = list = new List<string>();
                list.Add(v);
            }

            foreach (var list in map.Values)
                list.Sort((a, b) => CompareVersions(b, a));

            return map;
        }

        // 20.4.237 -> 1.20.4, 21.0.x -> 1.21, 21.1.x -> 1.21.1; yeni şemada 26.1.0.x -> 26.1, 26.1.1.x -> 26.1.1
        private static string? NeoForgeToMinecraft(string v)
        {
            string core = v.Split('-')[0];
            string[] p = core.Split('.');
            if (p.Length < 3 || !int.TryParse(p[0], out int major) || !int.TryParse(p[1], out int minor))
                return null;

            if (major >= 26)
            {
                if (p.Length < 4 || !int.TryParse(p[2], out int patch))
                    return null;
                return patch > 0 ? $"{major}.{minor}.{patch}" : $"{major}.{minor}";
            }

            if (major < 20)
                return null;
            return minor > 0 ? $"1.{major}.{minor}" : $"1.{major}";
        }

        private static int CompareVersions(string a, string b)
        {
            string[] x = a.Split('.', '-', '+');
            string[] y = b.Split('.', '-', '+');

            for (int i = 0; i < Math.Max(x.Length, y.Length); i++)
            {
                if (i >= x.Length) return -1;
                if (i >= y.Length) return 1;

                bool nx = long.TryParse(x[i], out long ix);
                bool ny = long.TryParse(y[i], out long iy);

                int c = nx && ny ? ix.CompareTo(iy)
                    : nx ? 1 : ny ? -1
                    : string.CompareOrdinal(x[i], y[i]);
                if (c != 0)
                    return c;
            }

            return 0;
        }
    }
}

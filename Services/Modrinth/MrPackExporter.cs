using Nelian.Services.LogService;
using System.IO.Compression;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;

namespace Nelian.Services.Modrinth
{
    public static class MrPackExporter
    {
        private static readonly string[] Folders =
            { "mods", "resourcepacks", "shaderpacks", "config", "defaultconfigs", "kubejs", "scripts" };

        private static readonly string[] RootFiles = { "options.txt", "optionsshaders.txt", "servers.dat" };

        private static readonly HashSet<string> LookupFolders = new() { "mods", "resourcepacks", "shaderpacks" };

        private static readonly HttpClient Http = CreateClient();

        private static HttpClient CreateClient()
        {
            var c = new HttpClient { Timeout = TimeSpan.FromSeconds(60) };
            c.DefaultRequestHeaders.UserAgent.ParseAdd("Nelian-Launcher");
            return c;
        }

        private sealed class Item
        {
            public required string Full;
            public required string Rel;
            public string? Sha1;
            public string? Sha512;
            public long Size;
            public string? Url;
        }

        public static async Task ExportAsync(Instance instance, string outPath, Action<string, int>? progress = null)
        {
            string root = instance.Path;
            if (!Directory.Exists(root))
                throw new DirectoryNotFoundException(root);

            progress?.Invoke("scan", 0);
            var items = await Task.Run(() => Collect(root));

            var lookup = items.Where(i => LookupFolders.Contains(i.Rel.Split('/')[0])
                                          && (i.Rel.EndsWith(".jar", StringComparison.OrdinalIgnoreCase)
                                              || i.Rel.EndsWith(".zip", StringComparison.OrdinalIgnoreCase)))
                              .ToList();

            await Task.Run(() =>
            {
                for (int n = 0; n < lookup.Count; n++)
                {
                    Hash(lookup[n]);
                    progress?.Invoke("hash", 5 + 25 * (n + 1) / Math.Max(1, lookup.Count));
                }
            });

            try
            {
                progress?.Invoke("lookup", 35);
                await ResolveAsync(lookup);
            }
            catch
            {
                Logger.LogError("Cannot connect to Modrinth");
            }

            progress?.Invoke("write", 45);
            string tmp = outPath + ".tmp";

            await Task.Run(() =>
            {
                try
                {
                    WriteZip(tmp, instance, items, progress);
                    File.Move(tmp, outPath, true);
                }
                catch
                {
                    try { File.Delete(tmp); } catch { }
                    throw;
                }
            });

            progress?.Invoke("done", 100);
        }

        private static void WriteZip(string tmp, Instance instance, List<Item> items, Action<string, int>? progress)
        {
            {
                using (var fs = new FileStream(tmp, FileMode.Create, FileAccess.Write))
                using (var zip = new ZipArchive(fs, ZipArchiveMode.Create))
                {
                    var entry = zip.CreateEntry("modrinth.index.json", CompressionLevel.Optimal);
                    using (var w = new StreamWriter(entry.Open(), new UTF8Encoding(false)))
                        w.Write(BuildIndex(instance, items));

                    var overrides = items.Where(i => i.Url == null).ToList();
                    for (int n = 0; n < overrides.Count; n++)
                    {
                        var it = overrides[n];
                        var e = zip.CreateEntry("overrides/" + it.Rel, CompressionLevel.Optimal);
                        using var src = new FileStream(it.Full, FileMode.Open, FileAccess.Read, FileShare.ReadWrite | FileShare.Delete);
                        using var dst = e.Open();
                        src.CopyTo(dst);
                        progress?.Invoke("write", 45 + 54 * (n + 1) / Math.Max(1, overrides.Count));
                    }
                }
            }
        }

        private static List<Item> Collect(string root)
        {
            var list = new List<Item>();

            foreach (string folder in Folders)
            {
                string dir = Path.Combine(root, folder);
                if (!Directory.Exists(dir))
                    continue;

                foreach (string f in Directory.EnumerateFiles(dir, "*", SearchOption.AllDirectories))
                    list.Add(new Item { Full = f, Rel = Path.GetRelativePath(root, f).Replace('\\', '/') });
            }

            foreach (string name in RootFiles)
            {
                string f = Path.Combine(root, name);
                if (File.Exists(f))
                    list.Add(new Item { Full = f, Rel = name });
            }

            return list;
        }

        private static void Hash(Item it)
        {
            using var fs = new FileStream(it.Full, FileMode.Open, FileAccess.Read, FileShare.ReadWrite | FileShare.Delete);
            using var sha1 = IncrementalHash.CreateHash(HashAlgorithmName.SHA1);
            using var sha512 = IncrementalHash.CreateHash(HashAlgorithmName.SHA512);

            var buf = new byte[81920];
            int n;
            long size = 0;
            while ((n = fs.Read(buf, 0, buf.Length)) > 0)
            {
                sha1.AppendData(buf, 0, n);
                sha512.AppendData(buf, 0, n);
                size += n;
            }

            it.Sha1 = Convert.ToHexString(sha1.GetHashAndReset()).ToLowerInvariant();
            it.Sha512 = Convert.ToHexString(sha512.GetHashAndReset()).ToLowerInvariant();
            it.Size = size;
        }

        private static async Task ResolveAsync(List<Item> items)
        {
            foreach (var chunk in items.Where(i => i.Sha1 != null).Chunk(500))
            {
                var body = JsonSerializer.Serialize(new { hashes = chunk.Select(i => i.Sha1), algorithm = "sha1" });
                using var res = await Http.PostAsync("https://api.modrinth.com/v2/version_files",
                    new StringContent(body, Encoding.UTF8, "application/json"));
                if (!res.IsSuccessStatusCode)
                    continue;

                using var doc = JsonDocument.Parse(await res.Content.ReadAsStringAsync());

                foreach (var it in chunk)
                {
                    if (!doc.RootElement.TryGetProperty(it.Sha1!, out var version)
                        || !version.TryGetProperty("files", out var files))
                        continue;

                    foreach (var f in files.EnumerateArray())
                    {
                        if (f.TryGetProperty("hashes", out var h)
                            && h.TryGetProperty("sha1", out var s1) && s1.GetString() == it.Sha1
                            && f.TryGetProperty("url", out var url))
                        {
                            it.Url = url.GetString();
                            break;
                        }
                    }
                }
            }
        }

        private static string BuildIndex(Instance instance, List<Item> items)
        {
            var deps = new Dictionary<string, string> { ["minecraft"] = instance.MinecraftVersion };
            string lv = instance.LoaderVersion ?? "";

            switch (instance.Loader?.ToLowerInvariant())
            {
                case "fabric": deps["fabric-loader"] = lv; break;
                case "forge": deps["forge"] = lv; break;
                case "neoforge": deps["neoforge"] = lv; break;
                case "quilt": deps["quilt-loader"] = lv; break;
            }

            var index = new Dictionary<string, object>
            {
                ["formatVersion"] = 1,
                ["game"] = "minecraft",
                ["versionId"] = "1.0.0",
                ["name"] = instance.Name,
                ["files"] = items.Where(i => i.Url != null).Select(i => new Dictionary<string, object>
                {
                    ["path"] = i.Rel,
                    ["hashes"] = new Dictionary<string, string> { ["sha1"] = i.Sha1!, ["sha512"] = i.Sha512! },
                    ["downloads"] = new[] { i.Url! },
                    ["fileSize"] = i.Size
                }).ToList(),
                ["dependencies"] = deps
            };

            return JsonSerializer.Serialize(index, new JsonSerializerOptions { WriteIndented = true });
        }
    }
}

using Nelian.Platform;
using Nelian.Services.LogService;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;

namespace Nelian.Services.UI.Backend
{
    internal static class WallpaperService
    {
        private const long MaxBytes = 300L * 1024 * 1024;
        private static readonly string[] Ext = { ".png", ".webp", ".jpg", ".jpeg", ".mp4" };
        private static readonly object Sync = new();

        public static readonly string Root = Os.NelianData;

        public static readonly string Dir = Path.Combine(Root, "backgrounds");
        private static readonly string UiDir = Path.Combine(Root, "ui");
        private static readonly string Cfg = Path.Combine(Dir, "wallpaper.json");

        private sealed class State
        {
            public string Selected { get; set; } = "";
        }

        private static bool Ok(string? n) =>
            !string.IsNullOrEmpty(n)
            && n == Path.GetFileName(n)
            && Array.IndexOf(Ext, Path.GetExtension(n).ToLowerInvariant()) >= 0
            && File.Exists(Path.Combine(Dir, n));

        private static string ReadSel()
        {
            try
            {
                if (!File.Exists(Cfg))
                    return "";

                State? s = JsonSerializer.Deserialize<State>(File.ReadAllText(Cfg));
                return Ok(s?.Selected) ? s!.Selected : "";
            }
            catch
            {
                return "";
            }
        }

        private static void WriteSel(string n)
        {
            try
            {
                Directory.CreateDirectory(Dir);
                File.WriteAllText(Cfg, JsonSerializer.Serialize(new State { Selected = n }));
            }
            catch (Exception ex)
            {
                Logger.LogError($"Wallpaper save error: {ex.Message}");
            }
        }

        public static void Select(string? name)
        {
            lock (Sync)
                WriteSel(Ok(name) ? name! : "");
        }

        public static object Snapshot()
        {
            lock (Sync)
            {
                Directory.CreateDirectory(Dir);

                var items = new DirectoryInfo(Dir)
                    .EnumerateFiles()
                    .Where(f => Array.IndexOf(Ext, f.Extension.ToLowerInvariant()) >= 0)
                    .OrderBy(f => f.CreationTimeUtc)
                    .Select(f =>
                    {
                        string v = f.LastWriteTimeUtc.Ticks.ToString();
                        return new
                        {
                            name = f.Name,
                            url = "/backgrounds/" + Uri.EscapeDataString(f.Name) + "?v=" + v,
                            video = f.Extension.Equals(".mp4", StringComparison.OrdinalIgnoreCase),
                            v
                        };
                    })
                    .ToList();

                string sel = ReadSel();
                return new { selected = items.Any(i => i.name == sel) ? sel : "", items };
            }
        }

        public static (string? last, int skipped) Import(string[] files)
        {
            string? last = null;
            int skipped = 0;

            lock (Sync)
            {
                Directory.CreateDirectory(Dir);

                foreach (string f in files)
                {
                    try
                    {
                        string ext = Path.GetExtension(f).ToLowerInvariant();
                        var info = new FileInfo(f);

                        if (Array.IndexOf(Ext, ext) < 0 || !info.Exists || info.Length > MaxBytes)
                        {
                            skipped++;
                            continue;
                        }

                        if (string.Equals(Path.GetDirectoryName(info.FullName)?.TrimEnd(Path.DirectorySeparatorChar), Dir.TrimEnd(Path.DirectorySeparatorChar), Os.IsWindows ? StringComparison.OrdinalIgnoreCase : StringComparison.Ordinal))
                        {
                            last = info.Name;
                            continue;
                        }

                        string b = Path.GetFileNameWithoutExtension(f);
                        foreach (char c in Path.GetInvalidFileNameChars())
                            b = b.Replace(c, '_');

                        if (b.Length == 0)
                            b = "wallpaper";

                        string name;
                        int i = 0;
                        do
                        {
                            name = (i == 0 ? b : $"{b}_{i}") + ext;
                            i++;
                        }
                        while (File.Exists(Path.Combine(Dir, name)));

                        File.Copy(f, Path.Combine(Dir, name), false);
                        last = name;
                    }
                    catch (Exception ex)
                    {
                        skipped++;
                        Logger.LogError($"Wallpaper import error: {ex.Message}");
                    }
                }

                if (last != null)
                    WriteSel(last);
            }

            return (last, skipped);
        }

        public static bool Delete(string? name)
        {
            if (!Ok(name))
                return false;

            for (int i = 0; i < 5; i++)
            {
                try
                {
                    lock (Sync)
                    {
                        File.Delete(Path.Combine(Dir, name!));

                        if (ReadSel() == "")
                            WriteSel("");
                    }

                    return true;
                }
                catch (IOException)
                {
                    System.Threading.Thread.Sleep(250);
                }
                catch (Exception ex)
                {
                    Logger.LogError($"Wallpaper delete error: {ex.Message}");
                    return false;
                }
            }

            return false;
        }

        public static async Task NavigateAsync(WebView view, string page, string html)
        {
            Directory.CreateDirectory(Dir);
            string url = await Task.Run(() => WriteUi(html, page));
            view.Navigate(url);
        }

        public static string WriteUi(string html, string name = "index")
        {
            Directory.CreateDirectory(UiDir);

            string hash = Convert.ToHexString(SHA1.HashData(Encoding.UTF8.GetBytes(html)))[..10];
            string page = Path.Combine(UiDir, name + ".html");
            string mark = Path.Combine(UiDir, name + ".hash");

            if (!File.Exists(page) || !File.Exists(mark) || File.ReadAllText(mark) != hash)
            {
                File.WriteAllText(page, html, new UTF8Encoding(true));
                File.WriteAllText(mark, hash);
            }

            return $"{LocalServer.Origin}/ui/{name}.html?v={hash}";
        }
    }
}
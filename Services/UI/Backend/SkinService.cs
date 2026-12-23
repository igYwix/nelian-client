using Nelian.Services.UI.LanguageService;
using System.Net.Http.Headers;
using System.Text;
using System.Text.Json;

namespace Nelian.Services.UI.Backend
{
    public sealed class NotPremiumException : Exception { }

    public sealed record SkinInfo(string Variant, byte[] Png);
    public sealed record CapeInfo(string Id, string Alias, bool Active, byte[] Png);
    public sealed record SkinProfile(string Name, SkinInfo? Skin, List<CapeInfo> Capes);
    public sealed record WalkerData(string Skin, string Variant, string? Cape);

    public sealed class SavedSkin
    {
        public string Id { get; set; } = "";
        public string Name { get; set; } = "";
        public string Variant { get; set; } = "classic";

        // null: kaydedilirken pelerin bilgisi yoktu (eski kayıt) → uygulanırken pelerine dokunulmaz.
        // "": pelerinsiz. Diğer: Mojang cape id.
        public string? Cape { get; set; }
    }

    internal static class SkinService
    {
        private const string Api = "https://api.minecraftservices.com/minecraft/profile";
        private static readonly HttpClient Http = new() { Timeout = TimeSpan.FromSeconds(20) };
        private static SkinProfile? _cache;
        private static string _cacheToken = "";
        private static DateTime _cacheAt;

        public static void Invalidate() => _cache = null;

        private static HttpRequestMessage Req(HttpMethod m, string url, string token)
        {
            var r = new HttpRequestMessage(m, url);
            r.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
            return r;
        }

        private static async Task Check(HttpResponseMessage r)
        {
            if (r.IsSuccessStatusCode)
                return;

            int StatusCode = (int)r.StatusCode;

            if (StatusCode == 401 || StatusCode == 403 || StatusCode == 404)
                throw new NotPremiumException();

            if (StatusCode == 429)
                throw new Exception(LanguageManager.Get("Skins.TooManyRequests"));

            string body = await r.Content.ReadAsStringAsync();
            throw new Exception($"{StatusCode} {(body.Length > 160 ? body[..160] : body)}");
        }

        private static async Task<byte[]> Dl(string url)
        {
            try { return await Http.GetByteArrayAsync(url.Replace("http://", "https://")); }
            catch { return Array.Empty<byte>(); }
        }

        private static string DataUri(byte[] b) => "data:image/png;base64," + Convert.ToBase64String(b);

        public static async Task<SkinProfile> GetProfileAsync(string token, bool force)
        {
            if (!force && _cache != null && _cacheToken == token && DateTime.UtcNow - _cacheAt < TimeSpan.FromSeconds(30))
                return _cache;

            using var req = Req(HttpMethod.Get, Api, token);
            using var res = await Http.SendAsync(req);
            await Check(res);

            using var doc = JsonDocument.Parse(await res.Content.ReadAsStringAsync());
            JsonElement root = doc.RootElement;
            string name = root.TryGetProperty("name", out var n) ? n.GetString() ?? "" : "";

            SkinInfo? skin = null;

            if (root.TryGetProperty("skins", out var skins))
            {
                foreach (var s in skins.EnumerateArray())
                {
                    if (s.TryGetProperty("state", out var st) && st.GetString() == "ACTIVE" && s.TryGetProperty("url", out var u))
                    {
                        string variant = s.TryGetProperty("variant", out var v) && string.Equals(v.GetString(), "SLIM", StringComparison.OrdinalIgnoreCase) ? "slim" : "classic";
                        skin = new SkinInfo(variant, await Dl(u.GetString() ?? ""));
                        break;
                    }
                }
            }

            var capes = new List<CapeInfo>();

            if (root.TryGetProperty("capes", out var cs))
            {
                foreach (var c in cs.EnumerateArray())
                {
                    string id = c.TryGetProperty("id", out var i) ? i.GetString() ?? "" : "";
                    string alias = c.TryGetProperty("alias", out var a) ? a.GetString() ?? "" : "";
                    bool active = c.TryGetProperty("state", out var st) && st.GetString() == "ACTIVE";
                    string url = c.TryGetProperty("url", out var u) ? u.GetString() ?? "" : "";

                    if (id.Length > 0)
                        capes.Add(new CapeInfo(id, alias, active, await Dl(url)));
                }
            }

            _cache = new SkinProfile(name, skin, capes);
            _cacheToken = token;
            _cacheAt = DateTime.UtcNow;
            return _cache;
        }

        private static readonly Dictionary<string, (byte[] Png, DateTime At)> _offline = new(StringComparer.OrdinalIgnoreCase);

        private static async Task<WalkerData?> GetOfflineWalkerAsync(string? username)
        {
            if (string.IsNullOrWhiteSpace(username))
                return null;

            byte[] png;

            lock (_offline)
            {
                if (_offline.TryGetValue(username, out var c) && DateTime.UtcNow - c.At < TimeSpan.FromMinutes(10))
                    return new WalkerData(DataUri(c.Png), "auto", null);
            }

            png = await Dl($"https://mc-heads.net/skin/{Uri.EscapeDataString(username)}");

            if (!SkinLibrary.Valid(png))
                throw new IOException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.SkinDownload"));

            lock (_offline)
                _offline[username] = (png, DateTime.UtcNow);

            return new WalkerData(DataUri(png), "auto", null);
        }

        /// <summary>The account's skin and cape; null = it has none. Throws when it could not be asked (offline, rate limit).</summary>
        public static async Task<WalkerData?> GetWalkerAsync(string token, string? username = null)
        {
            if (string.IsNullOrWhiteSpace(token) || token == "0")
                return await GetOfflineWalkerAsync(username);

            SkinProfile p;
            try { p = await GetProfileAsync(token, false); }
            catch (NotPremiumException) { return null; }

            if (p.Skin == null)
                return null;
            if (p.Skin.Png.Length == 0)
                throw new IOException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.SkinDownload"));

            CapeInfo? cape = p.Capes.FirstOrDefault(c => c.Active && c.Png.Length > 0);

            return new WalkerData(DataUri(p.Skin.Png), p.Skin.Variant, cape == null ? null : DataUri(cape.Png));
        }

        public static async Task ApplySkinAsync(string token, byte[] png, string variant)
        {
            using var form = new MultipartFormDataContent();
            form.Add(new StringContent(variant == "slim" ? "slim" : "classic"), "variant");

            var file = new ByteArrayContent(png);
            file.Headers.ContentType = new MediaTypeHeaderValue("image/png");
            form.Add(file, "file", "skin.png");

            using var req = Req(HttpMethod.Post, Api + "/skins", token);
            req.Content = form;
            using var res = await Http.SendAsync(req);
            await Check(res);
        }

        public static async Task SetCapeAsync(string token, string id)
        {
            using var req = Req(HttpMethod.Put, Api + "/capes/active", token);
            req.Content = new StringContent(JsonSerializer.Serialize(new { capeId = id }), Encoding.UTF8, "application/json");
            using var res = await Http.SendAsync(req);
            await Check(res);
        }

        public static async Task HideCapeAsync(string token)
        {
            using var req = Req(HttpMethod.Delete, Api + "/capes/active", token);
            using var res = await Http.SendAsync(req);
            await Check(res);
        }
    }

    internal static class SkinLibrary
    {
        private static readonly string Dir = Path.Combine(
            Os.AppData, "Microsoft", "Game", "Nelian", "skins");

        private static string Index => Path.Combine(Dir, "skins.json");
        private static readonly object Lock = new();

        public static bool Valid(byte[] b)
        {
            try
            {
                // PNG signature + IHDR chunk (width/height are big-endian at offsets 16/20).
                if (b == null || b.Length < 33)
                    return false;

                ReadOnlySpan<byte> sig = stackalloc byte[] { 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };
                if (!b.AsSpan(0, 8).SequenceEqual(sig) || b[12] != 'I' || b[13] != 'H' || b[14] != 'D' || b[15] != 'R')
                    return false;

                int w = System.Buffers.Binary.BinaryPrimitives.ReadInt32BigEndian(b.AsSpan(16, 4));
                int h = System.Buffers.Binary.BinaryPrimitives.ReadInt32BigEndian(b.AsSpan(20, 4));
                return w == 64 && (h == 64 || h == 32);
            }
            catch { return false; }
        }

        public static List<SavedSkin> All()
        {
            lock (Lock)
            {
                try
                {
                    return File.Exists(Index)
                        ? JsonSerializer.Deserialize<List<SavedSkin>>(File.ReadAllText(Index)) ?? new()
                        : new();
                }
                catch { return new(); }
            }
        }

        private static void Write(List<SavedSkin> list)
        {
            Directory.CreateDirectory(Dir);
            File.WriteAllText(Index, JsonSerializer.Serialize(list));
        }

        public static async Task ApplyCapeAsync(string token, string? cape)
        {
            if (cape == null)
                return;

            if (cape.Length == 0)
                await SkinService.HideCapeAsync(token);
            else
                await SkinService.SetCapeAsync(token, cape);
        }

        public static void Add(string name, string variant, byte[] png, string? cape = null)
        {
            lock (Lock)
            {
                var list = All();
                string id = Guid.NewGuid().ToString("N");
                Directory.CreateDirectory(Dir);
                File.WriteAllBytes(Path.Combine(Dir, id + ".png"), png);
                list.Add(new SavedSkin { Id = id, Name = name, Variant = variant == "slim" ? "slim" : "classic", Cape = cape });
                Write(list);
            }
        }

        public static SavedSkin? Find(string? id) =>
            string.IsNullOrWhiteSpace(id) ? null : All().FirstOrDefault(s => s.Id == id);

        public static byte[]? Png(string id)
        {
            try
            {
                string path = Path.Combine(Dir, Path.GetFileName(id) + ".png");
                return File.Exists(path) ? File.ReadAllBytes(path) : null;
            }
            catch { return null; }
        }

        public static void Delete(string id)
        {
            lock (Lock)
            {
                var list = All();
                list.RemoveAll(s => s.Id == id);
                Write(list);

                try
                {
                    string path = Path.Combine(Dir, Path.GetFileName(id) + ".png");
                    if (File.Exists(path))
                        File.Delete(path);
                }
                catch { }
            }
        }
    }
}
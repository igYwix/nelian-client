using Nelian.Platform;
using Nelian.Services.LogService;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace Nelian.Services
{
    /// <summary>
    /// Servers the user pinned next to the version box on the main page. Each one is pinged
    /// (Minecraft server list ping) for its icon and player count; clicking it launches the
    /// current version straight into that server.
    /// </summary>
    internal static class QuickJoin
    {
        public const int Max = 5;

        private static readonly string File_ = Path.Combine(Os.NelianData, "quickjoin.json");
        private static readonly object Sync = new();
        private static readonly Regex HostRx = new(@"^[A-Za-z0-9]([A-Za-z0-9\-\.]{0,251}[A-Za-z0-9])?(:\d{1,5})?$", RegexOptions.Compiled);
        private static readonly Regex FormatRx = new("§.", RegexOptions.Compiled);

        public sealed class Entry
        {
            public string Ip { get; set; } = "";
            public string Icon { get; set; } = "";
            public string Motd { get; set; } = "";
        }

        public sealed class View
        {
            public string Ip { get; set; } = "";
            public string Icon { get; set; } = "";
            public string Motd { get; set; } = "";
            public bool? Online { get; set; }
            public int Players { get; set; }
            public int MaxPlayers { get; set; }
        }

        private static readonly Dictionary<string, (bool online, int players, int max)> Live = new(StringComparer.OrdinalIgnoreCase);

        /// <summary>Lower-cased "host" or "host:port" (port only when it isn't 25565), or null when invalid.</summary>
        public static string? Normalize(string? raw)
        {
            string s = (raw ?? "").Trim().ToLowerInvariant();
            if (s.StartsWith("minecraft://"))
                s = s.Substring(12);
            s = s.TrimEnd('/');

            if (s.Length == 0 || s.Length > 260 || !HostRx.IsMatch(s))
                return null;

            int c = s.IndexOf(':');
            if (c > 0)
            {
                if (!int.TryParse(s.AsSpan(c + 1), out int port) || port < 1 || port > 65535)
                    return null;
                if (port == 25565)
                    s = s.Substring(0, c);
            }

            return s;
        }

        private static List<Entry> Read()
        {
            try
            {
                if (!File.Exists(File_))
                    return new();
                return (JsonSerializer.Deserialize<List<Entry>>(File.ReadAllText(File_)) ?? new())
                    .Where(e => Normalize(e.Ip) == e.Ip)
                    .Take(Max)
                    .ToList();
            }
            catch
            {
                return new();
            }
        }

        private static void Write(List<Entry> list)
        {
            try
            {
                Directory.CreateDirectory(Os.NelianData);
                File.WriteAllText(File_, JsonSerializer.Serialize(list));
            }
            catch (Exception ex)
            {
                Logger.LogError($"QuickJoin save error: {ex.Message}");
            }
        }

        public static List<View> Snapshot()
        {
            lock (Sync)
            {
                return Read().Select(e =>
                {
                    var v = new View { Ip = e.Ip, Icon = e.Icon, Motd = e.Motd };
                    if (Live.TryGetValue(e.Ip, out var l))
                    {
                        v.Online = l.online;
                        v.Players = l.players;
                        v.MaxPlayers = l.max;
                    }
                    return v;
                }).ToList();
            }
        }

        public static List<string> Servers()
        {
            lock (Sync)
                return Read().Select(e => e.Ip).ToList();
        }

        public static bool Contains(string ip)
        {
            lock (Sync)
                return Read().Any(e => e.Ip == ip);
        }

        /// <summary>Adds a server. Returns false when it is invalid, already there, or the list is full.</summary>
        public static bool Add(string ip)
        {
            lock (Sync)
            {
                var list = Read();
                if (list.Count >= Max || list.Any(e => e.Ip == ip))
                    return false;
                list.Add(new Entry { Ip = ip });
                Write(list);
                return true;
            }
        }

        public static void Remove(string ip)
        {
            lock (Sync)
            {
                var list = Read();
                if (list.RemoveAll(e => e.Ip == ip) > 0)
                    Write(list);
                Live.Remove(ip);
            }
        }

        /// <summary>Pings every saved server in parallel and stores icons, MOTDs and player counts.</summary>
        public static async Task RefreshAsync(IEnumerable<string>? only = null)
        {
            var targets = (only ?? Servers()).ToList();
            var results = await Task.WhenAll(targets.Select(async ip => (ip, r: await PingAsync(ip))));

            lock (Sync)
            {
                var list = Read();
                bool dirty = false;

                foreach (var (ip, r) in results)
                {
                    Live[ip] = (r != null, r?.Players ?? 0, r?.MaxPlayers ?? 0);
                    var e = list.FirstOrDefault(x => x.Ip == ip);
                    if (e == null || r == null)
                        continue;

                    if (r.Icon.Length > 0 && r.Icon != e.Icon) { e.Icon = r.Icon; dirty = true; }
                    if (r.Motd != e.Motd) { e.Motd = r.Motd; dirty = true; }
                }

                if (dirty)
                    Write(list);
            }
        }

        private sealed class PingResult
        {
            public string Icon = "";
            public string Motd = "";
            public int Players;
            public int MaxPlayers;
        }

        /// <summary>True when the server answers a list ping with its own icon (Discord RPC).</summary>
        public static async Task<bool> HasIconAsync(string ip)
        {
            try { return (await PingAsync(ip))?.Icon.Length > 0; }
            catch { return false; }
        }

        private static async Task<PingResult?> PingAsync(string ip)
        {
            string host = ip;
            int port = 25565;
            int c = ip.IndexOf(':');
            if (c > 0)
            {
                host = ip.Substring(0, c);
                port = int.Parse(ip.AsSpan(c + 1));
            }
            else
            {
                var srv = await SrvAsync("_minecraft._tcp." + host);
                if (srv != null)
                    (host, port) = srv.Value;
            }

            using var cts = new CancellationTokenSource(TimeSpan.FromSeconds(5));
            try
            {
                using var tcp = new TcpClient();
                await tcp.ConnectAsync(host, port, cts.Token);
                NetworkStream ns = tcp.GetStream();

                var hs = new MemoryStream();
                VarInt(hs, 0x00);
                VarInt(hs, 47);
                Str(hs, host);
                hs.WriteByte((byte)(port >> 8));
                hs.WriteByte((byte)port);
                VarInt(hs, 1);

                var pkt = new MemoryStream();
                VarInt(pkt, (int)hs.Length);
                hs.WriteTo(pkt);
                VarInt(pkt, 1);
                VarInt(pkt, 0x00);
                await ns.WriteAsync(pkt.ToArray(), cts.Token);

                await ReadVarInt(ns, cts.Token);
                if (await ReadVarInt(ns, cts.Token) != 0x00)
                    return null;
                int len = await ReadVarInt(ns, cts.Token);
                if (len <= 0 || len > 1 << 21)
                    return null;

                byte[] buf = new byte[len];
                await ns.ReadExactlyAsync(buf, cts.Token);

                using var doc = JsonDocument.Parse(buf);
                var root = doc.RootElement;
                var r = new PingResult();

                if (root.TryGetProperty("players", out var pl) && pl.ValueKind == JsonValueKind.Object)
                {
                    if (pl.TryGetProperty("online", out var on) && on.TryGetInt32(out int o)) r.Players = o;
                    if (pl.TryGetProperty("max", out var mx) && mx.TryGetInt32(out int m)) r.MaxPlayers = m;
                }

                if (root.TryGetProperty("favicon", out var fav) && fav.ValueKind == JsonValueKind.String)
                {
                    string f = (fav.GetString() ?? "").Replace("\n", "");
                    if (f.StartsWith("data:image/png;base64,") && f.Length < 200_000)
                        r.Icon = f;
                }

                if (root.TryGetProperty("description", out var d))
                {
                    var sb = new StringBuilder();
                    Chat(d, sb, 0);
                    string motd = FormatRx.Replace(sb.ToString(), "");
                    motd = string.Join(" ", motd.Split((char[]?)null, StringSplitOptions.RemoveEmptyEntries));
                    r.Motd = motd.Length > 90 ? motd.Substring(0, 90) : motd;
                }

                return r;
            }
            catch
            {
                return null;
            }
        }

        private static void Chat(JsonElement e, StringBuilder sb, int depth)
        {
            if (depth > 8 || sb.Length > 400)
                return;

            switch (e.ValueKind)
            {
                case JsonValueKind.String:
                    sb.Append(e.GetString());
                    break;
                case JsonValueKind.Array:
                    foreach (var x in e.EnumerateArray()) Chat(x, sb, depth + 1);
                    break;
                case JsonValueKind.Object:
                    if (e.TryGetProperty("text", out var t)) Chat(t, sb, depth + 1);
                    if (e.TryGetProperty("extra", out var ex)) Chat(ex, sb, depth + 1);
                    break;
            }
        }

        private static void VarInt(Stream s, int v)
        {
            uint u = (uint)v;
            while ((u & ~0x7Fu) != 0)
            {
                s.WriteByte((byte)((u & 0x7F) | 0x80));
                u >>= 7;
            }
            s.WriteByte((byte)u);
        }

        private static void Str(Stream s, string v)
        {
            byte[] b = Encoding.UTF8.GetBytes(v);
            VarInt(s, b.Length);
            s.Write(b);
        }

        private static async Task<int> ReadVarInt(Stream s, CancellationToken ct)
        {
            int result = 0;
            byte[] one = new byte[1];
            for (int i = 0; i < 5; i++)
            {
                await s.ReadExactlyAsync(one, ct);
                result |= (one[0] & 0x7F) << (7 * i);
                if ((one[0] & 0x80) == 0)
                    return result;
            }
            throw new IOException("VarInt too long");
        }

        // ---- Minimal DNS SRV lookup (no DNS library in the project; .NET has no SRV API). ----

        private static async Task<(string host, int port)?> SrvAsync(string name)
        {
            IPAddress[] servers;
            try
            {
                servers = NetworkInterface.GetAllNetworkInterfaces()
                    .Where(n => n.OperationalStatus == OperationalStatus.Up && n.NetworkInterfaceType != NetworkInterfaceType.Loopback)
                    .SelectMany(n => n.GetIPProperties().DnsAddresses)
                    .Where(a => a.AddressFamily == AddressFamily.InterNetwork)
                    .Distinct()
                    .Take(2)
                    .ToArray();
            }
            catch
            {
                return null;
            }

            foreach (var dns in servers)
            {
                try
                {
                    var r = await SrvQuery(dns, name);
                    if (r != null)
                        return r;
                }
                catch { }
            }
            return null;
        }

        private static async Task<(string, int)?> SrvQuery(IPAddress dns, string name)
        {
            ushort id = (ushort)RandomNumberGenerator.GetInt32(1, 65535);
            var q = new MemoryStream();
            q.Write(new byte[] { (byte)(id >> 8), (byte)id, 0x01, 0x00, 0, 1, 0, 0, 0, 0, 0, 0 });
            foreach (string label in name.Split('.'))
            {
                byte[] b = Encoding.ASCII.GetBytes(label);
                if (b.Length == 0 || b.Length > 63) return null;
                q.WriteByte((byte)b.Length);
                q.Write(b);
            }
            q.Write(new byte[] { 0, 0, 33, 0, 1 });

            using var udp = new UdpClient(AddressFamily.InterNetwork);
            using var cts = new CancellationTokenSource(TimeSpan.FromSeconds(2));
            await udp.SendAsync(q.ToArray(), new IPEndPoint(dns, 53), cts.Token);
            var res = await udp.ReceiveAsync(cts.Token);
            byte[] m = res.Buffer;

            if (m.Length < 12 || (m[0] << 8 | m[1]) != id || (m[3] & 0x0F) != 0)
                return null;

            int qd = m[4] << 8 | m[5], an = m[6] << 8 | m[7], p = 12;
            for (int i = 0; i < qd; i++) { SkipName(m, ref p); p += 4; }

            (string host, int port, int prio)? best = null;
            for (int i = 0; i < an && p + 10 <= m.Length; i++)
            {
                SkipName(m, ref p);
                int type = m[p] << 8 | m[p + 1];
                int rdlen = m[p + 8] << 8 | m[p + 9];
                p += 10;
                if (type == 33 && rdlen >= 7 && p + rdlen <= m.Length)
                {
                    int prio = m[p] << 8 | m[p + 1];
                    int port = m[p + 4] << 8 | m[p + 5];
                    int t = p + 6;
                    string target = ReadName(m, t).TrimEnd('.');
                    if (target.Length > 0 && port > 0 && (best == null || prio < best.Value.prio))
                        best = (target, port, prio);
                }
                p += rdlen;
            }

            return best == null ? null : (best.Value.host, best.Value.port);
        }

        private static void SkipName(byte[] m, ref int p)
        {
            while (p < m.Length)
            {
                byte l = m[p];
                if (l == 0) { p++; return; }
                if ((l & 0xC0) == 0xC0) { p += 2; return; }
                p += l + 1;
            }
        }

        private static string ReadName(byte[] m, int p)
        {
            var sb = new StringBuilder();
            for (int jumps = 0; p < m.Length && jumps < 16;)
            {
                byte l = m[p];
                if (l == 0) break;
                if ((l & 0xC0) == 0xC0)
                {
                    if (p + 1 >= m.Length) break;
                    p = (l & 0x3F) << 8 | m[p + 1];
                    jumps++;
                    continue;
                }
                if (p + 1 + l > m.Length) break;
                sb.Append(Encoding.ASCII.GetString(m, p + 1, l)).Append('.');
                p += l + 1;
            }
            return sb.ToString();
        }
    }
}

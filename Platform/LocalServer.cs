using System.Net;
using System.Net.Sockets;
using System.Text;
using Nelian.Services.LogService;

namespace Nelian.Platform
{
    /// <summary>
    /// Tiny loopback HTTP server that replaces WebView2's SetVirtualHostNameToFolderMapping.
    /// It serves the shell, embedded assets and the "ui" / "backgrounds" folders of the Nelian
    /// data directory (and nothing else) to the embedded web view on every platform.
    /// </summary>
    internal static class LocalServer
    {
        private const int PreferredPort = 48719;
        private static readonly string[] Folders = { "ui", "backgrounds" };

        private static HttpListener? _listener;
        private static string _root = "";

        public static string Origin { get; private set; } = "";

        /// <summary>Host other processes (game client, second launcher) should connect to; written to bridge.json.</summary>
        public static string BridgeHost => OperatingSystem.IsWindows() ? "localhost" : "127.0.0.1";

        public static void Start(string root, bool bridge = true)
        {
            _root = Path.GetFullPath(root);
            Directory.CreateDirectory(_root);

            // A stable port keeps the page origin (and therefore localStorage) stable between runs.
            var ports = Enumerable.Range(PreferredPort, 10).Append(FreePort());

            foreach (int port in ports)
            {
                var l = new HttpListener();
                l.Prefixes.Add($"http://localhost:{port}/");
                // Off Windows the managed HttpListener binds "localhost" to its first DNS address, which is
                // ::1 on many Linux systems; the game client connects over IPv4, so listen there explicitly.
                // (On Windows http.sys serves "localhost" on both, and an IP prefix would need a URL ACL.)
                if (!OperatingSystem.IsWindows())
                    l.Prefixes.Add($"http://127.0.0.1:{port}/");
                try
                {
                    l.Start();
                    _listener = l;
                    Origin = $"http://localhost:{port}";
                    break;
                }
                catch (Exception)
                {
                    try { l.Close(); } catch { }
                }
            }

            if (_listener == null)
                throw new InvalidOperationException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.LocalServer"));

            _ = Task.Run(LoopAsync);
            if (bridge)
                ClientBridge.Publish(Origin);
        }

        public static void Stop()
        {
            ClientBridge.Unpublish();
            try { _listener?.Stop(); } catch { }
            try { _listener?.Close(); } catch { }
            _listener = null;
        }

        private static int FreePort()
        {
            var t = new TcpListener(IPAddress.Loopback, 0);
            t.Start();
            int port = ((IPEndPoint)t.LocalEndpoint).Port;
            t.Stop();
            return port;
        }

        private static async Task LoopAsync()
        {
            while (_listener is { IsListening: true } l)
            {
                HttpListenerContext ctx;
                try { ctx = await l.GetContextAsync().ConfigureAwait(false); }
                catch { break; }

                _ = Task.Run(() => Handle(ctx));
            }
        }

        private static void Handle(HttpListenerContext ctx)
        {
            var req = ctx.Request;
            var res = ctx.Response;

            try
            {
                // Only this machine. On Windows http.sys listens on every interface for a "localhost" prefix
                // (0.0.0.0:port) and serves any request whose Host header says localhost, so a LAN client
                // could reach it through the PC's network address.
                IPAddress? remote = req.RemoteEndPoint?.Address;
                if (remote == null || !IPAddress.IsLoopback(remote.IsIPv4MappedToIPv6 ? remote.MapToIPv4() : remote))
                {
                    res.StatusCode = 403;
                    return;
                }

                // DNS-rebinding guard: only answer requests addressed to localhost.
                string host = req.Url?.Host ?? "";
                if (!string.Equals(host, "localhost", StringComparison.OrdinalIgnoreCase)
                    && !(host == "127.0.0.1" && !OperatingSystem.IsWindows()))
                {
                    res.StatusCode = 403;
                    return;
                }

                // The game client asking the launcher to add a Microsoft account (token-checked).
                if (ClientBridge.Matches(req))
                {
                    ClientBridge.Handle(ctx);
                    return;
                }

                if (req.HttpMethod != "GET" && req.HttpMethod != "HEAD")
                {
                    res.StatusCode = 403;
                    return;
                }

                string path = Uri.UnescapeDataString(req.Url!.AbsolutePath);

                res.Headers["X-Content-Type-Options"] = "nosniff";
                res.Headers["Cache-Control"] = "no-cache";

                if (path == "/" || path == "/shell")
                {
                    WriteBytes(ctx, Encoding.UTF8.GetBytes(Shell.Html), "text/html; charset=utf-8");
                    return;
                }

                if (path == "/logs")
                {
                    string? page = Nelian.LogViewer.PageHtml;
                    if (page == null) { res.StatusCode = 404; return; }
                    WriteBytes(ctx, Encoding.UTF8.GetBytes(page), "text/html; charset=utf-8");
                    return;
                }

                if (path.StartsWith("/app/", StringComparison.Ordinal))
                {
                    string name = AppAssets.Seasonal(path[5..]);
                    byte[]? asset = AppAssets.Get(name);
                    if (asset == null) { res.StatusCode = 404; return; }
                    // seasonal files change with the month: no day-long cache for them
                    res.Headers["Cache-Control"] = AppAssets.HasSeasonal(path[5..]) ? "no-cache" : "max-age=86400";
                    WriteBytes(ctx, asset, Mime(path));
                    return;
                }

                string[] seg = path.TrimStart('/').Split('/', 2);
                if (seg.Length != 2 || Array.IndexOf(Folders, seg[0]) < 0)
                {
                    res.StatusCode = 404;
                    return;
                }

                string baseDir = Path.GetFullPath(Path.Combine(_root, seg[0])) + Path.DirectorySeparatorChar;
                string file = Path.GetFullPath(Path.Combine(baseDir, seg[1].Replace('/', Path.DirectorySeparatorChar)));

                if (!file.StartsWith(baseDir, StringComparison.OrdinalIgnoreCase) || !File.Exists(file))
                {
                    res.StatusCode = 404;
                    return;
                }

                if (seg[0] == "ui" && file.EndsWith(".html", StringComparison.OrdinalIgnoreCase))
                {
                    string html = File.ReadAllText(file, Encoding.UTF8);
                    WriteBytes(ctx, Encoding.UTF8.GetBytes(InjectBridge(html)), "text/html; charset=utf-8");
                    return;
                }

                ServeFile(ctx, file);
            }
            catch (HttpListenerException) { }
            catch (IOException) { }
            catch (Exception ex)
            {
                Logger.LogError($"LocalServer error: {ex.Message}");
                try { res.StatusCode = 500; } catch { }
            }
            finally
            {
                try { res.Close(); } catch { }
            }
        }

        private static string InjectBridge(string html)
        {
            string tag = "<script>" + Shell.PageBridgeJs + "</script>";
            // lets page CSS work around engine-specific bugs (html[data-os=linux] = WebKitGTK)
            if (Os.IsLinux) tag = "<script>document.documentElement.setAttribute('data-os','linux')</script>" + tag;
            int head = html.IndexOf("<head>", StringComparison.OrdinalIgnoreCase);
            return head >= 0 ? html.Insert(head + 6, tag) : tag + html;
        }

        private static void WriteBytes(HttpListenerContext ctx, byte[] data, string type)
        {
            ctx.Response.ContentType = type;
            ctx.Response.ContentLength64 = data.Length;
            if (ctx.Request.HttpMethod != "HEAD")
                ctx.Response.OutputStream.Write(data, 0, data.Length);
        }

        /// <summary>Static file with HTTP Range support (WebKit needs it to play mp4 wallpapers).</summary>
        private static void ServeFile(HttpListenerContext ctx, string file)
        {
            var res = ctx.Response;
            using var fs = new FileStream(file, FileMode.Open, FileAccess.Read, FileShare.ReadWrite | FileShare.Delete, 81920, FileOptions.SequentialScan);
            long length = fs.Length;
            long start = 0, end = length - 1;

            res.ContentType = Mime(file);
            res.Headers["Accept-Ranges"] = "bytes";
            res.Headers["Cache-Control"] = "max-age=3600";

            string? range = ctx.Request.Headers["Range"];
            if (!string.IsNullOrEmpty(range) && range.StartsWith("bytes=", StringComparison.OrdinalIgnoreCase) && length > 0)
            {
                string[] r = range[6..].Split(',')[0].Split('-');
                bool ok;
                if (r[0].Length == 0)
                {
                    ok = long.TryParse(r[1], out long suffix) && suffix > 0;
                    if (ok) start = Math.Max(0, length - suffix);
                }
                else
                {
                    ok = long.TryParse(r[0], out start);
                    if (ok && r.Length > 1 && r[1].Length > 0)
                        ok = long.TryParse(r[1], out end);
                    end = Math.Min(end, length - 1);
                }

                if (!ok || start > end || start >= length)
                {
                    res.StatusCode = 416;
                    res.Headers["Content-Range"] = $"bytes */{length}";
                    return;
                }

                res.StatusCode = 206;
                res.Headers["Content-Range"] = $"bytes {start}-{end}/{length}";
            }

            long count = length == 0 ? 0 : end - start + 1;
            res.ContentLength64 = count;

            if (ctx.Request.HttpMethod == "HEAD" || count == 0)
                return;

            fs.Seek(start, SeekOrigin.Begin);
            byte[] buffer = new byte[81920];
            while (count > 0)
            {
                int n = fs.Read(buffer, 0, (int)Math.Min(buffer.Length, count));
                if (n <= 0) break;
                res.OutputStream.Write(buffer, 0, n);
                count -= n;
            }
        }

        private static string Mime(string path) => Path.GetExtension(path).ToLowerInvariant() switch
        {
            ".html" => "text/html; charset=utf-8",
            ".js" => "text/javascript; charset=utf-8",
            ".css" => "text/css; charset=utf-8",
            ".json" => "application/json",
            ".png" => "image/png",
            ".jpg" or ".jpeg" => "image/jpeg",
            ".webp" => "image/webp",
            ".gif" => "image/gif",
            ".svg" => "image/svg+xml",
            ".ico" => "image/x-icon",
            ".mp4" => "video/mp4",
            ".webm" => "video/webm",
            _ => "application/octet-stream"
        };
    }

    /// <summary>Files embedded into the assembly (logo, default background, icons).</summary>
    internal static class AppAssets
    {
        private static readonly Dictionary<string, byte[]?> Cache = new(StringComparer.OrdinalIgnoreCase);

        /// <summary>December versions: Cheren in a santa hat, as the logo and as the window / taskbar icon.</summary>
        private static readonly Dictionary<string, string> SeasonalFiles = new(StringComparer.OrdinalIgnoreCase)
        {
            ["splash-logo.png"] = "logo_xmas.png",
            ["icon.ico"] = "icon_xmas.ico",
        };

        /// <summary>
        /// The December file for <paramref name="name"/> when it is December (the PC's own clock, nothing is
        /// asked online) and the build has it; otherwise <paramref name="name"/>.
        /// <c>NELIAN_SEASON=winter|off</c> forces it on or off for testing.
        /// </summary>
        public static string Seasonal(string name)
        {
            if (SeasonalFiles.TryGetValue(name, out string? xmas) && Winter && Get(xmas) != null) return xmas;
            return name;
        }

        public static bool HasSeasonal(string name) => SeasonalFiles.ContainsKey(name);

        public static bool Winter
        {
            get
            {
                string? o = Environment.GetEnvironmentVariable("NELIAN_SEASON");
                if (string.Equals(o, "winter", StringComparison.OrdinalIgnoreCase)) return true;
                if (string.Equals(o, "off", StringComparison.OrdinalIgnoreCase)) return false;
                return DateTime.Now.Month == 12;
            }
        }

        public static byte[]? Get(string name)
        {
            lock (Cache)
            {
                if (Cache.TryGetValue(name, out var cached))
                    return cached;

                using Stream? s = typeof(AppAssets).Assembly.GetManifestResourceStream("assets/" + name);
                byte[]? data = null;
                if (s != null)
                {
                    using var ms = new MemoryStream();
                    s.CopyTo(ms);
                    data = ms.ToArray();
                }

                Cache[name] = data;
                return data;
            }
        }

        /// <summary>Writes an embedded asset to disk (Photino needs a file path for the window icon).</summary>
        public static string? Extract(string name, string dir)
        {
            try
            {
                byte[]? data = Get(name);
                if (data == null)
                    return null;

                Directory.CreateDirectory(dir);
                string path = Path.Combine(dir, name);
                if (!File.Exists(path) || new FileInfo(path).Length != data.Length)
                    File.WriteAllBytes(path, data);
                return path;
            }
            catch
            {
                return null;
            }
        }
    }
}

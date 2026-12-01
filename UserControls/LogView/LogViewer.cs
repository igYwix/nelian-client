using System.Text.Json;
using Nelian.Platform;
using Nelian.Services.LogService;
using Nelian.Services.UI.LanguageService;
using Photino.NET;

namespace Nelian
{
    /// <summary>
    /// Log console in its own window (a second Photino window owned by the main one), so it stays
    /// visible while the launcher is hidden during play — same as the old WinForms LogViewer.
    /// </summary>
    public static class LogViewer
    {
        private static readonly object Sync = new();
        private static readonly List<string> Buffer = new();
        private static PhotinoWindow? _window;
        private static bool _ready;
        private static bool _hooked;
        private static System.Threading.Timer? _flush;
        private static bool _hidden;       // Windows: closed windows are hidden and reused (no reload flash)
        private static bool _placed;       // first open is created off-screen until the page has painted
        private static bool _appClosing;
        private const int Width = 820, Height = 540;

        private static readonly string LogPath = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), ".minecraft", "logs");

        public static bool IsOpen => _window != null && !_hidden;

        public static void OpenLogger() => Ui.Post(OpenOnUi);

        public static void Close() => Ui.Post(() =>
        {
            try { _window?.Close(); } catch { }
        });

        private static string L(string key, string fallback)
        {
            return LanguageManager.Get(key, fallback);
        }

        private static void OpenOnUi()
        {
            Hook();

            if (_window != null)
            {
                try
                {
                    if (_hidden && Os.IsWindows)
                    {
                        _hidden = false;
                        PlaceOverMain(_window);
                        AppWindow.Native.ShowWindow(_window.WindowHandle, AppWindow.Native.SW_SHOW);
                    }

                    _window.SetMinimized(false);
                    if (Os.IsWindows)
                        AppWindow.Native.SetForegroundWindow(_window.WindowHandle);
                }
                catch { }
                return;
            }

            var main = AppHost.NativeWindow;
            if (main == null)
                return;

            _ready = false;
            _hidden = false;
            _placed = !Os.IsWindows;
            lock (Sync) Buffer.Clear();

            // WebView2 paints this colour before the page arrives (default would be a black/white flash).
            if (Os.IsWindows)
                Environment.SetEnvironmentVariable("WEBVIEW2_DEFAULT_BACKGROUND_COLOR", "FF10131B");

            var w = new PhotinoWindow(main) { LogVerbosity = 0 }
                .SetTitle(L("Logs.Text", "Nelian Logs"))
                .SetUseOsDefaultSize(false)
                .SetSize(Width, Height)
                .SetMinSize(560, 360)
                .SetResizable(true)
                .SetContextMenuEnabled(false)
                .SetDevToolsEnabled(false);

            if (Os.IsWindows)
            {
                // Created off-screen, moved into place once the page is ready (see OnMessage "ready").
                w.SetUseOsDefaultLocation(false).SetLocation(new Point(-32000, -32000));
            }
            else
            {
                w.Center();
            }

            if (AppHost.IconFile != null)
                w.SetIconFile(AppHost.IconFile);

            w.RegisterWindowCreatedHandler((s, e) =>
            {
                // PhotinoWindow.WindowHandle throws PlatformNotSupportedException outside Windows.
                if (!Os.IsWindows) return;
                AppWindow.Native.StyleTitleBar(w.WindowHandle, Color.FromArgb(22, 25, 34));
                AppWindow.Native.SetIcon(w.WindowHandle, AppHost.IconFile);
            });
            w.RegisterWebMessageReceivedHandler((s, msg) => OnMessage(msg));
            w.RegisterWindowClosingHandler((s, e) =>
            {
                if (Os.IsWindows && !_appClosing && _window == w)
                {
                    // Hide instead of destroying so the next open is instant.
                    _hidden = true;
                    AppWindow.Native.ShowWindow(w.WindowHandle, AppWindow.Native.SW_HIDE);
                    return true;
                }

                _window = null;
                _ready = false;
                return false;
            });

            _window = w;
            w.Load(new Uri(LocalServer.Origin + "/logs"));
            // Photino's message loop is already running, so this only creates the window.
            w.WaitForClose();
        }

        /// <summary>Centers the log window over the launcher window, inside the visible screen.</summary>
        private static void PlaceOverMain(PhotinoWindow w)
        {
            try
            {
                var main = AppHost.NativeWindow;
                if (main == null)
                    return;

                var size = w.Size;
                int ww = size.Width > 0 ? size.Width : Width, hh = size.Height > 0 ? size.Height : Height;
                int x = main.Left + (main.Width - ww) / 2;
                int y = main.Top + (main.Height - hh) / 2;
                w.MoveTo(Math.Max(0, x), Math.Max(0, y), false);
            }
            catch { }
        }

        private static void Hook()
        {
            if (_hooked)
                return;

            _hooked = true;
            AppHost.Closed += () => _appClosing = true;
            Logger.LogEntryAdded += (s, line) =>
            {
                if (_window == null)
                    return;

                lock (Sync)
                    Buffer.Add(line);
            };
            _flush = new System.Threading.Timer(_ => Flush(), null, 150, 150);
        }

        private static void Send(object message)
        {
            var w = _window;
            if (w == null)
                return;

            string json = JsonSerializer.Serialize(message);
            Ui.Post(() =>
            {
                try { if (_window == w) w.SendWebMessage(json); } catch { }
            });
        }

        private static void Flush()
        {
            if (!_ready)
                return;

            string[] lines;
            lock (Sync)
            {
                if (Buffer.Count == 0)
                    return;

                lines = Buffer.ToArray();
                Buffer.Clear();
            }

            Send(new { t = "append", lines });
        }

        private static void OnMessage(string raw)
        {
            try
            {
                using var doc = JsonDocument.Parse(raw);
                var r = doc.RootElement;
                string t = r.TryGetProperty("t", out var tv) ? tv.GetString() ?? "" : "";

                switch (t)
                {
                    case "ready":
                        lock (Sync) Buffer.Clear();
                        _ready = true;
                        // Photino sets its own (host exe) icon after WindowCreated; set ours again, like the main window.
                        if (Os.IsWindows && _window != null)
                            AppWindow.Native.SetIcon(_window.WindowHandle, AppHost.IconFile);
                        if (!_placed && _window != null)
                        {
                            _placed = true;
                            var w = _window;
                            // Give the page a frame to paint before it becomes visible on screen.
                            _ = Task.Delay(60).ContinueWith(_ => Ui.Post(() =>
                            {
                                if (_window != w) return;
                                // The taskbar button was made while the window still had the host's (.NET) icon and
                                // keeps it; hiding and showing again rebuilds the button with ours. It is off-screen here.
                                if (Os.IsWindows)
                                {
                                    AppWindow.Native.ShowWindow(w.WindowHandle, AppWindow.Native.SW_HIDE);
                                    AppWindow.Native.SetIcon(w.WindowHandle, AppHost.IconFile);
                                }
                                PlaceOverMain(w);
                                if (Os.IsWindows)
                                {
                                    AppWindow.Native.ShowWindow(w.WindowHandle, AppWindow.Native.SW_SHOW);
                                    AppWindow.Native.SetForegroundWindow(w.WindowHandle);
                                }
                            }));
                        }
                        Send(new
                        {
                            t = "init",
                            lines = Logger.GetHistory(),
                            labels = new
                            {
                                lfolder = L("logs", "Open Logs File"),
                                llatest = L("logs.openlatest", "Open latest.log"),
                                lexport = L("logs.export", "Export"),
                                lcopy = L("logs.copy", "Copy"),
                                copied = L("logs.coppied", "Copied!")
                            }
                        });
                        break;

                    case "folder":
                        if (Directory.Exists(LogPath))
                            Os.OpenFolder(LogPath);
                        break;

                    case "latest":
                        string latest = Path.Combine(LogPath, "latest.log");
                        if (File.Exists(latest))
                            Os.Open(latest);
                        break;

                    case "export":
                        string text = r.TryGetProperty("text", out var tx) && tx.ValueKind == JsonValueKind.String ? tx.GetString() ?? "" : "";
                        using (var sfd = new SaveFileDialog
                        {
                            Filter = "Text|*.txt",
                            DefaultExt = "txt",
                            FileName = $"Log_{DateTime.Now:yyyyMMdd_HHmmss}.txt"
                        })
                        {
                            if (sfd.ShowDialog() == DialogResult.OK)
                            {
                                try { File.WriteAllText(sfd.FileName, text); }
                                catch (Exception ex) { Logger.LogError($"Log export failed: {ex.Message}"); }
                            }
                        }
                        break;
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"Log window message error: {ex.Message}");
            }
        }

        internal const string Html = """
<!doctype html>
<html><head><meta charset="utf-8"><title>Logs</title>
<style>
*{box-sizing:border-box;margin:0;padding:0}
html,body{height:100%;overflow:hidden;background:rgb(16,19,27);color:#fff;font:12px "Segoe UI",-apple-system,BlinkMacSystemFont,"Ubuntu","Noto Sans",sans-serif;user-select:none;-webkit-user-select:none}
body{display:flex;flex-direction:column}
#lh{display:flex;align-items:center;gap:8px;padding:10px 12px;margin:10px 10px 0;background:rgb(22,25,34);border:1px solid rgb(40,43,52);border-radius:10px}
#lh span{margin-right:auto}
.btn{height:35px;padding:0 14px;border-radius:8px;border:1px solid rgb(60,63,75);background:rgb(35,38,48);color:#fff;font:inherit;cursor:pointer;transition:background-color .15s ease}
.btn:hover{background:rgb(45,48,60)}
.btn.pri{background:rgb(52,152,219);border-color:transparent}.btn.pri:hover{background:rgb(72,170,235)}
.btn.ok{background:rgb(46,204,113)!important}
.btn[disabled]{opacity:.45;pointer-events:none}
#lt{flex:1;margin:10px;overflow:auto;font:13px/1.45 Consolas,"SF Mono",Menlo,"DejaVu Sans Mono","Liberation Mono",monospace;color:rgb(220,220,220);white-space:pre-wrap;word-break:break-word;padding:4px 6px;user-select:text;-webkit-user-select:text;cursor:default}
#lt>div{cursor:text}
#lt div{user-select:text;-webkit-user-select:text}
.e{color:rgb(255,100,100)}.w{color:rgb(255,200,100)}.o{color:rgb(180,210,240)}.c{color:rgb(100,220,255)}.d{color:rgb(200,200,200)}
</style></head>
<body>
<div id="lh"><span></span><button class="btn" id="lfolder">Open Logs File</button><button class="btn" id="llatest">Open latest.log</button><button class="btn" id="lexport">Export</button><button class="btn pri" id="lcopy" disabled>Copy</button></div>
<div id="lt"></div>
<script>
(function(){
const ext=window.external,$=id=>document.getElementById(id);
const send=o=>{try{ext.sendMessage(JSON.stringify(o))}catch(e){}};
const cls=l=>l.includes("[ERROR]")||l.includes("[MC-ERR]")?"e":l.includes("[WARN]")?"w":l.includes("[MC-OUT]")?"o":l.includes("[CML]")?"c":l.includes("[DEBUG]")?"d":"";
function add(lines){
const t=$("lt"),stick=t.scrollTop+t.clientHeight>=t.scrollHeight-30,f=document.createDocumentFragment();
lines.forEach(l=>{const d=document.createElement("div");const c=cls(l);if(c)d.className=c;d.textContent=l;f.appendChild(d)});
t.appendChild(f);while(t.childNodes.length>5000)t.removeChild(t.firstChild);
$("lcopy").disabled=!t.childNodes.length;if(stick)t.scrollTop=t.scrollHeight;
}
function copy(s){
const b=$("lcopy"),o=b.textContent,done=()=>{b.classList.add("ok");b.textContent=b.dataset.copied||"Copied!";setTimeout(()=>{b.classList.remove("ok");b.textContent=o},2000)};
const fb=()=>{const a=document.createElement("textarea");a.value=s;a.style.position="fixed";a.style.opacity="0";document.body.appendChild(a);a.select();try{document.execCommand("copy")}catch(e){}a.remove();done()};
if(navigator.clipboard&&navigator.clipboard.writeText)navigator.clipboard.writeText(s).then(done,fb);else fb();
}
$("lcopy").onclick=()=>copy($("lt").innerText);
$("lfolder").onclick=()=>send({t:"folder"});
$("llatest").onclick=()=>send({t:"latest"});
$("lexport").onclick=()=>send({t:"export",text:$("lt").innerText});
document.addEventListener("contextmenu",e=>{if(!e.target.closest("#lt"))e.preventDefault()});
document.addEventListener("keydown",e=>{const k=(e.key||"").toLowerCase(),c=e.ctrlKey||e.metaKey;if(k==="f5"||k==="f12"||(c&&k.length===1&&"rpfgjus+-=0".includes(k)))e.preventDefault()},true);
ext.receiveMessage(raw=>{let m;try{m=JSON.parse(raw)}catch(e){return}
if(m.t==="init"){const L=m.labels||{};["lfolder","llatest","lexport","lcopy"].forEach(k=>{if(L[k])$(k).textContent=L[k]});if(L.copied)$("lcopy").dataset.copied=L.copied;$("lt").textContent="";add(m.lines||[]);$("lt").scrollTop=$("lt").scrollHeight}
else if(m.t==="append")add(m.lines||[]);});
send({t:"ready"});
})();
</script>
</body></html>
""";
    }
}

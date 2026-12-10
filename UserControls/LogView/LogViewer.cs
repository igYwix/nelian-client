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
                Environment.SetEnvironmentVariable("WEBVIEW2_DEFAULT_BACKGROUND_COLOR", "FF1C1C1E");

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
                AppWindow.Native.StyleTitleBar(w.WindowHandle, Color.FromArgb(28, 28, 30));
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
                {
                    Buffer.Add(line);
                    // the page keeps 5000 lines; while the window is hidden nothing is sent, so cap what waits here too
                    if (Buffer.Count > MaxLines + 500)
                        Buffer.RemoveRange(0, Buffer.Count - MaxLines);
                }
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

        private const int MaxLines = 5000;

        private static void Flush()
        {
            // a closed (hidden) window gets nothing: during play the game logs a lot and the hidden page would
            // keep building and trimming DOM lines; they are delivered at once when the window is shown again
            if (!_ready || _hidden)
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
                                copied = L("logs.coppied", "Copied!"),
                                all = L("logs.all", "All"),
                                errors = L("logs.errors", "Errors"),
                                warnings = L("logs.warnings", "Warnings"),
                                search = L("logs.search", "Search logs"),
                                jump = L("logs.jump", "Jump to latest"),
                                lines = L("logs.lines", "{0} lines"),
                                empty = L("logs.empty", "No log lines yet."),
                                nomatch = L("logs.nomatch", "No matching lines.")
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
html,body{height:100%;overflow:hidden;background:#1c1c1e;color:#fff;font:12px "Segoe UI Variable Text","Segoe UI",-apple-system,BlinkMacSystemFont,"Ubuntu","Cantarell","Noto Sans",sans-serif;user-select:none;-webkit-user-select:none;-webkit-font-smoothing:antialiased}
body{display:flex;flex-direction:column}
button,input{font:inherit;color:inherit}
button{border:0;background:none;cursor:pointer}
:focus{outline:none}
button:focus-visible,input:focus-visible{outline:2px solid rgba(255,255,255,.9);outline-offset:1px}
#lh{flex:none;display:flex;align-items:center;gap:6px;height:48px;padding:0 10px 0 12px;border-bottom:1px solid rgba(255,255,255,.06)}
.seg{position:relative;display:flex;flex:none;padding:2px;border-radius:8px;background:rgba(255,255,255,.06)}
.seg button{position:relative;z-index:1;height:26px;padding:0 10px;border-radius:6px;display:flex;align-items:center;gap:6px;color:rgba(255,255,255,.7);transition:color .1s linear}
.seg button:hover,.seg button.on{color:#fff}
.seg i{position:absolute;left:0;top:2px;height:26px;border-radius:6px;background:rgba(255,255,255,.12);transition:transform .25s cubic-bezier(0,0,0,1),width .25s cubic-bezier(0,0,0,1)}
.seg b{min-width:18px;height:16px;padding:0 5px;border-radius:4px;font-size:10px;font-weight:600;line-height:16px;text-align:center}
.seg b:empty{display:none}
#ne{background:rgba(255,153,164,.16);color:#ff99a4}
#nw{background:rgba(245,196,107,.16);color:#f5c46b}
.sr{position:relative;flex:1;min-width:120px;max-width:280px;margin-left:6px}
.sr svg{position:absolute;left:9px;top:50%;width:14px;height:14px;margin-top:-7px;color:rgba(255,255,255,.45);pointer-events:none}
.sr input{width:100%;height:30px;padding:0 10px 0 30px;border-radius:6px;border:1px solid rgba(255,255,255,.07);background:rgba(255,255,255,.05);user-select:text;-webkit-user-select:text;transition:background-color .083s linear,border-color .083s linear}
.sr input::placeholder{color:rgba(255,255,255,.4)}
.sr input:hover{background:rgba(255,255,255,.07)}
.sr input:focus{background:rgba(0,0,0,.25);border-color:rgba(255,255,255,.18)}
.sp{flex:1}
.bt{flex:none;height:30px;padding:0 10px;border-radius:6px;display:flex;align-items:center;gap:6px;color:rgba(255,255,255,.85);white-space:nowrap;transition:background-color .083s linear,color .083s linear}
.bt:hover{background:rgba(255,255,255,.07);color:#fff}
.bt:active{background:rgba(255,255,255,.04)}
.bt svg{width:15px;height:15px;flex:none;fill:none;stroke:currentColor;stroke-width:1.6;stroke-linecap:round;stroke-linejoin:round}
.bt[disabled]{opacity:.4;pointer-events:none}
.bt.ok{color:#6ccb5f}
@media(max-width:760px){.bt span{display:none}.bt{padding:0 8px}}
#wrap{position:relative;flex:1;min-height:0}
#lt{position:absolute;inset:0;overflow:auto;padding:8px 0 20px;font:12.5px/1.55 "Cascadia Mono",Consolas,"SF Mono",Menlo,"DejaVu Sans Mono","Liberation Mono",monospace;color:rgba(255,255,255,.86);white-space:pre-wrap;word-break:break-word;user-select:text;-webkit-user-select:text;cursor:text}
#lt div{padding:0 14px 0 12px;border-left:2px solid transparent}
#lt div:hover{background:rgba(255,255,255,.035)}
#lt .e{color:#ff99a4;border-left-color:rgba(255,153,164,.7);background:rgba(255,153,164,.05)}
#lt .w{color:#f5c46b}
#lt .c{color:#7dd3fc}
#lt .d{color:rgba(255,255,255,.45)}
#lt .x,#lt.fe div:not(.e),#lt.fw div:not(.w){display:none}
#lt::-webkit-scrollbar{width:12px}
#lt::-webkit-scrollbar-thumb{background:rgba(255,255,255,.16);border-radius:6px;border:4px solid transparent;background-clip:padding-box}
#lt::-webkit-scrollbar-thumb:hover{background-color:rgba(255,255,255,.3)}
#em{position:absolute;left:0;right:0;top:42%;text-align:center;color:rgba(255,255,255,.45);font-size:13px;pointer-events:none}
#em:empty{display:none}
#jb{position:absolute;right:20px;bottom:16px;height:32px;padding:0 12px;border-radius:8px;display:flex;align-items:center;gap:6px;background:#2c2c2e;border:1px solid rgba(255,255,255,.1);box-shadow:0 8px 20px rgba(0,0,0,.35);opacity:0;transform:translateY(6px);pointer-events:none;transition:opacity .15s linear,transform .2s cubic-bezier(0,0,0,1),background-color .083s linear}
#jb.on{opacity:1;transform:none;pointer-events:auto}
#jb:hover{background:#3a3a3c}
#jb svg{width:14px;height:14px;fill:none;stroke:currentColor;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round}
#st{flex:none;height:24px;padding:0 14px;display:flex;align-items:center;border-top:1px solid rgba(255,255,255,.06);color:rgba(255,255,255,.45);font-size:11px;font-variant-numeric:tabular-nums}
</style></head>
<body>
<div id="lh">
<div class="seg" id="lv"><i></i><button data-l="" class="on"><span id="tall">All</span></button><button data-l="e"><span id="terr">Errors</span><b id="ne"></b></button><button data-l="w"><span id="twarn">Warnings</span><b id="nw"></b></button></div>
<label class="sr"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/></svg><input id="q" type="text" spellcheck="false" autocomplete="off" placeholder="Search logs"></label>
<div class="sp"></div>
<button class="bt" id="lfolder"><svg viewBox="0 0 24 24"><path d="M3.5 7a2 2 0 0 1 2-2h3.8l2 2h7.2a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z"/></svg><span>Open Logs</span></button>
<button class="bt" id="llatest"><svg viewBox="0 0 24 24"><path d="M14 3.5H7.5a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h9a2 2 0 0 0 2-2V8z"/><path d="M14 3.5V8h4.5M9 13h6M9 16.5h4"/></svg><span>latest.log</span></button>
<button class="bt" id="lexport" disabled><svg viewBox="0 0 24 24"><path d="M12 4v11M7.5 10.5 12 15l4.5-4.5M5 19.5h14"/></svg><span>Export</span></button>
<button class="bt" id="lcopy" disabled><svg viewBox="0 0 24 24"><rect x="8.5" y="8.5" width="11" height="11" rx="2"/><path d="M15.5 8.5V6.5a2 2 0 0 0-2-2h-7a2 2 0 0 0-2 2v7a2 2 0 0 0 2 2h2"/></svg><span>Copy</span></button>
</div>
<div id="wrap"><div id="lt"></div><div id="em"></div><button id="jb"><svg viewBox="0 0 24 24"><path d="M12 5v13M6.5 12.5 12 18l5.5-5.5"/></svg><span>Jump to latest</span></button></div>
<div id="st"><span id="ln"></span></div>
<script>
(function(){
const ext=window.external,$=id=>document.getElementById(id);
const send=o=>{try{ext.sendMessage(JSON.stringify(o))}catch(e){}};
const MAX=5000,T=$("lt");
let L={},lvl="",q="",ne=0,nw=0,qt=0;
// level from the launcher's own tags and Minecraft's "[thread/LEVEL]"
const cls=l=>l.includes("[ERROR]")||l.includes("[MC-ERR]")||l.includes("/ERROR]")||l.includes("/FATAL]")?"e":l.includes("[WARN]")||l.includes("/WARN]")?"w":l.includes("[CML]")?"c":l.includes("[DEBUG]")?"d":"";
const atBottom=()=>T.scrollTop+T.clientHeight>=T.scrollHeight-30;
function seg(){const g=$("lv"),on=g.querySelector("button.on"),i=g.querySelector("i");if(on&&on.offsetWidth){i.style.width=on.offsetWidth+"px";i.style.transform="translateX("+on.offsetLeft+"px)"}}
function status(){
const n=T.childNodes.length;
$("ln").textContent=(L.lines||"{0} lines").replace("{0}",n);
$("ne").textContent=ne||"";$("nw").textContent=nw||"";
const any=!!T.querySelector(lvl?"div."+lvl+":not(.x)":"div:not(.x)");
$("em").textContent=!n?(L.empty||"No log lines yet."):any?"":(L.nomatch||"No matching lines.");
$("lcopy").disabled=$("lexport").disabled=!any;
seg()
}
function add(lines){
const stick=atBottom(),f=document.createDocumentFragment();
lines.forEach(l=>{const d=document.createElement("div"),c=cls(l);if(c)d.className=c;if(c==="e")ne++;else if(c==="w")nw++;d.textContent=l;if(q&&!l.toLowerCase().includes(q))d.classList.add("x");f.appendChild(d)});
T.appendChild(f);
let over=T.childNodes.length-MAX;
while(over-->0){const r=T.firstChild;if(r.classList.contains("e"))ne--;else if(r.classList.contains("w"))nw--;r.remove()}
status();
if(stick)T.scrollTop=T.scrollHeight;
}
function refilter(){
T.className=lvl?"f"+lvl:"";
for(const d of T.children)d.classList.toggle("x",!!q&&!d.textContent.toLowerCase().includes(q));
status();T.scrollTop=T.scrollHeight;$("jb").classList.remove("on")
}
$("lv").addEventListener("click",e=>{const b=e.target.closest("button");if(!b||b.dataset.l===lvl)return;lvl=b.dataset.l;$("lv").querySelectorAll("button").forEach(x=>x.classList.toggle("on",x===b));refilter()});
$("q").addEventListener("input",()=>{clearTimeout(qt);qt=setTimeout(()=>{q=$("q").value.trim().toLowerCase();refilter()},120)});
$("q").addEventListener("keydown",e=>{if(e.key==="Escape"&&$("q").value){e.stopPropagation();$("q").value="";q="";refilter()}});
T.addEventListener("scroll",()=>$("jb").classList.toggle("on",!atBottom()),{passive:true});
$("jb").onclick=()=>{T.scrollTop=T.scrollHeight};
function copy(s){
const b=$("lcopy"),sp=b.querySelector("span"),o=sp.textContent,done=()=>{b.classList.add("ok");sp.textContent=L.copied||"Copied!";setTimeout(()=>{b.classList.remove("ok");sp.textContent=o},2000)};
const fb=()=>{const a=document.createElement("textarea");a.value=s;a.style.position="fixed";a.style.opacity="0";document.body.appendChild(a);a.select();try{document.execCommand("copy")}catch(e){}a.remove();done()};
if(navigator.clipboard&&navigator.clipboard.writeText)navigator.clipboard.writeText(s).then(done,fb);else fb();
}
// what is shown (level filter and search applied) is what gets copied / exported
$("lcopy").onclick=()=>copy(T.innerText);
$("lexport").onclick=()=>send({t:"export",text:T.innerText});
$("lfolder").onclick=()=>send({t:"folder"});
$("llatest").onclick=()=>send({t:"latest"});
addEventListener("resize",seg);
document.addEventListener("contextmenu",e=>{if(!e.target.closest("#lt,#q"))e.preventDefault()});
document.addEventListener("keydown",e=>{const k=(e.key||"").toLowerCase(),c=e.ctrlKey||e.metaKey;
if(c&&k==="f"){e.preventDefault();$("q").focus();$("q").select();return}
if(k==="f5"||k==="f12"||(c&&k.length===1&&"rpgjus+-=0".includes(k)))e.preventDefault()},true);
ext.receiveMessage(raw=>{let m;try{m=JSON.parse(raw)}catch(e){return}
if(m.t==="init"){
L=m.labels||{};
const set=(id,v)=>{if(v)$(id).textContent=v};
set("tall",L.all);set("terr",L.errors);set("twarn",L.warnings);
["lfolder","llatest","lexport","lcopy"].forEach(k=>{if(L[k])$(k).querySelector("span").textContent=L[k]});
if(L.jump)$("jb").querySelector("span").textContent=L.jump;
if(L.search)$("q").placeholder=L.search;
T.textContent="";ne=nw=0;add(m.lines||[]);T.scrollTop=T.scrollHeight
}
else if(m.t==="append")add(m.lines||[])});
status();
send({t:"ready"});
})();
</script>
</body></html>
""";
    }
}

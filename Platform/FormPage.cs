using Nelian.Services.LogService;
using Nelian.Forms.Hosting;
using Nelian.Services.UI.Backend;
using Nelian.Services.UI.LanguageService;

namespace Nelian.Platform
{
    /// <summary>
    /// A Nelian.Forms form in one of the launcher's page iframes (EmbeddedHost), talking to C# through the shell's page
    /// bridge (chrome.webview) like the HTML pages do. Used by <see cref="FormPage"/> and by backends that keep their
    /// logic and only swap their HTML for a form (AccountManagerbackend).
    /// </summary>
    public sealed class FormView : IDisposable
    {
        // Launcher-only page helpers that need the browser (not the form runtime). C# asks with a "nel_*" message
        // (DeliverToView) and the answer comes back as a "nel_*" message, answered in FormView before the form sees it.
        //   nel_crop: a picture (data URI) cover-cropped to a size x size PNG (instance icons; small pixel art stays sharp).
        //   nel_region: parts of a skin/cape texture (in 64-px texture units) drawn over each other into a w x h PNG
        //               (skin heads: face + hat layer; cape fronts).
        //   nel_blur: a picture made very soft and dark once, as a small PNG (a CSS blur is worked out again every frame).
        //   nel_size: a control's size on screen (the splash panel grows to its content's size).
        private const string PageHelpers = """
window.chrome.webview.addEventListener('message',function(e){
var m;try{m=JSON.parse(e.data)}catch(x){return}
if(m&&m.t==='nel_wpinfo'){
var ans=function(d){window.chrome.webview.postMessage(JSON.stringify({t:'nel_wpinfo',id:m.id,data:d}))};
try{parent.__nelTheme.wpInfo(m.it).then(function(r){ans(JSON.stringify(r))},function(){ans(null)})}catch(x){ans(null)}
return}
if(m&&m.t==='nel_size'){
var se=document.getElementById(m.el);
window.chrome.webview.postMessage(JSON.stringify({t:'nel_size',id:m.id,data:se?se.offsetWidth+','+se.offsetHeight:null}));
return}
if(m&&m.t==='nel_blur'){
var bi=new Image(),put=function(d){window.chrome.webview.postMessage(JSON.stringify({t:'nel_blur',id:m.id,data:d}))};
bi.onload=function(){try{
var step=function(from,w){var c=document.createElement('canvas');c.width=w;c.height=Math.max(1,Math.round(w*bi.naturalHeight/bi.naturalWidth));var g=c.getContext('2d');g.imageSmoothingEnabled=true;g.imageSmoothingQuality='high';g.drawImage(from,0,0,c.width,c.height);return c};
var c=bi;[320,160,80,40,20,40,80,160,320].forEach(function(w){c=step(c,w)});
var g=c.getContext('2d');g.fillStyle='rgba(0,0,0,.5)';g.fillRect(0,0,c.width,c.height);put(c.toDataURL('image/png'))}catch(x){put(null)}};
bi.onerror=function(){put(null)};bi.src=m.src;return}
if(!m||(m.t!=='nel_crop'&&m.t!=='nel_region'))return;
if(m.t==='nel_region'){
var ri=new Image();
ri.onload=function(){try{var f=Math.max(1,Math.floor(ri.width/64)),c=document.createElement('canvas');c.width=m.w;c.height=m.h;var g=c.getContext('2d');g.imageSmoothingEnabled=false;m.parts.forEach(function(p){g.drawImage(ri,p[0]*f,p[1]*f,p[2]*f,p[3]*f,0,0,m.w,m.h)});window.chrome.webview.postMessage(JSON.stringify({t:'nel_region',id:m.id,data:c.toDataURL('image/png')}))}catch(x){window.chrome.webview.postMessage(JSON.stringify({t:'nel_region',id:m.id,data:null}))}};
ri.onerror=function(){window.chrome.webview.postMessage(JSON.stringify({t:'nel_region',id:m.id,data:null}))};
ri.src=m.src;return}
function done(d){window.chrome.webview.postMessage(JSON.stringify({t:'nel_crop',id:m.id,data:d}))}
var im=new Image();
im.onload=function(){try{var S=m.size,c=document.createElement('canvas');c.width=c.height=S;var g=c.getContext('2d'),w=im.naturalWidth,h=im.naturalHeight,k=Math.min(w,h);g.imageSmoothingQuality='high';g.imageSmoothingEnabled=k>=S;g.drawImage(im,(w-k)/2,(h-k)/2,k,k,0,0,S,S);done(c.toDataURL('image/png'))}catch(x){done(null)}};
im.onerror=function(){done(null)};
im.src=m.src;
});
""";

        // The launcher's control look on top of the form runtime's defaults (same sizes and tones as its HTML pages had:
        // text boxes, drop-downs, sliders, settings cards). A control's own "style" in the schema still wins.
        private const string Look = """
body{--nf-bg:rgb(var(--sfr));--nf-fg2:var(--mut);--nf-popup:rgb(var(--sf2r));--nf-ctl:rgba(255,255,255,.06);--nf-ctl-hover:rgba(255,255,255,.084);--nf-ctl-press:rgba(255,255,255,.035);--nf-ctl-line:rgba(255,255,255,.07);--nf-input:rgba(255,255,255,.06);--nf-input-focus:rgba(0,0,0,.3)}
.nf-btn{border-bottom-color:rgba(255,255,255,.035);font-size:13px;padding:0 14px}
.nf-btn.nf-accent{padding:0 16px}
.nf-input{padding:0 11px;font-size:13px;border-color:rgba(255,255,255,.08);border-bottom-color:rgba(255,255,255,.55)}
.nf-input:focus{border-bottom-color:var(--pl)}
.nf-input::placeholder{color:rgba(255,255,255,.45)}
.nf-input:disabled{opacity:.4}
.nf-select select{padding-left:11px;font-size:13px;border-bottom-color:rgba(255,255,255,.035)}
.nf-cbpop{border-color:rgba(255,255,255,.09)}
.nf-cbitem{font-size:13px}
.nf-cbitem+.nf-cbitem{margin-top:2px}
.nf-navind,.nf-cbitem.nf-on::before{background:var(--pl)}
.nf-toggle .nf-tgl{border-color:rgba(255,255,255,.28);background:rgba(255,255,255,.08)}
.nf-toggle .nf-tgl::after{background:rgba(255,255,255,.75)}
.nf-range::-webkit-slider-runnable-track{background:linear-gradient(90deg,var(--pu) var(--nf-pct),rgba(255,255,255,.16) var(--nf-pct))}
.nf-range::-webkit-slider-thumb{width:16px;height:16px;margin-top:-6px;border:0;background:#fff;box-shadow:0 1px 4px rgba(0,0,0,.4)}
.nf-range:active::-webkit-slider-thumb{box-shadow:0 0 0 5px rgba(var(--pr),.35),0 1px 4px rgba(0,0,0,.4)}
.nf-scard{min-height:68px;border-radius:6px;border-color:rgba(0,0,0,.1);background:rgba(255,255,255,.05)}
.nf-scard:hover{background:rgba(255,255,255,.065)}
.nf-scard .nf-sslot{gap:10px;max-width:60%}
.nf-scard .nf-sicon,.nf-scard .nf-sicon img{width:20px;height:20px}
.nf-label b{color:#fff;font-weight:600}
body{--tile:rgba(255,255,255,.04);--tile-on:rgba(var(--pr),.12)}
body{--glass:rgba(var(--sf2r),var(--ga,.5))}
body.opaque{--glass:rgba(var(--sf2r),var(--sa,.97));--tile:rgba(var(--sf2r),var(--sa));--tile-on:rgba(var(--pr),.25)}
body.noblur *,body.perf *{backdrop-filter:none!important}
.nf-sdesc{margin-top:1px;white-space:pre-line}
.nf-nav,.nf-navtop{gap:4px}
.nf-navitem{height:36px;gap:14px;font-size:13px}
.nf-navicon,.nf-navicon img{width:16px;height:16px;border-radius:0}
.nf-navind{left:0}
@media (prefers-reduced-motion:reduce){#sheet,#sheet>*{transition-duration:.01s!important;transition-delay:0s!important}}
""";
        private static readonly string LookJson = System.Text.Json.JsonSerializer.Serialize(Look);

        // The page bridge (PageBridgeJs) gives every iframe window.chrome.webview; Nelian.Forms uses window.external.
        private static readonly string Bridge =
            "var LOOK=" + LookJson + ";" +
            "window.external={sendMessage:function(m){window.chrome.webview.postMessage(m)}," +
            "receiveMessage:function(cb){window.chrome.webview.addEventListener('message',function(e){cb(e.data)})}};" + ThemeMirror + PageHelpers;

        // The launcher's look (accent, theme surfaces, Transparency/Blur levels, Performance Mode) is computed by the
        // shell's theme service (CSS variables on the shell's <html>, classes on its <body>). A form page copies them and
        // follows changes, so schemas can use rgba(var(--sf2r),var(--ga)), var(--pu), blur(calc(30px*var(--bk))).
        // Set on <body>: the form runtime rewrites <html>'s inline style on every render.
        private const string ThemeMirror = """
(function(){
var V=['--bar','--pu','--pl','--pd','--pdr','--pr','--plr','--sfr','--sf2r','--ga','--sa','--bk'];
var D={'--bar':'22,13,38','--pu':'#6f5fd0','--pl':'#a59af0','--pr':'111,95,208','--plr':'165,154,240','--sfr':'32,32,32','--sf2r':'44,44,44','--ga':'.5','--sa':'.97','--bk':'1','--mut':'#9f9fa6','--bd':'rgba(255,255,255,.075)'};
function src(){try{var d=parent.document;return d&&d.body&&parent.__nelTheme?d:null}catch(e){return null}}
function sync(){
var b=document.body;if(!b)return;
var d=src(),cs=d?getComputedStyle(d.documentElement):null;
for(var k in D)if(!b.style.getPropertyValue(k))b.style.setProperty(k,D[k]);
V.forEach(function(k){var v=cs&&cs.getPropertyValue(k).trim();if(cs){if(v||D[k])b.style.setProperty(k,v||D[k]);else b.style.removeProperty(k)}});   // the shell removes the accent for the default wallpaper
b.style.setProperty('--nf-accent','rgb('+b.style.getPropertyValue('--pr')+')');
if(!document.getElementById('nel-look')){var st=document.createElement('style');st.id='nel-look';st.textContent=LOOK;document.head.appendChild(st)}
if(d)['opaque','noblur','perf','no3d'].forEach(function(c){b.classList.toggle(c,d.body.classList.contains(c))});
}
function watch(){
sync();var d=src();if(!d){setTimeout(watch,500);return}
var mo=new MutationObserver(sync);
mo.observe(d.documentElement,{attributes:true,attributeFilter:['style','data-theme']});
mo.observe(d.body,{attributes:true,attributeFilter:['class']});
}
if(document.readyState==='loading')addEventListener('DOMContentLoaded',watch);else watch();
})();
""";

        private readonly string _id;
        private readonly WebView _view;
        private readonly EmbeddedHost _host;

        public Nelian.Forms.Form Form => _host.Form;

        /// <summary>The page's top-centre cards. Downloads show on every page, like the HTML pages did.</summary>
        public Nelian.Pages.CardStack Cards { get; }

        private void OnDownloadCard(string id, string title, int pct, string state, string label) =>
            Ui.Post(() => Cards.Show(id, state, title, label, pct));

        /// <param name="downloadCards">False for a form that is not a page (the splash): no download cards on it.</param>
        public FormView(string id, Nelian.Forms.Form form, bool downloadCards = true)
        {
            UseLauncherStrings();
            _id = id;
            _view = new WebView(id);
            _host = new EmbeddedHost(form, json => AppHost.DeliverToView(id, json));
            Cards = new Nelian.Pages.CardStack(form);
            if (downloadCards)
                MainBackend.DownloadCard += OnDownloadCard;
            _view.WebMessageReceived += (_, e) =>
            {
                string m = e.TryGetWebMessageAsString();
                if (m.StartsWith("{\"t\":\"nel_", StringComparison.Ordinal)) Helper(m);
                // Queued, not run here: this is still inside the main WebView2's event handler, and a WebView2 created
                // before that returns never starts (the Microsoft sign-in window stayed blank).
                else Ui.Post(() => _host.Receive(m));
            };
        }

        private readonly Dictionary<int, TaskCompletionSource<string?>> _pending = new();
        private int _seq;

        /// <summary>The picture cover-cropped to a size x size PNG data URI by the page (null if it can't be read).</summary>
        public Task<string?> CropImageAsync(string dataUri, int size)
        {
            var tcs = new TaskCompletionSource<string?>(TaskCreationOptions.RunContinuationsAsynchronously);
            int id;
            lock (_pending) { id = ++_seq; _pending[id] = tcs; }
            AppHost.DeliverToView(_id, System.Text.Json.JsonSerializer.Serialize(new { t = "nel_crop", id, src = dataUri, size }));
            return tcs.Task;
        }

        /// <summary>Parts of a skin/cape texture (x, y, w, h in 64-px units) layered into a w x h PNG data URI (null if unreadable).</summary>
        public Task<string?> RenderRegionAsync(string dataUri, int w, int h, params int[][] parts)
        {
            var tcs = new TaskCompletionSource<string?>(TaskCreationOptions.RunContinuationsAsynchronously);
            int id;
            lock (_pending) { id = ++_seq; _pending[id] = tcs; }
            AppHost.DeliverToView(_id, System.Text.Json.JsonSerializer.Serialize(new { t = "nel_region", id, src = dataUri, w, h, parts }));
            return tcs.Task;
        }

        /// <summary>A wallpaper's small picture and accent, { t: data URI, pa: "r,g,b" } (the shell's theme service; cached there).</summary>
        public Task<string?> WallpaperInfoAsync(string name, string url, bool video, string v)
        {
            var tcs = new TaskCompletionSource<string?>(TaskCreationOptions.RunContinuationsAsynchronously);
            int id;
            lock (_pending) { id = ++_seq; _pending[id] = tcs; }
            AppHost.DeliverToView(_id, System.Text.Json.JsonSerializer.Serialize(new { t = "nel_wpinfo", id, it = new { name, url, video, v } }));
            return tcs.Task;
        }

        /// <summary>The picture blurred and darkened to half, as a small PNG data URI to stretch behind something (null if unreadable).</summary>
        public Task<string?> BlurImageAsync(string src)
        {
            var tcs = new TaskCompletionSource<string?>(TaskCreationOptions.RunContinuationsAsynchronously);
            int id;
            lock (_pending) { id = ++_seq; _pending[id] = tcs; }
            AppHost.DeliverToView(_id, System.Text.Json.JsonSerializer.Serialize(new { t = "nel_blur", id, src }));
            return tcs.Task;
        }

        /// <summary>A control's size on screen, after the changes made so far are drawn (null: not there).</summary>
        public async Task<Size?> MeasureAsync(Nelian.Forms.Control control)
        {
            await Task.Delay(20);   // the form sends its changes when the running handler is done
            var tcs = new TaskCompletionSource<string?>(TaskCreationOptions.RunContinuationsAsynchronously);
            int id;
            lock (_pending) { id = ++_seq; _pending[id] = tcs; }
            AppHost.DeliverToView(_id, System.Text.Json.JsonSerializer.Serialize(new { t = "nel_size", id, el = control.Id }));
            await Task.WhenAny(tcs.Task, Task.Delay(3000));
            var parts = tcs.Task.IsCompletedSuccessfully ? tcs.Task.Result?.Split(',') : null;
            return parts is { Length: 2 } ? new Size(int.Parse(parts[0]), int.Parse(parts[1])) : null;
        }

        private void Helper(string json)
        {
            try
            {
                using var doc = System.Text.Json.JsonDocument.Parse(json);
                int id = doc.RootElement.GetProperty("id").GetInt32();
                string? data = doc.RootElement.TryGetProperty("data", out var d) && d.ValueKind == System.Text.Json.JsonValueKind.String ? d.GetString() : null;
                TaskCompletionSource<string?>? tcs;
                lock (_pending) { if (_pending.Remove(id, out tcs)) { } }
                tcs?.TrySetResult(data);
            }
            catch (Exception ex) { Logger.LogError("FormView helper: " + ex.Message); }
        }

        /// <summary>Builds the page (raises the form's Load) and loads it in the iframe.</summary>
        public Task LoadAsync() => WallpaperService.NavigateAsync(_view, _id, _host.BuildPage(Bridge));

        /// <summary>Forms use the launcher's own strings ("@Main.MemoryDesc" in a schema).</summary>
        private static string? _stringsLanguage;

        public static void UseLauncherStrings()
        {
            // Each setter re-renders every open form (HtmlViews reload), so only on the first call and a real language change.
            string lang = LanguageManager.CurrentLanguage;
            if (_stringsLanguage == lang) return;
            bool first = _stringsLanguage == null;
            _stringsLanguage = lang;
            if (first) Nelian.Forms.Application.Strings = key => LanguageManager.Get(key, null!);
            Nelian.Forms.Application.Language = lang;
        }

        public void Dispose()
        {
            MainBackend.DownloadCard -= OnDownloadCard;
            _view.Dispose();
        }
    }

    /// <summary>A launcher page that is only a form (Settings).</summary>
    public sealed class FormPage : WebPage
    {
        private readonly FormView _view;

        public Nelian.Forms.Form Form => _view.Form;

        public FormPage(string id, Nelian.Forms.Form form) => _view = new FormView(id, form);

        public FormView View => _view;

        protected override void OnLoad(EventArgs e) => _ = _view.LoadAsync();

        protected override void Dispose(bool disposing)
        {
            if (disposing) _view.Dispose();
        }
    }
}

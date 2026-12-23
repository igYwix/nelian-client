namespace Nelian.Platform
{
    /// <summary>
    /// The top-level document loaded into the Photino window. It hosts every launcher page in a
    /// same-origin iframe, draws the title strip / update indicator, the splash screen, the log
    /// console, a prompt dialog and toasts, and relays messages between the pages and C#.
    /// </summary>
    internal static class Shell
    {
        /// <summary>
        /// Injected at the top of every page. Provides the WebView2-compatible
        /// <c>window.chrome.webview</c> object the existing page scripts use, and emulates
        /// <c>document.hidden</c> for pages that are not on screen.
        /// </summary>
        public const string PageBridgeJs = """
(function(){
if(window.__nelBridge)return;window.__nelBridge=1;
var P=window.parent!==window?window.parent:null,fe=null;try{fe=window.frameElement}catch(e){}
var id=fe?fe.getAttribute("data-page"):null,ls=[];
var wv={postMessage:function(m){var s=typeof m==="string"?m:JSON.stringify(m);try{if(P&&P.__nel)P.__nel.fromPage(id,s)}catch(e){console.error(e)}},
addEventListener:function(t,f){if(t==="message"&&ls.indexOf(f)<0)ls.push(f)},
removeEventListener:function(t,f){var i=ls.indexOf(f);if(i>=0)ls.splice(i,1)}};
window.chrome=window.chrome||{};
try{Object.defineProperty(window.chrome,"webview",{value:wv,configurable:true})}catch(e){window.chrome.webview=wv}
window.__nelDeliver=function(d){ls.forEach(function(f){try{f({data:d})}catch(e){console.error(e)}})};
var ph=!!(fe&&fe.hasAttribute("data-hidden"));
var hg=Object.getOwnPropertyDescriptor(Document.prototype,"hidden"),vg=Object.getOwnPropertyDescriptor(Document.prototype,"visibilityState");
var realHidden=function(){try{return hg?hg.get.call(document):false}catch(e){return false}};
try{Object.defineProperty(document,"hidden",{configurable:true,get:function(){return ph||realHidden()}});
Object.defineProperty(document,"visibilityState",{configurable:true,get:function(){return(ph||realHidden())?"hidden":"visible"}})}catch(e){}
window.__nelSetHidden=function(h){h=!!h;if(h===ph)return;ph=h;try{document.dispatchEvent(new Event("visibilitychange"))}catch(e){}};
document.addEventListener("keydown",function(e){var k=(e.key||"").toLowerCase(),c=e.ctrlKey||e.metaKey;
if(k==="f1"&&!window.showTutorial){e.preventDefault();try{if(P&&P.__nel&&P.__nel.tour)P.__nel.tour(id,1)}catch(x){}return}
if(k==="f5"||k==="f7"||k==="f12"||(c&&(k==="r"||k==="p"||k==="f"||k==="g"||k==="j"||k==="u"||k==="+"||k==="-"||k==="="||k==="0"||k==="s"))){e.preventDefault()}},true);
document.addEventListener("wheel",function(e){if(e.ctrlKey)e.preventDefault()},{passive:false});
})();
""";

        public static readonly string Html = Template.Replace("%%TIP%%", Nelian.Services.UI.HTML.UiBase.Tip).Replace("%%BG%%", Nelian.Services.UI.HTML.UiBase.BgUrl);

        private const string Template = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Nelian Launcher</title>
<style>
:root{--bg:11,6,20;--bar:22,13,38}
*{box-sizing:border-box;margin:0;padding:0;user-select:none;-webkit-user-select:none;cursor:default}
html:not(.kbd) :focus-visible{outline:none!important}
html,body{width:100%;height:100%;overflow:hidden;background:rgb(var(--bar));color:#fff;font:12px "Segoe UI Variable Text","Segoe UI",-apple-system,BlinkMacSystemFont,"SF Pro Text","Ubuntu","Cantarell","Noto Sans",sans-serif;transition:background-color .35s ease}
body{--tb:36px;--nw:80px}
/* macOS/Linux keep the system title bar: no second bar of ours. The update button floats only when an update exists. */
body.nc{--tb:0px}
body.nc #bar{height:0;padding:0;border:0;background:none;overflow:visible}
body.nc #ico,body.nc #title,body.nc #upd{display:none}
body.nc #upd.has{display:grid;position:fixed;top:10px;left:50%;z-index:60;width:34px;height:28px;border-radius:6px;transform:translateX(-50%);background:rgba(18,18,24,.88);border:1px solid rgba(255,255,255,.12);box-shadow:0 6px 18px rgba(0,0,0,.35)}
#top{position:absolute;left:0;right:0;top:0;height:var(--tb);z-index:10}
#bar{height:100%;background:rgb(var(--bar));display:flex;align-items:center;padding:0 0 0 12px;gap:8px;transition:background-color .35s ease}
#ico{width:20px;height:20px;-webkit-user-drag:none;pointer-events:none;transition:opacity .15s}
#title{font:400 12px "Segoe UI Variable Text","Segoe UI",-apple-system,BlinkMacSystemFont,sans-serif;color:rgba(255,255,255,.86);pointer-events:none;transition:color .15s}
body.inactive #title{color:rgba(255,255,255,.45)}
body.inactive #ico{opacity:.6}
#upd{position:relative;width:24px;height:24px;border:0;background:transparent;display:grid;place-items:center;border-radius:6px;cursor:default;color:rgb(120,120,120);transition:color .4s ease}
#upd:hover{color:rgb(160,160,160)}
#upd.has{color:rgb(85,170,85)}#upd.has:hover{color:rgb(120,200,120)}
#upd[disabled]{opacity:.5;pointer-events:none}
#upd svg{width:14px;height:14px;pointer-events:none}
#upd i{position:absolute;right:1px;top:2px;width:6px;height:6px;border-radius:50%;background:rgba(85,170,85,.8);display:none}
#upd.has i{display:block}
#upd.checking i{display:block;animation:pulse 1.2s ease-in-out infinite}
@keyframes pulse{0%,100%{transform:scale(.6);opacity:.35}50%{transform:scale(1.1);opacity:.75}}
#upd.off{display:none}
#wb{display:none;margin-left:auto;height:100%}
body.cc #wb{display:flex}
/* Windows 11 caption buttons: system glyph font, native sizes and colors */
.wb{width:46px;height:100%;border:0;border-radius:0;background:transparent;color:#fff;display:grid;place-items:center;font:400 10px/1 "Segoe Fluent Icons","Segoe MDL2 Assets";-webkit-font-smoothing:antialiased;transition:background-color .08s linear,color .08s linear}
.wb:hover{background:rgba(255,255,255,.0605)}
.wb:active{background:rgba(255,255,255,.0419);color:rgba(255,255,255,.786)}
.wb.cl:hover{background:#c42b1c;color:#fff}
.wb.cl:active{background:rgba(196,43,28,.9);color:rgba(255,255,255,.7)}
body.inactive .wb:not(:hover){color:rgba(255,255,255,.3628)}
.wb i{font-style:normal;pointer-events:none}
.wb i.rs{display:none}body.max .wb i.mx{display:none}body.max .wb i.rs{display:inline}
#rz{position:absolute;left:0;right:0;top:0;height:5px;z-index:50;display:none;cursor:n-resize}
body.cc:not(.max) #rz{display:block}
#rz i{position:absolute;top:0;width:12px;height:6px}#rz i:first-child{left:0;cursor:nw-resize}#rz i:last-child{right:0;cursor:ne-resize}
#rzx{display:none}
body.lx.cc:not(.max) #rzx{display:block}
#rzx i{position:fixed;z-index:50}
#rzx .l{left:0;top:6px;bottom:0;width:5px;cursor:w-resize}#rzx .r{right:0;top:6px;bottom:0;width:5px;cursor:e-resize}
#rzx .b{left:0;right:0;bottom:0;height:5px;cursor:s-resize}
#rzx .bl{left:0;bottom:0;width:12px;height:12px;cursor:sw-resize}#rzx .br{right:0;bottom:0;width:12px;height:12px;cursor:se-resize}
.wb svg{display:none;width:10px;height:10px;pointer-events:none;fill:none;stroke:currentColor;stroke-width:1;shape-rendering:geometricPrecision}
body.lx .wb>i{display:none!important}
body.lx .wb svg{display:block}
body.lx .wb svg.rs,body.lx.max .wb svg.mx{display:none}
body.lx.max .wb svg.rs{display:block}
body.mac{--tb:28px}
body.mac #bar{padding-left:78px}
body.mac #wb,body.mac #rz{display:none!important}
#pages{position:absolute;left:var(--nw);right:0;bottom:0;top:var(--tb);overflow:hidden;background:#000;border-top-left-radius:12px;-webkit-clip-path:inset(0 round 12px 0 0 0);clip-path:inset(0 round 12px 0 0 0)}
/* WebKitGTK (Linux): backdrop blur is slow there and leaves square corners on rounded boxes */
html[data-os=linux] *,html[data-os=linux] *::before,html[data-os=linux] *::after{-webkit-backdrop-filter:none!important;backdrop-filter:none!important}
#pages::after{content:"";position:absolute;inset:0;z-index:7;pointer-events:none;border-top-left-radius:12px;box-shadow:inset 1px 1px 0 rgba(255,255,255,.07)}
body.nonav{--nw:0px}body.nonav #nav{display:none}body.nonav #pages,body.nonav #pages::after{border-radius:0;box-shadow:none;-webkit-clip-path:none;clip-path:none}
#nav{position:absolute;left:0;top:var(--tb);bottom:0;width:var(--nw);z-index:9;display:flex;flex-direction:column;align-items:center;gap:2px;padding:4px 0 8px;background:rgb(var(--bar));transition:background-color .35s ease;--na:165,154,240}
#nav .sp{flex:1}
.ni{position:relative;width:72px;height:56px;flex:none;padding:0 4px;border:0;border-radius:6px;background:transparent;color:rgba(255,255,255,.79);font:inherit;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:2px;cursor:default;transition:background-color .083s linear,color .083s linear}
.ni svg{width:20px;height:20px;flex:none;fill:none;stroke:currentColor;stroke-width:1.5;stroke-linecap:round;stroke-linejoin:round;pointer-events:none}
.ni span{max-width:100%;padding:0 2px;font-size:11px;line-height:16px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;pointer-events:none}
.ni:hover{background:rgba(255,255,255,.06);color:#fff}
.ni:active{background:rgba(255,255,255,.04);color:rgba(255,255,255,.79)}
.ni.on{background:rgba(255,255,255,.06);color:#fff}
#nind{position:absolute;left:4px;top:0;width:3px;height:16px;border-radius:2px;background:rgb(var(--na));opacity:0;pointer-events:none;transition:transform .25s cubic-bezier(0,0,0,1),opacity .15s linear}
#nind.nt{transition:opacity .15s linear}
.ni:disabled{opacity:.36;pointer-events:none}
.ni:focus{outline:none}.ni:focus-visible{outline:2px solid #fff;outline-offset:-2px}
.ni .av{width:26px;height:26px;flex:none;border-radius:50%;overflow:hidden;background:rgba(255,255,255,.08);display:grid;place-items:center}
.ni .av img{width:100%;height:100%;display:block;object-fit:cover;image-rendering:pixelated}
.ni .av img:not([src]){display:none}
.ni .av svg{width:16px;height:16px}.ni .av img[src]+svg{display:none}
#pages iframe{position:absolute;inset:0;width:100%;height:100%;border:0;visibility:hidden;z-index:0;background:transparent}
/* the default wallpaper: the form pages are transparent, so it is drawn here (each HTML page had its own); body.wpx = one of the user's is up */
#pages::before{content:"";position:absolute;inset:0;z-index:0;pointer-events:none;background:url("%%BG%%") center/cover no-repeat #0b0b0d;transition:opacity .6s ease}
body.wpx #pages::before{opacity:0}
#wpl{position:absolute;inset:-24px;z-index:0;overflow:hidden;pointer-events:none;transform:translateZ(0);contain:strict}
#wpl::after{content:"";position:absolute;inset:0;background:transparent;transition:background-color .3s}
#wpl.oled::after{background:rgba(0,0,0,.55)}
#wpl:empty:not(.oled)::after{display:none}
#wpl .wm{position:absolute;left:0;top:0;display:block;width:100%;height:100%;object-fit:cover;opacity:0;transition:opacity .6s ease}
#wpl .wm.in{opacity:1}
#pages iframe.on{visibility:visible;z-index:1}
#bk{position:absolute;left:24px;top:22px;z-index:6;width:36px;height:32px;padding:0;border:0;border-radius:6px;display:grid;place-items:center;color:#fff;cursor:default;background:transparent;transition:background-color .083s linear,opacity .15s linear,visibility 0s}
#bk:hover{background:rgba(255,255,255,.06)}
#bk:active{background:rgba(255,255,255,.04);color:rgba(255,255,255,.79)}
#bk svg{width:16px;height:16px;pointer-events:none;grid-area:1/1}
#bk .ic-acc{opacity:0;transform:scale(.6)}
#bk.acc{cursor:default}
#bk.acc:hover,#bk.acc:active{transform:none;filter:none}
#bk.acc .ic-back{opacity:0;transform:scale(.6)}
#bk.acc .ic-acc{opacity:1;transform:none}
#bk.hid{opacity:0;pointer-events:none;visibility:hidden;transition:opacity .15s linear,visibility 0s .15s}
#pages iframe.fade{visibility:visible;z-index:2;pointer-events:none;animation:pgout .15s linear forwards}
@keyframes pgout{to{opacity:0}}
#splash{position:absolute;left:0;right:0;bottom:0;top:var(--tb);z-index:20;overflow:hidden;background:rgb(var(--bg));display:flex;flex-direction:column;align-items:center;justify-content:center;transition:opacity .35s ease}
#splash.gone{opacity:0;pointer-events:none}
#splash>img{position:relative;width:120px;height:120px;object-fit:contain;image-rendering:pixelated;-webkit-user-drag:none}
#sbot{position:absolute;left:0;right:0;bottom:0;height:44px;z-index:1}
#sst{position:absolute;left:20px;right:20px;bottom:16px;font-weight:400;font-size:11px;color:rgba(255,255,255,.45);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
#spb{position:absolute;left:0;right:0;bottom:0;height:2px;background:rgba(255,255,255,.06);overflow:hidden}
#spf{height:100%;width:0;background:rgba(255,255,255,.8);transition:width .45s cubic-bezier(.16,1,.3,1)}
.ov{position:absolute;left:0;right:0;bottom:0;top:var(--tb);z-index:30;display:none}
.ov.show{display:flex}
.btn{height:32px;padding:0 14px;border-radius:6px;border:1px solid rgba(255,255,255,.07);background:rgba(255,255,255,.06);color:#fff;font:inherit;font-size:14px;cursor:default;transition:background-color .083s linear}
.btn:hover{background:rgb(45,48,60)}
.btn.pri{background:#f2f2f4;color:#111;border-color:rgba(255,255,255,.08)}.btn.pri:hover{background:#e2e2e6}
.btn.ok{background:rgb(46,204,113)!important}
.btn[disabled]{opacity:.45;pointer-events:none}
.btn.x{width:35px;padding:0;font-size:14px}
#prompt{align-items:center;justify-content:center;background:rgba(5,3,10,.72);backdrop-filter:blur(6px);-webkit-backdrop-filter:blur(6px)}
#pc{width:min(520px,90vw);background:rgb(var(--bar));border:1px solid rgba(255,255,255,.12);border-radius:12px;padding:22px;display:flex;flex-direction:column;gap:12px;box-shadow:0 20px 60px rgba(0,0,0,.5)}
#pc h3{font-size:16px}
#pc p{color:#b9b9c4;line-height:1.5;white-space:pre-line}
#pi{height:38px;border-radius:6px;border:1px solid rgba(255,255,255,.14);background:rgba(0,0,0,.35);color:#fff;padding:0 12px;font:inherit;outline:none;user-select:text;-webkit-user-select:text;cursor:text}
#pi:focus{border-color:rgba(255,255,255,.55)}
#pb{display:flex;justify-content:flex-end;gap:8px}
#pcode{display:none;align-self:center;font:600 28px/1 ui-monospace,Consolas,monospace;letter-spacing:5px;padding:14px 22px;border-radius:12px;background:rgba(0,0,0,.35);border:1px solid rgba(255,255,255,.12);user-select:text;-webkit-user-select:text;cursor:text}
#prompt.code #pcode{display:block}#prompt.code #pi{display:none}#prompt.nook #py{display:none}
#toast{position:absolute;left:calc(50% + var(--nw)/2);bottom:22px;transform:translate(-50%,8px);z-index:40;background:rgb(var(--bar));border:1px solid rgba(255,255,255,.09);border-radius:12px;box-shadow:0 8px 16px rgba(0,0,0,.26);padding:12px 16px;max-width:80vw;opacity:0;pointer-events:none;transition:opacity .25s ease,transform .25s ease}
#toast.show{opacity:1;transform:translate(-50%,0)}
/* page messages: the old pages' toast (one line, coloured by outcome) */
#toast.pg{max-width:460px;padding:12px 16px;border-radius:6px;color:#fff;font-size:13px;line-height:1.4;border-color:rgba(255,255,255,.07);background:#442726;transition:opacity .17s linear,transform .25s cubic-bezier(0,0,0,1)}
#toast.pg.ok{background:#393d1b}
#toast.pg b{display:none}#toast.pg span{color:#fff}
#toast b{display:block;margin-bottom:2px}
#toast span{color:#b9b9c4}
/* Sheet: a panel that grows out of the splash logo like an iOS app opening (quick setup, update question). */
#qs{position:absolute;left:0;right:0;bottom:0;top:var(--tb);z-index:25;display:none;overflow:hidden;--qe:cubic-bezier(.32,.72,0,1);--qbar:var(--bar)}
#qs.on{display:block}
#qsbg{position:absolute;inset:-60px;opacity:0;transition:opacity .9s ease;pointer-events:none}
#qsbg.in{opacity:1}
#qsbg .qbm{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;filter:blur(34px) saturate(1.15) brightness(.5);opacity:0;transition:opacity .7s ease}
#qsbg .qbm.in{opacity:1}
#qsp{position:absolute;overflow:hidden;isolation:isolate}
#qsb{position:absolute;inset:0;border-radius:inherit;background:rgb(var(--qbar));border:1px solid rgba(255,255,255,.09);transition:background-color .45s ease}
#qsl{position:absolute;left:50%;top:50%;transform:translate(-50%,-50%);object-fit:contain;image-rendering:pixelated;-webkit-user-drag:none;pointer-events:none}
#qsc{position:absolute;left:50%;top:50%;transform:translate(-50%,-50%);opacity:0}
.qx{position:absolute;inset:0;display:flex;flex-direction:column;padding:26px 34px 22px}
.qhd{display:flex;align-items:center;gap:9px;color:rgba(255,255,255,.55);font-size:11px;font-weight:600}
.qhd img{width:20px;height:20px;image-rendering:pixelated}
.qhd em{margin-left:auto;font-style:normal;font-weight:500;color:rgba(255,255,255,.35);font-variant-numeric:tabular-nums}
.qv{position:relative;flex:1;margin-top:18px}
.qst{position:absolute;inset:0;display:flex;flex-direction:column;opacity:0;transform:translateX(34px);pointer-events:none;visibility:hidden;transition:opacity .32s ease,transform .55s var(--qe),visibility 0s .55s}
.qst.past{transform:translateX(-34px)}
.qst.on{opacity:1;transform:none;pointer-events:auto;visibility:visible;transition:opacity .4s ease .06s,transform .6s var(--qe),visibility 0s}
.qst>*{opacity:0;transform:translateY(8px);transition:opacity .35s ease,transform .55s var(--qe)}
.qst.on>*{opacity:1;transform:none}
.qst.on>*:nth-child(2){transition-delay:.04s}.qst.on>*:nth-child(3){transition-delay:.08s}.qst.on>*:nth-child(4){transition-delay:.12s}.qst.on>*:nth-child(5){transition-delay:.16s}.qst.on>*:nth-child(n+6){transition-delay:.2s}
.qst h1{font-size:24px;font-weight:600;line-height:1.2}
.qst>p{margin-top:7px;max-width:560px;color:rgba(255,255,255,.55);font-size:13px;line-height:1.6}
.qlb{margin:24px 0 10px;color:rgba(255,255,255,.4);font-size:10px;font-weight:600}
.qg2{display:grid;grid-template-columns:1fr 1fr;gap:12px}
.qo{position:relative;display:flex;align-items:center;gap:14px;min-height:74px;padding:14px 16px;border-radius:12px;border:1px solid rgba(255,255,255,.08);background:rgba(255,255,255,.035);color:#fff;font:inherit;text-align:left;cursor:default;transition:background-color .2s,border-color .25s,transform .35s var(--qe)}
.qo:hover{background:rgba(255,255,255,.06)}
.qo:active{}
.qo.on{border-color:rgba(255,255,255,.55);background:rgba(255,255,255,.08)}
.qo .qm{flex:none;width:42px;height:42px;border-radius:6px;display:grid;place-items:center;background:rgba(255,255,255,.07);font-size:12px;font-weight:600;color:rgba(255,255,255,.85)}
.qo strong{display:block;font-size:13px;font-weight:600}
.qo small{display:block;margin-top:3px;color:rgba(255,255,255,.5);font-size:12px;line-height:1.45}
.qo::after{content:"";position:absolute;right:14px;top:14px;width:16px;height:16px;border-radius:50%;border:1.5px solid rgba(255,255,255,.22);transition:border-color .2s,background-color .2s,box-shadow .2s}
.qo.on::after{border-color:#fff;background:#fff;box-shadow:inset 0 0 0 4px rgb(var(--qbar))}
.qmem{display:flex;align-items:baseline;gap:10px;margin-top:26px}
.qmv{font-size:40px;font-weight:600;font-variant-numeric:tabular-nums}
.qms{color:rgba(255,255,255,.45);font-size:12px}
.qrg{-webkit-appearance:none;appearance:none;width:100%;height:6px;margin:18px 0 0;border-radius:3px;outline:none;cursor:default;background:linear-gradient(90deg,#fff var(--p,50%),rgba(255,255,255,.12) var(--p,50%))}
.qrg::-webkit-slider-thumb{-webkit-appearance:none;width:22px;height:22px;border-radius:50%;background:#fff;box-shadow:0 2px 10px rgba(0,0,0,.4);transition:transform .2s var(--qe)}
.qrg:active::-webkit-slider-thumb{transform:scale(1.12)}
.qrg::-moz-range-thumb{width:22px;height:22px;border:0;border-radius:50%;background:#fff}
.qch{display:flex;flex-wrap:wrap;gap:8px;margin-top:18px}
.qc{height:32px;padding:0 15px;border-radius:6px;border:1px solid rgba(255,255,255,.1);background:rgba(255,255,255,.04);color:rgba(255,255,255,.8);font:inherit;font-size:12px;font-weight:600;cursor:default;transition:background-color .2s,color .2s,border-color .2s}
.qc:hover{background:rgba(255,255,255,.08)}
.qc.on{background:#fff;color:#111;border-color:#fff}
.qc .qr{margin-left:6px;font-weight:500;opacity:.6}
.qhint{margin-top:14px;color:rgba(255,255,255,.4);font-size:11px}
.qwp{display:grid;grid-template-columns:repeat(auto-fill,minmax(132px,1fr));grid-auto-rows:max-content;align-content:start;gap:10px;max-height:204px;overflow:auto;padding:2px;margin:-2px}
.qwp::-webkit-scrollbar{width:6px}.qwp::-webkit-scrollbar-thumb{background:rgba(255,255,255,.15);border-radius:3px}
.qw{position:relative;aspect-ratio:16/10;border-radius:12px;overflow:hidden;border:0;padding:0;background:rgba(255,255,255,.05);cursor:default;color:#fff;font:inherit;box-shadow:0 0 0 1px rgba(255,255,255,.08);transition:box-shadow .25s,transform .35s var(--qe)}
.qw:active{}
.qw.on{box-shadow:0 0 0 2px #fff}
.qw img,.qw video{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;pointer-events:none}
.qw span{position:absolute;left:0;right:0;bottom:0;padding:14px 9px 6px;font-size:11px;font-weight:600;text-align:left;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;background:linear-gradient(transparent,rgba(0,0,0,.6))}
.qw.add{display:grid;place-items:center;align-content:center;gap:6px;background:rgba(255,255,255,.03);box-shadow:inset 0 0 0 1px rgba(255,255,255,.12);color:rgba(255,255,255,.65)}
.qw.add:hover{background:rgba(255,255,255,.06)}
.qw.add svg{width:20px;height:20px}
.qw.add span{position:static;padding:0;background:none;text-align:center;font-weight:500}
.qsg{display:inline-flex;padding:3px;gap:2px;border-radius:12px;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07);align-self:flex-start}
.qsg button{height:32px;padding:0 16px;border-radius:6px;border:0;background:transparent;color:rgba(255,255,255,.6);font:inherit;font-size:12px;font-weight:600;cursor:default;transition:background-color .25s,color .25s}
.qsg button:hover{color:#fff}
.qsg button.on{background:rgba(255,255,255,.14);color:#fff}
.qrow{display:flex;align-items:center;gap:16px;margin-top:24px;padding:16px 18px;border-radius:12px;background:rgba(255,255,255,.035);border:1px solid rgba(255,255,255,.07)}
.qrow div{flex:1}
.qrow strong{display:block;font-size:13px;font-weight:600}
.qrow small{display:block;margin-top:3px;color:rgba(255,255,255,.5);font-size:12px}
.qtg{flex:none;position:relative;width:44px;height:26px;border-radius:13px;border:0;background:rgba(255,255,255,.16);cursor:default;transition:background-color .25s}
.qtg i{position:absolute;left:3px;top:3px;width:20px;height:20px;border-radius:50%;background:#fff;box-shadow:0 1px 4px rgba(0,0,0,.35);transition:transform .35s var(--qe)}
.qtg.on{background:#34c759}.qtg.on i{transform:translateX(18px)}
.qst.qdone{align-items:center;justify-content:center;text-align:center}
.qst.qdone>p{max-width:420px}
.qck{width:68px;height:68px;margin-bottom:20px}
.qck svg{width:100%;height:100%;fill:none;stroke:#fff;stroke-width:2.2;stroke-linecap:round;stroke-linejoin:round}
.qck circle{stroke:rgba(255,255,255,.2)}
.qck path{stroke-dasharray:40;stroke-dashoffset:40}
.qst.on .qck path{transition:stroke-dashoffset .6s var(--qe) .25s;stroke-dashoffset:0}
.qft{display:flex;align-items:center;justify-content:space-between;margin-top:14px}
.qdots{display:flex;gap:6px}
.qdots i{width:6px;height:6px;border-radius:3px;background:rgba(255,255,255,.2);transition:width .45s var(--qe),background-color .3s}
.qdots i.on{width:20px;background:#fff}
.qbt{display:flex;gap:8px}
.qb{height:36px;padding:0 20px;border-radius:6px;border:0;font:inherit;font-size:12px;font-weight:600;cursor:default;transition:transform .3s var(--qe),background-color .2s,color .2s,opacity .25s}
.qb:active{}
.qb.g{background:rgba(255,255,255,.06);color:rgba(255,255,255,.75)}.qb.g:hover{background:rgba(255,255,255,.1);color:#fff}
.qb.p{background:#fff;color:#111}.qb.p:hover{background:#e9e9ee}
.qb.hid{opacity:0;pointer-events:none}
.qb:focus-visible,.qo:focus-visible,.qw:focus-visible,.qc:focus-visible,.qsg button:focus-visible,.qtg:focus-visible,.tob:focus-visible{outline:none}
.qb:focus,.qo:focus,.qw:focus,.qc:focus,.qsg button:focus,.qtg:focus,.tob:focus{outline:none}
.qa{padding:24px}
.qah{display:flex;align-items:center;gap:14px}
.qah img{width:46px;height:46px;image-rendering:pixelated;flex:none}
.qat{font-size:16px;font-weight:600}
.qas{margin-top:3px;color:rgba(255,255,255,.5);font-size:12px}
.qal{margin-top:18px;display:flex;flex-direction:column;gap:6px}
.qli{display:flex;align-items:center;gap:11px;padding:11px 13px;border-radius:12px;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.06);font-size:12px;line-height:1.4}
.qli svg{flex:none;width:16px;height:16px;fill:none;stroke:rgba(255,255,255,.7);stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round}
button.qli{width:100%;text-align:left;color:inherit;font:inherit;cursor:default;transition:background-color .2s,border-color .2s,opacity .2s}
button.qli:hover{background:rgba(255,255,255,.07)}
button.qli:focus{outline:none}button.qli:focus-visible{border-color:rgba(255,255,255,.3)}
.qli span{flex:1;min-width:0}
.qli:not(.on){opacity:.55}
.qcb{flex:none;width:18px;height:18px;border-radius:6px;border:1.5px solid rgba(255,255,255,.45);display:grid;place-items:center;transition:background-color .2s,border-color .2s}
.qli .qcb svg{width:12px;height:12px;stroke:#000;stroke-width:3;opacity:0;transition:opacity .15s}
.qli.on .qcb{background:#fff;border-color:#fff}.qli.on .qcb svg{opacity:1}
.qb:disabled{opacity:.4;cursor:default}
.qaw{margin-top:14px;padding:9px 12px;border-radius:8px;background:rgba(234,179,8,.08);border:1px solid rgba(234,179,8,.24);color:#f2cf63;font-size:12px;line-height:1.5}
.qli.lock{cursor:default}.qli.lock .qcb{opacity:.45}
.qaq{margin-top:16px;color:rgba(255,255,255,.75);font-size:13px}
.qab{display:flex;justify-content:flex-end;gap:8px;margin-top:18px}
/* update rows: checkbox row + arrow that opens that version's changelog in the same panel */
.qa{height:100%;display:flex;flex-direction:column}
.qa.nv .qam,.qa:not(.nv) .qan{display:none}
.qan{flex:1;min-height:0;display:flex;flex-direction:column}
.qlr{display:flex;gap:6px}
.qlr .qli{flex:1;min-width:0;color:#fff;font:inherit;font-size:12px;text-align:left;cursor:default}
.qnx{flex:none;width:40px;border-radius:12px;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.06);display:grid;place-items:center;color:rgba(255,255,255,.6);cursor:default;transition:background-color .2s,color .2s}
.qnx:hover{background:rgba(255,255,255,.08);color:#fff}
.qnx svg,.qnb svg{width:16px;height:16px;fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round;stroke-linejoin:round;pointer-events:none}
.qnh{display:flex;align-items:center;gap:12px}
.qnb{flex:none;width:34px;height:34px;border-radius:50%;border:1px solid rgba(255,255,255,.1);background:rgba(255,255,255,.06);color:#ddd;display:grid;place-items:center;cursor:default;transition:background-color .2s}
.qnb:hover{background:rgba(255,255,255,.12)}
.qnh .qat{font-size:14px}
.qnl{flex:1;min-height:0;overflow:auto;margin:16px -6px 0 0;padding-right:6px}
.qnl::-webkit-scrollbar{width:6px}.qnl::-webkit-scrollbar-thumb{background:rgba(255,255,255,.15);border-radius:3px}
.qns+.qns{margin-top:14px}
.qnv+.qnv{margin-top:20px;padding-top:16px;border-top:1px solid rgba(255,255,255,.07)}
.qnvh{margin-bottom:10px;font-size:13px;font-weight:600}
.qnvh span{margin-left:8px;color:rgba(255,255,255,.4);font-size:11px;font-weight:500}
.qns h4{margin-bottom:7px;color:rgba(255,255,255,.4);font-size:10px;font-weight:600}
.qns ul{list-style:none;display:flex;flex-direction:column;gap:7px}
.qns li{position:relative;padding-left:13px;color:rgba(255,255,255,.62);font-size:12px;line-height:1.55;user-select:text;-webkit-user-select:text}
.qns li::before{content:"";position:absolute;left:0;top:.62em;width:4px;height:4px;border-radius:50%;background:rgba(255,255,255,.35)}
.qns li b{color:#fff;font-weight:600}
/* game crashed / not responding (sheet): crash report row + log view */
#qs.dim{background:rgba(0,0,0,.45);animation:qdim .3s ease both}
#qs.dim.out{animation:qdimo .45s ease both}
@keyframes qdim{from{background:rgba(0,0,0,0)}}
@keyframes qdimo{to{background:rgba(0,0,0,0)}}
.qb.d{background:#c42b1c;color:#fff}.qb.d:hover{background:#b52a1c}
.qcr .qli{color:#fff;font:inherit;font-size:12px;text-align:left;cursor:default}
.qcr .qli span small{display:block;margin-top:2px;color:rgba(255,255,255,.45);font-size:11px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.qcr .qli:not(.on){opacity:1}
.qlog{flex:1;min-height:0;margin:16px 0 0;padding:12px 14px;overflow:auto;border-radius:12px;background:rgba(0,0,0,.32);border:1px solid rgba(255,255,255,.06);color:rgba(255,255,255,.78);font:11px/1.55 ui-monospace,"Cascadia Mono",Consolas,monospace;white-space:pre;tab-size:4;cursor:default}
.qlog code{display:inline-block;min-width:100%;font:inherit;user-select:text;-webkit-user-select:text;cursor:text}
.qlog::-webkit-scrollbar{width:8px;height:8px}.qlog::-webkit-scrollbar-thumb{background:rgba(255,255,255,.15);border-radius:6px}.qlog::-webkit-scrollbar-corner{background:transparent}
.qnh .qcp{margin-left:auto;height:30px;padding:0 14px;font-size:12px}
/* second launcher notice (sheet) */
.qnote .qaq{color:rgba(255,255,255,.62);line-height:1.6}
/* dialogs (confirmations, Java/GPU questions, errors): Windows 11 ContentDialog (smoke layer, 8px corners, footer band, equal buttons) */
#dlg{align-items:center;justify-content:center;z-index:35;background:rgba(0,0,0,.4);opacity:0;transition:opacity .17s linear}
#dlg.in{opacity:1}
#dlb{width:min(440px,calc(100% - 48px));border-radius:12px;overflow:hidden;background:rgb(var(--bar));border:1px solid rgba(255,255,255,.09);box-shadow:0 32px 64px rgba(0,0,0,.38),0 2px 21px rgba(0,0,0,.3);font-family:"Segoe UI Variable Text","Segoe UI",-apple-system,BlinkMacSystemFont,system-ui,sans-serif;transform:scale(1.05);transition:transform .25s cubic-bezier(0,0,0,1)}
#dlg.in #dlb{transform:none}
#dlc{padding:24px;background:rgba(255,255,255,.045)}
#dlt{font:600 20px/28px "Segoe UI Variable Display","Segoe UI",-apple-system,BlinkMacSystemFont,system-ui,sans-serif;color:#fff}
#dlx{margin-top:12px;font-size:14px;line-height:20px;color:rgba(255,255,255,.79);white-space:pre-line;overflow-wrap:anywhere;max-height:min(360px,calc(100vh - 220px));overflow-y:auto}
#dlx:empty{display:none}
/* WinUI TextBox: 32px, 4px corners, accent underline when focused */
#dli{display:none;width:100%;height:32px;margin-top:16px;padding:0 11px;border-radius:6px;border:1px solid rgba(255,255,255,.08);border-bottom-color:rgba(255,255,255,.55);background:rgba(255,255,255,.06);color:#fff;font:inherit;font-size:14px;outline:none;user-select:text;-webkit-user-select:text;cursor:text}
#dli:hover{background:rgba(255,255,255,.084)}
#dli:focus{background:rgba(0,0,0,.3);border-bottom:2px solid #fff;padding-bottom:1px}
#dli::placeholder{color:rgba(255,255,255,.45)}
#dli::selection{background:rgba(255,255,255,.28);color:#fff}
#dlg.inp #dli{display:block}
#dlf{display:grid;grid-auto-flow:column;grid-auto-columns:1fr;gap:8px;padding:24px;border-top:1px solid rgba(0,0,0,.25);background:rgba(0,0,0,.12)}
/* three choices: stacked, full width */
#dlz{display:none}
#dlf.three{grid-auto-flow:row}
#dlf.three #dlz{display:block}
.db{height:32px;padding:0 12px;border-radius:6px;border:1px solid rgba(255,255,255,.07);border-bottom-color:rgba(255,255,255,.035);background:rgba(255,255,255,.06);color:#fff;font:inherit;font-size:14px;cursor:default;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;transition:background-color .08s linear,color .08s linear}
.db:hover{background:rgba(255,255,255,.084)}
.db:disabled{opacity:.45;pointer-events:none}
.db:active{background:rgba(255,255,255,.03);color:rgba(255,255,255,.79)}
.db.pri{background:#f2f2f4;color:#111;border-color:rgba(255,255,255,.08);border-bottom-color:rgba(0,0,0,.14)}
.db.pri:hover{background:#e2e2e6}
.db.pri:active{background:#d0d0d6;color:rgba(0,0,0,.7)}
.db.pri.danger{background:#c42b1c;color:#fff}
.db.pri.danger:hover{background:#b52a1c}
.db.pri.danger:active{background:#a32617;color:rgba(255,255,255,.8)}
#dlf.one{grid-template-columns:1fr 1fr;grid-auto-flow:row}#dlf.one #dly{grid-column:2}#dlf.one #dln{display:none}
.db:focus{outline:none}
.db:focus-visible{outline:2px solid #fff;outline-offset:1px}
/* page tours */
#tour{position:absolute;left:0;right:0;bottom:0;top:var(--tb);z-index:28;opacity:0;visibility:hidden;--ta:165,154,240;--qe:cubic-bezier(.32,.72,0,1);transition:opacity .35s,visibility 0s .35s}
#tour.show{opacity:1;visibility:visible;transition:opacity .35s,visibility 0s}
#tor{position:absolute;left:0;top:0;width:0;height:0;pointer-events:none;box-shadow:0 0 0 9999px rgba(0,0,0,.6),0 0 0 2px rgba(255,255,255,.9);transition:left .5s var(--qe),top .5s var(--qe),width .5s var(--qe),height .5s var(--qe),border-radius .5s var(--qe)}
#toc{position:absolute;left:0;top:0;width:300px;padding:18px;border-radius:12px;background:rgb(var(--bar));border:1px solid rgba(255,255,255,.09);box-shadow:0 32px 64px rgba(0,0,0,.38),0 2px 21px rgba(0,0,0,.3);opacity:0;transform:translateY(8px);transition:opacity .3s,transform .45s var(--qe),left .5s var(--qe),top .5s var(--qe)}
#toc.vis{opacity:1;transform:none}
#tour.nt #tor{transition:none}
#tour.nt #toc{transition:opacity .3s,transform .45s var(--qe)}
#tos{color:rgba(255,255,255,.4);font-size:10px;font-variant-numeric:tabular-nums}
#tot{margin-top:6px;font-size:14px;font-weight:600}
#tox{margin-top:6px;color:rgba(255,255,255,.62);font-size:11px;line-height:1.65}
.tof{display:flex;align-items:center;justify-content:space-between;margin-top:16px}
.tof div{display:flex;gap:6px}
.tob{height:32px;padding:0 16px;border-radius:6px;border:0;font:inherit;font-size:11px;font-weight:600;cursor:default;transition:transform .25s var(--qe),background-color .2s,color .2s}
.tob:active{}
.tob.g{color:#aaa;background:rgba(255,255,255,.05)}.tob.g:hover{background:rgba(255,255,255,.09);color:#fff}
.tob.p{color:#fff;background:rgb(var(--ta))}.tob.p:hover{filter:brightness(1.12)}
#tok{background:none;padding:0 4px}
</style>
</head>
<body>
<div id="top"><div id="bar"><img id="ico" src="/app/icon.ico" alt=""><span id="title">Nelian Launcher</span><button id="upd" class="off" title=""><svg viewBox="0 0 14 14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M7 1v8M3 5.5 7 9.5l4-4M3 13h8"/></svg><i></i></button><div id="wb"><button class="wb" data-a="min" title=""><i>&#xE921;</i><svg viewBox="0 0 10 10"><path d="M0 5.5h10"/></svg></button><button class="wb" data-a="max" title=""><i class="mx">&#xE922;</i><i class="rs">&#xE923;</i><svg class="mx" viewBox="0 0 10 10"><rect x=".5" y=".5" width="9" height="9" rx="1"/></svg><svg class="rs" viewBox="0 0 10 10"><path d="M2.5 2.5v-1a1 1 0 0 1 1-1h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-1"/><rect x=".5" y="2.5" width="7" height="7" rx="1"/></svg></button><button class="wb cl" data-a="close" title=""><i>&#xE8BB;</i><svg viewBox="0 0 10 10"><path d="M.5.5l9 9M9.5.5l-9 9"/></svg></button></div></div></div>
<div id="rz"><i data-ht="13"></i><i data-ht="14"></i></div><div id="rzx"><i class="l" data-ht="10"></i><i class="r" data-ht="11"></i><i class="b" data-ht="15"></i><i class="bl" data-ht="16"></i><i class="br" data-ht="17"></i></div>
<div id="nav"><i id="nind"></i><button class="ni" data-n="main"><svg viewBox="0 0 24 24"><path d="M4 10.5 12 4l8 6.5V19a1 1 0 0 1-1 1h-4.5v-5.5h-5V20H5a1 1 0 0 1-1-1z"/></svg><span data-l="Main.Home">Home</span></button><button class="ni" data-n="instances"><svg viewBox="0 0 24 24"><path d="M20.5 7.5 12 3 3.5 7.5v9L12 21l8.5-4.5z"/><path d="M3.8 7.6 12 12l8.2-4.4M12 21v-9"/></svg><span data-l="Main.Instances">Instances</span></button><button class="ni" data-n="skins"><svg viewBox="0 0 24 24"><path d="M9 4 3.5 6.8l2.2 4 2.3-1V20h8V9.8l2.3 1 2.2-4L15 4a3.2 3.2 0 0 1-6 0z"/></svg><span data-l="Main.Skins">Skins</span></button><button class="ni" data-n="settings"><svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="3"/><path d="M19.4 13.5a7.6 7.6 0 0 0 0-3l2-1.6-2-3.4-2.4 1a7.4 7.4 0 0 0-2.6-1.5L14 2.5h-4l-.4 2.5A7.4 7.4 0 0 0 7 6.5l-2.4-1-2 3.4 2 1.6a7.6 7.6 0 0 0 0 3l-2 1.6 2 3.4 2.4-1a7.4 7.4 0 0 0 2.6 1.5l.4 2.5h4l.4-2.5a7.4 7.4 0 0 0 2.6-1.5l2.4 1 2-3.4z"/></svg><span data-l="Main.Settings">Settings</span></button><div class="sp"></div><button class="ni" data-n="logs"><svg viewBox="0 0 24 24"><rect x="3.5" y="4.5" width="17" height="15" rx="2"/><path d="M7.5 9.5l3 2.5-3 2.5M13 15h4"/></svg><span data-l="Main.Logs">Logs</span></button><button class="ni" data-n="help"><svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="8.5"/><path d="M9.7 9.6a2.4 2.4 0 1 1 3.4 2.2c-.7.4-1.1.9-1.1 1.7M12 16.8v.1"/></svg><span data-l="Main.Help">Help</span></button><button class="ni" data-n="accounts"><i class="av"><img id="navav" alt=""><svg viewBox="0 0 24 24"><circle cx="12" cy="9" r="3.5"/><path d="M5.5 19c.8-3.2 3.4-5 6.5-5s5.7 1.8 6.5 5"/></svg></i><span id="navnm" data-l="Main.Accounts">Accounts</span></button></div>
<div id="pages"><div id="wpl"></div><button id="bk" class="hid" title=""><svg class="ic-back" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 6l-6 6 6 6"/></svg><svg class="ic-acc" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="4"/><path d="M4.5 20c.8-3.6 3.9-6 7.5-6s6.7 2.4 7.5 6"/></svg></button></div>
<div id="splash"><div id="qsbg"></div><img src="/app/splash-logo.png" alt=""><div id="sbot"><div id="sst"></div><div id="spb"><div id="spf"></div></div></div></div>
<div id="qs"><div id="qsp"><div id="qsb"></div><img id="qsl" src="/app/splash-logo.png" alt=""><div id="qsc"></div></div></div>
<div id="tour"><div id="tor"></div><div id="toc"><div id="tos"></div><div id="tot"></div><div id="tox"></div><div class="tof"><button class="tob g" id="tok"></button><div><button class="tob g" id="tob"></button><button class="tob p" id="ton"></button></div></div></div></div>
<div id="prompt" class="ov"><div id="pc"><h3 id="ph"></h3><p id="pt"></p><div id="pcode"></div><input id="pi" spellcheck="false" autocomplete="off"><div id="pb"><button class="btn" id="pn">Cancel</button><button class="btn pri" id="py">OK</button></div></div></div>
<div id="dlg" class="ov"><div id="dlb" role="alertdialog" aria-modal="true" aria-labelledby="dlt" aria-describedby="dlx"><div id="dlc"><div id="dlt"></div><div id="dlx"></div><input id="dli" spellcheck="false" autocomplete="off"></div><div id="dlf"><button class="db" id="dly"></button><button class="db" id="dlz"></button><button class="db" id="dln"></button></div></div></div>
<div id="toast"><b id="tt"></b><span id="ts"></span></div>
<script>
(function(){
const ext=window.external;
const send=o=>{try{ext.sendMessage(JSON.stringify(o))}catch(e){console.error(e)}};
const $=id=>document.getElementById(id);
const frames={};
let current=null;
(function(){var d=document.documentElement;addEventListener('keydown',function(e){if(e.key==='Tab')d.classList.add('kbd')},true);addEventListener('mousedown',function(){d.classList.remove('kbd')},true)})();
window.__nel={fromPage(p,s){send({t:"msg",p,d:s})}};
// ---------------------------------------------------------------- nav rail
// The rail lives outside the page iframes. Clicks go to C# (MainThread.OnNav), which switches pages.
// The main page reports its settings drawer, when it is busy launching, the account and the accent colour.
const Nav=(()=>{
const R=$("nav"),B={};R.querySelectorAll(".ni").forEach(b=>{B[b.dataset.n]=b;b.onclick=()=>click(b.dataset.n)});
let page=null,settings=false,locked=false,busy=false,named=false;
const of=p=>p==="main"?(settings?"settings":"main"):p==="modrinth"||p==="modrinth_discover"?"instances":p;
const IND=$("nind");let indAt=null;
function slide(){const a=of(page),b=B[a];if(!b||!b.offsetHeight){IND.style.opacity="0";indAt=null;return}const y=b.offsetTop+b.offsetHeight/2-8;
if(indAt===null){IND.classList.add("nt");IND.style.transform="translateY("+y+"px)";void IND.offsetWidth;IND.classList.remove("nt")}else IND.style.transform="translateY("+y+"px)";IND.style.opacity="1";indAt=a}
addEventListener("resize",()=>{if(indAt!==null){IND.classList.add("nt");slide();void IND.offsetWidth;IND.classList.remove("nt")}});
function paint(){const a=of(page);slide();for(const k in B){B[k].classList.toggle("on",k===a);B[k].disabled=(locked&&k!=="accounts"&&k!=="logs"&&k!=="help")||(busy&&(k==="instances"||k==="accounts"||k==="settings"))}}
function click(n){
if(n==="help"){help();return}
if(n===of(page)&&n!=="instances")return;
send({t:"go",p:n})
}
function help(){
// Home and Settings are Nelian.Forms pages now: both use the shell's tours (Platform/Tours.cs)
if(page)Tour.maybe(page,true,0)
}
return{
page(p){page=p;paint()},
set(m){if(m.locked!=null)locked=!!m.locked;if(m.labels){R.querySelectorAll("[data-l]").forEach(e=>{const v=m.labels[e.dataset.l];if(v&&!(e.id==="navnm"&&named))e.textContent=v});}paint()},
settings(o){o=!!o;if(o!==settings){settings=o;paint()}},
busy(o){o=!!o;if(o!==busy){busy=o;paint()}},
account(a){const i=$("navav"),n=$("navnm");if(a&&a.avatar)i.src=a.avatar;else i.removeAttribute("src");named=!!(a&&a.name);if(named)n.textContent=a.name;requestAnimationFrame(()=>{if(named&&n.scrollWidth>n.clientWidth)B.accounts.setAttribute("data-tip",a.name);else B.accounts.removeAttribute("data-tip")})},
accent(c){if(c)R.style.setProperty("--na",c)}
}
})();
window.__nel.nav=Nav;
// Wallpaper media shared by every page: one element behind all iframes, so switching pages
// never restarts, seeks or rescales the video. Pages hide their own background once it is shown.
window.__nelWp=(()=>{
const L=$("wpl"),TK="wp:time";
let cur=null,name="",tok=0,ready=false,cbs=[],paused=false,relT=0;
const readT=n=>{try{const x=JSON.parse(localStorage.getItem(TK)||"null");if(x&&x.name===n&&typeof x.t==="number")return x.t}catch(e){}return 0};
const saveT=()=>{const m=cur;if(m&&m.tagName==="VIDEO"&&!m.dataset.src&&m.currentTime>0)try{localStorage.setItem(TK,JSON.stringify({name,t:m.currentTime,p:true}))}catch(e){}};
setInterval(()=>{if(!document.hidden)saveT()},3000);
addEventListener("beforeunload",saveT);
const free=m=>{if(m.tagName==="VIDEO"){m.pause();m.removeAttribute("src");m.load()}m.remove()};
function release(m){
if(!m.getAttribute("src"))return;
try{const c=document.createElement("canvas");c.width=m.videoWidth;c.height=m.videoHeight;if(c.width){c.getContext("2d").drawImage(m,0,0);m.poster=c.toDataURL("image/jpeg",.85)}}catch(e){}
m.dataset.t=m.currentTime;m.dataset.src=m.getAttribute("src");m.autoplay=false;m.pause();m.removeAttribute("src");m.load()
}
function vis(){
const m=cur;if(!m||m.tagName!=="VIDEO")return;
clearTimeout(relT);
if(document.hidden||paused){saveT();m.pause();relT=setTimeout(()=>{if((document.hidden||paused)&&cur===m)release(m)},1500)}
else if(m.dataset.src){
const t=+m.dataset.t||0;
m.onloadeddata=()=>{m.onloadeddata=null;try{if(t>0&&isFinite(m.duration))m.currentTime=t%m.duration}catch(e){}if(!document.hidden&&!paused)m.play().catch(()=>{})};
m.src=m.dataset.src;delete m.dataset.src
}
else m.play().catch(()=>{})
}
document.addEventListener("visibilitychange",vis);
function fire(){const c=cbs;cbs=[];c.forEach(f=>{try{f()}catch(e){}})}
return{
apply(it,cb){
const n=it?it.name:"";
if(n===name){if(!cb)return;if(ready)cb();else cbs.push(cb);return}
saveT();
name=n;ready=false;cbs=cb?[cb]:[];
const t=++tok,old=cur;
const done=()=>{if(old){old.classList.remove("in");setTimeout(()=>free(old),700)}};
if(!it){cur=null;done();return}
const v=!!it.video,m=document.createElement(v?"video":"img");
m.className="wm";
if(v){m.muted=true;m.loop=true;m.autoplay=true;m.playsInline=true;m.disablePictureInPicture=true;m.preload="auto"}else m.decoding="async";
const ok=()=>{
m.onloadeddata=m.onload=null;
if(t!==tok){free(m);return}
if(v){const s=readT(n);if(s>0&&isFinite(m.duration)&&s<m.duration-.25)try{m.currentTime=s}catch(e){}}
L.appendChild(m);cur=m;
requestAnimationFrame(()=>requestAnimationFrame(()=>m.classList.add("in")));
done();vis();
setTimeout(()=>{if(t===tok){ready=true;fire()}},old?0:350);
};
if(v)m.onloadeddata=ok;else m.onload=ok;
m.onerror=()=>{if(t===tok){name="";cbs=[]}};
m.src=it.url
},
pause(b){paused=!!b;vis()},
dim(oled){L.classList.toggle("oled",!!oled)}
}
})();
function ret(id,v,err){if(id)send({t:"ret",id,v:v==null?"null":v,err:err||null})}
function run(p,id,js){
const f=frames[p];
if(!f){ret(id,"null","no page");return}
if(!f.ready){f.q.push([id,js]);return}
let v;
try{v=f.el.contentWindow.eval(js)}catch(e){console.error(e);ret(id,"null",String(e));return}
let s;try{s=JSON.stringify(v===undefined?null:v)}catch(e){s="null"}
ret(id,s===undefined?"null":s);
}
// [left, top] of the shared back button where a page's own 42px gap is not at the default 36/32
const BACK_POS={modrinth_discover:[34,29]};
function fadeOut(f,k){
clearTimeout(f.ft);
f.el.classList.remove("on");f.el.setAttribute("inert","");f.el.classList.add("fade");
f.ft=setTimeout(()=>{f.el.classList.remove("fade");if(current!==k)setHidden(f,true)},440);
}
function setHidden(f,h){
if(!h){clearTimeout(f.ft);f.el.classList.remove("fade")}
if(h){f.el.classList.remove("on");f.el.setAttribute("inert","");f.el.setAttribute("data-hidden","1")}
else{f.el.classList.add("on");f.el.removeAttribute("inert");f.el.removeAttribute("data-hidden")}
try{f.el.contentWindow.__nelSetHidden&&f.el.contentWindow.__nelSetHidden(h)}catch(e){}
}
const H={
add(m){
if(frames[m.p])return;
const el=document.createElement("iframe");
el.setAttribute("data-page",m.p);
el.setAttribute("data-hidden","1");
el.setAttribute("inert","");
el.setAttribute("allow","autoplay; fullscreen; clipboard-read; clipboard-write");
const f={el,ready:false,q:[]};
frames[m.p]=f;
el.addEventListener("load",()=>{
if(!el.getAttribute("src"))return;
f.ready=true;
try{el.contentWindow.__nelSetHidden&&el.contentWindow.__nelSetHidden(current!==m.p)}catch(e){}
const q=f.q;f.q=[];q.forEach(x=>run(m.p,x[0],x[1]));
const dq=f.dq||[];f.dq=[];dq.forEach(d=>{try{el.contentWindow.__nelDeliver(d)}catch(e){}});
send({t:"load",p:m.p});
});
$("pages").appendChild(el);
if(m.url)el.setAttribute("src",m.url);
},
nav(m){const f=frames[m.p];if(!f)return;f.ready=false;f.el.setAttribute("src",m.url)},
remove(m){const f=frames[m.p];if(!f)return;delete frames[m.p];f.q.forEach(x=>ret(x[0],"null","removed"));f.el.remove();if(current===m.p)current=null},
show(m){
const prev=current;
current=m.p;
for(const k in frames){
const f=frames[k];
if(k===m.p)setHidden(f,false);
else if(k===prev&&prev!==m.p)fadeOut(f,k);
else if(!f.el.classList.contains("fade"))setHidden(f,true);
}
Tour.shown(m.p);Nav.page(m.p);
const bp=BACK_POS[m.p]||[24,22];$("bk").style.left=bp[0]+"px";$("bk").style.top=bp[1]+"px";
const f=frames[m.p];
if(f){try{f.el.contentWindow.focus()}catch(e){}}
},
eval(m){run(m.p,m.id,m.js)},
deliver(m){const f=frames[m.p];if(!f)return;if(!f.ready){(f.dq=f.dq||[]).push(m.d);return}try{f.el.contentWindow.__nelDeliver(m.d)}catch(e){}},
theme(m){const s=document.documentElement.style;if(m.bg)s.setProperty("--bg",m.bg);if(m.bar)s.setProperty("--bar",m.bar)},
upd(m){
const u=$("upd");
if("visible" in m)u.classList.toggle("off",!m.visible);
if("checking" in m)u.classList.toggle("checking",!!m.checking);
if("has" in m)u.classList.toggle("has",!!m.has);
if("enabled" in m)u.disabled=!m.enabled;
if("tip" in m)u.title=m.tip||"";
},
splash(m){
const s=$("splash");
if("status" in m)$("sst").textContent=m.status||"";
if("pct" in m)$("spf").style.width=Math.max(0,Math.min(100,m.pct|0))+"%";
if("show" in m){s.classList.toggle("gone",!m.show);if(m.show)s.style.display="";else setTimeout(()=>{if(s.classList.contains("gone"))s.style.display="none"},400)}
},
prompt(m){
pid=m.id;$("ph").textContent=m.title||"";$("pt").textContent=m.text||"";
const i=$("pi");i.value="";i.placeholder=m.placeholder||"";
$("py").textContent=m.ok||"OK";$("pn").textContent=m.cancel||"Cancel";
const p=$("prompt");p.classList.toggle("code",!!m.code);p.classList.toggle("nook",m.ok==="");$("pcode").textContent=m.code||"";
p.classList.add("show");if(!m.code)setTimeout(()=>i.focus(),30);
},
prompt_close(m){if(pid===m.id){$("prompt").classList.remove("show");pid=null}},
chrome(m){document.documentElement.setAttribute("data-os",m.os||"");const b=document.body.classList;b.toggle("cc",!!m.custom);b.toggle("nc",!m.custom);b.toggle("max",!!m.max);b.toggle("mac",!!m.custom&&m.os==="mac");b.toggle("lx",!!m.custom&&m.os==="linux")},
navset(m){Nav.set(m)},
back(m){$("bk").classList.toggle("hid",!m.visible);$("bk").classList.toggle("acc",m.icon==="account");if("tip" in m)$("bk").title=m.tip||""},
winstate(m){document.body.classList.toggle("max",!!m.max)},
focus(m){document.body.classList.toggle("inactive",!m.on)},
reveal(){let d=0;const go=()=>{if(!d){d=1;send({t:"painted"})}};requestAnimationFrame(()=>requestAnimationFrame(go));setTimeout(go,300)},
qs_setup(m){QS.open(m)},
qs_wp(m){QS.wp(m)},
qs_ask(m){askOpen(m)},
qs_note(m){noteOpen(m)},
qs_crash(m){crashOpen(m)},
qs_crash_close(m){crashClose(m.id)},
dlg(m){Dlg.open(m)},
tours(m){Tour.set(m)},
toast(m){
$("tt").textContent=m.title||"";$("ts").textContent=m.text||"";
const t=$("toast");t.classList.toggle("pg",m.ok!=null);t.classList.toggle("ok",!!m.ok);t.classList.add("show");clearTimeout(t._h);t._h=setTimeout(()=>t.classList.remove("show"),m.ms||5000);
}
};
// ---------------------------------------------------------------- sheet
// One panel that opens out of the splash logo and closes back into it, like an iOS app icon.
// The panel starts exactly on top of the logo (same image, transparent background), then grows to its
// size while its background fades in, the logo scales up and fades out and the content fades in.
const RM=matchMedia("(prefers-reduced-motion: reduce)").matches;
const Sheet=(()=>{
const R=$("qs"),P=$("qsp"),B=$("qsb"),L=$("qsl"),C=$("qsc"),E="cubic-bezier(.32,.72,0,1)";
let isOpen=false,q=Promise.resolve(),size=null,tg=null,fg=null;
const logo=()=>document.querySelector("#splash>img");
function from(){
const o=R.getBoundingClientRect(),i=logo(),r=i&&i.offsetWidth?i.getBoundingClientRect():null;
const w=r?r.width:120,h=r?r.height:120;
return{x:r?r.left-o.left:(o.width-w)/2,y:r?r.top-o.top:(o.height-h)/2,w,h,r:Math.round(w*.225)}
}
function to(){const o=R.getBoundingClientRect(),s=size(o.width,o.height);return{x:Math.round((o.width-s.w)/2),y:Math.round((o.height-s.h)/2),w:s.w,h:s.h,r:s.r}}
const box=g=>({left:g.x+"px",top:g.y+"px",width:g.w+"px",height:g.h+"px",borderRadius:g.r+"px"});
const ms=d=>RM?Math.min(d,160):d;
function layout(){if(!isOpen)return;tg=to();Object.assign(P.style,box(tg));C.style.width=tg.w+"px";C.style.height=tg.h+"px"}
addEventListener("resize",layout);
function open(build,sz){
return q=q.then(async()=>{
if(isOpen)await shut();
size=sz;
R.classList.add("on");
C.innerHTML="";C.style.width="";C.style.height="";
build(C);
fg=from();tg=to();
Object.assign(P.style,box(tg));
C.style.width=tg.w+"px";C.style.height=tg.h+"px";
L.style.width=fg.w+"px";L.style.height=fg.h+"px";
const i=logo();if(i)i.style.opacity="0";
isOpen=true;
const d=ms(720),o={duration:d,easing:E,fill:"both"};
const a=[
P.animate([{...box(fg),boxShadow:"0 0 0 rgba(0,0,0,0)"},{...box(tg),boxShadow:"0 34px 90px rgba(0,0,0,.45)"}],o),
B.animate([{opacity:0},{opacity:1,offset:.35},{opacity:1}],o),
L.animate([{opacity:1,transform:"translate(-50%,-50%) scale(1)"},{opacity:0,transform:"translate(-50%,-50%) scale(1.7)",offset:.42},{opacity:0,transform:"translate(-50%,-50%) scale(1.7)"}],o),
C.animate([{opacity:0,transform:"translate(-50%,-50%) scale(.9)"},{opacity:0,transform:"translate(-50%,-50%) scale(.92)",offset:.22},{opacity:1,transform:"translate(-50%,-50%) scale(1)"}],o)
];
await Promise.all(a.map(x=>x.finished.catch(()=>{})));
P.style.boxShadow="0 34px 90px rgba(0,0,0,.45)";B.style.opacity="1";L.style.opacity="0";C.style.opacity="1";
a.forEach(x=>x.cancel());
})
}
async function shut(){
if(!isOpen)return;
isOpen=false;
fg=from();tg=to();
const d=ms(560),o={duration:d,easing:E,fill:"both"};
const a=[
P.animate([{...box(tg),boxShadow:"0 34px 90px rgba(0,0,0,.45)"},{...box(fg),boxShadow:"0 0 0 rgba(0,0,0,0)"}],o),
B.animate([{opacity:1},{opacity:1,offset:.5},{opacity:0}],o),
L.animate([{opacity:0,transform:"translate(-50%,-50%) scale(1.7)"},{opacity:0,transform:"translate(-50%,-50%) scale(1.7)",offset:.4},{opacity:1,transform:"translate(-50%,-50%) scale(1)"}],o),
C.animate([{opacity:1,transform:"translate(-50%,-50%) scale(1)"},{opacity:0,transform:"translate(-50%,-50%) scale(.92)",offset:.3},{opacity:0,transform:"translate(-50%,-50%) scale(.92)"}],o)
];
await Promise.all(a.map(x=>x.finished.catch(()=>{})));
const i=logo();if(i)i.style.opacity="";
R.classList.remove("on");C.innerHTML="";C.style.opacity="0";
a.forEach(x=>x.cancel());
}
// re-measure after the content changed and grow/shrink the open panel to it
function fit(){
return q=q.then(async()=>{
if(!isOpen)return;
const a=tg;tg=to();
C.style.width=tg.w+"px";C.style.height=tg.h+"px";
const an=P.animate([box(a),box(tg)],{duration:ms(420),easing:E});
Object.assign(P.style,box(tg));
await an.finished.catch(()=>{})
})
}
return{open,fit,close:()=>q=q.then(shut),color(c){R.style.setProperty("--qbar",c||"var(--bar)")}}
})();
const esc=s=>String(s==null?"":s).replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
const IC={
dl:'<svg viewBox="0 0 24 24"><path d="M12 4v11M7 10.5l5 5 5-5M5 20h14"/></svg>',
ck:'<svg viewBox="0 0 24 24"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg>',
nx:'<svg viewBox="0 0 24 24"><path d="M9 6l6 6-6 6"/></svg>',
bk:'<svg viewBox="0 0 24 24"><path d="M15 6l-6 6 6 6"/></svg>',
plus:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>'
};
// ---------------------------------------------------------------- update question (splash)
function askOpen(m){
Sheet.open(c=>{
const lines=m.lines||[];
c.innerHTML=`<div class="qa"><div class="qam"><div class="qah"><img src="/app/splash-logo.png" alt=""><div><div class="qat">${esc(m.title)}</div><div class="qas">${esc(m.sub)}</div></div></div>${m.warn?`<div class="qaw">${esc(m.warn)}</div>`:""}
<div class="qal">${lines.map((l,i)=>`<div class="qlr"><button type="button" class="qli on${m.force&&l.k==="launcher"?" lock":""}" data-k="${esc(l.k)}" aria-pressed="true">${IC.dl}<span>${esc(l.text)}</span><i class="qcb">${IC.ck}</i></button>${l.notes&&l.notes.length?`<button type="button" class="qnx" data-i="${i}" title="${esc(m.notes)}" aria-label="${esc(m.notes)}">${IC.nx}</button>`:""}</div>`).join("")}</div>
<div class="qaq">${esc(m.q)}</div><div class="qab"><button class="qb g" id="qan">${esc(m.no)}</button><button class="qb p" id="qay">${esc(m.yes)}</button></div></div>
<div class="qan"><div class="qnh"><button type="button" class="qnb" id="qnb" title="${esc(m.back)}" aria-label="${esc(m.back)}">${IC.bk}</button><div><div class="qat" id="qnt"></div><div class="qas" id="qns"></div></div></div><div class="qnl" id="qnl"></div></div></div>`;
const qa=c.querySelector(".qa");
const notesOpen=i=>{
const l=lines[i],ns=l&&l.notes;if(!ns||!ns.length)return;
const one=ns.length===1;
c.querySelector("#qnt").textContent=l.text;
c.querySelector("#qns").textContent=[m.notes,one?ns[0].date:""].filter(Boolean).join(" · ");
// several versions (a launcher that skipped some): each gets its own heading
const secs=n=>(n.sections||[]).map(s=>`<div class="qns">${s.title?`<h4>${esc(s.title)}</h4>`:""}<ul>${(s.items||[]).map(x=>`<li>${x.title?`<b>${esc(x.title)}:</b> `:""}${esc(x.text)}</li>`).join("")}</ul></div>`).join("");
c.querySelector("#qnl").innerHTML=one?secs(ns[0]):ns.map(n=>`<div class="qnv"><div class="qnvh">v${esc(n.version)}${n.date?`<span>${esc(n.date)}</span>`:""}</div>${secs(n)}</div>`).join("");
c.querySelector("#qnl").scrollTop=0;
qa.classList.add("nv");Sheet.fit().then(()=>{const b=c.querySelector("#qnb");if(b)b.focus()})
};
const notesClose=()=>{qa.classList.remove("nv");Sheet.fit().then(()=>{const b=c.querySelector("#qay");if(b)b.focus()})};
c.querySelectorAll(".qnx").forEach(b=>b.onclick=()=>notesOpen(+b.dataset.i));
c.querySelector("#qnb").onclick=notesClose;
// every update starts checked; only the checked ones are installed
const rows=[...c.querySelectorAll(".qli")],yes=c.querySelector("#qay");
const sel=()=>rows.filter(r=>r.classList.contains("on")).map(r=>r.dataset.k);
rows.forEach(r=>r.onclick=()=>{if(r.classList.contains("lock"))return;const on=r.classList.toggle("on");r.setAttribute("aria-pressed",on);yes.disabled=!sel().length});
let sent=false;
const done=v=>{if(sent||(v&&!sel().length))return;sent=true;const s=sel();c.querySelectorAll("button").forEach(b=>b.disabled=true);Sheet.close().then(()=>send({t:"qs",a:"answer",id:m.id,v,sel:s}))};
yes.onclick=()=>done(true);
c.querySelector("#qan").onclick=()=>done(false);
c.onkeydown=e=>{
if(qa.classList.contains("nv")){if(e.key==="Escape"||e.key==="Backspace"){e.preventDefault();notesClose()}return}
if(e.key==="Enter"&&!e.target.closest(".qli,.qnx"))done(true);else if(e.key==="Escape"&&!m.force)done(false)};
},(W,H)=>{
const nv=!!document.querySelector("#qsc .qa.nv"),w=Math.min(nv?560:460,W-48);
const t=document.createElement("div");t.style.cssText="position:absolute;visibility:hidden;width:"+w+"px";t.innerHTML=$("qsc").innerHTML;$("qs").appendChild(t);
const h=t.offsetHeight;t.remove();
return{w,h:Math.min(h,H-48),r:14}
}).then(()=>{const b=document.querySelector("#qay");if(b)b.focus()});
}
// ---------------------------------------------------------------- the game crashed but its window stayed (GameWatchdog)
let crashId=null;
const IC_DOC='<svg viewBox="0 0 24 24"><path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z"/><path d="M14 3v5h5M9 13h6M9 17h4"/></svg>';
function crashOpen(m){
crashId=m.id;
// over the pages (no splash behind it) the panel gets a dimmed backdrop
const R=$("qs");R.classList.remove("out");R.classList.toggle("dim",$("splash").classList.contains("gone"));
Sheet.open(c=>{
c.innerHTML=`<div class="qa qcr"><div class="qam"><div class="qah"><img src="/app/splash-logo.png" alt=""><div><div class="qat">${esc(m.title)}</div><div class="qas">${esc(m.sub)}</div></div></div>
<div class="qal"><div class="qlr"><button type="button" class="qli" id="qcl">${IC_DOC}<span>${esc(m.row||m.log)}</span></button><button type="button" class="qnx" id="qcx" title="${esc(m.row||m.log)}" aria-label="${esc(m.row||m.log)}">${IC.nx}</button></div></div>
<div class="qab"><button class="qb g" id="qcw">${esc(m.wait)}</button><button class="qb d" id="qcs">${esc(m.stop)}</button></div></div>
<div class="qan"><div class="qnh"><button type="button" class="qnb" id="qnb" title="${esc(m.back)}" aria-label="${esc(m.back)}">${IC.bk}</button><div style="min-width:0"><div class="qat" id="qnt"></div><div class="qas">${esc(m.note||"")}</div></div><button class="qb g qcp" id="qcc">${esc(m.copy)}</button></div><pre class="qlog" id="qlg"><code id="qlt"></code></pre></div></div>`;
const qa=c.querySelector(".qa");
c.querySelector("#qnt").textContent=m.log||"";
c.querySelector("#qlt").textContent=m.logText||"";
const logOpen=()=>{qa.classList.add("nv");const l=c.querySelector("#qlg");l.scrollTop=0;l.scrollLeft=0;Sheet.fit().then(()=>{const b=c.querySelector("#qnb");if(b)b.focus()})};
const logClose=()=>{qa.classList.remove("nv");Sheet.fit().then(()=>{const b=c.querySelector("#qcw");if(b)b.focus()})};
c.querySelector("#qcl").onclick=logOpen;
c.querySelector("#qcx").onclick=logOpen;
c.querySelector("#qnb").onclick=logClose;
c.querySelector("#qcc").onclick=()=>{try{navigator.clipboard.writeText(m.logText||"")}catch(e){}};
let sent=false;
const done=v=>{if(sent)return;sent=true;c.querySelectorAll("button").forEach(b=>b.disabled=true);$("qs").classList.add("out");Sheet.close().then(()=>{$("qs").classList.remove("dim","out");if(crashId===m.id)crashId=null;send({t:"qs",a:"crash",id:m.id,v})})};
c.querySelector("#qcw").onclick=()=>done("wait");
c.querySelector("#qcs").onclick=()=>done("stop");
c.onkeydown=e=>{
if(qa.classList.contains("nv")){if(e.key==="Escape"||(e.key==="Backspace"&&e.target.id!=="qlg")){e.preventDefault();logClose()}return}
if(e.key==="Escape")done("wait")};
},(W,H)=>{
const nv=!!document.querySelector("#qsc .qa.nv");
// the log gets a big panel; the question fits its content
if(nv){const w=Math.min(760,W-48);return{w,h:Math.min(560,H-48),r:14}}
const w=Math.min(480,W-48);
const t=document.createElement("div");t.style.cssText="position:absolute;visibility:hidden;width:"+w+"px";t.innerHTML=$("qsc").innerHTML;$("qs").appendChild(t);
const h=t.offsetHeight;t.remove();
return{w,h:Math.min(h,H-48),r:14}
}).then(()=>{const b=document.querySelector("#qcw");if(b)b.focus()});
}
// the game exited by itself while the question was open
function crashClose(id){if(crashId!==id)return;crashId=null;$("qs").classList.add("out");Sheet.close().then(()=>$("qs").classList.remove("dim","out"))}
// ---------------------------------------------------------------- another launcher is already open (splash)
function noteOpen(m){
Sheet.open(c=>{
c.innerHTML=`<div class="qa qnote"><div class="qah"><img src="/app/splash-logo.png" alt=""><div><div class="qat">${esc(m.title)}</div><div class="qas">${esc(m.sub)}</div></div></div>
<div class="qaq">${esc(m.text)}</div><div class="qab"><button class="qb g" id="qan">${esc(m.no)}</button><button class="qb p" id="qay">${esc(m.yes)}</button></div></div>`;
let sent=false;
const done=v=>{if(sent)return;sent=true;c.querySelectorAll("button").forEach(b=>b.disabled=true);Sheet.close().then(()=>send({t:"qs",a:"note",v}))};
c.querySelector("#qay").onclick=()=>done(true);
c.querySelector("#qan").onclick=()=>done(false);
c.onkeydown=e=>{if(e.key==="Escape")done(false);else if(e.key==="Enter"&&!e.target.closest("button"))done(true)};
},(W,H)=>{
const w=Math.min(420,W-48);
const t=document.createElement("div");t.style.cssText="position:absolute;visibility:hidden;width:"+w+"px";t.innerHTML=$("qsc").innerHTML;$("qs").appendChild(t);
const h=t.offsetHeight;t.remove();
return{w,h:Math.min(h,H-48),r:14}
}).then(()=>{const b=document.querySelector("#qay");if(b)b.focus()});
}
// ---------------------------------------------------------------- dialog (confirmations and errors)
// Windows 11 ContentDialog. Two buttons (focus on the safe one) or one OK button when m.cancel is empty.
// Dialogs that arrive while one is open wait in line.
const Dlg=(()=>{
const D=$("dlg"),Y=$("dly"),N=$("dln"),Z=$("dlz"),F=$("dlf"),I=$("dli");
let id=null,one=false,back=null,ht=0;const q=[];
function show(m){
id=m.id;one=!m.cancel;
$("dlt").textContent=m.title||"";$("dlx").textContent=m.text||"";
Y.textContent=m.ok||"OK";N.textContent=m.cancel||"";
Y.className="db pri"+(m.danger?" danger":"");F.classList.toggle("one",one);
Z.textContent=m.alt||"";F.classList.toggle("three",!!m.alt&&!one);
// text field (rename): Enter confirms, the primary button needs a non-empty value
const inp=m.input!=null;D.classList.toggle("inp",inp);
if(inp){I.value=m.input||"";I.placeholder=m.placeholder||"";I.maxLength=m.max>0?m.max:256;Y.disabled=!I.value.trim()}else Y.disabled=false;
clearTimeout(ht);D.classList.add("show");
requestAnimationFrame(()=>requestAnimationFrame(()=>D.classList.add("in")));
// a question focuses the safe choice, so Enter / Space never confirms by accident
setTimeout(()=>{if(inp){I.focus();I.select()}else(one?Y:N).focus()},30);
}
function answer(v){
if(id==null)return;
const i=id;id=null;
const value=D.classList.contains("inp")&&v?I.value.trim():null;
send({t:"dlg",id:i,v,value});
if(q.length){D.classList.remove("in");setTimeout(()=>show(q.shift()),RM?0:120);return}
D.classList.remove("in");clearTimeout(ht);ht=setTimeout(()=>{if(id==null)D.classList.remove("show")},RM?0:170);
try{if(back&&back.focus)back.focus()}catch(e){}back=null;
}
Y.onclick=()=>{if(!Y.disabled)answer(true)};
N.onclick=()=>answer(false);
Z.onclick=()=>answer("alt");
I.addEventListener("input",()=>{Y.disabled=!I.value.trim()});
I.addEventListener("keydown",e=>{if(e.key==="Enter"){e.preventDefault();if(!Y.disabled)answer(true)}});
D.addEventListener("mousedown",e=>{if(e.target===D)e.preventDefault()});
D.addEventListener("keydown",e=>{
if(e.key==="Escape"){e.preventDefault();answer(one)}
else if(e.target===I&&e.key!=="Tab")return;
else if(!one&&(e.key==="Tab"||e.key.startsWith("Arrow"))){e.preventDefault();const o=D.classList.contains("inp")?[I,Y,N].filter(x=>!x.disabled):F.classList.contains("three")?[Y,Z,N]:[Y,N],k=o.indexOf(document.activeElement);o[(k+(e.shiftKey||e.key==="ArrowLeft"||e.key==="ArrowUp"?o.length-1:1))%o.length].focus()}
else if(one&&e.key==="Tab")e.preventDefault();
});
return{
open(m){if(id!=null){q.push(m);return}back=document.activeElement;show(m)},
isOpen:()=>id!=null
}
})();
// ---------------------------------------------------------------- quick setup (first launch)
const QS=(()=>{
const STEPS=["lang","ver","mem","look","prefs","done"];
const THB={oled:"9,9,11",graphite:"24,24,26"};
let d=null,st=null,ix=0,c=null,bgTok=0;
const T=k=>{const s=d.strings[st.lang]||d.strings.en||{};return s[k]!=null?s[k]:(d.strings.en||{})[k]||k};
const gb=n=>(n/1024).toFixed(n%1024?1:0).replace(".0","")+" GB";
function html(){
const seg=(g,items)=>`<div class="qsg" data-g="${g}">${items.map(x=>`<button data-v="${x[0]}" data-k="${x[1]}"></button>`).join("")}</div>`;
return `<div class="qx"><div class="qhd"><img src="/app/splash-logo.png" alt=""><span>Nelian</span><em id="qn"></em></div><div class="qv">
<section class="qst" data-s="lang"><h1 data-k="Setup.WelcomeTitle"></h1><p data-k="Setup.WelcomeText"></p><div class="qlb" data-k="Setup.Language"></div>
<div class="qg2"><button class="qo" data-g="lang" data-v="en"><b class="qm">EN</b><span><strong>English</strong><small>English</small></span></button><button class="qo" data-g="lang" data-v="tr"><b class="qm">TR</b><span><strong>Türkçe</strong><small>Turkish</small></span></button></div></section>
<section class="qst" data-s="ver"><h1 data-k="Setup.VersionTitle"></h1><p data-k="Setup.VersionText"></p><div class="qlb" data-k="Setup.Version"></div>
<div class="qg2"><button class="qo" data-g="ver" data-v="1.8.9"><b class="qm">1.8</b><span><strong>Nelian 1.8.9</strong><small data-k="Setup.Ver189"></small></span></button><button class="qo" data-g="ver" data-v="1.21"><b class="qm">1.21</b><span><strong>Nelian 1.21.11</strong><small data-k="Setup.Ver121"></small></span></button></div></section>
<section class="qst" data-s="mem"><h1 data-k="Setup.MemoryTitle"></h1><p id="qmt"></p><div class="qmem"><div class="qmv" id="qmv"></div><div class="qms" data-k="Setup.MemoryFor"></div></div>
<input class="qrg" id="qmr" type="range" min="1024" step="512"><div class="qch" id="qmc"></div><div class="qhint" data-k="Setup.MemoryHint"></div></section>
<section class="qst" data-s="look"><h1 data-k="Setup.LookTitle"></h1><p data-k="Setup.LookText"></p><div class="qlb" data-k="Setup.Wallpaper"></div><div class="qwp" id="qwp"></div>
<div class="qlb" data-k="Setup.Theme"></div>${seg("theme",[["default","Setup.ThemeDefault"],["oled","Setup.ThemeOled"],["graphite","Setup.ThemeGraphite"]])}</section>
<section class="qst" data-s="prefs"><h1 data-k="Setup.PrefsTitle"></h1><p data-k="Setup.PrefsText"></p>
<div class="qrow"><div><strong data-k="Setup.RpcTitle"></strong><small data-k="Setup.RpcText"></small></div><button class="qtg" id="qrpc"><i></i></button></div>
<div class="qlb" data-k="Setup.Behavior"></div>${seg("lb",[["KeepOpen","Setup.KeepOpen"],["Minimize","Setup.Minimize"],["Close","Setup.Close"]])}</section>
<section class="qst qdone" data-s="done"><div class="qck"><svg viewBox="0 0 52 52"><circle cx="26" cy="26" r="24"/><path d="M15.5 27l7 7 14-15"/></svg></div><h1 data-k="Setup.DoneTitle"></h1><p data-k="Setup.DoneText"></p></section>
</div><div class="qft"><div class="qdots">${STEPS.map(()=>"<i></i>").join("")}</div><div class="qbt"><button class="qb g" id="qbk" data-k="Setup.Back"></button><button class="qb p" id="qnx"></button></div></div></div>`
}
function i18n(){
c.querySelectorAll("[data-k]").forEach(e=>e.textContent=T(e.dataset.k));
c.querySelector("#qmt").textContent=T("Setup.MemoryText").replace("{0}",Math.round(d.totalMb/1024)+" GB");
c.querySelector("#qnx").textContent=T(ix===STEPS.length-1?"Setup.Start":"Setup.Continue");
const ch=c.querySelector("#qmc");
ch.innerHTML=[2048,3072,4096,6144,8192,12288].filter(v=>v<=d.maxMb).map(v=>`<button class="qc" data-m="${v}">${gb(v)}${v===d.recMb?`<span class="qr">· ${esc(T("Setup.Recommended"))}</span>`:""}</button>`).join("");
ch.querySelectorAll(".qc").forEach(b=>b.onclick=()=>mem(+b.dataset.m));
mem(st.mem);
wpRender();
}
function mark(g){c.querySelectorAll(`[data-g="${g}"]`).forEach(e=>{if(e.dataset.v!=null)e.classList.toggle("on",e.dataset.v===String(st[g]));else e.querySelectorAll("button").forEach(b=>b.classList.toggle("on",b.dataset.v===String(st[g])))})}
function pick(g,v){
st[g]=v;mark(g);
if(g==="lang"){i18n();send({t:"qs",a:"lang",v})}
else if(g==="theme")Sheet.color(THB[v]||"");
else if(g==="wp")bg();
}
function mem(v){
v=Math.max(1024,Math.min(d.maxMb,Math.round(v/512)*512));st.mem=v;
const r=c.querySelector("#qmr");r.max=d.maxMb;r.value=v;r.style.setProperty("--p",((v-1024)/Math.max(1,d.maxMb-1024)*100)+"%");
c.querySelector("#qmv").textContent=gb(v);
c.querySelectorAll("#qmc .qc").forEach(b=>b.classList.toggle("on",+b.dataset.m===v));
}
function wpItems(){return[{name:"",url:"%%BG%%",video:false}].concat((d.wp&&d.wp.items)||[])}
function wpRender(){
const g=c.querySelector("#qwp");
g.innerHTML=wpItems().map(it=>`<button class="qw" data-g="wp" data-v="${esc(it.name)}">${it.video?`<video src="${esc(it.url)}" muted loop autoplay playsinline preload="metadata"></video>`:`<img src="${esc(it.url)}" alt="" loading="lazy" decoding="async">`}<span>${esc(it.name?it.name.replace(/\.[^.]+$/,""):T("Setup.Default"))}</span></button>`).join("")+`<button class="qw add" id="qwa">${IC.plus}<span>${esc(T("Setup.AddWallpaper"))}</span></button>`;
g.querySelectorAll(".qw[data-g]").forEach(b=>b.onclick=()=>pick("wp",b.dataset.v));
g.querySelector("#qwa").onclick=()=>send({t:"qs",a:"wp_add"});
mark("wp");
}
// the chosen wallpaper, blurred, behind the panel
function bg(){
const L=$("qsbg"),it=wpItems().find(x=>x.name===st.wp)||wpItems()[0],t=++bgTok;
L.classList.add("in");
const m=document.createElement(it.video?"video":"img");m.className="qbm";
if(it.video){m.muted=true;m.loop=true;m.autoplay=true;m.playsInline=true}
const ok=()=>{if(t!==bgTok){m.remove();return}L.appendChild(m);requestAnimationFrame(()=>requestAnimationFrame(()=>m.classList.add("in")));const old=[...L.children].filter(x=>x!==m);setTimeout(()=>old.forEach(x=>{if(x.pause)x.pause();x.remove()}),800)};
if(it.video)m.onloadeddata=ok;else m.onload=ok;
m.src=it.url;
}
function go(n){
const prev=ix;ix=Math.max(0,Math.min(STEPS.length-1,n));
c.querySelectorAll(".qst").forEach((s,i)=>{s.classList.toggle("on",i===ix);s.classList.toggle("past",i<ix)});
c.querySelectorAll(".qdots i").forEach((e,i)=>e.classList.toggle("on",i===ix));
c.querySelector("#qn").textContent=(ix+1)+" / "+STEPS.length;
c.querySelector("#qbk").classList.toggle("hid",ix===0);
c.querySelector("#qnx").textContent=T(ix===STEPS.length-1?"Setup.Start":"Setup.Continue");
if(prev!==ix)setTimeout(()=>{const b=c&&c.querySelector("#qnx");if(b)b.focus()},40);
}
function finish(){
c.querySelectorAll("button").forEach(b=>b.disabled=true);
const v=Object.assign({},st);
$("qsbg").classList.remove("in");
Sheet.close().then(()=>{$("qsbg").innerHTML="";Sheet.color("");send({t:"qs",a:"done",v})});
}
function open(m){
d=m;st=Object.assign({lang:"en",ver:"1.8.9",mem:4096,wp:"",theme:"default",rpc:true,lb:"Minimize"},m.state||{});ix=0;
Sheet.open(el=>{
c=el;el.innerHTML=html();
el.querySelectorAll("[data-g]").forEach(e=>{
const g=e.dataset.g;
if(e.dataset.v!=null)e.onclick=()=>pick(g,e.dataset.v);
else e.querySelectorAll("button").forEach(b=>b.onclick=()=>pick(g,b.dataset.v));
});
const r=el.querySelector("#qmr");r.oninput=()=>mem(+r.value);
const rp=el.querySelector("#qrpc");rp.classList.toggle("on",!!st.rpc);rp.onclick=()=>{st.rpc=!st.rpc;rp.classList.toggle("on",st.rpc)};
el.querySelector("#qbk").onclick=()=>go(ix-1);
el.querySelector("#qnx").onclick=()=>{if(ix===STEPS.length-1)finish();else go(ix+1)};
el.onkeydown=e=>{if(e.key==="Enter"&&e.target.tagName!=="INPUT"){e.preventDefault();el.querySelector("#qnx").click()}};
i18n();["lang","ver","theme","lb"].forEach(mark);Sheet.color(THB[st.theme]||"");go(0);bg();
},(W,H)=>({w:Math.min(860,W-48),h:Math.min(560,H-48),r:14}));
}
function wp(m){if(!d)return;d.wp=m.wp;if(m.select!=null)st.wp=m.select;if(c){wpRender();bg()}}
return{open,wp}
})();
// ---------------------------------------------------------------- page tours
// Spotlights elements inside a page's iframe (same origin). Shown once per page, F1 shows it again.
const Tour=(()=>{
const O=$("tour"),RG=$("tor"),CD=$("toc");
let defs={},ui={},seen=new Set(),ready=false,on=null,steps=[],i=0,tm=0;
const host=k=>(defs[k]&&defs[k].f)||k;
function doc(){const f=frames[host(on)];try{return f&&f.el.contentDocument}catch(e){return null}}
function find(s,dc){
dc=dc||doc();if(!dc)return null;
const p=s.split("@");let el=null;try{el=dc.querySelector(p[0]);if(el&&p[1])el=el.closest(p[1])}catch(e){}
if(!el)return null;const r=el.getBoundingClientRect();if(r.width<=3||r.height<=3)return null;
// skip elements another layer covers (e.g. the project page over the Discover search)
const cx=r.left+r.width/2,cy=r.top+r.height/2,vw=dc.documentElement.clientWidth,vh=dc.documentElement.clientHeight;
if(cx>=0&&cy>=0&&cx<vw&&cy<vh){const h=dc.elementFromPoint(cx,cy);if(h&&!el.contains(h)&&!h.contains(el))return null}
return el
}
function blocked(){return $("prompt").classList.contains("show")||$("dlg").classList.contains("show")||$("qs").classList.contains("on")||!$("splash").classList.contains("gone")}
function maybe(k,force,delay){
if(!ready||on||!defs[k])return;
if(!force&&seen.has(k))return;
clearTimeout(tm);tm=setTimeout(()=>start(k,force),delay==null?750:delay)
}
function start(k,force){
if(on||!defs[k])return;
const f=frames[host(k)];if(!f||!f.ready||current!==host(k))return;
if(blocked()){tm=setTimeout(()=>start(k,force),800);return}
let dc;try{dc=f.el.contentDocument}catch(e){return}
if(defs[k].w&&!dc.querySelector(defs[k].w))return;
if(!force&&seen.has(k))return;
on=k;steps=defs[k].steps.filter(s=>find(s.s,dc));
if(!steps.length){on=null;return}
try{const a=getComputedStyle(dc.documentElement).getPropertyValue("--plr").trim();O.style.setProperty("--ta",a||"165,154,240")}catch(e){}
i=0;O.classList.add("nt","show");go();
setTimeout(()=>{try{$("ton").focus()}catch(e){}},30)
}
function go(){
const s=steps[i],last=i===steps.length-1;
$("tos").textContent=(i+1)+" / "+steps.length;
$("tot").textContent=s.t;$("tox").textContent=s.x;
$("ton").textContent=last?ui.done:ui.next;$("tok").textContent=ui.skip;$("tob").textContent=ui.back;
$("tob").style.display=i?"":"none";$("tok").style.visibility=last?"hidden":"visible";
CD.classList.remove("vis");
const el=find(s.s);
if(!el){if(last)end();else{steps.splice(i,1);go()}return}
if(s.sc){try{el.scrollIntoView({block:"center",behavior:RM?"auto":"smooth"})}catch(e){}setTimeout(place,520)}
else setTimeout(place,60)
}
function place(){
if(!on)return;
const s=steps[i],el=find(s.s),f=frames[host(on)];if(!el||!f)return;
const fr=f.el.getBoundingClientRect(),o=O.getBoundingClientRect(),r=el.getBoundingClientRect(),p=6;
const x=r.left+fr.left-o.left,y=r.top+fr.top-o.top;
RG.style.left=(x-p)+"px";RG.style.top=(y-p)+"px";RG.style.width=(r.width+p*2)+"px";RG.style.height=(r.height+p*2)+"px";RG.style.borderRadius=((s.r||14)+p)+"px";
const w=CD.offsetWidth,h=CD.offsetHeight;
const below=y+r.height+p+14,above=y-p-14-h;
let top,left=x;
if(below+h<=o.height-16)top=below;
else if(above>=16)top=above;
else{top=Math.min(Math.max(16,y),o.height-h-16);left=x+r.width+p+14;if(left+w>o.width-16)left=x-p-14-w}
left=Math.min(Math.max(left,16),o.width-w-16);
CD.style.left=left+"px";CD.style.top=Math.max(16,top)+"px";
if(O.classList.contains("nt")){void CD.offsetWidth;O.classList.remove("nt")}
CD.classList.add("vis")
}
function end(){if(!on)return;const k=on;on=null;O.classList.remove("show");CD.classList.remove("vis");seen.add(k);send({t:"tour_done",p:k})}
$("ton").onclick=()=>{if(i<steps.length-1){i++;go()}else end()};
$("tob").onclick=()=>{if(i>0){i--;go()}};
$("tok").onclick=end;
addEventListener("resize",()=>{if(on)place()});
document.addEventListener("keydown",e=>{if(!on)return;if(e.key==="Escape"){e.preventDefault();end()}else if(e.key==="ArrowRight")$("ton").click();else if(e.key==="ArrowLeft")$("tob").click()});
return{
set(m){defs=m.defs||{};ui=m.ui||{};(m.seen||[]).forEach(x=>seen.add(x));ready=true;if(current)maybe(current,false,900)},
maybe,
shown(k){if(on&&host(on)!==k)end();maybe(k)}
}
})();
window.__nel.tour=(k,force)=>Tour.maybe(k,!!force,force?0:650);
let pid=null;
function answer(v){$("prompt").classList.remove("show");const id=pid;pid=null;if(id)send({t:"prompt",id,v})}
$("py").onclick=()=>answer($("pi").value);
$("pn").onclick=()=>answer(null);
$("pi").addEventListener("keydown",e=>{if(e.key==="Enter")answer($("pi").value);else if(e.key==="Escape")answer(null)});
$("upd").onclick=()=>send({t:"upd_click"});
document.querySelectorAll("#wb .wb").forEach(b=>b.onclick=()=>send({t:"win",a:b.dataset.a}));
$("bk").onclick=()=>send({t:"back"});
$("bar").addEventListener("mousedown",e=>{if(e.button!==0||!document.body.classList.contains("cc")||e.target.closest("button"))return;if(e.detail===2){send({t:"win",a:"max"});return}send({t:"win",a:"drag",ht:2})});
["rz","rzx"].forEach(id=>$(id).addEventListener("mousedown",e=>{if(e.button!==0)return;e.preventDefault();send({t:"win",a:"drag",ht:+(e.target.dataset.ht||12)})}));
document.addEventListener("contextmenu",e=>{if(!e.target.closest||!e.target.closest("#pi"))e.preventDefault()});
document.addEventListener("keydown",e=>{const k=(e.key||"").toLowerCase(),c=e.ctrlKey||e.metaKey;if(k==="f5"||k==="f12"||(c&&k.length===1&&"rpfgjus+-=0".includes(k)))e.preventDefault()},true);

// ---- Theme service (Dec 2026): the HTML pages' UiBase theme/wallpaper code, unchanged, now also in the shell.
// C# sends the UI preferences (uiset) and the wallpaper list (wpset); the accent from the wallpaper, the theme
// surfaces and the Transparency/Blur levels end up as CSS variables on the shell's <html> and classes on its
// <body>, which Nelian.Forms pages copy (FormView.ThemeMirror). The HTML pages still run their own copy.
(function(){
const wpHost=window.__nelWp;
const uiSend=(t,d)=>send(Object.assign({t},d||{}));
let uiP={blur:100,transp:100,skin3d:true,accent:"auto",theme:"default",dock:"hover"},uiPerf=false;
const uiLvl=(v,max)=>v===true?100:v===false?0:Math.max(0,Math.min(max,+v||0));
function uiFx(){
const b=document.body;if(!b)return;
const bl=uiLvl(uiP.blur,200),tr=uiLvl(uiP.transp,100),r=document.documentElement.style,lx=document.documentElement.getAttribute("data-os")==="linux";
r.setProperty("--bk",String(bl/100));
r.setProperty("--sa",uiPerf?".97":lx?String(Math.max(.9,Math.round((.97-tr/100*.65)*1000)/1000)):String(Math.round((.97-tr/100*.65)*1000)/1000));
r.setProperty("--ga",uiPerf?".97":String(Math.max(lx?.9:0,Math.round((.97-tr/100*.62)*1000)/1000)));
b.classList.toggle("perf",uiPerf);
b.classList.toggle("noblur",uiPerf||bl<=0||lx);
b.classList.toggle("opaque",uiPerf||tr<100||lx);
b.classList.toggle("no3d",uiPerf||!uiP.skin3d);
document.documentElement.dataset.theme=uiP.theme||"default";
document.documentElement.dataset.dock=uiP.dock||"hover";
if(wpHost)try{wpHost.dim(uiP.theme==="oled")}catch(e){}

}
function perfSet(on){
uiPerf=!!on;
try{localStorage.setItem("perf",on?"1":"0")}catch(e){}
uiFx()
}
function uiSet(p){
const prev=JSON.stringify(uiP);
uiP=Object.assign({},uiP,p||{});
if(JSON.stringify(uiP)===prev)return;
try{localStorage.setItem("ui",JSON.stringify(uiP))}catch(e){}
uiFx();themeApply()
}
function uiBoot(){
try{uiPerf=localStorage.getItem("perf")==="1";const x=JSON.parse(localStorage.getItem("ui")||"null");if(x&&typeof x==="object"){uiP=Object.assign({},uiP,x);uiP.blur=uiLvl(uiP.blur,200);uiP.transp=uiLvl(uiP.transp,100)}}catch(e){}
uiFx()
}
window.addEventListener("storage",e=>{if(e.key==="perf"||e.key==="ui"){uiBoot();if(e.key==="ui")themeApply()}});
uiBoot();
const wpS=document.documentElement.style;
let wpTok=0,wpCur=null,wpName="",wpPaused=false,wpRun=false,wpC=null,thSent=null;
const wpQ=[],wpPend={};
function wpHS(h,s,l){const a=s*Math.min(l,1-l),f=n=>{const k=(n+h/30)%12;return Math.round(255*(l-a*Math.max(-1,Math.min(k-3,9-k,1))))};return f(0)+","+f(8)+","+f(4)}
function hexHS(x){
const m=/^#?([0-9a-f]{6})$/i.exec(x||"");if(!m)return null;
const n=parseInt(m[1],16),r=(n>>16&255)/255,g=(n>>8&255)/255,b=(n&255)/255,mx=Math.max(r,g,b),mn=Math.min(r,g,b),c=mx-mn,l=(mx+mn)/2;
const h=c?(mx===r?((g-b)/c+6)%6:mx===g?(b-r)/c+2:(r-g)/c+4)*60:0;
return[h,c?Math.min(1,c/(1-Math.abs(2*l-1))):0]
}
const TH={oled:{sf:"5,5,7",sf2:"15,15,18",bg:"0,0,0",bar:"9,9,11"},graphite:{sf:"19,19,21",sf2:"29,29,32",bg:"13,13,14",bar:"24,24,26"}};
function themeApply(){
const a=uiP.accent&&uiP.accent!=="auto"?hexHS(uiP.accent):null,c=a||wpC,t=TH[uiP.theme];
const set=(k,v)=>v==null?wpS.removeProperty(k):wpS.setProperty(k,v);
let bg="",bar="";
if(c){
const h=c[0],s=c[1],pu=wpHS(h,s,.46),pl=wpHS(h,Math.min(1,s+.05),.68),pd=wpHS(h,s,.36);
set("--pr",pu);set("--plr",pl);set("--pu","rgb("+pu+")");set("--pl","rgb("+pl+")");set("--pd","rgb("+pd+")");set("--pdr",pd);
}else["--pu","--pl","--pd","--pdr","--pr","--plr"].forEach(k=>set(k,null));
if(t){set("--sfr",t.sf);set("--sf2r",t.sf2);bg=t.bg;bar=t.bar}
else if(c){const h=c[0],s=c[1];set("--sfr",wpHS(h,Math.min(s,.35),.08));set("--sf2r",wpHS(h,Math.min(s,.3),.11));bg=wpHS(h,Math.min(s,.5),.05);bar=wpHS(h,Math.min(s,.5),.1)}
else{set("--sfr",null);set("--sf2r",null)}
const k=bg+"|"+bar;
if(k!==thSent){thSent=k;uiSend("wptheme",{bg,bar})}
// the shell's nav rail marks the selected item in the same accent
try{const n=window.__nel&&window.__nel.nav;if(n)n.accent(getComputedStyle(document.documentElement).getPropertyValue("--plr").trim())}catch(e){}
}
function wpTheme(c){wpC=c||null;themeApply()}
function wpColor(d){
const B=new Float64Array(24),S=new Float64Array(24);let T=0,n=0;
for(let i=0;i<d.length;i+=16){
n++;
const r=d[i]/255,g=d[i+1]/255,b=d[i+2]/255,mx=Math.max(r,g,b),c=mx-Math.min(r,g,b);
if(mx<.18||c<.1)continue;
const sv=c/mx,h=(mx===r?((g-b)/c+6)%6:mx===g?(b-r)/c+2:(r-g)/c+4)*60,w=sv*mx,k=Math.floor(h/15)%24;
B[k]+=w;S[k]+=w*sv;T+=w
}
if(T<n*.025)return[220,.12];
let bi=0,bs=-1;
for(let i=0;i<24;i++){const s=B[i]+.5*(B[(i+23)%24]+B[(i+1)%24]);if(s>bs){bs=s;bi=i}}
return[bi*15+7.5,Math.min(.85,Math.max(.42,S[bi]/(B[bi]||1)))]
}
function wpFit(x,s,w,h,W,H){const k=Math.max(W/w,H/h),dw=w*k,dh=h*k;x.drawImage(s,(W-dw)/2,(H-dh)/2,dw,dh)}
async function wpMake(it){
const W=384,H=216,cv=document.createElement("canvas");
cv.width=W;cv.height=H;
const x=cv.getContext("2d",{willReadFrequently:true});
if(it.video){
const v=document.createElement("video");
v.muted=true;v.preload="auto";v.src=it.url;
try{
await new Promise((ok,no)=>{v.onloadeddata=ok;v.onerror=no;setTimeout(no,8000)});
try{v.currentTime=Math.min(1,(v.duration||2)/2);await new Promise(ok=>{v.onseeked=ok;setTimeout(ok,1500)})}catch(e){}
wpFit(x,v,v.videoWidth,v.videoHeight,W,H)
}finally{v.removeAttribute("src");v.load()}
}else{
const b=await(await fetch(it.url)).blob();
const m=await createImageBitmap(b,{resizeWidth:W*2,resizeQuality:"medium"});
wpFit(x,m,m.width,m.height,W,H);m.close()
}
return{t:cv.toDataURL("image/jpeg",.72),c:wpColor(x.getImageData(0,0,W,H).data)}
}
async function wpPump(){
if(wpRun)return;wpRun=true;
while(wpQ.length){
const j=wpQ.shift();let r={t:"",c:null};
try{r=await wpMake(j.it);try{localStorage.setItem(j.k,JSON.stringify(r))}catch(e){}}catch(e){console.error(e)}
delete wpPend[j.k];j.res(r);
await new Promise(z=>setTimeout(z,40))
}
wpRun=false
}
function wpMeta(it){
const k="wp:"+it.name+":"+it.v;
try{const x=localStorage.getItem(k);if(x)return Promise.resolve(JSON.parse(x))}catch(e){}
if(wpPend[k])return wpPend[k];
return wpPend[k]=new Promise(res=>{wpQ.push({it,k,res});wpPump()})
}
function wpDrop(n){try{Object.keys(localStorage).filter(k=>k.startsWith("wp:"+n+":")).forEach(k=>localStorage.removeItem(k))}catch(e){}}
function wpSave(it,c){try{if(it)localStorage.setItem("wp:last",JSON.stringify({name:it.name,url:it.url,video:!!it.video,v:it.v,c}));else localStorage.removeItem("wp:last")}catch(e){}}
const wpL=()=>{let e=$("wp");if(!e){e=document.createElement("div");e.id="wp";document.body.prepend(e)}return e};
const wpTimeKey="wp:time";
function wpSaveTime(){
const m=wpCur;
if(!m||m.tagName!=="VIDEO"||m.paused)return;
try{localStorage.setItem(wpTimeKey,JSON.stringify({name:wpName,t:m.currentTime,p:true}))}catch(e){}
}
function wpReadTime(name){
try{const x=JSON.parse(localStorage.getItem(wpTimeKey)||"null");if(x&&x.name===name&&typeof x.t==="number")return x}catch(e){}
return null;
}
setInterval(()=>{if(!document.hidden)wpSaveTime()},3000);
window.addEventListener("beforeunload",wpSaveTime);
window.addEventListener("pagehide",wpSaveTime);
document.addEventListener("visibilitychange",()=>{if(document.hidden)wpSaveTime()});
function wpFree(m){if(!m)return;if(m.tagName==="VIDEO"){m.pause();m.removeAttribute("src");m.load()}m.remove()}
function wpRel(m){
if(!m.getAttribute("src"))return;
try{const c=document.createElement("canvas");c.width=m.videoWidth;c.height=m.videoHeight;if(c.width){c.getContext("2d").drawImage(m,0,0);m.poster=c.toDataURL("image/jpeg",.85)}}catch(e){}
m.dataset.src=m.getAttribute("src");m.dataset.t=m.currentTime;m.autoplay=false;m.pause();m.removeAttribute("src");m.load()
}
function wpLoad(m){
const st=wpReadTime(wpName),t=st?st.t:(+m.dataset.t||0);
m.onloadeddata=()=>{m.onloadeddata=null;try{if(t>0&&isFinite(m.duration))m.currentTime=t%m.duration}catch(e){}if(!document.hidden&&!wpPaused)m.play().catch(()=>{})};
m.src=m.dataset.src;delete m.dataset.src
}
let wpRelT=0;
function wpVis(){
if(wpHost)return;
const m=wpCur;if(!m||m.tagName!=="VIDEO")return;
clearTimeout(wpRelT);
if(document.hidden||wpPaused){m.pause();wpRelT=setTimeout(()=>{if((document.hidden||wpPaused)&&wpCur===m)wpRel(m)},1500)}
else if(m.dataset.src)wpLoad(m);
else m.play().catch(()=>{})
}
function wpPause(b){wpPaused=!!b;if(wpHost)try{wpHost.pause(wpPaused)}catch(e){}else wpVis()}
function wpApply(it){
const n=it?it.name:"";
if(n===wpName)return;
if(wpHost){
wpName=n;
const t=++wpTok;
if(!it){document.body.classList.remove("wpx");wpHost.apply(null);wpTheme(null);wpSave(null);return}
wpHost.apply({name:it.name,url:it.url,video:!!it.video},()=>{if(t===wpTok)document.body.classList.add("wpx")});
wpMeta(it).then(x=>{if(t!==wpTok)return;wpTheme(x.c);wpSave(it,x.c)});
return
}
if(wpCur){wpSaveTime();}
wpName=n;
const t=++wpTok,L=wpL(),old=wpCur;
const done=()=>{if(old){old.classList.remove("in");setTimeout(()=>wpFree(old),700)}};
if(!it){wpCur=null;done();wpTheme(null);wpSave(null);return}
const v=it.video,m=document.createElement(v?"video":"img");
m.className="wm";
if(v){m.muted=true;m.loop=true;m.autoplay=true;m.playsInline=true;m.disablePictureInPicture=true;m.preload="auto"}else m.decoding="async";
const ok=()=>{
if(t!==wpTok){wpFree(m);return}
if(v){const st=wpReadTime(it.name);if(st&&st.t>0&&isFinite(m.duration)&&st.t<m.duration-0.25){try{m.currentTime=st.t}catch(e){}}}
L.appendChild(m);wpCur=m;
requestAnimationFrame(()=>requestAnimationFrame(()=>m.classList.add("in")));
done();wpVis()
};
if(v)m.onloadeddata=ok;else m.onload=ok;
m.onerror=()=>{if(t===wpTok){wpName="";wpTheme(null)}};
m.src=it.url;
wpMeta(it).then(x=>{if(t!==wpTok)return;wpTheme(x.c);wpSave(it,x.c)})
}
function wpBoot(){try{const l=JSON.parse(localStorage.getItem("wp:last")||"null");if(l&&l.url){wpTheme(l.c||null);wpApply(l)}}catch(e){}}
document.addEventListener("visibilitychange",wpVis);
function wpSync(){try{const l=JSON.parse(localStorage.getItem("wp:last")||"null");if(l&&l.url){if(l.name!==wpName)wpTheme(l.c||null);wpApply(l)}else wpApply(null)}catch(e){}}
window.addEventListener("storage",e=>{if(e.key==="wp:last")wpSync()});
document.addEventListener("visibilitychange",()=>{if(!document.hidden)wpSync()});
window.addEventListener("pageshow",wpSync);
window.addEventListener("focus",wpSync);
themeApply();
if(document.body)wpBoot();else document.addEventListener("DOMContentLoaded",wpBoot);

function wpSet(d){const items=d&&Array.isArray(d.items)?d.items:[];wpApply(items.find(x=>x.name===(d&&d.selected))||null)}
// Settings' wallpaper tiles: a small picture (a video's frame) and the accent the launcher would take from it
const wpInfo=async it=>{const m=await wpMeta(it);return{t:m.t||"",pa:m.c?wpHS(m.c[0],m.c[1],.46):""}};
window.__nelTheme={uiSet,perfSet,wpSet,wpPause,wpInfo,wpDrop};
})();
H.navacc=m=>{try{Nav.account({name:m.name||"",avatar:m.avatar||""})}catch(e){}};
H.navbusy=m=>{try{Nav.busy(!!m.on)}catch(e){}};
H.tour=m=>{try{Tour.maybe(m.k,!!m.force,m.force?0:650)}catch(e){}};
H.uiset=m=>{const t=window.__nelTheme;if(!t)return;if(m.d)t.uiSet(m.d);if(m.perf!=null)t.perfSet(m.perf)};
H.wpset=m=>{const t=window.__nelTheme;if(t)t.wpSet(m.d)};
H.wppause=m=>{const t=window.__nelTheme;if(t)t.wpPause(!!m.on)};
ext.receiveMessage(raw=>{let m;try{m=JSON.parse(raw)}catch(e){return}const h=H[m.t];if(h){try{h(m)}catch(e){console.error(e)}}});
send({t:"ready"});
})();
</script>
%%TIP%%
</body>
</html>
""";
    }
}

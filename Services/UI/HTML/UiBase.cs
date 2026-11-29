namespace Nelian.Services.UI.HTML
{
    internal static class UiBase
    {
        public static readonly string Css = CssTemplate.Replace("%%BG%%", BgUri());

        static string BgUri()
        {
            try
            {
                return "data:image/webp;base64," + Convert.ToBase64String(Nelian.Platform.AppAssets.Get("bg.webp") ?? Array.Empty<byte>());
            }
            catch { return ""; }
        }

        private const string CssTemplate = """
:root{--tx:#f2f2f2;--mut:#7d7d85;--pu:#8a2be2;--pl:#b66cff;--pd:#7623c0;--pdr:118,35,192;--pr:138,43,226;--plr:182,108,255;--sfr:17,17,25;--sf2r:26,26,38;--bd:rgba(255,255,255,.075);--bh:rgba(255,255,255,.14);--e:cubic-bezier(.16,1,.3,1);--defbg:url("%%BG%%")}
*{box-sizing:border-box;margin:0;padding:0;cursor:default;user-select:none;-webkit-user-select:none;-webkit-user-drag:none}
input{cursor:text;user-select:text;-webkit-user-select:text}
html,body{width:100%;height:100%;overflow:hidden;background:transparent!important}
body{position:relative;isolation:isolate;color:var(--tx);font:12px "Segoe UI Variable Text","Segoe UI",sans-serif}
body::before{content:"";position:fixed;inset:0;z-index:-2;background:linear-gradient(rgba(8,8,12,.25),rgba(8,8,12,.25)),var(--defbg) center/cover no-repeat #07030f}
body::after{content:"";position:fixed;inset:0;z-index:-1;background:radial-gradient(circle at 85% 0%,rgba(var(--pr),.2),transparent 34%),radial-gradient(circle at 0 100%,rgba(var(--pr),.1),transparent 30%)}
body::before{transition:opacity .6s ease}
body.wpx::before{opacity:0}
#wp{position:fixed;left:-24px;top:-24px;width:calc(100vw + 48px);height:calc(100vh + 48px);z-index:-2;overflow:hidden;pointer-events:none;transform:translateZ(0);contain:strict}
#wp::after{content:"";position:absolute;inset:0;background:rgba(8,8,12,.32)}
#wp:empty::after{display:none}
.wm{position:absolute;left:0;top:0;display:block;width:100%;height:100%;min-width:100%;min-height:100%;max-width:none;object-fit:cover;opacity:0;transition:opacity .6s ease}
.wm.in{opacity:1}
button{font:inherit;color:inherit;background:none;border:0;outline:0}
:focus{outline:none}
::-webkit-scrollbar{width:4px}
::-webkit-scrollbar-thumb{background:rgba(255,255,255,.12);border-radius:4px}
.page{width:100%;height:100%;padding:32px 36px;overflow:hidden}
.hd{height:62px;display:flex;align-items:flex-start;justify-content:space-between;position:relative;z-index:20}
.glass{background:linear-gradient(135deg,rgba(255,255,255,.12),rgba(255,255,255,.045));border:1px solid rgba(255,255,255,.1);box-shadow:inset 0 1px 0 rgba(255,255,255,.08),0 10px 30px rgba(0,0,0,.22)}
.plus{position:relative;width:18px;height:18px}
.plus::before,.plus::after{content:"";position:absolute;left:50%;top:50%;width:17px;height:2px;border-radius:4px;background:currentColor;transform:translate(-50%,-50%)}
.plus::after{transform:translate(-50%,-50%) rotate(90deg)}
.pbtn{height:46px;min-width:145px;padding:0 24px;display:flex;align-items:center;justify-content:center;gap:9px;border-radius:23px;color:#fff;font-size:12px;font-weight:650;background:linear-gradient(135deg,var(--pu),var(--pd));border:1px solid rgba(var(--plr),.25);box-shadow:0 8px 25px rgba(var(--pr),.18),inset 0 1px 0 rgba(255,255,255,.1);transition:transform .3s var(--e),box-shadow .3s,filter .3s}
.pbtn:hover{transform:translateY(-3px);filter:brightness(1.1);box-shadow:0 14px 35px rgba(var(--pr),.28),inset 0 1px 0 rgba(255,255,255,.12)}
.pbtn:active{transform:scale(.96)}
.pbtn:disabled{opacity:.6;transform:none;filter:none}
@keyframes up{from{opacity:0;transform:translateY(14px)}}
@keyframes spin{to{transform:rotate(360deg)}}
.snap,.snap *{transition:none!important}
.loading{position:fixed;inset:0;z-index:200;display:flex;align-items:center;justify-content:center;background:rgba(8,8,12,.4);backdrop-filter:blur(calc(8px*var(--bk,1)));opacity:0;visibility:hidden;pointer-events:none;transition:opacity .3s,visibility 0s .3s}
.loading.show{opacity:1;visibility:visible;pointer-events:auto;transition:opacity .3s,visibility 0s}
.lbox{width:220px;padding:25px 20px;text-align:center;border-radius:24px;background:linear-gradient(135deg,rgba(var(--sf2r),.92),rgba(var(--sfr),.88));border:1px solid rgba(255,255,255,.1);box-shadow:0 30px 90px rgba(0,0,0,.45),inset 0 1px 0 rgba(255,255,255,.06);transform:scale(.9) translateY(10px);transition:transform .5s var(--e)}
.loading.show .lbox{transform:none}
.loader{width:30px;height:30px;margin:auto;border:2px solid rgba(255,255,255,.1);border-top-color:var(--pl);border-radius:50%}
.loading.show .loader{animation:spin .75s linear infinite}
.lt{margin-top:15px;font-size:12px;font-weight:600}
.lm{margin-top:5px;color:var(--mut);font-size:10px;min-height:12px}
.toast{position:fixed;left:50%;bottom:84px;z-index:300;max-width:430px;padding:11px 18px;border-radius:20px;color:#e7a0a0;background:rgba(50,30,30,.9);border:1px solid rgba(255,100,100,.15);font-size:11px;opacity:0;visibility:hidden;transform:translate(-50%,12px);pointer-events:none;backdrop-filter:blur(calc(20px*var(--bk,1)));transition:opacity .3s,transform .4s var(--e),visibility 0s .4s}
.toast.ok{color:#bfe8c8;background:rgba(25,45,32,.92);border-color:rgba(85,200,120,.2)}
.toast.show{opacity:1;visibility:visible;transform:translate(-50%,0);transition:opacity .3s,transform .4s var(--e),visibility 0s}
.dlc{position:fixed;top:20px;left:50%;transform:translateX(-50%);z-index:400;display:flex;flex-direction:column;gap:10px;width:320px;max-width:calc(100vw - 40px);pointer-events:none}
.dlk{display:flex;gap:12px;align-items:center;padding:12px 14px;border-radius:18px;backdrop-filter:blur(calc(20px*var(--bk,1)));opacity:0;transform:translateY(-24px) scale(.96);transition:opacity .3s,transform .5s var(--e)}
.dlk.nto{opacity:1;transform:none}
.dli{flex:none;width:30px;height:30px;border-radius:50%;border:2px solid rgba(255,255,255,.1);border-top-color:var(--pl);animation:spin .75s linear infinite;display:flex;align-items:center;justify-content:center;font-size:14px;font-weight:700}
.dlk.ok .dli,.dlk.err .dli{animation:none;border-color:transparent}
.dlk.ok .dli{background:rgba(85,200,120,.18);color:#bfe8c8}
.dlk.ok .dli::before{content:"✓"}
.dlk.err .dli{background:rgba(255,100,100,.18);color:#e7a0a0}
.dlk.err .dli::before{content:"!"}
.dlb{min-width:0;flex:1}
.dlt{font-size:12px;font-weight:650;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.dls{margin-top:2px;color:var(--mut);font-size:10px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.dlp{margin-top:7px;height:3px;border-radius:3px;background:rgba(255,255,255,.1);overflow:hidden}
.dlp i{display:block;height:100%;width:0;border-radius:3px;background:linear-gradient(90deg,var(--pu),var(--pl));transition:width .2s}
.dlk.ok .dlp,.dlk.err .dlp{display:none}
.dlk.ind .dlp i{width:40%!important;transition:none;animation:ind 1.1s var(--e) infinite}
@keyframes ind{from{transform:translateX(-100%)}to{transform:translateX(250%)}}
body.perf *,body.perf *::before,body.perf *::after{backdrop-filter:none!important;-webkit-backdrop-filter:none!important;filter:none!important}
body.noblur *,body.noblur *::before,body.noblur *::after{backdrop-filter:none!important;-webkit-backdrop-filter:none!important}
body.opaque .glass{background:rgba(var(--sf2r),var(--sa,.97))!important}
body.opaque .loading{background:rgba(8,8,12,.7)}
body.opaque .toast{background:rgba(50,30,30,.98)}
body.opaque .toast.ok{background:rgba(25,45,32,.98)}
html[data-theme=oled] body::before{background:linear-gradient(rgba(0,0,0,.55),rgba(0,0,0,.55)),var(--defbg) center/cover no-repeat #000}
html[data-theme=oled] #wp::after{background:rgba(0,0,0,.55)}
html[data-theme=oled] body::after,html[data-theme=graphite] body::after{opacity:.45}
html .bn.p,html .li{background-image:linear-gradient(135deg,rgba(var(--pr),.85),rgba(var(--pdr),.72));border-color:rgba(var(--plr),.25)}
html .bn.p:hover,html .li:hover{background-image:linear-gradient(135deg,rgba(var(--pr),.95),rgba(var(--pdr),.82))}
html .li{box-shadow:0 4px 16px rgba(var(--pr),.14)}
html .bn.on{background:rgba(var(--pr),.35);border-color:rgba(var(--plr),.35)}
html .kcc.on{box-shadow:0 0 14px rgba(var(--pr),.35)}
html .ki.on{background:rgba(var(--pr),.12);box-shadow:0 0 14px rgba(var(--pr),.3)}
html .mi:focus{border-color:rgba(var(--plr),.6)}
html .av,html .hv{background-image:linear-gradient(135deg,rgb(var(--pr)),rgb(var(--pdr)))}
html .ht span{background-image:linear-gradient(120deg,#fff,rgb(var(--plr)),rgb(var(--pr)))}
html .tub.p{background-image:linear-gradient(135deg,rgb(var(--pr)),rgb(var(--pdr)))}
html .tur{box-shadow:0 0 0 9999px rgba(6,6,10,.74),0 0 0 2px rgba(var(--plr),.75),0 0 32px rgba(var(--pr),.45)}
html .rb:focus-visible,html .pbtn:focus-visible,html .pf:focus-visible,html .ca:focus-visible{outline-color:rgba(var(--plr),.8)}
""";

        public const string Overlays = """
<div class="loading" id="loading"><div class="lbox"><div class="loader"></div><div class="lt" id="lt"></div><div class="lm" id="lm"></div></div></div>
<div class="toast" id="toast"></div>
""";

        public const string Js = """
const $=id=>document.getElementById(id);
// Inside the launcher shell the wallpaper media plays once, behind every page iframe (see Shell.Html).
const wpHost=(()=>{try{const p=window.parent;return p!==window&&p.__nelWp?p.__nelWp:null}catch(e){return null}})();
const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
const txt=(id,v)=>{const e=$(id);if(e)e.textContent=v??""};
function send(action,data={}){const w=window.chrome&&window.chrome.webview;if(w)try{w.postMessage(JSON.stringify({action,...data}))}catch(e){console.error(e)}}
let toastT;
function showToast(m,ok){const e=$("toast");e.textContent=m||"";e.classList.toggle("ok",!!ok);e.classList.add("show");clearTimeout(toastT);toastT=setTimeout(()=>e.classList.remove("show"),4200)}
function showLoading(t,m){if(t)txt("lt",t);if(m!==undefined&&m!==null)txt("lm",m);$("loading").classList.add("show")}
function hideLoading(){$("loading").classList.remove("show")}
document.addEventListener("contextmenu",e=>e.preventDefault());
document.addEventListener("dragstart",e=>e.preventDefault());
let uiP={blur:100,transp:100,skin3d:true,accent:"auto",theme:"default",dock:"hover"},uiPerf=false;
const uiLvl=(v,max)=>v===true?100:v===false?0:Math.max(0,Math.min(max,+v||0));
function uiFx(){
const b=document.body;if(!b)return;
const bl=uiLvl(uiP.blur,200),tr=uiLvl(uiP.transp,100),r=document.documentElement.style;
r.setProperty("--bk",String(bl/100));
r.setProperty("--sa",uiPerf?".97":String(Math.round((.97-tr/100*.65)*1000)/1000));
b.classList.toggle("perf",uiPerf);
b.classList.toggle("noblur",uiPerf||bl<=0);
b.classList.toggle("opaque",uiPerf||tr<100);
b.classList.toggle("no3d",uiPerf||!uiP.skin3d);
document.documentElement.dataset.theme=uiP.theme||"default";
document.documentElement.dataset.dock=uiP.dock||"hover";
if(wpHost)try{wpHost.dim(uiP.theme==="oled")}catch(e){}
if(window.onUiFx)try{onUiFx()}catch(e){console.error(e)}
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
if(k!==thSent){thSent=k;send("wp_theme",{bg,bar})}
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
const dlT={};let dlBox;
function dlWrap(){if(!dlBox){dlBox=$("dlc");if(!dlBox){dlBox=document.createElement("div");dlBox.id="dlc";dlBox.className="dlc";document.body.appendChild(dlBox)}}return dlBox}
function dlRender(d){
const box=dlWrap();let el=$("dl_"+d.id);
if(d.state==="hide"){
clearTimeout(dlT[d.id]);
if(el){el.id="";el.classList.remove("nto");setTimeout(()=>el.remove(),500)}
return
}
if(!el){
el=document.createElement("div");el.id="dl_"+d.id;el.className="dlk glass";
el.innerHTML='<div class="dli"></div><div class="dlb"><div class="dlt"></div><div class="dls"></div><div class="dlp"><i></i></div></div>';
box.prepend(el);requestAnimationFrame(()=>requestAnimationFrame(()=>el.classList.add("nto")))
}
const ind=d.state==="run"&&d.pct<0;
el.classList.toggle("ok",d.state==="ok");
el.classList.toggle("err",d.state==="err");
el.classList.toggle("ind",ind);
el.querySelector(".dlt").textContent=d.title||"";
el.querySelector(".dls").textContent=(d.label||"")+(d.state==="run"&&!ind?"  "+d.pct+"%":"");
el.querySelector(".dlp i").style.width=Math.max(0,Math.min(100,d.pct|0))+"%";
clearTimeout(dlT[d.id]);
if(d.state!=="run")dlT[d.id]=setTimeout(()=>{el.classList.remove("nto");setTimeout(()=>el.remove(),500)},d.state==="err"?6000:3500)
}
function dlCard(id,title,pct,state,label){
const d={id,title,pct,state,label};
dlRender(d);
try{localStorage.setItem("dl:evt",JSON.stringify({...d,n:Math.random()}))}catch(e){}
}
function dlInfo(id, title, text) {
    const box = dlWrap();
    let el = $("dl_" + id);

    if (!el) {
        el = document.createElement("div");
        el.id = "dl_" + id;
        el.className = "dlk glass";

        el.style.display = "flex";
        el.style.width = "100%";
        el.style.minHeight = "60px"; 
        el.style.boxSizing = "border-box";

        el.innerHTML = `
            <div class="dlb" style="display:flex; flex-direction:column; justify-content:center; flex:1; width:100%; min-width:0;">
                <div class="dlt"></div>
                <div class="dls"></div>
            </div>
        `;

        box.prepend(el);
        requestAnimationFrame(() => requestAnimationFrame(() => el.classList.add("nto")));
    }

    el.querySelector(".dlt").textContent = title || "Launching";
    el.querySelector(".dls").textContent = text || "";

    clearTimeout(dlT[id]);
}
window.addEventListener("storage",e=>{if(e.key==="dl:evt"&&e.newValue)try{dlRender(JSON.parse(e.newValue))}catch(x){}});
""";
    }
}
namespace Nelian.Services.UI.HTML
{
    internal static class MainIndex
    {
        public static readonly string Html = Template
            .Replace("%%BASE_CSS%%", UiBase.Css)
            .Replace("%%SETTINGS_CSS%%", SettingsIndex.Css)
            .Replace("%%SETTINGS%%", SettingsIndex.Markup)
            .Replace("%%OVERLAYS%%", UiBase.Overlays)
            .Replace("%%BASE_JS%%", UiBase.Js)
            .Replace("%%SETTINGS_JS%%", SettingsIndex.Js);

        private const string Template = """
<!DOCTYPE html>
<html lang="tr">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Nelian</title>
<style>
%%BASE_CSS%%
/* Home: a column of cards on the left (Quick Join, What's new), the skin standing in the space on the right,
   a command bar docked along the bottom (version, memory, server, Play) */
.home{position:fixed;inset:0;display:flex;flex-direction:column}
.main{position:relative;flex:1;min-height:0;display:flex;gap:24px;padding:24px 28px 20px}
.side{position:relative;z-index:20;width:360px;flex:none;display:flex;flex-direction:column;gap:12px;min-height:0;pointer-events:none}
.side>*{pointer-events:auto}
.stage{flex:1;min-width:0;display:flex;justify-content:flex-end}
.home .stage>.pc{animation:up .3s var(--e) .08s backwards}
.pc{position:relative;width:300px;height:100%;padding:16px;border-radius:12px;display:flex;flex-direction:column;justify-content:flex-end}
/* 3D Character off: no card at all */
body.no3d .pc{display:none}
.pci{display:flex;flex-direction:column;align-items:center;gap:2px;text-align:center}
.pci b{max-width:100%;font-size:16px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.pci span{color:var(--mut);font-size:12px}
.pcb{height:32px;margin-top:14px;border-radius:6px;color:#fff;font-size:13px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.07);transition:background-color .083s linear}
.pcb:hover{background:rgba(255,255,255,.1)}
.pcb:active{background:rgba(255,255,255,.04);color:rgba(255,255,255,.79)}
@media(max-width:1000px){.pc{width:240px}}
.home .side>.card,.home>.cbar{animation:up .3s var(--e) backwards}
.home .side>.card+.card{animation-delay:.04s}
.home>.cbar{animation-delay:.08s}
body.leaving .home,body.leaving .walker{opacity:0;transition:opacity .15s linear}
.card{position:relative;padding:14px 8px 10px;border-radius:12px}
/* each card is its own layer (backdrop-filter): the Quick Join card (and its add-server flyout) sits above What's new */
#qjc{z-index:2}
#nw{z-index:1}
.chd{display:flex;align-items:center;gap:8px;height:28px;padding:0 6px 0 8px;margin-bottom:6px}
.chd h3{flex:1;min-width:0;font-size:14px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.chd small{color:var(--mut);font-size:12px;white-space:nowrap}
.ib{width:28px;height:28px;flex:none;display:grid;place-items:center;border-radius:6px;color:rgba(255,255,255,.85);transition:background-color .083s linear}
.ib:hover{background:rgba(255,255,255,.08);color:#fff}
.ib:active{background:rgba(255,255,255,.05)}
.ib:disabled{opacity:.4}
.ib .plus{transform:scale(.85)}
/* Quick Join rows */
.qj{display:flex;flex-direction:column;gap:2px}
.qr{position:relative;width:100%;height:52px;display:flex;align-items:center;gap:12px;padding:0 8px;border-radius:8px;text-align:left;transition:background-color .083s linear}
.qr:hover{background:rgba(255,255,255,.06)}
.qr:active{background:rgba(255,255,255,.04)}
.qr:disabled{opacity:.5}
body.ingame .qr{opacity:.5;pointer-events:none}
.qr img,.qr .ql{width:36px;height:36px;flex:none;border-radius:8px;box-shadow:0 0 0 1px rgba(255,255,255,.08)}
.qr img{image-rendering:pixelated;object-fit:cover}
.qr .ql{display:grid;place-items:center;font-size:15px;font-weight:600;background:rgba(255,255,255,.07)}
.qr .qn{flex:1;min-width:0;display:flex;flex-direction:column;gap:2px}
.qr .qn b{font-size:13px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.qr .qn span{color:var(--mut);font-size:12px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.qr .qn span.on{color:#7bd88f}
.qr .qn span.on::before{content:"";display:inline-block;width:6px;height:6px;margin:0 6px 1px 0;border-radius:50%;background:currentColor}
.qr .qx{width:26px;height:26px;flex:none;display:grid;place-items:center;border-radius:6px;color:rgba(255,255,255,.7);font-size:16px;opacity:0;transition:opacity .083s linear,background-color .083s linear}
.qr:hover .qx{opacity:1}
.qr .qx:hover{background:rgba(255,255,255,.1);color:#fff}
.qe{padding:4px 8px 6px;color:var(--mut);font-size:12px;line-height:1.5}
.qa{position:absolute;right:8px;top:46px;z-index:40;width:300px;padding:14px;border-radius:12px;background:rgb(var(--sf2r));border:1px solid rgba(255,255,255,.09);box-shadow:0 12px 28px rgba(0,0,0,.4);display:flex;flex-direction:column;gap:10px;opacity:0;visibility:hidden;transform:translateY(-6px);transition:opacity .1s linear,transform .2s var(--e),visibility 0s .2s}
.qa.show{opacity:1;visibility:visible;transform:none;transition:opacity .1s linear,transform .2s var(--e),visibility 0s}
.qa h5{font-size:13px;font-weight:600}
.qa .r2{display:flex;gap:8px}
.qa .in{flex:1;min-width:0;height:32px;border-radius:6px;font-size:13px}
.qa .sbtn{height:32px;border-radius:6px;font-size:13px}
/* What's new */
.nw.hid{display:none}
.seg{position:relative;display:flex;padding:2px;border-radius:8px;background:rgba(255,255,255,.06)}
.seg button{position:relative;z-index:1;height:24px;padding:0 10px;border-radius:6px;color:rgba(255,255,255,.7);font-size:12px;transition:color .1s linear}
.seg button:hover{color:#fff}
.seg button.on{color:#fff}
.seg i{position:absolute;left:0;top:2px;height:24px;border-radius:6px;background:rgba(255,255,255,.12);transition:transform .25s var(--e),width .25s var(--e)}
.nwv{margin:-2px 8px 8px;color:var(--mut);font-size:12px}
.nwv:empty{display:none}
.nwl li.nwe{padding-left:0;color:var(--mut)}
.nwl li.nwe::before{display:none}
.nw{min-height:0;display:flex;flex-direction:column}
.nwl{min-height:0;overflow:hidden;margin:0;padding:0 10px 0 12px;list-style:none;color:rgba(255,255,255,.79);font-size:12px;line-height:1.55}
.nwl li{position:relative;margin:0 0 6px;padding-left:14px;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.nwl li::before{content:"";position:absolute;left:2px;top:.62em;width:4px;height:4px;border-radius:50%;background:rgba(255,255,255,.45)}
.nwl li b{color:#fff;font-weight:600}
.lnk{align-self:flex-start;height:28px;margin:4px 0 0 2px;padding:0 8px;border-radius:6px;color:var(--pl);font-size:12px;font-weight:600;transition:background-color .083s linear}
.lnk:hover{background:rgba(255,255,255,.06)}
/* the skin's shadow on the ground */
.wks{position:absolute;left:-58px;top:116px;width:116px;height:24px;border-radius:50%;background:radial-gradient(closest-side,rgba(0,0,0,.5),rgba(0,0,0,0))}
/* command bar */
.cbar{position:relative;z-index:30;margin:0;height:80px;flex:none;display:flex;align-items:center;gap:16px;padding:0 24px;border-width:1px 0 0;border-radius:0;box-shadow:none}
.fld{display:flex;flex-direction:column;gap:5px;min-width:0}
.il{color:var(--mut);font-size:12px;line-height:14px}
.cbar .dd{height:32px;min-width:168px;padding:0 32px 0 11px;border-radius:6px;font-size:13px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.07);border-bottom-color:rgba(255,255,255,.035);transition:background-color .083s linear}
.cbar .dd:hover{background:rgba(255,255,255,.084)}
.cbar .dd.open{background:rgba(255,255,255,.035)}
.cbar .dd .dv{overflow:hidden;white-space:nowrap;text-overflow:ellipsis}
.cbar .dc{right:13px}
.cbar .dl{top:auto;bottom:calc(100% + 4px);max-height:260px;border-radius:10px;transform:translateY(6px)}
.cbar .dd.open .dl{transform:none}
.vs{transition:opacity .15s linear}
.vs .dd.hid{display:none}
.vs.off,.inf.off,.fld.off{opacity:.5;pointer-events:none}
.sep{width:1px;height:40px;flex:none;background:rgba(255,255,255,.08)}
.inf{height:54px;min-width:96px;padding:0 10px;display:flex;flex-direction:column;align-items:flex-start;justify-content:center;gap:5px;border-radius:6px;text-align:left;transition:background-color .083s linear}
.inf:hover{background:rgba(255,255,255,.06)}
.inf:active{background:rgba(255,255,255,.035)}
.inf b{max-width:180px;font-size:13px;font-weight:600;line-height:16px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.cbar .sp{flex:1}
.status{max-width:320px;color:var(--mut);font-size:12px;line-height:16px;text-align:right;opacity:0;transition:opacity .15s linear}
.status.show{opacity:1}
.status.err{color:#ff99a4}
.ic{width:16px;height:16px;flex:none}
.lk{display:grid}
.lk>.pbtn{grid-area:1/1;height:44px;min-width:184px;font-size:14px;transition:background-color .083s linear,color .083s linear,opacity .15s linear,visibility 0s}
.lk>.kill{background:#c42b1c;opacity:0;visibility:hidden;pointer-events:none;transition:background-color .083s linear,opacity .15s linear,visibility 0s .15s}
.lk>.kill:hover{background:#b52a1c}
.lk>.kill:active{background:#a32617}
body.ingame .lk>.kill{opacity:1;visibility:visible;pointer-events:auto;transition:background-color .083s linear,opacity .15s linear,visibility 0s}
body.ingame .lk>#launchButton{opacity:0;visibility:hidden;pointer-events:none;transition:opacity .15s linear,visibility 0s .15s}
@media(max-width:900px){.inf{min-width:0}.cbar .dd{min-width:132px}.lk>.pbtn{min-width:140px}#cSrv{display:none}}
.walker{position:fixed;left:0;top:0;width:0;height:0;z-index:3;pointer-events:none;opacity:0;transition:opacity .3s linear}
.walker.on{opacity:1}
body.no3d .walker{display:none!important}
/* tutorial: WinUI teaching tip */
.tu{position:fixed;inset:0;z-index:240;opacity:0;visibility:hidden;pointer-events:none;transition:opacity .2s linear,visibility 0s .2s}
.tu.show{opacity:1;visibility:visible;pointer-events:auto;transition:opacity .2s linear,visibility 0s}
.tur{position:fixed;left:0;top:0;width:0;height:0;pointer-events:none;box-shadow:0 0 0 9999px rgba(0,0,0,.6),0 0 0 2px rgba(255,255,255,.9);transition:left .35s var(--e),top .35s var(--e),width .35s var(--e),height .35s var(--e),border-radius .35s var(--e)}
.tuc{position:fixed;left:0;top:0;width:320px;padding:16px;border-radius:12px;background:rgb(var(--sf2r));border:1px solid rgba(255,255,255,.09);box-shadow:0 32px 64px rgba(0,0,0,.38),0 2px 21px rgba(0,0,0,.3);opacity:0;transform:translateY(6px);transition:opacity .15s linear,transform .25s var(--e),left .35s var(--e),top .35s var(--e)}
.tuc.vis{opacity:1;transform:none}
.tu.nt .tur{transition:none}
.tu.nt .tuc{transition:opacity .15s linear,transform .25s var(--e)}
.tus{color:var(--mut);font-size:12px;font-variant-numeric:tabular-nums}
.tut{margin-top:4px;font-size:14px;font-weight:600}
.tux{margin-top:6px;color:rgba(255,255,255,.79);font-size:13px;line-height:1.5}
.tuf{display:flex;align-items:center;justify-content:space-between;margin-top:16px}
.tg{display:flex;gap:8px}
.tub{height:32px;padding:0 14px;border-radius:6px;font-size:13px;border:1px solid rgba(255,255,255,.07);transition:background-color .083s linear,color .083s linear}
.tub.g{color:#fff;background:rgba(255,255,255,.06)}
.tub.g:hover{background:rgba(255,255,255,.084)}
.tub.p{color:#fff;background:var(--pu)}
.tub.p:hover{background:rgba(var(--pr),.9)}
#tuk{background:none;border-color:transparent;padding:0 8px;color:rgba(255,255,255,.79)}
#tuk:hover{background:rgba(255,255,255,.06);color:#fff}
body.perf *,body.perf *::before,body.perf *::after{backdrop-filter:none!important;-webkit-backdrop-filter:none!important;filter:none!important}
body.opaque .cbar{background:rgba(var(--sf2r),var(--sa,.97))!important}
body.perf .home>.qjw,body.perf .home>.cbar{animation:none}

%%SETTINGS_CSS%%
</style>
</head>
<body class="snap leaving">
<div class="home" id="home">
<div class="main">
<div class="side" id="side">
<div class="card glass" id="qjc">
<div class="chd"><h3 data-i18n="Main.QuickJoin">Quick Join</h3><span class="qw" id="qjAddW"><button class="ib" id="qjAdd" onclick="qjOpen(event)"><span class="plus"></span></button></span></div>
<div class="qj" id="qj"><div id="qjl" style="display:contents"></div></div>
<div class="qa" id="qa" onclick="event.stopPropagation()"><h5 data-i18n="Main.QuickJoinAdd">Add a server to Quick Join</h5><div class="r2"><input class="in" id="qaIn" spellcheck="false" autocomplete="off" maxlength="260" placeholder="play.example.com"><button class="sbtn" onclick="qjSubmit()" data-i18n="Main.Add">Add</button></div></div>
</div>
<div class="card glass nw hid" id="nw">
<div class="chd"><h3 data-i18n="Main.WhatsNew">What's new</h3><div class="seg" id="nws"><i></i><button data-k="client">Client</button><button data-k="launcher">Launcher</button></div></div>
<div class="nwv" id="nwv"></div>
<ul class="nwl" id="nwl"></ul>
<button class="lnk" id="nwa" onclick="send('open_settings',{s:'changelog'})" data-i18n="Main.SeeAll">See all</button>
</div>
</div>
<div class="stage" id="stage"><div class="pc glass" id="pc"><div class="pci"><b id="pcn"></b><span id="pct"></span></div><button class="pcb" onclick="openSkins()" data-i18n="Main.Skins">Skins</button></div></div>
</div>
<div class="cbar glass" id="cbar">
<div class="fld" id="cw"><div class="il" data-i18n="Main.VersionType">Version Type</div><div class="dd" id="sVersionType"></div></div>
<div class="fld vs" id="vs"><div class="il" data-i18n="Main.Version">Version</div><div class="dd" id="sVersion"></div><div class="dd" id="sNelianVersion"></div></div>
<div class="sep"></div>
<button class="inf" id="cMem" onclick="openSettings('sMemory')"><span class="il" data-i18n="Main.Memory">Memory</span><b id="memory">4096 MB</b></button>
<button class="inf" id="cSrv" onclick="openSettings('sServer')"><span class="il" data-i18n="Main.Server">Server</span><b id="server">Default</b></button>
<div class="sp"></div>
<div class="status" id="status"></div>
<div class="lk"><button class="pbtn" id="launchButton" onclick="launch()"><svg class="ic" viewBox="0 0 24 24" fill="currentColor"><path d="M8 5.5v13a1 1 0 0 0 1.5.86l10.5-6.5a1 1 0 0 0 0-1.72L9.5 4.64A1 1 0 0 0 8 5.5z"/></svg><span data-i18n="Main.Launch">Launch</span></button>
<button class="pbtn kill" id="killButton" onclick="killGame()"><svg class="ic" viewBox="0 0 24 24" fill="currentColor"><rect x="6" y="6" width="12" height="12" rx="2"/></svg><span data-i18n="Main.Kill">Kill</span></button></div>
</div>
</div>
<div class="walker" id="walker"></div>
%%SETTINGS%%

<div class="tu nt" id="tu"><div class="tur" id="tur"></div><div class="tuc" id="tuc">
<div class="tus" id="tus"></div>
<div class="tut" id="tut"></div>
<div class="tux" id="tux"></div>
<div class="tuf"><button class="tub g" id="tuk" onclick="tuEnd()"></button><div class="tg"><button class="tub g" id="tubk" onclick="tuBack()"></button><button class="tub p" id="tun" onclick="tuNext()"></button></div></div>
</div></div>
%%OVERLAYS%%
<script>
%%BASE_JS%%
let state={},i18n={},busy=false,leaving=false;
const isPerf=()=>document.body.classList.contains("perf");
const no3d=()=>document.body.classList.contains("no3d");
const lb=document.getElementById("launchButton");
window.addEventListener("resize",()=>{if(tuOn)tuPlace()});
function applyPerf(on){
document.body.classList.toggle("perf",!!on)
}
function wpPlay(on){
document.querySelectorAll("video").forEach(v=>{if(on)v.play().catch(()=>{});else v.pause()})
}
document.addEventListener("visibilitychange",()=>wpPlay(!document.hidden&&!document.body.classList.contains("ingame")));
const GREET_FALLBACK="Good to see you, {0}";
const GREETS=[
  {id:"welcome",key:"Main.WelcomePlayer",fb:"Good to see you, {0}"},
  {id:"back",key:"Main.GreetingBack",fb:"Welcome back, {0}"},
  {id:"lockIn",key:"Main.GreetingLockIn",fb:"Lock in, {0}"},
  {id:"morning",key:"Main.GreetingMorning",fb:"Good Morning, {0}"},
  {id:"evening",key:"Main.GreetingEvening",fb:"Good Evening, {0}"},
  {id:"night",key:"Main.GreetingNight",fb:"Good Night, {0}"}
];
const byId=id=>GREETS.find(g=>g.id===id);
const timedId=(()=>{
  const h=new Date().getHours();
  if(h>=5&&h<12)return"morning";
  if(h>=18&&h<23)return"evening";
  if(h>=23||h<5)return"night";
  return null;
})();
const GREET=(()=>{
  const r=1+Math.floor(Math.random()*4);
  if(r===1)return byId("welcome");
  if(r===2)return byId("back");
  if(r===3)return byId("lockIn");
  // r===4 → saatli olan
  if(timedId)return byId(timedId);
  // 12–17 arası saatli yok → welcome/back/lockIn'den rastgele
  return[byId("welcome"),byId("back"),byId("lockIn")][Math.floor(Math.random()*3)];
})();
function renderGreeting(){if(!state.username)return;txt("greeting",(i18n[GREET.key]||GREET.fb).replace("{0}",state.username))}
%%SETTINGS_JS%%
const WK={s:8,size:.42,amp:42,end:-12};
const wk={p:{},m:null,ry:-90,x:0,y:0,sc:1,hy:0,hp:0,k:1,phase:0,stage:-1,ready:false,played:false,key:""};
function wkImg(s){return new Promise(r=>{if(!s)return r(null);const i=new Image();i.onload=()=>r(i);i.onerror=()=>r(null);i.src=s})}
/* The 3D skin is drawn into ONE canvas (it used to be 66 CSS-3D canvases, one composited layer per face: WebKitGTK
   threw those layers away while the page was hidden and repainted all of them on every return to the main page).
   Same geometry and transforms as the CSS version: perspective 1400px, faces culled like backface-visibility:hidden,
   painted back to front. */
const M3={
mul:(A,B)=>{const r=new Array(12);for(let i=0;i<3;i++){for(let j=0;j<3;j++)r[i*4+j]=A[i*4]*B[j]+A[i*4+1]*B[4+j]+A[i*4+2]*B[8+j];r[i*4+3]=A[i*4]*B[3]+A[i*4+1]*B[7]+A[i*4+2]*B[11]+A[i*4+3]}return r},
T:(x,y,z)=>[1,0,0,x,0,1,0,y,0,0,1,z],
RX:d=>{const a=d*Math.PI/180,c=Math.cos(a),s=Math.sin(a);return[1,0,0,0,0,c,-s,0,0,s,c,0]},
RY:d=>{const a=d*Math.PI/180,c=Math.cos(a),s=Math.sin(a);return[c,0,s,0,0,1,0,0,-s,0,c,0]},
ap:(M,x,y,z)=>[M[0]*x+M[1]*y+M[2]*z+M[3],M[4]*x+M[5]*y+M[6]*z+M[7],M[8]*x+M[9]*y+M[10]*z+M[11]],
of:(...l)=>l.reduce((A,B)=>M3.mul(A,B))
};
const WKV={l:-170,t:-200,w:340,h:400,persp:1400};
function wkBox(im,f,u,v,w,h,d,g,s){
const W=w+g,H=h+g,D=d+g,faces=[];
const fc=(sx,sy,fw,fh,dw,dh,m)=>{
const c=document.createElement("canvas");
c.width=fw*f;c.height=fh*f;
c.getContext("2d").drawImage(im,sx*f,sy*f,fw*f,fh*f,0,0,fw*f,fh*f);
faces.push({c,w:dw*s,h:dh*s,m})
};
fc(u+d,v+d,w,h,W,H,M3.T(0,0,D*s/2));
fc(u+2*d+w,v+d,w,h,W,H,M3.of(M3.RY(180),M3.T(0,0,D*s/2)));
fc(u,v+d,d,h,D,H,M3.of(M3.RY(-90),M3.T(0,0,W*s/2)));
fc(u+d+w,v+d,d,h,D,H,M3.of(M3.RY(90),M3.T(0,0,W*s/2)));
fc(u+d,v,w,d,W,D,M3.of(M3.RX(90),M3.T(0,0,H*s/2)));
fc(u+d+w,v,w,d,W,D,M3.of(M3.RX(-90),M3.T(0,0,H*s/2)));
return faces
}
function wkBuild(sk,cp,slim){
const s=WK.s,f=Math.max(1,Math.floor(sk.width/64)),nw=sk.height>=sk.width,a=slim?3:4;
const root=$("walker");
root.innerHTML='<i class="wks"></i>';
const cv=document.createElement("canvas");
cv.style.cssText=`position:absolute;left:${WKV.l}px;top:${WKV.t}px;width:${WKV.w}px;height:${WKV.h}px`;
root.appendChild(cv);
const P={};
const limb=(im,F,n,layers,bw,bh,bd,x,y,z,ins,flip)=>{
const boxes=[];
for(const[u,v,g]of layers){
const b=M3.T(0,(bh/2-ins)*s,0);
boxes.push({faces:wkBox(im,F,u,v,bw,bh,bd,g,s),m:flip?M3.mul(b,M3.RY(180)):b})
}
return P[n]={t:M3.T(x*s,(y+ins)*s,z*s),boxes,r:M3.T(0,0,0)}
};
limb(sk,f,"hd",[[0,0,0],[32,0,1]],8,8,8,0,-16,0,8);
limb(sk,f,"bd",nw?[[16,16,0],[16,32,.5]]:[[16,16,0]],8,12,4,0,-8,0,0);
limb(sk,f,"ra",nw?[[40,16,0],[40,32,.5]]:[[40,16,0]],a,12,4,-4-a/2,-8,0,2);
limb(sk,f,"la",nw?[[32,48,0],[48,48,.5]]:[[40,16,0]],a,12,4,4+a/2,-8,0,2);
limb(sk,f,"rl",nw?[[0,16,0],[0,32,.5]]:[[0,16,0]],4,12,4,-2,4,0,0);
limb(sk,f,"ll",nw?[[16,48,0],[0,48,.5]]:[[0,16,0]],4,12,4,2,4,0,0);
if(cp&&cp.width>=64)limb(cp,Math.floor(cp.width/64),"cape",[[0,0,0]],10,16,1,0,-8,-3,0,true);
wk.p=P;wk.m=cv;wk.ready=true
}
const WK_LX=document.documentElement.getAttribute("data-os")==="linux";
function wkDraw(){
const cv=wk.m,P=wk.p;
if(!cv)return;
// drawn at 3x and scaled down by the browser: smooth edges and even texels, like the GPU-drawn CSS faces were.
// WebKitGTK (Linux) paints this canvas on the CPU: there it is drawn at screen resolution (up to ~16x fewer pixels)
const base=Math.max(.5,wk.sc*(window.devicePixelRatio||1)),R=base*(WK_LX?1:Math.max(1,Math.min(3,2400/(WKV.h*base)))),cw=Math.round(WKV.w*R),ch=Math.round(WKV.h*R);
if(cv.width!==cw||cv.height!==ch){cv.width=cw;cv.height=ch}
const g=cv.getContext("2d");
g.setTransform(1,0,0,1,0,0);
g.clearRect(0,0,cw,ch);
g.imageSmoothingEnabled=false;
const root=M3.RY(wk.ry),list=[],d=WKV.persp;
const pr=(q)=>{const k=d/(d-q[2]);return[(q[0]*k-WKV.l)*R,(q[1]*k-WKV.t)*R]};
for(const n in P){
const L=P[n],lm=M3.of(root,L.t,L.r);
for(const b of L.boxes){
const bm=M3.mul(lm,b.m);
for(const fc of b.faces){
const m=M3.mul(bm,fc.m),hw=fc.w/2,hh=fc.h/2;
const a=M3.ap(m,-hw,-hh,0),b2=M3.ap(m,hw,-hh,0),c=M3.ap(m,hw,hh,0),e=M3.ap(m,-hw,hh,0);
const A=pr(a),B=pr(b2),C=pr(c),E=pr(e);
if((B[0]-A[0])*(C[1]-A[1])-(B[1]-A[1])*(C[0]-A[0])<=0)continue;
list.push({z:a[2]+b2[2]+c[2]+e[2],fc,A,B,C,E})
}
}
}
list.sort((x,y)=>x.z-y.z);
for(const it of list){
const{fc,A,B,C,E}=it,tw=fc.c.width,th=fc.c.height;
// Under perspective a face is not a parallelogram, so one affine draw leaves its 4th corner off and opens gaps
// against the neighbouring face. Two triangles are exact at all their corners: shared edges meet.
// Every corner also moves out by .75 canvas px so anti-aliased edges that meet leave no hairline.
const gr=.75,Q=[A,B,C,E].map((p,k,q)=>{const n1=q[(k+3)%4],n2=q[(k+1)%4];
const d1x=p[0]-n1[0],d1y=p[1]-n1[1],d2x=p[0]-n2[0],d2y=p[1]-n2[1],l1=Math.hypot(d1x,d1y)||1,l2=Math.hypot(d2x,d2y)||1;
return[p[0]+(d1x/l1+d2x/l2)*gr,p[1]+(d1y/l1+d2y/l2)*gr]});
const[a0,b0,c0,e0]=Q;
wkTri(g,fc.c,a0,b0,c0,(b0[0]-a0[0])/tw,(b0[1]-a0[1])/tw,(c0[0]-b0[0])/th,(c0[1]-b0[1])/th);
wkTri(g,fc.c,a0,c0,e0,(c0[0]-e0[0])/tw,(c0[1]-e0[1])/tw,(e0[0]-a0[0])/th,(e0[1]-a0[1])/th)
}
g.setTransform(1,0,0,1,0,0)
}
/* One triangle of a face: clip to it (grown by 1px around its centre so the two halves overlap on the diagonal)
   and draw the face texture with the affine map whose origin is the face's first corner. */
function wkTri(g,img,p0,p1,p2,ua,ub,va,vb){
const cx=(p0[0]+p1[0]+p2[0])/3,cy=(p0[1]+p1[1]+p2[1])/3;
const o=p=>{const dx=p[0]-cx,dy=p[1]-cy,l=Math.hypot(dx,dy)||1;return[p[0]+dx/l,p[1]+dy/l]};
const q0=o(p0),q1=o(p1),q2=o(p2);
g.save();
g.setTransform(1,0,0,1,0,0);
g.beginPath();g.moveTo(q0[0],q0[1]);g.lineTo(q1[0],q1[1]);g.lineTo(q2[0],q2[1]);g.closePath();g.clip();
g.setTransform(ua,ub,va,vb,p0[0],p0[1]);
g.drawImage(img,0,0);
g.restore()
}
function wkTarget(){
// the skin stands in the player card, above the name
const pc=$("pc").getBoundingClientRect(),inf=document.querySelector(".pci").getBoundingClientRect();
const h=Math.min(Math.max((inf.top-pc.top-36)*.9,140),340);
const sc=h/(32*WK.s);
return{x:pc.left+pc.width/2,y:inf.top-18-16*WK.s*sc,sc}
}
function wkPose(){
const P=wk.p,a=Math.sin(wk.phase)*WK.amp*wk.k;
const set=(n,d)=>{if(P[n])P[n].r=M3.RX(d)};
set("ra",a);set("la",-a);set("rl",-a);set("ll",a);
set("cape",-(6+10*wk.k+Math.abs(Math.sin(wk.phase))*4*wk.k));
if(P.hd)P.hd.r=M3.mul(M3.RY(wk.hy),M3.RX(wk.hp));
$("walker").style.transform=`translate(${wk.x}px,${wk.y}px) scale(${wk.sc})`;
wkDraw()
}
function wkSettle(keep){
const t=wkTarget();
wk.x=t.x;wk.y=t.y;wk.sc=t.sc;
if(!keep){wk.ry=WK.end;wk.hy=0;wk.hp=0}
wk.k=0;wk.stage=4;
wkPose();
$("walker").classList.add("on")
}
function wkPlay(){
if(!wk.ready||wk.played)return;
if(document.body.classList.contains("leaving"))return setTimeout(wkPlay,120);
if(lb.offsetParent===null)return;
wk.played=true;
const w=$("walker");
w.classList.remove("on");
const t=wkTarget();
wk.x=t.x;wk.y=t.y;wk.sc=t.sc;wk.ry=WK.end;wk.hy=0;wk.hp=0;wk.k=0;wk.stage=4;
wkPose();
void w.offsetWidth;
requestAnimationFrame(()=>w.classList.add("on"))
}
function wkSlim(im){
try{
if(im.height<im.width)return false;
const f=Math.max(1,Math.floor(im.width/64)),c=document.createElement("canvas");
c.width=im.width;c.height=im.height;
const g=c.getContext("2d");g.drawImage(im,0,0);
return g.getImageData(54*f,20*f,1,1).data[3]===0
}catch{return false}
}
async function setWalker(d){
if(!d||!d.skin){
wk.ready=false;wk.played=false;wk.stage=-1;wk.key="";
$("walker").classList.remove("on");
return
}
if(wk.stage>=0&&wk.stage<4)return;
const key=d.skin+"|"+(d.cape||"")+"|"+d.variant;
if(key===wk.key&&wk.ready)return;
if(no3d()){
const[psk,pcp]=await Promise.all([wkImg(d.skin),wkImg(d.cape)]);
if(!psk)return;
wk.key=key;
wkBuild(psk,pcp,d.variant==="auto"?wkSlim(psk):d.variant==="slim");
wk.played=true;
return wkSettle()
}
const[sk,cp]=await Promise.all([wkImg(d.skin),wkImg(d.cape)]);
if(!sk)return;
wk.key=key;
wkBuild(sk,cp,d.variant==="auto"?wkSlim(sk):d.variant==="slim");
if(wk.played)wkSettle();
else setTimeout(wkPlay,150)
}
const fl={x:0,y:0,raf:0};
const flc=v=>Math.max(-1,Math.min(1,v));
// the head and body ease towards the mouse; time-based so a capped frame rate turns just as fast
// (k=.16 per frame at 60 fps before). On Linux every redraw is CPU work: at most ~30 per second
let flT=0;
function wkFollowTick(t){
fl.raf=0;
if(wk.stage!==4||!wk.ready||document.hidden||no3d()){flT=0;return}
if(WK_LX&&flT&&t-flT<32){fl.raf=requestAnimationFrame(wkFollowTick);return}
const dt=flT?Math.min(.1,(t-flT)/1000):1/60;flT=t;
const hy=wk.y-12*WK.s*wk.sc;
const nx=flc((fl.x-wk.x)/(innerWidth*.45)),ny=flc((fl.y-hy)/(innerHeight*.45));
const ty=nx*22,th=nx*26,tp=-ny*24,k=1-Math.exp(-dt*10.46);
wk.ry+=(ty-wk.ry)*k;
wk.hy+=(th-wk.hy)*k;
wk.hp+=(tp-wk.hp)*k;
wkPose();
if(Math.abs(ty-wk.ry)>.05||Math.abs(th-wk.hy)>.05||Math.abs(tp-wk.hp)>.05)fl.raf=requestAnimationFrame(wkFollowTick);else flT=0
}
window.addEventListener("mousemove",e=>{
if(wk.stage!==4||!wk.ready||no3d())return;
fl.x=e.clientX;fl.y=e.clientY;
if(!fl.raf)fl.raf=requestAnimationFrame(wkFollowTick)
});
window.addEventListener("resize",()=>{if(wk.stage===4)wkSettle(true)});
window.onUiFx=()=>{if(wk.ready&&wk.stage===4&&!no3d())wkSettle(true)};
let stallAt=0;
try{new PerformanceObserver(l=>l.getEntries().forEach(e=>{
if(e.duration<250||Date.now()-stallAt<5000)return;
stallAt=Date.now();
const dr=$("dr").classList.contains("open"),tab=(document.querySelector("#tb button.on")||{}).dataset;
send("ui_stall",{ms:Math.round(e.duration),where:dr?"settings/"+(tab&&tab.t||"?"):document.body.classList.contains("ingame")?"main/ingame":"main"})
})).observe({type:"longtask"})}catch(e){}
let qjD={max:5,items:[]};
function setQuick(d){qjD=d&&Array.isArray(d.items)?{max:d.max||5,items:d.items}:{max:5,items:[]};qjRender()}
function qjRender(){
const l=$("qjl");
l.textContent="";
qjD.items.forEach(it=>{
const b=document.createElement("button");
b.className="qr";b.disabled=busy;
b.onclick=()=>qjJoin(it.ip);
let ic;
if(it.icon){ic=document.createElement("img");ic.alt="";ic.src=it.icon}
else{ic=document.createElement("span");ic.className="ql";ic.textContent=(it.ip.replace(/^(play|mc|www|join)\./,"")[0]||"?").toUpperCase()}
const n=document.createElement("span"),nb=document.createElement("b"),ns=document.createElement("span");
n.className="qn";nb.textContent=it.ip;if(it.online)ns.className="on";
ns.textContent=it.online==null?tuT("Main.QuickJoinPinging","Checking..."):it.online?(it.maxPlayers>0?tuT("Main.QuickJoinPlayers","{0}/{1} online"):tuT("Main.QuickJoinPlayers","{0}/{1} online").replace("/{1}","")).replace("{0}",it.players).replace("{1}",it.maxPlayers):tuT("Main.QuickJoinOffline","Offline");
if(it.motd)b.title=it.motd;
n.append(nb,ns);
const x=document.createElement("span");
x.className="qx";x.textContent="×";x.setAttribute("role","button");
x.onclick=e=>{e.stopPropagation();send("qj_remove",{ip:it.ip})};
b.append(ic,n,x);
l.appendChild(b)
});
if(!qjD.items.length){const e=document.createElement("div");e.className="qe";e.textContent=tuT("Main.QuickJoinEmpty","Pin servers you play often with +. One click launches straight into them.");l.appendChild(e)}
$("qjAddW").style.display=qjD.items.length>=qjD.max?"none":"";
$("qjAdd").title=tuT("Main.QuickJoinAdd","Add a server to Quick Join");
if(wk.stage===4)wkSettle(true)
}
function qjJoin(ip){
if(busy||document.body.classList.contains("ingame"))return;
qjClose();
send("qj_join",{ip})
}
function qjOpen(e){
e.stopPropagation();
ddClose();
const q=$("qa");
if(q.classList.contains("show")){qjClose();return}
q.classList.add("show");
setTimeout(()=>$("qaIn").focus(),60)
}
function qjClose(){const q=$("qa");if(!q.classList.contains("show"))return;q.classList.remove("show");$("qaIn").value="";$("qaIn").blur()}
function qjSubmit(){const v=$("qaIn").value.trim();if(!v)return;send("qj_add",{ip:v});qjClose()}
$("qaIn").addEventListener("keydown",e=>{if(e.key==="Enter"){e.preventDefault();e.stopPropagation();qjSubmit()}else if(e.key==="Escape"){e.stopPropagation();qjClose()}});
document.addEventListener("click",qjClose);
const TU=[
["Tutorial.Launch",".lk",4,"Launch","Starts the game. While it's running this turns into Kill, which force-closes it. Press Enter as a shortcut."],
["Tutorial.S1","#cw",4,"Version Type","Choose Nelian or Vanilla here. Every change is saved instantly."],
["Tutorial.S2","#vs",4,"Version","The version that starts when you press Launch.","vs"],
["Tutorial.QuickJoin","#qjc",12,"Quick Join","Pin your favorite servers here with +. Click a server to launch straight into it.",""],
["Tutorial.Memory","#cMem",4,"Memory","How much RAM the game gets. Click to change it in Settings."],
["Tutorial.Server","#cSrv",4,"Server","The server you play on. Click to change it in Settings."]
];
let tuI=0,tuOn=false;
const tuT=(k,f)=>{const v=i18n[k];return v&&v!==k?v:f};
function showTutorial(){
if(tuOn||busy)return;
tuOn=true;tuI=0;
setTimeout(()=>{
if(!tuOn)return;
$("tu").classList.add("nt","show");
tuGo()
},1200)
}
function tuGo(){
const s=TU[tuI],last=tuI===TU.length-1,h=s[5];
if(h==="vs")$("vs").classList.add("show");else syncFields();
$("tus").textContent=(tuI+1)+" / "+TU.length;
$("tut").textContent=tuT(s[0]+"Title",s[3]);
$("tux").textContent=tuT(s[0]+"Text",s[4]);
$("tun").textContent=last?tuT("Tutorial.Done","Got it"):tuT("Tutorial.Next","Next");
$("tuk").textContent=tuT("Tutorial.Skip","Skip");
$("tubk").textContent=tuT("Tutorial.Back","Back");
$("tubk").style.display=tuI?"":"none";
$("tuk").style.visibility=last?"hidden":"visible";
$("tuc").classList.remove("vis");
setTimeout(tuPlace,h==="vs"?650:60)
}
function tuPlace(){
if(!tuOn)return;
const s=TU[tuI],el=document.querySelector(s[1]);
if(!el)return;
const r=el.getBoundingClientRect(),p=6,ring=$("tur"),card=$("tuc");
ring.style.left=(r.left-p)+"px";
ring.style.top=(r.top-p)+"px";
ring.style.width=(r.width+p*2)+"px";
ring.style.height=(r.height+p*2)+"px";
ring.style.borderRadius=(s[2]+p)+"px";
const w=card.offsetWidth,h=card.offsetHeight;
let top=r.bottom+p+14;
if(top+h>innerHeight-16)top=r.top-p-14-h;
card.style.left=Math.min(Math.max(r.left,16),innerWidth-w-16)+"px";
card.style.top=Math.max(16,top)+"px";
const root=$("tu");
if(root.classList.contains("nt")){void card.offsetWidth;root.classList.remove("nt")}
card.classList.add("vis")
}
function tuNext(){
if(tuI<TU.length-1){tuI++;tuGo()}
else tuEnd()
}
function tuBack(){
if(tuI>0){tuI--;tuGo()}
}
function tuEnd(){
if(!tuOn)return;
tuOn=false;
$("tu").classList.remove("show");
$("tuc").classList.remove("vis");
syncFields();
send("tutorial_done")
}
function keys(){
const k=new Set([
"Main.SettingsSaved",
"AccountManager.OfflineMode",
"AccountManager.MicrosoftAccount",
"AccountManager.OfflineAccount",
"Main.Guest",
"Main.Default",
"Main.PreparingFiles",
"Main.Launching",
"Common.Error",
"Main.BehaviorKeepOpen",
"Main.BehaviorMinimize",
"Main.BehaviorClose",
"Main.ThemeDefault",
"Main.ThemeOled",
"Main.ThemeGraphite",
"Main.DockHover",
"Main.DockOpen",
"Main.DockClosed",
"Tutorial.Skip",
"Tutorial.Back",
"Tutorial.Next",
"Tutorial.Done",
"Main.QuickJoinPinging",
"Main.QuickJoinPlayers",
"Main.QuickJoinOffline",
"Main.QuickJoinEmpty",
"Main.NoChangelog",
...TU.flatMap(s=>[s[0]+"Title",s[0]+"Text"]),
...Object.values(WPK).map(v=>v[0]),
...GREETS.map(g=>g.key)
]);
document.querySelectorAll("[data-i18n]").forEach(e=>k.add(e.dataset.i18n));
return[...k]
}
function setState(d){
  state=d&&typeof d==="object"?d:{};
  txt("version",state.version||"Nelian Client 1.8.9");
  txt("memory",state.memory?state.memory+" MB":"-");
  txt("server",state.server||i18n["Main.Default"]||"Default");
  txt("versionType",state.versionType==="Vanilla"?"VANILLA":"NELIAN CLIENT");
  try{parent.__nel.nav.account({name:state.username||"",avatar:state.avatar||""})}catch(e){}
  txt("pcn",state.username||i18n["Main.Guest"]||"Guest");
  txt("pct",state.accountType==="microsoft"?(i18n["AccountManager.MicrosoftAccount"]||"Microsoft account"):(i18n["AccountManager.OfflineAccount"]||"Offline account"));
  renderGreeting()
}
function applyLanguage(d){
i18n=(d&&d.strings)||{};
document.querySelectorAll("[data-i18n]").forEach(e=>{const v=i18n[e.dataset.i18n];if(v)e.textContent=v});
document.querySelectorAll(".dd").forEach(ddDraw);
qjRender();
moveInd();
if(state)setState(state);
renderGreeting()
}
function setInfo(d){
if(!d)return;
renderNews(d);
const box=$("changelog");
if(box&&d.entries&&d.entries.length){
box.textContent="";box.classList.add("clg");
const el=(t,c,x)=>{const e=document.createElement(t);if(c)e.className=c;if(x!=null)e.textContent=x;return e};
d.entries.forEach(en=>{
const w=el("div","cle"),h=el("div","clh");
h.append(el("span","clv","v"+en.version));
if(en.date)h.append(el("span","cld",en.date));
w.append(h);
(en.sections||[]).forEach(sc=>{
if(sc.title)w.append(el("div","cls",sc.title));
const ul=el("ul");
(sc.items||[]).forEach(it=>{const li=el("li");if(it.title){li.append(el("b",null,it.title));if(it.text)li.append(document.createTextNode(" "+it.text))}else li.textContent=it.text;ul.append(li)});
w.append(ul)});
box.append(w)})
}else{
if(box)box.classList.remove("clg");
txt("changelog",(d.changelog||"")
.replace(/\r\n?/g,"\n")
.replace(/^[ \t]*#+[ \t]*/gm,"")
.replace(/^[ \t]*[-*][ \t]+/gm,"• ")
.replace(/\*\*|__|`/g,""))}
txt("launcherVersion",d.version||"-")
}
// What's new: Client (the selected Nelian version's client) or Launcher, a few lines of the newest entry
let newsD=null,newsTab=(()=>{try{return localStorage.getItem("newsTab")||"client"}catch(e){return"client"}})();
function newsSeg(){
const g=$("nws");g.querySelectorAll("button").forEach(b=>b.classList.toggle("on",b.dataset.k===newsTab));
const on=g.querySelector("button.on"),i=g.querySelector("i");
if(on&&on.offsetWidth){i.style.width=on.offsetWidth+"px";i.style.transform="translateX("+on.offsetLeft+"px)"}
}
$("nws").addEventListener("click",e=>{const b=e.target.closest("button");if(!b||b.dataset.k===newsTab)return;newsTab=b.dataset.k;try{localStorage.setItem("newsTab",newsTab)}catch(x){}if(newsD)renderNews(newsD)});
// the client tab follows the Nelian version picked in the command bar
document.addEventListener("click",e=>{if(e.target.closest&&e.target.closest("#sNelianVersion,#sVersionType"))setTimeout(()=>{if(newsD&&newsTab==="client")renderNews(newsD)},0)},true);
function renderNews(d){
newsD=d;
const v121=ddGet("sNelianVersion")==="1.21",c=d.client||{};
const list=newsTab==="launcher"?(d.entries||[]):((v121?c.v121:c.v189)||[]),e=list[0],box=$("nw"),ul=$("nwl");
box.classList.remove("hid");newsSeg();
$("nwa").style.display=newsTab==="launcher"?"":"none";
ul.textContent="";
if(!e){$("nwv").textContent="";const n=document.createElement("li");n.className="nwe";n.textContent=i18n["Main.NoChangelog"]||"No release notes yet.";ul.appendChild(n);return}
$("nwv").textContent=(newsTab==="client"?(v121?"Nelian 1.21.11":"Nelian 1.8.9")+" · ":"")+"v"+e.version+(e.date?" · "+e.date:"");
let n=0;
(e.sections||[]).forEach(sc=>(sc.items||[]).forEach(it=>{if(n>=3)return;n++;const li=document.createElement("li");if(it.title){const b=document.createElement("b");b.textContent=it.title;li.append(b,document.createTextNode(it.text?" "+it.text:""))}else li.textContent=it.text||"";ul.appendChild(li)}));
if(wk.stage===4)wkSettle(true)
}
function setStatus(m,err){const e=$("status");e.textContent=m||"";e.classList.toggle("show",!!m);e.classList.toggle("err",!!err)}
function setButtonsEnabled(on){
busy=!on;
document.querySelectorAll("#cbar button,.qj button").forEach(b=>b.disabled=!on);
$("vs").classList.toggle("off",!on);
$("cw").classList.toggle("off",!on);
try{parent.__nel.nav.busy(!on)}catch(e){}
}
let lerr=false;
function launchCard(st,m,pct,t){
if(st==="hide"){dlRender({id:"launch", state:"hide"});return}
if(st==="err"){dlRender({id:"launch",state:"hide"});dlRender({id:"launcherr",title:i18n["Common.Error"]||"Error",label:m||"",state:"err",pct:0});lerr=false;return}
dlInfo("launch", i18n["Main.Launching"] || "Launching", m || "Preparing...");
}
function setLaunching(v,m){
setButtonsEnabled(!v);
if(v){lerr=false;closeSettings();launchCard("run",m)}
else if(!lerr)launchCard("hide")
}
function updateStatus(m,err,pct){
if(err){lerr=true;launchCard("err",m);return}
if(busy)launchCard("run",m,pct);else setStatus(m)
}
function launch(){if(!busy&&!document.body.classList.contains("ingame"))send("launch")}
function setGame(on){
document.body.classList.toggle("ingame",on);
wpPlay(!on);
// once the game is up only launching again stays locked (body.ingame: Kill instead of Launch, Quick Join greyed);
// settings, accounts, versions and pages are free. The launcher unlocks fully when the game exits.
if(on){launchCard("hide");setStatus("");setButtonsEnabled(true)}
}
function killGame(){$("killButton").disabled=true;send("kill")}
// GPU acceleration changed: the restart question is the shell dialog
function showRestartPrompt(){send("restart_prompt")}
function leave(action,force){
if((busy&&!force)||leaving)return;
leaving=true;
document.body.classList.add("leaving");
send(action);
setTimeout(()=>document.body.classList.add("snap"),1100)
}
function navAway(){if($("dr").classList.contains("open"))saveSettings()}
function openModrinth(){leave("open_modrinth")}
function openSkins(){leave("open_skins",true)}
function openAccounts(){leave("open_accounts")}
function reset(){
const b=document.body;
b.classList.add("snap");
b.classList.remove("leaving");
void b.offsetWidth;
b.classList.remove("snap");
leaving=false
}
let released=false,relTimer=0;
function release(d){
if(released)return;
released=true;
clearTimeout(relTimer);
setTimeout(()=>requestAnimationFrame(()=>{
document.body.classList.remove("snap","leaving","tomr");
leaving=false
}),d??0)
}
function enter(d){
if(!released){release(d);return}
const b=document.body;
b.classList.add("snap","leaving");
void b.offsetWidth;
setTimeout(()=>requestAnimationFrame(()=>{
b.classList.remove("snap","leaving","tomr");
leaving=false
}),d??0)
}
window.nelian={setJava:d=>window.setJava&&setJava(d),setWalker,setState,applyLanguage,setSettings,setVersions,setInfo,settingsSaved,setStatus,showLoading:(t,m)=>launchCard("run",m,-1,t),hideLoading:()=>launchCard("hide"),showError:m=>showToast(m||"Unknown error",false),setLaunching,setButtonsEnabled,updateStatus,setGame,showTutorial,enter,reset,applyPerf,wpPlay,setQuick};
document.addEventListener("keydown",e=>{
if(e.key!=="Escape")return;
if(tuOn){tuEnd();return}
if($("qa").classList.contains("show"))qjClose();
else if($("dr").classList.contains("open"))saveSettings()
});
document.addEventListener("keydown",e=>{
if(e.ctrlKey||e.altKey||e.metaKey||e.repeat)return;
const a=document.activeElement,t=a&&a.tagName;
if(t==="INPUT"||t==="TEXTAREA"||t==="SELECT"||(a&&a.isContentEditable))return;
if(tuOn){
if(t==="BUTTON"&&e.key==="Enter")return;
if(e.key==="ArrowRight"||e.key==="Enter"){e.preventDefault();tuNext()}
else if(e.key==="ArrowLeft")tuBack();
return
}
if(a&&a.matches("[role=button]")&&(e.key==="Enter"||e.key===" ")){e.preventDefault();a.click();return}
if(leaving||t==="BUTTON"||$("dr").classList.contains("open"))return;
const k=e.key.toLowerCase();
if(e.key==="Enter"){if(!document.body.classList.contains("ingame"))launch()}
else if(k==="l")send("open_logger");
else if(k==="s")openSettings();
else if(k==="m")openModrinth();
else if(k==="k")openSkins();
else if(k==="a")openAccounts();
else if(e.key==="F1"||e.key==="?"){e.preventDefault();showTutorial()}
});
window.addEventListener("load",()=>{
settingsInit();
send("get_state",{keys:keys()});
relTimer=setTimeout(()=>release(0),350)
});
</script>
</body>
</html>
""";
    }
}
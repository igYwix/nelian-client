namespace Nelian.Services.UI.HTML
{
    internal static class ModrinthIndex
    {
        public static readonly string Html = Template
            .Replace("%%BASE_CSS%%", UiBase.Css)
            .Replace("%%OVERLAYS%%", UiBase.Overlays)
            .Replace("%%BASE_JS%%", UiBase.Js);

        private const string Template = """
<!DOCTYPE html>
<html lang="tr">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Modrinth</title>
<style>
%%BASE_CSS%%
:root{--ez:cubic-bezier(.16,1,.3,1);--ac:#b66cff}
html,body{height:100%;overflow:hidden}
button,input,select{font:inherit;color:inherit}
button{background:none;border:0;cursor:pointer}
@keyframes mup{from{opacity:0;transform:translateY(14px)}}
@keyframes msh{to{background-position:-200% 0}}
@keyframes menter{from{transform:translateY(14px)}}
.mp{position:fixed;inset:0;display:flex;flex-direction:column;padding:24px 36px 0;transition:opacity .3s var(--ez)}
.mp.out{opacity:0}
.mp.noanim{transition:none}
.mp.enter{animation:menter .5s var(--ez)}
.mh{display:flex;align-items:center;gap:10px;flex:none;animation:mup .7s var(--ez) backwards}
.mb{width:42px;height:42px;flex:none;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#aaa;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07);transition:transform .3s var(--ez),color .25s,background .25s}
.mb:hover{transform:translateX(-3px);color:#fff;background:rgba(255,255,255,.09)}
.mb:active{transform:scale(.92)}
.mi{width:18px;height:18px;flex:none}
.mt{margin:0 8px 0 4px;font-size:24px;font-weight:650;letter-spacing:-.8px}
.sb{position:relative;flex:1;min-width:140px;max-width:420px;margin-left:auto}
.sb .mi{position:absolute;left:14px;top:50%;margin-top:-9px;color:#777;pointer-events:none;transition:color .25s}
.sb:focus-within .mi{color:var(--ac)}
.sb input{width:100%;height:42px;padding:0 16px 0 40px;border-radius:21px;outline:0;font-size:12px;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07);transition:border-color .25s,background .25s}
.sb input::placeholder{color:#686868}
.sb input:focus{background:rgba(255,255,255,.07);border-color:color-mix(in srgb,var(--ac) 55%,transparent)}
.dd{position:relative;height:42px;min-width:120px;max-width:190px;padding:0 32px 0 15px;display:flex;align-items:center;border-radius:21px;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07);font-size:11px;font-weight:600;color:#ddd;cursor:pointer;user-select:none;transition:border-color .25s,background-color .25s}
.dd:hover{border-color:rgba(255,255,255,.14);background-color:rgba(255,255,255,.08)}
.dd.open{border-color:color-mix(in srgb,var(--ac) 55%,transparent)}
.dd .dv{white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.dc{position:absolute;right:15px;top:50%;width:6px;height:6px;margin-top:-6px;border-right:1.5px solid #999;border-bottom:1.5px solid #999;transform:rotate(45deg);transition:transform .35s var(--ez),margin .35s var(--ez)}
.dd.open .dc{transform:rotate(225deg);margin-top:-1px}
.dl{position:absolute;left:0;right:0;top:calc(100% + 6px);z-index:30;max-height:190px;overflow-y:auto;padding:4px;border-radius:16px;background:rgba(26,26,38,.98);border:1px solid rgba(255,255,255,.14);box-shadow:0 18px 40px rgba(0,0,0,.5);opacity:0;pointer-events:none;transform:translateY(-6px) scale(.97);transform-origin:top;transition:opacity .2s,transform .35s var(--ez)}
.dd.open .dl{opacity:1;pointer-events:auto;transform:none}
.di{padding:8px 12px;border-radius:12px;color:#ddd;transition:background .15s;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.di:hover{background:rgba(255,255,255,.07)}
.di.on{background:color-mix(in srgb,var(--ac) 30%,transparent);color:#fff}
.tr{position:relative;flex:none;display:flex;align-items:center;justify-content:space-between;gap:12px;margin-top:14px;border-bottom:1px solid rgba(255,255,255,.06);animation:mup .7s var(--ez) .08s backwards}
.tabs{position:relative;display:flex;gap:4px}
.tab{padding:11px 15px;font-size:12px;font-weight:650;color:#777;transition:color .25s}
.tab:hover{color:#bbb}
.tab.on{color:#fff}
.ind{position:absolute;left:0;bottom:-1px;height:2px;width:0;border-radius:2px;background:var(--ac);box-shadow:0 0 12px var(--ac);transition:left .35s var(--ez),width .35s var(--ez),background .3s}
.lp{display:flex;align-items:center;gap:6px;margin-bottom:6px;transition:opacity .3s,transform .4s var(--ez)}
.lp.hide{opacity:0;pointer-events:none;transform:translateX(10px)}
.lt{margin-right:4px;color:#686868;font-size:8px;text-transform:uppercase;letter-spacing:1px}
.ch{height:28px;padding:0 13px;border-radius:14px;font-size:10px;font-weight:650;color:#999;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.06);transition:transform .25s var(--ez),color .2s,background .2s,border-color .2s}
.ch:hover{color:#fff;transform:translateY(-1px)}
.ch.on{color:#fff;background:color-mix(in srgb,var(--ac) 22%,transparent);border-color:color-mix(in srgb,var(--ac) 45%,transparent)}
.rs{flex:1;min-height:0;overflow-y:auto;overflow-x:hidden;display:flex;flex-direction:column;gap:10px;padding:14px 8px 14px 0}
.rs::-webkit-scrollbar{width:6px}
.rs::-webkit-scrollbar-thumb{background:rgba(255,255,255,.1);border-radius:3px}
.rs::-webkit-scrollbar-thumb:hover{background:rgba(255,255,255,.2)}
.cd{flex:none;height:90px;display:flex;align-items:center;gap:14px;padding:0 16px 0 14px;border-radius:18px;background:rgba(255,255,255,.035);border:1px solid rgba(255,255,255,.06);backdrop-filter:blur(calc(16px*var(--bk,1)));animation:mup .55s var(--ez) backwards;animation-delay:var(--d,0ms);transition:transform .3s var(--ez),background .25s,border-color .25s}
.cd:hover{transform:translateY(-3px);background:rgba(255,255,255,.06);border-color:rgba(255,255,255,.1)}
.ico{width:52px;height:52px;flex:none;display:flex;align-items:center;justify-content:center;overflow:hidden;border-radius:13px;font-size:20px;font-weight:700;color:var(--c);background:color-mix(in srgb,var(--c) 14%,rgba(255,255,255,.03))}
.ico img{width:100%;height:100%;object-fit:cover}
.ci{min-width:0;flex:1}
.cn{font-size:13px;font-weight:650;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.cs2{margin-top:4px;color:#777;font-size:10.5px;line-height:1.45;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.cm{margin-top:5px;color:#686868;font-size:9.5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.ib2{position:relative;flex:none;min-width:92px;height:34px;padding:0 16px;overflow:hidden;border-radius:17px;font-size:11px;font-weight:650;color:var(--c);background:color-mix(in srgb,var(--c) 14%,transparent);border:1px solid color-mix(in srgb,var(--c) 28%,transparent);transition:transform .25s var(--ez),background .25s,color .3s,border-color .3s}
.ib2::before{content:'';position:absolute;inset:0;width:var(--p,0%);background:color-mix(in srgb,var(--c) 35%,transparent);transition:width .25s linear}
.ib2 span{position:relative}
.ib2:hover{background:color-mix(in srgb,var(--c) 24%,transparent)}
.ib2:active{transform:scale(.95)}
.ib2.busy{pointer-events:none}
.ib2.upd{--c:#ff8200;pointer-events:auto}
.ib2.upd::before{width:0}
.ib2.done{--c:#55c878;pointer-events:none}
.ib2.done::before{width:100%;background:color-mix(in srgb,#55c878 18%,transparent)}
.sk .ico,.sk .l{background:linear-gradient(90deg,rgba(255,255,255,.04),rgba(255,255,255,.1),rgba(255,255,255,.04));background-size:200% 100%;animation:msh 1.3s linear infinite}
.sk .l{height:10px;border-radius:5px;margin-top:8px}
.sk:hover{transform:none}
.em{margin:auto;color:#777;font-size:12px;text-align:center;animation:mup .6s var(--ez) backwards}
.pg{flex:none;height:62px;display:flex;align-items:center;justify-content:center;gap:22px;border-top:1px solid rgba(255,255,255,.06)}
.pg.hide{display:none}
.pb{height:34px;padding:0 20px;border-radius:17px;font-size:11px;font-weight:650;color:#aaa;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07);transition:transform .25s var(--ez),color .2s,background .2s,opacity .2s}
.pb:hover{color:#fff;background:rgba(255,255,255,.09);transform:translateY(-2px)}
.pb:active{transform:scale(.95)}
.pb:disabled{opacity:.35;pointer-events:none}
.pi2{min-width:90px;text-align:center;color:#777;font-size:11px}
@media(max-width:800px){.mt{display:none}.lt{display:none}}
body.opaque .cd,body.opaque .cd:hover{background:rgba(var(--sf2r),var(--sa,.97))}
body.perf .cd{animation:none}
body.perf .cd:hover{transform:none}
body.perf .sk .ico,body.perf .sk .l{animation:none;background:rgba(255,255,255,.07)}
body.opaque .sb input,body.opaque .dd,body.opaque .ch,body.opaque .tab{background-color:rgba(var(--sf2r),var(--sa,.97))}
body.opaque .mb{background-color:rgba(var(--sf2r),max(var(--sa,.97),.85))}
body.perf .mh,body.perf .tr,body.perf .em{animation:none}
</style>
</head>
<body>
<div class="mp" id="mp">
<div class="mh">
<div style="width:42px;height:42px;flex:none"></div>
<div class="mt">Modrinth</div>
<div class="sb"><svg class="mi" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/></svg><input id="q" type="text" autocomplete="off" spellcheck="false" data-i18n-ph="Modrinth.SearchPlaceholder" placeholder="Search..."></div>
<div class="dd" id="ver"></div>
<div class="dd" id="inst"></div>
</div>
<div class="tr">
<div class="tabs" id="tabs">
<button class="tab on" data-t="mod" data-i18n="Modrinth.TabMods">Mods</button>
<button class="tab" data-t="modpack" data-i18n="Modrinth.TabModpacks">Modpacks</button>
<button class="tab" data-t="resourcepack" data-i18n="Modrinth.TabResourcepacks">Resource Packs</button>
<button class="tab" data-t="shader" data-i18n="Modrinth.TabShaders">Shaders</button>
<div class="ind" id="ind"></div>
</div>
<div class="lp" id="lp">
<span class="lt" data-i18n="Modrinth.Loader">Loader</span>
<button class="ch on" data-l="" data-i18n="Modrinth.All">All</button>
<button class="ch" data-l="fabric" data-i18n="Modrinth.Fabric">Fabric</button>
<button class="ch" data-l="forge" data-i18n="Modrinth.Forge">Forge</button>
<button class="ch" data-l="neoforge">NeoForge</button>
<button class="ch" data-l="quilt" data-i18n="Modrinth.Quilt">Quilt</button>
</div>
</div>
<div class="rs" id="rs"></div>
<div class="pg hide" id="pg">
<button class="pb" id="prev" data-i18n="Modrinth.PrevPage">Previous</button>
<div class="pi2" id="pinfo"></div>
<button class="pb" id="next" data-i18n="Modrinth.NextPage">Next</button>
</div>
</div>
%%OVERLAYS%%
<script>
%%BASE_JS%%
const PAGE=20;
const TY={mod:"#b66cff",modpack:"#ff8200",resourcepack:"#e6a03c",shader:"#e65ab4"};
const el=id=>document.getElementById(id);
const post=(a,p)=>window.chrome.webview.postMessage(JSON.stringify(Object.assign({action:a},p||{})));
let i18n={},type="mod",loader="",page=0,gen=0,started=false,deb=0,tt=0,initialized=false,inst={},instV={};
const t=(k,f)=>i18n[k]||f;
const L=o=>(o[1]&&i18n[o[1]])||o[2];
function ddInit(id,opts,cb){const e=$(id);e._o=opts;e._cb=cb;e.innerHTML='<span class="dv"></span><i class="dc"></i><div class="dl"></div>';e.onclick=ev=>{ev.stopPropagation();const o=e.classList.contains("open");ddClose();if(!o)e.classList.add("open")};ddDraw(e)}
function ddDraw(e){
if(!e||!e._o)return;
e.querySelector(".dl").innerHTML=e._o.map(o=>`<div class="di${o[0]===e._v?" on":""}" data-v="${esc(o[0])}">${esc(L(o))}</div>`).join("");
const c=e._o.find(o=>o[0]===e._v);
e.querySelector(".dv").textContent=c?L(c):(e._v||"");
e.querySelectorAll(".di").forEach(d=>d.onclick=ev=>{ev.stopPropagation();e._v=d.dataset.v;ddDraw(e);ddClose();if(e._cb)e._cb()})
}
const ddSet=(id,v)=>{const e=$(id);e._v=v;ddDraw(e)};
const ddGet=id=>$(id)._v||"";
function ddClose(){document.querySelectorAll(".dd.open").forEach(x=>x.classList.remove("open"))}
document.addEventListener("click",ddClose);
function keys(){
const k=new Set(["Modrinth.AllVersions","Modrinth.NoResults","Modrinth.Downloads","Modrinth.Import","Modrinth.Install","Modrinth.Installed","Modrinth.Update"]);
document.querySelectorAll("[data-i18n]").forEach(e=>k.add(e.dataset.i18n));
document.querySelectorAll("[data-i18n-ph]").forEach(e=>k.add(e.dataset.i18nPh));
return[...k]
}
function toast(m,ok){
const e=el("toast");
e.textContent=m||"";
e.classList.toggle("err",!ok);
e.classList.add("show");
clearTimeout(tt);
tt=setTimeout(()=>e.classList.remove("show"),4200)
}
function moveInd(){
const a=document.querySelector(".tab.on"),i=el("ind");
if(!a)return;
i.style.left=a.offsetLeft+"px";
i.style.width=a.offsetWidth+"px"
}
function hasInst(){const n=ddGet("inst");return n!==""&&n in inst}
function instLoader(){return hasInst()?(inst[ddGet("inst")]||""):""}
function curVersion(){
if(type!=="modpack"&&hasInst())return instV[ddGet("inst")]||"";
return ddGet("ver")
}
function syncUi(){
const mp=type==="modpack";
el("inst").style.display=mp?"none":"";
el("ver").style.display=(mp||!hasInst())?"":"none";
ddClose()
}
function pickLoader(l){
const b=[...document.querySelectorAll(".ch")].find(x=>x.dataset.l===l)||document.querySelector('.ch[data-l=""]');
loader=b.dataset.l;
document.querySelectorAll(".ch").forEach(x=>x.classList.toggle("on",x===b))
}
function setTab(b){
type=b.dataset.t;
document.querySelectorAll(".tab").forEach(x=>x.classList.toggle("on",x===b));
document.documentElement.style.setProperty("--ac",TY[type]);
el("lp").classList.toggle("hide",!(type==="mod"||type==="modpack"));
syncUi();
if(type==="mod")pickLoader(instLoader());
else if(type==="modpack")pickLoader("");
moveInd();
search(true)
}
function setLoader(b){
loader=b.dataset.l;
document.querySelectorAll(".ch").forEach(x=>x.classList.toggle("on",x===b));
queue()
}
function queue(){clearTimeout(deb);deb=setTimeout(()=>search(true),350)}
function div(c){const d=document.createElement("div");d.className=c;return d}
function skeleton(){
const rs=el("rs");
rs.replaceChildren();
for(let i=0;i<6;i++){
const c=div("cd sk");
c.style.setProperty("--d",i*40+"ms");
const ico=div("ico"),ci=div("ci"),a=div("l"),b=div("l");
a.style.width="35%";b.style.width="65%";
ci.append(a,b);
c.append(ico,ci);
rs.append(c)
}
}
function message(m){
const rs=el("rs");
rs.replaceChildren();
const e=div("em");
e.textContent=m;
rs.append(e)
}
function search(reset){
clearTimeout(deb);
if(reset)page=0;
const g=++gen;
el("prev").disabled=true;
el("next").disabled=true;
skeleton();
post("search",{
gen:g,
query:el("q").value.trim(),
type:type,
loader:(type==="mod"||type==="modpack")?loader:"",
version:curVersion(),
page:page
})
}
function findBtn(id){return document.querySelector('.ib2[data-id="'+CSS.escape(id)+'"]')}
function setBtn(b,s,p){
const l=b.firstChild;
b.classList.remove("busy","done","upd");
if(s==="busy"){
b.classList.add("busy");
l.textContent=p==null?"...":p+"%";
b.style.setProperty("--p",(p||0)+"%")
}else if(s==="done"){
b.classList.add("done");
l.textContent=t("Modrinth.Installed","Installed")
}else if(s==="update"){
b.classList.add("upd");
l.textContent=t("Modrinth.Update","Update")
}else{
l.textContent=b.dataset.t;
b.style.removeProperty("--p")
}
}
function card(h,i){
const col=TY[type],pt=type;
const c=div("cd");
c.style.setProperty("--d",Math.min(i,8)*35+"ms");
c.style.setProperty("--c",col);
const ico=div("ico"),letter=(h.title||"?").charAt(0).toUpperCase();
if(h.icon){
const im=new Image();
im.alt="";
im.loading="lazy";
im.onerror=()=>{im.remove();ico.textContent=letter};
im.src=h.icon;
ico.append(im)
}else ico.textContent=letter;
const ci=div("ci"),n=div("cn"),d=div("cs2"),m=div("cm");
n.textContent=h.title;
d.textContent=h.desc.length>120?h.desc.substring(0,120)+"...":h.desc;
m.textContent=h.author+"  \u2022  "+Number(h.downloads||0).toLocaleString()+" "+t("Modrinth.Downloads","downloads")+(h.loaders?"  \u2022  "+h.loaders:"");
ci.append(n,d,m);
const b=document.createElement("button");
b.className="ib2";
b.dataset.id=h.id;
b.dataset.t=pt==="modpack"?t("Modrinth.Import","Import"):t("Modrinth.Install","Install");
b.append(document.createElement("span"));
if(h.installed){
if(h.hasUpdate)setBtn(b,"update");
else setBtn(b,"done");
}else{
setBtn(b,"idle");
}
b.onclick=()=>{
    if(b.classList.contains("busy")||b.classList.contains("done"))return;
    setBtn(b,"busy",0);
    post("install",{
        id:h.id,
        type:pt,
        instance:pt==="modpack"?"":ddGet("inst"),
        loader:(pt==="mod"||pt==="modpack")?loader:"",
        version:pt==="modpack"?curVersion():""
    })
};
c.append(ico,ci,b);
return c
}
function setResults(d){
if(d.gen!==gen)return;
page=d.page;
const rs=el("rs");
rs.replaceChildren();
rs.scrollTop=0;
if(!d.hits.length)message(t("Modrinth.NoResults","No results found"));
else d.hits.forEach((h,i)=>rs.append(card(h,i)));
el("pinfo").textContent=d.pageInfo;
el("prev").disabled=page<=0;
el("next").disabled=page+1>=d.totalPages;
el("pg").classList.toggle("hide",d.total<=PAGE)
}
function setSearchError(g,m){
if(g!==gen)return;
message(m||"Error");
el("pg").classList.add("hide")
}
function onInstChange(){
if(type==="modpack")return;
if(type==="mod")pickLoader(instLoader());
search(true)
}
function setInstances(d){
const e=el("inst");
if(!e)return;
const cur=e._v||"";
const items=(d&&d.items)||[];
inst={};
instV={};
items.forEach(x=>{
inst[x.name]=x.loader==="vanilla"?"":(x.loader||"");
instV[x.name]=x.version||""
});
const names=items.map(x=>x.name);
e._o=names.length?names.map(n=>[n,null,n]):[["",null,"-"]];
e._v=names.includes(cur)?cur:(names[0]||"");
ddDraw(e);
syncUi();
if(type!=="modpack"&&e._v!==cur){
if(type==="mod")pickLoader(instLoader());
if(started)search(true)
}
}
function setVersions(list){
const e=el("ver");
if(!e)return;
const cur=e._v||"";
const arr=Array.isArray(list)?list:[];
const opts=[["",null,t("Modrinth.AllVersions","All Versions")],...arr.map(v=>[v,null,v])];
e._o=opts;
if(cur===""||arr.includes(cur))e._v=cur;else e._v="";
ddDraw(e)
}
let langSig="";
function applyLanguage(d){
i18n=(d&&d.strings)||{};
const sig=JSON.stringify(i18n),changed=langSig!==""&&sig!==langSig;langSig=sig;
document.querySelectorAll("[data-i18n]").forEach(e=>{const v=i18n[e.dataset.i18n];if(v)e.textContent=v});
document.querySelectorAll("[data-i18n-ph]").forEach(e=>{const v=i18n[e.dataset.i18nPh];if(v)e.placeholder=v});
if(el("ver")._o)ddDraw(el("ver"));
if(el("inst")._o)ddDraw(el("inst"));
moveInd();
if(!started){started=true;search(true)}
else if(changed)search(false);
}
function installProgress(id,p){const b=findBtn(id);if(b)setBtn(b,"busy",p)}
function installDone(id,ok,m){
const b=findBtn(id);
if(ok){if(b)setBtn(b,"done")}
else{if(b)setBtn(b,"idle");toast(m,false)}
}
function wake(){
const m=el("mp");
m.classList.add("noanim");
m.classList.remove("out");
void m.offsetWidth;
m.classList.remove("noanim")
}
function goBack(){
el("mp").classList.add("out");
post("back");setTimeout(wake,450)
}
function enter(){
const m=el("mp");
m.classList.add("noanim");
m.classList.remove("out","enter");
void m.offsetWidth;
m.classList.remove("noanim");
m.classList.add("enter")
}
function reset(){
started=false;
page=0;
gen++;
i18n={};
inst={};
instV={};
ddInit("ver",[["",null,"All Versions"]],()=>search(true));
ddInit("inst",[["",null,"-"]],onInstChange);
el("q").value="";
document.querySelectorAll(".tab").forEach((x,idx)=>x.classList.toggle("on",idx===0));
document.querySelectorAll(".ch").forEach((x,idx)=>x.classList.toggle("on",idx===0));
type="mod";
loader="";
document.documentElement.style.setProperty("--ac",TY[type]);
el("lp").classList.remove("hide");
el("rs").replaceChildren();
el("pg").classList.add("hide");
syncUi();
moveInd();
}
document.querySelectorAll(".tab").forEach(b=>b.onclick=()=>{if(!b.classList.contains("on"))setTab(b)});
document.querySelectorAll(".ch").forEach(b=>b.onclick=()=>{if(!b.classList.contains("on"))setLoader(b)});
el("q").addEventListener("input",queue);
el("q").addEventListener("keydown",e=>{if(e.key==="Enter")search(true)});
el("prev").onclick=()=>{if(page>0){page--;search(false)}};
el("next").onclick=()=>{page++;search(false)};
document.addEventListener("keydown",e=>{if(e.key==="Escape"&&document.activeElement!==el("q"))goBack()});
document.addEventListener("visibilitychange",()=>{if(!document.hidden)wake()});
window.addEventListener("resize",moveInd);
window.nelian={applyLanguage,setInstances,setVersions,setResults,setSearchError,installProgress,installDone,enter,reset};
window.addEventListener("load",()=>{
if(initialized)return;
initialized=true;
reset();
document.documentElement.style.setProperty("--ac",TY[type]);
moveInd();
post("get_state",{keys:keys()});
window.wpSync&&wpSync();
setTimeout(enter,40)
});
</script>
</body>
</html>
""";
    }
}
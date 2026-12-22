namespace Nelian.Services.UI.HTML
{
    internal static class AccountIndex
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
<title>Nelian Accounts</title>
<style>
%%BASE_CSS%%
.tc{animation:up .5s var(--e) .05s backwards}
.tl{font-size:24px;font-weight:600}
.sb{margin-top:5px;color:var(--mut);font-size:12px}
/* Add account: primary pill + native dropdown menu */
.aa{position:relative;z-index:100;animation:up .5s var(--e) .1s backwards}
.addb{width:36px;height:36px;display:flex;align-items:center;justify-content:center;border-radius:6px;color:#fff;transition:background-color .083s linear,opacity .15s}
.addb:hover{filter:brightness(1.2)}
.addb:active{}
.aa.open .addb{filter:brightness(1.25)}
.addb .dots{display:none;color:#eee}
.addb.busy .plus{display:none}
.addb.busy .dots{display:inline-flex}
.mn{position:absolute;top:44px;right:0;width:292px;padding:6px;border-radius:12px;background:rgba(var(--sf2r),.9);border:1px solid rgba(255,255,255,.1);box-shadow:0 18px 50px rgba(0,0,0,.42),inset 0 1px 0 rgba(255,255,255,.05);-webkit-backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(150%);backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(150%);opacity:0;pointer-events:none;transform:translateY(-4px) scale(.98);transform-origin:top right;transition:opacity .16s ease-out,transform .2s var(--e)}
.aa.open .mn{opacity:1;pointer-events:auto;transform:none}
.mh{padding:6px 10px;color:var(--mut);font-size:11px;font-weight:600}
.mo{width:100%;display:flex;align-items:center;gap:12px;padding:9px 10px;border-radius:12px;text-align:left;transition:background .15s}
.mo:hover{background:rgba(255,255,255,.065)}
.mo:active{background:rgba(255,255,255,.09)}
.oi{width:34px;height:34px;flex:none;display:grid;place-items:center;border-radius:6px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.07)}
.oi svg{width:18px;height:18px;display:block}
.ot{font-size:13px;font-weight:600}
.od{margin-top:2px;color:var(--mut);font-size:11px}
/* Account list (grouped, like the settings page) */
.ac{height:calc(100% - 62px);overflow-y:auto;overflow-x:hidden;padding:26px 0 30px}
.wr{width:100%}
.sl{display:flex;align-items:center;gap:8px;margin:0 2px 8px;color:var(--pl);font-size:11px;font-weight:600;animation:up .45s var(--e) backwards}
.sl span{color:var(--mut);font-weight:500}
.gl+.sl{margin-top:24px}
.gl{border-radius:12px;overflow:hidden;background:rgba(255,255,255,.04);border:1px solid var(--bd)}
.ar{position:relative;min-height:66px;display:flex;align-items:center;gap:14px;padding:12px 14px 12px 12px;transition:background .2s,opacity .25s,transform .25s var(--e)}
.ar+.ar{border-top:1px solid rgba(255,255,255,.055)}
.ar:hover{background:rgba(255,255,255,.03)}
.ar.new{animation:rin .45s var(--e) backwards;animation-delay:calc(var(--i)*35ms)}
@keyframes rin{from{opacity:0;transform:translateY(8px)}}
.ar.out{opacity:0;transform:translateX(14px);pointer-events:none}
.hv{position:relative;width:40px;height:40px;flex:none;border-radius:6px;background:var(--pu);box-shadow:0 0 0 1px rgba(255,255,255,.08)}
.hv img{width:100%;height:100%;display:block;object-fit:cover;border-radius:12px;image-rendering:pixelated}
.hv b{position:absolute;inset:0;display:none;align-items:center;justify-content:center;font-size:14px;font-weight:600}
.hv .tb{position:absolute;right:-4px;bottom:-4px;width:17px;height:17px;display:grid;place-items:center;border-radius:6px;background:rgb(var(--sf2r));box-shadow:0 0 0 1px rgba(255,255,255,.12)}
.hv .tb svg{width:10px;height:10px;display:block}
.inf{min-width:0;flex:1}
.nm{overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-size:13px;font-weight:600}
.st{display:flex;align-items:center;gap:8px;margin-top:3px;color:var(--mut);font-size:11px}
.bdg{padding:1px 7px;border-radius:12px;color:rgb(var(--plr));background:rgba(var(--pr),.16);font-size:10px;font-weight:600}
.acts{flex:none;display:flex;align-items:center;gap:6px}
.bn{height:30px;display:flex;align-items:center;justify-content:center;gap:6px;border-radius:6px;font-size:11px;font-weight:600;transition:background .2s,border-color .2s,color .2s,transform .15s,opacity .2s}
.bn:active{}
.si{min-width:84px;padding:0 14px;background:rgba(255,255,255,.075);border:1px solid rgba(255,255,255,.08)}
.si:hover{background:rgba(255,255,255,.12);border-color:rgba(255,255,255,.13)}
.ar.act .si{color:#fff;background:rgba(var(--pr),.85);border-color:rgba(255,255,255,.12)}
.ar.act .si:hover{background:rgb(var(--pr))}
.rm{width:30px;padding:0;color:#8a8a94;border:1px solid transparent;overflow:hidden;white-space:nowrap}
.rm svg{width:15px;height:15px;flex:none;display:block}
.rm span{display:none}
.rm:hover{color:#e6e6ea;background:rgba(255,255,255,.07)}
.rm.cf{width:auto;padding:0 12px 0 10px;color:#ff8a80;background:rgba(229,72,77,.12);border-color:rgba(229,72,77,.25)}
.rm.cf span{display:inline}
.rm.cf:hover{background:rgba(229,72,77,.2)}
.em{min-height:320px;display:flex;align-items:center;justify-content:center;text-align:center;animation:up .5s var(--e) backwards}
.emi{width:54px;height:54px;margin:0 auto 16px;display:grid;place-items:center;border-radius:12px;color:var(--pl);background:rgba(var(--pr),.14)}
.emi svg{width:26px;height:26px;display:block}
.emt{font-size:14px;font-weight:600}
.emd{max-width:300px;margin:6px auto 18px;color:var(--mut);font-size:12px;line-height:1.5}
.em .addb{margin:0 auto}
/* Offline account dialog */
.md{position:fixed;inset:0;z-index:150;display:flex;align-items:center;justify-content:center;background:rgba(8,8,12,.5);-webkit-backdrop-filter:blur(calc(6px*var(--bk,1)));backdrop-filter:blur(calc(6px*var(--bk,1)));opacity:0;visibility:hidden;pointer-events:none;transition:opacity .2s,visibility 0s .2s}
.md.show{opacity:1;visibility:visible;pointer-events:auto;transition:opacity .2s,visibility 0s}
.mb{width:380px;max-width:calc(100vw - 40px);padding:22px;border-radius:12px;background:rgba(var(--sf2r),.96);border:1px solid rgba(255,255,255,.1);box-shadow:0 30px 80px rgba(0,0,0,.5),inset 0 1px 0 rgba(255,255,255,.05);transform:scale(.97);transition:transform .25s var(--e)}
.md.show .mb{transform:none}
.mt{display:flex;align-items:center;gap:12px;font-size:14px;font-weight:600}
.mt .oi{width:36px;height:36px}
.mx{margin-top:12px;color:var(--mut);font-size:12px;line-height:1.55}
.lb{display:block;margin-top:18px;margin-bottom:6px;color:#b9b9c2;font-size:11px;font-weight:600}
.mi{width:100%;height:38px;padding:0 12px;color:#fff;outline:none;border-radius:6px;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.1);font:inherit;font-size:13px;transition:border-color .2s,background .2s}
.mi:focus{background:rgba(255,255,255,.07)}
html .mi.bad,.mi.bad{border-color:rgba(229,72,77,.7)}
.mi::placeholder{color:#62626c}
.hn{min-height:15px;margin-top:6px;color:var(--mut);font-size:11px}
.hn.bad{color:#ff8a80}
.mbt{display:flex;justify-content:flex-end;gap:8px;margin-top:18px}
.mbt .bn{height:34px;min-width:92px;padding:0 16px;border-radius:6px;font-size:12px}
.cn{background:rgba(255,255,255,.07);border:1px solid rgba(255,255,255,.08)}
.cn:hover{background:rgba(255,255,255,.11)}
.ok{color:#fff;background:rgb(var(--pr));border:1px solid rgba(255,255,255,.12)}
.ok:hover{filter:brightness(1.1)}
.ok:disabled{opacity:.45;filter:none}
.dots{display:inline-flex;align-items:center;gap:4px;height:100%}
.dots i{width:5px;height:5px;border-radius:50%;background:currentColor;animation:dt 1.1s ease-in-out infinite}
.dots i:nth-child(2){animation-delay:.18s}
.dots i:nth-child(3){animation-delay:.36s}
@keyframes dt{0%,80%,100%{opacity:.25}40%{opacity:1}}
body.acbusy .bn,body.acbusy .addb,body.acbusy .mo{pointer-events:none}
body.acbusy .ar:not(.busy) .bn,body.acbusy .ar.busy .rm,body.acbusy .addb:not(.busy){opacity:.4}
.tc,.ac,.aa{transition:opacity .4s var(--e),transform .55s var(--e)}
body.leaving .tc,body.leaving .aa{opacity:0;transform:translateY(-12px)}
body.leaving .ac{opacity:0;transform:translateY(20px)}
body.opaque .mn{background:rgba(var(--sf2r),max(var(--sa,.97),.9))}
body.opaque .mb{background:rgba(var(--sf2r),max(var(--sa,.97),.85))}
body.opaque .md{background:rgba(8,8,12,.75)}
body.opaque .gl{background:rgba(var(--sf2r),var(--sa,.97))}
body.perf .ar.new,body.perf .sl,body.perf .em{animation:none}
@media(max-width:650px){.page{padding:24px}.st .tp{display:none}}
/* unified surfaces */
.gl{background:rgba(var(--sf2r),var(--ga,.5));border:1px solid rgba(255,255,255,.08);-webkit-backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(1.2);backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(1.2)}
.sl{color:rgba(255,255,255,.79);font-size:13px;font-weight:600}
.sl span{color:var(--mut);font-weight:400}
.mn{border-radius:10px;padding:4px}
.mo{border-radius:6px}
/* empty state: a plain icon, no tile around it */
.emi{width:auto;height:auto;margin:0 auto 14px;display:grid;place-items:center;background:none;border:0;border-radius:0;color:rgba(255,255,255,.38)}
.emi svg{width:44px;height:44px;stroke-width:1.3}
/* heads: one corner for the box and the picture; the add menu is solid */
.hv,.hv img{border-radius:8px}
.hv .tb{border-radius:6px}
.mn{background:rgb(var(--sf2r));-webkit-backdrop-filter:none;backdrop-filter:none;box-shadow:0 12px 28px rgba(0,0,0,.4)}
body.opaque .mn{background:rgb(var(--sf2r))}
</style>
</head>
<body>
<div class="page" id="page">
<div class="hd">
<div style="display:flex;align-items:flex-start;gap:14px"><div class="tc"><div class="tl" id="tl">Accounts</div><div class="sb" id="sb">Manage your Microsoft and offline accounts</div></div></div>
<div class="aa" id="aa">
<button class="addb glass" id="addb" onclick="toggleMenu(event)"><span class="plus"></span><span class="dots"><i></i><i></i><i></i></span></button>
<div class="mn" role="menu">
<div class="mh" id="pt">Add account</div>
<button class="mo" role="menuitem" onclick="addMicrosoft()"><span class="oi" id="msIcon"></span><span><div class="ot" id="mst">Microsoft account</div><div class="od" id="msd">Sign in with your Microsoft account</div></span></button>
<button class="mo" role="menuitem" onclick="openOffline()"><span class="oi" id="ofIcon"></span><span><div class="ot" id="ofs">Offline account</div><div class="od" id="ofd">Play with just a username</div></span></button>
</div>
</div>
</div>
<div class="ac"><div class="wr" id="gr"></div></div>
</div>
<div class="md" id="md">
<div class="mb" role="dialog" aria-modal="true">
<div class="mt"><span class="oi" id="mdIcon"></span><span id="mt">Add offline account</span></div>
<div class="mx" id="mx">This name is shown in game and on servers.</div>
<label class="lb" for="mi" id="ml">Username</label>
<input class="mi" id="mi" type="text" maxlength="16" autocomplete="off" spellcheck="false" onkeydown="offKey(event)" oninput="offInput()">
<div class="hn" id="hn"></div>
<div class="mbt"><button class="bn cn" onclick="closeOffline()" id="cn">Cancel</button><button class="bn ok" onclick="confirmOffline()" id="ok">Add account</button></div>
</div>
</div>
%%OVERLAYS%%
<script>
%%BASE_JS%%
let accounts=[],lang={},shown=0,menu=false;
const T=(k,d)=>lang[k]||d;
const ICON_MS='<svg viewBox="0 0 24 24" aria-hidden="true"><rect x="2" y="2" width="9.5" height="9.5" fill="#F25022"/><rect x="12.5" y="2" width="9.5" height="9.5" fill="#7FBA00"/><rect x="2" y="12.5" width="9.5" height="9.5" fill="#00A4EF"/><rect x="12.5" y="12.5" width="9.5" height="9.5" fill="#FFB900"/></svg>';
const ICON_OFF='<svg viewBox="0 0 24 24" fill="none" stroke="#d4d4da" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="8" r="3.6"/><path d="M4.8 20a7.2 7.2 0 0 1 14.4 0"/></svg>';
const ICON_USER='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="8" r="3.6"/><path d="M4.8 20a7.2 7.2 0 0 1 14.4 0"/></svg>';
const ICON_TRASH='<svg viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2.75 4h10.5M6.5 4V2.75h3V4M4 4l.6 8.6a1 1 0 0 0 1 .9h4.8a1 1 0 0 0 1-.9L12 4M6.75 6.75v4M9.25 6.75v4"/></svg>';
$("msIcon").innerHTML=ICON_MS;$("ofIcon").innerHTML=ICON_OFF;$("mdIcon").innerHTML=ICON_OFF;
function toggleMenu(e){if(e)e.stopPropagation();menu?closeMenu():openMenu()}
function openMenu(){if(menu||acBusy)return;menu=true;$("aa").classList.add("open")}
function closeMenu(){if(!menu)return;menu=false;$("aa").classList.remove("open")}
document.addEventListener("click",e=>{
if(menu&&!$("aa").contains(e.target))closeMenu();
if(!e.target.closest(".rm.cf"))resetConfirm()
});
function addMicrosoft(){if(acBusy)return;closeMenu();acPending="add";send("add_microsoft")}
function openOffline(){if(acBusy)return;closeMenu();const i=$("mi");i.value="";offInput();$("md").classList.add("show");setTimeout(()=>i.focus(),120)}
function closeOffline(){$("md").classList.remove("show")}
const validName=u=>/^[A-Za-z0-9_]{3,16}$/.test(u);
function offHint(bad){
const h=$("hn");h.classList.toggle("bad",bad);$("mi").classList.toggle("bad",bad);
h.textContent=bad?T("invalidUsername","Invalid username. Use 3–16 letters, numbers or _"):T("usernameHint","3–16 characters: letters, numbers and _")
}
function offInput(){const u=$("mi").value.trim();offHint(u.length>0&&/[^A-Za-z0-9_]/.test(u));$("ok").disabled=!u}
function confirmOffline(){
const i=$("mi"),u=i.value.trim();
if(!u){i.focus();return}
if(!validName(u)){offHint(true);i.focus();return}
closeOffline();i.value="";send("add_offline",{username:u})
}
function offKey(e){
if(e.key==="Enter"){e.preventDefault();confirmOffline()}
else if(e.key==="Escape"){e.preventDefault();closeOffline()}
}
// Close only when the press also started on the backdrop (a text selection dragged out of the
// username field ends with a "click" on the backdrop).
let mdDown=false;
$("md").addEventListener("mousedown",e=>{mdDown=e.target===$("md")});
$("md").addEventListener("click",e=>{if(mdDown&&e.target===$("md"))closeOffline();mdDown=false});
document.addEventListener("keydown",e=>{
if(e.key!=="Escape")return;
if($("md").classList.contains("show"))closeOffline();
else{closeMenu();resetConfirm()}
});
function applyLanguage(d){
lang=d&&typeof d==="object"?d:{};
txt("tl",T("accounts","Accounts"));
txt("sb",T("subtitle","Manage your Microsoft and offline accounts"));
$("addb").title=T("addAccount","Add account");
txt("pt",T("addAccount","Add account"));
txt("mst",T("microsoftAccount","Microsoft account"));
txt("msd",T("microsoftDesc","Sign in with your Microsoft account"));
txt("ofs",T("offlineAccount","Offline account"));
txt("ofd",T("offlineDesc","Play with just a username"));
txt("mt",T("offlineTitle","Add offline account"));
txt("mx",T("offlineDescription","This name is shown in game and on servers."));
txt("ml",T("username","Username"));
txt("cn",T("cancel","Cancel"));
txt("ok",T("addAccount","Add account"));
txt("lt",T("loggingIn","Logging in..."));
offInput();
render()
}
function loadAccounts(d){accounts=Array.isArray(d)?d:[];confirmIdx=-1;render()}
const isOff=a=>String((a&&a.type)||"").toLowerCase()==="offline";
function render(){
const g=$("gr");
if(!accounts.length){
shown=0;
g.innerHTML=`<div class="em"><div><div class="emi">${ICON_USER}</div><div class="emt">${esc(T("noAccounts","No accounts yet"))}</div><div class="emd">${esc(T("noAccountsDescription","Add a Microsoft or offline account to start playing."))}</div><button class="addb glass" title="${esc(T("addAccount","Add account"))}" onclick="toggleMenu(event)"><span class="plus"></span></button></div></div>`;
acLock();
return
}
const rows=accounts.map((a,i)=>({a:a&&typeof a==="object"?a:{},i}));
const ms=rows.filter(r=>!isOff(r.a)),of=rows.filter(r=>isOff(r.a));
let k=0,h="";
const group=(list,title)=>{if(!list.length)return;h+=`<div class="sl">${esc(title)}<span>${list.length}</span></div><div class="gl">${list.map(r=>row(r.a,r.i,k++)).join("")}</div>`};
group(ms,T("microsoftSection","Microsoft accounts"));
group(of,T("offlineSection","Offline accounts"));
g.innerHTML=h;
shown=accounts.length;
acLock()
}
function row(a,i,order){
const off=isOff(a);
const n=String(a.username||a.name||a.identifier||"Unknown");
const fresh=i>=shown,busyHere=acBusy&&acBusy===keyOf(a),act=!off&&!!a.active;
const id=!off&&/^[0-9a-f]{32}$/i.test(String(a.uuid||""))?a.uuid:n;
const url=esc("https://mc-heads.net/avatar/"+encodeURIComponent(id)+"/64");
return `<div class="ar${fresh?" new":""}${busyHere?" busy":""}${act?" act":""}" id="a${i}" style="--i:${fresh?order:0}">
<div class="hv"><img src="${url}" alt="" onerror="this.style.display='none';this.nextElementSibling.style.display='flex'"><b>${esc(n.charAt(0).toUpperCase())}</b><span class="tb">${off?ICON_OFF:ICON_MS}</span></div>
<div class="inf"><div class="nm">${esc(n)}</div><div class="st"><span class="tp">${esc(off?T("offlineAccount","Offline account"):T("microsoftAccount","Microsoft account"))}</span>${act?`<span class="bdg">${esc(T("lastUsed","Last used"))}</span>`:""}</div></div>
<div class="acts">
<button class="bn si" onclick="${off?"loginOffline":"loginAccount"}(${i})">${busyHere?'<span class="dots"><i></i><i></i><i></i></span>':esc(T("login","Sign in"))}</button>
<button class="bn rm${confirmIdx===i?" cf":""}" title="${esc(T("remove","Remove"))}" onclick="askRemove(event,${i})">${ICON_TRASH}<span>${esc(T("removeConfirm","Remove?"))}</span></button>
</div>
</div>`
}
// Removing asks once: the first click turns the trash button into a red "Remove?" pill and a
// second click (within 4 s) removes the account. Clicking elsewhere or Esc cancels.
let confirmIdx=-1,confirmT;
function resetConfirm(){if(confirmIdx<0)return;document.querySelectorAll(".rm.cf").forEach(b=>b.classList.remove("cf"));confirmIdx=-1;clearTimeout(confirmT)}
function askRemove(e,i){
e.stopPropagation();
if(acBusy)return;
if(confirmIdx===i){resetConfirm();const a=accounts[i];if(a)(isOff(a)?removeOffline:removeAccount)(i);return}
resetConfirm();confirmIdx=i;
e.currentTarget.classList.add("cf");
confirmT=setTimeout(resetConfirm,4000)
}
function nameOf(a){return a.username||a.name||a.identifier}
// Login progress: the account being signed in shows three dots on its Sign in button and every
// other sign-in/remove/add control is disabled. Replaces the shared loading overlay on this page.
let acBusy=null,acPending=null;
const keyOf=a=>isOff(a)?"o:"+nameOf(a):"m:"+(a.identifier||"");
function acSet(k){
acBusy=k;
document.body.classList.toggle("acbusy",!!k);
$("addb").classList.toggle("busy",k==="add");
resetConfirm();
render()
}
function acLock(){document.querySelectorAll(".bn,.addb,.mo").forEach(b=>b.disabled=!!acBusy)}
function showLoading(){const k=acPending||acBusy||"auto";acPending=null;closeMenu();closeOffline();if(k!==acBusy)acSet(k)}
function hideLoading(){acPending=null;if(acBusy)acSet(null)}
function loginAccount(i){const a=accounts[i];if(acBusy||!a||!a.identifier)return;acPending=keyOf(a);showLoading();send("login",{identifier:a.identifier})}
function loginOffline(i){const a=accounts[i];if(acBusy||!a)return;const u=nameOf(a);if(!u)return;acPending=keyOf(a);showLoading();send("offline_login",{username:u})}
function removeAccount(i){const a=accounts[i];if(!a)return;fade(i);setTimeout(()=>{if(a.identifier)send("remove",{identifier:a.identifier})},250)}
function removeOffline(i){const a=accounts[i];if(!a)return;const u=nameOf(a);if(!u)return;fade(i);setTimeout(()=>send("offline_remove",{username:u}),250)}
function fade(i){const e=$("a"+i);if(e){e.classList.remove("new");e.classList.add("out")}}
function showError(m){showToast(m||"Unknown error",false)}
function leaveAccounts(){
closeMenu();closeOffline();hideLoading();
document.body.classList.add("leaving");
setTimeout(()=>{const b=document.body;b.classList.add("snap");b.classList.remove("leaving");void b.offsetWidth;b.classList.remove("snap")},1500)
}
window.addEventListener("load",()=>send("get_accounts"));
</script>
</body>
</html>
""";
    }
}

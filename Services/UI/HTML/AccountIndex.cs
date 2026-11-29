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
.tc{animation:up .65s var(--e) .05s backwards}
.tl{font-size:27px;font-weight:650;letter-spacing:-.7px}
.sb{margin-top:5px;color:var(--mut);font-size:12px}
.aa{position:relative;width:48px;height:48px;z-index:100;transition:width .55s var(--e),height .55s var(--e)}
.aa.open{width:310px;height:178px}
.addb{position:absolute;top:0;right:0;width:48px;height:48px;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#eee;z-index:5;transition:transform .55s var(--e),background .25s,box-shadow .25s,border-color .25s,filter .25s}
.addb:hover{filter:brightness(1.2)}
.aa.open .addb{transform:rotate(45deg);background:rgba(255,255,255,.035);box-shadow:none;border-color:transparent}
.ap{position:absolute;top:0;right:0;width:48px;height:48px;overflow:hidden;border-radius:24px;opacity:0;pointer-events:none;background:linear-gradient(135deg,rgba(40,40,40,.9),rgba(25,25,25,.82));border:1px solid rgba(255,255,255,.11);backdrop-filter:blur(calc(32px*var(--bk,1))) saturate(160%);box-shadow:inset 0 1px 0 rgba(255,255,255,.07),0 25px 65px rgba(0,0,0,.4);transform-origin:top right;transform:scale(.35);transition:width .55s var(--e),height .55s var(--e),border-radius .55s var(--e),opacity .25s,transform .55s var(--e)}
.aa.open .ap{width:310px;height:178px;border-radius:22px;opacity:1;pointer-events:auto;transform:none}
.pc{position:absolute;inset:0;padding:18px;opacity:0;transform:translateY(10px);transition:opacity .3s .2s,transform .5s var(--e) .18s}
.aa.open .pc{opacity:1;transform:none}
.pt{height:22px;margin-bottom:12px;color:#b8b8b8;font-size:12px;font-weight:600;line-height:22px}
.tys{display:grid;grid-template-columns:1fr 1fr;gap:10px}
.ty{height:105px;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:9px;border-radius:18px;background:rgba(255,255,255,.045);border:1px solid rgba(255,255,255,.065);font-size:11px;font-weight:600;transition:transform .25s var(--e),background .25s,border-color .25s}
.ty:hover{transform:translateY(-2px);background:rgba(255,255,255,.085);border-color:rgba(255,255,255,.13)}
.ty:active{transform:scale(.96)}
.ti{width:29px;height:29px;display:flex;align-items:center;justify-content:center;border-radius:9px}
.ms{background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.08)}
.ms svg{width:22px;height:22px;display:block}

.of{background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.08)}
.of svg{width:22px;height:22px;display:block;filter:drop-shadow(0 1px 2px rgba(0,0,0,.25))}
.ac{height:calc(100% - 72px);overflow-y:auto;overflow-x:hidden;padding:5px 4px 30px 1px;transition:transform .55s var(--e)}
.page.adding .ac{transform:translateY(15px)}
.gr{display:grid;grid-template-columns:repeat(auto-fill,minmax(245px,1fr));gap:13px}
.cd{position:relative;min-height:112px;padding:16px;border-radius:22px;overflow:hidden;background:linear-gradient(135deg,rgba(255,255,255,.065),rgba(255,255,255,.025));border:1px solid var(--bd);box-shadow:inset 0 1px 0 rgba(255,255,255,.035),0 8px 30px rgba(0,0,0,.13);transition:transform .3s var(--e),background .3s,border-color .3s,box-shadow .3s}
.cd:hover{transform:translateY(-3px);background:linear-gradient(135deg,rgba(255,255,255,.085),rgba(255,255,255,.035));border-color:var(--bh);box-shadow:inset 0 1px 0 rgba(255,255,255,.05),0 16px 38px rgba(0,0,0,.2)}
.cd.new{animation:cin .6s var(--e) backwards;animation-delay:calc(var(--i)*55ms)}
@keyframes cin{from{opacity:0;transform:translateY(18px) scale(.965)}}
.cd.out{animation:cout .35s cubic-bezier(.4,0,.2,1) forwards}
@keyframes cout{to{opacity:0;transform:scale(.92) translateX(35px)}}
.row{display:flex;align-items:center;gap:12px}
.hv{position:relative;width:43px;height:43px;flex:none;overflow:hidden;border-radius:50%;background:linear-gradient(135deg,var(--pu),var(--pd));border:1px solid rgba(255,255,255,.1)}
.hv img{width:100%;height:100%;display:block;object-fit:cover;image-rendering:pixelated;transition:transform .4s var(--e)}
.cd:hover .hv img{transform:scale(1.1)}
.hv b{position:absolute;inset:0;display:none;align-items:center;justify-content:center;font-size:15px}
.inf{min-width:0;flex:1}
.nm{overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-size:13px;font-weight:600}
.tp{margin-top:4px;color:#7f7f7f;font-size:9px;text-transform:uppercase;letter-spacing:.65px}
.acts{display:flex;gap:7px;margin-top:13px}
.bn{height:30px;display:flex;align-items:center;justify-content:center;border-radius:15px;font-size:10px;font-weight:600;transition:transform .2s,background .2s,border-color .2s,color .2s}
.bn:active{transform:scale(.94)}
.li{flex:1;color:#fff;background:linear-gradient(135deg,rgba(var(--pr),.85),rgba(var(--pdr),.72));border:1px solid rgba(var(--plr),.2);box-shadow:0 4px 16px rgba(var(--pr),.12)}
.li:hover{background:linear-gradient(135deg,rgba(151,64,230,.95),rgba(128,43,202,.82));transform:translateY(-1px)}
.rm{width:30px;color:#888;background:rgba(255,255,255,.045);border:1px solid rgba(255,255,255,.065)}
.rm:hover{color:#ef8585;background:rgba(220,70,70,.1);border-color:rgba(220,70,70,.18)}
.rm .plus{transform:rotate(45deg) scale(.55)}
.em{grid-column:1/-1;min-height:300px;display:flex;align-items:center;justify-content:center;text-align:center;animation:up .6s var(--e) backwards}
.emi{width:58px;height:58px;margin:0 auto 14px;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#999;background:rgba(255,255,255,.045);border:1px solid rgba(255,255,255,.07)}
.emt{font-size:14px;font-weight:600}
.emd{max-width:290px;margin:6px auto 0;color:#777;font-size:11px;line-height:1.5}
.md{position:fixed;inset:0;z-index:150;display:flex;align-items:center;justify-content:center;background:rgba(10,10,10,.42);backdrop-filter:blur(calc(8px*var(--bk,1)));opacity:0;visibility:hidden;pointer-events:none;transition:opacity .3s,visibility 0s .3s}
.md.show{opacity:1;visibility:visible;pointer-events:auto;transition:opacity .3s,visibility 0s}
.mb{width:330px;padding:22px;border-radius:24px;background:linear-gradient(135deg,rgba(45,45,45,.92),rgba(25,25,25,.86));border:1px solid rgba(255,255,255,.1);box-shadow:0 30px 90px rgba(0,0,0,.45),inset 0 1px 0 rgba(255,255,255,.06);transform:scale(.9) translateY(10px);transition:transform .5s var(--e)}
.md.show .mb{transform:none}
.mt{font-size:15px;font-weight:600}
.mx{margin-top:5px;color:#858585;font-size:11px;line-height:1.5}
.mi{width:100%;height:42px;margin-top:18px;padding:0 16px;color:#fff;outline:none;border-radius:21px;background:rgba(255,255,255,.055);border:1px solid rgba(255,255,255,.08);font:inherit;font-size:12px;transition:border-color .2s,background .2s}
.mi:focus{background:rgba(255,255,255,.075);border-color:rgba(var(--pr),.6)}
.mi::placeholder{color:#686868}
.mbt{display:flex;gap:8px;margin-top:12px}
.mbt .bn{height:36px;border-radius:18px;font-size:11px}
.cn{flex:1;color:#aaa;background:rgba(255,255,255,.045);border:1px solid rgba(255,255,255,.065)}
.cn:hover{background:rgba(255,255,255,.08)}
.mbt .li{flex:1.5}
.dots{display:inline-flex;align-items:center;gap:4px;height:100%}
.dots i{width:5px;height:5px;border-radius:50%;background:currentColor;animation:dt 1.1s ease-in-out infinite}
.dots i:nth-child(2){animation-delay:.18s}
.dots i:nth-child(3){animation-delay:.36s}
@keyframes dt{0%,80%,100%{opacity:.25}40%{opacity:1}}
body.acbusy .bn,body.acbusy .addb,body.acbusy .ty{pointer-events:none}
body.acbusy .cd:not(.busy) .bn,body.acbusy .cd.busy .rm,body.acbusy .addb:not(.busy){opacity:.4}
body.acbusy .cd:not(.busy){filter:saturate(.6)}
body.acbusy .cd:hover{transform:none}
.addb .dots{display:none;color:#eee}
.addb.busy .plus{display:none}
.addb.busy .dots{display:inline-flex}
.tc,.ac{transition:opacity .4s var(--e),transform .55s var(--e)}
body.leaving .tc{opacity:0;transform:translateY(-12px)}
body.leaving .ac{opacity:0;transform:translateY(20px)}
body.opaque .ap{background:rgba(var(--sf2r),var(--sa,.97))}
body.opaque .mb{background:rgba(var(--sf2r),max(var(--sa,.97),.85))}
body.opaque .md{background:rgba(10,10,10,.75)}
body.opaque .cd,body.opaque .cd:hover{background:rgba(var(--sf2r),var(--sa,.97));box-shadow:none}
body.perf .cd.new{animation:none}
@media(max-width:650px){.page{padding:24px}.gr{grid-template-columns:1fr}.aa.open,.aa.open .ap{width:285px}}
</style>
</head>
<body>
<div class="page" id="page">
<div class="hd">
<div style="display:flex;align-items:flex-start;gap:14px"><div style="width:42px;height:42px;flex:none"></div><div class="tc"><div class="tl" id="tl">Accounts</div><div class="sb" id="sb">Manage your Nelian accounts</div></div></div>
<div class="aa" id="aa">
<div class="ap"><div class="pc">

<div class="pt" id="pt">Add an account</div>
<div class="tys">
<button class="ty" onclick="addMicrosoft()">
    <div class="ti ms">
        <svg viewBox="0 0 24 24" aria-hidden="true">
            <rect x="2" y="2" width="9" height="9" rx="1.4" fill="#F25022"/>
            <rect x="13" y="2" width="9" height="9" rx="1.4" fill="#7FBA00"/>
            <rect x="2" y="13" width="9" height="9" rx="1.4" fill="#00A4EF"/>
            <rect x="13" y="13" width="9" height="9" rx="1.4" fill="#FFB900"/>
        </svg>
    </div>
    <span id="mst">Microsoft</span>
</button>
<button class="ty" onclick="openOffline()">
    <div class="ti of">
        <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M7.5 18.5h9a4.5 4.5 0 0 0 .55-8.97A6.5 6.5 0 0 0 4.5 11a3.75 3.75 0 0 0 3 7.5Z"
                  fill="none"
                  stroke="#d4d4d4"
                  stroke-width="1.7"
                  stroke-linecap="round"
                  stroke-linejoin="round"/>
            <path d="M9 21h6"
                  fill="none"
                  stroke="#8f8f8f"
                  stroke-width="1.5"
                  stroke-linecap="round"/>
        </svg>
    </div>
    <span id="ofs">Offline</span>
</button>
</div>
</div></div>
<button class="addb glass" id="addb" onclick="toggleMenu()"><span class="plus"></span><span class="dots"><i></i><i></i><i></i></span></button>
</div>
</div>
<div class="ac"><div class="gr" id="gr"></div></div>
</div>
<div class="md" id="md">
<div class="mb">
<div class="mt" id="mt">Offline Account</div>
<div class="mx" id="mx">Enter the username you want to use.</div>
<input class="mi" id="mi" type="text" maxlength="16" autocomplete="off" spellcheck="false" onkeydown="offKey(event)">
<div class="mbt"><button class="bn cn" onclick="closeOffline()" id="cn">Cancel</button><button class="bn li" onclick="confirmOffline()" id="ok">Add Account</button></div>
</div>
</div>
%%OVERLAYS%%
<script>
%%BASE_JS%%
let accounts=[],lang={},shown=0,menu=false;
const T=(k,d)=>lang[k]||d;
function toggleMenu(){menu?closeMenu():openMenu()}
function openMenu(){if(menu)return;menu=true;$("aa").classList.add("open");$("page").classList.add("adding")}
function closeMenu(){if(!menu)return;menu=false;$("aa").classList.remove("open");$("page").classList.remove("adding")}
document.addEventListener("click",e=>{if(menu&&!$("aa").contains(e.target))closeMenu()});
function addMicrosoft(){if(acBusy)return;closeMenu();acPending="add";send("add_microsoft")}
function openOffline(){closeMenu();$("md").classList.add("show");setTimeout(()=>$("mi").focus(),300)}
function closeOffline(){$("md").classList.remove("show")}
function confirmOffline(){
const i=$("mi"),u=i.value.trim();
if(!u){i.focus();return}
if(!/^[A-Za-z0-9_]{3,16}$/.test(u)){showError(T("invalidUsername","Invalid username."));i.focus();return}
closeOffline();i.value="";send("add_offline",{username:u})
}
function offKey(e){
if(e.key==="Enter"){e.preventDefault();confirmOffline()}
else if(e.key==="Escape"){e.preventDefault();closeOffline()}
}
$("md").addEventListener("click",e=>{if(e.target===$("md"))closeOffline()});
document.addEventListener("keydown",e=>{
if(e.key!=="Escape")return;
if($("md").classList.contains("show"))closeOffline();
else closeMenu()
});
function applyLanguage(d){
lang=d&&typeof d==="object"?d:{};
txt("tl",T("accounts","Accounts"));
txt("sb",T("subtitle","Manage your Nelian accounts"));
txt("pt",T("addAccount","Add an account"));
txt("mst",T("microsoft","Microsoft"));
txt("ofs",T("offline","Offline"));
txt("mt",T("offlineTitle","Offline Account"));
txt("mx",T("offlineDescription","Enter the username you want to use."));
txt("cn",T("cancel","Cancel"));
txt("ok",T("addAccount","Add Account"));
txt("lt",T("loggingIn","Logging in..."));
render()
}
function loadAccounts(d){accounts=Array.isArray(d)?d:[];render()}
function render(){
const g=$("gr");
if(!accounts.length){
shown=0;
g.innerHTML=`<div class="em"><div><div class="emi"><span class="plus"></span></div><div class="emt">${esc(T("noAccounts","No accounts yet"))}</div><div class="emd">${esc(T("noAccountsDescription","Click the plus button to add an account."))}</div></div></div>`;
acLock();
return
}
g.innerHTML=accounts.map(card).join("");
shown=accounts.length;
acLock()
}
function card(a,i){
a=a&&typeof a==="object"?a:{};
const off=String(a.type||"").toLowerCase()==="offline";
const n=String(a.username||a.name||a.identifier||"Unknown");
const fresh=i>=shown,busyHere=acBusy&&acBusy===keyOf(a);
const url=esc("https://mc-heads.net/avatar/"+encodeURIComponent(n)+"/64");
return `<div class="cd${fresh?" new":""}${busyHere?" busy":""}" id="a${i}" style="--i:${fresh?i-shown:0}">
<div class="row">
<div class="hv"><img src="${url}" alt="" onerror="this.style.display='none';this.nextElementSibling.style.display='flex'"><b>${esc(n.charAt(0).toUpperCase())}</b></div>
<div class="inf"><div class="nm">${esc(n)}</div><div class="tp">${esc(off?T("offline","Offline"):T("microsoft","Microsoft"))}</div></div>
</div>
<div class="acts">
<button class="bn li" onclick="${off?"loginOffline":"loginAccount"}(${i})">${busyHere?'<span class="dots"><i></i><i></i><i></i></span>':esc(T("login","Login"))}</button>
<button class="bn rm" onclick="${off?"removeOffline":"removeAccount"}(${i})"><span class="plus"></span></button>
</div>
</div>`
}
function nameOf(a){return a.username||a.name||a.identifier}
// Login progress: the account being signed in shows three dots on its Login button and every
// other login/remove/add control is disabled. Replaces the shared loading overlay on this page.
let acBusy=null,acPending=null;
const keyOf=a=>String(a.type||"").toLowerCase()==="offline"?"o:"+nameOf(a):"m:"+(a.identifier||"");
function acSet(k){
acBusy=k;
document.body.classList.toggle("acbusy",!!k);
$("addb").classList.toggle("busy",k==="add");
render()
}
function acLock(){document.querySelectorAll(".bn,.addb,.ty").forEach(b=>b.disabled=!!acBusy)}
function showLoading(){const k=acPending||acBusy||"auto";acPending=null;closeMenu();closeOffline();if(k!==acBusy)acSet(k)}
function hideLoading(){acPending=null;if(acBusy)acSet(null)}
function loginAccount(i){const a=accounts[i];if(acBusy||!a||!a.identifier)return;acPending=keyOf(a);showLoading();send("login",{identifier:a.identifier})}
function loginOffline(i){const a=accounts[i];if(acBusy||!a)return;const u=nameOf(a);if(!u)return;acPending=keyOf(a);showLoading();send("offline_login",{username:u})}
function removeAccount(i){const a=accounts[i];if(!a)return;fade(i);setTimeout(()=>{if(a.identifier)send("remove",{identifier:a.identifier})},280)}
function removeOffline(i){const a=accounts[i];if(!a)return;const u=nameOf(a);if(!u)return;fade(i);setTimeout(()=>send("offline_remove",{username:u}),280)}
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
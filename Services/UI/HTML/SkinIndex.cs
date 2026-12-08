namespace Nelian.Services.UI.HTML
{
    internal static class SkinIndex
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
<title>Nelian Skins</title>
<style>
%%BASE_CSS%%
.kt{animation:up .65s var(--e) .05s backwards}
.kh{font-size:27px;font-weight:650;letter-spacing:-.7px}
.ks{margin-top:5px;color:var(--mut);font-size:12px}
.kbk{width:48px;height:48px;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#ccc;transition:transform .3s var(--e),filter .25s}
.kbk:hover{transform:translateY(-2px);filter:brightness(1.25)}
.kbk:active{transform:scale(.93)}
.kb{height:calc(100% - 72px);display:grid;grid-template-columns:300px 1fr;gap:16px;animation:up .7s var(--e) .1s backwards}
.kc{min-height:0;padding:18px;border-radius:22px;background:linear-gradient(135deg,rgba(255,255,255,.065),rgba(255,255,255,.025));border:1px solid var(--bd);box-shadow:inset 0 1px 0 rgba(255,255,255,.035),0 8px 30px rgba(0,0,0,.13)}
.kl{overflow-y:auto}
.kv,.kvm{position:relative;perspective:900px;overflow:hidden;border-radius:16px;background:rgba(255,255,255,.03)}
.kv,.kv *,.kvm,.kvm *{cursor:grab}
.kv{height:330px}
.kvm{height:170px;margin-top:14px}
.kn{margin-top:12px;font-size:14px;font-weight:600}
.kvr{margin-top:3px;color:#7f7f7f;font-size:9px;text-transform:uppercase;letter-spacing:.65px}
.ka{display:flex;gap:7px;margin-top:13px}
.bn{height:32px;padding:0 14px;flex:1;display:flex;align-items:center;justify-content:center;border-radius:16px;font-size:10px;font-weight:600;color:#bbb;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07);transition:transform .2s,background .2s,color .2s,border-color .2s}
.bn:hover{background:rgba(255,255,255,.09);color:#fff}
.bn:active{transform:scale(.95)}
.bn.p{color:#fff;background:linear-gradient(135deg,rgba(var(--pr),.85),rgba(var(--pdr),.72));border-color:rgba(var(--plr),.2)}
.bn.p:hover{background:linear-gradient(135deg,rgba(151,64,230,.95),rgba(128,43,202,.82))}
.bn.d:hover{color:#ef8585;background:rgba(220,70,70,.1);border-color:rgba(220,70,70,.18)}
.bn.on{color:#fff;background:rgba(var(--pr),.35);border-color:rgba(var(--plr),.35)}
.kct{margin-top:18px;color:#8a8a92;font-size:9px;letter-spacing:1.2px;text-transform:uppercase}
.kcp{display:flex;flex-wrap:wrap;gap:8px;margin-top:8px}
.kcc{width:46px;height:62px;display:flex;align-items:center;justify-content:center;border-radius:12px;color:#888;font-size:9px;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.07);transition:transform .25s var(--e),border-color .25s,box-shadow .25s}
.kcc:hover{transform:translateY(-2px)}
.kcc.on{border-color:var(--pl);box-shadow:0 0 14px rgba(var(--pr),.35)}
.kcc canvas{height:48px;width:auto;image-rendering:pixelated}
.kr{display:flex;flex-direction:column}
.krt{display:flex;align-items:center;justify-content:space-between;margin-bottom:14px;font-size:13px;font-weight:600}
.krt .bn{flex:none}
.kg{flex:1;min-height:0;overflow-y:auto;display:grid;grid-template-columns:repeat(auto-fill,minmax(200px,1fr));gap:12px;align-content:start;padding:3px 3px 20px 1px}
.ki{padding:14px;border-radius:18px;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.065);animation:up .5s var(--e) backwards;transition:transform .3s var(--e),background .25s}
.ki:hover{transform:translateY(-3px);background:rgba(255,255,255,.065)}
.ki.on{border-color:var(--pl);background:rgba(var(--pr),.12);box-shadow:0 0 14px rgba(var(--pr),.3)}
.ki,.ki .kr2,.ki .kr2 *{cursor:pointer}
.kr2{display:flex;align-items:center;gap:11px}
.kh8{width:40px;height:40px;flex:none;overflow:hidden;border-radius:10px;background:rgba(255,255,255,.05)}
.kh8 canvas{width:100%;height:100%;display:block;image-rendering:pixelated}
.kin{min-width:0;flex:1}
.kin b{display:block;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-size:12px}
.ke{grid-column:1/-1;padding:60px 10px;text-align:center;color:#777;font-size:11px;line-height:1.6}
.klock{display:none;grid-column:1/-1;align-items:center;justify-content:center;text-align:center;color:#999;font-size:12px}
.locked .kl,.locked .kr{display:none}
.locked .klock{display:flex}
.md{position:fixed;inset:0;z-index:150;display:flex;align-items:center;justify-content:center;background:rgba(10,10,10,.42);-webkit-backdrop-filter:blur(calc(8px*var(--bk,1)));backdrop-filter:blur(calc(8px*var(--bk,1)));opacity:0;visibility:hidden;pointer-events:none;transition:opacity .3s,visibility 0s .3s}
.md.show{opacity:1;visibility:visible;pointer-events:auto;transition:opacity .3s,visibility 0s}
.mb{width:330px;padding:22px;border-radius:24px;background:linear-gradient(135deg,rgba(45,45,45,.92),rgba(25,25,25,.86));border:1px solid rgba(255,255,255,.1);box-shadow:0 30px 90px rgba(0,0,0,.45),inset 0 1px 0 rgba(255,255,255,.06);transform:scale(.9) translateY(10px);transition:transform .5s var(--e)}
.md.show .mb{transform:none}
.mt{font-size:15px;font-weight:600}
.mi{width:100%;height:42px;margin-top:14px;padding:0 16px;color:#fff;outline:none;border-radius:21px;background:rgba(255,255,255,.055);border:1px solid rgba(255,255,255,.08);font:inherit;font-size:12px;transition:border-color .2s,background .2s}
.mi:focus{background:rgba(255,255,255,.075);border-color:rgba(var(--pr),.6)}
.mi::placeholder{color:#686868}
.sg{display:flex;gap:8px;margin-top:12px}
.sg .bn{height:36px;border-radius:18px;font-size:11px}
@media(max-width:800px){.kb{grid-template-columns:1fr;overflow-y:auto}}
body.opaque .kc{background:rgba(var(--sf2r),var(--sa,.97));box-shadow:none}
body.opaque .ki,body.opaque .ki:hover{background:rgba(var(--sf2r),var(--sa,.97))}
body.perf .ki{animation:none}
body.opaque .ki.on{background:rgba(var(--pr),.25)}
body.opaque .mb{background:rgba(var(--sfr),max(var(--sa,.97),.85))}
body.opaque .md{background:rgba(10,10,10,.75)}
body.perf .kt,body.perf .kb{animation:none}
</style>
</head>
<body>
<div class="page" id="sk">
<div class="hd">
<div style="display:flex;align-items:flex-start;gap:14px"><div style="width:42px;height:42px;flex:none"></div><div class="kt"><div class="kh" data-t="Skins.Title">Skins</div><div class="ks" data-t="Skins.Subtitle">Manage your skin and cape</div></div></div>

</div>
<div class="kb">
<div class="kc kl">
<div class="kv" id="kcv"></div>
<div class="kn" id="kn"></div>
<div class="kvr" id="kvr"></div>
<div class="ka" id="ksa"><button class="bn p" onclick="sk.saveCur()" data-t="Skins.SaveToLibrary">Save to library</button></div>
<div class="kct" data-t="Skins.Capes">Capes</div>
<div class="kcp" id="kcp"></div>
</div>
<div class="kc kr">
<div class="krt"><div data-t="Skins.Library">Saved skins</div><button class="bn p" onclick="sk.upload()" data-t="Skins.Upload">Upload skin</button></div>
<div class="kg" id="kg"></div>
</div>
<div class="kc klock"><div id="klt"></div></div>
</div>
</div>
<div class="md" id="md"><div class="mb">
<div class="mt" data-t="Skins.ModalTitle">Skin details</div>
<div class="kvm" id="kmc"></div>
<input class="mi" id="kmn" maxlength="32" autocomplete="off" spellcheck="false" onkeydown="if(event.key==='Enter')sk.msave()">
<div class="sg"><button class="bn" id="kvc" onclick="sk.mv('classic')" data-t="Skins.Classic">Classic</button><button class="bn" id="kvs" onclick="sk.mv('slim')" data-t="Skins.Slim">Slim</button></div>
<div class="kcp" id="kmcp" style="justify-content:center"></div>
<div class="sg"><button class="bn" onclick="sk.closeM()" data-t="Skins.Cancel">Cancel</button><button class="bn" onclick="sk.msave()" data-t="Skins.Save">Save</button><button class="bn p" onclick="sk.mapply()" data-t="Skins.Apply">Apply</button></div>
</div></div>
%%OVERLAYS%%
<script>
%%BASE_JS%%
(function(){
const D={
"Skins.Title":"Skins","Skins.Subtitle":"Manage your skin and cape","Skins.SaveToLibrary":"Save to library","Skins.Capes":"Capes","Skins.NoCape":"None","Skins.Cape":"Cape","Skins.Library":"Saved skins","Skins.Upload":"Upload skin","Skins.Empty":"No saved skins yet. Upload a skin or save your current one.","Skins.Apply":"Apply","Skins.Delete":"Delete","Skins.Classic":"Classic","Skins.Slim":"Slim","Skins.NameHolder":"Skin name","Skins.Save":"Save","Skins.Cancel":"Cancel","Skins.ModalTitle":"Skin details","Skins.Locked":"A Microsoft account is required to manage skins."
};
const K=Object.keys(D);
let i18n={},cur=null,capes=[],lib=[],st=null,vr="classic",mc="",capeIm=null,pv=null,shown=0;
const capeOf=id=>id?capes.find(c=>c.id===id):null;
const capeName=c=>c?(c.alias||"").replace(/_/g," ").toLowerCase().replace(/\b\w/g,x=>x.toUpperCase())||T("Skins.Cape"):T("Skins.NoCape");
async function capeThumb(c,png){
const im=await img(png);
if(!im||!c)return;
const f=im.width/64;
c.width=10;c.height=16;
const x=c.getContext("2d");
x.imageSmoothingEnabled=false;
x.drawImage(im,f,f,10*f,16*f,0,0,10,16)
}
const T=k=>i18n[k]||D[k]||k;
const img=s=>new Promise(r=>{if(!s)return r(null);const i=new Image();i.onload=()=>r(i);i.onerror=()=>r(null);i.src=s});
function face(im,sx,sy,w,h,dw,dh,s,tf){
const f=Math.max(1,Math.floor(im.width/64)),c=document.createElement("canvas");
c.width=w*f;c.height=h*f;
c.getContext("2d").drawImage(im,sx*f,sy*f,w*f,h*f,0,0,w*f,h*f);
c.style.cssText=`position:absolute;left:50%;top:50%;width:${dw*s}px;height:${dh*s}px;margin:${-dh*s/2}px 0 0 ${-dw*s/2}px;image-rendering:pixelated;backface-visibility:hidden;transform:${tf}`;
return c
}
function box(im,u,v,w,h,d,g,cx,cy,s,cz=0){
const b=document.createElement("div"),W=w+g,H=h+g,D=d+g;
b.style.cssText=`position:absolute;left:50%;top:50%;width:0;height:0;transform-style:preserve-3d;transform:translate3d(${cx*s}px,${cy*s}px,${cz*s}px)`;
const f=(sx,sy,fw,fh,dw,dh,tf)=>b.appendChild(face(im,sx,sy,fw,fh,dw,dh,s,tf));
f(u+d,v+d,w,h,W,H,`translateZ(${D*s/2}px)`);
f(u+2*d+w,v+d,w,h,W,H,`rotateY(180deg) translateZ(${D*s/2}px)`);
f(u,v+d,d,h,D,H,`rotateY(-90deg) translateZ(${W*s/2}px)`);
f(u+d+w,v+d,d,h,D,H,`rotateY(90deg) translateZ(${W*s/2}px)`);
f(u+d,v,w,d,W,D,`rotateX(90deg) translateZ(${H*s/2}px)`);
f(u+d+w,v,w,d,W,D,`rotateX(-90deg) translateZ(${H*s/2}px)`);
return b
}
function rot(h){if(h._m)h._m.style.transform=`rotateX(${h._x}deg) rotateY(${h._y}deg)`}
function drag(h){
let d=null;
h.addEventListener("mousedown",e=>{d=[e.clientX,e.clientY];e.preventDefault()});
window.addEventListener("mouseup",()=>d=null);
window.addEventListener("mousemove",e=>{
if(!d)return;
h._y+=(e.clientX-d[0])*.6;
h._x=Math.max(-70,Math.min(70,h._x-(e.clientY-d[1])*.6));
d=[e.clientX,e.clientY];
rot(h)
});
h.addEventListener("dblclick",()=>{h._x=-10;h._y=-30;rot(h)})
}
function mount(h,im,slim,s,cape){
if(h._x===undefined){h._x=-10;h._y=-30;drag(h)}
h.innerHTML="";
h._m=null;
if(!im)return;
const nw=im.height>=im.width,a=slim?3:4;
const m=document.createElement("div");
m.style.cssText="position:absolute;left:50%;top:50%;width:0;height:0;transform-style:preserve-3d";
const add=(...p)=>m.appendChild(box(im,...p,s));
add(0,0,8,8,8,0,0,-12);
add(32,0,8,8,8,1,0,-12);
add(16,16,8,12,4,0,0,-2);
if(nw)add(16,32,8,12,4,.5,0,-2);
add(40,16,a,12,4,0,-4-a/2,-2);
if(nw)add(40,32,a,12,4,.5,-4-a/2,-2);
add(nw?32:40,nw?48:16,a,12,4,0,4+a/2,-2);
if(nw)add(48,48,a,12,4,.5,4+a/2,-2);
add(0,16,4,12,4,0,-2,10);
if(nw)add(0,32,4,12,4,.5,-2,10);
add(nw?16:0,nw?48:16,4,12,4,0,2,10);
if(nw)add(0,48,4,12,4,.5,2,10);
if(cape&&cape.width>=64){
const cb=box(cape,0,0,10,16,1,0,0,0,s,-3);
cb.style.transform+=" rotateY(180deg)";
m.appendChild(cb)
}
h.appendChild(m);
h._m=m;
rot(h)
}
function head(c,im){
c.width=c.height=8;
const x=c.getContext("2d");
x.imageSmoothingEnabled=false;
if(!im)return;
x.drawImage(im,8,8,8,8,0,0,8,8);
x.drawImage(im,40,8,8,8,0,0,8,8)
}
function texts(){
document.querySelectorAll("[data-t]").forEach(e=>e.textContent=T(e.dataset.t));
$("kmn").placeholder=T("Skins.NameHolder");
txt("klt",T("Skins.Locked"))
}
async function showCur(){
if(!cur)return;
const tk=++shown;
const sv=pv?lib.find(x=>x.id===pv):null;
const s=cur.skin;
const ac=sv&&sv.cape!=null?capeOf(sv.cape):capes.find(c=>c.active);
const ci=ac?await img(ac.png):null;
const si=sv?await img(sv.png):s?await img(s.png):null;
if(tk!==shown)return;
capeIm=ci;
const v=sv?sv.variant:s?s.variant:"";
txt("kn",sv?sv.name:cur.name);
txt("kvr",v?T(v==="slim"?"Skins.Slim":"Skins.Classic"):"");
$("ksa").style.display=sv?"none":"";
mount($("kcv"),si,v==="slim",8,capeIm);
renderCapes()
}
async function renderCapes(){
const h=$("kcp"),any=capes.some(c=>c.active);
h.innerHTML=`<button class="kcc${any?"":" on"}" onclick="sk.cape('')">${esc(T("Skins.NoCape"))}</button>`+capes.map((c,i)=>`<button class="kcc${c.active?" on":""}" onclick="sk.cape('${esc(c.id)}')"><canvas id="kc${i}"></canvas></button>`).join("");
for(let i=0;i<capes.length;i++)await capeThumb($("kc"+i),capes[i].png)
}
async function renderMCapes(){
const h=$("kmcp");
if(!capes.length){h.innerHTML="";h.style.display="none";return}
h.style.display="";
h.innerHTML=`<button class="kcc${mc?"":" on"}" onclick="sk.mcape('')">${esc(T("Skins.NoCape"))}</button>`+capes.map((c,i)=>`<button class="kcc${c.id===mc?" on":""}" title="${esc(capeName(c))}" onclick="sk.mcape('${esc(c.id)}')"><canvas id="kmc${i}"></canvas></button>`).join("");
for(let i=0;i<capes.length;i++)await capeThumb($("kmc"+i),capes[i].png)
}
async function renderLib(){
const g=$("kg");
if(!lib.length){g.innerHTML=`<div class="ke">${esc(T("Skins.Empty"))}</div>`;return}
g.innerHTML=lib.map((s,i)=>`<div class="ki${s.id===pv?" on":""}" data-id="${esc(s.id)}" onclick="sk.pick('${esc(s.id)}')" style="animation-delay:${i*40}ms"><div class="kr2"><div class="kh8"><canvas id="kh${i}"></canvas></div><div class="kin"><b>${esc(s.name)}</b><div class="kvr">${esc(T(s.variant==="slim"?"Skins.Slim":"Skins.Classic"))}${s.cape!=null?" · "+esc(capeOf(s.cape)?capeName(capeOf(s.cape)):s.cape?T("Skins.Cape"):T("Skins.NoCape")):""}</div></div></div><div class="ka"><button class="bn p" onclick="event.stopPropagation();sk.use('${esc(s.id)}')">${esc(T("Skins.Apply"))}</button><button class="bn d" onclick="event.stopPropagation();sk.del('${esc(s.id)}')">${esc(T("Skins.Delete"))}</button></div></div>`).join("");
for(let i=0;i<lib.length;i++){const c=$("kh"+i);if(c)head(c,await img(lib[i].png))}
}
async function openM(png,name,v){
st={png};
vr=v==="slim"?"slim":"classic";
mc=(capes.find(c=>c.active)||{}).id||"";
$("kmn").value=name||"";
renderMCapes();
setV();
$("md").classList.add("show");
setTimeout(()=>$("kmn").focus(),250)
}
function setV(){
$("kvc").classList.toggle("on",vr==="classic");
$("kvs").classList.toggle("on",vr==="slim");
if(!st)return;
const c=capeOf(mc);
Promise.all([img(st.png),c?img(c.png):null]).then(([im,ci])=>mount($("kmc"),im,vr==="slim",4,ci))
}
function closeM(){$("md").classList.remove("show");st=null}
function mdata(){
const n=$("kmn").value.trim();
if(!n||!st){$("kmn").focus();return null}
const d={name:n.slice(0,32),variant:vr,data:st.png.split(",")[1]};
if(capes.length)d.cape=mc;
return d
}
window.sk={
applyLanguage(d){i18n=(d&&d.strings)||{};texts();showCur();renderLib()},
setProfile(p){$("sk").classList.remove("locked");cur=p;capes=p.capes||[];pv=null;document.querySelectorAll(".ki.on").forEach(e=>e.classList.remove("on"));showCur();renderLib()},
setLibrary(l){lib=l||[];const lost=pv&&!lib.some(x=>x.id===pv);if(lost)pv=null;renderLib();if(lost)showCur()},
pick(id){pv=pv===id?null:id;document.querySelectorAll(".ki").forEach(e=>e.classList.toggle("on",e.dataset.id===pv));showCur()},
locked(){$("sk").classList.add("locked")},
staged(d){openM(d.png,d.name,"classic")},
upload(){send("pick_skin")},
saveCur(){if(cur&&cur.skin)openM(cur.skin.png,cur.name,cur.skin.variant)},
cape(id){send(id?"set_cape":"hide_cape",{id})},
use(id){send("apply_saved",{id})},
del(id){send("delete_saved",{id})},
mv(v){vr=v;setV()},
mcape(id){mc=id;renderMCapes();setV()},
msave(){const d=mdata();if(d){closeM();send("save_skin",d)}},
mapply(){const d=mdata();if(d){closeM();send("apply_skin",d)}},
closeM,
back(){send("back")}
};
// Close only when the press also started on the backdrop: selecting text in the name field and
// releasing outside the panel fires "click" on the backdrop and must not close it.
let mdDown=false;
$("md").addEventListener("mousedown",e=>{mdDown=e.target===$("md")});
$("md").addEventListener("click",e=>{if(mdDown&&e.target===$("md"))closeM();mdDown=false});
document.addEventListener("keydown",e=>{
if(e.key!=="Escape")return;
if($("md").classList.contains("show"))closeM();
else sk.back()
});
window.addEventListener("load",()=>{texts();send("get_state",{keys:K})})
})();
</script>
</body>
</html>
""";
    }
}
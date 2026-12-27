namespace Nelian.Services.UI.HTML
{
    internal static class UiBase
    {
        // the default wallpaper comes from the local server (/app/, cached for a day) instead of base64 in the
        // CSS; the version in the address makes a new launcher show a changed picture at once
        public static readonly string BgUrl = "/app/bg.webp?v=" + Nelian.Helper.BuildInfo.LauncherVersion;

        /// <summary>Browser tooltips (<c>title="..."</c>) give away that the launcher is a web page: this swaps every
        /// title for a data-tip and shows it in the launcher's own tooltip. Included by the shell.</summary>
        public const string Tip = """
<style>
.ntip{position:fixed;left:0;top:0;z-index:2147483000;max-width:300px;padding:5px 9px 6px;border-radius:6px;background:#2c2c2e;border:1px solid rgba(255,255,255,.09);box-shadow:0 8px 16px rgba(0,0,0,.28);color:#fff;font:12px/1.4 "Segoe UI Variable Text","Segoe UI",-apple-system,BlinkMacSystemFont,"SF Pro Text","Ubuntu","Cantarell","Noto Sans",sans-serif;white-space:pre-line;pointer-events:none;opacity:0;transition:opacity .1s linear}
.ntip.on{opacity:1}
</style>
<script>
(function(){
let tip=null,cur=null,tm=0;
const hide=()=>{clearTimeout(tm);cur=null;if(tip)tip.classList.remove("on")};
function show(el){
const t=el.getAttribute("data-tip");if(!t||!el.isConnected)return;
if(!tip){tip=document.createElement("div");tip.className="ntip";document.body.appendChild(tip)}
tip.textContent=t;
const r=el.getBoundingClientRect(),w=tip.offsetWidth,h=tip.offsetHeight;
let x=r.left+r.width/2-w/2,y=r.bottom+8;
if(y+h>innerHeight-6)y=r.top-h-8;
x=Math.max(6,Math.min(x,innerWidth-w-6));
tip.style.transform="translate("+Math.round(x)+"px,"+Math.round(Math.max(6,y))+"px)";
tip.classList.add("on")
}
document.addEventListener("mouseover",e=>{
const el=e.target&&e.target.closest?e.target.closest("[title],[data-tip]"):null;
if(el&&el.hasAttribute("title")){const v=el.getAttribute("title");el.removeAttribute("title");if(v)el.setAttribute("data-tip",v);else el.removeAttribute("data-tip")}
if(el===cur)return;
hide();
if(!el||!el.getAttribute("data-tip"))return;
cur=el;tm=setTimeout(()=>{if(cur===el)show(el)},550)
},true);
document.addEventListener("mouseout",e=>{if(cur&&!(e.relatedTarget&&cur.contains(e.relatedTarget)))hide()},true);
["mousedown","wheel","keydown","blur"].forEach(t=>addEventListener(t,hide,true));
})();
</script>
""";
    }
}
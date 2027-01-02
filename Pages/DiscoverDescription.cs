namespace Nelian.Pages;

/// <summary>
/// The Discover project description: the old page's Markdown renderer and DOM sanitizer (md, mdInline, clean),
/// unchanged, in an HtmlView. C# posts { body, empty }; links come back as { open } (the HtmlView's Message).
/// Modrinth bodies are untrusted: the HtmlView is same-origin, so everything goes through clean().
/// </summary>
internal static class DiscoverDescription
{
    public const string Html = """
<style>
:root{--tx:#fff;--mut:#9f9fa6;--pu:#6f5fd0;--pl:#a59af0;--pr:111,95,208;--plr:165,154,240;--sf2r:44,44,44;--bd:rgba(255,255,255,.075);--e:cubic-bezier(0,0,0,1)}
html,body{margin:0;background:transparent;color:#ddd;font:13px/1.6 "Segoe UI Variable Text","Segoe UI",-apple-system,BlinkMacSystemFont,system-ui,sans-serif;-webkit-font-smoothing:antialiased}
body{padding:0 8px 24px 0;--ac:var(--pl)}
::-webkit-scrollbar{width:6px;height:6px}::-webkit-scrollbar-button{display:none}
::-webkit-scrollbar-thumb{background:rgba(255,255,255,.16);border-radius:3px;border:2px solid transparent;background-clip:padding-box}
.pse{color:var(--mut);font-size:12px}
.md{padding:18px 22px;border-radius:12px;background:rgba(255,255,255,.035);border:1px solid rgba(255,255,255,.06);-webkit-backdrop-filter:blur(calc(16px*var(--bk,1)));backdrop-filter:blur(calc(16px*var(--bk,1)));font-size:13px;line-height:1.65;color:#d8d8de;overflow-wrap:anywhere}
.md,.md *{user-select:text;-webkit-user-select:text;cursor:auto}
.md h1,.md h2,.md h3,.md h4,.md h5,.md h6{margin:18px 0 8px;color:#fff;font-weight:600;line-height:1.3}
.md h1{font-size:20px}
.md>:first-child{margin-top:0}
.md p{margin:8px 0}
.md a,.md a *{color:var(--ac);text-decoration:none;cursor:default}
.md a:hover{text-decoration:underline}
.md img{max-width:100%;height:auto;border-radius:12px;vertical-align:middle}
.md ul,.md ol{margin:8px 0;padding-left:22px}
.md li{margin:3px 0}
.md code{padding:2px 6px;border-radius:12px;background:rgba(255,255,255,.08);font:12px Consolas,monospace}
.md pre{margin:10px 0;padding:12px 14px;overflow-x:auto;border-radius:12px;background:rgba(0,0,0,.3)}
.md pre code{padding:0;background:none}
.md blockquote{margin:10px 0;padding:4px 14px;border-left:3px solid var(--ac);color:#aaa}
.md hr{margin:16px 0;border:0;border-top:1px solid rgba(255,255,255,.1)}
.md table{display:block;margin:10px 0;overflow-x:auto;border-collapse:collapse}
.md th,.md td{padding:6px 10px;border:1px solid rgba(255,255,255,.1)}
.md summary{font-weight:600;cursor:default}
.md center,.md [align=center]{text-align:center}
body.opaque .box,body.opaque .md,body.opaque .vr{background:rgba(var(--sf2r),var(--sa,.97))}
.cd,.box,.md{background:rgba(var(--sf2r),var(--ga,.5));border:1px solid rgba(255,255,255,.08);-webkit-backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(1.2);backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(1.2)}
.cd,.box,.md{-webkit-backdrop-filter:none;backdrop-filter:none}
</style>
<div class="md" id="d"></div>
<script>
// the launcher's colours (accent, theme, transparency) live on the page this frame is in
(()=>{try{
const b=parent.document.body,sync=()=>{const c=parent.getComputedStyle(b);["--pu","--pl","--pr","--plr","--sfr","--sf2r","--ga","--sa","--bk"].forEach(k=>{const v=c.getPropertyValue(k).trim();if(v)document.documentElement.style.setProperty(k,v)})};
sync();new parent.MutationObserver(sync).observe(b,{attributes:true,attributeFilter:["style"]});
}catch(e){}})();
const ESC={"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"};
const escH=s=>String(s==null?"":s).replace(/[&<>"']/g,c=>ESC[c]);
function mdInline(s){
const codes=[];
s=s.replace(/`([^`]+)`/g,(m,c)=>{codes.push(c);return"\u0000"+(codes.length-1)+"\u0000"});
s=s.replace(/!\[([^\]]*)\]\(\s*<?([^)\s>]+)>?(?:\s+"[^"]*")?\s*\)/g,(m,a,u)=>'<img alt="'+escH(a)+'" src="'+escH(u)+'">');
s=s.replace(/\[([^\]]+)\]\(\s*<?([^)\s>]+)>?(?:\s+"[^"]*")?\s*\)/g,(m,x,u)=>'<a href="'+escH(u)+'">'+x+"</a>");
s=s.replace(/<(https?:\/\/[^>\s]+)>/g,(m,u)=>'<a href="'+escH(u)+'">'+escH(u)+"</a>");
s=s.replace(/(^|[\s(])(https?:\/\/[^\s<)"']+)/g,(m,p,u)=>p+'<a href="'+escH(u)+'">'+escH(u)+"</a>");
s=s.replace(/\*\*([^*]+)\*\*/g,"<strong>$1</strong>").replace(/(^|[\s(])__([^_]+)__(?=[\s).,!?:;]|$)/g,"$1<strong>$2</strong>");
s=s.replace(/(^|[^*\w])\*([^*\s][^*]*?)\*(?!\*)/g,"$1<em>$2</em>");
s=s.replace(/(^|[\s(])_([^_\s][^_]*?)_(?=[\s).,!?:;]|$)/g,"$1<em>$2</em>");
s=s.replace(/~~([^~]+)~~/g,"<del>$1</del>");
return s.replace(/\u0000(\d+)\u0000/g,(m,i)=>"<code>"+escH(codes[i])+"</code>")
}
function md(src){
const L=String(src||"").replace(/\r\n?/g,"\n").split("\n"),out=[];
let i=0,para=[];
const flush=()=>{if(para.length){out.push("<p>"+mdInline(para.join(" "))+"</p>");para=[]}};
const list=()=>{
const items=[];
while(i<L.length){
const l=L[i],m=/^(\s*)([-*+]|\d+[.)])\s+(.*)$/.exec(l);
if(m){items.push({ind:m[1].replace(/\t/g,"    ").length,ord:/\d/.test(m[2]),t:m[3]});i++;continue}
if(l.trim()&&/^\s{2,}/.test(l)&&items.length){items[items.length-1].t+=" "+l.trim();i++;continue}
break
}
let h="";const st=[];
for(const it of items){
while(st.length&&it.ind<st[st.length-1].ind)h+="</li></"+st.pop().tag+">";
const top=st[st.length-1];
if(!top||it.ind>top.ind){const tag=it.ord?"ol":"ul";st.push({ind:it.ind,tag});h+="<"+tag+"><li>"}else h+="</li><li>";
h+=mdInline(it.t.replace(/^\[ \]\s/,"☐ ").replace(/^\[x\]\s/i,"☑ "))
}
while(st.length)h+="</li></"+st.pop().tag+">";
out.push(h)
};
const row=l=>l.trim().replace(/^\|/,"").replace(/\|$/,"").split("|").map(c=>c.trim());
while(i<L.length){
const l=L[i];let m;
const f=/^\s*(```|~~~)/.exec(l);
if(f){flush();const buf=[];i++;while(i<L.length&&!L[i].trim().startsWith(f[1])){buf.push(L[i]);i++}i++;out.push("<pre><code>"+escH(buf.join("\n"))+"</code></pre>");continue}
if(!l.trim()){flush();i++;continue}
if((m=/^\s{0,3}(#{1,6})\s+(.*?)\s*#*\s*$/.exec(l))){flush();out.push("<h"+m[1].length+">"+mdInline(m[2])+"</h"+m[1].length+">");i++;continue}
if(/^\s{0,3}([-*_])(\s*\1){2,}\s*$/.test(l)){flush();out.push("<hr>");i++;continue}
if(/^\s*>/.test(l)){flush();const buf=[];while(i<L.length&&/^\s*>/.test(L[i])){buf.push(L[i].replace(/^\s*>\s?/,""));i++}out.push("<blockquote>"+md(buf.join("\n"))+"</blockquote>");continue}
if(/^\s*([-*+]|\d+[.)])\s+/.test(l)){flush();list();continue}
if(/^\s*\|.*\|\s*$/.test(l)&&i+1<L.length&&/^\s*\|?\s*:?-{2,}/.test(L[i+1])){
flush();const hd=row(l);i+=2;
let h="<table><thead><tr>"+hd.map(c=>"<th>"+mdInline(c)+"</th>").join("")+"</tr></thead><tbody>";
while(i<L.length&&/^\s*\|/.test(L[i])){h+="<tr>"+row(L[i]).map(c=>"<td>"+mdInline(c)+"</td>").join("")+"</tr>";i++}
out.push(h+"</tbody></table>");continue
}
if(/^\s*<\/?[a-zA-Z!]/.test(l)){flush();out.push(mdInline(l));i++;continue}
para.push(l.trim());i++
}
flush();
return out.join("\n")
}
const OKT=new Set("a,abbr,b,blockquote,br,center,code,del,details,div,em,font,h1,h2,h3,h4,h5,h6,hr,i,img,kbd,li,ol,p,pre,s,small,span,strong,sub,summary,sup,table,tbody,td,tfoot,th,thead,tr,u,ul".split(","));
const DROPT=new Set(["SCRIPT","STYLE","OBJECT","EMBED","FORM","INPUT","BUTTON","TEXTAREA","SELECT","LINK","META","SVG","MATH","VIDEO","AUDIO","SOURCE","NOSCRIPT","TEMPLATE","TITLE","HEAD","BASE","FRAME","FRAMESET"]);
const OKA=["alt","title","width","height","align","colspan","rowspan","open"];
function clean(html){
const doc=new DOMParser().parseFromString("<!DOCTYPE html><body>"+html+"</body>","text/html");
const walk=n=>{[...n.childNodes].forEach(c=>{
if(c.nodeType===3)return;
if(c.nodeType!==1){c.remove();return}
const tg=c.tagName;
if(tg==="IFRAME"){
const yt=/youtube(?:-nocookie)?\.com\/embed\/([\w-]+)/.exec(c.getAttribute("src")||"");
if(yt){const a=doc.createElement("a");a.setAttribute("href","https://www.youtube.com/watch?v="+yt[1]);a.textContent="▶ YouTube";c.replaceWith(a)}else c.remove();
return
}
if(DROPT.has(tg)){c.remove();return}
walk(c);
if(!OKT.has(tg.toLowerCase())){c.replaceWith(...c.childNodes);return}
[...c.attributes].forEach(a=>{
const k=a.name.toLowerCase(),v=a.value.trim();
if(k==="href"){if(!/^(https?:|#)/i.test(v))c.removeAttribute(a.name)}
else if(k==="src"){if(!/^https?:/i.test(v))c.removeAttribute(a.name)}
else if(!OKA.includes(k)||((k==="width"||k==="height")&&!/^\d+%?$/.test(v)))c.removeAttribute(a.name)
});
if(tg==="IMG"){c.setAttribute("loading","lazy");c.setAttribute("referrerpolicy","no-referrer");c.onerror=()=>c.remove()}
})};
walk(doc.body);
const f=document.createDocumentFragment();
[...doc.body.childNodes].forEach(n=>f.append(document.importNode(n,true)));
f.querySelectorAll("img").forEach(im=>im.onerror=()=>im.remove());
// without a real href the browser neither shows the address in its corner nor opens a window of its own (middle click)
f.querySelectorAll("a[href]").forEach(a=>{a.dataset.to=a.getAttribute("href");a.removeAttribute("href");a.tabIndex=0;a.setAttribute("role","link")});
return f
}
function show(m){
const d=document.getElementById("d");d.replaceChildren();
if(m&&m.body&&m.body.trim())d.append(clean(md(m.body)));
else{const p=document.createElement("div");p.className="pse";p.textContent=(m&&m.empty)||"";d.append(p)}
scrollTo(0,0)
}
// links leave the launcher only through C# (it asks first); in-page anchors just scroll
const follow=e=>{
const a=e.target.closest("a");if(!a)return;
e.preventDefault();
const h=a.dataset.to||"";
if(h.startsWith("#")){const t=document.getElementById(h.slice(1))||document.getElementsByName(h.slice(1))[0];if(t)t.scrollIntoView();return}
if(/^https?:/i.test(h))nelian.post({open:h})
};
document.addEventListener("click",follow);
document.addEventListener("keydown",e=>{if(e.key==="Enter")follow(e)});
nelian.onMessage(show);
</script>
""";
}

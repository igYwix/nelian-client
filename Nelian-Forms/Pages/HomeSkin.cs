namespace Nelian.Pages;

/// <summary>
/// The Home page's 3D character: the old page's canvas renderer (wk*, M3) unchanged, in an HtmlView inside the
/// player card. C# posts the setWalker data { skin, cape, variant }; the head follows the mouse over the whole page.
/// </summary>
internal static class HomeSkin
{
    public const string Html = """
<style>
html,body{margin:0;height:100%;overflow:hidden;background:transparent}
body.leaving .home,body.leaving .walker{opacity:0;transition:opacity .15s linear}
.wks{position:absolute;left:-58px;top:116px;width:116px;height:24px;border-radius:50%;background:radial-gradient(closest-side,rgba(0,0,0,.5),rgba(0,0,0,0))}
.walker{position:fixed;left:0;top:0;width:0;height:0;z-index:3;pointer-events:none;opacity:0;transition:opacity .3s linear}
.walker.on{opacity:1}
.walker{position:absolute}
</style>
<div class="walker" id="walker"></div>
<script>
const $=id=>document.getElementById(id);
const HOST_LX=(()=>{try{return parent.document.documentElement.getAttribute("data-os")==="linux"}catch(e){return/Linux/.test(navigator.userAgent)}})();
const no3d=()=>{try{return parent.document.body.classList.contains("no3d")}catch(e){return false}};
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
const WK_LX=HOST_LX;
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
// the cape is always behind the body: drawn over it when seen from the back, under it from the front (sorting its long
// faces by distance let the legs cover its lower half)
const zb=n==="cape"?(root[10]*d<-2.5*WK.s?1e6:-1e6):0;
// ...but the head's outer layer reaches further back and lower than the cape's top: seen from behind, the layer's back goes
// over the cape, and the whole head too unless we look up from below (faces: 0 front, 1 back, 2-3 sides, 4 top, 5 bottom)
const over=n==="hd"&&root[10]*d<-2.5*WK.s,above=over&&root[9]*d<-7.5*WK.s;
for(const b of L.boxes){
const bm=M3.mul(lm,b.m);
for(let i=0;i<6;i++){
const fc=b.faces[i],zc=over&&(above||i===1&&b===L.boxes[1])?2e6:zb;
const m=M3.mul(bm,fc.m),hw=fc.w/2,hh=fc.h/2;
const a=M3.ap(m,-hw,-hh,0),b2=M3.ap(m,hw,-hh,0),c=M3.ap(m,hw,hh,0),e=M3.ap(m,-hw,hh,0);
const A=pr(a),B=pr(b2),C=pr(c),E=pr(e);
if((B[0]-A[0])*(C[1]-A[1])-(B[1]-A[1])*(C[0]-A[0])<=0)continue;
list.push({z:a[2]+b2[2]+c[2]+e[2]+zc,fc,A,B,C,E})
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
// the frame is the space in the player card above the name: stand at the bottom centre
const h=Math.min(Math.max((innerHeight-36)*.9,140),340);
const sc=h/(32*WK.s);
return{x:innerWidth/2,y:innerHeight-18-16*WK.s*sc,sc}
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
const onMove=(e,r)=>{
if(wk.stage!==4||!wk.ready||no3d())return;
fl.x=e.clientX-(r?r.left:0);fl.y=e.clientY-(r?r.top:0);
if(!fl.raf)fl.raf=requestAnimationFrame(wkFollowTick)
};
window.addEventListener("mousemove",e=>onMove(e,null));
try{parent.addEventListener("mousemove",e=>onMove(e,frameElement.getBoundingClientRect()))}catch(e){}
window.addEventListener("resize",()=>{if(wk.stage===4)wkSettle(true)});


nelian.onMessage(d=>setWalker(d));
</script>
""";
}

namespace Nelian.Pages;

/// <summary>
/// The Skins page's 3D preview (drag to turn, double-click resets): the old page's canvas renderer (M3, boxFaces, tri,
/// draw, drag, mount) unchanged, in an HtmlView. C# posts { png, slim, scale, cape } (data URIs).
/// </summary>
internal static class SkinPreview
{
    public const string Html = """
<style>
html,body{margin:0;height:100%;overflow:hidden;background:transparent}
#h{position:absolute;inset:0}
</style>
<div id="h"></div>
<script>
const img=s=>new Promise(r=>{if(!s)return r(null);const i=new Image();i.onload=()=>r(i);i.onerror=()=>r(null);i.src=s});
const SK_LX=(()=>{try{return parent.document.documentElement.getAttribute("data-os")==="linux"}catch(e){return/Linux/.test(navigator.userAgent)}})();
const M3={
mul:(A,B)=>{const r=new Array(12);for(let i=0;i<3;i++){for(let j=0;j<3;j++)r[i*4+j]=A[i*4]*B[j]+A[i*4+1]*B[4+j]+A[i*4+2]*B[8+j];r[i*4+3]=A[i*4]*B[3]+A[i*4+1]*B[7]+A[i*4+2]*B[11]+A[i*4+3]}return r},
T:(x,y,z)=>[1,0,0,x,0,1,0,y,0,0,1,z],
RX:d=>{const a=d*Math.PI/180,c=Math.cos(a),s=Math.sin(a);return[1,0,0,0,0,c,-s,0,0,s,c,0]},
RY:d=>{const a=d*Math.PI/180,c=Math.cos(a),s=Math.sin(a);return[c,0,s,0,0,1,0,0,-s,0,c,0]},
ap:(M,x,y,z)=>[M[0]*x+M[1]*y+M[2]*z+M[3],M[4]*x+M[5]*y+M[6]*z+M[7],M[8]*x+M[9]*y+M[10]*z+M[11]],
of:(...l)=>l.reduce((A,B)=>M3.mul(A,B))
};
function boxFaces(im,u,v,w,h,d,g,s){
const f=Math.max(1,Math.floor(im.width/64)),W=w+g,H=h+g,D=d+g,out=[];
const fc=(sx,sy,fw,fh,dw,dh,m)=>{const c=document.createElement("canvas");c.width=fw*f;c.height=fh*f;c.getContext("2d").drawImage(im,sx*f,sy*f,fw*f,fh*f,0,0,fw*f,fh*f);out.push({c,w:dw*s,h:dh*s,m})};
fc(u+d,v+d,w,h,W,H,M3.T(0,0,D*s/2));
fc(u+2*d+w,v+d,w,h,W,H,M3.of(M3.RY(180),M3.T(0,0,D*s/2)));
fc(u,v+d,d,h,D,H,M3.of(M3.RY(-90),M3.T(0,0,W*s/2)));
fc(u+d+w,v+d,d,h,D,H,M3.of(M3.RY(90),M3.T(0,0,W*s/2)));
fc(u+d,v,w,d,W,D,M3.of(M3.RX(90),M3.T(0,0,H*s/2)));
fc(u+d+w,v,w,d,W,D,M3.of(M3.RX(-90),M3.T(0,0,H*s/2)));
return out
}
// one triangle of a face: clip to it (grown by 1px so the halves overlap on the diagonal), draw the face with the affine map
function tri(g,img,p0,p1,p2,ua,ub,va,vb){
const cx=(p0[0]+p1[0]+p2[0])/3,cy=(p0[1]+p1[1]+p2[1])/3;
const o=p=>{const dx=p[0]-cx,dy=p[1]-cy,l=Math.hypot(dx,dy)||1;return[p[0]+dx/l,p[1]+dy/l]};
const q0=o(p0),q1=o(p1),q2=o(p2);
g.save();g.setTransform(1,0,0,1,0,0);
g.beginPath();g.moveTo(q0[0],q0[1]);g.lineTo(q1[0],q1[1]);g.lineTo(q2[0],q2[1]);g.closePath();g.clip();
g.setTransform(ua,ub,va,vb,p0[0],p0[1]);g.drawImage(img,0,0);g.restore()
}
function draw(h){
h._raf=0;
const cv=h._cv,B=h._b;if(!cv||!B)return;
const cw0=h.clientWidth,ch0=h.clientHeight;if(!cw0||!ch0)return;
// Windows/macOS: 2x for smooth edges; Linux paints canvases on the CPU, so screen resolution there
const R=(window.devicePixelRatio||1)*(SK_LX?1:2),cw=Math.round(cw0*R),ch=Math.round(ch0*R);
if(cv.width!==cw||cv.height!==ch){cv.width=cw;cv.height=ch}
const g=cv.getContext("2d");g.setTransform(1,0,0,1,0,0);g.clearRect(0,0,cw,ch);g.imageSmoothingEnabled=false;
const root=M3.mul(M3.RX(h._x),M3.RY(h._y)),P=900,list=[];
const pr=q=>{const k=P/(P-q[2]);return[(q[0]*k+cw0/2)*R,(q[1]*k+ch0/2)*R]};
for(const b of B){const bm=M3.mul(root,b.m);
// the cape is always behind the body: over it when seen from the back, under it from the front
const zb=b.cape?(root[10]*P<-2.5*b.cape?1e6:-1e6):0;
// ...but the head's outer layer reaches further back and lower than the cape's top: seen from behind, the layer's back goes
// over the cape, and the whole head too unless we look up from below (faces: 0 front, 1 back, 2-3 sides, 4 top, 5 bottom)
const over=b.head&&root[10]*P<-2.5*b.head,above=over&&root[9]*P<-7.5*b.head;
for(let i=0;i<6;i++){
const fc=b.faces[i],zc=over&&(above||i===1&&b.layer)?2e6:zb;
const m=M3.mul(bm,fc.m),hw=fc.w/2,hh=fc.h/2;
const a=M3.ap(m,-hw,-hh,0),b2=M3.ap(m,hw,-hh,0),c=M3.ap(m,hw,hh,0),e=M3.ap(m,-hw,hh,0);
const A=pr(a),Bp=pr(b2),C=pr(c),E=pr(e);
if((Bp[0]-A[0])*(C[1]-A[1])-(Bp[1]-A[1])*(C[0]-A[0])<=0)continue;
list.push({z:a[2]+b2[2]+c[2]+e[2]+zc,fc,A,B:Bp,C,E})}}
list.sort((x,y)=>x.z-y.z);
for(const it of list){
const{fc,A,B:Bp,C,E}=it,tw=fc.c.width,th=fc.c.height,gr=.75;
// corners pushed out by .75 canvas px so anti-aliased edges that meet leave no hairline
const Q=[A,Bp,C,E].map((p,k,q)=>{const n1=q[(k+3)%4],n2=q[(k+1)%4],d1x=p[0]-n1[0],d1y=p[1]-n1[1],d2x=p[0]-n2[0],d2y=p[1]-n2[1],l1=Math.hypot(d1x,d1y)||1,l2=Math.hypot(d2x,d2y)||1;return[p[0]+(d1x/l1+d2x/l2)*gr,p[1]+(d1y/l1+d2y/l2)*gr]});
const[a0,b0,c0,e0]=Q;
tri(g,fc.c,a0,b0,c0,(b0[0]-a0[0])/tw,(b0[1]-a0[1])/tw,(c0[0]-b0[0])/th,(c0[1]-b0[1])/th);
tri(g,fc.c,a0,c0,e0,(c0[0]-e0[0])/tw,(c0[1]-e0[1])/tw,(e0[0]-a0[0])/th,(e0[1]-a0[1])/th)
}
}
// at most one redraw per frame while dragging
function rot(h){if(h._b&&!h._raf)h._raf=requestAnimationFrame(()=>draw(h))}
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
if(h._x===undefined){h._x=-10;h._y=-30;drag(h);if(window.ResizeObserver)new ResizeObserver(()=>rot(h)).observe(h)}
h.innerHTML="";
h._b=null;h._cv=null;
if(!im)return;
const nw=im.height>=im.width,a=slim?3:4,B=[];
// box(u,v,w,h,d,grow,cx,cy[,cz]) in skin pixels, same layout as before
const add=(u,v,w,hh,d,g,cx,cy,cz=0)=>B.push({faces:boxFaces(im,u,v,w,hh,d,g,s),m:M3.T(cx*s,cy*s,cz*s)});
add(0,0,8,8,8,0,0,-12);
add(32,0,8,8,8,1,0,-12);
B[0].head=B[1].head=s;B[1].layer=true;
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
if(cape&&cape.width>=64)B.push({cape:s,faces:boxFaces(cape,0,0,10,16,1,0,s),m:M3.mul(M3.T(0,0,-3*s),M3.RY(180))});
const cv=document.createElement("canvas");
cv.style.cssText="position:absolute;inset:0;width:100%;height:100%";
h.appendChild(cv);
h._cv=cv;h._b=B;
draw(h)
}

let tok=0;
nelian.onMessage(async d=>{
const t=++tok,h=document.getElementById("h");
const[im,cp]=await Promise.all([img(d&&d.png),img(d&&d.cape)]);
if(t!==tok)return;
mount(h,im,!!(d&&d.slim),(d&&d.scale)||8,cp)
});
</script>
""";
}

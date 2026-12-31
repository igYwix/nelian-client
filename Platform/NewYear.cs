using System.Globalization;

namespace Nelian.Platform
{
    /// <summary>
    /// New Year's Eve: the last ten seconds are counted down over the whole window, then the new year appears with
    /// fireworks. It lives in the shell, above the page iframes, so it runs on every page; it never takes a click.
    /// The time is the PC's own clock (nothing is asked online).
    /// <c>NELIAN_NEWYEAR=&lt;seconds&gt;</c> makes midnight come that many seconds after the window loads, for testing.
    /// </summary>
    internal static class NewYear
    {
        /// <summary>Style and script for the end of the shell document.</summary>
        public static string Block => Template.Replace("%%NYTEST%%", TestSeconds().ToString(CultureInfo.InvariantCulture));

        private static int TestSeconds() =>
            int.TryParse(Environment.GetEnvironmentVariable("NELIAN_NEWYEAR"), NumberStyles.None, CultureInfo.InvariantCulture, out int s) ? s : 0;

        private const string Template = """
<style>
#ny{position:absolute;left:0;right:0;bottom:0;top:var(--tb);z-index:29;overflow:hidden;pointer-events:none;background:rgba(0,0,0,.55);opacity:0;transition:opacity .6s ease}
#ny.in{opacity:1}
#ny.end{opacity:0;transition-duration:1.2s}
#ny canvas{position:absolute;left:0;top:0;width:100%;height:100%}
#ny b{position:absolute;left:0;right:0;top:50%;margin-top:-.5em;text-align:center;white-space:nowrap;font:300 clamp(120px,30vh,260px)/1 "Segoe UI Variable Display","Segoe UI",-apple-system,BlinkMacSystemFont,"SF Pro Display","Ubuntu","Cantarell","Noto Sans",sans-serif;font-variant-numeric:tabular-nums;color:#ffdf94;text-shadow:0 0 22px rgba(255,205,96,.34),0 0 70px rgba(255,190,64,.2);will-change:transform,opacity;animation:nyin .28s cubic-bezier(0,0,0,1) both}
#ny b.out{animation:nyout .2s linear both}
#ny b.yr{font-weight:400;animation-duration:.7s}
@keyframes nyin{from{opacity:0;transform:scale(.94)}}
@keyframes nyout{to{opacity:0}}
</style>
<script>
(function(){
const COUNT=10000,SHOW=11000,FADE=1200,LATE=60000,TEST=%%NYTEST%%;
const midnight=t=>new Date(new Date(t-LATE).getFullYear()+1,0,1).getTime(); // for the first minute of a year: the midnight that just passed
const shift=TEST?midnight(Date.now())-TEST*1000-Date.now():0,now=()=>Date.now()+shift;
let timer=0,running=false,done=0;
// short steps, not one long timeout: the PC may sleep or its clock may be changed in between
function arm(){
clearTimeout(timer);
if(running)return;
const t=now(),T=midnight(t),d=T-COUNT-t;
if(d<=0&&T!==done&&!document.hidden){run(T);return}
timer=setTimeout(arm,d>0?Math.min(d,30000):30000)
}
document.addEventListener("visibilitychange",()=>{if(!document.hidden)arm()});

function run(T){
running=true;done=T;
const lite=document.body.classList.contains("perf")||document.documentElement.getAttribute("data-os")==="linux"||matchMedia("(prefers-reduced-motion:reduce)").matches;
const box=document.createElement("div"),cv=document.createElement("canvas"),x=cv.getContext("2d");
box.id="ny";box.setAttribute("aria-hidden","true");box.appendChild(cv);document.body.appendChild(box);
let W=0,H=0;
const size=()=>{const r=lite?1:Math.min(2,devicePixelRatio||1);W=box.clientWidth;H=box.clientHeight;cv.width=W*r;cv.height=H*r;x.setTransform(r,0,0,r,0,0);x.lineCap="round";x.globalCompositeOperation="lighter"};
size();addEventListener("resize",size);
void box.offsetWidth;box.classList.add("in");

const zero=Math.max(T,now()); // opened just after midnight: straight to the year
let shown="",el=null;
function text(s,year){
if(s===shown)return;shown=s;
if(el){const o=el;o.classList.add("out");setTimeout(()=>o.remove(),220)}
el=document.createElement("b");if(year)el.className="yr";el.textContent=s;box.appendChild(el)
}

// ---- fireworks: a rocket flies FLY ms to its point and opens there. Sparks of one group share colour and age,
// so a group is a single path (cheap without a GPU too).
const FLY=900,GOLD="255,208,112",COL=[GOLD,GOLD,"255,240,208","255,166,84","238,132,128","150,196,255"];
const rnd=(a,b)=>a+Math.random()*(b-a),rockets=[],groups=[];
const rocket=(at,px,py,c)=>rockets.push({at,px,py,c:c||COL[Math.random()*COL.length|0],sx:px+rnd(-.05,.05)});
rocket(zero-FLY,.5,.24,GOLD);rocket(zero-FLY+160,.2,.34);rocket(zero-FLY+300,.8,.32);
for(let t=zero+700,i=0;t<zero+SHOW-3200;t+=lite?rnd(650,900):rnd(330,560),i++)rocket(t-FLY,i%2?rnd(.56,.92):rnd(.08,.44),rnd(.14,.5));
function burst(r){
const n=lite?16:38,v=Math.min(W,H)*rnd(.62,.92);
for(let g=0;g<4;g++){
const s=[];
// directions on a sphere, seen from the side: the shell is full, not a ring
for(let i=0;i<n;i++){const a=(i+g/4+rnd(-.3,.3))/n*Math.PI*2,z=rnd(-.95,.95),k=v*Math.sqrt(1-z*z)*rnd(.9,1.04);s.push({x:r.px*W,y:r.py*H,vx:Math.cos(a)*k,vy:Math.sin(a)*k})}
groups.push({s,c:g===3?"255,240,208":r.c,age:0,life:rnd(1.3,1.5)+g*.28})
}
}
function stroke(c,a,w){x.strokeStyle="rgba("+c+","+a.toFixed(3)+")";x.lineWidth=w;x.stroke()}
function sky(t,dt){
x.clearRect(0,0,W,H);
for(let i=rockets.length-1;i>=0;i--){
const r=rockets[i],p=(t-r.at)/FLY;
if(p<0)continue;
if(p>=1){rockets.splice(i,1);if(p<1.5)burst(r);continue}
const at=q=>{const e=1-(1-q)*(1-q);return[(r.sx+(r.px-r.sx)*e)*W,H+(r.py*H-H)*e]},a=at(p),b=at(Math.max(0,p-.09));
x.beginPath();x.moveTo(b[0],b[1]);x.lineTo(a[0],a[1]);stroke(r.c,.75*(1-p*p*.6),2)
}
const drag=Math.exp(-2.1*dt),fall=H*.2*dt;
for(let i=groups.length-1;i>=0;i--){
const g=groups[i];g.age+=dt;
const k=g.age/g.life;
if(k>=1){groups.splice(i,1);continue}
for(const s of g.s){s.vx*=drag;s.vy=s.vy*drag+fall;s.x+=s.vx*dt;s.y+=s.vy*dt}
const a=1-k*k,tail=q=>{x.beginPath();for(const s of g.s){x.moveTo(s.x-s.vx*q,s.y-s.vy*q);x.lineTo(s.x,s.y)}},q=Math.min(g.age,.26);
tail(q);stroke(g.c,a*.26,1.3);
tail(q*.5);stroke(g.c,a*.4,1.5);
tail(.012);if(!lite)stroke(g.c,a*.16,8);stroke(g.c,a,2.3)
}
}

let last=now();
function frame(){
const t=now(),dt=Math.min(.05,Math.max(0,(t-last)/1000));last=t;
if(t>=zero+SHOW||t<T-COUNT-2000){removeEventListener("resize",size);box.remove();running=false;arm();return}
if(t>=zero)text(String(new Date(T).getFullYear()),true);
else text(String(Math.min(COUNT/1000,Math.ceil((zero-t)/1000))));
if(t>=zero+SHOW-FADE)box.classList.add("end");
sky(t,dt);
requestAnimationFrame(frame)
}
frame()
}
arm()
})();
</script>
""";
    }
}

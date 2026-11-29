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
.br{animation:up .7s var(--e) backwards;transition:opacity .4s var(--e),transform .5s var(--e)}
.bt{font-size:26px;font-weight:650;letter-spacing:-.8px}
.bs{margin-top:3px;color:var(--mut);font-size:11px}
.pf{position:relative;width:232px;height:48px;padding:5px 16px 5px 5px;display:flex;align-items:center;gap:11px;overflow:hidden;white-space:nowrap;border-radius:24px;animation:pin .8s var(--e) .1s backwards;transition:width .6s var(--e),padding .6s var(--e),gap .6s var(--e),transform .3s var(--e),filter .25s,opacity .3s}
@keyframes pin{from{opacity:0;transform:translateX(18px)}}
.pf:hover{transform:translateY(-2px);filter:brightness(1.15)}
.pf:active{transform:scale(.97)}
.pf.go{width:48px;padding:0;gap:0;transform:none;filter:none}
.pf.off{opacity:.5;pointer-events:none}
.av{width:38px;height:38px;flex:none;border-radius:50%;overflow:hidden;background:linear-gradient(135deg,var(--pu),var(--pd));transition:opacity .25s,transform .5s var(--e)}
.av img{width:100%;height:100%;object-fit:cover;image-rendering:pixelated}
.pi{min-width:0;flex:1;transition:opacity .2s}
.pname{font-size:12px;font-weight:600;overflow:hidden;text-overflow:ellipsis}
.pstat{margin-top:3px;color:#8a8a92;font-size:9px}
.dot{display:inline-block;width:6px;height:6px;margin-right:5px;border-radius:50%;background:#55c878;box-shadow:0 0 10px rgba(85,200,120,.5);animation:pulse 1.8s ease-in-out 4}
.pf.offline .dot{background:#7a7a82;box-shadow:0 0 8px rgba(122,122,130,.35);animation:none}
@keyframes pulse{0%,100%{opacity:.55;transform:scale(.85)}50%{opacity:1;transform:scale(1)}}
.pf.go .av{opacity:0;transform:scale(.4)}
.pf.go .pi{opacity:0}
.pf .plus{position:absolute;left:50%;top:50%;margin:-9px 0 0 -9px;color:#eee;opacity:0;transform:scale(.3) rotate(-135deg);transition:opacity .3s,transform .6s var(--e)}
.pf.go .plus{opacity:1;transform:none;transition-delay:.15s}
.ct{height:calc(100% - 78px);display:flex;flex-direction:column;justify-content:center;position:relative}
.hero{max-width:700px;transition:opacity .4s var(--e),transform .5s var(--e)}
.hero>*{animation:up .8s var(--e) backwards;animation-delay:calc(var(--i)*90ms + 100ms)}
.hs{color:#999;font-size:11px;font-weight:600;text-transform:uppercase;letter-spacing:1.8px}
.ht{margin-top:8px;font-size:42px;line-height:1.05;font-weight:700;letter-spacing:-1.8px}
.ht span{background:linear-gradient(120deg,#fff,var(--pl),var(--pu));-webkit-background-clip:text;background-clip:text;color:transparent}
.hx{max-width:520px;margin-top:13px;color:#777;font-size:12px;line-height:1.65}
.cs{display:flex;gap:10px;margin-top:25px;position:relative;z-index:4}
.ic{width:18px;height:18px;flex:none;transition:color .25s}
.pbtn .ic{width:15px;height:15px}
.lk{display:grid}
.lk>.pbtn{grid-area:1/1;transition:transform .45s var(--e),opacity .3s,filter .3s,box-shadow .3s,visibility 0s}
.lk>.kill{background:linear-gradient(135deg,#e5484d,#b8343a);border-color:rgba(255,140,140,.25);box-shadow:0 8px 25px rgba(229,72,77,.2),inset 0 1px 0 rgba(255,255,255,.1);opacity:0;visibility:hidden;pointer-events:none;filter:blur(4px);transform:translateY(14px) scale(.9);transition:transform .45s var(--e),opacity .3s,filter .3s,box-shadow .3s,visibility 0s .3s}
body.ingame .lk>.kill{opacity:1;visibility:visible;pointer-events:auto;filter:none;transform:none;transition:transform .45s var(--e),opacity .3s,filter .3s,box-shadow .3s,visibility 0s}
body.ingame .lk>.kill:hover{transform:translateY(-3px);filter:brightness(1.1);box-shadow:0 14px 35px rgba(229,72,77,.3),inset 0 1px 0 rgba(255,255,255,.12)}
body.ingame .lk>#launchButton{opacity:0;visibility:hidden;pointer-events:none;filter:blur(4px);transform:translateY(-14px) scale(.9);transition:transform .45s var(--e),opacity .3s,filter .3s,visibility 0s .3s}
.vs{height:46px;border-radius:23px;width:0;margin-left:-10px;opacity:0;visibility:hidden;pointer-events:none;transform:translateX(-14px) scale(.9);filter:blur(4px);transition:width .55s var(--e),margin .55s var(--e),opacity .3s,transform .55s var(--e),filter .3s,visibility 0s .55s}
.vs.show{width:150px;margin-left:0;opacity:1;visibility:visible;pointer-events:auto;transform:none;filter:none;transition:width .55s var(--e),margin .55s var(--e),opacity .35s .1s,transform .55s var(--e),filter .35s .1s,visibility 0s}
.vs.show.off{opacity:.5;pointer-events:none}
.vs .dd{width:148px;height:44px;border:0;border-radius:23px;background:none}
.vs .dd.hid{display:none}
.ir{display:flex;gap:9px;margin-top:25px;position:relative;z-index:1}
.ca{min-width:150px;padding:12px 15px;border-radius:16px;background:rgba(255,255,255,.035);border:1px solid rgba(255,255,255,.06);backdrop-filter:blur(calc(16px*var(--bk,1)));transition:transform .3s var(--e),background .25s,border-color .25s}
.ca:hover{transform:translateY(-3px);background:rgba(255,255,255,.06);border-color:rgba(255,255,255,.1)}
.il{color:#686868;font-size:8px;text-transform:uppercase;letter-spacing:1px}
.iv{margin-top:5px;font-size:11px;font-weight:600}
.cw{display:grid;transition:opacity .3s}
.cw.off{opacity:.5;pointer-events:none}
.cw>.ca{grid-area:1/1;transition:transform .45s var(--e),opacity .3s,filter .3s,background .25s,border-color .25s,visibility 0s}
.cw>.b,.cw.alt>.a{opacity:0;visibility:hidden;pointer-events:none;filter:blur(4px);transition:transform .45s var(--e),opacity .3s,filter .3s,background .25s,border-color .25s,visibility 0s .3s}
.cw>.b{transform:translateY(12px) scale(.95)}
.cw.alt>.a{transform:translateY(-12px) scale(.95)}
.cw.alt>.b{opacity:1;visibility:visible;pointer-events:auto;filter:none;transform:none;transition:transform .45s var(--e),opacity .3s,filter .3s,background .25s,border-color .25s,visibility 0s}
.cw .b .dd{height:auto;margin-top:5px;padding:0 16px 0 0;border:0;border-radius:0;background:none;font-size:11px;font-weight:600}
.cw .b .dc{right:3px}
.cw .b .dl{left:-15px;right:-15px;top:calc(100% + 14px)}
.status{position:fixed;left:36px;bottom:25px;max-width:450px;color:#777;font-size:10px;opacity:0;transform:translateY(10px);transition:opacity .3s,transform .4s var(--e)}
.status.show{opacity:1;transform:none}
.status.err{color:#e7a0a0}
.particle-canvas{position:fixed;inset:0;width:100%;height:100%;pointer-events:none;z-index:5}
body.leaving .particle-canvas{opacity:0;transition:opacity .4s var(--e)}
body.leaving .hero,body.leaving .br{opacity:0;transform:translateY(12px)}
body.leaving .status{opacity:0}
.cf{position:fixed;inset:0;z-index:250;display:flex;align-items:center;justify-content:center;background:rgba(8,8,12,.5);backdrop-filter:blur(calc(8px*var(--bk,1)));opacity:0;visibility:hidden;pointer-events:none;transition:opacity .3s,visibility 0s .3s}
.cf.show{opacity:1;visibility:visible;pointer-events:auto;transition:opacity .3s,visibility 0s}
.cfb{width:340px;padding:24px;text-align:center;border-radius:24px;background:linear-gradient(135deg,rgba(45,45,45,.92),rgba(25,25,25,.88));border:1px solid rgba(255,255,255,.1);box-shadow:0 30px 90px rgba(0,0,0,.5),inset 0 1px 0 rgba(255,255,255,.06);transform:scale(.9) translateY(12px);transition:transform .5s var(--e)}
.cf.show .cfb{transform:none}
.cfi{width:44px;height:44px;margin:0 auto 14px;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#ef8585;background:rgba(229,72,77,.12);border:1px solid rgba(229,72,77,.2)}
.cf.show .cfi{animation:cfp .6s var(--e) .1s backwards}
@keyframes cfp{from{opacity:0;transform:scale(.4) rotate(-20deg)}}
.cft{font-size:12px;line-height:1.6;color:#d0d0d6}
.cfr{display:flex;gap:8px;margin-top:20px}
.cfr button{flex:1;height:36px;border-radius:18px;font-size:11px;font-weight:650;transition:transform .25s var(--e),filter .2s,background .2s,color .2s}
.cfr button:active{transform:scale(.95)}
.cfg{color:#aaa;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07)}
.cfg:hover{background:rgba(255,255,255,.09);color:#fff}
.cfd{color:#fff;background:#e5484d}
.cfd:hover{filter:brightness(1.1)}
.tu{position:fixed;inset:0;z-index:240;opacity:0;visibility:hidden;pointer-events:none;transition:opacity .35s,visibility 0s .35s}
.tu.show{opacity:1;visibility:visible;pointer-events:auto;transition:opacity .35s,visibility 0s}
.tur{position:fixed;left:0;top:0;width:0;height:0;pointer-events:none;box-shadow:0 0 0 9999px rgba(6,6,10,.74),0 0 0 2px rgba(var(--plr),.75),0 0 32px rgba(var(--pr),.45);transition:left .5s var(--e),top .5s var(--e),width .5s var(--e),height .5s var(--e),border-radius .5s var(--e)}
.tuc{position:fixed;left:0;top:0;width:300px;padding:18px;border-radius:20px;background:linear-gradient(135deg,rgba(45,45,45,.96),rgba(25,25,25,.94));border:1px solid rgba(255,255,255,.1);box-shadow:0 30px 90px rgba(0,0,0,.5),inset 0 1px 0 rgba(255,255,255,.06);opacity:0;transform:translateY(8px);transition:opacity .3s,transform .45s var(--e),left .5s var(--e),top .5s var(--e)}
.tuc.vis{opacity:1;transform:none}
.tu.nt .tur{transition:none}
.tu.nt .tuc{transition:opacity .3s,transform .45s var(--e)}
.tus{color:#8a8a92;font-size:9px;letter-spacing:1.2px}
.tut{margin-top:6px;font-size:14px;font-weight:700;letter-spacing:-.3px}
.tux{margin-top:6px;color:#b0b0b8;font-size:11px;line-height:1.65}
.tuf{display:flex;align-items:center;justify-content:space-between;margin-top:16px}
.tg{display:flex;gap:8px}
.tub{height:32px;padding:0 18px;border-radius:16px;font-size:11px;font-weight:650;transition:transform .25s var(--e),filter .2s,background .2s,color .2s}
.tub:active{transform:scale(.95)}
.tub.g{color:#aaa;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07)}
.tub.g:hover{background:rgba(255,255,255,.09);color:#fff}
.tub.p{color:#fff;background:linear-gradient(135deg,var(--pu),var(--pd))}
.tub.p:hover{filter:brightness(1.15)}
.walker{position:fixed;left:0;top:0;width:0;height:0;perspective:1400px;z-index:3;pointer-events:none;opacity:0;transition:opacity .6s var(--e)}
.walker.on{opacity:1}
body.leaving .walker{opacity:0}
.rb:focus-visible,.pbtn:focus-visible,.pf:focus-visible,.ca:focus-visible{outline:2px solid rgba(var(--plr),.8);outline-offset:3px}
.ca[role=button],.pf{cursor:pointer}
.rail{position:fixed;left:50%;bottom:24px;z-index:20;padding:4px;display:flex;flex-direction:row;align-items:center;gap:2px;overflow:hidden;border-radius:25px;transform:translateX(-50%);animation:railin .8s var(--e) .2s backwards;transition:opacity .4s var(--e),transform .5s var(--e)}
@keyframes railin{from{opacity:0;transform:translate(-50%,18px)}}
body.leaving .rail{opacity:0;transform:translate(-50%,12px)}
.rb{height:40px;padding:0 11px;display:flex;align-items:center;flex:none;color:#aaa;white-space:nowrap;border-radius:20px;animation:rbin .45s var(--e) backwards;transition:color .25s,background .25s,transform .3s var(--e)}
@keyframes rbin{from{opacity:0;transform:scale(.6)}}
.rb:hover{color:#fff;background:rgba(255,255,255,.07)}
.rb:active{transform:scale(.95)}
.rb:disabled{display:none}
.rb .ic{width:18px;height:18px;flex:none;transition:color .25s,transform .4s var(--e)}
.rb:hover .ic{color:var(--pl);transform:scale(1.12)}
.rb span{max-width:0;margin-left:0;overflow:hidden;font-size:11px;font-weight:600;opacity:0;transform:translateX(-8px);transition:max-width .5s var(--e),margin .5s var(--e),opacity .2s,transform .45s var(--e)}
.rail:hover .rb span,.rail:has(.rb:focus-visible) .rb span{max-width:110px;margin-left:9px;opacity:1;transform:none;transition:max-width .5s var(--e),margin .5s var(--e),opacity .35s .12s,transform .5s var(--e) .08s}
/* Dock setting: labels always shown / never shown */
html[data-dock=open] .rail .rb span{max-width:110px;margin-left:9px;opacity:1;transform:none}
html[data-dock=closed] .rail:hover .rb span,html[data-dock=closed] .rail:has(.rb:focus-visible) .rb span{max-width:0;margin-left:0;opacity:0;transform:translateX(-8px)}
@media(max-width:800px){.ht{font-size:34px}}
body.perf *,body.perf *::before,body.perf *::after{backdrop-filter:none!important;-webkit-backdrop-filter:none!important;filter:none!important}
body.opaque .glass,body.opaque .ca,body.opaque .cfb,body.opaque .rail,body.opaque .tuc,body.opaque .qa{background:rgba(var(--sf2r),var(--sa,.97))!important}
body.opaque .cf{background:rgba(8,8,12,.75)!important}
body.perf .particle-canvas,body.no3d .walker{display:none!important}
body.perf .dot{animation:none}
.qj{position:relative;display:flex;align-items:center;gap:12px}
.qw{position:relative}
.qs{position:relative;width:52px;height:52px;flex:none;padding:0;border-radius:14px;background:none;border:0;animation:qin .45s var(--e) backwards;transition:transform .3s var(--e),filter .25s,opacity .3s}
@keyframes qin{from{opacity:0;transform:scale(.6)}}
.qs:hover{transform:translateY(-2px) scale(1.05);filter:brightness(1.1)}
.qs:active{transform:scale(.94)}
.qs:disabled{opacity:.5;transform:none;filter:none}
body.ingame .qs{opacity:.45;pointer-events:none}
.qs img,.qs .ql{display:block;width:52px;height:52px;border-radius:14px;pointer-events:none;box-shadow:0 8px 22px rgba(0,0,0,.35)}
.qs img{image-rendering:pixelated;object-fit:cover}
.qs .ql{display:grid;place-items:center;color:#fff;font-size:20px;font-weight:700;background:linear-gradient(135deg,var(--pu),var(--pd))}
.qs .qx{position:absolute;top:-6px;right:-6px;width:20px;height:20px;border-radius:50%;background:rgba(0,0,0,.75);color:#fff;font-size:13px;line-height:20px;text-align:center;opacity:0;transform:scale(.6);transition:opacity .2s,transform .3s var(--e),background .2s}
.qs:hover .qx{opacity:1;transform:none}
.qs .qx:hover{background:#e5484d}
.qt{position:absolute;left:0;top:calc(100% + 10px);z-index:40;min-width:max-content;max-width:280px;padding:8px 11px;border-radius:12px;background:rgba(var(--sf2r),.97);border:1px solid var(--bh);box-shadow:0 12px 30px rgba(0,0,0,.4);text-align:left;opacity:0;pointer-events:none;transform:translateY(-6px);transition:opacity .2s,transform .3s var(--e)}
.qs:hover .qt{opacity:1;transform:none;transition-delay:.25s}
.qt b{display:block;font-size:11px;font-weight:650}
.qt span{display:block;margin-top:2px;color:var(--mut);font-size:9.5px;white-space:normal}
.qt .on{color:#7fd89a}
.qp{width:52px;height:52px;flex:none;padding:0;border-radius:14px;display:grid;place-items:center;color:rgba(255,255,255,.45);background:none;border:1.5px dashed rgba(255,255,255,.22);transition:color .25s,border-color .25s,transform .3s var(--e)}
.qp:hover{color:#fff;border-color:rgba(255,255,255,.5);transform:translateY(-2px)}
.qp .plus{transform:scale(.8)}
.qa{position:absolute;left:0;top:calc(100% + 10px);z-index:40;width:270px;padding:12px;border-radius:18px;display:flex;flex-direction:column;gap:9px;opacity:0;visibility:hidden;transform:translateY(-6px) scale(.97);transform-origin:top left;transition:opacity .2s,transform .35s var(--e),visibility 0s .35s}
.qa.show{opacity:1;visibility:visible;transform:none;transition:opacity .2s,transform .35s var(--e),visibility 0s}
.qa h5{font-size:11px;font-weight:650}
.qa .r2{display:flex;gap:7px}
.qa .in{flex:1;min-width:0;height:34px}
.qa .sbtn{height:34px}

%%SETTINGS_CSS%%
</style>
</head>
<body class="snap leaving">
<div class="page">
<div class="hd">
<div class="br"><div class="qj" id="qj"><div id="qjl" style="display:contents"></div>
<div class="qw" id="qjAddW"><button class="qp" id="qjAdd" onclick="qjOpen(event)"><span class="plus"></span></button>
<div class="qa glass" id="qa" onclick="event.stopPropagation()"><h5 data-i18n="Main.QuickJoinAdd">Add a server to Quick Join</h5><div class="r2"><input class="in" id="qaIn" spellcheck="false" autocomplete="off" maxlength="260" placeholder="play.example.com"><button class="sbtn" onclick="qjSubmit()" data-i18n="Main.Add">Add</button></div></div></div>
</div></div>
<div class="pf glass go" id="pf" role="button" tabindex="0" onclick="openAccounts()">
<div class="av"><img id="avatar" alt="" onerror="this.style.visibility='hidden'"></div>
<div class="pi"><div class="pname" id="username">Guest</div><div class="pstat"><span class="dot"></span><span id="accountStatus"></span></div></div>
<span class="plus"></span>
</div>
</div>
<div class="ct">
<div class="hero">
<div class="hs" id="versionType" style="--i:0">NELIAN CLIENT</div>
<div class="ht" style="--i:1"><span id="greeting"></span></div>
<div class="hx" style="--i:2" data-i18n="Main.Description">Your Minecraft experience is ready. Configure your client and launch whenever you're ready.</div>
<div class="cs" style="--i:3">
<div class="lk"><button class="pbtn" id="launchButton" onclick="launch()"><svg class="ic" viewBox="0 0 24 24" fill="currentColor"><path d="M8 5.5v13a1 1 0 0 0 1.5.86l10.5-6.5a1 1 0 0 0 0-1.72L9.5 4.64A1 1 0 0 0 8 5.5z"/></svg><span data-i18n="Main.Launch">Launch</span></button>
<button class="pbtn kill" id="killButton" onclick="killGame()"><svg class="ic" viewBox="0 0 24 24" fill="currentColor"><rect x="6" y="6" width="12" height="12" rx="2.5"/></svg><span data-i18n="Main.Kill">Kill</span></button></div>
<div class="vs glass" id="vs"><div class="dd" id="sVersion"></div><div class="dd" id="sNelianVersion"></div></div>
</div>
<div class="ir" style="--i:4">
<div class="cw" id="cw">
<div class="ca a" role="button" tabindex="0" onclick="flipVT()"><div class="il" data-i18n="Main.Version">Version</div><div class="iv" id="version">Nelian Client 1.8.9</div></div>
<div class="ca b" onclick="flipVT(event)"><div class="il" data-i18n="Main.VersionType">Version Type</div><div class="iv"><div class="dd" id="sVersionType"></div></div></div>
</div>
<div class="ca" id="cMem" role="button" tabindex="0" onclick="openSettings('sMemory')"><div class="il" data-i18n="Main.Memory">Memory</div><div class="iv" id="memory">4096 MB</div></div>
<div class="ca" id="cSrv" role="button" tabindex="0" onclick="openSettings('sServer')"><div class="il" data-i18n="Main.Server">Server</div><div class="iv" id="server">Default</div></div>
</div>
</div>
<canvas class="particle-canvas" id="particleCanvas"></canvas>
<div class="walker" id="walker"></div>
</div>
<div class="rail glass" id="rail">
<button class="rb" id="logButton" onclick="send('open_logger')"><svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="16" rx="3"/><path d="M7 9l3 3-3 3M13 15h4"/></svg><span data-i18n="Main.Logs">Logs</span></button>
<button class="rb" id="setBtn" onclick="openSettings()"><svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M4 6h9M17 6h3M4 12h3M11 12h9M4 18h10M18 18h2"/><circle cx="15" cy="6" r="2"/><circle cx="9" cy="12" r="2"/><circle cx="16" cy="18" r="2"/></svg><span data-i18n="Main.Settings">Settings</span></button>
<button class="rb" id="modBtn" onclick="openModrinth()"><svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M21 8l-9-5-9 5v8l9 5 9-5V8z"/><path d="M3.3 7.5L12 12.5l8.7-5M12 22V12.5"/></svg><span data-i18n="Main.Instances">Instances</span></button>
<button class="rb" id="skBtn" onclick="openSkins()"><svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M9 4 3 7l2.5 4L8 10v10h8V10l2.5 1L21 7l-6-3a3.2 3.2 0 0 1-6 0z"/></svg><span data-i18n="Main.Skins">Skins</span></button>
<button class="rb" id="helpBtn" onclick="showTutorial()"><svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M9.6 9.6a2.5 2.5 0 1 1 3.6 2.2c-.7.4-1.2.9-1.2 1.7M12 17h0"/></svg><span data-i18n="Main.Help">Help</span></button>
</div>
<div class="status" id="status"></div>
</div>
%%SETTINGS%%
<div class="cf" id="cf"><div class="cfb">
<div class="cfi"><svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3l9.5 17h-19L12 3z"/><path d="M12 10v4M12 17.2h0"/></svg></div>
<div class="cft" id="closeWarningText">The game will close if you close the launcher.</div>
<div class="cfr">
<button class="cfg" onclick="cancelClose()">Cancel</button>
<button class="cfd" id="closeWarningAction" onclick="confirmClose()">Close anyway</button>
</div>
</div></div>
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
const particleCanvas=document.getElementById("particleCanvas");
const particleCtx=particleCanvas.getContext("2d");
const particles=[];
const sprites={};
const particleRunes=["✦","✧","✶","✷","❈","✺","✹","⋆","✵"];
let launchHovered=false,particleWidth=0,particleHeight=0,lastParticleTime=0,raf=0;
const isPerf=()=>document.body.classList.contains("perf");
const no3d=()=>document.body.classList.contains("no3d");
function startLoop(){if(!raf&&!document.hidden&&!isPerf()){lastParticleTime=0;raf=requestAnimationFrame(AnimationTimer_Tick)}}
const lb=document.getElementById("launchButton");
lb.addEventListener("mouseenter",()=>{launchHovered=true;startLoop()});
lb.addEventListener("mouseleave",()=>{launchHovered=false});
document.addEventListener("visibilitychange",()=>{if(!document.hidden&&(particles.length||launchHovered))startLoop()});
function sprite(sym,col){
const k=sym+col;
if(sprites[k])return sprites[k];
const c=document.createElement("canvas");
c.width=c.height=48;
const x=c.getContext("2d");
x.shadowColor=col;x.shadowBlur=12;x.fillStyle=col;
x.font='600 20px "Segoe UI Symbol",sans-serif';
x.textAlign="center";x.textBaseline="middle";
x.fillText(sym,24,24);
return sprites[k]=c
}
function resizeParticleCanvas(){
const dpr=Math.min(window.devicePixelRatio||1,2);
particleWidth=window.innerWidth;
particleHeight=window.innerHeight;
particleCanvas.width=Math.round(particleWidth*dpr);
particleCanvas.height=Math.round(particleHeight*dpr);
particleCtx.setTransform(dpr,0,0,dpr,0,0)
}
function spawnParticle(){
if(lb.offsetParent===null||particles.length>=40)return;
const rect=lb.getBoundingClientRect();
if(rect.width===0||rect.height===0)return;
const centerX=rect.left+rect.width/2;
const centerY=rect.top+rect.height/2;
const angle=Math.random()*Math.PI*2;
const distance=100+Math.random()*100;
particles.push({
x:centerX+Math.cos(angle)*distance,
y:centerY+Math.sin(angle)*distance,
targetX:centerX,
targetY:centerY,
speed:0.5+Math.random()*1,
size:10+Math.random()*8,
symbol:particleRunes[Math.floor(Math.random()*particleRunes.length)],
alpha:0.9,
color:getComputedStyle(document.documentElement).getPropertyValue(Math.random()<0.5?"--pl":"--pu").trim()||"#b66cff",
rotation:Math.random()*Math.PI*2,
rotationSpeed:(Math.random()-0.5)*0.035
})
}
function AnimationTimer_Tick(timestamp){
raf=0;
if(document.hidden||isPerf())return;
const delta=lastParticleTime?Math.min((timestamp-lastParticleTime)/16.667,2):1;
lastParticleTime=timestamp;
if(launchHovered&&Math.random()<0.12&&particles.length<40)spawnParticle();
particleCtx.clearRect(0,0,particleWidth,particleHeight);
for(let i=particles.length-1;i>=0;i--){
const p=particles[i];
const dx=p.targetX-p.x;
const dy=p.targetY-p.y;
const distance=Math.sqrt(dx*dx+dy*dy);
if(distance<20||p.alpha<=0.03){particles.splice(i,1);continue}
p.x+=(dx/distance)*p.speed*delta;
p.y+=(dy/distance)*p.speed*delta;
p.rotation+=p.rotationSpeed*delta;
if(distance<60)p.alpha=Math.max(0,p.alpha-0.015*delta);
const s=48*p.size/20;
particleCtx.save();
particleCtx.globalAlpha=p.alpha;
particleCtx.translate(p.x,p.y);
particleCtx.rotate(p.rotation);
particleCtx.drawImage(sprite(p.symbol,p.color),-s/2,-s/2,s,s);
particleCtx.restore()
}
if(particles.length||launchHovered)raf=requestAnimationFrame(AnimationTimer_Tick)
}
window.addEventListener("resize",()=>{resizeParticleCanvas();if(tuOn)tuPlace()});
resizeParticleCanvas();
function applyPerf(on){
document.body.classList.toggle("perf",!!on);
if(on){particles.length=0;particleCtx.clearRect(0,0,particleWidth,particleHeight)}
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
function wkBox(im,f,u,v,w,h,d,g,s){
const b=document.createElement("div"),W=w+g,H=h+g,D=d+g;
b.style.cssText="position:absolute;left:0;top:0;width:0;height:0;transform-style:preserve-3d";
const fc=(sx,sy,fw,fh,dw,dh,tf)=>{
const c=document.createElement("canvas");
c.width=fw*f;c.height=fh*f;
c.getContext("2d").drawImage(im,sx*f,sy*f,fw*f,fh*f,0,0,fw*f,fh*f);
c.style.cssText=`position:absolute;left:50%;top:50%;width:${dw*s}px;height:${dh*s}px;margin:${-dh*s/2}px 0 0 ${-dw*s/2}px;image-rendering:pixelated;backface-visibility:hidden;transform:${tf}`;
b.appendChild(c)
};
fc(u+d,v+d,w,h,W,H,`translateZ(${D*s/2}px)`);
fc(u+2*d+w,v+d,w,h,W,H,`rotateY(180deg) translateZ(${D*s/2}px)`);
fc(u,v+d,d,h,D,H,`rotateY(-90deg) translateZ(${W*s/2}px)`);
fc(u+d+w,v+d,d,h,D,H,`rotateY(90deg) translateZ(${W*s/2}px)`);
fc(u+d,v,w,d,W,D,`rotateX(90deg) translateZ(${H*s/2}px)`);
fc(u+d+w,v,w,d,W,D,`rotateX(-90deg) translateZ(${H*s/2}px)`);
return b
}
function wkBuild(sk,cp,slim){
const s=WK.s,f=Math.max(1,Math.floor(sk.width/64)),nw=sk.height>=sk.width,a=slim?3:4;
const root=$("walker");
root.innerHTML="";
const m=document.createElement("div");
m.style.cssText="position:absolute;left:0;top:0;width:0;height:0;transform-style:preserve-3d";
const P={};
const limb=(im,F,n,layers,bw,bh,bd,x,y,z,ins)=>{
const p=document.createElement("div");
p.style.cssText="position:absolute;left:0;top:0;width:0;height:0;transform-style:preserve-3d";
p._t=`translate3d(${x*s}px,${(y+ins)*s}px,${z*s}px)`;
p.style.transform=p._t;
for(const[u,v,g]of layers){
const b=wkBox(im,F,u,v,bw,bh,bd,g,s);
b.style.transform=`translateY(${(bh/2-ins)*s}px)`;
p.appendChild(b)
}
m.appendChild(p);
return P[n]=p
};
limb(sk,f,"hd",[[0,0,0],[32,0,1]],8,8,8,0,-16,0,8);
limb(sk,f,"bd",nw?[[16,16,0],[16,32,.5]]:[[16,16,0]],8,12,4,0,-8,0,0);
limb(sk,f,"ra",nw?[[40,16,0],[40,32,.5]]:[[40,16,0]],a,12,4,-4-a/2,-8,0,2);
limb(sk,f,"la",nw?[[32,48,0],[48,48,.5]]:[[40,16,0]],a,12,4,4+a/2,-8,0,2);
limb(sk,f,"rl",nw?[[0,16,0],[0,32,.5]]:[[0,16,0]],4,12,4,-2,4,0,0);
limb(sk,f,"ll",nw?[[16,48,0],[0,48,.5]]:[[0,16,0]],4,12,4,2,4,0,0);
if(cp&&cp.width>=64){
const c=limb(cp,Math.floor(cp.width/64),"cape",[[0,0,0]],10,16,1,0,-8,-3,0);
c.firstChild.style.transform+=" rotateY(180deg)"
}
root.appendChild(m);
wk.p=P;wk.m=m;wk.ready=true
}
function wkTarget(){
const rc=e=>e.getBoundingClientRect();
const ir=rc(document.querySelector(".ir"));
const L=Math.max(rc($("vs")).right,rc($("cSrv")).right,rc(document.querySelector(".hx")).right);
const h=Math.min(Math.max(innerHeight*WK.size,190),340);
const sc=h/(32*WK.s);
const half=8*WK.s*sc;
const R=innerWidth-36;
return{x:Math.min((L+R)/2,R-half),y:ir.bottom-16*WK.s*sc,sc}
}
function wkPose(){
const P=wk.p,a=Math.sin(wk.phase)*WK.amp*wk.k;
const set=(n,d)=>{if(P[n])P[n].style.transform=P[n]._t+` rotateX(${d}deg)`};
set("ra",a);set("la",-a);set("rl",-a);set("ll",a);
set("cape",-(6+10*wk.k+Math.abs(Math.sin(wk.phase))*4*wk.k));
wk.m.style.transform=`rotateY(${wk.ry}deg)`;
if(P.hd)P.hd.style.transform=P.hd._t+` rotateY(${wk.hy}deg) rotateX(${wk.hp}deg)`;
$("walker").style.transform=`translate3d(${wk.x}px,${wk.y}px,0) scale(${wk.sc})`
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
function wkFollowTick(){
fl.raf=0;
if(wk.stage!==4||!wk.ready||document.hidden||no3d())return;
const hy=wk.y-12*WK.s*wk.sc;
const nx=flc((fl.x-wk.x)/(innerWidth*.45)),ny=flc((fl.y-hy)/(innerHeight*.45));
const ty=nx*22,th=nx*26,tp=-ny*24,k=.16;
wk.ry+=(ty-wk.ry)*k;
wk.hy+=(th-wk.hy)*k;
wk.hp+=(tp-wk.hp)*k;
wkPose();
if(Math.abs(ty-wk.ry)>.05||Math.abs(th-wk.hy)>.05||Math.abs(tp-wk.hp)>.05)fl.raf=requestAnimationFrame(wkFollowTick)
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
b.className="qs";b.disabled=busy;
b.onclick=()=>qjJoin(it.ip);
let ic;
if(it.icon){ic=document.createElement("img");ic.alt="";ic.src=it.icon}
else{ic=document.createElement("span");ic.className="ql";ic.textContent=(it.ip.replace(/^(play|mc|www|join)\./,"")[0]||"?").toUpperCase()}
b.appendChild(ic);
const x=document.createElement("span");
x.className="qx";x.textContent="×";
x.onclick=e=>{e.stopPropagation();send("qj_remove",{ip:it.ip})};
b.appendChild(x);
const t=document.createElement("span"),tb=document.createElement("b"),ts=document.createElement("span");
t.className="qt";tb.textContent=it.ip;if(it.online)ts.className="on";
ts.textContent=it.online==null?tuT("Main.QuickJoinPinging","Checking..."):it.online?tuT("Main.QuickJoinPlayers","{0}/{1} online").replace("{0}",it.players).replace("{1}",it.maxPlayers):tuT("Main.QuickJoinOffline","Offline");
t.append(tb,ts);
if(it.motd){const m=document.createElement("span");m.textContent=it.motd;t.appendChild(m)}
b.appendChild(t);
l.appendChild(b)
});
$("qjAddW").style.display=qjD.items.length>=qjD.max?"none":"";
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
["Tutorial.Profile","#pf",24,"Your Account","Your skin and name live here. Click it to add, switch or remove accounts."],
["Tutorial.Launch",".lk",23,"Launch","Starts the game. While it's running this turns into Kill, which force-closes it. Press Enter as a shortcut."],
["Tutorial.Logs","#logButton",23,"Logs","Opens the live log window. Useful when the game crashes or won't start."],
["Tutorial.Settings","#setBtn",23,"Settings","Memory, server, launch behavior and everything else lives here."],
["Tutorial.Instances","#modBtn",23,"Instances","Browse Modrinth and manage your own instances."],
["Tutorial.Skins","#skBtn",23,"Skins","Change your skin and cape, and keep your favorite skins saved."],
["Tutorial.S1","#cw",16,"Version & Type","Tap the Version card to flip it into Version Type, then choose Nelian or Vanilla.","alt"],
["Tutorial.S2","#vs",23,"Version Picker","With Vanilla selected, a version picker slides in next to Instances. Every change is saved instantly.","vs"],
["Tutorial.QuickJoin","#qj",16,"Quick Join","Pin your favorite servers here with +. Click a server icon to launch straight into it.",""],
["Tutorial.Memory","#cMem",16,"Memory","How much RAM the game gets. Click to change it in Settings."],
["Tutorial.Server","#cSrv",16,"Server","The server you play on. Click to change it in Settings."]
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
if(h==="alt")setTimeout(()=>{if(tuOn&&TU[tuI]===s)$("cw").classList.add("alt")},500);
else $("cw").classList.remove("alt");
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
$("cw").classList.remove("alt");
syncFields();
send("tutorial_done")
}
function flipVT(e){
if(e&&e.target.closest(".dd"))return;
ddClose();
$("cw").classList.toggle("alt")
}
function keys(){
const k=new Set([
"Main.SettingsSaved",
"AccountManager.OfflineMode",
"Main.Guest",
"Main.Default",
"Main.PreparingFiles",
"Main.Launching",
"Main.BehaviorKeepOpen",
"Main.BehaviorMinimize",
"Main.BehaviorClose",
"Main.ThemeDefault",
"Main.ThemeOled",
"Main.ThemeGraphite",
"Main.DockHover",
"Main.DockOpen",
"Main.DockClosed",
"Main.NoGPU",
"Main.NoGPUAlt",
"Main.SetHigh",
"Main.GameWillClose",
"Main.Stay",
"Main.CloseAnyway",
"Main.RestartNow",
"Main.RestartLater",
"Main.GpuRestartPrompt",
"Tutorial.Skip",
"Tutorial.Back",
"Tutorial.Next",
"Tutorial.Done",
"Main.QuickJoinPinging",
"Main.QuickJoinPlayers",
"Main.QuickJoinOffline",
...TU.flatMap(s=>[s[0]+"Title",s[0]+"Text"]),
...Object.values(WPK).map(v=>v[0]),
...GREETS.map(g=>g.key)
]);
document.querySelectorAll("[data-i18n]").forEach(e=>k.add(e.dataset.i18n));
return[...k]
}
function setState(d){
  state=d&&typeof d==="object"?d:{};
  txt("username",state.username||i18n["Main.Guest"]||"Guest");
  txt("version",state.version||"Nelian Client 1.8.9");
  txt("memory",state.memory?state.memory+" MB":"-");
  txt("server",state.server||i18n["Main.Default"]||"Default");
  txt("versionType",state.versionType==="Vanilla"?"VANILLA":"NELIAN CLIENT");
const isMs = state.accountType === "microsoft";
txt("accountStatus", isMs
  ? (i18n["AccountManager.Microsoft"] || "Microsoft")
  : (i18n["AccountManager.OfflineMode"] || "Offline"));
$("pf").classList.toggle("offline", !isMs);
  const a=$("avatar");
  if(state.avatar){a.style.visibility="visible";a.src=state.avatar}else a.removeAttribute("src");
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
function setStatus(m,err){const e=$("status");e.textContent=m||"";e.classList.toggle("show",!!m);e.classList.toggle("err",!!err)}
function setButtonsEnabled(on){
busy=!on;
document.querySelectorAll(".cs button,.rail button,.qj button").forEach(b=>b.disabled=!on);
$("skBtn").disabled=false;
$("pf").classList.toggle("off",!on);
$("vs").classList.toggle("off",!on);
$("cw").classList.toggle("off",!on);
$("logButton").disabled=false
}
let lerr=false;
function launchCard(st,m,pct,t){
if(st==="hide"){dlRender({id:"launch", state:"hide"});return}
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
function showCloseWarning(){$("cf").classList.add("show")}
let gpuWarningActive=false,restartPrompt=false;
function setCloseWarning(gpuWarning){
gpuWarningActive=gpuWarning;
restartPrompt=false;
const text=$("closeWarningText"),action=$("closeWarningAction"),cancel=document.querySelector("#cf .cfg");
if(!text||!action)return;
if(cancel)cancel.textContent=i18n["Main.Stay"]||"Cancel";
if(gpuWarning){
text.innerHTML=`<div>${i18n["Main.NoGPU"]||"Java is not set to High Performance."}</div><div style="margin-top:8px;color:#999;font-size:10px">${i18n["Main.NoGPUAlt"]||""}</div>`;
action.textContent=i18n["Main.SetHigh"]||"Set High Performance";
}else{
text.textContent=i18n["Main.GameWillClose"]||"The game will close if you close the launcher.";
action.textContent=i18n["Main.CloseAnyway"]||"Close anyway";
}
}
function showRestartPrompt(){
const text=$("closeWarningText"),action=$("closeWarningAction"),cancel=document.querySelector("#cf .cfg");
gpuWarningActive=false;
restartPrompt=true;
text.textContent=i18n["Main.GpuRestartPrompt"]||"Restart the launcher to apply GPU acceleration changes.";
action.textContent=i18n["Main.RestartNow"]||"Restart Now";
if(cancel)cancel.textContent=i18n["Main.RestartLater"]||"Later";
$("cf").classList.add("show")
}
function hideCloseWarning(){$("cf").classList.remove("show")}
function cancelClose(){
const java=gpuWarningActive;
gpuWarningActive=false;
restartPrompt=false;
hideCloseWarning();
if(java)send("java_skip")
}
function confirmClose(){
hideCloseWarning();
if(restartPrompt){restartPrompt=false;send("restart")}
else if(gpuWarningActive){gpuWarningActive=false;send("set_high")}
else send("confirm_close")
}
function leave(action,force){
if((busy&&!force)||leaving)return;
leaving=true;
document.body.classList.add("leaving");
$("pf").classList.add("go");
send(action);
setTimeout(()=>document.body.classList.add("snap"),1100)
}
function openModrinth(){leave("open_modrinth")}
function openSkins(){leave("open_skins",true)}
function openAccounts(){leave("open_accounts")}
function reset(){
const b=document.body;
b.classList.add("snap");
b.classList.remove("leaving");
$("pf").classList.remove("go");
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
$("pf").classList.remove("go");
leaving=false
}),d??0)
}
function enter(d){
if(!released){release(d);return}
const b=document.body,p=$("pf");
b.classList.add("snap","leaving");
p.classList.add("go");
void b.offsetWidth;
setTimeout(()=>requestAnimationFrame(()=>{
b.classList.remove("snap","leaving","tomr");
p.classList.remove("go");
leaving=false
}),d??0)
}
window.nelian={setWalker,setState,applyLanguage,setSettings,setVersions,setInfo,settingsSaved,setStatus,showLoading:(t,m)=>launchCard("run",m,-1,t),hideLoading:()=>launchCard("hide"),showError:m=>showToast(m||"Unknown error",false),setLaunching,setButtonsEnabled,updateStatus,setGame,showCloseWarning,setCloseWarning,showTutorial,enter,reset,applyPerf,wpPlay,setQuick};
document.addEventListener("keydown",e=>{
if(e.key!=="Escape")return;
if(tuOn){tuEnd();return}
if($("qa").classList.contains("show"))qjClose();
else if($("cf").classList.contains("show"))cancelClose();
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
if(leaving||t==="BUTTON"||$("cf").classList.contains("show")||$("dr").classList.contains("open"))return;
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
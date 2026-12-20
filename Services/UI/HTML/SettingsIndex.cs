namespace Nelian.Services.UI.HTML
{
    internal static class SettingsIndex
    {
        public const string Css = """
.bd{display:none}
.dr{position:fixed;inset:0;z-index:160;display:grid;grid-template-columns:240px minmax(0,1fr);background:rgb(var(--sfr));opacity:0;visibility:hidden;pointer-events:none;transition:opacity .15s linear,visibility 0s .15s}
.dr.open{opacity:1;visibility:visible;pointer-events:auto;transition:opacity .15s linear,visibility 0s}
.sd{display:flex;flex-direction:column;min-height:0;padding:20px 8px 16px}
.dh{display:flex;align-items:center;gap:12px;padding:0 12px;margin-bottom:16px}
/* the shell's nav rail leaves settings (Home); Esc still saves and closes */
.bkb{display:none}
.bkb svg{width:16px;height:16px;pointer-events:none}
.dt{font-size:20px;font-weight:600;line-height:28px}
.ds{display:none}
.tb{position:relative;display:flex;flex-direction:column;gap:4px}
.tb button{position:relative;z-index:1;height:36px;padding:0 12px;display:flex;align-items:center;gap:14px;border-radius:6px;color:#fff;font-size:13px;font-weight:400;text-align:left;transition:background-color .083s linear}
.tb button:hover{background:rgba(255,255,255,.06)}
.tb button:active{background:rgba(255,255,255,.035)}
.tb button.on{background:rgba(255,255,255,.06)}
.tb button svg{width:16px;height:16px;flex:none}
.ind{position:absolute;left:0;top:0;z-index:2;width:3px;height:16px;border-radius:2px;background:var(--pl);transition:transform .25s var(--e)}
.sd .sp{flex:1}
.df{display:none}
.mc{position:relative;display:flex;flex-direction:column;min-width:0;min-height:0}
.mh{padding:24px 40px 4px}
.dpt{font-size:28px;font-weight:600}
.x{display:none}
.db{flex:1;overflow-y:auto;padding:20px 40px 40px}
/* one tab at a time, one column (like Windows' Settings pages) */
.pn{display:none;max-width:980px}
.pn.on{display:block;animation:pnIn .2s var(--e)}
@keyframes pnIn{from{opacity:0;transform:translateY(8px)}}
body.perf .pn.on{animation:none}
.pt{margin:0 0 4px;font-size:28px;font-weight:600;line-height:36px}
.sc{margin:24px 0 8px;color:#fff;font-size:14px;font-weight:600;line-height:20px}
.pn>.pt+.sc{margin-top:12px}
.gp{display:grid;grid-template-columns:minmax(0,1fr);gap:4px;align-items:stretch}
.cd.gone{display:none}
.gp>.cd:nth-child(odd of .cd:not(.gone)):nth-last-child(1 of .cd:not(.gone)),.gp>.wide,.gp>.fxn{grid-column:1/-1}
/* WinUI SettingsCard */
.cd{position:relative;min-width:0;min-height:68px;padding:12px 16px;display:flex;align-items:center;gap:16px;border-radius:6px;background:rgba(255,255,255,.05);border:1px solid rgba(0,0,0,.1);transition:background-color .083s linear}
.cd:hover{background:rgba(255,255,255,.065)}
.ri{width:20px;height:20px;flex:none;display:grid;place-items:center;color:#fff}
.ri svg{width:20px;height:20px;display:block}
.tx{flex:1;min-width:0}
.cd h4{font-size:14px;font-weight:400;line-height:20px}
.cd p{margin-top:1px;color:var(--mut);font-size:12px;line-height:16px}
.sct{flex:none;display:flex;align-items:center;gap:10px;max-width:60%}
.cd.ex{display:block;padding:0}
.cd.ex>.eh{display:flex;align-items:center;gap:16px;min-height:68px;padding:12px 16px}
.cd.ex>.eb{padding:0 16px 16px 52px}
/* InfoBar (warning) */
.cd.warn{background:rgba(234,179,8,.07);border-color:rgba(234,179,8,.22)}
.cd.warn:hover{background:rgba(234,179,8,.09)}
.cd.warn .ri{color:#eab308}
@media(max-width:760px){.dr{grid-template-columns:56px minmax(0,1fr)}.dt,.tb button span{display:none}.dh{padding:0;justify-content:center}.tb button{justify-content:center;padding:0}.mh{padding:20px 20px 4px}.db{padding:8px 20px 40px}}
.fd{margin-top:12px}
/* WinUI TextBox */
.in{width:100%;height:32px;padding:0 11px;border-radius:6px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.08);border-bottom-color:rgba(255,255,255,.55);color:var(--tx);font:inherit;font-size:13px;outline:none;transition:background-color .083s linear}
.in:hover{background:rgba(255,255,255,.084)}
.in:focus{background:rgba(0,0,0,.3);border-bottom:2px solid var(--pl);padding-bottom:1px}
.in::placeholder{color:rgba(255,255,255,.45)}
.in:disabled{opacity:.4}
.r2{display:flex;align-items:center;gap:8px}
.r2 span{color:var(--mut)}
.hn{margin-top:6px;color:var(--mut);font-size:12px}
/* WinUI ToggleSwitch */
.sw{position:relative;width:40px;height:20px;flex:none}
.sw input{position:absolute;inset:0;width:100%;height:100%;margin:0;opacity:0;z-index:1;cursor:default}
.sw i{position:absolute;inset:0;border-radius:10px;background:rgba(255,255,255,.08);border:1px solid rgba(255,255,255,.28);transition:background-color .083s linear,border-color .083s linear}
.sw i::after{content:"";position:absolute;top:3px;left:3px;width:12px;height:12px;border-radius:50%;background:rgba(255,255,255,.75);transition:transform .2s var(--e),background-color .083s linear}
.sw:hover i{background:rgba(255,255,255,.04)}
.sw input:checked+i{background:var(--pu);border-color:var(--pu)}
.sw input:checked+i::after{transform:translateX(20px);background:#fff}
/* WinUI ComboBox */
.dd{position:relative;height:32px;padding:0 34px 0 11px;display:flex;align-items:center;border-radius:6px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.07);border-bottom-color:rgba(255,255,255,.035);font-size:13px;transition:background-color .083s linear}
.dd:hover{background:rgba(255,255,255,.084)}
.dd.open{background:rgba(255,255,255,.035)}
.dd .dv{overflow:hidden;white-space:nowrap;text-overflow:ellipsis}
.dc{position:absolute;right:14px;top:50%;width:6px;height:6px;margin-top:-5px;border-right:1.2px solid rgba(255,255,255,.79);border-bottom:1.2px solid rgba(255,255,255,.79);transform:rotate(45deg)}
.dl{position:absolute;left:-1px;right:-1px;top:calc(100% + 4px);z-index:30;max-height:240px;overflow-y:auto;padding:4px;border-radius:10px;background:rgb(var(--sf2r));border:1px solid rgba(255,255,255,.09);box-shadow:0 8px 16px rgba(0,0,0,.26);opacity:0;pointer-events:none;transform:translateY(-6px);transition:opacity .1s linear,transform .2s var(--e)}
.dd.open .dl{opacity:1;pointer-events:auto;transform:none}
.di+.di{margin-top:2px}
.di{position:relative;height:32px;display:flex;align-items:center;padding:0 12px;border-radius:6px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;transition:background-color .083s linear}
.di:hover{background:rgba(255,255,255,.06)}
.di.on{background:rgba(255,255,255,.06)}
.di.on::before{content:"";position:absolute;left:0;top:50%;width:3px;height:16px;margin-top:-8px;border-radius:2px;background:var(--pl)}
.beta{margin-left:8px;padding:1px 6px;border-radius:6px;background:var(--pl);color:#000;font-size:11px;font-weight:600;vertical-align:middle}
.lgx{max-height:300px;overflow:auto;margin-top:12px;padding:12px 14px;border-radius:6px;background:rgba(0,0,0,.2);border:1px solid rgba(255,255,255,.05);color:rgba(255,255,255,.79);font-size:12px;line-height:1.6;white-space:pre-wrap}
.lgx.clg{white-space:normal}
.cle+.cle{margin-top:14px;padding-top:12px;border-top:1px solid rgba(255,255,255,.07)}
.clh{display:flex;align-items:baseline;gap:8px;margin-bottom:4px}
.clv{color:#fff;font-size:14px;font-weight:600}
.cld{color:var(--mut);font-size:12px}
.cls{margin-top:8px;color:#fff;font-size:12px;font-weight:600}
.clg ul{margin:4px 0 0;padding-left:16px}
.clg li{margin:3px 0}
.clg li b{color:#fff;font-weight:600}
.ver{margin-top:10px;color:#fff;font-size:14px;font-weight:600}
.dng{height:32px;padding:0 16px;border-radius:6px;background:#c42b1c;color:#fff;font-size:13px;border:1px solid rgba(255,255,255,.08);transition:background-color .083s linear}
.dng:hover{background:#b52a1c}
.dng:active{background:#a32617;color:rgba(255,255,255,.79)}
/* accent button */
.sbtn{flex:none;height:32px;padding:0 16px;border-radius:6px;background:var(--pu);border:1px solid rgba(255,255,255,.08);box-shadow:inset 0 -1px 0 rgba(0,0,0,.22);color:#fff;font-size:13px;transition:background-color .083s linear,opacity .15s}
.sbtn:hover{background:rgba(var(--pr),.9)}
.sbtn:active{background:rgba(var(--pr),.8);color:rgba(255,255,255,.79)}
.sbtn:disabled{opacity:.5}
.wpv{position:relative;margin-top:14px;aspect-ratio:16/9;border-radius:6px;overflow:hidden;background:var(--defbg) center/cover no-repeat #0b0b0d;border:1px solid rgba(255,255,255,.08);--pa:111,95,208}
.wpv::before{content:"";position:absolute;inset:0;background:rgba(8,8,10,.32)}
.wpm{position:absolute;left:0;right:0;bottom:0;height:16%;padding:0 6%;display:flex;align-items:center;gap:6%;background:rgba(var(--sf2r),.8);border-top:1px solid rgba(255,255,255,.08)}
.wpm i{flex:1;height:8px;border-radius:2px;background:rgba(255,255,255,.18)}
.wpm b{width:26%;height:52%;border-radius:2px;background:rgb(var(--pa))}
.wpg{display:grid;grid-template-columns:repeat(auto-fill,minmax(150px,1fr));gap:8px;margin-top:12px}
.wpv{max-width:520px}
.wpt{position:relative;aspect-ratio:16/9;border-radius:6px;overflow:hidden;background:rgba(255,255,255,.06) center/cover no-repeat;box-shadow:0 0 0 1px rgba(255,255,255,.08);transition:box-shadow .083s linear}
.wpt:hover{box-shadow:0 0 0 1px rgba(255,255,255,.3)}
.wpt.on{box-shadow:0 0 0 2px var(--pl)}
.wpt .wtg{position:absolute;left:4px;bottom:4px;max-width:calc(100% - 8px);padding:1px 6px;border-radius:6px;background:rgba(0,0,0,.6);font-size:11px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.wpt .rm{position:absolute;top:4px;right:4px;width:22px;height:22px;border-radius:6px;background:rgba(0,0,0,.6);color:#fff;font-size:14px;line-height:22px;text-align:center;opacity:0;transition:opacity .083s linear,background-color .083s linear}
.wpt:hover .rm{opacity:1}
.wpt .rm:hover{background:#c42b1c}
/* accent colours: square swatches like Windows' own colour grid */
.acr{display:flex;flex-wrap:nowrap;align-items:center;gap:9px;margin-top:12px}
.acs{position:relative;width:24px;height:24px;flex:none;padding:0;border-radius:50%;background:var(--c);box-shadow:inset 0 0 0 1px rgba(255,255,255,.1);transition:box-shadow .083s linear}
.acs:hover{box-shadow:inset 0 0 0 1px rgba(255,255,255,.1),0 0 0 2px rgba(255,255,255,.3)}
.acs.on,.acs.on:hover{box-shadow:0 0 0 2px rgb(var(--sfr)),0 0 0 4px #fff}
/* auto (from the wallpaper) and custom: same neutral disc, glyphs drawn 1:1 as SVG so both strokes land on the pixel grid;
   auto gets the colour-wheel ring */
.acs.auto{background:conic-gradient(from 200deg,#e5484d,#eab308,#22c55e,#06b6d4,#6366f1,#d946ef,#e5484d)}
.acs.auto::after{content:"";position:absolute;inset:2px;border-radius:50%;background:url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='20' height='20' viewBox='0 0 20 20' fill='none' stroke='white' stroke-width='1.5' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpath d='M6.5 14.5 10 5.5l3.5 9M7.8 11.5h4.4'/%3E%3C/svg%3E") center/20px 20px no-repeat,linear-gradient(rgba(255,255,255,.08),rgba(255,255,255,.08)),rgb(var(--sf2r))}
.acs.cus{overflow:hidden;background:url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='24' height='24' viewBox='0 0 24 24' fill='none' stroke='white' stroke-opacity='.85' stroke-width='1.5' stroke-linecap='round'%3E%3Cpath d='M12 7.5v9M7.5 12h9'/%3E%3C/svg%3E") center/24px 24px no-repeat,rgba(255,255,255,.08)}
.acs.cus.on{background:var(--c)}
.acs.cus input{position:absolute;inset:-6px;width:40px;height:40px;opacity:0;border:0;padding:0;cursor:default}
.cd.fx.off{opacity:.45;pointer-events:none}
.rv{flex:none;min-width:42px;text-align:right;color:var(--mut);font-size:13px;font-variant-numeric:tabular-nums}
/* WinUI Slider */
.rg{-webkit-appearance:none;appearance:none;display:block;width:100%;height:20px;margin-top:12px;background:none;cursor:default;--p:50%}
.rg::-webkit-slider-runnable-track{height:4px;border-radius:2px;background:linear-gradient(90deg,var(--pu) var(--p),rgba(255,255,255,.16) var(--p))}
.rg::-webkit-slider-thumb{-webkit-appearance:none;width:16px;height:16px;margin-top:-6px;border-radius:50%;background:#fff;box-shadow:0 1px 4px rgba(0,0,0,.4);transition:box-shadow .1s linear}
.rg:active::-webkit-slider-thumb{box-shadow:0 0 0 5px rgba(var(--pr),.35),0 1px 4px rgba(0,0,0,.4)}
.rg:focus{outline:none}
.fxn{display:none;margin:-4px 0 14px}
.fxn.show{display:block}
.df{padding:14px 2px 0}
.df .pbtn{width:100%;min-width:0;height:36px;font-size:13px}
.cd.hl{animation:hl 2.6s var(--e)}
.dr .fd{margin:0}
.dr .in{width:auto}
.dr .in.w-num{width:110px;text-align:right}
.dr .in.w-ip{width:260px}
.dr .in.w-sz{width:92px;text-align:right}
.dr .sct>span{color:var(--mut)}
.dr .dd{min-width:200px}
.dr .dd.w-java{width:300px;max-width:100%}
/* standard (neutral) button */
.nbtn{flex:none;height:32px;padding:0 14px;border-radius:6px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.07);border-bottom-color:rgba(255,255,255,.035);color:#fff;font-size:13px;transition:background-color .083s linear}
.nbtn:hover{background:rgba(255,255,255,.084)}
.nbtn:active{background:rgba(255,255,255,.035);color:rgba(255,255,255,.79)}
#sJavaHint{word-break:break-all}
#sJavaHint:empty{display:none}
.dr .rg{width:190px;margin:0}
.dr .rv{min-width:40px}
.dr .acr{margin:0;justify-content:flex-end}
.dr .hn{margin-top:4px}
.dr .fxn{margin:2px 0 0}
.dr .wpw{display:flex;flex-wrap:wrap;gap:14px;align-items:flex-start}
.dr .wpv{flex:0 0 340px;max-width:100%;margin:0}
.dr .wpg{flex:1 1 320px;margin:0}
.dr .lgx{margin:0;max-height:340px}
.dr .ver{margin:0;font-size:14px}
@keyframes hl{15%,80%{background:rgba(var(--pr),.16);border-color:var(--pl)}}
""";

        public const string Markup = """
<div class="bd" id="bd"></div>
<div class="dr" id="dr" role="dialog" aria-modal="true">
<nav class="sd">
<div class="dh"><button class="bkb" onclick="saveSettings()" aria-label="Back"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 6l-6 6 6 6"/></svg></button><div class="dt" data-i18n="Main.SettingsTitle">Settings</div><div class="ds" data-i18n="Main.SettingsSubtitle">Customize Nelian to your needs</div></div>
<div class="tb" id="tb"><div class="ind" id="ind"></div>
<button class="on" data-t="game" onclick="selectTab('game')"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="M7.5 7h9a4.5 4.5 0 0 1 4.4 5.5l-1 4.4a2.3 2.3 0 0 1-4 .9L14.3 16H9.7l-1.6 1.8a2.3 2.3 0 0 1-4-.9l-1-4.4A4.5 4.5 0 0 1 7.5 7z"/><path d="M8 10v3M6.5 11.5h3M15.5 11h.01M17.5 13h.01"/></svg><span data-i18n="Category.Game">Game</span></button>
<button data-t="launcher" onclick="selectTab('launcher')"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><rect x="6" y="6" width="12" height="12" rx="2"/><rect x="9.5" y="9.5" width="5" height="5" rx=".8"/><path d="M9 2.5V6M15 2.5V6M9 18v3.5M15 18v3.5M2.5 9H6M2.5 15H6M18 9h3.5M18 15h3.5"/></svg><span data-i18n="Category.Launcher">Launcher</span></button>
<button data-t="appearance" onclick="selectTab('appearance')"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3a9 9 0 1 0 0 18c.9 0 1.5-.7 1.5-1.5 0-.4-.15-.75-.4-1.05-.25-.3-.4-.65-.4-1.05 0-.85.7-1.5 1.5-1.5H16a5 5 0 0 0 5-5c0-4.35-4-7.9-9-7.9z"/><circle cx="7.5" cy="11.5" r="1.1"/><circle cx="10.5" cy="7.5" r="1.1"/><circle cx="15.5" cy="8.5" r="1.1"/></svg><span data-i18n="Category.Appearance">Appearance</span></button>
<button data-t="info" onclick="selectTab('info')"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M12 11v5.5M12 7.6h.01"/></svg><span data-i18n="Category.Info">Info</span></button>
</div>
<div class="sp"></div>
</nav>
<div class="mc">
<div class="db" id="db">
<div class="pn on" id="pn-game">
<h2 class="pt" data-i18n="Category.Game">Game</h2>
<div class="gp">
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="7" width="18" height="10" rx="1.5"/><path d="M7 10v4M11 10v4M15 10v4M7 17v3M12 17v3M17 17v3"/></svg></span>
<div class="tx"><h4 data-i18n="Main.MemoryAllocation">Memory Allocation</h4><p data-i18n="Main.MemoryDesc">Set the amount of RAM to allocate for Minecraft</p><div class="hn" data-i18n="Main.MemoryRecommend">Recommended: 4096 MB (4GB)</div></div>
<div class="sct"><input class="in w-num" type="text" id="sMemory"><span>MB</span></div></div>
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M5 10h12v4a6 6 0 0 1-6 6h0a6 6 0 0 1-6-6z"/><path d="M17 11h1.5a2.5 2.5 0 0 1 0 5H16.5M9 3.5c-1 1 1 2 0 3.5M13 3.5c-1 1 1 2 0 3.5"/></svg></span>
<div class="tx"><h4 data-i18n="Main.JavaTitle">Java</h4><p data-i18n="Main.JavaDesc">Use a Java already installed on this computer. Automatic picks the right version for each game.</p><div class="hn" id="sJavaHint"></div></div>
<div class="sct"><div class="dd w-java" id="sJava"></div><button class="nbtn" onclick="send('java_browse')" data-i18n="Main.JavaBrowse">Browse</button></div></div>
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"/></svg></span>
<div class="tx"><h4 data-i18n="Main.FullscreenTitle">Fullscreen Mode</h4><p data-i18n="Main.FullscreenDesc">Launch Minecraft in fullscreen</p></div>
<div class="sct"><label class="sw"><input type="checkbox" id="sFullscreen"><i></i></label></div></div>
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="5" width="18" height="14" rx="2"/><path d="M14 9h3v3M10 15H7v-3"/></svg></span>
<div class="tx"><h4 data-i18n="Main.WindowSizeTitle">Window Size</h4><p data-i18n="Main.WindowSizeDesc">Set the size of the Minecraft window</p></div>
<div class="sct"><input class="in w-sz" type="text" id="sWidth"><span>×</span><input class="in w-sz" type="text" id="sHeight"></div></div>
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="7" rx="1.5"/><rect x="3" y="13" width="18" height="7" rx="1.5"/><path d="M7 7.5h.01M7 16.5h.01"/></svg></span>
<div class="tx"><h4 data-i18n="Main.ServerTitle">Server IP</h4><p data-i18n="Main.ServerDesc">Connect to a specific server on launch</p></div>
<div class="sct"><input class="in w-ip" type="text" id="sServer" spellcheck="false" placeholder="play.example.com:25565"></div></div>
</div>
</div>
<div class="pn" id="pn-launcher">
<h2 class="pt" data-i18n="Category.Launcher">Launcher</h2>
<div class="gp">
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/></svg></span>
<div class="tx"><h4 data-i18n="Main.LanguageTitle">Language</h4><p data-i18n="Main.LanguageDesc">Select launcher language</p></div>
<div class="sct"><div class="dd" id="sLanguage"></div></div></div>
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 8h18M8 15h8"/></svg></span>
<div class="tx"><h4 data-i18n="Main.BehaviorTitle">Launch Behavior</h4><p data-i18n="Main.BehaviorDesc">What to do with launcher after game starts</p></div>
<div class="sct"><div class="dd" id="sBehavior"></div></div></div>
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M4 5h16v11H9l-5 4z"/><path d="M9 10.5h.01M15 10.5h.01"/></svg></span>
<div class="tx"><h4 data-i18n="Main.RpcTitle">Discord RPC</h4><p data-i18n="Main.RpcDesc">Enable Discord Rich Presence</p></div>
<div class="sct"><label class="sw"><input type="checkbox" id="sRpc"><i></i></label></div></div>
</div>
<div class="sc" data-i18n="Section.InGame">While playing</div>
<div class="gp">
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="16" rx="2"/><path d="M7 9l3 3-3 3M13 15h4"/></svg></span>
<div class="tx"><h4 data-i18n="Main.OpenLoggerTitle">Open Logger When Launching</h4><p data-i18n="Main.OpenLoggerDesc">Automatically opens the log console when the game launches</p></div>
<div class="sct"><label class="sw"><input type="checkbox" id="sLogger"><i></i></label></div></div>
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3l7.5 3v5.5c0 4.4-3.1 8.2-7.5 9.5-4.4-1.3-7.5-5.1-7.5-9.5V6z"/><path d="M9 12l2 2 4-4"/></svg></span>
<div class="tx"><h4 data-i18n="Main.WatchdogTitle">Crash &amp; Freeze Detection</h4><p data-i18n="Main.WatchdogDesc">If the game crashes or freezes and stays on screen, hides it, brings the launcher forward and asks what to do.</p></div>
<div class="sct"><label class="sw"><input type="checkbox" id="sWatchdog"><i></i></label></div></div>
</div>
<div class="sc" data-i18n="Section.System">System</div>
<div class="gp">
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><rect x="6" y="6" width="12" height="12" rx="2"/><rect x="9.5" y="9.5" width="5" height="5" rx=".8"/><path d="M9 2.5V6M15 2.5V6M9 18v3.5M15 18v3.5M2.5 9H6M2.5 15H6M18 9h3.5M18 15h3.5"/></svg></span>
<div class="tx"><h4 data-i18n="Main.GpuTitle">GPU Acceleration</h4><p data-i18n="Main.GpuDesc">Moves more of the interface rendering and video decoding to the GPU. Turn off if you see graphical glitches. Requires a launcher restart.</p></div>
<div class="sct"><label class="sw"><input type="checkbox" id="sGpu"><i></i></label></div></div>
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M4 18a8 8 0 1 1 16 0"/><path d="M12 18l4-6"/></svg></span>
<div class="tx"><h4 data-i18n="Main.PerfTitle">Performance Mode</h4><p data-i18n="Main.PerfDesc">Disables blur effects, particles and the 3D character to reduce CPU and GPU usage, especially with custom wallpapers.</p></div>
<div class="sct"><label class="sw"><input type="checkbox" id="sPerf"><i></i></label></div></div>
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M20 12a8 8 0 1 1-2.34-5.66M20 4v5h-5"/></svg></span>
<div class="tx"><h4 data-i18n="Main.RestartTitle">Restart Launcher</h4><p data-i18n="Main.RestartDesc">Having issues? Closes and reopens the launcher.</p></div>
<div class="sct"><button class="dng" onclick="send('restart')" data-i18n="Main.RestartButton">Restart</button></div></div>
</div>
</div>
<div class="pn" id="pn-appearance">
<h2 class="pt" data-i18n="Category.Appearance">Appearance</h2>
<div class="gp">
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3a9 9 0 1 0 0 18c.9 0 1.5-.7 1.5-1.5 0-.4-.15-.75-.4-1.05-.25-.3-.4-.65-.4-1.05 0-.85.7-1.5 1.5-1.5H16a5 5 0 0 0 5-5c0-4.35-4-7.9-9-7.9z"/><circle cx="7.5" cy="11.5" r="1.1"/><circle cx="10.5" cy="7.5" r="1.1"/><circle cx="15.5" cy="8.5" r="1.1"/></svg></span>
<div class="tx"><h4 data-i18n="Main.AccentTitle">Accent Color</h4><p data-i18n="Main.AccentDesc">Auto picks the color from your wallpaper.</p></div>
<div class="sct"><div class="acr" id="sAccent"></div></div></div>
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M12 3a9 9 0 0 1 0 18z" fill="currentColor"/></svg></span>
<div class="tx"><h4 data-i18n="Main.ThemeTitle">Theme</h4><p data-i18n="Main.ThemeDesc">Background tone of panels, menus and the title bar.</p></div>
<div class="sct"><div class="dd" id="sTheme"></div></div></div>
<div class="cd fx"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z"/></svg></span>
<div class="tx"><h4 data-i18n="Main.BlurTitle">Blur</h4><p data-i18n="Main.BlurDesc">Frosted glass blur behind panels and cards. 0% turns it off.</p></div>
<div class="sct"><span class="rv" id="sBlurV">100%</span><input type="range" class="rg" id="sBlur" min="0" max="200" step="5" value="100"></div></div>
<div class="cd fx"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="12" height="12" rx="1.5"/><rect x="9" y="9" width="12" height="12" rx="1.5"/></svg></span>
<div class="tx"><h4 data-i18n="Main.TransparencyTitle">Transparency</h4><p data-i18n="Main.TransparencyDesc">How see-through panels are. Lower it for solid surfaces that are easier to read on bright wallpapers.</p></div>
<div class="sct"><span class="rv" id="sTranspV">100%</span><input type="range" class="rg" id="sTransp" min="0" max="100" step="5" value="100"></div></div>
<div class="cd fx"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="7" r="3.5"/><path d="M5 21c.8-4 3.6-6.5 7-6.5s6.2 2.5 7 6.5"/></svg></span>
<div class="tx"><h4 data-i18n="Main.Skin3DTitle">3D Character</h4><p data-i18n="Main.Skin3DDesc">Shows your skin as a 3D character on the home page.</p></div>
<div class="sct"><label class="sw"><input type="checkbox" id="sSkin3d"><i></i></label></div></div>
<div class="cd gone"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="15" width="18" height="6" rx="3"/><path d="M7 18h.01M11 18h2M17 18h.01"/><path d="M8 4h8M10 8h4"/></svg></span>
<div class="tx"><h4 data-i18n="Main.DockTitle">Dock</h4><p data-i18n="Main.DockDesc">Labels of the buttons at the bottom of the home page.</p></div>
<div class="sct"><div class="dd" id="sDock"></div></div></div>
<div class="hn fxn" id="fxNote" data-i18n="Main.PerfOverrides">Performance Mode is on, so these are turned off. You can change them after turning it off in Advanced.</div>
</div>
<div class="sc" id="wpSc">Wallpaper</div>
<div class="gp">
<div class="cd ex wide"><div class="eh"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="16" rx="2"/><circle cx="9" cy="10" r="2"/><path d="M21 16l-5-5-9 9"/></svg></span>
<div class="tx"><h4 id="wpH">Custom Wallpaper</h4><p id="wpP">PNG, WebP, JPG and MP4 supported. The interface adapts to wallpaper colors.</p><p data-i18n="Main.WallpaperWarn" style="color:#ff9a8c">Custom wallpapers aren't optimized as well as our default wallpaper.</p></div>
<div class="sct"><button class="sbtn" id="wpAdd" onclick="send('wp_add')">Add</button></div></div>
<div class="eb"><div class="wpw"><div class="wpv" id="wpv"><div class="wpm"><i></i><b></b></div></div><div class="wpg" id="wpGrid"></div></div></div></div>
</div>
</div>
<div class="pn" id="pn-info">
<h2 class="pt" data-i18n="Category.Info">Info</h2>
<div class="gp">
<div class="cd"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M12 11v5.5M12 7.6h.01"/></svg></span>
<div class="tx"><h4 data-i18n="Main.VersionInfoTitle">Version Info</h4><p data-i18n="Main.VersionInfoDesc">Current launcher version</p></div>
<div class="sct"><div class="ver" id="launcherVersion">-</div></div></div>
<div class="cd warn"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3l9.5 17h-19z"/><path d="M12 10v4M12 17h.01"/></svg></span>
<div class="tx"><h4 data-i18n="Main.WarningTitle">Warning</h4><p data-i18n="Main.WarningText">Please download Nelian Launcher only from our official GitHub repository (github.com/igYwix/nelian-client) or from our Website (NelianClient.com). If you download or use the launcher from an unofficial source, we cannot guarantee its safety or take responsibility for any resulting issues or damages.</p></div></div>
<div class="cd ex wide"><div class="eh"><span class="ri"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M6 3h9l4 4v14H6z"/><path d="M9 11h7M9 15h7"/></svg></span>
<div class="tx"><h4 data-i18n="Main.ChangelogTitle">Changelog</h4><p data-i18n="Main.ChangelogDesc">Latest release notes for Nelian Launcher</p></div></div>
<div class="eb"><div class="lgx" id="changelog">...</div></div></div>
</div>
</div>
</div>
</div>
</div>
""";

        public const string Js = """
let settings=null,versions=[];
const L=o=>(o[1]&&i18n[o[1]])||o[2];
function ddInit(id,opts,cb){const e=$(id);e._o=opts;e._cb=cb;e.innerHTML='<span class="dv"></span><i class="dc"></i><div class="dl"></div>';e.onclick=ev=>{ev.stopPropagation();const o=e.classList.contains("open");ddClose();if(!o)e.classList.add("open")};ddDraw(e)}
function ddDraw(e){
e.querySelector(".dl").innerHTML=e._o.map(o=>`<div class="di${o[0]===e._v?" on":""}" data-v="${esc(o[0])}">${esc(L(o))}</div>`).join("");
const c=e._o.find(o=>o[0]===e._v);
e.querySelector(".dv").textContent=c?L(c):(e._v||"");
e.querySelectorAll(".di").forEach(d=>d.onclick=ev=>{ev.stopPropagation();e._v=d.dataset.v;ddDraw(e);ddClose();if(e._cb)e._cb()})
}
const ddSet=(id,v)=>{const e=$(id);e._v=v;ddDraw(e)};
const ddGet=id=>$(id)._v||"";
function ddClose(){document.querySelectorAll(".dd.open").forEach(x=>x.classList.remove("open"))}
document.addEventListener("click",ddClose);
function quickSave(){send("save_settings",collectSettings())}
function settingsInit(){
ddInit("sVersionType",[["Nelian",null,"Nelian"],["Vanilla",null,"Vanilla"]],()=>{syncFields();quickSave()});
ddInit("sVersion",[],quickSave);
ddInit("sNelianVersion",[["1.21",null,"1.21.11"],["1.8.9",null,"1.8.9"]],quickSave);
ddInit("sBehavior",[["KeepOpen","Main.BehaviorKeepOpen","Keep Open"],["Minimize","Main.BehaviorMinimize","Minimize (Default)"],["Close","Main.BehaviorClose","Close"]],quickSave);
ddInit("sLanguage",[["en",null,"English"],["tr",null,"Türkçe"]],quickSave);
ddInit("sJava",[["","Main.JavaAuto","Automatic (recommended)"]],()=>send("java_set",{path:ddGet("sJava")}));
["sMemory","sWidth","sHeight"].forEach(k=>$(k).oninput=function(){this.value=this.value.replace(/\D/g,"")});
$("sFullscreen").onchange=()=>{syncFields();quickSave()};
// Settings apply as soon as they change (no Save button), like a native settings page.
["sMemory","sServer","sWidth","sHeight"].forEach(k=>{$(k).onchange=quickSave;$(k).addEventListener("keydown",e=>{if(e.key==="Enter")e.target.blur()})});
["sRpc","sLogger","sWatchdog"].forEach(k=>$(k).onchange=quickSave);
$("sPerf").onchange=()=>{perfSet($("sPerf").checked);fxSync();quickSave()};
ddInit("sTheme",[["default","Main.ThemeDefault","Nelian (Default)"],["oled","Main.ThemeOled","OLED Black"],["graphite","Main.ThemeGraphite","Graphite"]],()=>{uiSet({theme:ddGet("sTheme")});quickSave()});
ddInit("sDock",[["hover","Main.DockHover","On hover"],["open","Main.DockOpen","Always open"],["closed","Main.DockClosed","Always closed"]],()=>{uiSet({dock:ddGet("sDock")});quickSave()});
const fxRead=()=>({blur:+$("sBlur").value,transp:+$("sTransp").value,skin3d:$("sSkin3d").checked});
["sBlur","sTransp"].forEach(k=>{
$(k).oninput=()=>{rgDraw(k);uiSet(fxRead())};
$(k).onchange=()=>{rgDraw(k);uiSet(fxRead());quickSave()}
});
$("sSkin3d").onchange=()=>{uiSet(fxRead());quickSave()};
acRender();
$("sGpu").onchange=()=>{quickSave();showRestartPrompt()};
moveInd();
}
let javaData={sel:"",items:[]};
function javaName(i){const h=i.path.replace(/[\\/]bin[\\/][^\\/]+$/,"").split(/[\\/]/).pop();return i.label+" ("+h+")"}
function setJava(d){
javaData={sel:d&&d.sel||"",items:d&&Array.isArray(d.items)?d.items:[]};
const e=$("sJava");if(!e)return;
e._o=[["","Main.JavaAuto","Automatic (recommended)"]].concat(javaData.items.map(i=>[i.path,null,javaName(i)]));
e._v=javaData.sel;ddDraw(e);
const it=javaData.items.find(i=>i.path===javaData.sel);
let h=javaData.sel;
if(it&&it.major>0&&it.major<21)h+="\n"+(i18n["Main.JavaOld"]||"Games that need a newer Java use the automatic one.");
$("sJavaHint").textContent=h;$("sJavaHint").style.whiteSpace="pre-line"
}
function setSettings(d){settings=d&&typeof d==="object"?d:null;renderSettings()}
function setVersions(l){versions=Array.isArray(l)?l:[];renderVersions()}
function renderVersions(){
const e=$("sVersion");
const cur=(settings&&settings.selectedVersion)||e._v||"";
const l=versions.slice();
if(cur&&!l.includes(cur))l.unshift(cur);
e._o=l.map(v=>[v,null,v]);e._v=cur;ddDraw(e)
}
function renderSettings(){
wpRender();
const s=settings;if(!s)return;
document.documentElement.lang=s.language==="tr"?"tr":"en";
ddSet("sVersionType",s.versionType);ddSet("sNelianVersion",s.nelianVersion||"1.8.9");ddSet("sBehavior",s.launchBehavior);ddSet("sLanguage",s.language);
[["sServer",s.serverIp],["sMemory",s.memory],["sWidth",s.windowWidth],["sHeight",s.windowHeight]].forEach(([k,v])=>$(k).value=v??"");
[["sFullscreen",s.fullscreen],["sRpc",s.discordRpc],["sLogger",s.openLogger],["sWatchdog",s.crashWatchdog],["sGpu",s.gpuAcceleration],["sPerf",s.performanceMode]].forEach(([k,v])=>$(k).checked=!!v);
perfSet(!!s.performanceMode);
uiSet({blur:s.uiBlur??100,transp:s.uiTransparency??100,skin3d:s.uiSkin3d!==false,accent:s.accent||"auto",theme:s.theme||"default",dock:s.dock||"hover"});
$("sBlur").value=uiP.blur;$("sTransp").value=uiP.transp;$("sSkin3d").checked=!!uiP.skin3d;
rgDraw("sBlur");rgDraw("sTransp");
ddSet("sTheme",uiP.theme||"default");
ddSet("sDock",uiP.dock||"hover");
acRender();fxSync();
renderVersions();syncFields()
}
function rgDraw(k){
const e=$(k),v=+e.value,mx=+e.max||100;
e.style.setProperty("--p",(v/mx*100)+"%");
txt(k+"V",v+"%")
}
function fxSync(){
const p=$("sPerf").checked;
document.querySelectorAll(".cd.fx").forEach(c=>c.classList.toggle("off",p));
$("fxNote").classList.toggle("show",p)
}
const ACC=["#6f5fd0","#3b82f6","#06b6d4","#22c55e","#eab308","#f97316","#ef4444","#ec4899"];
function acCol(x){const c=hexHS(x);return c?"rgb("+wpHS(c[0],c[1],.46)+")":x}
function acMark(){
const cur=uiP.accent||"auto",cus=cur!=="auto"&&!ACC.includes(cur);
document.querySelectorAll("#sAccent .acs").forEach(b=>{
const on=b.classList.contains("cus")?cus:b.dataset.v===cur;
b.classList.toggle("on",on);
if(b.classList.contains("cus")&&cus)b.style.setProperty("--c",acCol(cur))
})
}
function acPick(v,save){uiSet({accent:v});acMark();if(save!==false)quickSave()}
function acRender(){
const r=$("sAccent");if(!r)return;
r.textContent="";
const mk=(cls,v,tip)=>{
const b=document.createElement("button");
b.className="acs "+cls;b.dataset.v=v;b.title=tip;
if(cls==="")b.style.setProperty("--c",acCol(v));
b.onclick=e=>{e.stopPropagation();if(!b.classList.contains("cus"))acPick(v)};
r.appendChild(b);return b
};
mk("auto","auto",i18n["Main.AccentAuto"]||"Auto (wallpaper)");
ACC.forEach(c=>mk("",c,c));
const cb=mk("cus","",i18n["Main.AccentCustom"]||"Custom"),inp=document.createElement("input");
inp.type="color";
const cur=uiP.accent||"auto";
inp.value=cur!=="auto"?cur:"#6f5fd0";
inp.oninput=()=>acPick(inp.value.toLowerCase(),false);
inp.onchange=()=>acPick(inp.value.toLowerCase());
inp.onclick=e=>e.stopPropagation();
cb.appendChild(inp);
acMark()
}
function syncFields(){
const van=ddGet("sVersionType")==="Vanilla";
$("vs").classList.add("show");
$("sVersion").classList.toggle("hid",!van);$("sNelianVersion").classList.toggle("hid",van);
if(!van&&!$("sNelianVersion")._v)ddSet("sNelianVersion","1.8.9");
const v=$("sVersion");
if(van&&!v._v&&v._o.length){v._v=v._o[0][0];ddDraw(v)}
const f=$("sFullscreen").checked;
$("sWidth").disabled=f;$("sHeight").disabled=f
}
function collectSettings(){
return{
versionType:ddGet("sVersionType"),selectedVersion:ddGet("sVersion"),nelianVersion:ddGet("sNelianVersion")||"1.8.9",serverIp:$("sServer").value,
launchBehavior:ddGet("sBehavior"),language:ddGet("sLanguage"),
memory:parseInt($("sMemory").value,10)||4096,
windowWidth:parseInt($("sWidth").value,10)||1600,
windowHeight:parseInt($("sHeight").value,10)||900,
fullscreen:$("sFullscreen").checked,discordRpc:$("sRpc").checked,
openLogger:$("sLogger").checked,
crashWatchdog:$("sWatchdog").checked,
gpuAcceleration:$("sGpu").checked,
performanceMode:$("sPerf").checked,
uiBlur:+$("sBlur").value,uiTransparency:+$("sTransp").value,uiSkin3d:$("sSkin3d").checked,
accent:uiP.accent||"auto",theme:ddGet("sTheme")||"default",dock:ddGet("sDock")||"hover"
}
}
function moveInd(){
const b=document.querySelector("#tb button.on"),i=$("ind");if(!b)return;
i.style.transform="translateY("+(b.offsetTop+(b.offsetHeight-18)/2)+"px)";
const s=b.querySelector("span");txt("dpt",s?s.textContent:"")
}
// One tab is shown at a time; switching starts it at the top.
function selectTab(n){
const p=$("pn-"+n),b=document.querySelector('#tb button[data-t="'+n+'"]');if(!p||!b)return;
const same=p.classList.contains("on");
document.querySelectorAll("#tb button").forEach(x=>x.classList.toggle("on",x===b));
document.querySelectorAll(".pn").forEach(x=>x.classList.toggle("on",x===p));
if(!same)$("db").scrollTop=0;
ddClose();moveInd()
}
const spy=()=>{},fitLast=()=>{};
function openSettings(t){
if(busy)return;
renderSettings();
$("dr").classList.add("open");$("bd").classList.add("open");
try{parent.__nel.nav.settings(true)}catch(e){}
moveInd();
send("java_list");
if(typeof t==="string")hlField(t);
try{parent.__nel&&parent.__nel.tour&&parent.__nel.tour("settings")}catch(e){}
}
document.addEventListener("keydown",e=>{if(e.key==="F1"&&$("dr").classList.contains("open")){e.preventDefault();e.stopImmediatePropagation();try{parent.__nel.tour("settings",1)}catch(x){}}},true);
let hlTimer=0;
function hlField(id){
const el=$(id),card=el&&el.closest(".cd");
if(!card)return;
const pn=card.closest(".pn");if(pn)selectTab(pn.id.slice(3));
clearTimeout(hlTimer);
document.querySelectorAll(".cd.hl").forEach(c=>c.classList.remove("hl"));
setTimeout(()=>{
card.scrollIntoView({block:"center",behavior:"smooth"});
void card.offsetWidth;
card.classList.add("hl");
hlTimer=setTimeout(()=>card.classList.remove("hl"),2700)
},300)
}
function closeSettings(){ddClose();$("dr").classList.remove("open");$("bd").classList.remove("open");try{parent.__nel.nav.settings(false)}catch(e){}}
function saveSettings(){send("save_settings",collectSettings());closeSettings()}
function settingsSaved(h){}
let wpData={selected:"",items:[]},wpPN="";
const WPK={
s:["Section.Wallpaper","WALLPAPER"],
h:["Main.WallpaperTitle","Custom Wallpaper"],
p:["Main.WallpaperDesc","PNG, WebP, JPG and MP4 supported. The interface adapts to wallpaper colors."],
a:["Main.Add","Add"],
d:["Main.Default","Default"]
};
const wpT=k=>{const v=i18n[WPK[k][0]];return v&&v!==WPK[k][0]?v:WPK[k][1]};
function wpBusy(b){const e=$("wpAdd");if(!e)return;e.disabled=!!b;e.textContent=b?"...":wpT("a")}
function wpSet(d){
wpData={selected:d&&d.selected||"",items:d&&Array.isArray(d.items)?d.items:[]};
wpApply(wpData.items.find(x=>x.name===wpData.selected)||null);
wpBusy(false);
wpGrid()
}
function wpPreview(n){
const name=n===null?wpData.selected:n,v=$("wpv");
wpPN=name;
if(!v)return;
const it=wpData.items.find(x=>x.name===name);
if(!it){v.style.backgroundImage="var(--defbg)";v.style.setProperty("--pa","111,95,208");return}
wpMeta(it).then(m=>{
if(wpPN!==name)return;
if(m.t)v.style.backgroundImage="url("+m.t+")";
v.style.setProperty("--pa",m.c?wpHS(m.c[0],m.c[1],.46):"111,95,208")
})
}
function wpPick(n){
if(n===wpData.selected)return;
wpData.selected=n;
wpApply(wpData.items.find(x=>x.name===n)||null);
send("wp_select",{name:n});
document.querySelectorAll(".wpt").forEach(t=>t.classList.toggle("on",t.dataset.n===n));
wpPreview(null)
}
function wpRemove(n){
if(wpData.selected===n)wpPick("");
wpDrop(n);
setTimeout(()=>send("wp_delete",{name:n}),400)
}
function wpTile(name,label,bg,it){
const e=document.createElement("div");
e.className="wpt"+(wpData.selected===name?" on":"");
e.dataset.n=name;
if(bg)e.style.backgroundImage=bg;
const tg=document.createElement("span");
tg.className="wtg";tg.textContent=label;e.appendChild(tg);
e.onclick=()=>wpPick(name);
e.onmouseenter=()=>wpPreview(name);
e.onmouseleave=()=>wpPreview(null);
if(it){
const rm=document.createElement("span");
rm.className="rm";rm.textContent="×";
rm.onclick=ev=>{ev.stopPropagation();wpRemove(name)};
e.appendChild(rm);
wpMeta(it).then(m=>{if(m.t)e.style.backgroundImage="url("+m.t+")"})
}
return e
}
let wpGridKey="";
function wpGrid(force){
const g=$("wpGrid");if(!g)return;
const key=wpT("d")+"|"+wpData.items.map(i=>i.name+":"+i.v).join("|");
if(!force&&key===wpGridKey&&g.childElementCount){
g.querySelectorAll(".wpt").forEach(t=>t.classList.toggle("on",t.dataset.n===wpData.selected));
return
}
wpGridKey=key;
const f=document.createDocumentFragment();
f.appendChild(wpTile("",wpT("d"),"var(--defbg)",null));
wpData.items.forEach(it=>f.appendChild(wpTile(it.name,(it.video?"▶ ":"")+it.name,"",it)));
g.textContent="";g.appendChild(f);
wpPreview(null)
}
function wpRender(){
txt("wpSc",wpT("s"));txt("wpH",wpT("h"));txt("wpP",wpT("p"));
const a=$("wpAdd");if(a&&!a.disabled)a.textContent=wpT("a");
wpGrid()
}
""";
    }
}
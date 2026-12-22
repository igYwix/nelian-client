namespace Nelian.Services.UI.HTML
{
    internal static class ModrinthMainIndex
    {
        public static readonly string Html = Template
            .Replace("%%BASE_CSS%%", UiBase.Css)
            .Replace("%%OVERLAYS%%", UiBase.Overlays)
            .Replace("%%BASE_JS%%", UiBase.Js);

        // Native two-pane layout (like Settings): instance list on the left, the selected instance on the right.
        private const string Template = """
<!DOCTYPE html>
<html lang="tr">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>Nelian Instances</title>
<style>
%%BASE_CSS%%
.lay{position:fixed;inset:0;display:grid;grid-template-columns:272px minmax(0,1fr)}
.sd{display:flex;flex-direction:column;min-height:0;padding:24px 10px 14px 18px;animation:up .55s var(--e) backwards}
.dh{display:flex;align-items:center;gap:12px;margin:8px 0 18px}
.dt{min-width:0;padding-right:.2em;font-size:20px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.sa{display:flex;gap:8px;margin:0 8px 14px 0}
.dsc{flex:1;height:38px;display:flex;align-items:center;justify-content:center;gap:8px;border-radius:6px;color:#fff;font-size:12px;font-weight:600;background:var(--pu);border:1px solid rgba(var(--plr),.25);transition:transform .25s var(--e),filter .2s}
.dsc:hover{filter:brightness(1.1)}
.dsc:active{}
.dsc svg{width:16px;height:16px}
.adb{width:38px;height:38px;flex:none;display:grid;place-items:center;border-radius:6px;color:#ddd;background:rgba(255,255,255,.05);border:1px solid var(--bd);transition:background .2s,color .2s,transform .25s var(--e)}
.adb:hover{color:#fff;background:rgba(255,255,255,.09)}
.adb:active{}
.adb svg{width:17px;height:17px}
.il{position:relative;flex:1;min-height:0;overflow-y:auto;display:flex;flex-direction:column;gap:3px;padding:2px 8px 2px 0}
.il::-webkit-scrollbar,.cb::-webkit-scrollbar{width:6px}
.il::-webkit-scrollbar-thumb,.cb::-webkit-scrollbar-thumb{background:rgba(255,255,255,.1);border-radius:3px}
.ir{position:relative;width:100%;height:54px;flex:none;display:flex;align-items:center;gap:11px;padding:0 12px 0 10px;border-radius:12px;color:#b4b4bc;text-align:left;transition:background .2s,color .2s;animation:up .5s var(--e) backwards;animation-delay:calc(var(--i,0)*35ms)}
.ir:hover{color:#eee;background:rgba(255,255,255,.045)}
.ir.on{color:#fff;background:rgba(var(--pr),.16)}
.ir.out{animation:rout .3s ease forwards}
@keyframes rout{to{opacity:0;transform:translateX(-16px)}}
.ir .ic{width:34px;height:34px;flex:none;display:grid;place-items:center;border-radius:6px;color:var(--c);background:color-mix(in srgb,var(--c) 16%,transparent)}
.ir .ic svg{width:17px;height:17px}
.ir .tx{flex:1;min-width:0;display:flex;flex-direction:column;gap:2px}
.ir b{overflow:hidden;font-size:13px;font-weight:600;text-overflow:ellipsis;white-space:nowrap}
.ir small{overflow:hidden;color:var(--mut);font-size:11px;text-overflow:ellipsis;white-space:nowrap}
.dot{width:8px;height:8px;flex:none;border-radius:50%;transition:background .3s,box-shadow .3s}
.dot.run{background:#3ccf7a}
.dot.busy{background:#ffc800}
.sind{position:absolute;left:0;top:0;z-index:2;width:3px;height:20px;border-radius:2px;background:var(--pl);opacity:0;pointer-events:none;transition:transform .3s var(--e),opacity .2s}
.sind.on{opacity:1}
.mc{position:relative;display:flex;flex-direction:column;min-width:0;min-height:0;margin:14px 14px 14px 0;overflow:hidden;border-radius:12px;background:rgba(255,255,255,.025);border:1px solid var(--bd);-webkit-backdrop-filter:blur(calc(18px*var(--bk,1)));backdrop-filter:blur(calc(18px*var(--bk,1)))}
.ih{display:flex;align-items:center;gap:18px;padding:26px 28px 18px}
.ih.in{animation:up .45s var(--e) backwards}
.bic{width:68px;height:68px;flex:none;display:grid;place-items:center;border-radius:12px;color:var(--c);background:color-mix(in srgb,var(--c) 16%,transparent);border:1px solid color-mix(in srgb,var(--c) 22%,transparent)}
.bic svg{width:30px;height:30px}
button.bic{position:relative;padding:0;font:inherit;cursor:default;transition:transform .25s var(--e)}
button.bic:active{}
.bie{position:absolute;inset:0;display:grid;place-items:center;border-radius:inherit;color:#fff;background:rgba(0,0,0,.5);opacity:0;transition:opacity .2s}
.bie svg{width:22px;height:22px}
button.bic:hover .bie,button.bic:focus-visible .bie{opacity:1}
button.bic:disabled{cursor:default}button.bic:disabled .bie{display:none}
/* a downloaded modpack's own icon instead of the loader-coloured cube */
.ir .ic.im,.bic.im{background:none;border-color:transparent;overflow:hidden}
.ic.im img,.bic.im img{width:100%;height:100%;object-fit:cover;border-radius:inherit;display:block}
.hx{flex:1;min-width:0}
.hn{overflow:hidden;font-size:24px;font-weight:600;text-overflow:ellipsis;white-space:nowrap}
.hm{display:flex;flex-wrap:wrap;gap:6px;margin-top:8px}
.chip{height:24px;padding:0 10px;display:inline-flex;align-items:center;gap:6px;border-radius:6px;font-size:11px;font-weight:600;color:#c8c8d0;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.06)}
.chip i{width:7px;height:7px;border-radius:50%;background:var(--c)}
.st{min-height:15px;margin-top:7px;color:var(--mut);font-size:11px}
.st.busy{color:#ffc800}
.st.run,.st.done{color:#3ccf7a}
.st.crash{color:#ef6b6b}
.ha2{display:flex;align-items:center;gap:8px;flex:none}
.ab2{width:42px;height:42px;display:grid;place-items:center;border-radius:6px;color:#bbb;background:rgba(255,255,255,.05);border:1px solid var(--bd);transition:background .2s,color .2s,transform .25s var(--e)}
.ab2:hover{color:#fff;background:rgba(255,255,255,.1)}
.ab2:active{}
.ab2 svg{width:17px;height:17px}
.play{height:42px;min-width:118px;padding:0 20px;display:flex;align-items:center;justify-content:center;gap:9px;border-radius:6px;color:#fff;font-size:13px;font-weight:600;background:var(--pu);border:1px solid rgba(var(--plr),.25);transition:transform .25s var(--e),filter .2s}
.play:hover{filter:brightness(1.1)}
.play:active{}
.play svg{width:15px;height:15px}
.play.wait{pointer-events:none;filter:saturate(.6) brightness(.9)}
.play.wait svg{display:none}
.play.wait::before{content:"";width:13px;height:13px;border:2px solid rgba(255,255,255,.3);border-top-color:#fff;border-radius:50%;animation:spin .75s linear infinite}
body.busy .ab2,body.busy .play,body.busy .adb,body.busy .dsc,body.busy .sw{opacity:.45;pointer-events:none}
/* a game is running: only starting another one is locked */
body.game .play{opacity:.45;pointer-events:none}
.ctb{display:flex;align-items:flex-end;justify-content:space-between;gap:14px;padding:0 28px;border-bottom:1px solid rgba(255,255,255,.06)}
.tabs2{position:relative;display:flex;gap:4px}
.tabs2 button{padding:11px 14px;color:#777;font-size:12px;font-weight:600;transition:color .2s}
.tabs2 button:hover{color:#bbb}
.tabs2 button.on{color:#fff}
.tabs2 button span{margin-left:6px;color:#666;font-size:10px;font-weight:600}
.cind{position:absolute;left:0;bottom:-1px;width:0;height:2px;border-radius:2px;background:var(--pl);transition:transform .35s var(--e),width .35s var(--e)}
.cs{position:relative;width:220px;margin-bottom:8px}
.cs svg{position:absolute;left:12px;top:50%;width:15px;height:15px;margin-top:-7.5px;color:#777;pointer-events:none;transition:color .2s}
.cs:focus-within svg{color:var(--pl)}
.cs input{width:100%;height:34px;padding:0 12px 0 34px;border-radius:6px;outline:0;color:#eee;font:inherit;font-size:12px;background:rgba(255,255,255,.05);border:1px solid var(--bd);transition:border-color .2s,background .2s}
.cs input::placeholder{color:#686868}
.cs input:focus{background:rgba(255,255,255,.07);border-color:rgba(var(--plr),.5)}
.cb{flex:1;min-height:0;overflow-y:auto;padding:12px 22px 24px 28px}
.cc{margin:2px 2px 10px;color:var(--mut);font-size:11px}
.xl{display:flex;flex-direction:column;gap:4px}
.it{display:flex;align-items:center;gap:12px;height:48px;flex:none;padding:0 14px 0 9px;border-radius:6px;background:rgba(255,255,255,.035);border:1px solid transparent;transition:background .2s,border-color .2s}
.it:hover{background:rgba(255,255,255,.06);border-color:var(--bd)}
.xl.anim .it{animation:up .4s var(--e) backwards;animation-delay:var(--d,0ms)}
.ii{width:30px;height:30px;flex:none;display:grid;place-items:center;overflow:hidden;border-radius:6px;color:#666;background:rgba(255,255,255,.05);transition:opacity .25s}
.ii img{width:100%;height:100%;object-fit:contain}
.ii svg{width:15px;height:15px}
.tn{flex:1;min-width:0;overflow:hidden;font-size:12px;font-weight:600;text-overflow:ellipsis;white-space:nowrap;transition:color .25s}
.it.off .tn{color:var(--mut)}
.it.off .ii{opacity:.45}
.sw{position:relative;width:40px;height:23px;flex:none;transition:opacity .2s}
.sw input{position:absolute;inset:0;z-index:1;width:100%;height:100%;margin:0;opacity:0;cursor:default}
.sw i{position:absolute;inset:0;border-radius:12px;background:rgba(255,255,255,.12);transition:background .3s,box-shadow .3s}
.sw i::after{content:"";position:absolute;top:3px;left:3px;width:17px;height:17px;border-radius:50%;background:#ddd;transition:transform .4s var(--e),background .3s}
.sw input:checked+i{background:var(--pu)}
.sw input:checked+i::after{transform:translateX(17px);background:#fff}
.xe{padding:50px 20px;color:var(--mut);font-size:12px;text-align:center}
.it.sk{pointer-events:none}
.it.sk .ii,.it.sk .l{background:linear-gradient(90deg,rgba(255,255,255,.04),rgba(255,255,255,.1),rgba(255,255,255,.04));background-size:200% 100%;animation:msh 1.3s linear infinite}
.it.sk .l{height:10px;border-radius:6px}
@keyframes msh{to{background-position:-200% 0}}
.em{flex:1;display:flex;align-items:center;justify-content:center;padding:30px;text-align:center;animation:up .6s var(--e) backwards}
.emi{width:62px;height:62px;margin:0 auto 16px;display:grid;place-items:center;border-radius:12px;color:var(--pl);background:rgba(var(--pr),.12);border:1px solid rgba(var(--plr),.18)}
.emi svg{width:26px;height:26px}
.emt{max-width:340px;color:#9a9aa2;font-size:13px;line-height:1.6;white-space:pre-line}
.emb{display:flex;justify-content:center;gap:8px;margin-top:18px}
.emb button{height:38px;padding:0 18px;display:flex;align-items:center;gap:8px;border-radius:6px;font-size:12px;font-weight:600;transition:transform .25s var(--e),filter .2s,background .2s}
.emb button svg{width:15px;height:15px}
.emb .p1{color:#fff;background:var(--pu)}
.emb .p2{color:#ddd;background:rgba(255,255,255,.06);border:1px solid var(--bd)}
.emb button:hover{filter:brightness(1.12)}
.emb button:active{}
.pg{position:fixed;left:calc(50% + 136px);bottom:30px;z-index:120;width:420px;max-width:calc(100% - 320px);padding:14px 18px;border-radius:12px;background:rgba(var(--sf2r),.92);-webkit-backdrop-filter:blur(calc(20px*var(--bk,1)));backdrop-filter:blur(calc(20px*var(--bk,1)));border:1px solid rgba(255,255,255,.1);box-shadow:0 20px 60px rgba(0,0,0,.45);opacity:0;pointer-events:none;transform:translate(-50%,20px);transition:opacity .3s,transform .5s var(--e)}
.pg.show{opacity:1;transform:translate(-50%,0)}
.pr{display:flex;justify-content:space-between;gap:12px;font-size:12px;font-weight:600}
.pr span:first-child{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.bar{height:6px;margin-top:10px;overflow:hidden;border-radius:3px;background:rgba(255,255,255,.08)}
.bar i{display:block;width:0;height:100%;border-radius:3px;background:var(--pu);transition:width .35s var(--e)}
.pd{min-height:12px;margin-top:8px;overflow:hidden;color:var(--mut);font-size:10px;text-overflow:ellipsis;white-space:nowrap}
/* create dialog: same Windows 11 ContentDialog as the shell's dialogs (Platform/Shell.cs #dlg) */
.cf{position:fixed;inset:0;z-index:250;display:flex;align-items:center;justify-content:center;background:rgba(0,0,0,.4);opacity:0;visibility:hidden;pointer-events:none;transition:opacity .17s linear,visibility 0s .17s}
.cf.show{opacity:1;visibility:visible;pointer-events:auto;transition:opacity .17s linear,visibility 0s}
.cfb{width:448px;max-width:calc(100% - 48px);border-radius:12px;text-align:left;background:rgb(var(--sf2r));border:1px solid rgba(255,255,255,.09);box-shadow:0 32px 64px rgba(0,0,0,.38),0 2px 21px rgba(0,0,0,.3);font-family:"Segoe UI Variable Text","Segoe UI",-apple-system,BlinkMacSystemFont,system-ui,sans-serif;transform:scale(1.05);transition:transform .25s cubic-bezier(0,0,0,1)}
.cf.show .cfb{transform:none}
.cfc{padding:24px;border-radius:12px 12px 0 0;background:rgba(255,255,255,.045)}
.rnt{font:600 20px/28px "Segoe UI Variable Display","Segoe UI",-apple-system,BlinkMacSystemFont,system-ui,sans-serif;color:#fff}
.cfr{display:grid;grid-auto-flow:column;grid-auto-columns:1fr;gap:8px;padding:24px;border-top:1px solid rgba(0,0,0,.25);border-radius:0 0 12px 12px;background:rgba(0,0,0,.12)}
.cfr button{height:32px;padding:0 12px;border-radius:6px;font-size:14px;border:1px solid rgba(255,255,255,.07);border-bottom-color:rgba(255,255,255,.035);transition:background-color .08s linear,color .08s linear}
.cfg{color:#fff;background:rgba(255,255,255,.06)}
.cfg:hover{background:rgba(255,255,255,.084)}
.cfg:active{background:rgba(255,255,255,.03);color:rgba(255,255,255,.79)}
.cfs{color:#111;background:#f2f2f4;border-color:rgba(255,255,255,.08)!important;border-bottom-color:rgba(0,0,0,.14)!important}
.cfs:hover{background:#e2e2e6}
.cfs:active{background:#d0d0d6;color:rgba(0,0,0,.7)}
.cfs:disabled{opacity:.45;pointer-events:none}
.cfr button:focus{outline:none}.cfr button:focus-visible{outline:2px solid #fff;outline-offset:1px}
.rni{width:100%;height:32px;padding:0 11px;border-radius:6px;outline:none;color:#fff;font:inherit;font-size:14px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.08);border-bottom-color:rgba(255,255,255,.55);user-select:text;-webkit-user-select:text}
.rni:hover{background:rgba(255,255,255,.084)}
.rni:focus{background:rgba(0,0,0,.3);border-bottom:2px solid #fff;padding-bottom:1px}
.rni::placeholder{color:rgba(255,255,255,.45)}
.fl{margin-top:16px}
.fl label{display:block;margin:0 0 8px;color:rgba(255,255,255,.79);font-size:14px}
.fl.hide{display:none}
.fr{display:flex;gap:10px}
.fr .fl{flex:1;min-width:0}
.tb{position:relative;display:flex;padding:3px;border-radius:12px;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.06)}
.tb button{position:relative;z-index:1;flex:1;height:28px;border-radius:6px;color:rgba(255,255,255,.6);font-size:13px;transition:color .2s}
.tb button:hover{color:#ccc}
.tb button.on{color:#fff}
.tind{position:absolute;top:3px;left:0;width:0;height:28px;border-radius:6px;background:rgba(255,255,255,.1);box-shadow:inset 0 0 0 1px rgba(255,255,255,.08);transition:transform .5s var(--e),width .5s var(--e)}
.dd{position:relative;height:32px;padding:0 34px 0 11px;display:flex;align-items:center;border-radius:6px;font-size:14px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.08);border-bottom-color:rgba(255,255,255,.035);transition:border-color .2s,opacity .2s}
.dd:hover{border-color:var(--bh)}
.dd.open{background:rgba(255,255,255,.03)}
.dd.dis{opacity:.6;pointer-events:none}
.dv{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.dc{position:absolute;right:15px;top:50%;width:6px;height:6px;margin-top:-6px;border-right:1.5px solid #999;border-bottom:1.5px solid #999;transform:rotate(45deg);transition:transform .35s var(--e),margin .35s var(--e)}
.dd.open .dc{transform:rotate(225deg);margin-top:-1px}
.dl{position:absolute;left:0;right:0;top:calc(100% + 6px);z-index:30;max-height:190px;overflow-y:auto;padding:4px;border-radius:12px;background:rgba(var(--sf2r),.98);border:1px solid var(--bh);box-shadow:0 18px 40px rgba(0,0,0,.5);opacity:0;pointer-events:none;transform:translateY(-6px) scale(.97);transform-origin:top;transition:opacity .2s,transform .35s var(--e)}
.dd.open .dl{opacity:1;pointer-events:auto;transform:none}
.di{padding:8px 12px;border-radius:12px;transition:background .15s}
.di:hover{background:rgba(255,255,255,.07)}
.di.on{background:rgba(var(--pr),.3)}
.mn{position:fixed;z-index:240;min-width:200px;padding:6px;border-radius:12px;background:rgba(var(--sf2r),.96);border:1px solid rgba(255,255,255,.1);box-shadow:0 18px 50px rgba(0,0,0,.45),inset 0 1px 0 rgba(255,255,255,.06);-webkit-backdrop-filter:blur(calc(18px*var(--bk,1)));backdrop-filter:blur(calc(18px*var(--bk,1)));opacity:0;pointer-events:none;transform:scale(.94) translateY(-4px);transform-origin:top right;transition:opacity .18s,transform .35s var(--e)}
.mn.show{opacity:1;pointer-events:auto;transform:none}
.mn button{width:100%;height:36px;display:flex;align-items:center;gap:10px;padding:0 12px;border-radius:6px;color:#ddd;font-size:12px;font-weight:600;text-align:left;transition:background .15s,color .15s}
.mn button svg{width:15px;height:15px;flex:none}
.mn button:hover{color:#fff;background:rgba(255,255,255,.08)}
.mn button.dg{color:#ff8c8c}
.mn button.dg:hover{color:#fff;background:rgba(210,50,50,.85)}
.mn button:disabled{opacity:.4;pointer-events:none}
.mn hr{height:1px;margin:4px 8px;border:0;background:rgba(255,255,255,.08)}
@media(max-width:860px){.lay{grid-template-columns:220px minmax(0,1fr)}.cs{width:150px}.play span{display:none}.play{min-width:42px;padding:0}.pg{left:calc(50% + 110px);max-width:calc(100% - 260px)}}
body.hold *{animation-play-state:paused!important}
body.opaque .mc{background:rgba(var(--sf2r),var(--sa,.97))}
body.opaque .mn,body.opaque .pg{background:rgba(var(--sfr),var(--sa,.97))}
body.perf .sd,body.perf .ir,body.perf .ih.in,body.perf .xl.anim .it,body.perf .em,body.perf .it.sk .ii,body.perf .it.sk .l{animation:none}
/* unified surfaces */
.mc{background:rgba(var(--sf2r),var(--ga,.5));border:1px solid rgba(255,255,255,.08);-webkit-backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(1.2);backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(1.2)}
.mn{border-radius:10px;padding:4px}
/* dropdown list: same everywhere (4px inset, 10px outer / 6px item corners, selected = fill + accent bar) */
.dl{padding:4px;border-radius:10px;background:rgb(var(--sf2r));border:1px solid rgba(255,255,255,.09);box-shadow:0 8px 16px rgba(0,0,0,.28);transform:translateY(-4px);transition:opacity .1s linear,transform .2s var(--e)}
.dd.open .dl{transform:none}
.di+.di{margin-top:2px}
.di{position:relative;height:32px;display:flex;align-items:center;padding:0 12px;border-radius:6px;color:#fff;font-size:13px;font-weight:400;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;transition:background-color .083s linear}
.di:hover{background:rgba(255,255,255,.06)}
.di.on{background:rgba(255,255,255,.08);color:#fff}
.di.on::before{content:"";position:absolute;left:0;top:50%;width:3px;height:16px;margin-top:-8px;border-radius:2px;background:var(--pl)}
/* empty state: a plain icon, no tile around it */
.emi{width:auto;height:auto;margin:0 auto 14px;display:grid;place-items:center;background:none;border:0;border-radius:0;color:rgba(255,255,255,.38)}
.emi svg{width:44px;height:44px;stroke-width:1.3}
/* instance icons */
.ir .ic{border-radius:8px}
</style>
</head>
<body class="hold">
<div class="lay">
<aside class="sd">
<div class="dh"><div class="dt" data-i18n="Modrinth.Instances">Instances</div></div>
<div class="sa">
<button class="dsc" id="dsc" onclick="send('discover')"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M15.5 8.5l-2 5-5 2 2-5z"/></svg><span data-i18n="Modrinth.Discover">Discover</span></button>
<button class="adb" id="addb" onclick="addMenu(this)"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg></button>
</div>
<div class="il" id="gr"></div>
</aside>
<main class="mc" id="mc"></main>
</div>
<div class="pg" id="pg"><div class="pr"><span id="ps"></span><span id="pp">0%</span></div><div class="bar"><i id="pb"></i></div><div class="pd" id="pd"></div></div>
<div class="cf" id="cr"><div class="cfb" role="dialog" aria-modal="true"><div class="cfc">
<div class="rnt" data-i18n="Modrinth.CreateInstance">Create Instance</div>
<div class="fl"><label data-i18n="Modrinth.Name">Name</label><input class="rni" id="cn" maxlength="64" spellcheck="false" autocomplete="off"></div>
<div class="fl"><label data-i18n="Modrinth.Loader">Loader</label><div class="tb" id="cl"></div></div>
<div class="fr">
<div class="fl"><label data-i18n="Modrinth.GameVersion">Minecraft Version</label><div class="dd" id="cv"></div></div>
<div class="fl" id="flv"><label data-i18n="Modrinth.LoaderVersion">Loader Version</label><div class="dd" id="clv"></div></div>
</div>
</div>
<div class="cfr"><button class="cfs" id="cok" onclick="confirmCreate()" data-i18n="Modrinth.Create">Create</button><button class="cfg" onclick="cancelCreate()" data-i18n="Main.CloseCancel">Cancel</button></div>
</div></div>
<div class="mn" id="mn"></div>
%%OVERLAYS%%
<script>
%%BASE_JS%%
let list=[],busy=false,i18n={},sel=null,q="",seen=new Set();
let held=true;
function release(){
if(!held)return;
held=false;
requestAnimationFrame(()=>requestAnimationFrame(()=>document.body.classList.remove("hold")))
}
const S={},tm={},X={};
const TABS=[["mods","Modrinth.TabMods","Mods"],["resourcepacks","Modrinth.TabResourcepacks","Resource Packs"],["shaderpacks","Modrinth.TabShaders","Shaders"]];
const ST=n=>X[n]||(X[n]={tab:"mods",loaded:false,loading:false,data:{},icons:{}});
const T=(k,d)=>i18n[k]||d;
const SV='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">';
const ICO={
help:SV+'<circle cx="12" cy="12" r="8.5"/><path d="M9.7 9.6a2.4 2.4 0 1 1 3.4 2.2c-.7.4-1.1.9-1.1 1.7M12 16.8v.1"/></svg>',
box:SV+'<path d="M21 8l-9-5-9 5v8l9 5 9-5V8z"/><path d="M3.3 7.5L12 12.5l8.7-5M12 22V12.5"/></svg>',
play:'<svg viewBox="0 0 24 24" fill="currentColor"><path d="M8 5.5v13a1 1 0 0 0 1.5.86l10.5-6.5a1 1 0 0 0 0-1.72L9.5 4.64A1 1 0 0 0 8 5.5z"/></svg>',
folder:SV+'<path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7z"/></svg>',
dots:'<svg viewBox="0 0 24 24" fill="currentColor"><circle cx="5" cy="12" r="1.9"/><circle cx="12" cy="12" r="1.9"/><circle cx="19" cy="12" r="1.9"/></svg>',
add:SV+'<path d="M12 5v14M5 12h14"/></svg>',
imp:SV+'<path d="M12 4v11M7 10l5 5 5-5M5 20h14"/></svg>',
exp:SV+'<path d="M12 15V4M7 9l5-5 5 5M5 20h14"/></svg>',
edit:SV+'<path d="M12 20h9"/><path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4 12.5-12.5z"/></svg>',
trash:SV+'<path d="M4 7h16M10 11v6M14 11v6M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12M9 7V4h6v3"/></svg>',
search:SV+'<circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/></svg>',
file:SV+'<path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z"/><path d="M14 3v5h5"/></svg>',
img:SV+'<rect x="3" y="4" width="18" height="16" rx="2"/><circle cx="9" cy="10" r="1.8"/><path d="M21 16l-5-5-9 9"/></svg>',
noimg:SV+'<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M4 4l16 16"/></svg>'
};
const hasIcoN=n=>{const x=list.find(y=>y.name===n);return !!x&&hasIco(x)};
// a picked picture (data URI from C#): cover-cropped to a 256 px square PNG, then saved as the instance's icon.png
function iconCrop(n,src){
const im=new Image();
im.onload=()=>{
try{
const S=256,c=document.createElement("canvas");c.width=c.height=S;
const g=c.getContext("2d"),w=im.naturalWidth,h=im.naturalHeight,k=Math.min(w,h);
g.imageSmoothingQuality="high";
// pixel art (small pictures) stays sharp
g.imageSmoothingEnabled=k>=S;
g.drawImage(im,(w-k)/2,(h-k)/2,k,k,0,0,S,S);
send("save_icon",{name:n,data:c.toDataURL("image/png")})
}catch(e){showToast(T("Modrinth.IconFailed","This image can't be used."),false)}
};
im.onerror=()=>showToast(T("Modrinth.IconFailed","This image can't be used."),false);
im.src=src
}
const cur=()=>list.find(x=>x.name===sel);
const rowOf=n=>[...document.querySelectorAll(".ir")].find(e=>e.dataset.n===n);
function keys(){
const k=new Set(["Modrinth.SetIcon","Modrinth.ChangeIcon","Modrinth.RemoveIcon","Modrinth.IconFailed","Modrinth.DeleteConfirm","Modrinth.NoInstances","Modrinth.NoContentFiles","Modrinth.Rename","Modrinth.OpenFolder","Modrinth.ExportPack","Modrinth.Delete","Modrinth.CreateInstance","Modrinth.ImportPack","Modrinth.LoadingContent","Modrinth.NoVersions","Modrinth.Play","Modrinth.SearchContent","Modrinth.EnabledCount","Modrinth.NoMatches"]);
TABS.forEach(t=>k.add(t[1]));
document.querySelectorAll("[data-i18n]").forEach(e=>k.add(e.dataset.i18n));
return[...k]
}
function applyLanguage(d){
i18n=(d&&d.strings)||{};
document.querySelectorAll("[data-i18n]").forEach(e=>{const v=i18n[e.dataset.i18n];if(v)e.textContent=v});
render(false)
}
const hasIco=x=>typeof x.icon==="string"&&x.icon.startsWith("data:image/");
const insIco=x=>hasIco(x)?`<img src="${esc(x.icon)}" alt="" draggable="false">`:ICO.box;
function setInstances(l){
list=Array.isArray(l)?l:[];
Object.keys(X).forEach(k=>delete X[k]);
if(!cur())sel=list.length?list[0].name:null;
render(true)
}
/* ---------------- left: instance list ---------------- */
function rowHtml(x,i,fresh){
const s=S[x.name]||{},st=s.state==="busy"?"busy":s.state==="run"?"run":"";
return `<button class="ir${x.name===sel?" on":""}" data-n="${esc(x.name)}" style="--c:${esc(x.color)};${fresh?"--i:"+i:"animation:none"}"><span class="ic${hasIco(x)?" im":""}">${insIco(x)}</span><span class="tx"><b>${esc(x.name)}</b><small>${esc([x.mc,x.label].filter(Boolean).join(" • ")||x.sub)}</small></span><span class="dot ${st}"></span></button>`
}
function renderList(){
const g=$("gr");
let f=0;
g.innerHTML='<div class="sind" id="sind"></div>'+list.map(x=>{const fresh=!seen.has(x.name);return rowHtml(x,fresh?f++:0,fresh)}).join("");
list.forEach(x=>seen.add(x.name));
moveSel(true)
}
function moveSel(instant){
const i=$("sind"),r=rowOf(sel);
if(!i)return;
if(!r){i.classList.remove("on");return}
if(instant)i.style.transition="none";
i.style.transform="translateY("+(r.offsetTop+17)+"px)";
i.classList.add("on");
if(instant){i.offsetWidth;i.style.transition=""}
}
function select(n){
if(!n||n===sel)return;
sel=n;q="";
document.querySelectorAll(".ir").forEach(e=>e.classList.toggle("on",e.dataset.n===n));
moveSel(false);
const r=rowOf(n);if(r)r.scrollIntoView({block:"nearest"});
renderDetail(true)
}
/* ---------------- right: selected instance ---------------- */
function render(fresh){
renderList();
renderDetail(fresh)
}
function emptyHtml(){
return `<div class="em"><div><div class="emi">${ICO.help}</div><div class="emt">${esc(T("Modrinth.NoInstances","No instances yet."))}</div>
<div class="emb"><button class="p1" data-e="create">${ICO.add}<span>${esc(T("Modrinth.CreateInstance","Create Instance"))}</span></button><button class="p2" data-e="import">${ICO.imp}<span>${esc(T("Modrinth.ImportPack","Import .mrpack"))}</span></button></div></div></div>`
}
function renderDetail(anim){
const mc=$("mc"),x=cur();
if(!x){mc.innerHTML=emptyHtml();return}
const s=ST(x.name);
const chip=(t,dot)=>`<span class="chip">${dot?"<i></i>":""}${esc(t)}</span>`;
const tabs=TABS.map(t=>`<button class="${t[0]===s.tab?"on":""}" data-t="${t[0]}">${esc(T(t[1],t[2]))}<span></span></button>`).join("");
mc.style.setProperty("--c",x.color);
const it=T(hasIco(x)?"Modrinth.ChangeIcon":"Modrinth.SetIcon",hasIco(x)?"Change Icon":"Set Icon");
mc.innerHTML=`<div class="ih${anim?" in":""}"><button type="button" class="bic${hasIco(x)?" im":""}" data-a="icon" title="${esc(it)}" aria-label="${esc(it)}">${insIco(x)}<span class="bie">${ICO.edit}</span></button>
<div class="hx"><div class="hn">${esc(x.name)}</div><div class="hm">${chip([x.label,x.lv].filter(Boolean).join(" ")||x.sub,true)}${x.mc?chip("Minecraft "+x.mc):""}</div><div class="st" id="hst"></div></div>
<div class="ha2"><button class="ab2" data-a="folder" title="${esc(T("Modrinth.OpenFolder","Open Folder"))}">${ICO.folder}</button><button class="ab2" data-a="more">${ICO.dots}</button><button class="play" data-a="play">${ICO.play}<span>${esc(T("Modrinth.Play","Play"))}</span></button></div></div>
<div class="ctb"><div class="tabs2" id="tabs2"><div class="cind" id="cind"></div>${tabs}</div><div class="cs">${ICO.search}<input id="cq" spellcheck="false" autocomplete="off" placeholder="${esc(T("Modrinth.SearchContent","Search..."))}"></div></div>
<div class="cb" id="cb"></div>`;
$("cq").value=q;
paint(x.name);
moveCind(true);
if(!s.loaded&&!s.loading){s.loading=true;send("get_content",{name:x.name})}
renderContent(anim)
}
function moveCind(instant){
const b=document.querySelector("#tabs2 button.on"),i=$("cind");
if(!b||!i)return;
if(instant)i.style.transition="none";
i.style.width=b.offsetWidth+"px";
i.style.transform="translateX("+b.offsetLeft+"px)";
if(instant){i.offsetWidth;i.style.transition=""}
}
function counts(){
const x=cur();if(!x)return;
const s=ST(x.name);
document.querySelectorAll("#tabs2 button").forEach(b=>{const d=s.data[b.dataset.t];b.querySelector("span").textContent=s.loaded&&d&&d.length?d.length:""});
moveCind(true)
}
function itemHtml(it,icon,i){
return `<div class="it${it.on?"":" off"}" data-f="${esc(it.file)}" style="--d:${Math.min(i,12)*22}ms"><div class="ii">${icon?`<img src="${esc(icon)}" alt="">`:ICO.file}</div><div class="tn">${esc(it.name)}</div><label class="sw"><input type="checkbox"${it.on?" checked":""}><i></i></label></div>`
}
function renderContent(anim){
const x=cur(),box=$("cb");
if(!x||!box)return;
const s=ST(x.name);
if(!s.loaded){
let h="";
for(let i=0;i<7;i++)h+=`<div class="it sk"><div class="ii"></div><div class="tn"><div class="l" style="width:${30+(i*17)%45}%"></div></div></div>`;
box.innerHTML=`<div class="xl">${h}</div>`;
return
}
counts();
const all=s.data[s.tab]||[],ic=s.icons[s.tab]||{},ql=q.trim().toLowerCase();
const d=ql?all.filter(it=>it.name.toLowerCase().includes(ql)):all;
if(!all.length){box.innerHTML=`<div class="xe">${esc(T("Modrinth.NoContentFiles","No files found in this folder"))}</div>`;return}
const on=all.filter(it=>it.on).length;
const head=`<div class="cc">${esc(T("Modrinth.EnabledCount","{0} of {1} enabled").replace("{0}",on).replace("{1}",all.length))}</div>`;
if(!d.length){box.innerHTML=head+`<div class="xe">${esc(T("Modrinth.NoMatches","No matches."))}</div>`;return}
box.innerHTML=head+`<div class="xl${anim?" anim":""}">${d.map((it,i)=>itemHtml(it,ic[it.file],i)).join("")}</div>`;
if(anim)box.scrollTop=0
}
function setContent(n,data){
const s=X[n];
if(!s||!s.loading)return;
s.loading=false;s.loaded=true;
s.data=data||{};
if(n===sel)renderContent(true)
}
function contentFailed(n,m){
const s=X[n];
if(s)s.loading=false;
if(n===sel){const b=$("cb");if(b)b.innerHTML=`<div class="xe">${esc(m||"Error")}</div>`}
showToast(m||"Error",false)
}
function setIcons(n,tab,map){
const s=X[n];
if(!s)return;
s.icons[tab]=map||{};
if(n!==sel||s.tab!==tab)return;
document.querySelectorAll("#cb .it").forEach(r=>{const u=s.icons[tab][r.dataset.f];if(u)r.querySelector(".ii").innerHTML=`<img src="${esc(u)}" alt="">`})
}
function contentToggled(n,tab,f,nf,ok){
const s=X[n];
if(!s)return;
const it=(s.data[tab]||[]).find(x=>x.file===f);
if(!it)return;
if(ok){
const ic=s.icons[tab];
if(ic&&ic[f]){ic[nf]=ic[f];delete ic[f]}
it.file=nf
}else it.on=!it.on;
if(n!==sel||s.tab!==tab)return;
const r=[...document.querySelectorAll("#cb .it")].find(e=>e.dataset.f===f);
if(r){r.dataset.f=it.file;r.classList.toggle("off",!it.on);r.querySelector("input").checked=it.on}
const cc=document.querySelector("#cb .cc"),all=s.data[tab]||[];
if(cc)cc.textContent=T("Modrinth.EnabledCount","{0} of {1} enabled").replace("{0}",all.filter(x=>x.on).length).replace("{1}",all.length)
}
/* ---------------- run state ---------------- */
function paint(n){
const s=S[n]||{},w=s.state==="busy"||s.state==="run";
const r=rowOf(n);
if(r)r.querySelector(".dot").className="dot "+(s.state==="busy"?"busy":s.state==="run"?"run":"");
if(n!==sel)return;
const e=$("hst"),p=document.querySelector("#mc .play");
if(e){e.className="st"+(s.text?" "+s.state:"");e.textContent=s.text||""}
if(p)p.classList.toggle("wait",w)
}
function setCard(n,st,t){
S[n]={state:st,text:t};
clearTimeout(tm[n]);
if(st==="done")tm[n]=setTimeout(()=>{delete S[n];paint(n)},3500);
paint(n)
}
function setBusy(b){busy=!!b;document.body.classList.toggle("busy",busy)}
function setGame(on){document.body.classList.toggle("game",!!on)}
function progress(s,v,m,d){
$("pg").classList.add("show");
const p=m>0?Math.round(v/m*100):0;
txt("ps",s);txt("pp",p+"%");txt("pd",d);
$("pb").style.width=p+"%"
}
function hideProgress(){$("pg").classList.remove("show")}
/* ---------------- dialogs and menus ---------------- */
// delete / rename questions are the shell's dialog (asked from C#: ask_delete / ask_rename)
function askDel(n){const st=S[n]||{};if(st.state==="busy"||st.state==="run")return;send("ask_delete",{name:n})}
function openRename(n){const st=S[n]||{};if(st.state==="busy"||st.state==="run")return;send("ask_rename",{name:n})}
// the user confirmed: animate the row out, then delete
function delOut(n){const r=rowOf(n);if(r)r.classList.add("out");setTimeout(()=>send("delete",{name:n}),r?300:0)}
function renameTo(n,v){if(!v||v===n)return;if(sel===n)sel=v;send("rename",{name:n,newName:v})}
let menuFor=null,menuItems=[];
function openMenu(btn,items,key){
const m=$("mn");
if(menuFor===key){closeMenu();return}
menuFor=key;menuItems=items;
m.innerHTML=items.map((it,i)=>it==="-"?"<hr>":`<button data-m="${i}" class="${it.dg?"dg":""}"${it.dis?" disabled":""}>${it.ico||""}<span>${esc(it.t)}</span></button>`).join("");
m.classList.add("show");
const r=btn.getBoundingClientRect(),w=m.offsetWidth,h=m.offsetHeight;
let y=r.bottom+6;
if(y+h>innerHeight-8){y=r.top-h-6;m.style.transformOrigin="bottom right"}else m.style.transformOrigin="top right";
m.style.left=Math.max(8,Math.min(r.right-w,innerWidth-w-8))+"px";
m.style.top=Math.max(8,y)+"px"
}
function closeMenu(){menuFor=null;$("mn").classList.remove("show")}
$("mn").addEventListener("click",e=>{
const b=e.target.closest("[data-m]");
if(!b)return;
const it=menuItems[+b.dataset.m];
closeMenu();
if(it&&it.fn)it.fn()
});
document.addEventListener("mousedown",e=>{if(menuFor!==null&&!e.target.closest("#mn,[data-a=more],#addb"))closeMenu()},true);
$("gr").addEventListener("scroll",closeMenu,{passive:true});
window.addEventListener("resize",()=>{closeMenu();moveSel(true);moveCind(true)});
window.addEventListener("blur",closeMenu);
function cardMenu(btn,n){
const s=S[n]||{},run=s.state==="busy"||s.state==="run";
openMenu(btn,[
{t:T("Modrinth.Rename","Rename"),ico:ICO.edit,dis:run,fn:()=>openRename(n)},
{t:hasIcoN(n)?T("Modrinth.ChangeIcon","Change Icon"):T("Modrinth.SetIcon","Set Icon"),ico:ICO.img,fn:()=>send("icon",{name:n})},
...(hasIcoN(n)?[{t:T("Modrinth.RemoveIcon","Remove Icon"),ico:ICO.noimg,fn:()=>send("icon_remove",{name:n})}]:[]),
{t:T("Modrinth.OpenFolder","Open Folder"),ico:ICO.folder,fn:()=>send("folder",{name:n})},
{t:T("Modrinth.ExportPack","Export as .mrpack"),ico:ICO.exp,dis:run,fn:()=>send("export",{name:n})},
"-",
{t:T("Modrinth.Delete","Delete"),ico:ICO.trash,dg:true,dis:run,fn:()=>askDel(n)}
],"c:"+n)
}
function addMenu(btn){
if(busy)return;
openMenu(btn,[
{t:T("Modrinth.CreateInstance","Create Instance"),ico:ICO.add,fn:openCreate},
{t:T("Modrinth.ImportPack","Import .mrpack"),ico:ICO.imp,fn:()=>send("import")}
],"add")
}
/* ---------------- create dialog ---------------- */
function moveInd(box,instant){
const b=box&&box.querySelector("button.on"),i=box&&box.querySelector(".tind");
if(!b||!i)return;
if(instant)i.style.transition="none";
i.style.width=b.offsetWidth+"px";
i.style.transform="translateX("+b.offsetLeft+"px)";
if(instant){i.offsetWidth;i.style.transition=""}
}
function ddInit(id,cb){
const e=$(id);
e._o=[];e._v="";e._ph="";e._cb=cb;
e.innerHTML='<span class="dv"></span><i class="dc"></i><div class="dl"></div>';
e.onclick=ev=>{
ev.stopPropagation();
const o=e.classList.contains("open");
ddClose();
if(o)return;
e.classList.add("open");
const l=e.querySelector(".dl"),s=l.querySelector(".di.on");
if(s)l.scrollTop=s.offsetTop-(l.clientHeight-s.offsetHeight)/2
};
e.querySelector(".dl").onclick=ev=>{
const d=ev.target.closest(".di");
if(!d)return;
ev.stopPropagation();
e._v=d.dataset.v;
ddDraw(e);ddClose();
if(e._cb)e._cb(e._v)
}
}
function ddDraw(e){
e.querySelector(".dl").innerHTML=e._o.map(o=>`<div class="di${o[0]===e._v?" on":""}" data-v="${esc(o[0])}">${esc(o[1])}</div>`).join("");
const c=e._o.find(o=>o[0]===e._v);
e.querySelector(".dv").textContent=c?c[1]:e._ph
}
function ddFill(id,opts,v,ph){
const e=$(id);
e._o=opts;e._v=v;e._ph=ph||"";
e.classList.toggle("dis",!opts.length);
ddDraw(e)
}
function ddClose(){document.querySelectorAll(".dd.open").forEach(x=>x.classList.remove("open"))}
document.addEventListener("click",ddClose);
const LOADERS=[["vanilla","Vanilla"],["fabric","Fabric"],["forge","Forge"],["neoforge","NeoForge"]];
const C={loader:"fabric",mc:"",gv:{},lvs:{}};
$("cl").innerHTML='<div class="tind"></div>'+LOADERS.map(l=>`<button data-l="${l[0]}">${l[1]}</button>`).join("");
ddInit("cv",v=>{C.mc=v;loadLoader()});
ddInit("clv",check);
function openCreate(){
$("cn").value="";
ddClose();
$("cr").classList.add("show");
renderSeg(true);
loadGame();
setTimeout(()=>$("cn").focus(),60)
}
function cancelCreate(){ddClose();$("cr").classList.remove("show")}
function renderSeg(instant){
const box=$("cl");
box.querySelectorAll("button").forEach(b=>b.classList.toggle("on",b.dataset.l===C.loader));
moveInd(box,instant);
$("flv").classList.toggle("hide",C.loader==="vanilla")
}
function selLoading(id){ddFill(id,[],"",T("Modrinth.LoadingContent","Loading..."));$(id).dataset.ld="1"}
function selEmpty(id){ddFill(id,[],"",T("Modrinth.NoVersions","No versions found"));delete $(id).dataset.ld}
function autoName(){
const lbl=(LOADERS.find(l=>l[0]===C.loader)||LOADERS[0])[1],base=C.mc?lbl+" "+C.mc:lbl;
let nm=base,i=2;
const taken=new Set(list.map(x=>x.name.toLowerCase()));
while(taken.has(nm.toLowerCase()))nm=`${base} (${i++})`;
$("cn").placeholder=nm
}
function check(){
const lv=$("clv");
$("cok").disabled=!(C.mc&&$("cv")._o.length&&(C.loader==="vanilla"||(lv._v&&lv._o.length)))
}
function loadGame(){
if(C.gv[C.loader]){fillGame();return}
selLoading("cv");selLoading("clv");check();
send("game_versions",{loader:C.loader})
}
function setGameVersions(l,arr){C.gv[l]=Array.isArray(arr)?arr:[];if(l===C.loader)fillGame()}
function fillGame(){
const arr=C.gv[C.loader];
delete $("cv").dataset.ld;
if(!arr.length){C.mc="";selEmpty("cv");selEmpty("clv");autoName();check();return}
const keep=arr.includes(C.mc)?C.mc:arr[0];
ddFill("cv",arr.map(v=>[v,v]),keep);
C.mc=keep;
loadLoader()
}
function loadLoader(){
autoName();
if(C.loader==="vanilla"){check();return}
if(C.lvs[C.loader+"|"+C.mc]){fillLoader();return}
selLoading("clv");check();
send("loader_versions",{loader:C.loader,mc:C.mc})
}
function setLoaderVersions(l,mc,arr){C.lvs[l+"|"+mc]=Array.isArray(arr)?arr:[];if(l===C.loader&&mc===C.mc)fillLoader()}
function fillLoader(){
const arr=C.lvs[C.loader+"|"+C.mc]||[];
delete $("clv").dataset.ld;
if(!arr.length){selEmpty("clv");check();return}
const def=(arr.find(x=>x.s)||arr[0]).v;
ddFill("clv",arr.map(x=>[x.v,x.v+(x.s?"":" (beta)")]),def);
check()
}
function versionsFailed(m){
showToast(m||"Error",false);
["cv","clv"].forEach(id=>{if($(id).dataset.ld)selEmpty(id)});
check()
}
function confirmCreate(){
if($("cok").disabled)return;
const cn=$("cn"),name=cn.value.trim()||cn.placeholder;
sel=name;
send("create",{name,loader:C.loader,mc:C.mc,lv:C.loader==="vanilla"?"":$("clv")._v})
}
function created(n,m){cancelCreate();showToast(m||n,true)}
$("cl").addEventListener("click",e=>{
const b=e.target.closest("[data-l]");
if(!b||b.dataset.l===C.loader)return;
C.loader=b.dataset.l;
renderSeg();
loadGame()
});
$("cn").addEventListener("keydown",e=>{if(e.key==="Enter"){e.preventDefault();confirmCreate()}});
/* ---------------- events ---------------- */
$("gr").addEventListener("click",e=>{const r=e.target.closest(".ir");if(r)select(r.dataset.n)});
$("mc").addEventListener("click",e=>{
const em=e.target.closest("[data-e]");
if(em){if(busy)return;if(em.dataset.e==="create")openCreate();else send("import");return}
const t=e.target.closest("[data-t]");
if(t){
const s=ST(sel);
if(s.tab===t.dataset.t)return;
s.tab=t.dataset.t;
document.querySelectorAll("#tabs2 button").forEach(b=>b.classList.toggle("on",b===t));
moveCind(false);
renderContent(true);
return
}
const b=e.target.closest("[data-a]");
if(!b||busy||!sel)return;
if(b.dataset.a==="more")cardMenu(b,sel);
else send(b.dataset.a,{name:sel})
});
$("mc").addEventListener("input",e=>{if(e.target.id==="cq"){q=e.target.value;renderContent(false)}});
$("mc").addEventListener("change",e=>{
const i=e.target.closest(".sw input");
if(!i||!sel)return;
const r=i.closest(".it"),s=ST(sel);
const it=(s.data[s.tab]||[]).find(x=>x.file===r.dataset.f);
if(!it)return;
it.on=i.checked;
r.classList.toggle("off",!it.on);
const cc=document.querySelector("#cb .cc"),all=s.data[s.tab]||[];
if(cc)cc.textContent=T("Modrinth.EnabledCount","{0} of {1} enabled").replace("{0}",all.filter(x=>x.on).length).replace("{1}",all.length);
send("toggle_content",{name:sel,tab:s.tab,file:it.file,enable:it.on})
});
document.addEventListener("keydown",e=>{
if(e.key==="Escape"){closeMenu();cancelCreate();return}
const typing=/^(INPUT|TEXTAREA)$/.test(document.activeElement&&document.activeElement.tagName);
if(typing||document.querySelector(".cf.show")||!list.length)return;
if(e.key==="ArrowDown"||e.key==="ArrowUp"){
e.preventDefault();
const i=Math.max(0,list.findIndex(x=>x.name===sel)),j=Math.min(list.length-1,Math.max(0,i+(e.key==="ArrowDown"?1:-1)));
select(list[j].name)
}
});
window.mr={release,applyLanguage,setInstances,setCard,setBusy,setGame,setContent,contentFailed,setIcons,contentToggled,progress,hideProgress,setGameVersions,setLoaderVersions,versionsFailed,created,ok:m=>showToast(m,true),error:m=>showToast(m||"Unknown error",false)};
window.addEventListener("load",()=>{
send("get_state",{keys:keys()});
setTimeout(release,250)
});
</script>
</body>
</html>
""";
    }
}

namespace Nelian.Services.UI.HTML
{
    internal static class ModrinthIndex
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
<title>Modrinth</title>
<style>
%%BASE_CSS%%
:root{--ez:cubic-bezier(.16,1,.3,1);--ac:var(--pl)}
html,body{height:100%;overflow:hidden}
button,input,select{font:inherit;color:inherit}
button{background:none;border:0;cursor:default}
@keyframes mup{from{opacity:0;transform:translateY(14px)}}
@keyframes msh{to{background-position:-200% 0}}
@keyframes menter{from{transform:translateY(14px)}}
.mp{position:fixed;inset:0;display:flex;flex-direction:column;padding:24px 36px 0;transition:opacity .3s var(--ez)}
.mp.out{opacity:0}
.mp.noanim{transition:none}
.mp.enter{animation:menter .5s var(--ez)}
.mh{display:flex;align-items:center;gap:10px;flex:none;animation:mup .7s var(--ez) backwards}
.mb{width:42px;height:42px;flex:none;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#aaa;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07);transition:transform .3s var(--ez),color .25s,background .25s}
.mb:hover{color:#fff;background:rgba(255,255,255,.09)}
.mb:active{}
.mi{width:18px;height:18px;flex:none}
.mt{margin:0 8px 0 4px;font-size:24px;font-weight:600}
.sb{position:relative;flex:1;min-width:140px;max-width:420px;margin-left:auto}
.sb .mi{position:absolute;left:14px;top:50%;margin-top:-9px;color:#777;pointer-events:none;transition:color .25s}
.sb:focus-within .mi{color:var(--ac)}
.sb input{width:100%;height:42px;padding:0 16px 0 40px;border-radius:6px;outline:0;font-size:12px;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07);transition:border-color .25s,background .25s}
.sb input::placeholder{color:#686868}
.sb input:focus{background:rgba(255,255,255,.07);border-color:color-mix(in srgb,var(--ac) 55%,transparent)}
.dd{position:relative;height:42px;min-width:120px;max-width:190px;padding:0 32px 0 15px;display:flex;align-items:center;border-radius:6px;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07);font-size:11px;font-weight:600;color:#ddd;cursor:default;user-select:none;transition:border-color .25s,background-color .25s}
.dd:hover{border-color:rgba(255,255,255,.14);background-color:rgba(255,255,255,.08)}
.dd.open{border-color:color-mix(in srgb,var(--ac) 55%,transparent)}
.dd .dv{white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.dc{position:absolute;right:15px;top:50%;width:6px;height:6px;margin-top:-6px;border-right:1.5px solid #999;border-bottom:1.5px solid #999;transform:rotate(45deg);transition:transform .35s var(--ez),margin .35s var(--ez)}
.dd.open .dc{transform:rotate(225deg);margin-top:-1px}
.dl{position:absolute;left:0;right:0;top:calc(100% + 6px);z-index:30;max-height:190px;overflow-y:auto;padding:4px;border-radius:12px;background:rgba(26,26,38,.98);border:1px solid rgba(255,255,255,.14);box-shadow:0 18px 40px rgba(0,0,0,.5);opacity:0;pointer-events:none;transform:translateY(-6px) scale(.97);transform-origin:top;transition:opacity .2s,transform .35s var(--ez)}
.dd.open .dl{opacity:1;pointer-events:auto;transform:none}
.di{padding:8px 12px;border-radius:12px;color:#ddd;transition:background .15s;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.di:hover{background:rgba(255,255,255,.07)}
.di.on{background:color-mix(in srgb,var(--ac) 30%,transparent);color:#fff}
.tr{position:relative;flex:none;display:flex;align-items:center;justify-content:space-between;gap:12px;margin-top:14px;padding-bottom:12px;animation:mup .7s var(--ez) .08s backwards}
.tabs{position:relative;display:flex;gap:6px}
.tab{position:relative;z-index:1;height:34px;padding:0 16px;border-radius:6px;font-size:12px;font-weight:600;color:#8a8a92;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.06);transition:color .25s,background .2s,border-color .2s}
.tab:hover{color:#ddd;background:rgba(255,255,255,.07)}
.tab.on{color:#fff;background:transparent;border-color:transparent}
.ind{position:absolute;left:0;top:0;height:34px;width:0;border-radius:6px;background:color-mix(in srgb,var(--ac) 24%,transparent);border:1px solid color-mix(in srgb,var(--ac) 48%,transparent);transition:left .35s var(--ez),width .35s var(--ez),background .3s,border-color .3s}
.lp{display:flex;align-items:center;gap:6px;transition:opacity .3s,transform .4s var(--ez)}
.lp.hide{opacity:0;pointer-events:none;transform:translateX(10px)}
.lt{margin-right:4px;color:#686868;font-size:10px}
.ch{height:28px;padding:0 13px;border-radius:6px;font-size:10px;font-weight:600;color:#999;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.06);transition:transform .25s var(--ez),color .2s,background .2s,border-color .2s}
.ch:hover{color:#fff}
.ch.on{color:#fff;background:color-mix(in srgb,var(--ac) 22%,transparent);border-color:color-mix(in srgb,var(--ac) 45%,transparent)}
.rs{flex:1;min-height:0;overflow-y:auto;overflow-x:hidden;display:flex;flex-direction:column;gap:10px;padding:14px 8px 14px 0}
.rs::-webkit-scrollbar{width:6px}
.rs::-webkit-scrollbar-thumb{background:rgba(255,255,255,.1);border-radius:3px}
.rs::-webkit-scrollbar-thumb:hover{background:rgba(255,255,255,.2)}
.cd{flex:none;height:90px;display:flex;align-items:center;gap:14px;padding:0 16px 0 14px;border-radius:12px;background:rgba(255,255,255,.035);border:1px solid rgba(255,255,255,.06);-webkit-backdrop-filter:blur(calc(16px*var(--bk,1)));backdrop-filter:blur(calc(16px*var(--bk,1)));animation:mup .55s var(--ez) backwards;animation-delay:var(--d,0ms);transition:transform .3s var(--ez),background .25s,border-color .25s}
.cd:hover{background:rgba(255,255,255,.06);border-color:rgba(255,255,255,.1)}
.ico{width:52px;height:52px;flex:none;display:flex;align-items:center;justify-content:center;overflow:hidden;border-radius:12px;font-size:20px;font-weight:600;color:var(--c);background:color-mix(in srgb,var(--c) 14%,rgba(255,255,255,.03))}
.ico img{width:100%;height:100%;object-fit:cover}
.ci{min-width:0;flex:1}
.cn{font-size:13px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.cs2{margin-top:4px;color:#777;font-size:11px;line-height:1.45;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.cm{margin-top:5px;color:#686868;font-size:10px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.ib2{position:relative;flex:none;min-width:92px;height:34px;padding:0 16px;overflow:hidden;border-radius:6px;font-size:11px;font-weight:600;color:var(--c);background:color-mix(in srgb,var(--c) 14%,transparent);border:1px solid color-mix(in srgb,var(--c) 28%,transparent);transition:transform .25s var(--ez),background .25s,color .3s,border-color .3s}
.ib2::before{content:'';position:absolute;inset:0;width:var(--p,0%);background:color-mix(in srgb,var(--c) 35%,transparent);transition:width .25s linear}
.ib2 span{position:relative}
.ib2:hover{background:color-mix(in srgb,var(--c) 24%,transparent)}
.ib2:active{}
.ib2.busy{pointer-events:none}
.ib2.upd{--c:#ff8200;pointer-events:auto}
.ib2.upd::before{width:0}
.ib2.done{--c:#55c878;pointer-events:none}
.ib2.done::before{width:100%;background:color-mix(in srgb,#55c878 18%,transparent)}
.sk .ico,.sk .l{background:linear-gradient(90deg,rgba(255,255,255,.04),rgba(255,255,255,.1),rgba(255,255,255,.04));background-size:200% 100%;animation:msh 1.3s linear infinite}
.sk .l{height:10px;border-radius:6px;margin-top:8px}
.sk:hover{transform:none}
.em{margin:auto;color:#777;font-size:12px;text-align:center;animation:mup .6s var(--ez) backwards}
.pg{flex:none;height:62px;display:flex;align-items:center;justify-content:center;gap:22px;border-top:1px solid rgba(255,255,255,.06)}
.pg.hide{display:none}
.pb{height:34px;padding:0 20px;border-radius:6px;font-size:11px;font-weight:600;color:#aaa;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07);transition:transform .25s var(--ez),color .2s,background .2s,opacity .2s}
.pb:hover{color:#fff;background:rgba(255,255,255,.09)}
.pb:active{}
.pb:disabled{opacity:.35;pointer-events:none}
.pi2{min-width:90px;text-align:center;color:#777;font-size:11px}
.cd{cursor:default}
.mp.away{opacity:0;pointer-events:none;transform:translateX(-24px);transition:opacity .3s var(--ez),transform .45s var(--ez)}
.pv{position:fixed;inset:0;display:flex;flex-direction:column;padding:24px 36px 0;opacity:0;pointer-events:none;transform:translateX(28px);transition:opacity .3s var(--ez),transform .45s var(--ez)}
.pv.show{opacity:1;pointer-events:auto;transform:none}
.ph{display:flex;align-items:center;gap:16px;flex:none}
.pic{width:84px;height:84px;flex:none;display:flex;align-items:center;justify-content:center;overflow:hidden;border-radius:12px;font-size:28px;font-weight:600;color:var(--ac);background:color-mix(in srgb,var(--ac) 14%,rgba(255,255,255,.03));border:1px solid rgba(255,255,255,.07)}
.pic img{width:100%;height:100%;object-fit:cover}
.phx{min-width:0;flex:1}
.pt{font-size:24px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.pds{margin-top:4px;color:#9a9aa2;font-size:12px;line-height:1.45;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.pmeta{margin-top:7px;display:flex;flex-wrap:wrap;gap:4px 14px;color:#7d7d85;font-size:11px}
.pmeta b{color:#ddd;font-weight:600}
.pacts{display:flex;gap:8px;flex:none}
.pacts .ib2{height:40px;min-width:120px;border-radius:6px;font-size:12px}
.lb{height:40px;padding:0 16px;display:flex;align-items:center;gap:7px;border-radius:6px;font-size:12px;font-weight:600;color:#bbb;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.08);transition:transform .25s var(--ez),color .2s,background .2s}
.lb:hover{color:#fff;background:rgba(255,255,255,.09)}
.lb svg{width:14px;height:14px}
.ptr{position:relative;flex:none;display:flex;gap:4px;margin-top:16px;border-bottom:1px solid rgba(255,255,255,.06)}
.ptab{padding:11px 15px;font-size:12px;font-weight:600;color:#777;transition:color .25s}
.ptab:hover{color:#bbb}
.ptab.on{color:#fff}
.ptab b{font-weight:600}
.ptab span{margin-left:6px;color:#666;font-size:10px}
.pbd{flex:1;min-height:0;display:flex;gap:18px;padding-top:14px}
.pm{flex:1;min-width:0;overflow-y:auto;padding:0 8px 24px 0}
.psd{width:270px;flex:none;overflow-y:auto;padding:0 6px 24px 0;display:flex;flex-direction:column;gap:12px}
.pm::-webkit-scrollbar,.psd::-webkit-scrollbar{width:6px}
.pm::-webkit-scrollbar-thumb,.psd::-webkit-scrollbar-thumb{background:rgba(255,255,255,.1);border-radius:3px}
.box{flex:none;padding:14px 16px;border-radius:12px;background:rgba(255,255,255,.035);border:1px solid rgba(255,255,255,.06);-webkit-backdrop-filter:blur(calc(16px*var(--bk,1)));backdrop-filter:blur(calc(16px*var(--bk,1)));animation:mup .5s var(--ez) backwards;animation-delay:var(--d,0ms)}
.bt{margin-bottom:9px;color:var(--ac);font-size:10px;font-weight:600}
.bt2{margin:10px 0 7px;color:#8a8a92;font-size:11px;font-weight:600}
.kv{display:flex;justify-content:space-between;gap:10px;padding:4px 0;font-size:12px}
.kv span:first-child{flex:none;color:#8a8a92}
.kv span:last-child{min-width:0;overflow:hidden;color:#eee;text-align:right;text-overflow:ellipsis;white-space:nowrap}
.kv a{color:var(--ac);cursor:default}
.chs{display:flex;flex-wrap:wrap;gap:6px}
.cp{padding:4px 10px;border-radius:12px;font-size:11px;font-weight:600;color:#ccc;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.06)}
.lk{display:flex;align-items:center;gap:9px;width:calc(100% + 16px);margin:0 -8px;padding:7px 8px;border-radius:12px;font-size:12px;color:#ccc;text-align:left;transition:background .15s,color .15s}
.lk:hover{color:#fff;background:rgba(255,255,255,.06)}
.lk svg{width:13px;height:13px;flex:none;color:#888}
.tm{display:flex;align-items:center;gap:10px;padding:4px 0}
.tm img,.tm i{width:30px;height:30px;flex:none;border-radius:50%;background:rgba(255,255,255,.08)}
.tm div{min-width:0}
.tm b{display:block;overflow:hidden;font-size:12px;font-weight:600;text-overflow:ellipsis;white-space:nowrap}
.tm small{color:#8a8a92;font-size:10px}
.pane{display:none;animation:mup .45s var(--ez) backwards}
.pane.on{display:block}
.md{padding:18px 22px;border-radius:12px;background:rgba(255,255,255,.035);border:1px solid rgba(255,255,255,.06);-webkit-backdrop-filter:blur(calc(16px*var(--bk,1)));backdrop-filter:blur(calc(16px*var(--bk,1)));font-size:13px;line-height:1.65;color:#d8d8de;overflow-wrap:anywhere}
.md,.md *{user-select:text;-webkit-user-select:text;cursor:auto}
.md h1,.md h2,.md h3,.md h4,.md h5,.md h6{margin:18px 0 8px;color:#fff;font-weight:600;line-height:1.3}
.md h1{font-size:20px}.md h2{font-size:20px}.md h3{font-size:14px}.md h4,.md h5,.md h6{font-size:13px}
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
.vf{display:flex;flex-wrap:wrap;align-items:center;gap:6px;margin-bottom:10px}
.vf .sp{flex:1}
.vch{height:28px;padding:0 13px;border-radius:6px;font-size:10px;font-weight:600;color:#999;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.06);transition:color .2s,background .2s,border-color .2s}
.vch:hover{color:#fff}
.vch.on{color:#fff;background:color-mix(in srgb,var(--ac) 22%,transparent);border-color:color-mix(in srgb,var(--ac) 45%,transparent)}
.tg{display:flex;align-items:center;gap:8px;font-size:11px;color:#aaa;cursor:default}
.tg i{position:relative;width:30px;height:18px;border-radius:9px;background:rgba(255,255,255,.12);transition:background .2s}
.tg i::after{content:"";position:absolute;left:2px;top:2px;width:14px;height:14px;border-radius:50%;background:#fff;transition:transform .25s var(--ez)}
.tg.on i{background:var(--ac)}
.tg.on i::after{transform:translateX(12px)}
.vl{display:flex;flex-direction:column;gap:8px}
.vr{display:flex;align-items:center;gap:14px;padding:11px 14px;border-radius:12px;background:rgba(255,255,255,.035);border:1px solid rgba(255,255,255,.06)}
.vl .vr,.vr.sk{animation:mup .45s var(--ez) backwards;animation-delay:var(--d,0ms)}
.vr.sk{height:64px}
.vr.sk .vn{display:flex;flex-direction:column;gap:2px}
.vr.sk .l{height:10px;margin-top:0;border-radius:6px}
.vr.sk .vk,.vr.sk .l{background:linear-gradient(90deg,rgba(255,255,255,.04),rgba(255,255,255,.1),rgba(255,255,255,.04));background-size:200% 100%;animation:msh 1.3s linear infinite}
.tg{transition:color .2s}
.tg:hover{color:#ddd}
.tg i{transition:background .25s var(--ez),box-shadow .25s}
.tg.on i{}
.tg i::after{transition:transform .35s var(--ez),width .2s var(--ez)}
.tg:active i::after{width:17px}
.tg.on:active i::after{transform:translateX(9px)}
.vk{width:26px;height:26px;flex:none;display:flex;align-items:center;justify-content:center;border-radius:6px;font-size:11px;font-weight:600}
.vk.release{color:#55c878;background:rgba(85,200,120,.14)}
.vk.beta{color:#ffb84d;background:rgba(255,184,77,.14)}
.vk.alpha{color:#ef6b6b;background:rgba(239,107,107,.14)}
.vn{min-width:0;flex:1}
.vn b{display:block;overflow:hidden;font-size:13px;font-weight:600;text-overflow:ellipsis;white-space:nowrap}
.vn small{display:block;margin-top:3px;overflow:hidden;color:#7d7d85;font-size:11px;text-overflow:ellipsis;white-space:nowrap}
.vm{flex:none;color:#8a8a92;font-size:11px;line-height:1.5;text-align:right}
.vb{flex:none;height:30px;padding:0 14px;border-radius:6px;font-size:11px;font-weight:600;color:var(--ac);background:color-mix(in srgb,var(--ac) 14%,transparent);border:1px solid color-mix(in srgb,var(--ac) 28%,transparent);transition:transform .2s var(--ez),background .2s}
.vb:hover{background:color-mix(in srgb,var(--ac) 24%,transparent)}
.vb:active{}
.vmore{display:block;margin:10px auto 0}
.gl{display:grid;grid-template-columns:repeat(auto-fill,minmax(220px,1fr));gap:10px}
.gi{position:relative;aspect-ratio:16/9;overflow:hidden;border-radius:12px;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.06);cursor:default}
.gi img{width:100%;height:100%;object-fit:cover;transition:transform .4s var(--ez)}
.gi:hover img{transform:scale(1.04)}
.gi span{position:absolute;left:0;right:0;bottom:0;padding:18px 10px 7px;font-size:11px;font-weight:600;background:linear-gradient(transparent,rgba(0,0,0,.7))}
.lbx{position:fixed;inset:0;z-index:200;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:10px;padding:40px;background:rgba(0,0,0,.82);opacity:0;pointer-events:none;transition:opacity .25s}
.lbx{visibility:hidden;transition:opacity .25s,visibility 0s .25s}.lbx.show{opacity:1;visibility:visible;pointer-events:auto;transition:opacity .25s,visibility 0s}
.lbx img{max-width:100%;max-height:calc(100% - 40px);border-radius:12px;box-shadow:0 20px 60px rgba(0,0,0,.6)}
.lbx div{color:#ddd;font-size:12px}
.pse{padding:40px 0;color:#777;font-size:12px;text-align:center}
.psk{height:12px;margin:12px 0;border-radius:6px;background:linear-gradient(90deg,rgba(255,255,255,.04),rgba(255,255,255,.1),rgba(255,255,255,.04));background-size:200% 100%;animation:msh 1.3s linear infinite}
@media(max-width:900px){.psd{width:220px}.pacts .lb span{display:none}}
@media(max-width:760px){.pbd{flex-direction:column;overflow-y:auto}.pm,.psd{width:auto;overflow:visible}}
body.opaque .box,body.opaque .md,body.opaque .vr{background:rgba(var(--sf2r),var(--sa,.97))}
body.opaque .lb,body.opaque .vch{background-color:rgba(var(--sf2r),var(--sa,.97))}
body.perf .pane,body.perf .box,body.perf .vl .vr{animation:none}
.pv{--ac:var(--pl)}
.lkc{position:fixed;inset:0;z-index:260;display:flex;align-items:center;justify-content:center;background:rgba(8,8,12,.5);-webkit-backdrop-filter:blur(calc(8px*var(--bk,1)));backdrop-filter:blur(calc(8px*var(--bk,1)));opacity:0;pointer-events:none;transition:opacity .25s}
.lkc{visibility:hidden;transition:opacity .25s,visibility 0s .25s}.lkc.show{opacity:1;visibility:visible;pointer-events:auto;transition:opacity .25s,visibility 0s}
.lkb{width:400px;max-width:calc(100% - 32px);padding:22px;border-radius:12px;background:rgba(var(--sf2r),.96);border:1px solid rgba(255,255,255,.1);box-shadow:0 30px 90px rgba(0,0,0,.5),inset 0 1px 0 rgba(255,255,255,.06);transform:scale(.92) translateY(10px);transition:transform .45s var(--ez)}
.lkc.show .lkb{transform:none}
.lkh{display:flex;align-items:center;gap:12px}
.lki{width:38px;height:38px;flex:none;display:grid;place-items:center;border-radius:6px;color:var(--pl);background:rgba(var(--pr),.14)}
.lki svg{width:18px;height:18px}
.lkt{font-size:14px;font-weight:600}
.lks{margin-top:2px;color:#9a9aa2;font-size:12px}
.lku{margin-top:14px;padding:11px 13px;border-radius:12px;background:rgba(0,0,0,.28);border:1px solid rgba(255,255,255,.07);color:#8a8a92;font:11.5px Consolas,monospace;line-height:1.5;word-break:break-all;max-height:96px;overflow-y:auto;user-select:text;-webkit-user-select:text}
.lku b{color:#fff;font-weight:600}
.lkr{display:flex;gap:8px;margin-top:18px}
.lkr button{flex:1;height:38px;border-radius:6px;font-size:12px;font-weight:600;transition:transform .25s var(--ez),filter .2s,background .2s,color .2s}
.lkr button:active{}
.lkn{color:#aaa;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.08)}
.lkn:hover{color:#fff;background:rgba(255,255,255,.09)}
.lky{color:#fff;background:var(--pu)}
.lky:hover{filter:brightness(1.1)}
body.opaque .lkb{background:rgba(var(--sfr),var(--sa,.97))}
body.perf .psk{animation:none}
@media(max-width:800px){.mt{display:none}.lt{display:none}}
body.opaque .cd,body.opaque .cd:hover{background:rgba(var(--sf2r),var(--sa,.97))}
body.perf .cd{animation:none}
body.perf .cd:hover{transform:none}
body.perf .sk .ico,body.perf .sk .l{animation:none;background:rgba(255,255,255,.07)}
body.opaque .sb input,body.opaque .dd,body.opaque .ch,body.opaque .tab:not(.on){background-color:rgba(var(--sf2r),var(--sa,.97))}
body.opaque .mb{background-color:rgba(var(--sf2r),max(var(--sa,.97),.85))}
body.perf .mh,body.perf .tr,body.perf .em{animation:none}
/* unified surfaces */
.cd,.box,.md{background:rgba(var(--sf2r),var(--ga,.5));border:1px solid rgba(255,255,255,.08);-webkit-backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(1.2);backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(1.2)}
.sb input{height:36px}
.dd{height:36px;font-size:13px;font-weight:400;color:#fff}
/* dropdown list: same everywhere (4px inset, 10px outer / 6px item corners, selected = fill + accent bar) */
.dl{padding:4px;border-radius:10px;background:rgb(var(--sf2r));border:1px solid rgba(255,255,255,.09);box-shadow:0 8px 16px rgba(0,0,0,.28);transform:translateY(-4px);transition:opacity .1s linear,transform .2s var(--e)}
.dd.open .dl{transform:none}
.di+.di{margin-top:2px}
.di{position:relative;height:32px;display:flex;align-items:center;padding:0 12px;border-radius:6px;color:#fff;font-size:13px;font-weight:400;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;transition:background-color .083s linear}
.di:hover{background:rgba(255,255,255,.06)}
.di.on{background:rgba(255,255,255,.08);color:#fff}
.di.on::before{content:"";position:absolute;left:0;top:50%;width:3px;height:16px;margin-top:-8px;border-radius:2px;background:var(--pl)}
/* project icons */
.ico{border-radius:10px}
.pic{border-radius:14px}
/* one blur for the whole page instead of one per result card (20+ backdrop filters redrawn on every scroll frame) */
.cd,.box,.md{-webkit-backdrop-filter:none;backdrop-filter:none}
body::after{display:block;content:"";position:fixed;inset:0;z-index:-1;pointer-events:none;-webkit-backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(1.2);backdrop-filter:blur(calc(30px*var(--bk,1))) saturate(1.2)}
body.noblur::after,body.perf::after{-webkit-backdrop-filter:none;backdrop-filter:none}
</style>
</head>
<body>
<div class="mp" id="mp">
<div class="mh">
<div style="width:42px;height:42px;flex:none"></div>
<div class="mt">Modrinth</div>
<div class="sb"><svg class="mi" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/></svg><input id="q" type="text" autocomplete="off" spellcheck="false" data-i18n-ph="Modrinth.SearchPlaceholder" placeholder="Search..."></div>
<div class="dd" id="ver"></div>
<div class="dd" id="inst"></div>
</div>
<div class="tr">
<div class="tabs" id="tabs">
<button class="tab on" data-t="mod" data-i18n="Modrinth.TabMods">Mods</button>
<button class="tab" data-t="modpack" data-i18n="Modrinth.TabModpacks">Modpacks</button>
<button class="tab" data-t="resourcepack" data-i18n="Modrinth.TabResourcepacks">Resource Packs</button>
<button class="tab" data-t="shader" data-i18n="Modrinth.TabShaders">Shaders</button>
<div class="ind" id="ind"></div>
</div>
<div class="lp" id="lp">
<span class="lt" data-i18n="Modrinth.Loader">Loader</span>
<button class="ch on" data-l="" data-i18n="Modrinth.All">All</button>
<button class="ch" data-l="fabric" data-i18n="Modrinth.Fabric">Fabric</button>
<button class="ch" data-l="forge" data-i18n="Modrinth.Forge">Forge</button>
<button class="ch" data-l="neoforge">NeoForge</button>
<button class="ch" data-l="quilt" data-i18n="Modrinth.Quilt">Quilt</button>
</div>
</div>
<div class="rs" id="rs"></div>
<div class="pg hide" id="pg">
<button class="pb" id="prev" data-i18n="Modrinth.PrevPage">Previous</button>
<div class="pi2" id="pinfo"></div>
<button class="pb" id="next" data-i18n="Modrinth.NextPage">Next</button>
</div>
</div>
<div class="pv" id="pv">
<div class="ph">
<div style="width:42px;height:42px;flex:none;align-self:flex-start"></div>
<div class="pic" id="pvIco"></div>
<div class="phx"><div class="pt" id="pvT"></div><div class="pds" id="pvD"></div><div class="pmeta" id="pvM"></div></div>
<div class="pacts"><button class="lb" id="pvWeb"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 4h6v6"/><path d="M20 4l-9 9"/><path d="M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5"/></svg><span data-i18n="Modrinth.OpenOnModrinth">Modrinth</span></button><button class="ib2" id="pvI"><span></span></button></div>
</div>
<div class="ptr" id="ptr">
<button class="ptab on" data-p="Desc"><b data-i18n="Modrinth.TabDescription">Description</b></button>
<button class="ptab" data-p="Ver"><b data-i18n="Modrinth.TabVersions">Versions</b><span id="pvVc"></span></button>
<button class="ptab" data-p="Gal" id="pvGt"><b data-i18n="Modrinth.TabGallery">Gallery</b><span id="pvGc"></span></button>
<div class="ind" id="pind"></div>
</div>
<div class="pbd">
<div class="pm" id="pm"><div class="pane on" id="pnDesc"></div><div class="pane" id="pnVer"></div><div class="pane" id="pnGal"></div></div>
<div class="psd" id="psd"></div>
</div>
</div>
<div class="lbx" id="lbx"><img id="lbxI" alt=""><div id="lbxT"></div></div>
<div class="lkc" id="lkc"><div class="lkb">
<div class="lkh"><div class="lki"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 4h6v6"/><path d="M20 4l-9 9"/><path d="M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5"/></svg></div>
<div><div class="lkt" data-i18n="Modrinth.LinkTitle">Open in browser?</div><div class="lks" data-i18n="Modrinth.LinkText">You'll be sent to this address:</div></div></div>
<div class="lku" id="lku"></div>
<div class="lkr"><button class="lkn" id="lkn" data-i18n="AccountManager.Cancel">Cancel</button><button class="lky" id="lky" data-i18n="Modrinth.LinkOpen">Open</button></div>
</div></div>
%%OVERLAYS%%
<script>
%%BASE_JS%%
const PAGE=20;
const TY={mod:"var(--pl)",modpack:"#ff8200",resourcepack:"#e6a03c",shader:"#e65ab4"};
const el=id=>document.getElementById(id);
const post=(a,p)=>window.chrome.webview.postMessage(JSON.stringify(Object.assign({action:a},p||{})));
let i18n={},type="mod",loader="",page=0,gen=0,started=false,deb=0,tt=0,initialized=false,inst={},instV={};
const t=(k,f)=>i18n[k]||f;
const L=o=>(o[1]&&i18n[o[1]])||o[2];
function ddInit(id,opts,cb){const e=$(id);e._o=opts;e._cb=cb;e.innerHTML='<span class="dv"></span><i class="dc"></i><div class="dl"></div>';e.onclick=ev=>{ev.stopPropagation();const o=e.classList.contains("open");ddClose();if(!o)e.classList.add("open")};ddDraw(e)}
function ddDraw(e){
if(!e||!e._o)return;
e.querySelector(".dl").innerHTML=e._o.map(o=>`<div class="di${o[0]===e._v?" on":""}" data-v="${esc(o[0])}">${esc(L(o))}</div>`).join("");
const c=e._o.find(o=>o[0]===e._v);
e.querySelector(".dv").textContent=c?L(c):(e._v||"");
e.querySelectorAll(".di").forEach(d=>d.onclick=ev=>{ev.stopPropagation();e._v=d.dataset.v;ddDraw(e);ddClose();if(e._cb)e._cb()})
}
const ddSet=(id,v)=>{const e=$(id);e._v=v;ddDraw(e)};
const ddGet=id=>$(id)._v||"";
function ddClose(){document.querySelectorAll(".dd.open").forEach(x=>x.classList.remove("open"))}
document.addEventListener("click",ddClose);
function keys(){
const k=new Set(["Modrinth.AllVersions","Modrinth.NoResults","Modrinth.Downloads","Modrinth.Import","Modrinth.Install","Modrinth.InstalledBadge","Modrinth.Update",
"Modrinth.Followers","Modrinth.Published","Modrinth.UpdatedAt","Modrinth.License","Modrinth.Info","Modrinth.Compatibility","Modrinth.MinecraftVersions",
"Modrinth.Loaders","Modrinth.Environment","Modrinth.ClientSide","Modrinth.ServerSide","Modrinth.Required","Modrinth.Optional","Modrinth.Unsupported",
"Modrinth.Categories","Modrinth.Links","Modrinth.Creators","Modrinth.LinkSource","Modrinth.LinkIssues","Modrinth.LinkWiki","Modrinth.LinkDiscord",
"Modrinth.LinkDonate","Modrinth.Release","Modrinth.Beta","Modrinth.Alpha","Modrinth.All","Modrinth.CompatibleOnly","Modrinth.NoVersionsMatch",
"Modrinth.NoDescription","Modrinth.ShowMore","Modrinth.Error"]);
document.querySelectorAll("[data-i18n]").forEach(e=>k.add(e.dataset.i18n));
document.querySelectorAll("[data-i18n-ph]").forEach(e=>k.add(e.dataset.i18nPh));
return[...k]
}
function toast(m,ok){
const e=el("toast");
e.textContent=m||"";
e.classList.toggle("err",!ok);
e.classList.add("show");
clearTimeout(tt);
tt=setTimeout(()=>e.classList.remove("show"),4200)
}
function moveInd(){
const a=document.querySelector(".tab.on"),i=el("ind");
if(!a)return;
i.style.left=a.offsetLeft+"px";
i.style.width=a.offsetWidth+"px"
}
function hasInst(){const n=ddGet("inst");return n!==""&&n in inst}
function instLoader(){return hasInst()?(inst[ddGet("inst")]||""):""}
function curVersion(){
if(type!=="modpack"&&hasInst())return instV[ddGet("inst")]||"";
return ddGet("ver")
}
function syncUi(){
const mp=type==="modpack";
el("inst").style.display=mp?"none":"";
el("ver").style.display=(mp||!hasInst())?"":"none";
ddClose()
}
function pickLoader(l){
const b=[...document.querySelectorAll(".ch")].find(x=>x.dataset.l===l)||document.querySelector('.ch[data-l=""]');
loader=b.dataset.l;
document.querySelectorAll(".ch").forEach(x=>x.classList.toggle("on",x===b))
}
function setTab(b){
type=b.dataset.t;
document.querySelectorAll(".tab").forEach(x=>x.classList.toggle("on",x===b));
document.documentElement.style.setProperty("--ac",TY[type]);
el("lp").classList.toggle("hide",!(type==="mod"||type==="modpack"));
syncUi();
if(type==="mod")pickLoader(instLoader());
else if(type==="modpack")pickLoader("");
moveInd();
search(true)
}
function setLoader(b){
loader=b.dataset.l;
document.querySelectorAll(".ch").forEach(x=>x.classList.toggle("on",x===b));
queue()
}
function queue(){clearTimeout(deb);deb=setTimeout(()=>search(true),350)}
function div(c){const d=document.createElement("div");d.className=c;return d}
function skeleton(){
const rs=el("rs");
rs.replaceChildren();
for(let i=0;i<6;i++){
const c=div("cd sk");
c.style.setProperty("--d",i*40+"ms");
const ico=div("ico"),ci=div("ci"),a=div("l"),b=div("l");
a.style.width="35%";b.style.width="65%";
ci.append(a,b);
c.append(ico,ci);
rs.append(c)
}
}
function message(m){
const rs=el("rs");
rs.replaceChildren();
const e=div("em");
e.textContent=m;
rs.append(e)
}
function search(reset){
clearTimeout(deb);
if(reset)page=0;
const g=++gen;
el("prev").disabled=true;
el("next").disabled=true;
skeleton();
post("search",{
gen:g,
query:el("q").value.trim(),
type:type,
loader:(type==="mod"||type==="modpack")?loader:"",
version:curVersion(),
instance:type==="modpack"?"":ddGet("inst"),
page:page
})
}
function findBtns(id){return document.querySelectorAll('.ib2[data-id="'+CSS.escape(id)+'"]')}
function startInstall(b,id,pt,vid){
if(b.classList.contains("busy")||(!vid&&b.classList.contains("done")))return;
if(pt==="mod"&&instRun[ddGet("inst")]){toast(runMsg||"This instance is running. Close the game to install mods.",false);return}
findBtns(id).forEach(x=>setBtn(x,"busy",0));
post("install",{
id:id,
type:pt,
instance:pt==="modpack"?"":ddGet("inst"),
loader:(pt==="mod"||pt==="modpack")?loader:"",
version:pt==="modpack"?curVersion():"",
versionId:vid||""
})
}
function setBtn(b,s,p){
const l=b.firstChild;
b.classList.remove("busy","done","upd");
if(s==="busy"){
b.classList.add("busy");
l.textContent=p==null?"...":p+"%";
b.style.setProperty("--p",(p||0)+"%")
}else if(s==="done"){
b.classList.add("done");
l.textContent=t("Modrinth.InstalledBadge","Installed")
}else if(s==="update"){
b.classList.add("upd");
l.textContent=t("Modrinth.Update","Update")
}else{
l.textContent=b.dataset.t;
b.style.removeProperty("--p")
}
}
function card(h,i){
const col=TY[type],pt=type;
const c=div("cd");
c.style.setProperty("--d",Math.min(i,8)*35+"ms");
c.style.setProperty("--c",col);
const ico=div("ico"),letter=(h.title||"?").charAt(0).toUpperCase();
if(h.icon){
const im=new Image();
im.alt="";
im.loading="lazy";
im.onerror=()=>{im.remove();ico.textContent=letter};
im.src=h.icon;
ico.append(im)
}else ico.textContent=letter;
const ci=div("ci"),n=div("cn"),d=div("cs2"),m=div("cm");
n.textContent=h.title;
d.textContent=h.desc.length>120?h.desc.substring(0,120)+"...":h.desc;
m.textContent=h.author+"  \u2022  "+Number(h.downloads||0).toLocaleString()+" "+t("Modrinth.Downloads","downloads")+(h.loaders?"  \u2022  "+h.loaders:"");
ci.append(n,d,m);
const b=document.createElement("button");
b.className="ib2";
b.dataset.id=h.id;
b.dataset.t=pt==="modpack"?t("Modrinth.Import","Import"):t("Modrinth.Install","Install");
b.append(document.createElement("span"));
if(h.installed){
if(h.hasUpdate)setBtn(b,"update");
else setBtn(b,"done");
}else{
setBtn(b,"idle");
}
b.onclick=e=>{e.stopPropagation();startInstall(b,h.id,pt)};
c.onclick=()=>openProject(h,pt);
c.append(ico,ci,b);
return c
}
/* ---------------- leaving the launcher: confirm the address first ---------------- */
let lkUrl="";
function openLink(url){
let u;
try{u=new URL(url)}catch(e){return}
if(u.protocol!=="https:"&&u.protocol!=="http:")return;
lkUrl=u.href;
const box=el("lku"),host=document.createElement("b");
host.textContent=u.host;
box.replaceChildren(u.protocol+"//",host,u.href.slice(u.protocol.length+2+u.host.length));
box.scrollTop=0;
el("lkc").classList.add("show");
setTimeout(()=>el("lky").focus(),50)
}
function closeLink(){lkUrl="";el("lkc").classList.remove("show")}
el("lkn").onclick=closeLink;
el("lky").onclick=()=>{const u=lkUrl;closeLink();if(u)post("open",{url:u})};
el("lkc").addEventListener("mousedown",e=>{if(e.target===el("lkc"))closeLink()});
el("lkc").addEventListener("keydown",e=>{if(e.key==="Enter"&&lkUrl){e.preventDefault();el("lky").click()}});
/* ---------------- project detail page ---------------- */
let pvOpen=false,pvGen=0,pvData=null,pvType="mod",pvKind="",pvCompat=true,pvShown=40,LANG="en-US";
const ESC={"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"};
const escH=s=>String(s==null?"":s).replace(/[&<>"']/g,c=>ESC[c]);
const ICO={
link:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M10 14a5 5 0 0 0 7 0l3-3a5 5 0 0 0-7-7l-1 1"/><path d="M14 10a5 5 0 0 0-7 0l-3 3a5 5 0 0 0 7 7l1-1"/></svg>',
source:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M8 7l-5 5 5 5"/><path d="M16 7l5 5-5 5"/></svg>',
issues:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M12 8v5"/><path d="M12 16h.01"/></svg>',
wiki:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2z"/><path d="M4 19V5"/></svg>',
discord:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12a8 8 0 0 1-8 8H4l2-3a8 8 0 1 1 15-5z"/></svg>',
donate:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M12 20s-7-4.5-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.5-7 10-7 10z"/></svg>',
modrinth:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 4h6v6"/><path d="M20 4l-9 9"/><path d="M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5"/></svg>'
};
const LD={fabric:"Fabric",forge:"Forge",neoforge:"NeoForge",quilt:"Quilt",iris:"Iris",optifine:"OptiFine",minecraft:"Minecraft",vanilla:"Vanilla",canvas:"Canvas",datapack:"Data Pack",liteloader:"LiteLoader",modloader:"ModLoader",rift:"Rift",babric:"Babric",bukkit:"Bukkit",paper:"Paper",spigot:"Spigot",purpur:"Purpur",folia:"Folia",sponge:"Sponge",velocity:"Velocity",bungeecord:"BungeeCord",waterfall:"Waterfall"};
const ldName=l=>LD[l]||(l?l.charAt(0).toUpperCase()+l.slice(1).replace(/-/g," "):"");
const catName=c=>c.split("-").map(w=>w.charAt(0).toUpperCase()+w.slice(1)).join(" ");
function fmtN(n){n=Number(n||0);try{return new Intl.NumberFormat(LANG,{notation:"compact",maximumFractionDigits:1}).format(n)}catch(e){return String(n)}}
function fmtD(s){const d=new Date(s);return s&&!isNaN(d)?d.toLocaleDateString(LANG,{year:"numeric",month:"short",day:"numeric"}):"-"}
function fmtAgo(s){
const d=new Date(s);if(!s||isNaN(d))return"-";
const sec=(d-Date.now())/1000,u=[["year",31536000],["month",2592000],["week",604800],["day",86400],["hour",3600],["minute",60]];
try{const rt=new Intl.RelativeTimeFormat(LANG,{numeric:"auto"});for(const[k,v]of u)if(Math.abs(sec)>=v)return rt.format(Math.round(sec/v),k);return rt.format(0,"minute")}catch(e){return fmtD(s)}
}
function fmtSize(b){b=Number(b||0);if(b<1024)return b+" B";if(b<1048576)return(b/1024).toFixed(1)+" KB";return(b/1048576).toFixed(1)+" MB"}
const isRel=v=>/^\d+\.\d+(\.\d+)?$/.test(v);
function cmpV(a,b){const x=a.split("."),y=b.split(".");for(let i=0;i<3;i++){const d=(+x[i]||0)-(+y[i]||0);if(d)return d}return 0}
function gamesShort(list){
const r=(list||[]).filter(isRel).sort(cmpV);
if(!r.length)return(list||[]).slice(0,3).join(", ");
return r.length<=3?r.join(", "):r[0]+" – "+r[r.length-1]
}
function majors(list){
const m=[];(list||[]).filter(isRel).sort((a,b)=>cmpV(b,a)).forEach(v=>{const k=v.split(".").slice(0,2).join(".");if(!m.includes(k))m.push(k)});
return m.map(k=>{const all=(list||[]).filter(v=>v===k||v.startsWith(k+"."));return all.length>1?k+".x":all[0]})
}
/* markdown (Modrinth bodies are markdown mixed with HTML) -> sanitised DOM */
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
return f
}
function icoFill(box,url,title){
box.replaceChildren();
const letter=(title||"?").charAt(0).toUpperCase();
if(url){const im=new Image();im.alt="";im.onerror=()=>{im.remove();box.textContent=letter};im.src=url;box.append(im)}
else box.textContent=letter
}
function pvMeta(author,dl,fol,upd){
const m=el("pvM");m.replaceChildren();
const add=(b,s)=>{const x=document.createElement("span");if(b!=null){const e=document.createElement("b");e.textContent=b;x.append(e," ")}x.append(s);m.append(x)};
if(author)add(null,author);
add(fmtN(dl),t("Modrinth.Downloads","downloads"));
if(fol!=null)add(fmtN(fol),t("Modrinth.Followers","followers"));
if(upd)add(null,t("Modrinth.UpdatedAt","Updated")+" "+fmtAgo(upd));
}
function pvInd(){
const a=document.querySelector(".ptab.on"),i=el("pind");
if(!a)return;
i.style.left=a.offsetLeft+"px";
i.style.width=a.offsetWidth+"px"
}
function pvTab(p){
document.querySelectorAll(".ptab").forEach(x=>x.classList.toggle("on",x.dataset.p===p));
document.querySelectorAll(".pane").forEach(x=>x.classList.toggle("on",x.id==="pn"+p));
el("pm").scrollTop=0;
pvInd()
}
function pvSkeleton(){
const s=n=>{const f=document.createDocumentFragment();for(let i=0;i<n;i++){const d=div("psk");d.style.width=(55+((i*37)%40))+"%";f.append(d)}return f};
const box=div("md");box.append(s(8));
el("pnDesc").replaceChildren(box);
el("pnVer").replaceChildren();
el("pnGal").replaceChildren();
const sb=div("box");sb.append(s(5));
el("psd").replaceChildren(sb);
el("pvVc").textContent="";el("pvGc").textContent="";el("pvGt").style.display="none"
}
function openProject(h,pt){
pvOpen=true;pvData=null;pvType=pt||type;pvKind="";pvShown=40;
pvCompat=pvType!=="modpack"&&hasInst();
const g=++pvGen;
icoFill(el("pvIco"),h.icon,h.title);
el("pvT").textContent=h.title||"";
el("pvD").textContent=h.desc||"";
pvMeta(h.author,h.downloads,null,null);
const b=el("pvI");
b.dataset.id=h.id;
b.dataset.t=pvType==="modpack"?t("Modrinth.Import","Import"):t("Modrinth.Install","Install");
b.style.setProperty("--c","var(--pl)");
const card=document.querySelector('.cd .ib2[data-id="'+CSS.escape(h.id)+'"]');
if(card&&card.classList.contains("busy"))setBtn(b,"busy",parseInt(card.style.getPropertyValue("--p"))||0);
else if(h.installed)setBtn(b,h.hasUpdate?"update":"done");
else setBtn(b,"idle");
b.onclick=()=>startInstall(b,h.id,pvType);
el("pvWeb").onclick=()=>openLink((pvData&&pvData.url)||("https://modrinth.com/"+pvType+"/"+encodeURIComponent(h.id)));
pvSkeleton();
pvTab("Desc");
el("mp").classList.add("away");
el("pv").classList.add("show");
post("project",{gen:g,id:h.id,type:pvType,instance:pvType==="modpack"?"":ddGet("inst")})
}
function closeProject(){
if(!pvOpen&&!el("pv").classList.contains("show"))return;
pvOpen=false;pvGen++;pvData=null;
el("lbx").classList.remove("show");
el("pv").classList.remove("show");
el("mp").classList.remove("away")
}
function setProject(d){
if(!pvOpen||d.gen!==pvGen)return;
pvData=d;
LANG=d.lang==="tr"?"tr-TR":"en-US";
icoFill(el("pvIco"),d.icon,d.title);
el("pvT").textContent=d.title;
el("pvD").textContent=d.desc;
const owner=(d.team||[]).find(m=>/owner/i.test(m.role))||(d.team||[])[0];
pvMeta(owner?owner.name:"",d.downloads,d.followers,d.updated);
const b=el("pvI");
if(!b.classList.contains("busy"))setBtn(b,d.installed?(d.hasUpdate?"update":"done"):"idle");
const box=div("md");
if(d.body&&d.body.trim())box.append(clean(md(d.body)));
else{const p=div("pse");p.textContent=d.desc||t("Modrinth.NoDescription","No description.");box.append(p)}
el("pnDesc").replaceChildren(box);
el("pvVc").textContent=d.versions.length?fmtN(d.versions.length):"";
el("pvGt").style.display=d.gallery.length?"":"none";
el("pvGc").textContent=d.gallery.length||"";
pvVersions();
pvGallery();
pvSide();
pvInd()
}
function projectError(g,m){
if(!pvOpen||g!==pvGen)return;
const p=div("pse");p.textContent=m||t("Modrinth.Error","Error");
el("pnDesc").replaceChildren(p);
el("psd").replaceChildren()
}
function pvTarget(){
if(pvType==="modpack")return{gv:curVersion(),ld:""};
if(!hasInst())return null;
return{gv:instV[ddGet("inst")]||"",ld:pvType==="mod"?instLoader():""}
}
function pvFits(v,tg){return(!tg.gv||v.games.includes(tg.gv))&&(!tg.ld||v.loaders.includes(tg.ld))}
/* filter bar is built once; chips and the toggle change in place (so they animate), only the list re-renders */
function pvVersions(){
const d=pvData,pane=el("pnVer");
if(!d)return;
pane.replaceChildren();
const tg=pvTarget();
const f=div("vf");
[["",t("Modrinth.All","All")],["release",t("Modrinth.Release","Release")],["beta",t("Modrinth.Beta","Beta")],["alpha",t("Modrinth.Alpha","Alpha")]].forEach(([k,n])=>{
if(k&&!d.versions.some(v=>v.kind===k))return;
const c=document.createElement("button");
c.className="vch"+(pvKind===k?" on":"");
c.dataset.k=k;
c.textContent=n;
c.onclick=()=>{
if(pvKind===k)return;
pvKind=k;pvShown=40;
f.querySelectorAll(".vch").forEach(x=>x.classList.toggle("on",x===c));
pvList(true)
};
f.append(c)
});
f.append(div("sp"));
if(tg&&(tg.gv||tg.ld)){
const g=div("tg"+(pvCompat?" on":""));
const lab=document.createElement("span");
lab.textContent=t("Modrinth.CompatibleOnly","Compatible only")+" ("+[tg.gv,ldName(tg.ld)].filter(Boolean).join(" • ")+")";
g.append(lab,document.createElement("i"));
g.onclick=()=>{pvCompat=!pvCompat;pvShown=40;g.classList.toggle("on",pvCompat);pvList(true)};
f.append(g)
}
const box=div("vbox");box.id="pvList";
pane.append(f,box);
pvList(false)
}
let pvListTok=0;
/* loading: the same shimmer skeleton as the result list, then the rows slide in one after another */
function pvList(loading,from){
const box=el("pvList"),d=pvData;
if(!box||!d)return;
const tok=++pvListTok;
if(loading&&!document.body.classList.contains("perf")){
box.replaceChildren();
for(let i=0;i<5;i++){
const r=div("vr sk");r.style.setProperty("--d",i*40+"ms");
const n=div("vn"),a=div("l"),b=div("l");a.style.width=(30+i*7%25)+"%";b.style.width=(55+i*11%30)+"%";
n.append(a,b);r.append(div("vk"),n);box.append(r)
}
setTimeout(()=>{if(tok===pvListTok)pvRows(box,0)},320);
return
}
pvRows(box,from||0)
}
function pvRows(box,from){
const d=pvData,tg=pvTarget();
const list=d.versions.filter(v=>(!pvKind||v.kind===pvKind)&&(!pvCompat||!tg||pvFits(v,tg)));
if(!from)box.replaceChildren();
else box.querySelector(".vmore")?.remove();
if(!list.length){const e=div("pse");e.textContent=t("Modrinth.NoVersionsMatch","No matching versions.");box.append(e);return}
let vl=box.querySelector(".vl");
if(!vl){vl=div("vl");box.append(vl)}
list.slice(from,pvShown).forEach((v,i)=>{
const r=div("vr");
r.style.setProperty("--d",Math.min(i,10)*30+"ms");
const k=div("vk "+(v.kind||"release"));k.textContent=(v.kind||"r").charAt(0).toUpperCase();
k.title=t("Modrinth."+((v.kind||"release").charAt(0).toUpperCase()+(v.kind||"release").slice(1)),v.kind||"release");
const n=div("vn"),b=document.createElement("b"),s=document.createElement("small");
b.textContent=v.name||v.number;
s.textContent=[v.number!==v.name?v.number:"",v.loaders.map(ldName).join(", "),gamesShort(v.games)].filter(Boolean).join("  •  ");
s.title=v.games.join(", ");
n.append(b,s);
const m=div("vm");
m.append(fmtD(v.date),document.createElement("br"),fmtN(v.downloads)+" "+t("Modrinth.Downloads","downloads")+(v.size?" • "+fmtSize(v.size):""));
const ib=document.createElement("button");
ib.className="vb";
ib.textContent=pvType==="modpack"?t("Modrinth.Import","Import"):t("Modrinth.Install","Install");
ib.title=v.file||"";
ib.onclick=()=>startInstall(el("pvI"),d.id,pvType,v.id);
r.append(k,n,m,ib);
vl.append(r)
});
if(list.length>pvShown){
const more=document.createElement("button");
more.className="pb vmore";
more.textContent=t("Modrinth.ShowMore","Show more")+" ("+(list.length-pvShown)+")";
more.onclick=()=>{const f=pvShown;pvShown+=40;pvList(false,f)};
box.append(more)
}
}
function pvGallery(){
const d=pvData,pane=el("pnGal");
pane.replaceChildren();
if(!d||!d.gallery.length)return;
const gl=div("gl");
d.gallery.forEach(g=>{
const it=div("gi"),im=new Image();
im.alt="";im.loading="lazy";im.src=g.url;
im.onerror=()=>it.remove();
it.append(im);
if(g.title){const s=document.createElement("span");s.textContent=g.title;it.append(s)}
it.onclick=()=>{el("lbxI").src=g.raw||g.url;el("lbxT").textContent=[g.title,g.desc].filter(Boolean).join(" — ");el("lbx").classList.add("show")};
gl.append(it)
});
pane.append(gl)
}
function pvSide(){
const d=pvData,sd=el("psd");
sd.replaceChildren();
let n=0;
const box=title=>{const b=div("box");b.style.setProperty("--d",(n++*50)+"ms");const h=div("bt");h.textContent=title;b.append(h);sd.append(b);return b};
const kv=(b,k,v)=>{const r=div("kv"),a=document.createElement("span"),c=document.createElement("span");a.textContent=k;if(v instanceof Node)c.append(v);else c.textContent=v;c.title=c.textContent;r.append(a,c);b.append(r)};
const chips=(b,arr)=>{const w=div("chs");arr.forEach(x=>{const c=div("cp");c.textContent=x;w.append(c)});b.append(w)};
const sub=(b,s)=>{const h=div("bt2");h.textContent=s;b.append(h)};
const info=box(t("Modrinth.Info","Information"));
kv(info,t("Modrinth.Downloads","downloads").replace(/^./,c=>c.toUpperCase()),Number(d.downloads||0).toLocaleString(LANG));
kv(info,t("Modrinth.Followers","followers").replace(/^./,c=>c.toUpperCase()),Number(d.followers||0).toLocaleString(LANG));
kv(info,t("Modrinth.Published","Published"),fmtD(d.published));
kv(info,t("Modrinth.UpdatedAt","Updated"),fmtD(d.updated));
if(d.license&&(d.license.name||d.license.id)){
const name=(d.license.name||d.license.id).replace(/^LicenseRef-/,"").replace(/-/g," ");
if(d.license.url){const a=document.createElement("a");a.textContent=name;a.onclick=()=>openLink(d.license.url);kv(info,t("Modrinth.License","License"),a)}
else kv(info,t("Modrinth.License","License"),name)
}
const mj=majors(d.games),lds=d.loaders.filter(l=>!(pvType==="resourcepack"&&l==="minecraft"));
if(mj.length||lds.length){
const c=box(t("Modrinth.Compatibility","Compatibility"));
if(mj.length){sub(c,t("Modrinth.MinecraftVersions","Minecraft versions"));chips(c,mj.length>12?[...mj.slice(0,12),"+"+(mj.length-12)]:mj)}
if(lds.length){sub(c,t("Modrinth.Loaders","Loaders"));chips(c,lds.map(ldName))}
const side=v=>v==="required"?t("Modrinth.Required","Required"):v==="optional"?t("Modrinth.Optional","Optional"):v==="unsupported"?t("Modrinth.Unsupported","Unsupported"):"";
if((pvType==="mod"||pvType==="modpack")&&(side(d.client)||side(d.server))){
sub(c,t("Modrinth.Environment","Environment"));
if(side(d.client))kv(c,t("Modrinth.ClientSide","Client"),side(d.client));
if(side(d.server))kv(c,t("Modrinth.ServerSide","Server"),side(d.server))
}
}
const cats=d.categories.filter(x=>!(x in LD));
if(cats.length){const c=box(t("Modrinth.Categories","Categories"));chips(c,cats.map(catName))}
const lk=box(t("Modrinth.Links","Links"));
const link=(key,label,url)=>{const b=document.createElement("button");b.className="lk";b.innerHTML=ICO[key]||ICO.link;const s=document.createElement("span");s.textContent=label;b.append(s);b.title=url;b.onclick=()=>openLink(url);lk.append(b)};
link("modrinth",t("Modrinth.OpenOnModrinth","Open on Modrinth"),d.url);
const LN={source:["Modrinth.LinkSource","Source code"],issues:["Modrinth.LinkIssues","Issues"],wiki:["Modrinth.LinkWiki","Wiki"],discord:["Modrinth.LinkDiscord","Discord"],donate:["Modrinth.LinkDonate","Donate"]};
d.links.forEach(x=>{const n2=LN[x.key]||["",x.key];link(x.key,t(n2[0],n2[1]),x.url)});
if(d.team.length){
const tm=box(t("Modrinth.Creators","Creators"));
d.team.forEach(m=>{
const r=div("tm");
if(m.avatar){const im=new Image();im.alt="";im.src=m.avatar;im.onerror=()=>im.replaceWith(document.createElement("i"));r.append(im)}else r.append(document.createElement("i"));
const x=document.createElement("div"),b=document.createElement("b"),s=document.createElement("small");
b.textContent=m.name;s.textContent=m.role||"";x.append(b,s);r.append(x);tm.append(r)
});
}
}
function setResults(d){
if(d.gen!==gen)return;
page=d.page;
const rs=el("rs");
rs.replaceChildren();
rs.scrollTop=0;
if(!d.hits.length)message(t("Modrinth.NoResults","No results found"));
else d.hits.forEach((h,i)=>rs.append(card(h,i)));
el("pinfo").textContent=d.pageInfo;
el("prev").disabled=page<=0;
el("next").disabled=page+1>=d.totalPages;
el("pg").classList.toggle("hide",d.total<=PAGE)
}
function setSearchError(g,m){
if(g!==gen)return;
message(m||"Error");
el("pg").classList.add("hide")
}
function onInstChange(){
if(type==="modpack")return;
if(type==="mod")pickLoader(instLoader());
search(true)
}
let instRun={},runMsg="";
function setInstances(d){
const e=el("inst");
if(!e)return;
const cur=e._v||"";
const items=(d&&d.items)||[];
instRun={};runMsg=(d&&d.runMsg)||"";
items.forEach(x=>{if(x.running)instRun[x.name]=true});
inst={};
instV={};
items.forEach(x=>{
inst[x.name]=x.loader==="vanilla"?"":(x.loader||"");
instV[x.name]=x.version||""
});
const names=items.map(x=>x.name);
e._o=names.length?names.map(n=>[n,null,n]):[["",null,"-"]];
e._v=names.includes(cur)?cur:(names[0]||"");
ddDraw(e);
syncUi();
if(type!=="modpack"&&e._v!==cur){
if(type==="mod")pickLoader(instLoader());
if(started)search(true)
}
}
function setVersions(list){
const e=el("ver");
if(!e)return;
const cur=e._v||"";
const arr=Array.isArray(list)?list:[];
const opts=[["",null,t("Modrinth.AllVersions","All Versions")],...arr.map(v=>[v,null,v])];
e._o=opts;
if(cur===""||arr.includes(cur))e._v=cur;else e._v="";
ddDraw(e)
}
let langSig="";
function applyLanguage(d){
i18n=(d&&d.strings)||{};
const sig=JSON.stringify(i18n),changed=langSig!==""&&sig!==langSig;langSig=sig;
document.querySelectorAll("[data-i18n]").forEach(e=>{const v=i18n[e.dataset.i18n];if(v)e.textContent=v});
document.querySelectorAll("[data-i18n-ph]").forEach(e=>{const v=i18n[e.dataset.i18nPh];if(v)e.placeholder=v});
if(el("ver")._o)ddDraw(el("ver"));
if(el("inst")._o)ddDraw(el("inst"));
moveInd();
if(!started){started=true;search(true)}
else if(changed)search(false);
}
function notice(m){if(m)toast(m,false)}
function installProgress(id,p){findBtns(id).forEach(b=>setBtn(b,"busy",p))}
function installDone(id,ok,m){
findBtns(id).forEach(b=>setBtn(b,ok?"done":"idle"));
if(!ok)toast(m,false)
}
function wake(){
const m=el("mp");
m.classList.add("noanim");
m.classList.remove("out");
void m.offsetWidth;
m.classList.remove("noanim")
}
function goBack(){
if(el("lkc").classList.contains("show")){closeLink();return}
if(el("lbx").classList.contains("show")){el("lbx").classList.remove("show");return}
if(pvOpen){closeProject();return}
el("mp").classList.add("out");
post("back");setTimeout(wake,450)
}
function enter(){
const m=el("mp");
m.classList.add("noanim");
m.classList.remove("out","enter");
void m.offsetWidth;
m.classList.remove("noanim");
m.classList.add("enter")
}
function reset(){
closeProject();
started=false;
page=0;
gen++;
i18n={};
inst={};
instV={};
ddInit("ver",[["",null,"All Versions"]],()=>search(true));
ddInit("inst",[["",null,"-"]],onInstChange);
el("q").value="";
document.querySelectorAll(".tab").forEach((x,idx)=>x.classList.toggle("on",idx===0));
document.querySelectorAll(".ch").forEach((x,idx)=>x.classList.toggle("on",idx===0));
type="mod";
loader="";
document.documentElement.style.setProperty("--ac",TY[type]);
el("lp").classList.remove("hide");
el("rs").replaceChildren();
el("pg").classList.add("hide");
syncUi();
moveInd();
}
document.querySelectorAll(".tab").forEach(b=>b.onclick=()=>{if(!b.classList.contains("on"))setTab(b)});
document.querySelectorAll(".ch").forEach(b=>b.onclick=()=>{if(!b.classList.contains("on"))setLoader(b)});
el("q").addEventListener("input",queue);
el("q").addEventListener("keydown",e=>{if(e.key==="Enter")search(true)});
el("prev").onclick=()=>{if(page>0){page--;search(false)}};
el("next").onclick=()=>{page++;search(false)};
document.addEventListener("keydown",e=>{if(e.key==="Escape"&&document.activeElement!==el("q"))goBack()});
document.addEventListener("visibilitychange",()=>{if(!document.hidden)wake()});
window.addEventListener("resize",moveInd);
window.nelian={notice,applyLanguage,setInstances,setVersions,setResults,setSearchError,installProgress,installDone,enter,reset,setProject,projectError};
document.querySelectorAll(".ptab").forEach(b=>b.onclick=()=>pvTab(b.dataset.p));
el("lbx").onclick=()=>el("lbx").classList.remove("show");
el("pnDesc").addEventListener("click",e=>{
const a=e.target.closest("a");
if(!a)return;
e.preventDefault();
const u=a.getAttribute("href")||"";
if(/^https?:/i.test(u))openLink(u)
});
window.addEventListener("resize",()=>{if(pvOpen)pvInd()});
window.addEventListener("load",()=>{
if(initialized)return;
initialized=true;
reset();
document.documentElement.style.setProperty("--ac",TY[type]);
moveInd();
post("get_state",{keys:keys()});
window.wpSync&&wpSync();
setTimeout(enter,40)
});
</script>
</body>
</html>
""";
    }
}
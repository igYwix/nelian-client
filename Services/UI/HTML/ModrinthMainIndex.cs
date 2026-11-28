    namespace Nelian.Services.UI.HTML
    {
        internal static class ModrinthMainIndex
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
    <title>Nelian Instances</title>
    <style>
    %%BASE_CSS%%
    .hl{display:flex;align-items:flex-start;gap:14px;animation:up .65s var(--e) .05s backwards}
    .bk{width:42px;height:42px;margin-top:1px;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#ddd;transition:transform .4s var(--e),filter .25s}
    .bk:hover{transform:translateX(-3px);filter:brightness(1.25)}
    .bk:active{transform:scale(.92)}
    .ci{width:18px;height:18px}
    .tl{font-size:27px;font-weight:650;letter-spacing:-.7px}
    .sb{margin-top:5px;color:var(--mut);font-size:12px}
    .ha{display:flex;align-items:center;gap:10px}
    .ha .pbtn{min-width:0;height:46px;animation:up .65s var(--e) .1s backwards}
    .ib{width:48px;height:48px;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#eee;transition:transform .5s var(--e),filter .25s}
    .ib:hover{transform:rotate(90deg);filter:brightness(1.25)}
    .ib:active{transform:rotate(90deg) scale(.92)}
    .ac{height:calc(100% - 66px);overflow-y:auto;overflow-x:hidden;padding:16px 4px 120px 1px;-webkit-mask-image:linear-gradient(to bottom,transparent,#000 12px);mask-image:linear-gradient(to bottom,transparent,#000 12px)}
    .gr{display:flex;flex-direction:column;gap:10px}
    .cd{position:relative;padding:16px;border-radius:22px;background:linear-gradient(135deg,rgba(255,255,255,.065),rgba(255,255,255,.025));border:1px solid var(--bd);backdrop-filter:blur(calc(18px*var(--bk,1)));box-shadow:inset 0 1px 0 rgba(255,255,255,.035),0 8px 30px rgba(0,0,0,.13);transition:transform .3s var(--e),background .3s,border-color .3s,box-shadow .3s}
    .cd:hover{transform:translateY(-2px);background:linear-gradient(135deg,rgba(255,255,255,.085),rgba(255,255,255,.035));border-color:var(--bh);box-shadow:inset 0 1px 0 rgba(255,255,255,.05),0 16px 38px rgba(0,0,0,.2)}
    .cd.open{border-color:var(--bh)}
    .cd.open:hover{transform:none}
    .top{display:flex;align-items:center;gap:14px;min-height:56px}
    .cd.new{animation:cin .6s var(--e) backwards;animation-delay:calc(var(--i)*55ms)}
    @keyframes cin{from{opacity:0;transform:translateY(18px) scale(.97)}}
    .cd.out{animation:cout .35s cubic-bezier(.4,0,.2,1) forwards}
    @keyframes cout{to{opacity:0;transform:scale(.94) translateX(30px)}}
    .bg{width:48px;height:48px;flex:none;display:flex;align-items:center;justify-content:center;border-radius:50%;color:var(--c);background:color-mix(in srgb,var(--c) 18%,transparent)}
    .bg svg{width:22px;height:22px}
    .inf{flex:1;min-width:0}
    .nm{overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-size:14px;font-weight:650}
    .vs{margin-top:4px;color:#8a8a92;font-size:10.5px}
    .st{display:none;margin-top:5px;font-size:10px;font-style:italic}
    .st.on{display:block}
    .st.busy{color:#ffc800}
    .st.run,.st.done{color:#3ccf7a}
    .st.crash{color:#ef6b6b}
    .acts{display:flex;gap:8px;flex:none}
    .ab{width:38px;height:38px;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#bbb;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.07);transition:transform .3s var(--e),background .2s,color .2s,opacity .2s}
    .ab svg{width:16px;height:16px}
    .ab:hover{transform:translateY(-2px);background:rgba(255,255,255,.12);color:#fff}
    .ab:active{transform:scale(.92)}
    .ab.go{background:#00c864;color:#fff;border-color:rgba(255,255,255,.15)}
    .ab.go:hover{background:#00b45a}
    .ab.go.wait{background:#ffc800;color:#222;pointer-events:none}
    .ab.go.wait svg{display:none}
    .ab.go.wait::after{content:"";width:14px;height:14px;border:2px solid rgba(0,0,0,.25);border-top-color:#222;border-radius:50%;animation:spin .75s linear infinite}
    .ab.rm{color:#ff8c8c;background:rgba(200,60,60,.18)}
    .ab.rm:hover{background:rgba(210,50,50,.85);color:#fff}
    .ab.arr{color:var(--pl)}
    .ab.arr svg{transition:transform .45s var(--e)}
    .cd.open .arr svg{transform:rotate(180deg)}
    .ab.arr.ld{opacity:.45;pointer-events:none}
    body.busy .ab:not(.arr),body.busy .ha button,body.busy .sw{opacity:.45;pointer-events:none}
    .ex{display:grid;grid-template-rows:0fr;transition:grid-template-rows .5s var(--e)}
    .ex>div{overflow:hidden;min-height:0}
    .cd.open .ex{grid-template-rows:1fr}
    .xc{padding-top:14px;opacity:0;transform:translateY(-6px);transition:opacity .3s,transform .5s var(--e)}
    .cd.open .xc{opacity:1;transform:none;transition-delay:.12s}
    .tb{position:relative;display:flex;padding:4px;border-radius:14px;background:rgba(255,255,255,.04)}
    .tb button{position:relative;z-index:1;flex:1;height:32px;border-radius:10px;color:#888;font-size:11px;font-weight:600;transition:color .25s}
    .tb button:hover{color:#ccc}
    .tb button.on{color:#fff}
    .tind{position:absolute;top:4px;left:0;width:0;height:32px;border-radius:10px;background:rgba(var(--pr),.32);box-shadow:inset 0 0 0 1px rgba(var(--plr),.3);transition:transform .5s var(--e),width .5s var(--e)}
    .xt{display:inline-flex;margin-bottom:10px}
    .xt button{flex:none;width:112px}
    .xl.anim{animation:up .45s var(--e)}
    .xl{max-height:274px;overflow-y:auto;padding:6px;display:flex;flex-direction:column;gap:2px;border-radius:16px;background:rgba(0,0,0,.22)}
    .xe{padding:22px;text-align:center;color:var(--mut);font-size:11px}
    .it{display:flex;align-items:center;gap:8px;height:42px;padding:0 12px 0 6px;flex:none;border-radius:12px;background:rgba(255,255,255,.035);transition:background .2s}
    .it:hover{background:rgba(255,255,255,.06)}
    .ii{width:26px;height:26px;flex:none;display:flex;align-items:center;justify-content:center}
    .ii img{width:100%;height:100%;object-fit:contain}
    .tn{flex:1;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-size:12px;transition:color .25s}
    .it.off .tn{color:var(--mut)}
    .sw{position:relative;width:42px;height:24px;flex:none;transition:opacity .2s}
    .sw input{position:absolute;inset:0;width:100%;height:100%;margin:0;opacity:0;z-index:1;cursor:default}
    .sw i{position:absolute;inset:0;border-radius:12px;background:rgba(255,255,255,.12);transition:background .3s}
    .sw i::after{content:"";position:absolute;top:3px;left:3px;width:18px;height:18px;border-radius:50%;background:#ddd;transition:transform .4s var(--e),background .3s}
    .sw input:checked+i{background:var(--pu)}
    .sw input:checked+i::after{transform:translateX(18px);background:#fff}
    .em{min-height:300px;display:flex;align-items:center;justify-content:center;text-align:center;animation:up .6s var(--e) backwards}
    .emi{width:58px;height:58px;margin:0 auto 14px;display:flex;align-items:center;justify-content:center;border-radius:50%;color:#999;background:rgba(255,255,255,.045);border:1px solid rgba(255,255,255,.07)}
    .emi svg{width:24px;height:24px}
    .emt{color:#8a8a92;font-size:13px}
    .pg{position:fixed;left:50%;bottom:24px;z-index:120;width:420px;max-width:calc(100% - 48px);padding:14px 18px;border-radius:22px;background:linear-gradient(135deg,rgba(40,40,40,.92),rgba(22,22,22,.88));border:1px solid rgba(255,255,255,.1);box-shadow:0 20px 60px rgba(0,0,0,.45);opacity:0;pointer-events:none;transform:translate(-50%,20px);transition:opacity .3s,transform .5s var(--e)}
    .pg.show{opacity:1;transform:translate(-50%,0)}
    .pr{display:flex;justify-content:space-between;gap:12px;font-size:12px;font-weight:600}
    .pr span:first-child{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
    .bar{height:6px;margin-top:10px;border-radius:3px;background:rgba(255,255,255,.08);overflow:hidden}
    .bar i{display:block;height:100%;width:0;border-radius:3px;background:linear-gradient(90deg,#8a2be2,#b66cff);transition:width .35s var(--e)}
    .pd{margin-top:8px;min-height:12px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;color:var(--mut);font-size:10px}
    .cf{position:fixed;inset:0;z-index:250;display:flex;align-items:center;justify-content:center;background:rgba(8,8,12,.5);backdrop-filter:blur(calc(8px*var(--bk,1)));opacity:0;pointer-events:none;transition:opacity .3s}
    .cf.show{opacity:1;pointer-events:auto}
    .cfb{width:340px;padding:24px;text-align:center;border-radius:24px;background:linear-gradient(135deg,rgba(45,45,45,.92),rgba(25,25,25,.88));border:1px solid rgba(255,255,255,.1);box-shadow:0 30px 90px rgba(0,0,0,.5),inset 0 1px 0 rgba(255,255,255,.06);transform:scale(.9) translateY(12px);transition:transform .5s var(--e)}
    .cf.show .cfb{transform:none}
    .cft{font-size:12px;line-height:1.6;color:#d0d0d6}
    .cfr{display:flex;gap:8px;margin-top:20px}
    .cfr button{flex:1;height:36px;border-radius:18px;font-size:11px;font-weight:650;transition:transform .25s var(--e),filter .2s,background .2s,color .2s}
    .cfr button:active{transform:scale(.95)}
    .cfg{color:#aaa;background:rgba(255,255,255,.05);border:1px solid rgba(255,255,255,.07)}
    .cfg:hover{background:rgba(255,255,255,.09);color:#fff}
    .cfd{color:#fff;background:#e5484d}
    .cfd:hover{filter:brightness(1.1)}
    .cfs{color:#fff;background:linear-gradient(135deg,var(--pu),var(--pd))}
    .cfs:hover{filter:brightness(1.1)}
    .rnt{margin-bottom:14px;font-size:14px;font-weight:650}
    .rni{width:100%;height:40px;padding:0 16px;border-radius:20px;color:#fff;font:inherit;font-size:12.5px;background:rgba(0,0,0,.28);border:1px solid rgba(255,255,255,.09);outline:none;transition:border-color .25s,box-shadow .25s}
    .rni:focus{border-color:rgba(var(--plr),.55);box-shadow:0 0 0 3px rgba(var(--pr),.18)}
    .cfs:disabled{opacity:.5;pointer-events:none}
    .cfb.wide{width:420px;max-width:calc(100% - 32px);text-align:left}
    .cfb.wide .rnt{margin-bottom:4px}
    .fl{margin-top:12px}
    .fl label{display:block;margin:0 0 6px 6px;color:var(--mut);font-size:10.5px;font-weight:600}
    .fl.hide{display:none}
    .fr{display:flex;gap:10px}
    .fr .fl{flex:1;min-width:0}
    .dd{position:relative;height:36px;padding:0 34px 0 14px;display:flex;align-items:center;border-radius:18px;background:rgba(255,255,255,.06);border:1px solid var(--bd);font-size:11px;transition:border-color .2s,opacity .2s}
    .dd:hover{border-color:var(--bh)}
    .dd.open{border-color:var(--pl)}
    .dd.dis{opacity:.6;pointer-events:none}
    .dv{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
    .dc{position:absolute;right:15px;top:50%;width:6px;height:6px;margin-top:-6px;border-right:1.5px solid #999;border-bottom:1.5px solid #999;transform:rotate(45deg);transition:transform .35s var(--e),margin .35s var(--e)}
    .dd.open .dc{transform:rotate(225deg);margin-top:-1px}
    .dl{position:absolute;left:0;right:0;top:calc(100% + 6px);z-index:30;max-height:190px;overflow-y:auto;padding:4px;border-radius:16px;background:rgba(var(--sf2r),.98);border:1px solid var(--bh);box-shadow:0 18px 40px rgba(0,0,0,.5);opacity:0;pointer-events:none;transform:translateY(-6px) scale(.97);transform-origin:top;transition:opacity .2s,transform .35s var(--e)}
    .dd.open .dl{opacity:1;pointer-events:auto;transform:none}
    .di{padding:8px 12px;border-radius:12px;transition:background .15s}
    .di:hover{background:rgba(255,255,255,.07)}
    .di.on{background:rgba(var(--pr),.3)}
    .mn{position:fixed;z-index:240;min-width:200px;padding:6px;border-radius:16px;background:linear-gradient(135deg,rgba(45,45,45,.95),rgba(25,25,25,.93));border:1px solid rgba(255,255,255,.1);box-shadow:0 18px 50px rgba(0,0,0,.45),inset 0 1px 0 rgba(255,255,255,.06);backdrop-filter:blur(calc(18px*var(--bk,1)));opacity:0;pointer-events:none;transform:scale(.94) translateY(-4px);transform-origin:top right;transition:opacity .18s,transform .35s var(--e)}
    .mn.show{opacity:1;pointer-events:auto;transform:none}
    .mn button{width:100%;height:36px;display:flex;align-items:center;gap:10px;padding:0 12px;border-radius:10px;color:#ddd;font-size:12px;font-weight:550;text-align:left;transition:background .15s,color .15s}
    .mn button svg{width:15px;height:15px;flex:none}
    .mn button:hover{background:rgba(255,255,255,.08);color:#fff}
    .mn button.dg{color:#ff8c8c}
    .mn button.dg:hover{background:rgba(210,50,50,.85);color:#fff}
    .mn button:disabled{opacity:.4;pointer-events:none}
    .mn hr{height:1px;margin:4px 8px;border:0;background:rgba(255,255,255,.08)}
    body.opaque .mn{background:rgba(var(--sfr),var(--sa,.97))}
    body.hold *{animation-play-state:paused!important}
    body.opaque .cd,body.opaque .cd:hover{background:rgba(var(--sf2r),var(--sa,.97));box-shadow:none}
    body.perf .cd.new{animation:none}
    body.opaque .pg,body.opaque .cfb{background:rgba(var(--sfr),var(--sa,.97))}
    body.opaque .cf{background:rgba(8,8,12,.75)}
    body.perf .hl,body.perf .em{animation:none}
    </style>
    </head>
    <body class="hold">
    <div class="page">
    <div class="hd">
    <div class="hl">
    <div style="width:42px;height:42px;flex:none"></div>
    <div><div class="tl" data-i18n="Modrinth.Instances">Instances</div><div class="sb" data-i18n="Modrinth.InstancesSubtitle">Manage your instances</div></div>
    </div>
    <div class="ha">
    <button class="pbtn" onclick="send('discover')" data-i18n="Modrinth.Discover">Discover</button>
    <button class="ib glass" id="addb" onclick="addMenu(this)"><span class="plus"></span></button>
    </div>
    </div>
    <div class="ac"><div class="gr" id="gr"></div></div>
    </div>
    <div class="pg" id="pg"><div class="pr"><span id="ps"></span><span id="pp">0%</span></div><div class="bar"><i id="pb"></i></div><div class="pd" id="pd"></div></div>
    <div class="cf" id="cf"><div class="cfb">
    <div class="cft" id="cft"></div>
    <div class="cfr"><button class="cfg" onclick="cancelDel()" data-i18n="Main.Stay">Cancel</button><button class="cfd" onclick="confirmDel()" data-i18n="Modrinth.Delete">Delete</button></div>
    </div></div>
    <div class="cf" id="rn"><div class="cfb">
    <div class="rnt" data-i18n="Modrinth.RenameTitle">Rename Instance</div>
    <input class="rni" id="rni" maxlength="64" spellcheck="false" autocomplete="off">
    <div class="cfr"><button class="cfg" onclick="cancelRename()" data-i18n="Main.Stay">Cancel</button><button class="cfs" onclick="confirmRename()" data-i18n="Modrinth.Save">Save</button></div>
    </div></div>
    <div class="cf" id="cr"><div class="cfb wide">
    <div class="rnt" data-i18n="Modrinth.CreateInstance">Create Instance</div>
    <div class="fl"><label data-i18n="Modrinth.Name">Name</label><input class="rni" id="cn" maxlength="64" spellcheck="false" autocomplete="off"></div>
    <div class="fl"><label data-i18n="Modrinth.Loader">Loader</label><div class="tb" id="cl"></div></div>
    <div class="fr">
    <div class="fl"><label data-i18n="Modrinth.GameVersion">Minecraft Version</label><div class="dd" id="cv"></div></div>
    <div class="fl" id="flv"><label data-i18n="Modrinth.LoaderVersion">Loader Version</label><div class="dd" id="clv"></div></div>
    </div>
    <div class="cfr"><button class="cfg" onclick="cancelCreate()" data-i18n="Main.Stay">Cancel</button><button class="cfs" id="cok" onclick="confirmCreate()" data-i18n="Modrinth.Create">Create</button></div>
    </div></div>
    <div class="mn" id="mn"></div>
    %%OVERLAYS%%
    <script>
    %%BASE_JS%%
    let list=[],names=new Set(),busy=false,i18n={},pend=null,ren=null;
    let held=true;
    function release(){
    if(!held)return;
    held=false;
    requestAnimationFrame(()=>requestAnimationFrame(()=>document.body.classList.remove("hold")))
    }
    const S={},tm={},X={};
    const TABS=[["mods","Modrinth.TabMods","Mods"],["resourcepacks","Modrinth.TabResourcepacks","Resource Packs"],["shaderpacks","Modrinth.TabShaders","Shaders"]];
    const ST=n=>X[n]||(X[n]={tab:"mods",open:false,loaded:false,loading:false,data:{},icons:{}});
    const T=(k,d)=>i18n[k]||d;
    const SV='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">';
    const ICO={
    box:SV+'<path d="M21 8l-9-5-9 5v8l9 5 9-5V8z"/><path d="M3.3 7.5L12 12.5l8.7-5M12 22V12.5"/></svg>',
    chev:SV+'<path d="M6 9l6 6 6-6"/></svg>',
    play:'<svg viewBox="0 0 24 24" fill="currentColor"><path d="M8 5.5v13a1 1 0 0 0 1.5.86l10.5-6.5a1 1 0 0 0 0-1.72L9.5 4.64A1 1 0 0 0 8 5.5z"/></svg>',
    folder:SV+'<path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7z"/></svg>',
    dots:'<svg viewBox="0 0 24 24" fill="currentColor"><circle cx="5" cy="12" r="1.9"/><circle cx="12" cy="12" r="1.9"/><circle cx="19" cy="12" r="1.9"/></svg>',
    add:SV+'<path d="M12 5v14M5 12h14"/></svg>',
    imp:SV+'<path d="M12 4v11M7 10l5 5 5-5M5 20h14"/></svg>',
    exp:SV+'<path d="M12 15V4M7 9l5-5 5 5M5 20h14"/></svg>',
    edit:SV+'<path d="M12 20h9"/><path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4 12.5-12.5z"/></svg>',
    trash:SV+'<path d="M4 7h16M10 11v6M14 11v6M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12M9 7V4h6v3"/></svg>'
    };
    const byName=n=>[...document.querySelectorAll(".cd")].find(e=>e.dataset.n===n);
    function keys(){
    const k=new Set(["Modrinth.DeleteConfirm","Modrinth.NoInstances","Modrinth.NoContentFiles","Modrinth.Rename","Modrinth.OpenFolder","Modrinth.ExportPack","Modrinth.Delete","Modrinth.CreateInstance","Modrinth.ImportPack","Modrinth.LoadingContent","Modrinth.NoVersions"]);
    TABS.forEach(t=>k.add(t[1]));
    document.querySelectorAll("[data-i18n]").forEach(e=>k.add(e.dataset.i18n));
    return[...k]
    }
    function applyLanguage(d){
    i18n=(d&&d.strings)||{};
    document.querySelectorAll("[data-i18n]").forEach(e=>{const v=i18n[e.dataset.i18n];if(v)e.textContent=v});
    render()
    }
    function setInstances(l){
    list=Array.isArray(l)?l:[];
    Object.keys(X).forEach(k=>delete X[k]);
    render()
    }
    function itemHtml(it,icon){
    return `<div class="it${it.on?"":" off"}" data-f="${esc(it.file)}"><div class="ii">${icon?`<img src="${esc(icon)}" alt="">`:""}</div><div class="tn">${esc(it.name)}</div><label class="sw"><input type="checkbox"${it.on?" checked":""}><i></i></label></div>`
    }
    function listHtml(n,anim){
    const s=ST(n),d=s.data[s.tab]||[],ic=s.icons[s.tab]||{};
    const rows=d.length?d.map(it=>itemHtml(it,ic[it.file])).join(""):`<div class="xe">${esc(T("Modrinth.NoContentFiles","No files found in this folder"))}</div>`;
    return `<div class="xl${anim?" anim":""}">${rows}</div>`
    }
    function contentHtml(n){
    const s=ST(n);
    const tabs=TABS.map(t=>`<button class="${t[0]===s.tab?"on":""}" data-t="${t[0]}">${esc(T(t[1],t[2]))}</button>`).join("");
    return `<div class="tb xt"><div class="tind"></div>${tabs}</div>${listHtml(n)}`
    }
    // Ayarlardaki sekme göstergesiyle aynı: seçili butonun altına kayar.
    function moveInd(box,instant){
    const b=box&&box.querySelector("button.on"),i=box&&box.querySelector(".tind");
    if(!b||!i)return;
    if(instant)i.style.transition="none";
    i.style.width=b.offsetWidth+"px";
    i.style.transform="translateX("+b.offsetLeft+"px)";
    if(instant){i.offsetWidth;i.style.transition=""}
    }
    function pickTab(box,sel){
    box.querySelectorAll("button").forEach(b=>b.classList.toggle("on",sel(b)));
    moveInd(box)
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
    function cardHtml(x,i,fresh){
    const s=S[x.name]||{},xs=ST(x.name);
    const w=s.state==="busy"||s.state==="run";
    return `<div class="cd${fresh?" new":""}${xs.open?" open":""}" data-n="${esc(x.name)}" style="--i:${i};--c:${esc(x.color)}">
    <div class="top">
    <div class="bg">${ICO.box}</div>
    <div class="inf"><div class="nm">${esc(x.name)}</div><div class="vs">${esc(x.sub)}</div><div class="st${s.text?" on "+s.state:""}">${esc(s.text||"")}</div></div>
    <div class="acts">
    <button class="ab arr${xs.loading?" ld":""}" data-a="content">${ICO.chev}</button>
    <button class="ab go${w?" wait":""}" data-a="play">${ICO.play}</button>
    <button class="ab" data-a="more">${ICO.dots}</button>
    </div></div>
    <div class="ex"><div><div class="xc">${xs.loaded?contentHtml(x.name):""}</div></div></div>
    </div>`
    }
    function refreshContent(c,n){c.querySelector(".xc").innerHTML=contentHtml(n);moveInd(c.querySelector(".xt"),true)}
    function toggleOpen(c,n){
    const s=ST(n);
    if(s.open){s.open=false;c.classList.remove("open");return}
    if(s.loaded){s.open=true;c.classList.add("open");return}
    if(s.loading)return;
    s.loading=true;
    c.querySelector(".arr").classList.add("ld");
    send("get_content",{name:n})
    }
    function setContent(n,data){
    const s=X[n];
    if(!s||!s.loading)return;
    s.loading=false;s.loaded=true;s.open=true;
    s.data=data||{};
    const c=byName(n);
    if(!c)return;
    c.querySelector(".arr").classList.remove("ld");
    refreshContent(c,n);
    c.classList.add("open")
    }
    function contentFailed(n,m){
    const s=X[n];
    if(s)s.loading=false;
    const c=byName(n);
    if(c)c.querySelector(".arr").classList.remove("ld");
    showToast(m||"Error",false)
    }
    function setIcons(n,tab,map){
    const s=X[n];
    if(!s)return;
    s.icons[tab]=map||{};
    const c=byName(n);
    if(!c||s.tab!==tab)return;
    c.querySelectorAll(".it").forEach(r=>{const u=s.icons[tab][r.dataset.f];if(u)r.querySelector(".ii").innerHTML=`<img src="${esc(u)}" alt="">`})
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
    const c=byName(n);
    if(!c||s.tab!==tab)return;
    const r=[...c.querySelectorAll(".it")].find(e=>e.dataset.f===f);
    if(!r)return;
    r.dataset.f=it.file;
    r.classList.toggle("off",!it.on);
    r.querySelector("input").checked=it.on
    }
    function render(){
    const g=$("gr");
    if(!list.length){
    names=new Set();
    g.innerHTML=`<div class="em"><div><div class="emi">${ICO.box}</div><div class="emt">${esc(T("Modrinth.NoInstances","No instances yet"))}</div></div></div>`;
    return
    }
    let f=0;
    g.innerHTML=list.map(x=>{const fresh=!names.has(x.name);return cardHtml(x,fresh?f++:0,fresh)}).join("");
    g.querySelectorAll(".xt").forEach(b=>moveInd(b,true));
    names=new Set(list.map(x=>x.name))
    }
    function paint(c){
    const s=S[c.dataset.n]||{};
    const e=c.querySelector(".st");
    e.className="st"+(s.text?" on "+s.state:"");
    e.textContent=s.text||"";
    c.querySelector(".go").classList.toggle("wait",s.state==="busy"||s.state==="run")
    }
    function setCard(n,st,t){
    S[n]={state:st,text:t};
    clearTimeout(tm[n]);
    if(st==="done")tm[n]=setTimeout(()=>{delete S[n];const c=byName(n);if(c)paint(c)},3500);
    const c=byName(n);
    if(c)paint(c)
    }
    function setBusy(b){busy=!!b;document.body.classList.toggle("busy",busy)}
    function progress(s,v,m,d){
    $("pg").classList.add("show");
    const p=m>0?Math.round(v/m*100):0;
    txt("ps",s);txt("pp",p+"%");txt("pd",d);
    $("pb").style.width=p+"%"
    }
    function hideProgress(){$("pg").classList.remove("show")}
    function cancelDel(){pend=null;$("cf").classList.remove("show")}
    function confirmDel(){
    const n=pend;
    cancelDel();
    if(n===null)return;
    const c=byName(n);
    if(c)c.classList.add("out");
    setTimeout(()=>send("delete",{name:n}),c?300:0)
    }
    function openRename(n){
    const s=S[n]||{};
    if(s.state==="busy"||s.state==="run")return;
    ren=n;
    const i=$("rni");
    i.value=n;
    $("rn").classList.add("show");
    setTimeout(()=>{i.focus();i.select()},60)
    }
    function cancelRename(){ren=null;$("rn").classList.remove("show")}
    function confirmRename(){
    const n=ren,v=$("rni").value.trim();
    cancelRename();
    if(n===null||!v||v===n)return;
    send("rename",{name:n,newName:v})
    }
    $("rni").addEventListener("keydown",e=>{if(e.key==="Enter"){e.preventDefault();confirmRename()}});
    function askDel(n){pend=n;txt("cft",T("Modrinth.DeleteConfirm","Delete {0}?").replace("{0}",n));$("cf").classList.add("show")}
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
    document.querySelector(".ac").addEventListener("scroll",closeMenu,{passive:true});
    window.addEventListener("resize",closeMenu);
    window.addEventListener("blur",closeMenu);
    function cardMenu(btn,n){
    const s=S[n]||{},run=s.state==="busy"||s.state==="run";
    openMenu(btn,[
    {t:T("Modrinth.Rename","Rename"),ico:ICO.edit,dis:run,fn:()=>openRename(n)},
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
    const cn=$("cn");
    send("create",{name:cn.value.trim()||cn.placeholder,loader:C.loader,mc:C.mc,lv:C.loader==="vanilla"?"":$("clv")._v})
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
    $("gr").addEventListener("click",e=>{
    const t=e.target.closest("[data-t]");
    if(t){
    const c=t.closest(".cd"),n=c.dataset.n;
    const s=ST(n);
    if(s.tab===t.dataset.t)return;
    s.tab=t.dataset.t;
    pickTab(t.closest(".xt"),b=>b.dataset.t===s.tab);
    c.querySelector(".xl").outerHTML=listHtml(n,true);
    return
    }
    const b=e.target.closest("[data-a]");
    if(!b)return;
    const c=b.closest(".cd"),n=c.dataset.n,a=b.dataset.a;
    if(a==="content"){toggleOpen(c,n);return}
    if(busy)return;
    if(a==="more")cardMenu(b,n);
    else send(a,{name:n})
    });
    $("gr").addEventListener("change",e=>{
    const i=e.target.closest(".sw input");
    if(!i)return;
    const r=i.closest(".it"),n=i.closest(".cd").dataset.n,s=ST(n);
    const it=(s.data[s.tab]||[]).find(x=>x.file===r.dataset.f);
    if(!it)return;
    it.on=i.checked;
    r.classList.toggle("off",!it.on);
    send("toggle_content",{name:n,tab:s.tab,file:it.file,enable:it.on})
    });
    document.addEventListener("keydown",e=>{if(e.key==="Escape"){closeMenu();cancelDel();cancelRename();cancelCreate()}});
    window.mr={release,applyLanguage,setInstances,setCard,setBusy,setContent,contentFailed,setIcons,contentToggled,progress,hideProgress,setGameVersions,setLoaderVersions,versionsFailed,created,ok:m=>showToast(m,true),error:m=>showToast(m||"Unknown error",false)};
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
using System.Globalization;
using System.Text.Json;
using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// The Modrinth Discover page, made with Nelian.Forms (port of the old HTML ModrinthIndex). The backend
/// (ModrinthBackend) is unchanged: it still "calls" the page with Call(fn, args), which now lands in
/// <see cref="Receive"/>, and the form sends it the same { action, ... } messages the HTML page sent.
/// The project description is the old page's Markdown renderer + sanitizer in an HtmlView (DiscoverDescription).
/// </summary>
public partial class DiscoverForm
{
    private const int PageSize = 20;
    private static readonly Dictionary<string, string> TypeColor = new()
    {
        ["mod"] = "var(--pl,#a59af0)", ["modpack"] = "#ff8200", ["resourcepack"] = "#e6a03c", ["shader"] = "#e65ab4"
    };
    private static readonly Dictionary<string, string> LoaderNames = new()
    {
        ["fabric"] = "Fabric", ["forge"] = "Forge", ["neoforge"] = "NeoForge", ["quilt"] = "Quilt", ["iris"] = "Iris", ["optifine"] = "OptiFine",
        ["minecraft"] = "Minecraft", ["vanilla"] = "Vanilla", ["canvas"] = "Canvas", ["datapack"] = "Data Pack", ["liteloader"] = "LiteLoader",
        ["modloader"] = "ModLoader", ["rift"] = "Rift", ["babric"] = "Babric", ["bukkit"] = "Bukkit", ["paper"] = "Paper", ["spigot"] = "Spigot",
        ["purpur"] = "Purpur", ["folia"] = "Folia", ["sponge"] = "Sponge", ["velocity"] = "Velocity", ["bungeecord"] = "BungeeCord", ["waterfall"] = "Waterfall"
    };

    internal static CultureInfo Culture = CultureInfo.GetCultureInfo("en-US");

    private string _type = "mod", _loader = "";
    private int _page, _gen, _seq;
    private bool _started;
    private readonly Dictionary<string, string> _instLoader = new(), _instVersion = new();
    private readonly HashSet<string> _instRunning = new();
    private string _runMsg = "";
    private List<string> _instNames = new();
    private List<string> _versions = new();
    private readonly List<ResultCard> _cards = new();
    private readonly Dictionary<string, (string State, int Pct)> _install = new();

    /// <summary>A message for the backend: { action, ...data } (the HTML page's post()).</summary>
    public event Action<JsonElement>? Send;
    /// <summary>A message for the shell's toast.</summary>
    public event Action<string>? Toasted;
    /// <summary>A web link to open (the backend asks first).</summary>
    public event Action<string>? LinkRequested;

    private void Post(string action, object? data = null)
    {
        var d = new Dictionary<string, object?> { ["action"] = action };
        if (data != null)
            foreach (var p in data.GetType().GetProperties()) d[p.Name] = p.GetValue(data);
        Send?.Invoke(JsonSerializer.SerializeToElement(d));
    }

    private static string T(string key) => Application.Translate("@" + key);

    private void OnLoad()
    {
        htmDesc.Html = DiscoverDescription.Html;
        ResetState();
        Post("get_state");
    }

    // ------------------------------------------------------------------ the backend's Call(fn, args)

    public void Receive(string fn, JsonElement[] a)
    {
        switch (fn)
        {
            case "applyLanguage":
                if (!_started) { _started = true; Search(true); }
                else { PaintTabs(); PaintVersionsBox(); }
                break;
            case "setInstances": SetInstances(a[0]); break;
            case "setVersions": SetVersions(a[0]); break;
            case "setResults": SetResults(a[0]); break;
            case "setSearchError": if (a[0].GetInt32() == _gen) { ShowMessage(a[1].GetString() ?? "Error"); pager.Visible = false; } break;
            case "installProgress": SetInstall(a[0].GetString()!, "busy", a[1].GetInt32()); break;
            case "installDone":
                SetInstall(a[0].GetString()!, a[1].GetBoolean() ? "done" : "idle", 0);
                if (!a[1].GetBoolean()) Toasted?.Invoke(a[2].GetString() ?? "");
                break;
            case "notice": if (a[0].GetString() is { Length: > 0 } m) Toasted?.Invoke(m); break;
            case "setProject": SetProject(a[0]); break;
            case "projectError": if (_pvOpen && a[0].GetInt32() == _pvGen) ProjectError(a[1].GetString() ?? "Error"); break;
            case "enter": break;
            case "reset": ResetState(); break;
        }
    }

    // ------------------------------------------------------------------ filters

    private void ResetState()
    {
        CloseProject();
        _started = false;
        _page = 0;
        _gen++;
        _type = "mod";
        _loader = "";
        txtQuery.Text = "";
        _instNames = new();
        _instLoader.Clear();
        _instVersion.Clear();
        lstResults.Controls.Clear();
        _cards.Clear();
        pager.Visible = false;
        PaintTabs();
        PaintVersionsBox();
        PaintInstancesBox();
        SyncUi();
    }

    private bool HasInst => cbInst.SelectedItem is { } n && _instLoader.ContainsKey(n);
    private string InstLoader => HasInst ? _instLoader[cbInst.SelectedItem!] : "";
    private string CurInstance => _type == "modpack" || !HasInst ? "" : cbInst.SelectedItem!;

    private string CurVersion()
    {
        if (_type != "modpack" && HasInst) return _instVersion.GetValueOrDefault(cbInst.SelectedItem!) ?? "";
        int i = cbVer.SelectedIndex;
        return i > 0 && i - 1 < _versions.Count ? _versions[i - 1] : "";
    }

    private void SyncUi()
    {
        bool mp = _type == "modpack";
        cbInst.Visible = !mp;
        cbVer.Visible = mp || !HasInst;
        // both boxes only without an instance: the version box then sits left of the instance box
        bool both = cbVer.Visible && cbInst.Visible;
        cbVer.X = both ? 674 : 874;
        txtQuery.X = both ? 244 : 444;
        picSearch.X = txtQuery.X + 14;
        ldBar.Visible = _type is "mod" or "modpack";
    }

    private Button[] TabButtons => new[] { tabMod, tabModpack, tabResourcepack, tabShader };
    private static readonly string[] TypeIds = { "mod", "modpack", "resourcepack", "shader" };
    private Button[] LoaderChips => new[] { ldAll, ldFabric, ldForge, ldNeoforge, ldQuilt };
    private static readonly string[] LoaderIds = { "", "fabric", "forge", "neoforge", "quilt" };

    private void PaintTabs()
    {
        var tabs = TabButtons;
        for (int i = 0; i < tabs.Length; i++)
        {
            bool on = TypeIds[i] == _type;
            tabs[i].ForeColor = on ? "#fff" : null;
            tabs[i].BackColor = on ? $"color-mix(in srgb,{TypeColor[_type]} 24%,transparent)" : null;
            tabs[i].SetStyle("borderColor", on ? $"color-mix(in srgb,{TypeColor[_type]} 48%,transparent)" : null);
        }
        PaintChips();
    }

    private void PaintChips()
    {
        var chips = LoaderChips;
        string c = TypeColor[_type];
        for (int i = 0; i < chips.Length; i++)
        {
            bool on = LoaderIds[i] == _loader;
            chips[i].ForeColor = on ? "#fff" : null;
            chips[i].BackColor = on ? $"color-mix(in srgb,{c} 22%,transparent)" : null;
            chips[i].SetStyle("borderColor", on ? $"color-mix(in srgb,{c} 45%,transparent)" : null);
        }
    }

    private void PickLoader(string l)
    {
        _loader = Array.IndexOf(LoaderIds, l) >= 0 ? l : "";
        PaintChips();
    }

    private void OnTab(UiEventArgs e)
    {
        int i = Array.IndexOf(TabButtons, e.Sender as Button);
        if (i < 0 || TypeIds[i] == _type) return;
        _type = TypeIds[i];
        SyncUi();
        if (_type == "mod") PickLoader(InstLoader);
        else if (_type == "modpack") PickLoader("");
        PaintTabs();
        Search(true);
    }

    private void OnLoaderChip(UiEventArgs e)
    {
        int i = Array.IndexOf(LoaderChips, e.Sender as Button);
        if (i < 0 || LoaderIds[i] == _loader) return;
        _loader = LoaderIds[i];
        PaintChips();
        Queue();
    }

    private int _queueTok;
    private async void Queue()
    {
        int tok = ++_queueTok;
        await Task.Delay(350);
        if (tok == _queueTok) Search(true);
    }

    private void OnQueryChanged(UiEventArgs e) => Queue();
    private void OnQuerySubmit(UiEventArgs e) { _queueTok++; Search(true); }
    private void OnVerChanged(UiEventArgs e) => Search(true);

    private void OnInstChanged(UiEventArgs e)
    {
        SyncUi();
        if (_type == "modpack") return;
        if (_type == "mod") PickLoader(InstLoader);
        Search(true);
    }

    private void OnPrev(UiEventArgs e) { if (_page > 0) { _page--; Search(false); } }
    private void OnNext(UiEventArgs e) { _page++; Search(false); }

    private void SetInstances(JsonElement d)
    {
        string? cur = cbInst.SelectedItem;
        _instLoader.Clear(); _instVersion.Clear(); _instRunning.Clear();
        _runMsg = d.TryGetProperty("runMsg", out var rm) ? rm.GetString() ?? "" : "";
        var names = new List<string>();
        foreach (var x in d.GetProperty("items").EnumerateArray())
        {
            string n = x.GetProperty("name").GetString() ?? "";
            string l = x.GetProperty("loader").GetString() ?? "";
            names.Add(n);
            _instLoader[n] = l == "vanilla" ? "" : l;
            _instVersion[n] = x.GetProperty("version").GetString() ?? "";
            if (x.GetProperty("running").GetBoolean()) _instRunning.Add(n);
        }
        _instNames = names;
        PaintInstancesBox();
        cbInst.SelectedItem = cur != null && names.Contains(cur) ? cur : names.FirstOrDefault();
        SyncUi();
        if (_type != "modpack" && cbInst.SelectedItem != cur)
        {
            if (_type == "mod") PickLoader(InstLoader);
            if (_started) Search(true);
        }
    }

    private void PaintInstancesBox()
    {
        cbInst.Items.Reset(_instNames);
        cbInst.Placeholder = "-";
        cbInst.Enabled = _instNames.Count > 0;
    }

    private void SetVersions(JsonElement list)
    {
        string cur = CurVersionChoice();
        _versions = list.ValueKind == JsonValueKind.Array ? list.EnumerateArray().Select(v => v.GetString() ?? "").ToList() : new();
        PaintVersionsBox();
        int i = cur.Length > 0 ? _versions.IndexOf(cur) : -1;
        cbVer.SelectedIndex = i >= 0 ? i + 1 : 0;
    }

    private string CurVersionChoice() { int i = cbVer.SelectedIndex; return i > 0 && i - 1 < _versions.Count ? _versions[i - 1] : ""; }

    private void PaintVersionsBox()
    {
        int sel = Math.Max(0, cbVer.SelectedIndex);
        cbVer.Items.Reset(new[] { T("Modrinth.AllVersions") }.Concat(_versions));
        cbVer.SelectedIndex = sel;
    }

    // ------------------------------------------------------------------ results

    private void Search(bool reset)
    {
        _queueTok++;
        if (reset) _page = 0;
        int g = ++_gen;
        btnPrev.Enabled = btnNext.Enabled = false;
        lstResults.Controls.Clear();
        _cards.Clear();
        lblMessage.Visible = false;
        ring.Visible = true;
        Post("search", new
        {
            gen = g,
            query = txtQuery.Text.Trim(),
            type = _type,
            loader = _type is "mod" or "modpack" ? _loader : "",
            version = CurVersion(),
            instance = _type == "modpack" ? "" : CurInstance,
            page = _page
        });
    }

    private void ShowMessage(string m)
    {
        ring.Visible = false;
        lstResults.Controls.Clear();
        _cards.Clear();
        lblMessage.Text = m;
        lblMessage.Visible = true;
    }

    private void SetResults(JsonElement d)
    {
        if (d.GetProperty("gen").GetInt32() != _gen) return;
        _page = d.GetProperty("page").GetInt32();
        ring.Visible = false;
        lstResults.Controls.Clear();
        _cards.Clear();
        var hits = d.GetProperty("hits").EnumerateArray().Select(h => new DiscoverHit(
            S(h, "id"), S(h, "title"), S(h, "desc"), S(h, "author"), h.GetProperty("downloads").GetInt64(), S(h, "icon"), S(h, "loaders"),
            h.GetProperty("installed").GetBoolean(), h.GetProperty("hasUpdate").GetBoolean())).ToList();
        if (hits.Count == 0) ShowMessage(T("Modrinth.NoResults"));
        else lblMessage.Visible = false;
        string color = TypeColor[_type], dl = T("Modrinth.Downloads"), pt = _type;
        foreach (var h in hits)
        {
            var c = new ResultCard("rc" + ++_seq);
            c.Show(h, color, dl);
            if (!_install.ContainsKey(h.Id) || _install[h.Id].State != "busy")
                _install[h.Id] = (h.Installed ? (h.HasUpdate ? "update" : "done") : "idle", 0);
            c.Opened += x => OpenProject(x.Hit, pt);
            c.InstallClicked += x => StartInstall(x.Hit.Id, pt, null);
            lstResults.Controls.Add(c);
            _cards.Add(c);
            PaintButton(c.InstallButton, h.Id, pt);
        }
        lblPage.Text = d.GetProperty("pageInfo").GetString() ?? "";
        btnPrev.Enabled = _page > 0;
        btnNext.Enabled = _page + 1 < d.GetProperty("totalPages").GetInt32();
        pager.Visible = d.GetProperty("total").GetInt32() > PageSize;
    }

    private static string S(JsonElement e, string n) => e.TryGetProperty(n, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() ?? "" : "";

    /// <summary>An icon picture, or the title's first letter on a tinted square when there is none.</summary>
    internal static void ShowIcon(PictureBox pic, Label letter, string url, string title, string color)
    {
        bool has = url.Length > 0;
        pic.Image = has ? url : null;
        pic.BackColor = $"color-mix(in srgb,{color} 14%,rgba(255,255,255,.03))";
        letter.Text = has ? "" : (title.Length > 0 ? title[..1].ToUpperInvariant() : "?");
        letter.ForeColor = color;
    }

    // ------------------------------------------------------------------ installing

    private void StartInstall(string id, string pt, string? versionId)
    {
        var st = _install.GetValueOrDefault(id);
        if (st.State == "busy" || (versionId == null && st.State == "done")) return;
        if (pt == "mod" && cbInst.SelectedItem is { } n && _instRunning.Contains(n))
        {
            Toasted?.Invoke(_runMsg.Length > 0 ? _runMsg : "This instance is running. Close the game to install mods.");
            return;
        }
        SetInstall(id, "busy", 0);
        Post("install", new
        {
            id,
            type = pt,
            instance = pt == "modpack" ? "" : CurInstance,
            loader = pt is "mod" or "modpack" ? _loader : "",
            version = pt == "modpack" ? CurVersion() : "",
            versionId = versionId ?? ""
        });
    }

    private void SetInstall(string id, string state, int pct)
    {
        _install[id] = (state, pct);
        foreach (var c in _cards.Where(c => c.Hit.Id == id)) PaintButton(c.InstallButton, id, _type);
        if (_pvOpen && _pvId == id) PaintButton(btnPvInstall, id, _pvType);
    }

    private void PaintButton(Button b, string id, string pt)
    {
        var (state, pct) = _install.GetValueOrDefault(id);
        string c = state switch { "done" => "#55c878", "update" => "#ff8200", _ => TypeColor.GetValueOrDefault(pt, "var(--pl,#a59af0)") };
        b.Text = state switch
        {
            "busy" => pct + "%",
            "done" => T("Modrinth.InstalledBadge"),
            "update" => T("Modrinth.Update"),
            _ => T(pt == "modpack" ? "Modrinth.Import" : "Modrinth.Install")
        };
        b.ForeColor = c;
        // busy: a progress fill (a gradient is a background image, not a colour: Forms 0.8 BackColor = background-color)
        b.BackColor = $"color-mix(in srgb,{c} 14%,transparent)";
        b.SetStyle("background", state == "busy"
            ? $"linear-gradient(90deg,color-mix(in srgb,{c} 30%,transparent) {pct}%,color-mix(in srgb,{c} 10%,transparent) {pct}%)"
            : null);
        b.SetStyle("borderColor", $"color-mix(in srgb,{c} 28%,transparent)");
        b.SetStyle("pointerEvents", state is "busy" or "done" ? "none" : null);
    }

    // ------------------------------------------------------------------ project page

    private bool _pvOpen;
    private int _pvGen, _pvShown = 40;
    private string _pvId = "", _pvType = "mod", _pvKind = "", _pvUrl = "";
    private bool _pvCompat = true;
    private List<DiscoverVersion> _pvVersions = new();
    private bool _pvLoaded;

    private void OpenProject(DiscoverHit h, string pt)
    {
        _pvOpen = true;
        _pvLoaded = false;
        _pvType = pt;
        _pvId = h.Id;
        _pvKind = "";
        _pvShown = 40;
        _pvCompat = pt != "modpack" && HasInst;
        _pvUrl = "https://modrinth.com/" + pt + "/" + Uri.EscapeDataString(h.Id);
        int g = ++_pvGen;
        ShowIcon(picPv, lblPvLetter, h.Icon, h.Title, TypeColor[pt]);
        lblPvTitle.Text = h.Title;
        lblPvDesc.Text = h.Desc;
        lblPvMeta.Text = Meta(h.Author, h.Downloads, null, null);
        PaintButton(btnPvInstall, h.Id, pt);
        _pvVersions = new();
        ptVer.Badge = "";
        ptGal.Visible = false;
        lstSide.Controls.Clear();
        lstVer.Controls.Clear();
        pnGal.Controls.Clear();
        ShowDescription(new { body = "", empty = "…" });
        PvTab(0);
        pnSearch.Visible = false;
        pnDetail.Visible = true;
        Post("project", new { gen = g, id = h.Id, type = pt, instance = pt == "modpack" ? "" : CurInstance });
    }

    private void CloseProject()
    {
        _pvOpen = false;
        _pvGen++;
        flyLightbox.Hide();
        pnDetail.Visible = false;
        pnSearch.Visible = true;
    }

    /// <summary>Esc / the shell's back button: lightbox, then the project page, then leave Discover.</summary>
    public void GoBack()
    {
        if (flyLightbox.IsOpen) { flyLightbox.Hide(); return; }
        if (_pvOpen) { CloseProject(); return; }
        Post("back");
    }

    private void PvTab(int i)
    {
        var tabs = new[] { ptDesc, ptVer, ptGal };
        for (int k = 0; k < 3; k++)
        {
            tabs[k].ForeColor = k == i ? "#fff" : null;
            tabs[k].BackColor = k == i ? "color-mix(in srgb,var(--pl,#a59af0) 24%,transparent)" : null;
            tabs[k].SetStyle("borderColor", k == i ? "color-mix(in srgb,var(--pl,#a59af0) 48%,transparent)" : null);
        }
        htmDesc.Visible = i == 0;
        pnVer.Visible = i == 1;
        pnGal.Visible = i == 2;
    }

    private void OnPvTab(UiEventArgs e) => PvTab(e.Sender == ptVer ? 1 : e.Sender == ptGal ? 2 : 0);
    private void OnPvWeb(UiEventArgs e) => LinkRequested?.Invoke(_pvUrl);
    private void OnPvInstall(UiEventArgs e) { if (_pvOpen) StartInstall(_pvId, _pvType, null); }

    private object? _description;

    private void ShowDescription(object d)
    {
        _description = d;
        htmDesc.PostMessage(d);
    }

    // the frame reloads when the form is re-rendered (language change): send the text again
    private void OnDescLoaded(UiEventArgs e) { if (_description != null) htmDesc.PostMessage(_description); }

    private void OnDescMessage(HtmlMessageEventArgs e)
    {
        if (e.Data.ValueKind == JsonValueKind.Object && e.Data.TryGetProperty("open", out var u) && u.GetString() is { } url)
            LinkRequested?.Invoke(url);
    }

    private void ProjectError(string m)
    {
        ShowDescription(new { body = "", empty = m });
        lstSide.Controls.Clear();
    }

    private void SetProject(JsonElement d)
    {
        if (!_pvOpen || d.GetProperty("gen").GetInt32() != _pvGen) return;
        _pvLoaded = true;
        Culture = CultureInfo.GetCultureInfo(S(d, "lang") == "tr" ? "tr-TR" : "en-US");
        _pvId = S(d, "id");
        _pvUrl = S(d, "url");
        ShowIcon(picPv, lblPvLetter, S(d, "icon"), S(d, "title"), TypeColor.GetValueOrDefault(_pvType, "var(--pl,#a59af0)"));
        lblPvTitle.Text = S(d, "title");
        lblPvDesc.Text = S(d, "desc");
        var team = d.GetProperty("team").EnumerateArray().Select(m => (Name: S(m, "name"), Avatar: S(m, "avatar"), Role: S(m, "role"))).ToList();
        var owner = team.FirstOrDefault(m => m.Role.Contains("owner", StringComparison.OrdinalIgnoreCase));
        if (owner.Name == null && team.Count > 0) owner = team[0];
        long downloads = d.GetProperty("downloads").GetInt64(), followers = d.GetProperty("followers").GetInt64();
        lblPvMeta.Text = Meta(owner.Name ?? "", downloads, followers, S(d, "updated"));
        if (_install.GetValueOrDefault(_pvId).State != "busy")
            _install[_pvId] = (d.GetProperty("installed").GetBoolean() ? (d.GetProperty("hasUpdate").GetBoolean() ? "update" : "done") : "idle", 0);
        PaintButton(btnPvInstall, _pvId, _pvType);

        ShowDescription(new { body = S(d, "body"), empty = S(d, "desc") is { Length: > 0 } ds ? ds : T("Modrinth.NoDescription") });

        _pvVersions = d.GetProperty("versions").EnumerateArray().Select(v => new DiscoverVersion(
            S(v, "id"), S(v, "name"), S(v, "number"), S(v, "kind"), S(v, "date"), v.GetProperty("downloads").GetInt64(),
            v.GetProperty("loaders").EnumerateArray().Select(x => x.GetString() ?? "").ToArray(),
            v.GetProperty("games").EnumerateArray().Select(x => x.GetString() ?? "").ToArray(),
            S(v, "file"), v.GetProperty("size").GetInt64())).ToList();
        ptVer.Badge = _pvVersions.Count > 0 ? FmtN(_pvVersions.Count) : "";
        var gallery = d.GetProperty("gallery").EnumerateArray().ToList();
        ptGal.Visible = gallery.Count > 0;
        ptGal.Badge = gallery.Count.ToString();

        PvVersionsBar();
        PvRows();
        PvGallery(gallery);
        PvSide(d, team);
    }

    // ---- versions tab

    private (string Gv, string Ld)? Target()
    {
        if (_pvType == "modpack") return (CurVersion(), "");
        if (!HasInst) return null;
        return (_instVersion.GetValueOrDefault(cbInst.SelectedItem!) ?? "", _pvType == "mod" ? InstLoader : "");
    }

    private static bool Fits(DiscoverVersion v, (string Gv, string Ld) t) =>
        (t.Gv.Length == 0 || v.Games.Contains(t.Gv)) && (t.Ld.Length == 0 || v.Loaders.Contains(t.Ld));

    private void PvVersionsBar()
    {
        var chips = new[] { (vkAll, ""), (vkRelease, "release"), (vkBeta, "beta"), (vkAlpha, "alpha") };
        foreach (var (b, k) in chips)
        {
            b.Visible = k.Length == 0 || _pvVersions.Any(v => v.Kind == k);
            bool on = _pvKind == k;
            b.ForeColor = on ? "#fff" : null;
            b.BackColor = on ? "color-mix(in srgb,var(--pl,#a59af0) 22%,transparent)" : null;
            b.SetStyle("borderColor", on ? "color-mix(in srgb,var(--pl,#a59af0) 45%,transparent)" : null);
        }
        var tg = Target();
        bool show = tg is { } t && (t.Gv.Length > 0 || t.Ld.Length > 0);
        tglCompat.Visible = show;
        if (show)
        {
            var t2 = tg!.Value;
            tglCompat.Text = T("Modrinth.CompatibleOnly") + " (" + string.Join(" • ", new[] { t2.Gv, LdName(t2.Ld) }.Where(s => s.Length > 0)) + ")";
            tglCompat.Checked = _pvCompat;
        }
    }

    private void OnVerKind(UiEventArgs e)
    {
        string k = e.Sender == vkRelease ? "release" : e.Sender == vkBeta ? "beta" : e.Sender == vkAlpha ? "alpha" : "";
        if (k == _pvKind) return;
        _pvKind = k;
        _pvShown = 40;
        PvVersionsBar();
        PvRows();
    }

    private void OnCompat(UiEventArgs e)
    {
        _pvCompat = tglCompat.Checked;
        _pvShown = 40;
        PvRows();
    }

    private void PvRows()
    {
        lstVer.Controls.Clear();
        var tg = Target();
        var list = _pvVersions.Where(v => (_pvKind.Length == 0 || v.Kind == _pvKind) && (!_pvCompat || tg == null || Fits(v, tg.Value))).ToList();
        if (list.Count == 0)
        {
            lstVer.Controls.Add(new Label("vm" + ++_seq) { Text = T("Modrinth.NoVersionsMatch"), ForeColor = "var(--mut,#9f9fa6)", FontSize = 12 });
            return;
        }
        string install = T(_pvType == "modpack" ? "Modrinth.Import" : "Modrinth.Install"), dl = T("Modrinth.Downloads");
        foreach (var v in list.Take(_pvShown))
        {
            var r = new VersionRow("vr" + ++_seq);
            string kind = v.Kind.Length > 0 ? v.Kind : "release";
            string info = string.Join("  •  ", new[] { v.Number != v.Name ? v.Number : "", string.Join(", ", v.Loaders.Select(LdName)), GamesShort(v.Games) }.Where(s => s.Length > 0));
            string meta = FmtD(v.Date) + "\n" + FmtN(v.Downloads) + " " + dl + (v.Size > 0 ? " • " + FmtSize(v.Size) : "");
            r.Show(v, T("Modrinth." + char.ToUpperInvariant(kind[0]) + kind[1..]), info, meta, install);
            r.InstallClicked += x => StartInstall(_pvId, _pvType, x.Version.Id);
            lstVer.Controls.Add(r);
        }
        if (list.Count > _pvShown)
        {
            var more = new Button("vmore" + ++_seq) { Text = T("Modrinth.ShowMore") + " (" + (list.Count - _pvShown) + ")" };
            more.Click += (_, _) => { _pvShown += 40; PvRows(); };
            lstVer.Controls.Add(more);
        }
    }

    // ---- gallery tab

    private void PvGallery(List<JsonElement> gallery)
    {
        pnGal.Controls.Clear();
        foreach (var g in gallery)
        {
            string url = S(g, "url"), raw = S(g, "raw"), title = S(g, "title"), desc = S(g, "desc");
            var tile = new GalleryTile("gi" + ++_seq);
            tile.Show(url, title);
            tile.Opened += () =>
            {
                picLightbox.Image = raw.Length > 0 ? raw : url;
                lblLightbox.Text = string.Join(" — ", new[] { title, desc }.Where(s => s.Length > 0));
                flyLightbox.ShowAt(null, "center");
            };
            pnGal.Controls.Add(tile);
        }
    }

    // ---- side column

    private void PvSide(JsonElement d, List<(string Name, string Avatar, string Role)> team)
    {
        lstSide.Controls.Clear();
        StackPanel Box(string title)
        {
            var b = new StackPanel("sb" + ++_seq) { Spacing = 0, Anchor = "top,left,right" };
            b.SetStyle("background", "rgba(var(--sf2r,44,44,44),var(--ga,.5))");
            b.SetStyle("border", "1px solid rgba(255,255,255,.08)");
            b.SetStyle("borderRadius", "12px");
            b.SetStyle("padding", "14px 16px");
            lstSide.Controls.Add(b);
            var h = new Label("sh" + ++_seq) { Text = title, FontSize = 10, FontBold = true, ForeColor = "var(--pl,#a59af0)" };
            h.SetStyle("lineHeight", "14px");
            h.SetStyle("marginBottom", "9px");
            b.Controls.Add(h);
            return b;
        }
        void Sub(StackPanel b, string s)
        {
            var l = new Label("ss" + ++_seq) { Text = s, FontSize = 11, FontBold = true, ForeColor = "#8a8a92" };
            l.SetStyle("lineHeight", "15px");
            l.SetStyle("margin", b.Controls.Count == 1 ? "1px 0 7px" : "10px 0 7px");
            b.Controls.Add(l);
        }
        void Kv(StackPanel b, string k, string v, string? link = null)
        {
            var row = new StackPanel("kv" + ++_seq) { Orientation = "horizontal", Spacing = 8, Anchor = "top,left,right" };
            row.SetStyle("justifyContent", "space-between");
            row.SetStyle("padding", "4px 0");
            row.SetStyle("lineHeight", "16px");
            b.Controls.Add(row);
            row.Controls.Add(KeyLabel(k));
            Control val;
            if (link == null) val = new Label("kv" + ++_seq) { Text = v, FontSize = 12, ForeColor = "#eee", Tooltip = v };
            else
            {
                var a = new LinkLabel("kl" + ++_seq) { Text = v, Tooltip = link };
                a.SetStyle("fontSize", "12px");
                a.SetStyle("display", "block");
                a.LinkClicked += (_, _) => LinkRequested?.Invoke(link);
                val = a;
            }
            // a long value (a license name) is cut with an ellipsis instead of running out of the box
            val.SetStyle("minWidth", "0");
            val.SetStyle("flex", "0 1 auto");
            val.SetStyle("overflow", "hidden");
            val.SetStyle("textOverflow", "ellipsis");
            val.SetStyle("whiteSpace", "nowrap");
            row.Controls.Add(val);
        }
        Label KeyLabel(string k)
        {
            var l = new Label("kk" + ++_seq) { Text = k, FontSize = 12, ForeColor = "#8a8a92" };
            l.SetStyle("flex", "none");
            return l;
        }
        void Chips(StackPanel b, IEnumerable<string> items)
        {
            var f = new FlowLayoutPanel("fl" + ++_seq) { Spacing = 6, Anchor = "top,left,right" };
            b.Controls.Add(f);
            foreach (var x in items)
            {
                var c = new Label("cp" + ++_seq) { Text = x, FontSize = 11, FontBold = true, ForeColor = "#ccc" };
                c.SetStyle("padding", "4px 10px");
                c.SetStyle("lineHeight", "15px");
                c.SetStyle("borderRadius", "12px");
                c.SetStyle("background", "rgba(255,255,255,.06)");
                c.SetStyle("border", "1px solid rgba(255,255,255,.06)");
                f.Controls.Add(c);
            }
        }
        string Cap(string s) => s.Length > 0 ? char.ToUpper(s[0], Culture) + s[1..] : s;

        var info = Box(T("Modrinth.Info"));
        Kv(info, Cap(T("Modrinth.Downloads")), d.GetProperty("downloads").GetInt64().ToString("N0", Culture));
        Kv(info, Cap(T("Modrinth.Followers")), d.GetProperty("followers").GetInt64().ToString("N0", Culture));
        Kv(info, T("Modrinth.Published"), FmtD(S(d, "published")));
        Kv(info, T("Modrinth.UpdatedAt"), FmtD(S(d, "updated")));
        if (d.TryGetProperty("license", out var lic) && lic.ValueKind == JsonValueKind.Object && (S(lic, "name") + S(lic, "id")).Length > 0)
        {
            string name = (S(lic, "name") is { Length: > 0 } n ? n : S(lic, "id")).Replace("LicenseRef-", "").Replace('-', ' ');
            Kv(info, T("Modrinth.License"), name, S(lic, "url") is { Length: > 0 } u ? u : null);
        }

        var games = d.GetProperty("games").EnumerateArray().Select(x => x.GetString() ?? "").ToList();
        var mj = Majors(games);
        var lds = d.GetProperty("loaders").EnumerateArray().Select(x => x.GetString() ?? "").Where(l => !(_pvType == "resourcepack" && l == "minecraft")).ToList();
        string Side(string v) => v switch { "required" => T("Modrinth.Required"), "optional" => T("Modrinth.Optional"), "unsupported" => T("Modrinth.Unsupported"), _ => "" };
        string client = Side(S(d, "client")), server = Side(S(d, "server"));
        if (mj.Count > 0 || lds.Count > 0)
        {
            var c = Box(T("Modrinth.Compatibility"));
            if (mj.Count > 0) { Sub(c, T("Modrinth.MinecraftVersions")); Chips(c, mj.Count > 12 ? mj.Take(12).Append("+" + (mj.Count - 12)) : mj); }
            if (lds.Count > 0) { Sub(c, T("Modrinth.Loaders")); Chips(c, lds.Select(LdName)); }
            if (_pvType is "mod" or "modpack" && (client.Length > 0 || server.Length > 0))
            {
                Sub(c, T("Modrinth.Environment"));
                if (client.Length > 0) Kv(c, T("Modrinth.ClientSide"), client);
                if (server.Length > 0) Kv(c, T("Modrinth.ServerSide"), server);
            }
        }

        var cats = d.GetProperty("categories").EnumerateArray().Select(x => x.GetString() ?? "").Where(x => !LoaderNames.ContainsKey(x)).ToList();
        if (cats.Count > 0) Chips(Box(T("Modrinth.Categories")), cats.Select(x => Cap(x.Replace('-', ' '))));

        var lk = Box(T("Modrinth.Links"));
        void Link(string label, string url)
        {
            var b = new Button("lk" + ++_seq) { Text = label, Icon = DiscoverIcons.LINK, Variant = "subtle", Tooltip = url, Anchor = "top,left,right" };
            b.SetStyle("justifyContent", "flex-start");
            b.SetStyle("fontSize", "12px");
            b.SetStyle("minHeight", "30px");
            b.SetStyle("height", "30px");
            b.SetStyle("margin", "0 -8px");
            b.SetStyle("padding", "0 8px");
            b.SetStyle("borderRadius", "12px");
            b.SetStyle("color", "#ccc");
            b.SetStyle("gap", "9px");
            b.IconSize = 13;
            b.Click += (_, _) => LinkRequested?.Invoke(url);
            lk.Controls.Add(b);
        }
        Link(T("Modrinth.OpenOnModrinth"), _pvUrl);
        var names = new Dictionary<string, string> { ["source"] = "Modrinth.LinkSource", ["issues"] = "Modrinth.LinkIssues", ["wiki"] = "Modrinth.LinkWiki", ["discord"] = "Modrinth.LinkDiscord", ["donate"] = "Modrinth.LinkDonate" };
        foreach (var x in d.GetProperty("links").EnumerateArray())
            Link(names.TryGetValue(S(x, "key"), out var key) ? T(key) : S(x, "key"), S(x, "url"));

        if (team.Count > 0)
        {
            var tm = Box(T("Modrinth.Creators"));
            foreach (var m in team)
            {
                var row = new StackPanel("tm" + ++_seq) { Orientation = "horizontal", Spacing = 10, Align = "center" };
                row.SetStyle("padding", "4px 0");
                tm.Controls.Add(row);
                var p = new PictureBox("ta" + ++_seq) { Image = m.Avatar.Length > 0 ? m.Avatar : null, SizeMode = "cover", Width = 30, Height = 30 };
                p.SetStyle("borderRadius", "50%");
                p.SetStyle("overflow", "hidden");
                p.SetStyle("background", "rgba(255,255,255,.06)");
                row.Controls.Add(p);
                var col = new StackPanel("tc" + ++_seq) { Spacing = 0 };
                row.Controls.Add(col);
                col.Controls.Add(new Label("tn" + ++_seq) { Text = m.Name, FontSize = 12, FontBold = true });
                col.Controls.Add(new Label("tr" + ++_seq) { Text = m.Role, FontSize = 10, ForeColor = "#8a8a92" });
            }
        }
    }

    // ------------------------------------------------------------------ formatting (the old page's fmt* helpers)

    private static string LdName(string l) => LoaderNames.TryGetValue(l, out var n) ? n : l;

    private string Meta(string author, long dl, long? fol, string? upd)
    {
        var parts = new List<string>();
        if (author.Length > 0) parts.Add(author.Replace("*", ""));
        parts.Add("**" + FmtN(dl) + "** " + T("Modrinth.Downloads"));
        if (fol != null) parts.Add("**" + FmtN(fol.Value) + "** " + T("Modrinth.Followers"));
        if (!string.IsNullOrEmpty(upd)) parts.Add(T("Modrinth.UpdatedAt") + " " + FmtAgo(upd));
        return string.Join("    ", parts);
    }

    internal static string FmtN(long n)
    {
        bool tr = Culture.Name.StartsWith("tr");
        (double v, string s) = n >= 1_000_000_000 ? (n / 1e9, tr ? " Mr" : "B") : n >= 1_000_000 ? (n / 1e6, tr ? " Mn" : "M") : n >= 1000 ? (n / 1e3, tr ? " B" : "K") : (n, "");
        return s.Length == 0 ? n.ToString(Culture) : v.ToString("0.#", Culture) + s;
    }

    private static string FmtD(string s) =>
        DateTime.TryParse(s, CultureInfo.InvariantCulture, DateTimeStyles.RoundtripKind, out var d) ? d.ToLocalTime().ToString(Culture.Name.StartsWith("tr") ? "d MMM yyyy" : "MMM d, yyyy", Culture) : "-";

    private static string FmtAgo(string s)
    {
        if (!DateTime.TryParse(s, CultureInfo.InvariantCulture, DateTimeStyles.RoundtripKind, out var d)) return "";
        var span = DateTime.UtcNow - d.ToUniversalTime();
        bool tr = Culture.Name.StartsWith("tr");
        (int n, string en, string trw) = span.TotalDays >= 365 ? ((int)(span.TotalDays / 365), "year", "yıl")
            : span.TotalDays >= 30 ? ((int)(span.TotalDays / 30), "month", "ay")
            : span.TotalDays >= 7 ? ((int)(span.TotalDays / 7), "week", "hafta")
            : span.TotalDays >= 1 ? ((int)span.TotalDays, "day", "gün")
            : span.TotalHours >= 1 ? ((int)span.TotalHours, "hour", "saat")
            : (Math.Max(1, (int)span.TotalMinutes), "minute", "dakika");
        return tr ? $"{n} {trw} önce" : $"{n} {en}{(n == 1 ? "" : "s")} ago";
    }

    private static string FmtSize(long b) => b < 1024 ? b + " B" : b < 1048576 ? (b / 1024.0).ToString("0.0", Culture) + " KB" : (b / 1048576.0).ToString("0.0", Culture) + " MB";

    private static bool IsRel(string v) => System.Text.RegularExpressions.Regex.IsMatch(v, @"^\d+\.\d+(\.\d+)?$");

    private static int CmpV(string a, string b)
    {
        var x = a.Split('.'); var y = b.Split('.');
        for (int i = 0; i < 3; i++)
        {
            int d = (i < x.Length && int.TryParse(x[i], out var p) ? p : 0) - (i < y.Length && int.TryParse(y[i], out var q) ? q : 0);
            if (d != 0) return d;
        }
        return 0;
    }

    private static string GamesShort(string[] list)
    {
        var r = list.Where(IsRel).OrderBy(v => v, Comparer<string>.Create(CmpV)).ToList();
        if (r.Count == 0) return string.Join(", ", list.Take(3));
        return r.Count <= 3 ? string.Join(", ", r) : r[0] + " – " + r[^1];
    }

    private static List<string> Majors(List<string> list)
    {
        var m = new List<string>();
        foreach (var v in list.Where(IsRel).OrderByDescending(v => v, Comparer<string>.Create(CmpV)))
        {
            string k = string.Join(".", v.Split('.').Take(2));
            if (!m.Contains(k)) m.Add(k);
        }
        return m.Select(k => { var all = list.Where(v => v == k || v.StartsWith(k + ".")).ToList(); return all.Count > 1 ? k + ".x" : all[0]; }).ToList();
    }
}

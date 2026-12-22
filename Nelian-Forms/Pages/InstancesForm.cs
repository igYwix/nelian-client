using System.Text.Json;
using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// The Instances page, made with Nelian.Forms (port of the old HTML ModrinthMainIndex). Only the UI: everything it
/// does is sent to ModrinthMainBackend as the same { action, ... } messages the HTML page sent, and the backend calls
/// the public methods below (the old page's window.mr API).
/// </summary>
public partial class InstancesForm
{
    private static readonly string[] Tabs = { "mods", "resourcepacks", "shaderpacks" };
    private static readonly (string Id, string Label)[] LoaderList = { ("vanilla", "Vanilla"), ("fabric", "Fabric"), ("forge", "Forge"), ("neoforge", "NeoForge") };

    private sealed class Content
    {
        public string Tab = "mods";
        public bool Loaded, Loading;
        public Dictionary<string, List<ContentItem>> Data = new();
        public Dictionary<string, Dictionary<string, string>> Icons = new();
    }

    private List<InstanceItem> _list = new();
    private string _listKey = "";
    private string? _sel;
    private string _q = "";
    private bool _busy, _game;
    private int _seq;
    private readonly Dictionary<string, (string State, string Text)> _state = new();
    private readonly Dictionary<string, int> _stateTok = new();
    private readonly Dictionary<string, Content> _content = new();
    private readonly List<InstanceRow> _rows = new();
    private readonly List<ContentRow> _items = new();

    /// <summary>A message for the backend: { action, ...data } (the HTML page's send()).</summary>
    public event Action<JsonElement>? Send;

    private void Post(string action, object? data = null)
    {
        var d = new Dictionary<string, object?> { ["action"] = action };
        if (data != null)
            foreach (var p in data.GetType().GetProperties()) d[p.Name] = p.GetValue(data);
        Send?.Invoke(JsonSerializer.SerializeToElement(d));
    }

    private void OnLoad() => Post("get_state");

    private InstanceItem? Cur => _list.FirstOrDefault(x => x.Name == _sel);
    private Content St(string n) => _content.TryGetValue(n, out var c) ? c : _content[n] = new Content();

    /// <summary>An instance's picture, or its loader-coloured cube on a tinted square.</summary>
    internal static void ShowIcon(PictureBox pic, InstanceItem x, double pad)
    {
        pic.Image = x.HasIcon ? x.Icon : InstanceIcons.Cube(x.Color);
        pic.BackColor = x.HasIcon ? null : x.Color + "29";       // 16 %
        pic.SetStyle("padding", x.HasIcon ? null : pad + "px");
    }

    // ------------------------------------------------------------------ the backend's API (old window.mr)

    public void SetInstances(IReadOnlyList<InstanceItem> list)
    {
        // Sent on every visit. The same instances stay on screen; only the files of the selected one are looked at
        // again (a mod may have been added in Explorer), and drawn again only if they changed (SetContent).
        string key = Application.Language + "|" + string.Join("|", list);
        foreach (var n in _content.Keys.Where(n => n != _sel).ToList()) _content.Remove(n);
        if (key == _listKey && Cur is { } same)
        {
            if (_content.TryGetValue(same.Name, out var c) && !c.Loading)
            {
                c.Loading = true;
                Post("get_content", new { name = same.Name });
            }
            return;
        }
        _listKey = key;
        _content.Clear();
        _list = list.ToList();
        if (Cur == null) _sel = _list.Count > 0 ? _list[0].Name : null;
        Render();
    }

    public void SetCard(string name, string state, string text)
    {
        _state[name] = (state, text);
        int tok = _stateTok[name] = _stateTok.GetValueOrDefault(name) + 1;
        if (state == "done")
            _ = ClearLater(name, tok);
        Paint(name);
    }

    private async Task ClearLater(string name, int tok)
    {
        await Task.Delay(3500);
        if (_stateTok.GetValueOrDefault(name) != tok) return;
        _state.Remove(name);
        Paint(name);
    }

    public void SetBusy(bool on)
    {
        _busy = on;
        foreach (var c in new Control[] { btnFolder, btnMore, btnDiscover, btnAdd })
        {
            c.Enabled = !on;
            c.SetStyle("opacity", on ? ".45" : null);
        }
        foreach (var r in _items) r.SetLocked(on);
        PaintPlay();
    }

    public void SetGame(bool on) { _game = on; PaintPlay(); }

    public void SetContent(string name, Dictionary<string, List<ContentItem>> data)
    {
        if (!_content.TryGetValue(name, out var s) || !s.Loading) return;
        s.Loading = false;
        if (s.Loaded && Files(s.Data) == Files(data)) return;
        s.Loaded = true;
        s.Data = data;
        if (name == _sel) RenderContent();
    }

    private static string Files(Dictionary<string, List<ContentItem>> data) =>
        string.Join("|", data.OrderBy(d => d.Key, StringComparer.Ordinal).Select(d => d.Key + ":" + string.Join("/", d.Value.Select(i => i.File + (i.On ? "+" : "-")))));

    public void ContentFailed(string name, string message)
    {
        if (_content.TryGetValue(name, out var s)) s.Loading = false;
        if (name == _sel) ShowContentMessage(message);
        Toast(message);
    }

    public void SetIcons(string name, string tab, Dictionary<string, string> map)
    {
        if (!_content.TryGetValue(name, out var s)) return;
        s.Icons[tab] = map;
        if (name != _sel || s.Tab != tab) return;
        foreach (var r in _items)
            if (map.TryGetValue(r.Item.File, out var u)) r.SetIcon(u);
    }

    public void ContentToggled(string name, string tab, string file, string newFile, bool ok)
    {
        if (!_content.TryGetValue(name, out var s)) return;
        var it = s.Data.GetValueOrDefault(tab)?.FirstOrDefault(x => x.File == file);
        if (it == null) return;
        if (ok)
        {
            if (s.Icons.TryGetValue(tab, out var ic) && ic.Remove(file, out var u)) ic[newFile] = u;
            it.File = newFile;
        }
        else it.On = !it.On;
        if (name != _sel || s.Tab != tab) return;
        _items.FirstOrDefault(r => r.Item == it)?.Paint();
        UpdateCount();
    }

    public void Progress(string status, int value, int max, string detail)
    {
        pg.Visible = true;
        int p = max > 0 ? (int)Math.Round(value * 100.0 / max) : 0;
        lblPs.Text = status;
        lblPp.Text = p + "%";
        lblPd.Text = detail;
        bar.Value = p;
    }

    public void HideProgress() => pg.Visible = false;

    public void Toast(string message, bool ok = false) => Toasted?.Invoke(message, ok);

    /// <summary>The page has no toast of its own: the backend shows it in the shell.</summary>
    public event Action<string, bool>? Toasted;

    /// <summary>After a rename the selection follows the new name.</summary>
    public void Renamed(string oldName, string newName) { if (_sel == oldName) _sel = newName; }

    // ------------------------------------------------------------------ left: the list

    private void Render()
    {
        RenderList();
        RenderDetail();
    }

    private void RenderList()
    {
        lstInst.Controls.Clear();
        _rows.Clear();
        foreach (var x in _list)
        {
            var row = new InstanceRow("ir" + ++_seq);
            row.Show(x, x.Name == _sel, RunState(x.Name));
            row.Selected += r => Select(r.Item.Name);
            lstInst.Controls.Add(row);
            _rows.Add(row);
        }
    }

    private string? RunState(string n) => _state.TryGetValue(n, out var s) && s.State is "busy" or "run" ? s.State : null;

    private void Select(string n)
    {
        if (n == _sel) return;
        _sel = n;
        _q = "";
        foreach (var r in _rows) r.SetSelected(r.Item.Name == n);
        RenderDetail();
    }

    // ------------------------------------------------------------------ right: the selected instance

    private void RenderDetail()
    {
        var x = Cur;
        bool any = x != null;
        emptyPanel.Visible = !any;
        foreach (var c in new Control[] { btnIcon, lblName, chips, lblStatus, btnFolder, btnMore, btnPlay, tabs, txtSearch, picSearch, line, lblCount, lstContent, lblContentEmpty })
            c.Visible = any;
        if (x == null) return;

        var s = St(x.Name);
        btnIcon.Icon = x.HasIcon ? x.Icon : InstanceIcons.Cube(x.Color);
        btnIcon.IconSize = x.HasIcon ? 66 : 30;
        btnIcon.BackColor = x.HasIcon ? "transparent" : x.Color + "29";
        btnIcon.SetStyle("borderColor", x.HasIcon ? "transparent" : x.Color + "38");
        btnIcon.Tooltip = Application.Translate(x.HasIcon ? "@Modrinth.ChangeIcon" : "@Modrinth.SetIcon");
        lblName.Text = x.Name;
        string loader = string.Join(" ", new[] { x.Label, x.Lv }.Where(v => !string.IsNullOrEmpty(v)));
        lblLoader.Text = loader.Length > 0 ? loader : x.Sub;
        chipDot.BackColor = x.Color;
        lblMc.Visible = !string.IsNullOrEmpty(x.Mc);
        lblMc.Text = "Minecraft " + x.Mc;
        txtSearch.Text = _q;
        PaintTabs();
        Paint(x.Name);
        if (!s.Loaded && !s.Loading)
        {
            s.Loading = true;
            Post("get_content", new { name = x.Name });
        }
        RenderContent();
    }

    private void PaintTabs()
    {
        var x = Cur;
        if (x == null) return;
        var s = St(x.Name);
        var tabButtons = new[] { tab0, tab1, tab2 };
        string[] keys = { "@Modrinth.TabMods", "@Modrinth.TabResourcepacks", "@Modrinth.TabShaders" };
        for (int i = 0; i < 3; i++)
        {
            bool on = Tabs[i] == s.Tab;
            int n = s.Loaded && s.Data.TryGetValue(Tabs[i], out var d) ? d.Count : 0;
            tabButtons[i].Text = Application.Translate(keys[i]);
            tabButtons[i].Badge = n > 0 ? n.ToString() : "";
            tabButtons[i].ForeColor = on ? "#fff" : null;
            tabButtons[i].SetStyle("boxShadow", on ? "inset 0 -2px 0 var(--pl,#a59af0)" : null);
        }
    }

    private void OnTab(UiEventArgs e)
    {
        var x = Cur;
        if (x == null) return;
        int i = e.Sender == tab1 ? 1 : e.Sender == tab2 ? 2 : 0;
        var s = St(x.Name);
        if (s.Tab == Tabs[i]) return;
        s.Tab = Tabs[i];
        // a search typed on another tab would hide everything here ("Resource Packs 1" + "No matches")
        _q = "";
        txtSearch.Text = "";
        PaintTabs();
        RenderContent();
    }

    private void ShowContentMessage(string text)
    {
        lstContent.Controls.Clear();
        _items.Clear();
        lblCount.Text = "";
        lblContentEmpty.Text = text;
        lblContentEmpty.Visible = true;
    }

    private void RenderContent()
    {
        var x = Cur;
        if (x == null) return;
        var s = St(x.Name);
        if (!s.Loaded) { ShowContentMessage(Application.Translate("@Modrinth.LoadingContent")); return; }
        PaintTabs();
        var all = s.Data.GetValueOrDefault(s.Tab) ?? new List<ContentItem>();
        if (all.Count == 0) { ShowContentMessage(Application.Translate("@Modrinth.NoContentFiles")); return; }

        lblContentEmpty.Visible = false;
        lstContent.Controls.Clear();
        _items.Clear();
        var icons = s.Icons.GetValueOrDefault(s.Tab);
        foreach (var it in all)
        {
            var row = new ContentRow("ci" + ++_seq);
            row.Show(it, icons?.GetValueOrDefault(it.File));
            row.Toggled += OnItemToggled;
            if (_busy) row.SetLocked(true);
            lstContent.Controls.Add(row);
            _items.Add(row);
        }
        Filter();
    }

    // Search hides rows instead of rebuilding the list.
    private void Filter()
    {
        string q = _q.Trim();
        int shown = 0;
        foreach (var r in _items)
        {
            bool v = q.Length == 0 || r.Item.Name.Contains(q, StringComparison.OrdinalIgnoreCase);
            r.Visible = v;
            if (v) shown++;
        }
        UpdateCount();
        lblContentEmpty.Visible = _items.Count > 0 && shown == 0;
        if (lblContentEmpty.Visible) lblContentEmpty.Text = Application.Translate("@Modrinth.NoMatches");
    }

    private void UpdateCount()
    {
        if (_items.Count == 0) return;
        int on = _items.Count(r => r.Item.On);
        lblCount.Text = Application.Translate("@Modrinth.EnabledCount").Replace("{0}", on.ToString()).Replace("{1}", _items.Count.ToString());
    }

    private void OnSearch(UiEventArgs e)
    {
        _q = txtSearch.Text;
        Filter();
    }

    private void OnItemToggled(ContentRow row, bool on)
    {
        var x = Cur;
        if (x == null) return;
        row.Item.On = on;
        row.Paint();
        UpdateCount();
        Post("toggle_content", new { name = x.Name, tab = St(x.Name).Tab, file = row.Item.File, enable = on });
    }

    // ------------------------------------------------------------------ run state

    private void Paint(string n)
    {
        string? rs = RunState(n);
        _rows.FirstOrDefault(r => r.Item.Name == n)?.SetState(rs);
        if (n != _sel) return;
        var st = _state.TryGetValue(n, out var v) ? v : default;
        lblStatus.Text = st.Text ?? "";
        lblStatus.ForeColor = st.State switch { "busy" => "#ffc800", "run" or "done" => "#3ccf7a", "crash" => "#ef6b6b", _ => null };
        PaintPlay();
    }

    private void PaintPlay()
    {
        bool wait = _sel != null && RunState(_sel) != null;
        btnPlay.Enabled = !_busy && !_game && !wait;
        btnPlay.Text = wait ? "•••" : Application.Translate("@Modrinth.Play");
    }

    private bool Running(string n) => RunState(n) != null;

    // ------------------------------------------------------------------ actions

    private void OnDiscover(UiEventArgs e) => Post("discover");
    private void OnPlay(UiEventArgs e) { if (!_busy && _sel != null) Post("play", new { name = _sel }); }
    private void OnFolder(UiEventArgs e) { flyMore.Hide(); if (_sel != null) Post("folder", new { name = _sel }); }
    private void OnIconClick(UiEventArgs e) { flyMore.Hide(); if (!_busy && _sel != null) Post("icon", new { name = _sel }); }
    private void OnIconRemove(UiEventArgs e) { flyMore.Hide(); if (_sel != null) Post("icon_remove", new { name = _sel }); }
    private void OnExport(UiEventArgs e) { flyMore.Hide(); if (_sel != null && !Running(_sel)) Post("export", new { name = _sel }); }
    private void OnRename(UiEventArgs e) { flyMore.Hide(); if (_sel != null && !Running(_sel)) Post("ask_rename", new { name = _sel }); }
    private void OnDelete(UiEventArgs e) { flyMore.Hide(); if (_sel != null && !Running(_sel)) Post("ask_delete", new { name = _sel }); }
    private void OnImport(UiEventArgs e) { flyAdd.Hide(); if (!_busy) Post("import"); }

    private void OnMore(UiEventArgs e)
    {
        var x = Cur;
        if (x == null || _busy) return;
        bool run = Running(x.Name);
        mnRename.Enabled = mnExport.Enabled = mnDelete.Enabled = !run;
        mnIcon.Text = Application.Translate(x.HasIcon ? "@Modrinth.ChangeIcon" : "@Modrinth.SetIcon");
        mnIconRemove.Visible = x.HasIcon;
        // without "Remove Icon" the items below move up
        int y = x.HasIcon ? 112 : 76;
        mnFolder.Y = y;
        mnExport.Y = y + 36;
        mnSep.Y = y + 76;
        mnDelete.Y = y + 81;
        flyMore.Height = y + 121;
        flyMore.ShowAt(btnMore, "bottom");
    }

    // ------------------------------------------------------------------ create dialog

    private string _loader = "fabric", _mc = "";
    private readonly Dictionary<string, List<string>> _gv = new();
    private readonly Dictionary<string, List<(string V, bool Stable)>> _lvs = new();

    private void OnCreateOpen(UiEventArgs e)
    {
        flyAdd.Hide();
        if (_busy) return;
        txtCrName.Text = "";
        dim.Visible = true;
        RenderSeg();
        LoadGame();
        flyCreate.ShowAt(null, "center");
        txtCrName.Focus();
    }

    private void OnCreateCancel(UiEventArgs e) => flyCreate.Hide();
    private void OnCreateClosed(UiEventArgs e) => dim.Visible = false;

    private void RenderSeg()
    {
        var segs = new[] { seg0, seg1, seg2, seg3 };
        for (int i = 0; i < 4; i++)
        {
            bool on = LoaderList[i].Id == _loader;
            segs[i].ForeColor = on ? "#fff" : null;
            segs[i].BackColor = on ? "rgba(255,255,255,.1)" : null;
            segs[i].SetStyle("boxShadow", on ? "inset 0 0 0 1px rgba(255,255,255,.08)" : null);
        }
        bool vanilla = _loader == "vanilla";
        lblCrLv.Visible = cbLv.Visible = !vanilla;
    }

    private void OnLoaderSeg(UiEventArgs e)
    {
        int i = e.Sender == seg1 ? 1 : e.Sender == seg2 ? 2 : e.Sender == seg3 ? 3 : 0;
        if (LoaderList[i].Id == _loader) return;
        _loader = LoaderList[i].Id;
        RenderSeg();
        LoadGame();
    }

    private static void Placeholder(ComboBox cb, string key)
    {
        cb.Items.Reset(Array.Empty<string>());
        cb.Placeholder = Application.Translate(key);
        cb.Enabled = false;
    }

    private void LoadGame()
    {
        if (_gv.ContainsKey(_loader)) { FillGame(); return; }
        Placeholder(cbMc, "@Modrinth.LoadingContent");
        Placeholder(cbLv, "@Modrinth.LoadingContent");
        Check();
        Post("game_versions", new { loader = _loader });
    }

    public void SetGameVersions(string loader, List<string> list)
    {
        _gv[loader] = list;
        if (loader == _loader) FillGame();
    }

    private void FillGame()
    {
        var arr = _gv[_loader];
        if (arr.Count == 0)
        {
            _mc = "";
            Placeholder(cbMc, "@Modrinth.NoVersions");
            Placeholder(cbLv, "@Modrinth.NoVersions");
            AutoName();
            Check();
            return;
        }
        string keep = arr.Contains(_mc) ? _mc : arr[0];
        cbMc.Items.Reset(arr);
        cbMc.Enabled = true;
        cbMc.SelectedItem = keep;
        _mc = keep;
        LoadLoader();
    }

    private void OnMcChanged(UiEventArgs e)
    {
        if (cbMc.SelectedItem is { } v && v != _mc) { _mc = v; LoadLoader(); }
    }

    private void OnLvChanged(UiEventArgs e) => Check();

    private void LoadLoader()
    {
        AutoName();
        if (_loader == "vanilla") { Check(); return; }
        if (_lvs.ContainsKey(_loader + "|" + _mc)) { FillLoader(); return; }
        Placeholder(cbLv, "@Modrinth.LoadingContent");
        Check();
        Post("loader_versions", new { loader = _loader, mc = _mc });
    }

    public void SetLoaderVersions(string loader, string mc, List<(string V, bool Stable)> list)
    {
        _lvs[loader + "|" + mc] = list;
        if (loader == _loader && mc == _mc) FillLoader();
    }

    private void FillLoader()
    {
        var arr = _lvs.GetValueOrDefault(_loader + "|" + _mc) ?? new();
        if (arr.Count == 0) { Placeholder(cbLv, "@Modrinth.NoVersions"); Check(); return; }
        var def = arr.FirstOrDefault(x => x.Stable);
        if (def.V == null) def = arr[0];
        cbLv.Items.Reset(arr.Select(x => x.V + (x.Stable ? "" : " (beta)")));
        cbLv.Enabled = true;
        cbLv.SelectedIndex = arr.IndexOf(def);
        Check();
    }

    private string LoaderVersion()
    {
        var arr = _lvs.GetValueOrDefault(_loader + "|" + _mc);
        int i = cbLv.SelectedIndex;
        return arr != null && i >= 0 && i < arr.Count ? arr[i].V : "";
    }

    public void VersionsFailed(string message)
    {
        Toast(message);
        if (!cbMc.Enabled) Placeholder(cbMc, "@Modrinth.NoVersions");
        if (!cbLv.Enabled) Placeholder(cbLv, "@Modrinth.NoVersions");
        Check();
    }

    private void AutoName()
    {
        string label = LoaderList.First(l => l.Id == _loader).Label;
        string b = _mc.Length > 0 ? label + " " + _mc : label, nm = b;
        var taken = new HashSet<string>(_list.Select(x => x.Name), StringComparer.OrdinalIgnoreCase);
        for (int i = 2; taken.Contains(nm); i++) nm = $"{b} ({i})";
        txtCrName.Placeholder = nm;
    }

    private void Check() =>
        btnCrCreate.Enabled = _mc.Length > 0 && cbMc.Enabled && (_loader == "vanilla" || (cbLv.Enabled && LoaderVersion().Length > 0));

    private void OnCreateOk(UiEventArgs e)
    {
        if (!btnCrCreate.Enabled) return;
        string name = txtCrName.Text.Trim();
        if (name.Length == 0) name = txtCrName.Placeholder;
        _sel = name;
        Post("create", new { name, loader = _loader, mc = _mc, lv = _loader == "vanilla" ? "" : LoaderVersion() });
    }

    public void Created(string name, string message)
    {
        flyCreate.Hide();
        Toast(string.IsNullOrEmpty(message) ? name : message, true);
    }
}

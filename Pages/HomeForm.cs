using System.Text.Json;
using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// The Home page, made with Nelian.Forms (port of the old HTML MainIndex): Quick Join, What's new, the player card
/// with the 3D character (the old canvas renderer in an HtmlView, HomeSkin) and the command bar (version type,
/// version, memory, server, Launch/Kill). MainBackend keeps all the logic; it calls the public methods below and
/// gets the old page's { action, ... } messages from <see cref="Send"/>.
/// </summary>
public partial class HomeForm
{
    private bool _busy, _ingame, _versionsLoaded;
    private int _seq;
    private string _newsTab = "client";
    private string _versionType = "Nelian", _selected = "", _nelianVersion = "1.8.9";
    private List<string> _versions = new();
    private JsonElement? _info;
    private (int Max, List<QuickItem> Items) _quick = (5, new());
    private readonly List<QuickRow> _rows = new();

    /// <summary>A message for the backend: { action, ...data } (the HTML page's send()).</summary>
    public event Action<JsonElement>? Send;
    public event Action<string>? Toasted;

    private void Post(string action, object? data = null)
    {
        var d = new Dictionary<string, object?> { ["action"] = action };
        if (data != null)
            foreach (var p in data.GetType().GetProperties()) d[p.Name] = p.GetValue(data);
        Send?.Invoke(JsonSerializer.SerializeToElement(d));
    }

    private static string T(string key) => Application.Translate("@" + key);
    private static string T(string key, string fallback) { string v = T(key); return v == key ? fallback : v; }

    private void OnLoad()
    {
        htmSkin.Html = HomeSkin.Html;
        _newsTab = NewsTabStore;
        PaintSeg();
        Post("get_state");
    }

    // ------------------------------------------------------------------ state from the backend

    public void SetState(JsonElement s)
    {
        string S(string n) => s.TryGetProperty(n, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() ?? "" : "";
        lblMem.Text = s.TryGetProperty("memory", out var m) && m.TryGetInt32(out int mb) ? mb + " MB" : "-";
        lblSrv.Text = S("server") is { Length: > 0 } srv ? srv : T("Main.Default", "Default");
        lblPcName.Text = S("username") is { Length: > 0 } u ? u : T("Main.Guest", "Guest");
        bool microsoft = S("accountType") == "microsoft";
        lblPcType.Text = microsoft ? T("AccountManager.MicrosoftAccount") : T("AccountManager.OfflineAccount");
        _hasSkin = microsoft;
        ShowPlayerCard();
    }

    private JsonElement? _walker;
    private string _quickKey = "", _newsKey = "";

    public void SetWalker(JsonElement? data)
    {
        _walker = data;
        htmSkin.PostMessage(data);
    }

    // the frame reloads when the form is re-rendered (language change): send the skin again
    private void OnSkinLoaded(UiEventArgs e) { if (_walker != null) htmSkin.PostMessage(_walker); }

    public void SetPlayerCard(bool on)
    {
        _card3d = on;
        ShowPlayerCard();
    }

    private bool _card3d = true, _hasSkin = true;

    /// <summary>Off with the "3D Character" setting, and for offline accounts: they have no skin, the card would be an empty panel.</summary>
    private void ShowPlayerCard() => cardPlayer.Visible = _card3d && _hasSkin;

    /// <summary>The version fields of the settings (the rest is the Settings page's).</summary>
    public void SetSettings(string versionType, string selectedVersion, string nelianVersion)
    {
        _versionType = versionType == "Vanilla" ? "Vanilla" : "Nelian";
        _selected = selectedVersion;
        _nelianVersion = nelianVersion == "1.21" ? "1.21" : "1.8.9";
        cbType.SelectedIndex = _versionType == "Vanilla" ? 1 : 0;
        RenderVersions();
    }

    public void SetVersions(List<string> list)
    {
        _versions = list;
        _versionsLoaded = true;
        RenderVersions();
    }

    // Nelian: the client version (1.21.11 / 1.8.9); Vanilla: the release list (the saved one first if missing).
    private void RenderVersions()
    {
        if (_versionType == "Vanilla")
        {
            var l = _versions.ToList();
            if (_selected.Length > 0 && !l.Contains(_selected)) l.Insert(0, _selected);
            cbVersion.Items.Reset(l);
            cbVersion.SelectedIndex = _selected.Length > 0 ? l.IndexOf(_selected) : (l.Count > 0 ? 0 : -1);
            cbVersion.Placeholder = _versionsLoaded ? "" : "…";
        }
        else
        {
            cbVersion.Items.Reset(new[] { "1.21.11", "1.8.9" });
            cbVersion.SelectedIndex = _nelianVersion == "1.21" ? 0 : 1;
        }
        if (_info is { } i) RenderNews(i);
    }

    private void OnTypeChanged(UiEventArgs e)
    {
        string t = cbType.SelectedIndex == 1 ? "Vanilla" : "Nelian";
        if (t == _versionType) return;
        _versionType = t;
        if (t == "Vanilla" && _selected.Length == 0 && _versions.Count > 0) _selected = _versions[0];
        RenderVersions();
        SaveVersion();
    }

    private void OnVersionChanged(UiEventArgs e)
    {
        if (cbVersion.SelectedItem is not { } v) return;
        if (_versionType == "Vanilla") _selected = v;
        else _nelianVersion = v == "1.21.11" ? "1.21" : "1.8.9";
        if (_info is { } i) RenderNews(i);
        SaveVersion();
    }

    // Every change is saved at once (only these fields; SaveSettings keeps the others).
    private void SaveVersion() =>
        Post("save_settings", new { versionType = _versionType, selectedVersion = _selected, nelianVersion = _nelianVersion });

    // ------------------------------------------------------------------ Quick Join

    public void SetQuick(JsonElement d)
    {
        string key = Application.Language + d.GetRawText();
        if (key == _quickKey) return;   // sent on every visit and ping
        _quickKey = key;
        int max = d.TryGetProperty("max", out var m) && m.TryGetInt32(out int mx) ? mx : 5;
        var items = new List<QuickItem>();
        if (d.TryGetProperty("items", out var arr) && arr.ValueKind == JsonValueKind.Array)
            foreach (var x in arr.EnumerateArray())
            {
                string? Str(string n) => x.TryGetProperty(n, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() : null;
                int Int(string n) => x.TryGetProperty(n, out var v) && v.TryGetInt32(out int i) ? i : 0;
                bool? online = x.TryGetProperty("online", out var o) ? (o.ValueKind == JsonValueKind.True ? true : o.ValueKind == JsonValueKind.False ? false : null) : null;
                items.Add(new QuickItem(Str("ip") ?? "", Str("icon"), online, Int("players"), Int("maxPlayers"), Str("motd")));
            }
        bool same = _quick.Items.Select(i => i.Ip).SequenceEqual(items.Select(i => i.Ip));
        _quick = (max, items);
        // the usual case is a new ping answer: the rows stay and only their text changes
        if (same && _rows.Count == items.Count)
            for (int i = 0; i < items.Count; i++) _rows[i].Show(items[i], QuickText(items[i]), _busy || _ingame);
        else RenderQuick();
    }

    private void RenderQuick()
    {
        stQuick.Controls.Clear();
        _rows.Clear();
        foreach (var it in _quick.Items)
        {
            var r = new QuickRow("qr" + ++_seq);
            r.Show(it, QuickText(it), _busy || _ingame);
            r.Join += x => Join(x.Item.Ip);
            r.Remove += x => Post("qj_remove", new { ip = x.Item.Ip });
            stQuick.Controls.Add(r);
            _rows.Add(r);
        }
        lblQuickEmpty.Visible = _quick.Items.Count == 0;
        btnQjAdd.Visible = _quick.Items.Count < _quick.Max;
    }

    private static string QuickText(QuickItem it)
    {
        if (it.Online == null) return T("Main.QuickJoinPinging", "Checking...");
        if (it.Online == false) return T("Main.QuickJoinOffline", "Offline");
        string f = T("Main.QuickJoinPlayers", "{0}/{1} online");
        if (it.MaxPlayers <= 0) f = f.Replace("/{1}", "");
        return f.Replace("{0}", it.Players.ToString()).Replace("{1}", it.MaxPlayers.ToString());
    }

    private void Join(string ip)
    {
        if (_busy || _ingame) return;
        Post("qj_join", new { ip });
    }

    private void OnQjSubmit(UiEventArgs e)
    {
        string v = txtQj.Text.Trim();
        if (v.Length == 0) return;
        Post("qj_add", new { ip = v });
        txtQj.Text = "";
        flyQj.Hide();
    }

    // ------------------------------------------------------------------ What's new

    // Client / Launcher, remembered between runs (the old page kept it in localStorage "newsTab").
    private static string NewsTabStore
    {
        get { try { return File.ReadAllText(NewsTabFile).Trim() == "launcher" ? "launcher" : "client"; } catch { return "client"; } }
        set { try { File.WriteAllText(NewsTabFile, value); } catch { } }
    }
    private static string NewsTabFile => Path.Combine(Nelian.Platform.Os.NelianData, "newstab.txt");

    public void SetInfo(JsonElement d)
    {
        _info = d;
        RenderNews(d);
    }

    private void PaintSeg()
    {
        foreach (var (b, k) in new[] { (segClient, "client"), (segLauncher, "launcher") })
        {
            bool on = k == _newsTab;
            b.ForeColor = on ? "#fff" : null;
            b.BackColor = on ? "rgba(255,255,255,.12)" : null;
        }
    }

    private void OnNewsTab(UiEventArgs e)
    {
        string k = e.Sender == segLauncher ? "launcher" : "client";
        if (k == _newsTab) return;
        _newsTab = k;
        NewsTabStore = k;
        PaintSeg();
        if (_info is { } i) RenderNews(i);
    }

    /// <summary>A list dot left of the text (the wrapped lines stay beside it), 4 px at 2 px.</summary>
    internal const string Bullet = "radial-gradient(circle at center, rgba(255,255,255,.45) 1.8px, transparent 2.3px) 1px calc(.775em - 3px) / 6px 6px no-repeat";

    // The newest entry of the chosen channel: at most 3 points.
    private void RenderNews(JsonElement d)
    {
        bool v121 = _versionType == "Nelian" && _nelianVersion == "1.21";
        string key = Application.Language + _newsTab + v121 + d.GetRawText().GetHashCode();
        if (key == _newsKey) return;
        _newsKey = key;
        JsonElement list = default;
        if (_newsTab == "launcher") d.TryGetProperty("entries", out list);
        else if (d.TryGetProperty("client", out var c)) c.TryGetProperty(v121 ? "v121" : "v189", out list);
        cardNews.Visible = true;
        lnkAll.Visible = _newsTab == "launcher";
        stNews.Controls.Clear();
        JsonElement? e = list.ValueKind == JsonValueKind.Array && list.GetArrayLength() > 0 ? list[0] : null;
        if (e is not { } en)
        {
            lblNewsVer.Text = "";
            stNews.Controls.Add(new Label("nw" + ++_seq) { Text = T("Main.NoChangelog", "No release notes yet."), FontSize = 12, ForeColor = "var(--mut,#9f9fa6)" });
            return;
        }
        string Str(JsonElement x, string n) => x.TryGetProperty(n, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() ?? "" : "";
        lblNewsVer.Text = (_newsTab == "client" ? (v121 ? "Nelian 1.21.11" : "Nelian 1.8.9") + " · " : "") + "v" + Str(en, "version") + (Str(en, "date") is { Length: > 0 } dt ? " · " + dt : "");
        int n = 0;
        if (en.TryGetProperty("sections", out var secs) && secs.ValueKind == JsonValueKind.Array)
            foreach (var sc in secs.EnumerateArray())
                if (sc.TryGetProperty("items", out var items) && items.ValueKind == JsonValueKind.Array)
                    foreach (var it in items.EnumerateArray())
                    {
                        if (n++ >= 3) break;
                        string title = Str(it, "title"), text = Str(it, "text");
                        var l = new Label("ni" + ++_seq) { Text = (title.Length > 0 ? "**" + title + "** " : "") + text, Markup = true, FontSize = 12 };
                        l.SetStyle("background", Bullet);
                        l.SetStyle("margin", "0 0 0 4px");
                        l.SetStyle("paddingLeft", "14px");
                        l.SetStyle("lineHeight", "1.55");
                        l.SetStyle("display", "-webkit-box");
                        l.SetStyle("WebkitLineClamp", "2");
                        l.SetStyle("WebkitBoxOrient", "vertical");
                        l.SetStyle("overflow", "hidden");
                        l.SetStyle("color", "rgba(255,255,255,.79)");
                        stNews.Controls.Add(l);
                    }
    }

    private void OnSeeAll(UiEventArgs e) => Post("open_settings", new { s = "changelog" });

    // ------------------------------------------------------------------ launching

    public void SetButtonsEnabled(bool on)
    {
        _busy = !on;
        btnLaunch.Enabled = on && !_ingame;
        btnKill.Enabled = true;
        cbType.Enabled = cbVersion.Enabled = on;
        btnMem.Enabled = btnSrv.Enabled = on;
        foreach (var r in _rows) r.SetLocked(_busy || _ingame);
    }

    /// <summary>The page's top-centre cards (MainBackend sets it: its FormView's).</summary>
    public CardStack? Cards { get; set; }

    public void SetLaunching(bool on, string message)
    {
        SetButtonsEnabled(!on);
        if (on) LaunchCard(message);
        else Cards?.Hide("launch");
    }

    // The steps carry their own percentage in the text ("Downloading client... 45%"), as in the old launcher.
    private void LaunchCard(string message) => Cards?.Show("launch", "info", T("Main.Launching", "Launching"), message);

    public void UpdateStatus(string message, bool error)
    {
        if (error)
        {
            Cards?.Hide("launch");
            Cards?.Show("launcherr", "err", T("Common.Error", "Error"), message);
        }
        else if (_busy) LaunchCard(message);
        else lblStatus.Text = message;
    }

    // Once the game is up only launching again stays locked: Kill instead of Launch.
    public void SetGame(bool on)
    {
        _ingame = on;
        btnLaunch.Visible = !on;
        btnKill.Visible = on;
        btnKill.Enabled = true;
        if (on) { Cards?.Hide("launch"); lblStatus.Text = ""; SetButtonsEnabled(true); }
        else btnLaunch.Enabled = !_busy;
        foreach (var r in _rows) r.SetLocked(_busy || _ingame);
    }

    private void OnLaunch(UiEventArgs e) { if (!_busy && !_ingame) Post("launch"); }
    private void OnKill(UiEventArgs e) { btnKill.Enabled = false; Post("kill"); }
    private void OnSkins(UiEventArgs e) => Post("open_skins");
    private void OnMemory(UiEventArgs e) { if (!_busy) Post("open_settings", new { s = "sMemory" }); }
    private void OnServer(UiEventArgs e) { if (!_busy) Post("open_settings", new { s = "sServer" }); }

    public void ShowError(string message) => Toasted?.Invoke(message);

    private void OnSegClick(UiEventArgs e)
    {
        
        
    }
}

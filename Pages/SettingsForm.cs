using System.Text.Json;
using Nelian.Forms;
using Nelian.Helper;
using Nelian.Services.Java;
using Nelian.Services.UI.Backend;
using Nelian.Services.UpdateService;

namespace Nelian.Pages;

/// <summary>
/// Settings, made with Nelian.Forms (porting pilot). Values come from SettingsHelper; every change goes through the
/// same save path as the old HTML page (MainBackend.SaveSettings), so the rest of the launcher reacts as before.
/// </summary>
public partial class SettingsForm
{
    private readonly MainBackend _main;
    private List<string?> _javaPaths = new();
    private List<(string Path, int Major, string Name)> _javas = new();
    private bool _loading;
    private string _accent = "auto";

    internal SettingsForm(MainBackend main)
    {
        _main = main;
        main.WallpapersChanged += () => UiDispatcher.Run(FillWallpapers);
    }

    private async void OnLoad(UiEventArgs e)
    {
        _loading = true;
        var s = SettingsHelper.Load();
        txtMemory.Text = s.Memory.ToString();
        tglFullscreen.Checked = s.Fullscreen;
        txtWidth.Text = s.WindowWidth.ToString();
        txtHeight.Text = s.WindowHeight.ToString();
        txtWidth.Enabled = txtHeight.Enabled = !s.Fullscreen;
        txtServer.Text = s.ServerIp;
        cmbLanguage.SelectedIndex = s.Language == "tr" ? 0 : 1;
        cmbBehavior.SelectedIndex = s.LaunchBehavior switch { LaunchBehavior.KeepOpen => 1, LaunchBehavior.Close => 2, _ => 0 };
        tglRpc.Checked = s.DiscordRpc;
        tglLogger.Checked = s.OpenLogger;
        tglWatchdog.Checked = s.CrashWatchdog;
        tglGpu.Checked = s.GpuAcceleration;
        tglPerf.Checked = s.PerformanceMode;
        cmbTheme.SelectedIndex = s.Theme switch { "oled" => 1, "graphite" => 2, _ => 0 };
        trkBlur.Value = s.UiBlurLevel;
        lblBlur.Text = s.UiBlurLevel + "%";
        tgl3d.Checked = s.UiSkin3D;
        _accent = s.Accent;
        PaintAccent();
        PaintPerf();
        ShowHints();
        FillWallpapers();
        trkTransparency.Value = s.UiTransparencyLevel;
        lblTransparency.Text = s.UiTransparencyLevel + "%";
        lblVersion.Text = BuildInfo.LauncherVersion;
        lblEngine.Text = typeof(Form).Assembly.GetName().Version?.ToString(3) ?? "";
        FillAdvanced();
        _loading = false;

        _ = LoadChangelog();
        await LoadJava();
    }

    // Java installations take a moment to find; until then the box shows the current choice.
    private async Task LoadJava()
    {
        bool was = _loading;
        _loading = true;
        cmbJava.Items.Reset(new[] { JavaSelection.Custom is { } c ? JavaFolder(c) : Application.Translate("@Main.JavaAuto") });
        cmbJava.SelectedIndex = 0;
        _loading = was;

        _javas = (await Task.Run(JavaSelection.Detect)).Select(i => (i.Path, i.Major,
            Name: (i.Version.Length > 0 ? "Java " + i.Version : "Java") + (i.Vendor.Length > 0 ? " · " + i.Vendor : "") + " (" + JavaFolder(i.Path) + ")")).ToList();
        FillJava();
    }

    private void FillJava()
    {
        _loading = true;
        _javaPaths = new List<string?> { null };
        _javaPaths.AddRange(_javas.Select(i => (string?)i.Path));
        cmbJava.Items.Reset(new[] { Application.Translate("@Main.JavaAuto") }.Concat(_javas.Select(i => i.Name)));
        int sel = _javaPaths.FindIndex(p => p != null && string.Equals(p, JavaSelection.Custom, StringComparison.OrdinalIgnoreCase));
        cmbJava.SelectedIndex = sel < 0 ? 0 : sel;
        _loading = false;
        ShowHints();
    }

    /// <summary>".../jdk-21.0.4/bin/javaw.exe" -> "jdk-21.0.4".</summary>
    private static string JavaFolder(string path) => Path.GetFileName(Path.GetDirectoryName(Path.GetDirectoryName(path)) ?? "") ?? "";

    /// <summary>The second line under Memory and Java: the recommended size, the chosen Java's path.</summary>
    private void ShowHints()
    {
        cardMemory.Description = Application.Translate("@Main.MemoryDesc") + "\n" + MainBackend.MemoryHint();
        string java = Application.Translate("@Main.JavaDesc");
        if (JavaSelection.Custom is { Length: > 0 } path)
        {
            java += "\n" + path;
            int major = _javas.FirstOrDefault(i => string.Equals(i.Path, path, StringComparison.OrdinalIgnoreCase)).Major;
            if (major is > 0 and < 21) java += "\n" + Application.Translate("@Main.JavaOld");
        }
        cardJava.Description = java;
    }

    /// <summary>Digits only; anything else puts the saved number back.</summary>
    private static int Number(TextBox box, int fallback, int min, int max)
    {
        string digits = new(box.Text.Where(char.IsAsciiDigit).ToArray());
        int v = Math.Clamp(int.TryParse(digits, out int n) ? n : fallback, min, max);
        box.Text = v.ToString();
        return v;
    }

    private void Save(object values) { if (!_loading) _main.SaveSettingsFrom(values); }

    private void OnNav(UiEventArgs e)
    {
        pages.SelectedIndex = nav.SelectedIndex;
    }

    private void OnMemory(UiEventArgs e)
    {
        int saved = SettingsHelper.Load().Memory, mb = Number(txtMemory, 4096, 1024, 16384);
        if (mb != saved) Save(new { memory = mb });
    }

    private void OnJava(UiEventArgs e)
    {
        if (_loading || cmbJava.SelectedIndex < 0 || cmbJava.SelectedIndex >= _javaPaths.Count) return;
        JavaSelection.Set(_javaPaths[cmbJava.SelectedIndex] ?? "");
        ShowHints();
    }

    private void OnJavaBrowse(UiEventArgs e)
    {
        _main.JavaBrowse();
        _ = LoadJava();
    }

    private void OnFullscreen(UiEventArgs e)
    {
        txtWidth.Enabled = txtHeight.Enabled = !tglFullscreen.Checked;   // the game picks the size in fullscreen
        Save(new { fullscreen = tglFullscreen.Checked });
    }

    private void OnWindowSize(UiEventArgs e)
    {
        var s = SettingsHelper.Load();
        int w = Number(txtWidth, 1600, 800, 3840), h = Number(txtHeight, 900, 600, 2160);
        if (w != s.WindowWidth || h != s.WindowHeight) Save(new { windowWidth = w, windowHeight = h });
    }

    private void OnServer(UiEventArgs e) => Save(new { serverIp = txtServer.Text.Trim() });

    private void OnLanguage(UiEventArgs e)
    {
        if (_loading) return;
        string lang = cmbLanguage.SelectedIndex == 0 ? "tr" : "en";
        Save(new { language = lang });
        Nelian.Services.UI.LanguageService.LanguageManager.SetLanguage(lang);
        Relocalize();
        FillJava();                 // "Automatic" and the hint lines
        _ = LoadChangelog();
    }

    private void OnBehavior(UiEventArgs e) =>
        Save(new { launchBehavior = cmbBehavior.SelectedIndex switch { 1 => "KeepOpen", 2 => "Close", _ => "Minimize" } });

    private void OnToggle(UiEventArgs e)
    {
        bool gpuChanged = !_loading && tglGpu.Checked != SettingsHelper.IsGpuAccelerationEnabled();
        SaveToggles();
        PaintPerf();
        if (gpuChanged) _ = _main.AskRestartFromForm();   // the WebView reads it at start
    }

    private void SaveToggles() => Save(new
    {
        discordRpc = tglRpc.Checked,
        openLogger = tglLogger.Checked,
        crashWatchdog = tglWatchdog.Checked,
        gpuAcceleration = tglGpu.Checked,
        performanceMode = tglPerf.Checked,
    });

    /// <summary>Performance Mode turns the interface effects off, so their settings are dimmed.</summary>
    private void PaintPerf()
    {
        bool on = tglPerf.Checked;
        lblPerfNote.Visible = on;
        foreach (var card in new Control[] { cardBlur, cardTransparency, card3d })
        {
            card.SetStyle("opacity", on ? ".45" : null);
            card.SetStyle("pointerEvents", on ? "none" : null);
        }
    }

    private void OnRestart(UiEventArgs e) => _main.RestartLauncher();

    private void OnTheme(UiEventArgs e) => Save(new { theme = cmbTheme.SelectedIndex switch { 1 => "oled", 2 => "graphite", _ => "default" } });

    private void OnLookSlider(UiEventArgs e)
    {
        lblBlur.Text = trkBlur.Value + "%";
        lblTransparency.Text = trkTransparency.Value + "%";
        Save(new { uiBlur = trkBlur.Value, uiTransparency = trkTransparency.Value });
    }

    // ------------------------------------------------------------ appearance: wallpaper, accent, 3D

    /// <summary>A wallpaper's small picture and accent from the page (FormView.WallpaperInfoAsync).</summary>
    public Func<string, string, bool, string, Task<string?>>? WallpaperInfo { get; set; }

    private const string DefaultAccent = "111,95,208";
    private readonly List<WallpaperTile> _tiles = new();
    private string _tilesKey = "?", _wpSelected = "";
    private int _tileSeq;

    // Tiles are rebuilt only when the files change; choosing one just moves the ring.
    private void FillWallpapers()
    {
        var snap = System.Text.Json.JsonSerializer.SerializeToElement(WallpaperService.Snapshot(), new JsonSerializerOptions(JsonSerializerDefaults.Web));
        _wpSelected = snap.GetProperty("selected").GetString() ?? "";
        var items = snap.GetProperty("items").EnumerateArray().Select(it => (Name: it.GetProperty("name").GetString()!,
            Url: it.GetProperty("url").GetString()!, Video: it.GetProperty("video").GetBoolean(), V: it.GetProperty("v").GetString()!)).ToList();
        string key = string.Join("|", items.Select(i => i.Name + ":" + i.V));
        if (key != _tilesKey)
        {
            _tilesKey = key;
            flowWp.Controls.Clear();
            _tiles.Clear();
            AddTile("", Application.Translate("@Main.Default"), Nelian.Services.UI.HTML.UiBase.BgUrl, DefaultAccent);
            foreach (var it in items)
            {
                var tile = AddTile(it.Name, (it.Video ? "▶ " : "") + it.Name, null, DefaultAccent);
                _ = LoadTile(tile, it.Name, it.Url, it.Video, it.V);
            }
        }
        foreach (var t in _tiles) t.SetSelected(t.WallpaperName == _wpSelected);
        Preview(null);
    }

    private WallpaperTile AddTile(string name, string label, string? picture, string accent)
    {
        var tile = new WallpaperTile("wp" + ++_tileSeq);
        tile.Show(name, label, picture, accent);
        tile.Chosen += t =>
        {
            if (t.WallpaperName == _wpSelected) return;
            foreach (var o in _tiles) o.SetSelected(o == t);
            _wpSelected = t.WallpaperName;
            _main.SelectWallpaper(t.WallpaperName);
        };
        tile.Removed += async t =>
        {
            if (t.WallpaperName == _wpSelected) _main.SelectWallpaper("");
            await _main.DeleteWallpaper(t.WallpaperName);
        };
        flowWp.Controls.Add(tile);
        tile.MouseEnter += (_, _) => { tile.SetHover(true); Preview(tile); };
        tile.MouseLeave += (_, _) => { tile.SetHover(false); Preview(null); };
        _tiles.Add(tile);
        return tile;
    }

    private async Task LoadTile(WallpaperTile tile, string name, string url, bool video, string v)
    {
        if (WallpaperInfo == null || await WallpaperInfo(name, url, video, v) is not { } json) return;
        using var doc = JsonDocument.Parse(json);
        string t = doc.RootElement.GetProperty("t").GetString() ?? "", pa = doc.RootElement.GetProperty("pa").GetString() ?? "";
        UiDispatcher.Run(() =>
        {
            if (!_tiles.Contains(tile)) return;
            tile.SetPicture(t.Length > 0 ? t : video ? null : url, pa.Length > 0 ? pa : DefaultAccent);
            if (name == _wpSelected) Preview(null);
        });
    }

    /// <summary>The little launcher on the left: the tile under the mouse, else the chosen wallpaper.</summary>
    private void Preview(WallpaperTile? tile)
    {
        tile ??= _tiles.FirstOrDefault(t => t.WallpaperName == _wpSelected);
        if (tile == null) return;
        picWpPreview.Image = tile.Picture;
        wpPlay.SetStyle("background", "rgb(" + tile.Accent + ")");
    }

    private void OnWallpaperAdd(UiEventArgs e) => _main.AddWallpapers();

    // The swatches: btnAccAuto (from the wallpaper), btnAcc1..8 and btnAccCustom (any colour).
    private static readonly string[] AccentColors = { "#6f5fd0", "#3b82f6", "#06b6d4", "#22c55e", "#eab308", "#f97316", "#ef4444", "#ec4899" };
    private const string DiscEdge = "inset 0 0 0 1px rgba(255,255,255,.1)", DiscRing = "0 0 0 2px rgb(var(--sfr,32,32,32)), 0 0 0 4px #fff";
    private Button[]? _discs;
    private string? _plus;

    private void PaintAccent()
    {
        _discs ??= new[] { btnAcc1, btnAcc2, btnAcc3, btnAcc4, btnAcc5, btnAcc6, btnAcc7, btnAcc8 };
        int at = Array.FindIndex(AccentColors, c => c.Equals(_accent, StringComparison.OrdinalIgnoreCase));
        bool auto = _accent == "auto", custom = !auto && at < 0;
        btnAccAuto.SetStyle("boxShadow", auto ? DiscRing : DiscEdge);
        for (int i = 0; i < _discs.Length; i++) _discs[i].SetStyle("boxShadow", i == at ? DiscRing : DiscEdge);
        btnAccCustom.SetStyle("boxShadow", custom ? DiscRing : DiscEdge);
        _plus ??= btnAccCustom.BackColor;
        btnAccCustom.SetStyle("background", custom ? _accent : _plus);
    }

    private async Task OnAccent(UiEventArgs e)
    {
        if (e.Sender == btnAccCustom)
        {
            var dlg = new ColorDialog { Color = _accent == "auto" ? "#6f5fd0" : _accent };
            if (await dlg.ShowDialogAsync(this) != Nelian.Forms.DialogResult.OK) return;
            _accent = dlg.Color.ToLowerInvariant();
        }
        else
        {
            int i = Array.IndexOf(_discs!, e.Sender);
            _accent = i < 0 ? "auto" : AccentColors[i];
        }
        PaintAccent();
        Save(new { accent = _accent });
    }

    private void On3d(UiEventArgs e) => Save(new { uiSkin3d = tgl3d.Checked });

    // ------------------------------------------------------------ changelog

    private string? _changelogLang;

    /// <summary>Opens a section: the main page's "See all" (changelog), Memory and Server IP.</summary>
    public void ShowSection(string? section)
    {
        int tab = section == "changelog" ? 3 : section is "sMemory" or "sServer" ? 0 : -1;
        if (tab < 0) return;
        nav.SelectedIndex = tab;
        pages.SelectedIndex = tab;
        if (section == "sMemory") txtMemory.Focus();
        if (section == "sServer") txtServer.Focus();
    }

    /// <summary>Info → Advanced info: shipped packages with versions, and the services' base addresses (click opens one).</summary>
    private void FillAdvanced()
    {
        if (tblPackages.Controls.Count > 0) return;
        int n = 0;
        Label Cell(string text, string color)
        {
            var l = new Label("adv" + n++) { Text = text };
            l.SetStyle("color", color);
            return l;
        }
        foreach (var (name, version) in ComponentInfo.Packages())
        {
            tblPackages.Controls.Add(Cell(name, "rgba(255,255,255,.86)"));
            tblPackages.Controls.Add(Cell(version, "rgba(255,255,255,.6)"));
        }
        foreach (var (name, url) in ComponentInfo.Services)
        {
            tblServices.Controls.Add(Cell(name, "rgba(255,255,255,.86)"));
            var link = new LinkLabel("adv" + n++) { Text = url };
            link.LinkClicked += (_, _) => _ = Links.AskAsync(url);
            tblServices.Controls.Add(link);
        }
    }

    private async Task LoadChangelog()
    {
        string lang = Nelian.Services.UI.LanguageService.LanguageManager.CurrentLanguage;
        if (_changelogLang == lang) return;
        _changelogLang = lang;
        var (entries, fallback) = await UpdateManager.GetChangelogEntriesAsync(lang, "launcher", 10);
        if (_changelogLang != lang) return;

        var lines = new List<Control>();
        Label Line(string text, params (string Key, string Value)[] style)
        {
            var l = new Label("cl" + lines.Count) { Text = text, Markup = true };
            foreach (var (k, v) in style) l.SetStyle(k, v);
            lines.Add(l);
            return l;
        }
        foreach (var entry in entries)
        {
            var head = Line("**v" + entry.version + "**" + (entry.date.Length > 0 ? "\u2002" + entry.date : ""), ("fontSize", "14px"), ("lineHeight", "20px"), ("marginBottom", "4px"));
            if (lines.Count > 1)
                foreach (var (k, v) in new[] { ("marginTop", "14px"), ("paddingTop", "12px"), ("borderTop", "1px solid rgba(255,255,255,.07)") }) head.SetStyle(k, v);
            foreach (var section in entry.sections)
            {
                if (section.title.Length > 0) Line("**" + section.title + "**", ("marginTop", "6px"), ("color", "#fff"));
                foreach (var item in section.items)
                    Line((item.title.Length > 0 ? "**" + item.title + "** " : "") + item.text,
                        ("background", HomeForm.Bullet), ("paddingLeft", "16px"), ("margin", "3px 0"), ("color", "rgba(255,255,255,.79)"));
            }
        }
        if (lines.Count == 0) Line(string.IsNullOrWhiteSpace(fallback) ? Application.Translate("@Main.NoChangelog") : fallback);
        listChangelog.Controls.Clear();
        foreach (var l in lines) listChangelog.Controls.Add(l);
    }

    private void OnNavLauncherClick(UiEventArgs e)
    {
        
    }

    private void OnStGameClick(UiEventArgs e)
    {
        
    }
}

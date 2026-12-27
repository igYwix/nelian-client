using Nelian.Forms;
using Nelian.Helper;

namespace Nelian.Pages;

/// <summary>What the user picked in quick setup (and what it starts with).</summary>
/// <param name="Version">"1.8.9" or "1.21".</param>
/// <param name="Wallpaper">File name; "" = the launcher's own.</param>
/// <param name="Theme">"default", "oled" or "graphite".</param>
internal sealed record SetupChoices(string Language, string Version, int MemoryMb, string Wallpaper, string Theme, bool DiscordRpc, LaunchBehavior Behavior);

/// <summary>
/// Quick setup on the splash (first launch): language, Nelian version, memory, wallpaper and theme, a few preferences.
/// Only the UI: Platform/QuickSetup.cs decides when it is shown and saves the answer.
/// </summary>
public partial class SetupPanel : ISheetPanel<SetupChoices?>
{
    private const int LastStep = 5, MinMemory = 1024;
    private static readonly int[] MemorySizes = { 2048, 3072, 4096, 6144, 8192, 12288 };

    private readonly TaskCompletionSource<SetupChoices?> _answer = new(TaskCreationOptions.RunContinuationsAsynchronously);
    private readonly List<(Button Button, int Mb)> _chips = new();
    private readonly List<WallpaperTile> _tiles = new();
    private readonly List<Panel> _dots = new();
    private SetupChoices _now = new("en", "1.8.9", 4096, "", "default", true, LaunchBehavior.Minimize);
    private int _step, _totalMb, _maxMb, _seq;

    Task<SetupChoices?> ISheetPanel<SetupChoices?>.Answer => _answer.Task;
    event Action<int>? ISheetPanel<SetupChoices?>.Resized { add { } remove { } }

    /// <summary>Another language was picked: the launcher switches, then <see cref="RefreshTexts"/>.</summary>
    public event Action<string>? LanguagePicked;
    public event Action? AddWallpaperRequested;
    /// <summary>The panel's colour ("r,g,b"; null = default) for the chosen theme.</summary>
    public event Action<string?>? ColorChanged;
    /// <summary>The picture of the chosen wallpaper, shown blurred behind the panel.</summary>
    public event Action<string>? BackgroundChanged;

    internal void Show(SetupChoices start, int totalMb, int maxMb, int recommendedMb)
    {
        _now = start;
        _totalMb = totalMb;
        _maxMb = maxMb;
        picHead.Image = SheetIcons.Logo;
        btnAddWp.Icon = SheetIcons.Plus;
        cardEn.Show("en", "EN", "English", "English");
        cardTr.Show("tr", "TR", "Türkçe", "Turkish");
        cardEn.Picked += PickLanguage;
        cardTr.Picked += PickLanguage;
        card189.Picked += PickVersion;
        card121.Picked += PickVersion;

        trkMem.Maximum = maxMb;
        foreach (int mb in MemorySizes.Where(m => m <= maxMb))
        {
            var chip = new Button("chip" + mb) { Text = Gb(mb), Height = 32 };
            foreach (var (k, v) in new[] { ("minHeight", "0"), ("padding", "0 15px"), ("borderRadius", "6px"), ("fontSize", "12px"), ("fontWeight", "600") })
                chip.SetStyle(k, v);
            chip.Tag = mb == recommendedMb;
            chip.Click += (_, _) => SetMemory(mb);
            _chips.Add((chip, mb));
            chips.Controls.Add(chip);
        }

        for (int i = 0; i <= LastStep; i++)
        {
            var dot = new Panel("dot" + i) { Width = 6, Height = 6, Surface = "none" };
            dot.SetStyle("borderRadius", "3px");
            dot.SetStyle("transition", "width .45s cubic-bezier(.32,.72,0,1),background-color .3s");
            _dots.Add(dot);
            dots.Controls.Add(dot);
        }

        tglRpc.Checked = start.DiscordRpc;
        SetMemory(start.MemoryMb);
        RefreshTexts();
        PaintCards();
        PaintSegments();
        GoTo(0);
        ColorChanged?.Invoke(ThemeColor(start.Theme));
    }

    /// <summary>The texts that aren't plain "@keys" in the schema.</summary>
    public void RefreshTexts()
    {
        lblMemText.Text = T("Setup.MemoryText").Replace("{0}", Math.Round(_totalMb / 1024.0) + " GB");
        card189.Show("1.8.9", "1.8", "Nelian 1.8.9", T("Setup.Ver189"));
        card121.Show("1.21", "1.21", "Nelian 1.21.11", T("Setup.Ver121"));
        foreach (var (chip, _) in _chips)
            chip.Badge = chip.Tag is true ? "· " + T("Setup.Recommended") : "";
        btnNext.Text = T(_step == LastStep ? "Setup.Start" : "Setup.Continue");
    }

    private static string T(string key) => Application.Translate("@" + key);

    private static string Gb(int mb) => (mb / 1024.0).ToString("0.#", System.Globalization.CultureInfo.InvariantCulture) + " GB";

    // ------------------------------------------------------------------ steps

    private void GoTo(int step)
    {
        _step = Math.Clamp(step, 0, LastStep);
        tabs.SelectedIndex = _step;
        lblStep.Text = $"{_step + 1} / {LastStep + 1}";
        for (int i = 0; i < _dots.Count; i++)
        {
            _dots[i].Width = i == _step ? 20 : 6;
            _dots[i].SetStyle("background", i == _step ? "#fff" : "rgba(255,255,255,.2)");
        }
        btnBack.SetStyle("visibility", _step == 0 ? "hidden" : null);
        btnNext.Text = T(_step == LastStep ? "Setup.Start" : "Setup.Continue");
        picDone.Image = _step == LastStep ? SheetIcons.Done : null;   // set when shown: its tick draws itself
    }

    private void OnBack() { GoTo(_step - 1); btnNext.Focus(); }

    private void OnNext()
    {
        if (_step == LastStep) { btnBack.Enabled = btnNext.Enabled = false; _answer.TrySetResult(_now); return; }
        GoTo(_step + 1);
        btnNext.Focus();
    }

    public void Opened() => btnNext.Focus();

    public void OnKey(string key, bool onButton)
    {
        if (key == "Enter" && !onButton) OnNext();
    }

    // ------------------------------------------------------------------ choices

    private void PickLanguage(string v)
    {
        if (v == _now.Language) return;
        _now = _now with { Language = v };
        PaintCards();
        LanguagePicked?.Invoke(v);
    }

    private void PickVersion(string v) { _now = _now with { Version = v }; PaintCards(); }

    private void PaintCards()
    {
        cardEn.SetSelected(_now.Language != "tr");
        cardTr.SetSelected(_now.Language == "tr");
        card189.SetSelected(_now.Version != "1.21");
        card121.SetSelected(_now.Version == "1.21");
    }

    private void OnMemory(UiEventArgs e) => SetMemory((int)trkMem.Value);

    private void SetMemory(int mb)
    {
        mb = Math.Clamp((int)Math.Round(mb / 512.0) * 512, MinMemory, _maxMb);
        _now = _now with { MemoryMb = mb };
        if ((int)trkMem.Value != mb) trkMem.Value = mb;
        lblMem.Text = Gb(mb);
        foreach (var (chip, size) in _chips)
        {
            chip.SetStyle("background", size == mb ? "#fff" : "rgba(255,255,255,.04)");
            chip.SetStyle("color", size == mb ? "#111" : "rgba(255,255,255,.8)");
            chip.SetStyle("borderColor", size == mb ? "#fff" : "rgba(255,255,255,.1)");
        }
    }

    private void OnRpc(UiEventArgs e) => _now = _now with { DiscordRpc = tglRpc.Checked };

    private void OnTheme(UiEventArgs e)
    {
        _now = _now with { Theme = e.Sender == btnThOled ? "oled" : e.Sender == btnThGraphite ? "graphite" : "default" };
        PaintSegments();
        ColorChanged?.Invoke(ThemeColor(_now.Theme));
    }

    private static string? ThemeColor(string theme) => theme switch { "oled" => "9,9,11", "graphite" => "24,24,26", _ => null };

    private void OnBehavior(UiEventArgs e)
    {
        _now = _now with { Behavior = e.Sender == btnKeepOpen ? LaunchBehavior.KeepOpen : e.Sender == btnClose ? LaunchBehavior.Close : LaunchBehavior.Minimize };
        PaintSegments();
    }

    private void PaintSegments()
    {
        void Mark(Button b, bool on)
        {
            b.SetStyle("background", on ? "rgba(255,255,255,.14)" : null);
            b.SetStyle("color", on ? "#fff" : null);
        }
        Mark(btnThDefault, _now.Theme is not ("oled" or "graphite"));
        Mark(btnThOled, _now.Theme == "oled");
        Mark(btnThGraphite, _now.Theme == "graphite");
        Mark(btnKeepOpen, _now.Behavior == LaunchBehavior.KeepOpen);
        Mark(btnMinimize, _now.Behavior == LaunchBehavior.Minimize);
        Mark(btnClose, _now.Behavior == LaunchBehavior.Close);
    }

    // ------------------------------------------------------------------ wallpapers

    private void OnAddWallpaper() => AddWallpaperRequested?.Invoke();

    /// <summary>The wallpapers to choose from; pictures that take time come later with <see cref="SetPicture"/>.</summary>
    /// <param name="select">The one to choose now; null = keep the choice.</param>
    public void SetWallpapers(IEnumerable<(string Name, string? Picture)> items, string? select)
    {
        foreach (var t in _tiles) flowWp.Controls.Remove(t);
        _tiles.Clear();
        foreach (var (name, picture) in items)
        {
            var tile = new WallpaperTile("setupWp" + ++_seq);
            tile.Show(name, name.Length == 0 ? T("Setup.Default") : Path.GetFileNameWithoutExtension(name), picture, "", removable: false);
            tile.SetStyle("--pl", "#fff");   // a white ring, like the panel's other choices
            tile.Chosen += t => PickWallpaper(t.WallpaperName);
            flowWp.Controls.Add(tile, _tiles.Count);   // before the "add your own" button
            _tiles.Add(tile);
        }
        PickWallpaper(select ?? _now.Wallpaper);
    }

    public void SetPicture(string name, string picture)
    {
        if (_tiles.FirstOrDefault(t => t.WallpaperName == name) is not { } tile) return;
        tile.SetPicture(picture, "");
        if (name == _now.Wallpaper) BackgroundChanged?.Invoke(picture);
    }

    private void PickWallpaper(string name)
    {
        var tile = _tiles.FirstOrDefault(t => t.WallpaperName == name) ?? _tiles[0];
        _now = _now with { Wallpaper = tile.WallpaperName };
        foreach (var t in _tiles) t.SetSelected(t == tile);
        if (tile.Picture is { } picture) BackgroundChanged?.Invoke(picture);
    }
}

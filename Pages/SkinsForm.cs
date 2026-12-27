using System.Text.Json;
using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// The Skins page, made with Nelian.Forms (port of the old HTML SkinIndex): current skin (3D preview, name, variant,
/// Save to library, capes) and the saved-skin library; the details dialog names/varies/capes a skin before saving
/// or applying. The 3D previews are the old canvas renderer in HtmlViews (SkinPreview); heads and cape fronts are
/// drawn by the page's canvas (<see cref="RenderRegion"/>). SkinBackend keeps the logic.
/// </summary>
public partial class SkinsForm
{
    private int _seq;
    private string _name = "";
    private (string Png, string Variant)? _skin;
    private List<SkinCape> _capes = new();
    private List<SavedSkin> _lib = new();
    private string? _preview;              // a library skin shown instead of the current one
    private readonly List<SkinItem> _items = new();
    private readonly Dictionary<string, string?> _thumbs = new();

    // the details dialog
    private string? _mPng;
    private string _mVariant = "classic", _mCape = "";

    public event Action<JsonElement>? Send;
    /// <summary>Parts of a texture layered into a small PNG (FormView.RenderRegionAsync), set by the backend.</summary>
    public Func<string, int, int, int[][], Task<string?>>? RenderRegion { get; set; }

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
        htmPrev.Html = SkinPreview.Html;
        htmModal.Html = SkinPreview.Html;
        Post("get_state");
    }

    private SkinCape? CapeOf(string? id) => string.IsNullOrEmpty(id) ? null : _capes.FirstOrDefault(c => c.Id == id);

    private static string CapeName(SkinCape? c)
    {
        if (c == null) return T("Skins.NoCape");
        string a = c.Alias.Replace('_', ' ').ToLowerInvariant();
        return a.Length == 0 ? T("Skins.Cape") : System.Globalization.CultureInfo.InvariantCulture.TextInfo.ToTitleCase(a);
    }

    private async Task<string?> Thumb(string png, bool cape)
    {
        string key = (cape ? "c" : "h") + png.GetHashCode();
        if (_thumbs.TryGetValue(key, out var t)) return t;
        if (RenderRegion == null) return null;
        t = cape
            ? await RenderRegion(png, 10, 16, new[] { new[] { 1, 1, 10, 16 } })
            : await RenderRegion(png, 8, 8, new[] { new[] { 8, 8, 8, 8 }, new[] { 40, 8, 8, 8 } });
        _thumbs[key] = t;
        return t;
    }

    // ------------------------------------------------------------------ from the backend

    // What is on screen (the backend sends everything again on every visit): the same data is not drawn twice.
    private string _profileKey = "", _libKey = "", _libDrawn = "";
    private readonly Dictionary<FlowLayoutPanel, string> _capeKeys = new();

    public void SetProfile(JsonElement p)
    {
        SetLocked(false);
        string key = Application.Language + p.GetRawText();
        if (key == _profileKey) return;
        _profileKey = key;
        _name = p.TryGetProperty("name", out var n) ? n.GetString() ?? "" : "";
        _skin = p.TryGetProperty("skin", out var s) && s.ValueKind == JsonValueKind.Object
            ? (s.GetProperty("png").GetString() ?? "", s.GetProperty("variant").GetString() ?? "")
            : null;
        _capes = p.TryGetProperty("capes", out var cs) && cs.ValueKind == JsonValueKind.Array
            ? cs.EnumerateArray().Select(c => new SkinCape(c.GetProperty("id").GetString() ?? "", c.GetProperty("alias").GetString() ?? "",
                c.GetProperty("active").GetBoolean(), c.GetProperty("png").GetString() ?? "")).ToList()
            : new();
        _preview = null;
        ShowCurrent();
        _ = RenderLibrary();
    }

    public void SetLibrary(JsonElement l)
    {
        string key = Application.Language + l.GetRawText();
        if (key == _libKey) return;
        _libKey = key;
        _lib = l.ValueKind == JsonValueKind.Array
            ? l.EnumerateArray().Select(x => new SavedSkin(x.GetProperty("id").GetString() ?? "", x.GetProperty("name").GetString() ?? "",
                x.GetProperty("variant").GetString() ?? "classic", x.GetProperty("png").GetString() ?? "",
                x.TryGetProperty("cape", out var c) && c.ValueKind == JsonValueKind.String ? c.GetString() : null)).ToList()
            : new();
        bool lost = _preview != null && !_lib.Any(x => x.Id == _preview);
        if (lost) _preview = null;
        _ = RenderLibrary();
        if (lost) ShowCurrent();
    }

    public void SetLocked(bool on)
    {
        lblLocked.Visible = on;
        cardLeft.Visible = cardRight.Visible = !on;
    }

    public void SetBusy(bool on) => ring.Visible = on;

    /// <summary>An uploaded file: the details dialog opens on it.</summary>
    public void Staged(string png, string name) => OpenModal(png, name, "classic");

    // ------------------------------------------------------------------ current skin

    private object? _shown;

    // the frame reloads when the form is re-rendered (language change): send the skin again
    private void OnPreviewLoaded(UiEventArgs e) { if (_shown != null) htmPrev.PostMessage(_shown); }

    private void ShowCurrent()
    {
        var sv = _preview != null ? _lib.FirstOrDefault(x => x.Id == _preview) : null;
        var cape = sv?.Cape != null ? CapeOf(sv.Cape) : _capes.FirstOrDefault(c => c.Active);
        string? png = sv?.Png ?? _skin?.Png;
        string v = sv?.Variant ?? _skin?.Variant ?? "";
        lblName.Text = sv?.Name ?? _name;
        lblVariant.Text = v.Length == 0 ? "" : T(v == "slim" ? "Skins.Slim" : "Skins.Classic");
        btnSaveLib.Visible = sv == null && _skin != null;
        _shown = new { png, slim = v == "slim", scale = 8, cape = cape?.Png };
        htmPrev.PostMessage(_shown);
        _ = RenderCapes(flowCapes, _capes.FirstOrDefault(c => c.Active)?.Id ?? "", false);
    }

    private async Task RenderCapes(FlowLayoutPanel host, string selected, bool modal)
    {
        string key = Application.Language + "|" + selected + "|" + string.Join("|", _capes.Select(c => c.Id));
        if (_capeKeys.GetValueOrDefault(host) == key) return;
        _capeKeys[host] = key;
        host.Controls.Clear();
        if (modal && _capes.Count == 0) { host.Visible = false; return; }
        host.Visible = true;
        var none = CapeButton(T("Skins.NoCape"), null, selected.Length == 0);
        none.Click += (_, _) => { if (modal) { _mCape = ""; _ = RenderCapes(flowMCapes, "", true); ShowModalPreview(); } else Post("hide_cape", new { id = "" }); };
        host.Controls.Add(none);
        foreach (var c in _capes)
        {
            var b = CapeButton(null, null, c.Id == selected);
            b.Tooltip = CapeName(c);
            string id = c.Id;
            b.Click += (_, _) => { if (modal) { _mCape = id; _ = RenderCapes(flowMCapes, id, true); ShowModalPreview(); } else Post("set_cape", new { id }); };
            host.Controls.Add(b);
            b.Icon = await Thumb(c.Png, true);
        }
    }

    private Button CapeButton(string? text, string? icon, bool on)
    {
        var b = new Button("cb" + ++_seq) { Text = text ?? "", Icon = icon, IconSize = 48, Width = 46, Height = 62 };
        b.SetStyle("minHeight", "0");
        b.SetStyle("padding", "0");
        b.SetStyle("borderRadius", "8px");
        b.SetStyle("fontSize", "10px");
        b.SetStyle("color", "#888");
        b.SetStyle("imageRendering", "pixelated");
        b.SetStyle("background", "rgba(255,255,255,.04)");
        b.SetStyle("border", "1px solid " + (on ? "var(--pl,#a59af0)" : "rgba(255,255,255,.07)"));
        return b;
    }

    private void OnSaveCurrent(UiEventArgs e)
    {
        if (_skin is { } s) OpenModal(s.Png, _name, s.Variant);
    }

    private void OnUpload(UiEventArgs e) => Post("pick_skin");

    // ------------------------------------------------------------------ library

    private async Task RenderLibrary()
    {
        // the cape names on the cards come with the profile, so the key has both
        string key = _libKey.GetHashCode() + "|" + _preview + "|" + string.Join("|", _capes.Select(c => c.Id));
        if (key == _libDrawn) return;
        _libDrawn = key;
        flowLib.Controls.Clear();
        _items.Clear();
        lblLibEmpty.Visible = _lib.Count == 0;
        foreach (var s in _lib)
        {
            var it = new SkinItem("si" + ++_seq);
            var cape = CapeOf(s.Cape);
            string info = T(s.Variant == "slim" ? "Skins.Slim" : "Skins.Classic")
                + (s.Cape != null ? " · " + (cape != null ? CapeName(cape) : s.Cape.Length > 0 ? T("Skins.Cape") : T("Skins.NoCape")) : "");
            it.Show(s, info, s.Id == _preview);
            it.Picked += x =>
            {
                _preview = _preview == x.Skin.Id ? null : x.Skin.Id;
                _libDrawn = "";   // the selection moved without a redraw
                foreach (var o in _items) o.SetSelected(o.Skin.Id == _preview);
                ShowCurrent();
            };
            it.Applied += x => Post("apply_saved", new { id = x.Skin.Id });
            it.Deleted += x => Post("delete_saved", new { id = x.Skin.Id });
            flowLib.Controls.Add(it);
            _items.Add(it);
        }
        foreach (var it in _items.ToList())
            it.SetHead(await Thumb(it.Skin.Png, false));
    }

    // ------------------------------------------------------------------ details dialog

    private void OpenModal(string png, string name, string variant)
    {
        _mPng = png;
        _mVariant = variant == "slim" ? "slim" : "classic";
        _mCape = _capes.FirstOrDefault(c => c.Active)?.Id ?? "";
        txtMName.Text = name;
        PaintVariant();
        _ = RenderCapes(flowMCapes, _mCape, true);
        dim.Visible = true;
        flyModal.ShowAt(null, "center");
        ShowModalPreview();
        txtMName.Focus();
    }

    // Opening the flyout moves it in the page, which reloads the preview frame: post again once it has loaded.
    private void OnModalLoaded(UiEventArgs e) { if (_mPng != null) ShowModalPreview(); }

    private void ShowModalPreview() =>
        htmModal.PostMessage(new { png = _mPng, slim = _mVariant == "slim", scale = 4, cape = CapeOf(_mCape)?.Png });

    private void PaintVariant()
    {
        foreach (var (b, v) in new[] { (btnClassic, "classic"), (btnSlim, "slim") })
        {
            bool on = v == _mVariant;
            b.BackColor = on ? "rgba(var(--pr,111,95,208),.35)" : null;
            b.SetStyle("borderColor", on ? "rgba(var(--plr,165,154,240),.35)" : null);
        }
    }

    private void OnVariant(UiEventArgs e)
    {
        _mVariant = e.Sender == btnSlim ? "slim" : "classic";
        PaintVariant();
        ShowModalPreview();
    }

    private object? ModalData()
    {
        string n = txtMName.Text.Trim();
        if (n.Length == 0 || _mPng == null) { txtMName.Focus(); return null; }
        string data = _mPng.Contains(',') ? _mPng[(_mPng.IndexOf(',') + 1)..] : _mPng;
        return _capes.Count > 0
            ? new { name = n.Length > 32 ? n[..32] : n, variant = _mVariant, data, cape = _mCape }
            : new { name = n.Length > 32 ? n[..32] : n, variant = _mVariant, data, cape = (string?)null };
    }

    private void OnMCancel(UiEventArgs e) => flyModal.Hide();
    private void OnModalClosed(UiEventArgs e) { dim.Visible = false; _mPng = null; }

    private void OnMSave(UiEventArgs e)
    {
        if (ModalData() is not { } d) return;
        flyModal.Hide();
        Post("save_skin", d);
    }

    private void OnMApply(UiEventArgs e)
    {
        if (ModalData() is not { } d) return;
        flyModal.Hide();
        Post("apply_skin", d);
    }

    private void OnDimClick(UiEventArgs e)
    {
        
    }
}

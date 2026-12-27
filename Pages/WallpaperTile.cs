using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>One wallpaper in Settings: picture (a video's frame), name, a ring when chosen, × while the mouse is on it.</summary>
public partial class WallpaperTile
{
    private bool _selected, _hover;

    /// <summary>File name; "" = the launcher's default wallpaper.</summary>
    public string WallpaperName { get; private set; } = "";
    public string? Picture { get; private set; }
    /// <summary>"r,g,b" the launcher takes from it.</summary>
    public string Accent { get; private set; } = "";

    public event Action<WallpaperTile>? Chosen, Removed;

    public void Show(string name, string label, string? picture, string accent, bool removable = true)
    {
        WallpaperName = name;
        lblName.Text = label;
        Tooltip = label;
        btnRemove.Visible = removable && name.Length > 0;
        SetPicture(picture, accent);
        Click += (_, _) => OnChoose();
    }

    public void SetPicture(string? picture, string accent)
    {
        Picture = picture;
        Accent = accent;
        pic.Image = picture;
    }

    public void SetSelected(bool on) { _selected = on; Paint(); }

    public void SetHover(bool on) { _hover = on; Paint(); }

    private void Paint()
    {
        SetStyle("boxShadow", _selected ? "0 0 0 2px var(--pl,#a59af0)" : _hover ? "0 0 0 1px rgba(255,255,255,.3)" : null);
        btnRemove.SetStyle("opacity", _hover ? "1" : null);
    }

    private void OnChoose() => Chosen?.Invoke(this);
    private void OnRemove() => Removed?.Invoke(this);
}

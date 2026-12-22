using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>A saved skin in the library: head, name, variant/cape, Apply, Delete. Clicking it previews it.</summary>
public partial class SkinItem
{
    public SavedSkin Skin { get; private set; } = null!;
    public event Action<SkinItem>? Picked, Applied, Deleted;

    public void Show(SavedSkin s, string info, bool selected)
    {
        Skin = s;
        lblName.Text = s.Name;
        lblInfo.Text = info;
        SetSelected(selected);
        Click += (_, _) => OnPick();
    }

    public void SetHead(string? png) => picHead.Image = png;

    public void SetSelected(bool on)
    {
        SetStyle("borderColor", on ? "var(--pl,#a59af0)" : null);
        BackColor = on ? "var(--tile-on,rgba(var(--pr,111,95,208),.12))" : null;
    }

    private void OnPick() => Picked?.Invoke(this);
    private void OnApply() => Applied?.Invoke(this);
    private void OnDelete() => Deleted?.Invoke(this);
}

public sealed record SavedSkin(string Id, string Name, string Variant, string Png, string? Cape);
public sealed record SkinCape(string Id, string Alias, bool Active, string Png);

using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>One mod / resource pack / shader pack of an instance, with its on/off switch.</summary>
public partial class ContentRow
{
    public ContentItem Item { get; private set; } = null!;
    public event Action<ContentRow, bool>? Toggled;

    public void Show(ContentItem item, string? icon)
    {
        Item = item;
        lblName.Text = item.Name;
        tgl.Checked = item.On;
        SetIcon(icon);
        Paint();
    }

    public void SetIcon(string? icon)
    {
        picIcon.Image = icon ?? InstanceIcons.FILE;
        picIcon.SetStyle("padding", icon == null ? "7.5px" : null);
    }

    public void Paint()
    {
        tgl.Checked = Item.On;
        lblName.ForeColor = Item.On ? null : "var(--mut,#9f9fa6)";
        picIcon.SetStyle("opacity", Item.On ? null : ".45");
    }

    public void SetLocked(bool locked) => tgl.Enabled = !locked;

    private void OnToggle(UiEventArgs e) => Toggled?.Invoke(this, tgl.Checked);
}

public sealed class ContentItem
{
    public string File { get; set; } = "";
    public string Name { get; set; } = "";
    public bool On { get; set; }
}

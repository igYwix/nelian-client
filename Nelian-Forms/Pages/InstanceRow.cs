using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>One instance in the left list: icon, name, versions, run-state dot.</summary>
public partial class InstanceRow
{
    public InstanceItem Item { get; private set; } = null!;
    public event Action<InstanceRow>? Selected;

    public void Show(InstanceItem item, bool selected, string? state)
    {
        Item = item;
        lblName.Text = item.Name;
        lblSub.Text = item.Caption;
        InstancesForm.ShowIcon(picIcon, item, 8.5);
        SetSelected(selected);
        SetState(state);
        Click += (_, _) => OnClick();
    }

    public void SetSelected(bool on)
    {
        selBar.Visible = on;
        BackColor = on ? "rgba(var(--pr,111,95,208),.16)" : null;
        ForeColor = on ? "#fff" : null;
    }

    /// <summary>"busy" (yellow), "run" (green) or nothing.</summary>
    public void SetState(string? state) =>
        dot.BackColor = state == "busy" ? "#ffc800" : state == "run" ? "#3ccf7a" : null;

    private void OnClick() => Selected?.Invoke(this);
}

/// <summary>An instance as the page shows it (from ModrinthMainBackend.LoadInstances).</summary>
public sealed record InstanceItem(string Name, string Sub, string Color, string Loader, string Label, string Mc, string Lv, string? Icon)
{
    public bool HasIcon => Icon != null && Icon.StartsWith("data:image/", StringComparison.Ordinal);
    public string Caption => string.Join(" • ", new[] { Mc, Label }.Where(s => !string.IsNullOrEmpty(s))) is { Length: > 0 } c ? c : Sub;
}

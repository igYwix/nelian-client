using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>One row of a splash panel: icon and text, optionally a checkbox, optionally an arrow button next to it.</summary>
public partial class SheetRow
{
    private bool _checkable, _locked;

    public bool Checked { get; private set; }

    /// <summary>The checkbox changed.</summary>
    public event Action? Toggled;
    /// <summary>The arrow (or the row itself when it has no checkbox).</summary>
    public event Action? MoreClicked;

    /// <param name="moreTip">The arrow's tooltip; null = no arrow.</param>
    /// <param name="check">null = no checkbox.</param>
    /// <param name="locked">The checkbox can't be changed.</param>
    public void Show(string icon, string text, string? moreTip, bool? check = null, bool locked = false)
    {
        btnRow.Icon = icon;
        btnRow.Text = text;
        btnMore.Icon = SheetIcons.Next;
        btnMore.Tooltip = moreTip ?? "";
        btnMore.Visible = moreTip != null;
        if (moreTip == null)
        {
            btnRow.Width = DesignWidth;
            picCheck.X = DesignWidth - 32;
        }
        _checkable = check != null;
        _locked = locked;
        Checked = check == true;
        picCheck.Visible = _checkable;
        picCheck.SetStyle("opacity", locked ? ".45" : null);
        Paint();
    }

    private void Paint()
    {
        if (!_checkable) return;
        picCheck.Image = Checked ? SheetIcons.CheckOn : SheetIcons.CheckOff;
        btnRow.SetStyle("opacity", Checked ? null : ".55");
    }

    private void OnRow()
    {
        if (!_checkable) { MoreClicked?.Invoke(); return; }
        if (_locked) return;
        Checked = !Checked;
        Paint();
        Toggled?.Invoke();
    }

    private void OnMore() => MoreClicked?.Invoke();
}

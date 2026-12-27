using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>One Quick Join server: icon (or first letter), address, online count; click joins, × removes.</summary>
public partial class QuickRow
{
    public QuickItem Item { get; private set; } = null!;
    private bool _wired;
    public event Action<QuickRow>? Join;
    public event Action<QuickRow>? Remove;

    public void Show(QuickItem it, string stateText, bool locked)
    {
        Item = it;
        lblAddr.Text = it.Ip;
        lblState.Text = stateText;
        bool online = it.Online == true;
        lblState.ForeColor = online ? "#7bd88f" : null;
        dot.Visible = online;
        lblState.X = online ? 68 : 56;
        bool icon = !string.IsNullOrEmpty(it.Icon);
        picIcon.Image = icon ? it.Icon : null;
        string bare = System.Text.RegularExpressions.Regex.Replace(it.Ip, "^(play|mc|www|join)\\.", "");
        lblLetter.Text = icon ? "" : (bare.Length > 0 ? bare[..1].ToUpperInvariant() : "?");
        Tooltip = it.Motd ?? "";
        SetLocked(locked);
        if (_wired) return;
        _wired = true;
        Click += (_, _) => OnJoin();
        MouseEnter += (_, _) => btnRemove.SetStyle("opacity", "1");   // × only on the row under the mouse
        MouseLeave += (_, _) => btnRemove.SetStyle("opacity", null);
    }

    public void SetLocked(bool locked) => SetStyle("opacity", locked ? ".5" : null);

    private void OnJoin() => Join?.Invoke(this);
    private void OnRemove() => Remove?.Invoke(this);

    private void OnFormLoad(UiEventArgs e)
    {
        
    }
}

public sealed record QuickItem(string Ip, string? Icon, bool? Online, int Players, int MaxPlayers, string? Motd);

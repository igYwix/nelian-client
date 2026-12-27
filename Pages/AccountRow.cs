using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>One account in the Accounts list (a UserControl: the same row for every account, added in code).</summary>
public partial class AccountRow
{
    // Design positions (right-anchored): trash 30 wide at 1000, Sign in 84 wide 6 px left of it.
    private const int RowWidth = 1044, Pad = 14, Gap = 6, LoginWidth = 84, TrashWidth = 30, ConfirmWidth = 92;
    private int _confirmTok;

    public AccountItem Item { get; private set; } = new("", "", false, "", false);
    public bool Confirming { get; private set; }

    public event Action<AccountRow>? LoginClicked;
    public event Action<AccountRow>? RemoveClicked;
    public event Action<AccountRow>? ConfirmStarted;

    public void Show(AccountItem item, bool first)
    {
        Item = item;
        lblName.Text = item.Name;
        lblKind.Text = Application.Translate(item.Offline ? "@AccountManager.OfflineAccount" : "@AccountManager.MicrosoftAccount");
        lblLast.Visible = item.Active;
        picHead.Image = "https://mc-heads.net/avatar/" + Uri.EscapeDataString(item.HeadKey) + "/64";
        picBadge.Image = item.Offline ? AccountIcons.OFF : AccountIcons.MS;
        if (!first) SetStyle("borderTop", "1px solid rgba(255,255,255,.055)");
        // the last used account's Sign in is the accent button
        if (item.Active)
        {
            btnLogin.BackColor = "rgba(var(--pr,111,95,208),.85)";
            btnLogin.SetStyle("borderColor", "rgba(255,255,255,.12)");
        }
    }

    /// <summary>While some account signs in every control is locked; the one signing in shows dots.</summary>
    public void SetBusy(bool busy, bool here)
    {
        btnLogin.Enabled = !busy || here;
        btnRemove.Enabled = !busy;
        btnLogin.SetStyle("opacity", busy && !here ? ".4" : null);
        btnRemove.SetStyle("opacity", busy ? ".4" : null);
        btnLogin.SetStyle("pointerEvents", busy ? "none" : null);
        btnLogin.Text = busy && here ? "•••" : Application.Translate("@AccountManager.SignIn");
        if (busy) ResetConfirm();
    }

    private void OnLogin() 
    {
        LoginClicked?.Invoke(this);
    }

    // Removing asks once: the first click turns the trash button into a red "Remove?" pill, a second click
    // (within 4 s) removes. Clicking another row's trash cancels it.
    private async void OnRemove()
    {
        if (Confirming) { ResetConfirm(); RemoveClicked?.Invoke(this); return; }
        ConfirmStarted?.Invoke(this);
        Confirming = true;
        btnRemove.Text = Application.Translate("@AccountManager.RemoveConfirm");
        btnRemove.Icon = AccountIcons.TRASH_RED;
        btnRemove.Width = ConfirmWidth;
        btnRemove.X = RowWidth - Pad - ConfirmWidth;
        btnRemove.SetStyle("padding", "0 12px 0 10px");
        btnRemove.BackColor = "rgba(229,72,77,.12)";
        btnRemove.SetStyle("borderColor", "rgba(229,72,77,.25)");
        btnLogin.X = RowWidth - Pad - ConfirmWidth - Gap - LoginWidth;
        int tok = ++_confirmTok;
        await Task.Delay(4000);
        if (tok == _confirmTok) ResetConfirm();
    }

    public void ResetConfirm()
    {
        if (!Confirming) return;
        Confirming = false;
        _confirmTok++;
        btnRemove.Text = "";
        btnRemove.Icon = AccountIcons.TRASH;
        btnRemove.Width = TrashWidth;
        btnRemove.X = RowWidth - Pad - TrashWidth;
        btnRemove.SetStyle("padding", null);
        btnRemove.BackColor = null;
        btnRemove.SetStyle("borderColor", null);
        btnLogin.X = RowWidth - Pad - TrashWidth - Gap - LoginWidth;
    }

    private void OnFormLoad(UiEventArgs e)
    {
        
    }
}

public sealed record AccountItem(string Identifier, string Name, bool Offline, string HeadKey, bool Active);

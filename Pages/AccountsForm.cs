using System.Text.RegularExpressions;
using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// The Accounts page, made with Nelian.Forms. Only the UI: signing in, auto-login, the Microsoft window and the
/// offline accounts file stay in AccountManagerbackend, which drives this form.
/// </summary>
public partial class AccountsForm
{
    private static readonly Regex ValidName = new("^[A-Za-z0-9_]{3,16}$");
    private readonly List<AccountRow> _rows = new();
    private int _rowSeq;
    private string? _busyKey;

    public event Action<AccountItem>? LoginRequested;
    public event Action<AccountItem>? RemoveRequested;
    public event Action? AddMicrosoftRequested;
    public event Action<string>? AddOfflineRequested;

    private string _shownKey = "";

    /// <summary>Shows the accounts in two groups (Microsoft, then offline), like the old page.</summary>
    public void SetAccounts(IReadOnlyList<AccountItem> items)
    {
        // sent on every visit: the same list stays as it is
        string key = Application.Language + "|" + string.Join("|", items);
        if (key == _shownKey) { foreach (var r in _rows) r.ResetConfirm(); return; }
        _shownKey = key;
        grpMs.Controls.Clear();
        grpOff.Controls.Clear();
        _rows.Clear();
        int ms = 0, off = 0;
        foreach (var item in items)
        {
            var row = new AccountRow("acc" + ++_rowSeq);
            row.Show(item, item.Offline ? off++ == 0 : ms++ == 0);
            row.LoginClicked += r => { SetBusy(true, r.Item.Identifier); LoginRequested?.Invoke(r.Item); };
            row.RemoveClicked += r => RemoveRequested?.Invoke(r.Item);
            row.ConfirmStarted += r => { foreach (var o in _rows) if (o != r) o.ResetConfirm(); };
            (item.Offline ? grpOff : grpMs).Controls.Add(row);
            row.SetBusy(_busyKey != null, _busyKey == item.Identifier);
            _rows.Add(row);
        }
        hdrMs.Visible = grpMs.Visible = ms > 0;
        hdrOff.Visible = grpOff.Visible = off > 0;
        lblMsN.Text = ms.ToString();
        lblOffN.Text = off.ToString();
        // without Microsoft accounts the offline group is the first one: no gap above it
        hdrOff.SetStyle("margin", ms > 0 ? null : "0 2px 8px");
        empty.Visible = items.Count == 0;
    }

    /// <summary>Signing in: rows locked, the one signing in (key; "add" = the + button) shows dots.</summary>
    public void SetBusy(bool on, string? key = null)
    {
        _busyKey = on ? key ?? "" : null;
        bool adding = on && key == "add";
        btnAdd.Enabled = btnAdd2.Enabled = !on;
        btnAdd.Icon = adding ? null : AccountIcons.PLUS;
        btnAdd.Text = adding ? "•••" : "";
        btnAdd.SetStyle("opacity", on && !adding ? ".4" : null);
        foreach (var r in _rows) r.SetBusy(on, on && r.Item.Identifier == key);
    }

    private void OnAddMicrosoft(UiEventArgs e)
    {
        flyAdd.Hide();
        SetBusy(true, "add");
        AddMicrosoftRequested?.Invoke();
    }

    private void OnAddOffline(UiEventArgs e)
    {
        flyAdd.Hide();
        txtOffline.Text = "";
        OfflineHint(false);
        btnOffOk.Enabled = false;
        dim.Visible = true;
        flyOffline.ShowAt(null, "center");
        txtOffline.Focus();
    }

    private void OfflineHint(bool bad)
    {
        lblOffHint.Text = Application.Translate(bad ? "@AccountManager.InvalidUsername" : "@AccountManager.UsernameHint");
        lblOffHint.ForeColor = bad ? "#ff8a80" : null;
        txtOffline.SetStyle("borderColor", bad ? "rgba(229,72,77,.7)" : null);
    }

    private void OnOfflineText(UiEventArgs e)
    {
        string u = txtOffline.Text.Trim();
        OfflineHint(u.Length > 0 && Regex.IsMatch(u, "[^A-Za-z0-9_]"));
        btnOffOk.Enabled = u.Length > 0;
    }

    private void OnOfflineCancel(UiEventArgs e) => flyOffline.Hide();

    private void OnOfflineClosed(UiEventArgs e) => dim.Visible = false;

    private void OnOfflineOk(UiEventArgs e)
    {
        string u = txtOffline.Text.Trim();
        if (u.Length == 0) { txtOffline.Focus(); return; }
        if (!ValidName.IsMatch(u)) { OfflineHint(true); txtOffline.Focus(); return; }
        flyOffline.Hide();
        dim.Visible = false;
        AddOfflineRequested?.Invoke(u);
    }

    private void OnAdd2Click(UiEventArgs e)
    {
        
    }

    private void OnAddClick(UiEventArgs e)
    {
        
    }
}

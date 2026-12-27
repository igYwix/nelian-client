using Nelian.Forms;
using Nelian.Services.UpdateService;

namespace Nelian.Pages;

/// <summary>One line of the update question; its notes (newest first) open with the row's arrow.</summary>
internal sealed record UpdateLine(string Key, string Text, IReadOnlyList<Changelog.Entry> Notes);

/// <summary>
/// The update question on the splash: one checkbox row per update, and a second view with a version's changelog.
/// The answer is the keys of the checked rows, or null for "Later" / "Exit".
/// </summary>
public partial class UpdatePanel : ISheetPanel<HashSet<string>?>
{
    private const int QuestionWidth = 460, NotesWidth = 560;
    private readonly TaskCompletionSource<HashSet<string>?> _answer = new(TaskCreationOptions.RunContinuationsAsynchronously);
    private readonly Dictionary<string, SheetRow> _rows = new();
    private bool _force, _reading;   // _reading: the changelog view is open
    private int _seq;

    Task<HashSet<string>?> ISheetPanel<HashSet<string>?>.Answer => _answer.Task;
    public event Action<int>? Resized;

    /// <param name="force">The launcher can't be used without its update: that row can't be unchecked, "no" closes the launcher.</param>
    internal void Show(IReadOnlyList<UpdateLine> lines, bool force, string? warning)
    {
        _force = force;
        string T(string key) => Application.Translate("@" + key);
        picLogo.Image = SheetIcons.Logo;
        btnBack.Icon = SheetIcons.Back;
        lblTitle.Text = T(force ? "Update.ForceTitle" : "Update.Title");
        lblSub.Text = T(force ? "Update.ForceSub" : "Update.Sub");
        lblWarn.Visible = warning != null;
        lblWarn.Text = warning ?? "";
        lblQuestion.Text = T(force ? "Update.ForceQuestion" : "Update.Question");
        btnYes.Text = T(force ? "Update.Download" : "Update.Install");
        btnNo.Text = T(force ? "Update.Exit" : "Update.Later");
        foreach (var line in lines)
        {
            var row = new SheetRow("upd" + ++_seq);
            row.Show(SheetIcons.Download, line.Text, line.Notes.Count > 0 ? T("Update.WhatsNew") : null, check: true, locked: force && line.Key == "launcher");
            row.Toggled += () => btnYes.Enabled = _rows.Values.Any(r => r.Checked);
            row.MoreClicked += () => ShowNotes(line);
            _rows[line.Key] = row;
            rows.Controls.Add(row);
        }
    }

    public void Opened() => btnYes.Focus();

    public void OnKey(string key, bool onButton)
    {
        if (_reading) { if (key is "Escape" or "Backspace") OnBack(); }
        else if (key == "Escape" && !_force) OnNo();
        else if (key == "Enter" && !onButton) OnYes();
    }

    private void OnYes()
    {
        var chosen = _rows.Where(r => r.Value.Checked).Select(r => r.Key).ToHashSet();
        if (chosen.Count > 0) _answer.TrySetResult(chosen);
    }

    private void OnNo() => _answer.TrySetResult(null);

    // ------------------------------------------------------------------ changelog view

    private void ShowNotes(UpdateLine line)
    {
        bool one = line.Notes.Count == 1;
        lblViewTitle.Text = line.Text;
        lblViewSub.Text = Application.Translate("@Update.WhatsNew") + (one && line.Notes[0].date.Length > 0 ? " · " + line.Notes[0].date : "");
        list.Controls.Clear();
        foreach (var entry in line.Notes)
        {
            // several versions (a launcher that skipped some): each gets its own heading
            if (!one) Add("**v" + entry.version + "**  " + entry.date, 13, "rgba(255,255,255,.62)", list.Controls.Count > 0 ? 20 : 0);
            foreach (var section in entry.sections)
            {
                if (section.title.Length > 0) Add(section.title, 10, "rgba(255,255,255,.4)", list.Controls.Count > 0 ? 14 : 0).FontBold = true;
                foreach (var item in section.items)
                {
                    var l = Add((item.title.Length > 0 ? "**" + item.title + ":** " : "") + item.text, 12, "rgba(255,255,255,.62)", 7);
                    l.SetStyle("lineHeight", "1.55");
                    l.SetStyle("paddingLeft", "13px");
                    l.SetStyle("background", "radial-gradient(circle at 2px 9px,rgba(255,255,255,.35) 2px,transparent 2.5px)");
                    l.SetStyle("userSelect", "text");
                }
            }
        }
        main.Visible = false;
        notes.Visible = _reading = true;
        Resized?.Invoke(NotesWidth);
        btnBack.Focus();
    }

    private Label Add(string text, int size, string color, int gap)
    {
        var l = new Label("upn" + ++_seq) { Text = text, Markup = true, FontSize = size, ForeColor = color };
        l.SetStyle("marginTop", gap + "px");
        l.SetStyle("flex", "none");
        list.Controls.Add(l);
        return l;
    }

    private void OnBack()
    {
        notes.Visible = _reading = false;
        main.Visible = true;
        Resized?.Invoke(QuestionWidth);
        btnYes.Focus();
    }
}

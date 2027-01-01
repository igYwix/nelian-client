using System.Text;
using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// The log window's content, made with Nelian.Forms (port of the old HTML LogViewer page): level filter
/// (All / Errors / Warnings with counts), search, Folder / latest.log / Export / Copy, the lines in a RichTextBox
/// (coloured by level, sticks to the bottom only while you are at the end) and the line count. LogViewer keeps
/// the window itself and feeds the lines.
/// </summary>
public partial class LogsForm
{
    private const int MaxLines = 5000;
    private enum Lv { None, Error, Warn, Cml, Debug }
    private readonly List<(string Text, Lv Level)> _lines = new();
    private Lv? _filter;            // null = all
    private string _q = "";
    private int _searchTok;

    public event Action? FolderRequested, LatestRequested;
    public event Action<string>? ExportRequested;

    private void OnLoad()
    {
        rtb.MaxLines = MaxLines;
        PaintFilter();
        Refresh();

    }

    // the old page's cls(): launcher tags and Minecraft's [thread/LEVEL]
    private static Lv LevelOf(string l) =>
        l.Contains("[ERROR]") || l.Contains("[MC-ERR]") || l.Contains("/ERROR]") || l.Contains("/FATAL]") ? Lv.Error
        : l.Contains("[WARN]") || l.Contains("/WARN]") ? Lv.Warn
        : l.Contains("[CML]") ? Lv.Cml
        : l.Contains("[DEBUG]") ? Lv.Debug : Lv.None;

    private static string? ColorOf(Lv l) => l switch
    {
        Lv.Error => "#ff99a4",
        Lv.Warn => "#f5c46b",
        Lv.Cml => "#7dd3fc",
        Lv.Debug => "rgba(255,255,255,.45)",
        _ => null
    };

    private bool Shown((string Text, Lv Level) l) =>
        (_filter == null || l.Level == _filter) && (_q.Length == 0 || l.Text.Contains(_q, StringComparison.OrdinalIgnoreCase));

    /// <summary>Everything so far (when the window opens).</summary>
    public void SetHistory(IEnumerable<string> lines)
    {
        _lines.Clear();
        Add(lines, false);
        Refresh();
    }

    /// <summary>The texts with a count in them; the form translates its plain "@key" texts itself.</summary>
    public void OnLanguageChanged() => PaintCounts();

    /// <summary>New lines (LogViewer flushes them every 150 ms while the window is shown).</summary>
    public void Append(IEnumerable<string> lines) => Add(lines, true);

    private void Add(IEnumerable<string> lines, bool show)
    {
        var added = new List<(string, Lv)>();
        foreach (var raw in lines)
            foreach (var l in raw.Replace("\r", "").Split('\n'))
                added.Add((l, LevelOf(l)));
        _lines.AddRange(added);
        if (_lines.Count > MaxLines) _lines.RemoveRange(0, _lines.Count - MaxLines);
        if (!show) return;
        Write(added.Where(Shown));
        PaintCounts();
    }

    // consecutive lines of one level are one coloured run: few messages even for a burst of lines
    private void Write(IEnumerable<(string Text, Lv Level)> lines)
    {
        var sb = new StringBuilder();
        Lv? cur = null;
        void FlushRun() { if (sb.Length > 0) rtb.AppendText(sb.ToString(), ColorOf(cur ?? Lv.None)); sb.Clear(); }
        foreach (var (t, lv) in lines)
        {
            if (cur != lv) { FlushRun(); cur = lv; }
            sb.Append(t).Append('\n');
        }
        FlushRun();
    }

    private void Refresh()
    {
        rtb.Clear();
        Write(_lines.Where(Shown));
        PaintCounts();
    }

    private void PaintCounts()
    {
        int e = _lines.Count(l => l.Level == Lv.Error), w = _lines.Count(l => l.Level == Lv.Warn);
        btnErr.Text = Application.Translate("@logs.errors") + (e > 0 ? "  " + e : "");
        btnWarn.Text = Application.Translate("@logs.warnings") + (w > 0 ? "  " + w : "");
        int shown = _lines.Count(Shown);
        lblLines.Text = Application.Translate("@logs.lines").Replace("{0}", shown.ToString("N0"));
        lblEmpty.Visible = shown == 0;
        lblEmpty.Text = Application.Translate(_lines.Count == 0 ? "@logs.empty" : "@logs.nomatch");
        btnCopy.Enabled = btnExport.Enabled = shown > 0;
    }

    private void PaintFilter()
    {
        foreach (var (b, f) in new[] { (btnAll, (Lv?)null), (btnErr, Lv.Error), (btnWarn, Lv.Warn) })
        {
            bool on = f == _filter;
            b.ForeColor = on ? "#fff" : null;
            b.BackColor = on ? "rgba(255,255,255,.12)" : null;
        }
        btnErr.SetStyle("color", _filter == Lv.Error ? "#ff99a4" : null);
        btnWarn.SetStyle("color", _filter == Lv.Warn ? "#f5c46b" : null);
    }

    private void OnFilter(UiEventArgs e)
    {
        Lv? f = e.Sender == btnErr ? Lv.Error : e.Sender == btnWarn ? Lv.Warn : null;
        if (f == _filter) return;
        _filter = f;
        PaintFilter();
        Refresh();
    }

    private async void OnSearch(UiEventArgs e)
    {
        int tok = ++_searchTok;
        await Task.Delay(120);
        if (tok != _searchTok) return;
        _q = txtSearch.Text.Trim();
        Refresh();
    }

    private string ShownText() => string.Join("\n", _lines.Where(Shown).Select(l => l.Text));

    private void OnFolder(UiEventArgs e) => FolderRequested?.Invoke();
    private void OnLatest(UiEventArgs e) => LatestRequested?.Invoke();
    private void OnExport(UiEventArgs e) => ExportRequested?.Invoke(ShownText());

    private async void OnCopy(UiEventArgs e)
    {
        Clipboard.SetText(ShownText());
        btnCopy.Tooltip = Application.Translate("@logs.coppied");
        btnCopy.Text = btnCopy.Tooltip;
        // Yea i didn't do this earlier cuz i was lazy, better ux for the logview hoorayy!!
        // Also no more log bullshit :D
        btnCopy.Enabled = false;
        await Task.Delay(1500);
        btnCopy.Tooltip = btnCopy.Text = "@logs.copy"; // the key, not its translation: it follows a language change
        btnCopy.Enabled = true;
    }

    private void OnRtbTextChanged(UiEventArgs e)
    {
        
    }

    private void OnBarClick(UiEventArgs e)
    {
        
    }
}

using Nelian.Forms;

namespace Nelian.Pages;

internal enum CrashAnswer { Wait, Show, Stop }

/// <summary>
/// The question on the splash when a game crashed or hangs but its window stayed (GameWatchdog): wait for it, show its
/// window again or force stop. The row opens the crash report (or the game's last lines) in the same panel.
/// </summary>
public partial class CrashPanel : ISheetPanel<CrashAnswer?>
{
    private const int QuestionWidth = 560, LogWidth = 760;
    private readonly TaskCompletionSource<CrashAnswer?> _answer = new(TaskCreationOptions.RunContinuationsAsynchronously);
    private string _text = "";
    private bool _reading;   // the log view is open

    Task<CrashAnswer?> ISheetPanel<CrashAnswer?>.Answer => _answer.Task;
    public event Action<int>? Resized;

    /// <param name="text">What happened and what the launcher did.</param>
    /// <param name="waitText">What waiting does.</param>
    /// <param name="hidden">The game's window is hidden, so it can be shown again.</param>
    /// <param name="logTitle">The crash report's file name or "Game log".</param>
    public void Show(string title, string text, string waitText, bool hidden, string logTitle, string logText)
    {
        _text = logText;
        picWarn.Image = SheetIcons.Warning;
        btnBack.Icon = SheetIcons.Back;
        lblTitle.Text = title;
        lblText.Text = text;
        lblWaitText.Text = waitText;
        btnShow.Visible = optShow.Visible = hidden;
        lblViewTitle.Text = logTitle;
        lblViewSub.Text = Application.Translate("@Crash.Redacted");
        string view = Application.Translate("@Crash.ViewLogs");
        var row = new SheetRow("crashRow");
        row.Show(SheetIcons.Document, view, view);
        row.MoreClicked += ShowLog;
        rows.Controls.Add(row);
    }

    public void Opened() => btnWait.Focus();

    public void OnKey(string key, bool onButton)
    {
        if (_reading) { if (key is "Escape" or "Backspace") OnBack(); }
        else if (key == "Escape") OnWait();
    }

    private void OnWait() => _answer.TrySetResult(CrashAnswer.Wait);
    private void OnShow() => _answer.TrySetResult(CrashAnswer.Show);
    private void OnStop() => _answer.TrySetResult(CrashAnswer.Stop);
    private void OnCopy() => Clipboard.SetText(_text);

    private void ShowLog()
    {
        rtbLog.Text = _text;
        main.Visible = false;
        log.Visible = _reading = true;
        Resized?.Invoke(LogWidth);
        btnBack.Focus();
    }

    private void OnBack()
    {
        log.Visible = _reading = false;
        main.Visible = true;
        Resized?.Invoke(QuestionWidth);
        btnWait.Focus();
    }
}

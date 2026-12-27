using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// One card of <see cref="CardStack"/> (the old pages' .dlk): title and one line of text, in four looks: "info" (text
/// only: launching the game), "run" (spinner, percentage and bar: a download), "ok" and "err" (round mark).
/// </summary>
public partial class ToastCard
{
    public void Show(string state, string title, string text, int pct)
    {
        // The launch card ends with the step "Launching...", the same words as its title: one line then.
        bool info = state == "info", run = state == "run", one = text.Length == 0 || text == title;
        ring.Visible = run;
        lblMark.Visible = state is "ok" or "err";
        lblMark.Text = state == "ok" ? "✓" : "!";
        lblMark.BackColor = state == "ok" ? "#6ccb5f" : "#ff99a4";
        bar.Visible = run;
        if (run) bar.Value = Math.Clamp(pct, 0, 100);
        Height = run ? 72 : 61;

        lblTitle.X = lblText.X = info ? 14 : 50;
        lblTitle.Width = lblText.Width = info ? 310 : 274;
        lblTitle.Y = one && !run ? 21 : 12;
        lblTitle.Text = title;
        lblText.Visible = !one;
        lblText.Text = run ? text + "  " + Math.Clamp(pct, 0, 100) + "%" : text;
    }

    /// <summary>Slides 8 px down while it fades in, and back up when it goes (the schema's transition).</summary>
    public void SetShown(bool on)
    {
        SetStyle("opacity", on ? "1" : "0");
        SetStyle("transform", on ? "none" : "translateY(-8px)");
    }

    private void OnFormLoad(UiEventArgs e)
    {
        
    }
}

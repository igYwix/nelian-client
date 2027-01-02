using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// One card of <see cref="CardsForm"/>: title and text, in five looks: "info" and "note" (text only: launching the game,
/// a hint), "run" (spinner, percentage and bar), "ok" and "err" (round mark). Without a title the text stands alone.
/// </summary>
public partial class ToastCard
{
    public void Show(string state, string title, string text, int pct)
    {
        bool run = state == "run", mark = state is "ok" or "err", plain = !run && !mark;
        // The launch card ends with the step "Launching...", the same words as its title: one line then.
        if (title.Length == 0 || text == title) (title, text) = ("", text.Length > 0 ? text : title);
        else if (text.Length == 0) (title, text) = ("", title);
        bool one = title.Length == 0;

        ring.Visible = bar.Visible = lblPct.Visible = run;
        lblMark.Visible = mark;
        lblMark.Text = state == "ok" ? "✓" : "!";
        lblMark.BackColor = state == "ok" ? "#6ccb5f" : "#ff99a4";
        if (run)
        {
            bar.Value = Math.Clamp(pct, 0, 100);
            lblPct.Text = bar.Value + "%";
        }

        lblTitle.Visible = !one;
        lblTitle.Text = title;
        lblText.Text = text;
        lblTitle.X = lblText.X = plain ? 14 : 50;
        lblText.Width = plain ? 310 : 274;
        lblTitle.Width = plain ? 310 : run ? 222 : 274;

        // The text is the one control that takes up room, so the card grows with a message of several lines. Running
        // steps stay one line: the card must not jump with every file name.
        lblText.Y = one ? 21 : 31;
        lblText.SetStyle("whiteSpace", run || state == "info" ? "nowrap" : "pre-line");
        lblText.SetStyle("color", one ? "#fff" : null);
        Height = run ? 72 : 61;   // at least; "minHeight: fit-content" in the schema lets it grow
        SetStyle("paddingBottom", one ? "42px" : "45px");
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

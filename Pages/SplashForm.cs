using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// The splash, made with Nelian.Forms: the logo, one line of status text and the progress line at the bottom, and a
/// panel ("sheet") that grows out of the logo for questions. Only the UI: the startup work is in
/// <see cref="Nelian.Splash"/>; Platform/SplashScreen.cs puts this form in the window and opens the panels.
/// </summary>
public partial class SplashForm
{
    private void OnLoad()
    {
        // The schema's picture, status text and 40% line are only there to be seen in the designer dont edit em they wont change anything
        logo.Image = sheetLogo.Image = SheetIcons.Logo;
        //me when setstatus boii im so tuff 6767(im sorry)
        SetStatus("");
        barFill.SetStyle("transform", "scaleX(0)");   // at once, without SetProgress's glide
        KeyDown += (_, e) => Key?.Invoke(e.Key, e.Target is { Length: > 0 } id && Controls[id] is Button);
        if (Helper.BuildInfo.isbeta) 
        {
            Services.LogService.Logger.LogInfo("Smells like.. beta?");
        }
    }

    /// <summary>A key pressed anywhere; true = a button has the focus.</summary>
    public event Action<string, bool>? Key;

    public void SetStatus(string text) => lblStatus.Text = text;

    private int _percent;

    /// <summary>
    /// The line glides to the new value. It is scaled, not made wider (see "the panel" below), so it keeps moving evenly
    /// while the pages load. Back to a smaller value (a new download) it jumps instead of running backwards.
    /// </summary>
    public void SetProgress(int percent)
    {
        percent = Math.Clamp(percent, 0, 100);
        barFill.SetStyle("transition", percent < _percent ? "none" : "transform .5s cubic-bezier(.25,.6,.35,1)");
        barFill.SetStyle("transform", FormattableString.Invariant($"scaleX({percent / 100.0:0.##})"));
        _percent = percent;
    }

    // ------------------------------------------------------------------ the panel
    //
    // Only "transform" and "opacity" move: the graphics card does those by itself, so the panel stays smooth while the
    // launcher's pages load behind the splash. Animating the width, the height or the shadow makes the page lay out and
    // paint every frame. sheetBack is the panel's background; it has its final size from the start and is only scaled.

    private const string Ease = "cubic-bezier(.32,.72,0,1)", Recolor = "background-color .45s ease";
    private const double LogoSize = 120;
    private Size _size;

    private static string Scale(double x, double y) => FormattableString.Invariant($"scale({x:0.####},{y:0.####})");

    /// <summary>The background, squeezed onto the logo.</summary>
    private string BackOnLogo => Scale(LogoSize / _size.Width, LogoSize / _size.Height);

    /// <summary>The content at the logo's width: it never sticks out of the background while both grow.</summary>
    private string ContentOnLogo => Scale(LogoSize / _size.Width, LogoSize / _size.Width);

    private void SetSize(Size size)
    {
        _size = size;
        sheet.Width = sheetBack.Width = size.Width;
        sheet.Height = sheetBack.Height = size.Height;
    }

    private static void Move(Control c, string transition, string opacity, string transform)
    {
        c.SetStyle("transition", transition);
        c.SetStyle("opacity", opacity);
        c.SetStyle("transform", transform);
    }

    public void AddToSheet(UserControl content)
    {
        content.SetStyle("opacity", "0");
        content.SetStyle("maxWidth", "none");   // a stack's children are at most as wide as it is; this one sets the panel's size
        sheet.Controls.Add(content);
    }

    /// <summary>
    /// Opens the panel. It starts exactly on top of the logo (same picture, no background) and grows to the size of
    /// <paramref name="content"/> while its background and content fade in.
    /// </summary>
    /// <param name="measure">The content's size on screen; asking for it also makes the page lay out what was set before.</param>
    public async Task OpenSheetAsync(UserControl content, Func<Task<Size>> measure)
    {
        sheetLogo.SetStyle("opacity", "0");
        sheetBack.SetStyle("opacity", "0");
        sheet.Visible = true;
        SetSize(await measure());
        // Drawn once, too faint to see, while the logo stands still: the graphics card needs up to 0.2 s for the first
        // drawing of the panel and its shadow, and that would be a hitch right at the start of the animation.
        Move(sheetBack, "none", ".01", "none");
        Move(content, "none", ".01", "none");
        await measure();
        await Task.Delay(130);

        Move(sheetBack, "none", ".01", BackOnLogo);
        Move(sheetLogo, "none", "1", "none");
        Move(content, "none", ".01", ContentOnLogo);
        logo.SetStyle("opacity", "0");
        await measure();

        Move(sheetBack, $"transform .72s {Ease},opacity .15s linear,{Recolor}", "1", "none");
        Move(sheetLogo, "opacity .2s linear,transform .3s ease-out", "0", "scale(1.7)");
        Move(content, $"transform .72s {Ease},opacity .3s linear .08s", "1", "none");
        await Task.Delay(720);
    }

    /// <summary>Grows or shrinks the open panel to its changed content.</summary>
    public async Task FitSheetAsync(UserControl content, Func<Task<Size>> measure)
    {
        content.SetStyle("transition", "none");
        content.SetStyle("opacity", "0");
        var old = _size;
        SetSize(await measure());
        Move(sheetBack, Recolor, "1", Scale((double)old.Width / _size.Width, (double)old.Height / _size.Height));
        await measure();
        Move(sheetBack, $"transform .42s {Ease},{Recolor}", "1", "none");
        Move(content, "opacity .25s linear .06s", "1", "none");
    }

    /// <summary>Shrinks the panel back into the logo and removes its content.</summary>
    public async Task CloseSheetAsync(UserControl content)
    {
        Move(sheetBack, $"transform .56s {Ease},opacity .3s linear .12s", "0", BackOnLogo);
        Move(sheetLogo, $"opacity .3s linear .08s,transform .5s {Ease} .06s", "1", "none");
        Move(content, $"transform .56s {Ease},opacity .1s linear", "0", ContentOnLogo);
        SetBackground(null);
        await Task.Delay(580);
        logo.SetStyle("opacity", null);
        sheet.Visible = false;
        sheet.Controls.Remove(content);
        SetSheetColor(null);
    }

    /// <summary>The panel's colour ("r,g,b"); null = the launcher's bar colour.</summary>
    public void SetSheetColor(string? rgb) => sheetBack.SetStyle("background", rgb == null ? null : "rgb(" + rgb + ")");

    // two pictures, so one fades into the other
    private bool _backB;

    /// <summary>A picture behind the panel (quick setup: the chosen wallpaper, already blurred); null = none.</summary>
    public void SetBackground(string? image)
    {
        var (show, hide) = _backB ? (picBackA, picBackB) : (picBackB, picBackA);
        if (image != null)
        {
            show.Image = image;
            show.SetStyle("opacity", "1");
            _backB = !_backB;
        }
        else picBackA.SetStyle("opacity", null);
        hide.SetStyle("opacity", null);
        if (image == null) picBackB.SetStyle("opacity", null);
    }

    private void OnStageClick(UiEventArgs e)
    {
        //miss click 
    }

    private void OnPicBackBClick(UiEventArgs e)
    {
        //miss click
    }

    private void OnPicBackAClick(UiEventArgs e)
    {
        //miss click
    }
}

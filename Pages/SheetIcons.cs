namespace Nelian.Pages;

/// <summary>Icons of the splash panels (update question, crash, quick setup).</summary>
internal static class SheetIcons
{
    public const string Logo = "/app/splash-logo.png";   // served by the launcher (the santa hat one in December)

    private static string Line(string color, string width, string body) =>
        "data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='" + color +
        "' stroke-width='" + width + "' stroke-linecap='round' stroke-linejoin='round'>" + body + "</svg>";

    private const string Soft = "rgba%28255,255,255,.7%29";

    public static readonly string Download = Line(Soft, "1.8", "<path d='M12 4v11M7 10.5l5 5 5-5M5 20h14'/>");
    public static readonly string Document = Line(Soft, "1.8", "<path d='M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z'/><path d='M14 3v5h5M9 13h6M9 17h4'/>");
    /// <summary>The watchdog's picture: Resources/icon_warning.png when the build has it, otherwise a triangle.</summary>
    public static readonly string Warning = Nelian.Platform.AppAssets.Get("icon_warning.png") != null ? "/app/icon_warning.png"
        : Line("%23ff8a80", "1.8", "<path d='M12 4 2.8 19.5h18.4z'/><path d='M12 10v4.5M12 17.2v.1'/>");
    public static readonly string Next = Line(Soft, "2", "<path d='M9 6l6 6-6 6'/>");
    public static readonly string Back = Line("%23ddd", "2", "<path d='M15 6l-6 6 6 6'/>");
    public static readonly string Plus = Line(Soft, "1.8", "<path d='M12 5v14M5 12h14'/>");

    public const string CheckOn = "data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 18 18' fill='none'><rect width='18' height='18' rx='6' fill='%23fff'/><path d='M5.5 9.25l2.25 2.25 4.75-4.75' stroke='%23000' stroke-width='1.5' stroke-linecap='round' stroke-linejoin='round'/></svg>";
    public const string CheckOff = "data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 18 18' fill='none'><rect x='.75' y='.75' width='16.5' height='16.5' rx='5.25' stroke='rgba%28255,255,255,.45%29' stroke-width='1.5'/></svg>";

    // the ring stays, the tick draws itself once
    public const string Done = "data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 52 52' fill='none' stroke='%23fff' stroke-width='2.2' stroke-linecap='round' stroke-linejoin='round'><style>path{stroke-dasharray:40;stroke-dashoffset:40;animation:d .6s cubic-bezier(.32,.72,0,1) .25s forwards}@keyframes d{to{stroke-dashoffset:0}}</style><circle cx='26' cy='26' r='24' stroke='rgba%28255,255,255,.2%29'/><path d='M15.5 27l7 7 14-15'/></svg>";
}

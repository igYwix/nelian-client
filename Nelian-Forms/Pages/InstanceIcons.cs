namespace Nelian.Pages;

/// <summary>Icons of the Instances page (SVG data URIs: no icon font, so they also draw on macOS/Linux).</summary>
internal static class InstanceIcons
{
    public const string FILE = "data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='%23666' stroke-width='1.8' stroke-linecap='round' stroke-linejoin='round'><path d='M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z'/><path d='M14 3v5h5'/></svg>";
    public const string IMG = "data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='%23ddd' stroke-width='1.8' stroke-linecap='round' stroke-linejoin='round'><rect x='3' y='4' width='18' height='16' rx='2'/><circle cx='9' cy='10' r='1.8'/><path d='M21 16l-5-5-9 9'/></svg>";
    private const string CubePath = "<path d='M21 8l-9-5-9 5v8l9 5 9-5V8z'/><path d='M3.3 7.5L12 12.5l8.7-5M12 22V12.5'/>";

    /// <summary>The loader-coloured cube shown when an instance has no picture of its own.</summary>
    public static string Cube(string color) => "data:image/svg+xml;utf8," + Uri.EscapeDataString(
        "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='" + color + "' stroke-width='1.8' stroke-linecap='round' stroke-linejoin='round'>" + CubePath + "</svg>");
}

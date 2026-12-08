using System.Runtime.InteropServices;

namespace Nelian.Platform
{
    /// <summary>
    /// WebKitGTK workarounds, applied before GTK/WebKit start. On Arch + Wayland (Hyprland) the window stayed
    /// blank white; GDK_BACKEND=x11 (XWayland) + WEBKIT_DISABLE_DMABUF_RENDERER=1 fixed it.
    /// A value the user already set is kept; NELIAN_WAYLAND=1 keeps the native Wayland backend.
    /// The variables go through libc setenv: on Unix Environment.SetEnvironmentVariable only changes .NET's
    /// own copy, which GTK and WebKit's web process never see. (That copy is also what Process.Start passes on,
    /// so the game does not inherit these.)
    /// </summary>
    internal static class LinuxWebView
    {
        [DllImport("libc", SetLastError = true)]
        private static extern int setenv(string name, string value, int overwrite);

        public static void Apply()
        {
            if (!OperatingSystem.IsLinux())
                return;

            try
            {
                // overwrite = 0: never replace what the user set
                setenv("WEBKIT_DISABLE_DMABUF_RENDERER", "1", 0);

                bool wayland = !string.IsNullOrEmpty(Environment.GetEnvironmentVariable("WAYLAND_DISPLAY"))
                    || string.Equals(Environment.GetEnvironmentVariable("XDG_SESSION_TYPE"), "wayland", StringComparison.OrdinalIgnoreCase);
                bool hasX = !string.IsNullOrEmpty(Environment.GetEnvironmentVariable("DISPLAY"));
                bool keepWayland = Environment.GetEnvironmentVariable("NELIAN_WAYLAND") == "1";

                // only when XWayland is there (DISPLAY set); without it forcing x11 would open no window at all
                if (wayland && hasX && !keepWayland)
                    setenv("GDK_BACKEND", "x11", 0);
            }
            catch (Exception)
            {
                // libc missing / musl naming: carry on with the defaults
            }
        }
    }
}

using System.Runtime.InteropServices;
using Nelian.Services.LogService;
using Photino.NET;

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

        [DllImport("libc")]
        private static extern IntPtr getenv(string name);

        /// <summary>What GTK/WebKit really see (the libc environment, not .NET's copy).</summary>
        private static string Env(string name)
        {
            try { return Marshal.PtrToStringAnsi(getenv(name)) ?? "(unset)"; } catch { return "?"; }
        }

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

        /// <summary>
        /// Called once the window is up. Logs the WebKit settings in effect, and with NELIAN_GPU_INFO=1 opens WebKit's
        /// own webkit://gpu page (hardware acceleration on/off, renderer, GL driver) to find out why a machine paints
        /// on the CPU. Without GPU compositing WebKitGTK also flattens CSS 3D (the old skin preview looked like paper).
        /// </summary>
        public static void OnReady()
        {
            if (!OperatingSystem.IsLinux())
                return;

            Logger.LogInfo($"Linux WebKit: GDK_BACKEND={Env("GDK_BACKEND")}, WEBKIT_DISABLE_DMABUF_RENDERER={Env("WEBKIT_DISABLE_DMABUF_RENDERER")}, " +
                           $"XDG_SESSION_TYPE={Env("XDG_SESSION_TYPE")}, WAYLAND_DISPLAY={Env("WAYLAND_DISPLAY")}");

            if (Environment.GetEnvironmentVariable("NELIAN_GPU_INFO") != "1")
                return;

            var main = AppHost.NativeWindow;
            if (main == null)
                return;

            Ui.Post(() =>
            {
                try
                {
                    var w = new PhotinoWindow(main) { LogVerbosity = 0 }
                        .SetTitle("Nelian - WebKit GPU")
                        .SetUseOsDefaultSize(false)
                        .SetSize(960, 720)
                        .SetResizable(true)
                        .SetDevToolsEnabled(false);
                    w.Center();
                    w.Load(new Uri("webkit://gpu"));
                    // Photino's message loop is already running, so this only creates the window.
                    w.WaitForClose();
                }
                catch (Exception ex)
                {
                    Logger.LogWarning("webkit://gpu could not be opened: " + ex.Message);
                }
            });
        }
    }
}

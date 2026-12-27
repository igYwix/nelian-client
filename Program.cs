using Nelian.Helper;

namespace Nelian
{
    internal static class Program
    {
        [STAThread]
        static void Main()
        {
            Nelian.Services.UI.LanguageService.LanguageManager.CheckStrings();   // debug: stops on a mistake in strings.json
#if WINDOWS
            // Own taskbar identity, so the taskbar uses Nelian's window icon instead of the host exe's.
            try { SetCurrentProcessExplicitAppUserModelID("Nelian.Launcher"); } catch { }

            // Only needed for XboxAuthNet's WinForms/WebView2 Microsoft login window.
            System.Windows.Forms.Application.SetHighDpiMode(System.Windows.Forms.HighDpiMode.PerMonitorV2);
            System.Windows.Forms.Application.EnableVisualStyles();
            System.Windows.Forms.Application.SetCompatibleTextRenderingDefault(false);
#endif
            // before anything starts GTK/WebKit (blank white window on Wayland otherwise)
            Nelian.Platform.LinuxWebView.Apply();
            BuildInfo.SendCode();
            if (Nelian.Platform.SingleInstance.Acquire())
                new MainThread().Run();
            else
                new MainThread().RunSecondary();
            Environment.Exit(0);
        }

#if WINDOWS
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [System.Runtime.InteropServices.DllImport("shell32.dll", CharSet = System.Runtime.InteropServices.CharSet.Unicode)]
        private static extern int SetCurrentProcessExplicitAppUserModelID(string appId);
#endif
    }
}

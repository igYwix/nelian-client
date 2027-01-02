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
            // a double-clicked .mrpack: this launcher asks about it, or hands it to the one that is already open
            string? pack = Nelian.Platform.PackFiles.FromArgs(Environment.GetCommandLineArgs().Skip(1));
            // Explorer starts us in the pack's folder (Downloads): never look for DLLs or files there
            if (pack != null)
                Environment.CurrentDirectory = AppContext.BaseDirectory;
            if (Nelian.Platform.SingleInstance.Acquire())
            {
                Nelian.Platform.PackFiles.Register();
                new MainThread().Run(pack);
            }
            else if (pack == null || !Nelian.Platform.SingleInstance.SendPackAsync(pack).GetAwaiter().GetResult())
                new MainThread().RunSecondary();
            Environment.Exit(0);
        }

#if WINDOWS
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [System.Runtime.InteropServices.DllImport("shell32.dll", CharSet = System.Runtime.InteropServices.CharSet.Unicode)]
        private static extern int SetCurrentProcessExplicitAppUserModelID(string appId);
#endif
    }
}

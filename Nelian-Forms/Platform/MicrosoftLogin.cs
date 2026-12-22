using CmlLib.Core.Auth;
using CmlLib.Core.Auth.Microsoft;
using XboxAuthNet.Game;

namespace Nelian.Platform
{
    /// <summary>
    /// Interactive Microsoft sign-in.
    /// Windows build: XboxAuthNet's built-in WebView2 login window (unchanged behaviour).
    /// macOS/Linux build: XboxAuthNet has no embedded login UI there, so a device code is shown and
    /// the user signs in at microsoft.com/link (see <see cref="MicrosoftDeviceCode"/>). The old
    /// "paste the address of the blank page" flow is gone: Microsoft now tells people not to do that.
    /// </summary>
    internal static class MicrosoftLogin
    {
        /// <summary>Sign-in from the launcher's Accounts page: the login window covers the launcher window.</summary>
        public static Task<MSession> AuthenticateInteractively(JELoginHandler handler)
        {
#if WINDOWS
            return WithLoginWindow(handler, forClient: false);
#else
            return DeviceCodeAsync(handler);
#endif
        }

        /// <summary>
        /// Sign-in started from the game client (Accounts screen). The launcher window may be hidden
        /// or behind the game, so on Windows the login window is centred and brought to the front once.
        /// </summary>
        public static Task<MSession> AuthenticateForClient(JELoginHandler handler)
        {
#if WINDOWS
            return WithLoginWindow(handler, forClient: true);
#else
            return DeviceCodeAsync(handler);
#endif
        }

#if WINDOWS
        /// <summary>
        /// Runs XboxAuthNet's login window and fixes it up as soon as it exists: Nelian icon instead of
        /// the host's (.NET) one, and no TopMost. A topmost login window covered the Windows Security /
        /// passkey / password manager dialogs that the Microsoft page opens, and they could not be
        /// brought in front of it. From the launcher it is owned by the launcher window (stays above it,
        /// no taskbar button of its own); from the client it is raised once with a brief topmost.
        /// </summary>
        private static Task<MSession> WithLoginWindow(JELoginHandler handler, bool forClient)
        {
            var timer = new System.Windows.Forms.Timer { Interval = 50 };
            timer.Tick += (_, _) =>
            {
                var form = System.Windows.Forms.Application.OpenForms
                    .Cast<System.Windows.Forms.Form>()
                    .FirstOrDefault(x => x.Name == "BrowserAuthenticationWindow");
                if (form == null || !form.IsHandleCreated)
                    return;
                timer.Stop();
                try { Prepare(form, forClient); } catch { }
            };
            timer.Start();
            var task = handler.AuthenticateInteractively();
            _ = task.ContinueWith(_ => Ui.Post(() => { timer.Stop(); timer.Dispose(); }), TaskScheduler.Default);
            return task;
        }

        [System.Runtime.Versioning.SupportedOSPlatform("windows")]
        private static void Prepare(System.Windows.Forms.Form form, bool forClient)
        {
            form.TopMost = false;
            string? ico = AppHost.IconFile;
            if (!string.IsNullOrEmpty(ico) && File.Exists(ico))
            {
                try { form.Icon = new Icon(ico); } catch { }
                AppWindow.Native.SetIcon(form.Handle, ico);
            }
            form.Text = "Nelian - Microsoft";

            var main = AppHost.NativeWindow;
            IntPtr owner = main?.WindowHandle ?? IntPtr.Zero;
            if (!forClient && main != null && owner != IntPtr.Zero && !main.Minimized)
            {
                form.StartPosition = System.Windows.Forms.FormStartPosition.Manual;
                form.Size = new Size(main.Width, main.Height);
                form.Location = new Point(main.Left, main.Top);
                SetWindowLongPtr(form.Handle, GWLP_HWNDPARENT, owner);
            }
            else
            {
                form.StartPosition = System.Windows.Forms.FormStartPosition.CenterScreen;
                form.Size = new Size(520, 680);
                var area = System.Windows.Forms.Screen.FromPoint(System.Windows.Forms.Cursor.Position).WorkingArea;
                form.Location = new Point(area.Left + (area.Width - form.Width) / 2, area.Top + (area.Height - form.Height) / 2);
            }

            if (form.WindowState == System.Windows.Forms.FormWindowState.Minimized)
                form.WindowState = System.Windows.Forms.FormWindowState.Normal;
            // Topmost for a moment puts it above a fullscreen game without leaving it always-on-top.
            SetWindowPos(form.Handle, HWND_TOPMOST, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_SHOWWINDOW);
            SetWindowPos(form.Handle, HWND_NOTOPMOST, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_SHOWWINDOW);
            form.Activate();
        }

        private const int GWLP_HWNDPARENT = -8;
        private const uint SWP_NOSIZE = 0x1, SWP_NOMOVE = 0x2, SWP_SHOWWINDOW = 0x40;
        private static readonly IntPtr HWND_TOPMOST = new(-1), HWND_NOTOPMOST = new(-2);

        [System.Runtime.Versioning.SupportedOSPlatform("windows")]
        [System.Runtime.InteropServices.DllImport("user32.dll", EntryPoint = "SetWindowLongPtrW")]
        private static extern IntPtr SetWindowLongPtr(IntPtr hWnd, int index, IntPtr value);

        [System.Runtime.Versioning.SupportedOSPlatform("windows")]
        [System.Runtime.InteropServices.DllImport("user32.dll")]
        private static extern bool SetWindowPos(IntPtr hWnd, IntPtr after, int x, int y, int cx, int cy, uint flags);
#endif

        private static async Task<MSession> DeviceCodeAsync(JELoginHandler handler)
        {
            var response = await MicrosoftDeviceCode.SignInAsync();
            return await FromMicrosoftTokenAsync(handler, response);
        }

        /// <summary>
        /// Finishes a sign-in from a Microsoft token obtained elsewhere (device code): CmlLib runs the
        /// Xbox/Minecraft chain and stores the new account like any interactive login.
        /// </summary>
        public static async Task<MSession> FromMicrosoftTokenAsync(JELoginHandler handler, XboxAuthNet.OAuth.MicrosoftOAuthResponse response)
        {
            var auth = handler.CreateAuthenticatorWithNewAccount();
            auth.AddMicrosoftOAuthForJE(oauth => oauth.FromMicrosoftOAuthResponse(response));
            auth.AddXboxAuthForJE(xbox => xbox.Basic());
            auth.AddForceJEAuthenticator();
            return await auth.ExecuteForLauncherAsync();
        }
    }
}

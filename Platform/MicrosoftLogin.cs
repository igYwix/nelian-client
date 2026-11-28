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
        public static Task<MSession> AuthenticateInteractively(JELoginHandler handler)
        {
#if WINDOWS
            return handler.AuthenticateInteractively();
#else
            return DeviceCodeAsync(handler);
#endif
        }

        /// <summary>
        /// Sign-in started from the game client (Accounts screen). The launcher window may be hidden
        /// or behind the game, so on Windows the login window is centred and kept on top.
        /// </summary>
        public static Task<MSession> AuthenticateForClient(JELoginHandler handler)
        {
#if WINDOWS
            var timer = new System.Windows.Forms.Timer { Interval = 50 };
            timer.Tick += (_, _) =>
            {
                var form = System.Windows.Forms.Application.OpenForms
                    .Cast<System.Windows.Forms.Form>()
                    .FirstOrDefault(x => x.Name == "BrowserAuthenticationWindow");
                if (form == null)
                    return;
                timer.Stop();
                form.StartPosition = System.Windows.Forms.FormStartPosition.CenterScreen;
                form.Size = new Size(520, 680);
                var area = System.Windows.Forms.Screen.FromPoint(System.Windows.Forms.Cursor.Position).WorkingArea;
                form.Location = new Point(area.Left + (area.Width - form.Width) / 2, area.Top + (area.Height - form.Height) / 2);
                form.TopMost = true;
                form.Activate();
            };
            timer.Start();
            var task = handler.AuthenticateInteractively();
            _ = task.ContinueWith(_ => Ui.Post(() => { timer.Stop(); timer.Dispose(); }), TaskScheduler.Default);
            return task;
#else
            return DeviceCodeAsync(handler);
#endif
        }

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

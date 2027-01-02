using Nelian.Helper;
using Nelian.Platform;
using Nelian.Services.LogService;
using Nelian.Services.UI.LanguageService;

namespace Nelian.Services.Modrinth
{
    /// <summary>
    /// Forge lives on the ads of its download page, which an automatic install skips; its installer asks launchers to
    /// point to its Patreon instead. Nothing opens by itself: after the first Forge install the user is asked once.
    /// </summary>
    internal static class ForgeSupport
    {
        private const string Patreon = "https://www.patreon.com/LexManos/";   // the address in Forge's own installer

        private static int _pending;

        /// <summary>Forge was really installed (not found already installed).</summary>
        public static void Installed() => Interlocked.Exchange(ref _pending, 1);

        /// <summary>Call when the whole job is over, so the question never interrupts a download or a game start.</summary>
        public static async Task AskAsync()
        {
            if (Interlocked.Exchange(ref _pending, 0) == 0 || SettingsHelper.IsForgeSupportAsked())
                return;
            try
            {
                bool open = await AppHost.ConfirmAsync(LanguageManager.Get("Forge.SupportTitle"), LanguageManager.Get("Forge.SupportText"),
                    LanguageManager.Get("Forge.SupportOpen"), LanguageManager.Get("Forge.SupportSkip"));
                SettingsHelper.SetForgeSupportAsked();
                if (open)
                    Os.Open(Patreon);
            }
            catch (Exception ex) { Logger.LogWarning($"Forge support question: {ex.Message}"); }
        }
    }
}

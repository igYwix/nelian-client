using Nelian.Services.UI.LanguageService;

namespace Nelian.Platform
{
    /// <summary>Web links a page shows. Every one of them goes through here: it leaves the launcher only after a yes.</summary>
    internal static class Links
    {
        /// <summary>Shows the full address and opens it in the browser when the user wants that. Only http(s).</summary>
        public static async Task AskAsync(string? url)
        {
            if (!Uri.TryCreate(url, UriKind.Absolute, out var u) || (u.Scheme != Uri.UriSchemeHttps && u.Scheme != Uri.UriSchemeHttp))
                return;
            if (await AppHost.ConfirmAsync(LanguageManager.Get("Modrinth.LinkTitle"), LanguageManager.Get("Modrinth.LinkText") + "\n" + u.AbsoluteUri,
                    LanguageManager.Get("Modrinth.LinkOpen"), LanguageManager.Get("AccountManager.Cancel")))
                Os.Open(u.AbsoluteUri);
        }
    }
}

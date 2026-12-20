using System.Security.Cryptography;
using System.Text.RegularExpressions;
using Nelian.Platform;
using Nelian.Services.UI.LanguageService;

namespace Nelian.Services.Modrinth
{
    /// <summary>
    /// Checks for content that does not come from Modrinth: download hosts, code in a pack's
    /// overrides, and paths that would overwrite the launcher's own files in an instance.
    /// </summary>
    public static class PackSafety
    {
        /// <summary>Hosts whose files Modrinth itself serves (and scans). Everything else is asked about.</summary>
        private static readonly string[] TrustedHosts = { "cdn.modrinth.com" };

        /// <summary>
        /// An instance folder is also its game's .minecraft: the launcher's instance file, version JSONs
        /// (JVM arguments, main class), libraries and Java runtimes live there. A pack never writes these.
        /// </summary>
        private static readonly string[] ReservedRoots = { "versions", "libraries", "runtime", "assets", "natives", "bin" };
        private static readonly string[] ReservedFiles = { "instance.json" };

        /// <summary>
        /// Extensions that are code wherever they are (Java or native programs and scripts). Not .js:
        /// KubeJS packs ship hundreds of those and they run inside the mod, not on their own.
        /// </summary>
        private static readonly string[] CodeExtensions =
        {
            ".jar", ".litemod", ".class", ".exe", ".dll", ".so", ".dylib", ".jnilib", ".bat", ".cmd",
            ".ps1", ".psm1", ".vbs", ".vbe", ".jse", ".wsf", ".hta", ".msi", ".scr", ".com", ".sh", ".command", ".lnk", ".app"
        };

        /// <summary>Folders the loaders load mods from; a .zip in them can be a mod too.</summary>
        private static readonly string[] ModFolders = { "mods", "coremods" };

        // 8.3 short names (VERSIO~1) would reach a reserved folder under another spelling
        private static readonly Regex ShortName = new(@"~\d", RegexOptions.Compiled);

        public static bool IsTrusted(Uri? url) =>
            url != null && url.Scheme == Uri.UriSchemeHttps && url.IsDefaultPort &&
            TrustedHosts.Any(h => string.Equals(url.IdnHost, h, StringComparison.OrdinalIgnoreCase));

        public static bool IsTrusted(string? url) =>
            Uri.TryCreate(url, UriKind.Absolute, out var u) && IsTrusted(u);

        /// <summary>Host for showing to the user ("?" when the address is not a URL).</summary>
        public static string HostOf(string? url) =>
            Uri.TryCreate(url, UriKind.Absolute, out var u) ? u.IdnHost : "?";

        /// <summary>
        /// The pack-relative path split into clean segments, or null when it is not a plain relative
        /// path (absolute, "..", drive letters, alternate data streams, short names, empty parts).
        /// </summary>
        public static string[]? Segments(string? relative)
        {
            if (string.IsNullOrWhiteSpace(relative))
                return null;
            string[] parts = relative.Replace('\\', '/').Split('/');
            if (parts.Length == 0 || relative.StartsWith('/') || relative.StartsWith('\\'))
                return null;

            var clean = new string[parts.Length];
            for (int i = 0; i < parts.Length; i++)
            {
                string p = parts[i];
                // Windows drops trailing dots and spaces: "versions." is "versions"
                string t = p.TrimEnd('.', ' ');
                if (t.Length == 0 || p == "." || p == ".." || p.IndexOf(':') >= 0 || ShortName.IsMatch(p)
                    || p.IndexOfAny(Path.GetInvalidFileNameChars()) >= 0)
                    return null;
                clean[i] = t;
            }
            return clean;
        }

        /// <summary>True when the path would replace a launcher file in the instance (see <see cref="ReservedRoots"/>).</summary>
        public static bool IsReserved(string[] segments)
        {
            string first = segments[0];
            if (segments.Length == 1)
                return ReservedFiles.Any(f => string.Equals(first, f, StringComparison.OrdinalIgnoreCase))
                    || ReservedRoots.Any(r => string.Equals(first, r, StringComparison.OrdinalIgnoreCase));
            return ReservedRoots.Any(r => string.Equals(first, r, StringComparison.OrdinalIgnoreCase));
        }

        /// <summary>True for files that are code: mods, Java classes, programs and scripts.</summary>
        public static bool IsCode(string[] segments)
        {
            string name = segments[^1];
            string ext = Path.GetExtension(name).ToLowerInvariant();
            if (CodeExtensions.Contains(ext))
                return true;
            bool inModFolder = segments.Take(segments.Length - 1)
                .Any(s => ModFolders.Any(m => string.Equals(s, m, StringComparison.OrdinalIgnoreCase)));
            return inModFolder && ext == ".zip";
        }

        /// <summary>Thrown when the user turns down a download; callers end quietly.</summary>
        public sealed class DeclinedException : OperationCanceledException
        {
            public DeclinedException() : base(LanguageManager.Get("Safety.Declined")) { }
        }

        /// <summary>
        /// Asks "continue?" in the shell's dialog, listing at most a few names. False on "cancel"
        /// or when the dialog cannot be shown.
        /// </summary>
        public static async Task<bool> AskAsync(string title, string intro, IReadOnlyCollection<string> items)
        {
            string text = Text(intro, items);
            try
            {
                return await AppHost.ConfirmAsync(title, text, LanguageManager.Get("Safety.Continue"),
                    LanguageManager.Get("Safety.Cancel"), danger: true);
            }
            catch (Exception ex)
            {
                LogService.Logger.LogError($"Safety prompt failed: {ex.Message}");
                return false;
            }
        }

        public enum Decision { Cancel, Continue, Skip }

        /// <summary>
        /// The pack question: continue with everything, continue without the listed files ("this file" /
        /// "these files"), or cancel. Cancel when the dialog cannot be shown.
        /// </summary>
        public static async Task<Decision> AskPackAsync(string title, string intro, IReadOnlyCollection<string> items)
        {
            try
            {
                int r = await AppHost.ChooseAsync(title, Text(intro, items), LanguageManager.Get("Safety.Continue"),
                    LanguageManager.Get(items.Count == 1 ? "Safety.SkipOne" : "Safety.SkipMany"),
                    LanguageManager.Get("Safety.Cancel"), danger: true);
                return r == 1 ? Decision.Continue : r == 2 ? Decision.Skip : Decision.Cancel;
            }
            catch (Exception ex)
            {
                LogService.Logger.LogError($"Safety prompt failed: {ex.Message}");
                return Decision.Cancel;
            }
        }

        /// <summary>Intro, one line per item (at most a few), the warning.</summary>
        private static string Text(string intro, IReadOnlyCollection<string> items)
        {
            const int shown = 8;
            var lines = items.Take(shown).Select(i => "• " + Shorten(i)).ToList();
            if (items.Count > shown)
                lines.Add(LanguageManager.GetFormatted("Safety.AndMore", items.Count - shown));
            return intro + "\n\n" + string.Join("\n", lines) + "\n\n" + LanguageManager.Get("Safety.Warning");
        }

        private static string Shorten(string s) => s.Length <= 80 ? s : s[..38] + "…" + s[^38..];

        /// <summary>The SHA-512 (or, failing that, SHA-1) hex string the file must have; null if there is none.</summary>
        public static (string Hex, HashAlgorithmName Algorithm)? ExpectedHash(string? sha512, string? sha1)
        {
            if (!string.IsNullOrWhiteSpace(sha512)) return (sha512.Trim(), HashAlgorithmName.SHA512);
            if (!string.IsNullOrWhiteSpace(sha1)) return (sha1.Trim(), HashAlgorithmName.SHA1);
            return null;
        }
    }
}

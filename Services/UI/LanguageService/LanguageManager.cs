using Nelian.Services.LogService;
using System.Diagnostics;

namespace Nelian.Services.UI.LanguageService
{
    public static class LanguageManager
    {
        private static string _currentLanguage = "en";
        public static string CurrentLanguage => _currentLanguage;

        /// <summary>The language was switched (may come from any thread).</summary>
        public static event Action? Changed;

        private static string LanguageFilePath => Path.Combine(
            Os.AppData,"Microsoft", "Game","Nelian", "index.language"
        );

        /// <summary>What is wrong with strings.json (null: nothing), found while loading it.</summary>
        private static string? _problem;

        private static readonly Dictionary<string, (string TR, string EN)> Strings = LoadStrings();

        /// <summary>
        /// The texts: strings.json in the project folder, embedded in the exe. The only place they live; Cheren's
        /// designer reads the same file. A key given in one language only is used for both.
        /// </summary>
        private static Dictionary<string, (string TR, string EN)> LoadStrings()
        {
            var dict = new Dictionary<string, (string TR, string EN)>(StringComparer.OrdinalIgnoreCase);
            try
            {
                using var stream = typeof(LanguageManager).Assembly.GetManifestResourceStream("strings.json")
                    ?? throw new FileNotFoundException("not embedded in the exe");
                using var doc = System.Text.Json.JsonDocument.Parse(stream);
                foreach (string lang in new[] { "en", "tr" })
                {
                    var seen = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
                    foreach (var p in doc.RootElement.GetProperty(lang).EnumerateObject())
                    {
                        string text = p.Value.GetString() ?? "";
                        if (!seen.Add(p.Name)) _problem = $"\"{p.Name}\" is twice under \"{lang}\"";
                        dict[p.Name] = !dict.TryGetValue(p.Name, out var v) ? (text, text) : lang == "tr" ? (text, v.EN) : (v.TR, text);
                    }
                }
            }
            catch (System.Text.Json.JsonException ex) { _problem = $"line {ex.LineNumber + 1}: {ex.Message}"; }
            catch (Exception ex) { _problem = ex.Message; }
            if (_problem != null) Logger.LogError("strings.json: " + _problem);
            return dict;
        }

        /// <summary>Debug builds: a mistake in strings.json stops the start with its line, instead of raw keys everywhere.</summary>
        [Conditional("DEBUG")]
        public static void CheckStrings()
        {
            if (_problem != null) throw new InvalidDataException("strings.json, " + _problem);
        }

        static LanguageManager()
        {
            LoadLanguage();
        }

        private static void LoadLanguage()
        {
            try
            {
                if (File.Exists(LanguageFilePath))
                {
                    string lang = File.ReadAllText(LanguageFilePath).Trim().ToLower();
                    if (lang == "tr" || lang == "en")
                    {
                        _currentLanguage = lang;
                        return;
                    }
                }
            }
            catch(Exception ex) { Debug.WriteLine("Something went wrong on LanguageManager.cs/LoadLanguage " + ex); Logger.LogWarning("Something went wrong on LanguageManager.cs / LoadLanguage " + ex); }
            _currentLanguage = "en";
        }

        public static void SetLanguage(string lang)
        {
            if (lang != "tr" && lang != "en")
                lang = "en";

            bool changed = _currentLanguage != lang;
            _currentLanguage = lang;

            try
            {
                string dir = Path.GetDirectoryName(LanguageFilePath);
                if (!string.IsNullOrEmpty(dir))
                    Directory.CreateDirectory(dir);
                File.WriteAllText(LanguageFilePath, lang);
            }
            catch (Exception ex) { Debug.WriteLine("Something went wrong on LanguageManager.cs/SetLanguage " + ex); Logger.LogWarning("Something went wrong on LanguageManager.cs/SetLanguage " + ex); }

            if (changed) Changed?.Invoke();
        }

        public static string Get(string key)
        {
            if (Strings.TryGetValue(key, out var value))
                return _currentLanguage == "tr" ? value.TR : value.EN;
            return _currentLanguage == "tr"
                ? "Çeviri bulunamadı, lütfen bildirin! " + key
                : "No translation found, please report! " + key;
           
        }

        /// <summary>The string in the current language, or <paramref name="fallback"/> when the key is missing.</summary>
        public static string Get(string key, string fallback)
        {
            if (!Strings.TryGetValue(key, out var value))
                return fallback;
            string v = _currentLanguage == "tr" ? value.TR : value.EN;
            return string.IsNullOrEmpty(v) ? fallback : v;
        }

        /// <summary>The string in a given language ("tr" or "en"), regardless of the current one.</summary>
        public static string GetIn(string key, string lang)
        {
            return Strings.TryGetValue(key, out var value) ? (lang == "tr" ? value.TR : value.EN) : key;
        }

        public static string GetFormatted(string key, params object[] args)
        {
            string template = Get(key);
            return string.Format(template, args);
        }
    }
}
using System.Text.Json;
using Nelian.Helper;
using Nelian.Services.LogService;
using Nelian.Services.UI.LanguageService;

namespace Nelian.Platform
{
    /// <summary>
    /// Short spotlight tours for the pages that have no tutorial of their own (the main page keeps its own).
    /// The shell draws them over the page's iframe, once per page the first time it is shown; F1 shows a
    /// page's tour again. Seen pages are kept in <c>NelianData/tours.json</c>.
    /// Step selector <c>a@b</c> means <c>querySelector(a).closest(b)</c>; steps whose element is missing or
    /// empty are skipped. <c>sc</c> scrolls the element into view first.
    /// </summary>
    internal static class Tours
    {
        private static string FilePath => Path.Combine(Os.NelianData, "tours.json");
        private static readonly object Sync = new();
        private static bool _sent;

        private sealed record Step(string S, string Key, int R = 14, bool Sc = false);

        /// <param name="F">iframe that holds the elements (default: the tour's own id)</param>
        /// <param name="W">selector that must match before the tour starts</param>
        private sealed record Def(Step[] Steps, string? F = null, string? W = null);

        private static readonly Dictionary<string, Def> Defs = new()
        {
            ["accounts"] = new(new[]
            {
                new Step("#addb", "Tour.Accounts.Add", 24),
                new Step("#gr", "Tour.Accounts.List", 18),
            }),
            ["modrinth"] = new(new[]
            {
                new Step(".pbtn", "Tour.Instances.Discover", 23),
                new Step("#addb", "Tour.Instances.Add", 24),
                new Step("#gr", "Tour.Instances.List", 18),
            }),
            ["modrinth_discover"] = new(new[]
            {
                new Step(".mh .sb", "Tour.Discover.Search", 16),
                new Step("#inst", "Tour.Discover.Inst", 14),
                new Step("#ver", "Tour.Discover.Ver", 14),
                new Step("#tabs", "Tour.Discover.Tabs", 14),
                new Step("#lp", "Tour.Discover.Loader", 14),
                new Step("#rs", "Tour.Discover.Results", 16),
            }),
            ["skins"] = new(new[]
            {
                new Step(".kl", "Tour.Skins.Preview", 22),
                new Step("#kcp", "Tour.Skins.Capes", 12),
                new Step(".kr", "Tour.Skins.Library", 22),
            }),
            // the settings drawer lives inside the main page
            ["settings"] = new(new[]
            {
                new Step("#tb", "Tour.Settings.Tabs", 14),
                new Step("#sMemory@.cd", "Tour.Settings.Memory", 16, true),
                new Step("#pn-appearance .gp", "Tour.Settings.Look", 16, true),
                new Step(".bkb", "Tour.Settings.Save", 21),
            }, F: "main", W: "#dr.open"),
        };

        public static void Attach()
        {
            AppHost.ShellEvent += (type, r) =>
            {
                if (type == "tour_done" && r.TryGetProperty("p", out var p) && p.ValueKind == JsonValueKind.String)
                    MarkSeen(p.GetString()!);
            };
            // strings follow the launcher language
            SettingsHelper.SettingsChanged += (_, _) =>
            {
                if (!_sent)
                    return;
                LanguageManager.SetLanguage(SettingsHelper.GetLanguage());
                Send();
            };
        }

        /// <summary>Hands the tours to the shell; call once the splash is gone.</summary>
        public static void Send()
        {
            _sent = true;
            var defs = Defs.ToDictionary(kv => kv.Key, kv => new
            {
                f = kv.Value.F,
                w = kv.Value.W,
                steps = kv.Value.Steps.Select(s => new
                {
                    s = s.S,
                    r = s.R,
                    sc = s.Sc,
                    t = LanguageManager.Get(s.Key + "Title"),
                    x = LanguageManager.Get(s.Key + "Text")
                }).ToArray()
            });

            AppHost.Post(new
            {
                t = "tours",
                defs,
                seen = Load(),
                ui = new
                {
                    skip = LanguageManager.Get("Tutorial.Skip"),
                    back = LanguageManager.Get("Tutorial.Back"),
                    next = LanguageManager.Get("Tutorial.Next"),
                    done = LanguageManager.Get("Tutorial.Done")
                }
            });
        }

        private static List<string> Load()
        {
            lock (Sync)
            {
                try
                {
                    if (File.Exists(FilePath))
                        return JsonSerializer.Deserialize<List<string>>(File.ReadAllText(FilePath)) ?? new();
                }
                catch { }
                return new();
            }
        }

        private static void MarkSeen(string page)
        {
            if (!Defs.ContainsKey(page))
                return;

            lock (Sync)
            {
                try
                {
                    var seen = Load();
                    if (seen.Contains(page))
                        return;
                    seen.Add(page);
                    Directory.CreateDirectory(Os.NelianData);
                    File.WriteAllText(FilePath, JsonSerializer.Serialize(seen));
                }
                catch (Exception ex)
                {
                    Logger.LogWarning($"Tours: {ex.Message}");
                }
            }
        }
    }
}

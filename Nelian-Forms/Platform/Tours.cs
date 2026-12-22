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

        // Pages are Nelian.Forms forms: a selector is "#<control id>".
        private static readonly Dictionary<string, Def> Defs = new()
        {
            ["main"] = new(new[]
            {
                new Step("#btnLaunch", "Tutorial.Launch", 6),
                new Step("#cbType", "Tutorial.S1", 6),
                new Step("#cbVersion", "Tutorial.S2", 6),
                new Step("#cardQuick", "Tutorial.QuickJoin", 12),
                new Step("#btnMem", "Tutorial.Memory", 6),
                new Step("#btnSrv", "Tutorial.Server", 6),
            }),
            ["accounts"] = new(new[]
            {
                new Step("#btnAdd", "Tour.Accounts.Add", 6),
                new Step("#col", "Tour.Accounts.List", 12),
            }),
            ["modrinth"] = new(new[]
            {
                new Step("#btnDiscover", "Tour.Instances.Discover", 6),
                new Step("#btnAdd", "Tour.Instances.Add", 6),
                new Step("#lstInst", "Tour.Instances.List", 12),
            }),
            ["modrinth_discover"] = new(new[]
            {
                new Step("#txtQuery", "Tour.Discover.Search", 8),
                new Step("#cbInst", "Tour.Discover.Inst", 8),
                new Step("#cbVer", "Tour.Discover.Ver", 8),
                new Step("#tabBar", "Tour.Discover.Tabs", 6),
                new Step("#ldBar", "Tour.Discover.Loader", 6),
                new Step("#lstResults", "Tour.Discover.Results", 12),
            }),
            ["skins"] = new(new[]
            {
                new Step(".kl", "Tour.Skins.Preview", 12),
                new Step("#kcp", "Tour.Skins.Capes", 6),
                new Step(".kr", "Tour.Skins.Library", 12),
            }),
            ["settings"] = new(new[]
            {
                new Step("#nav", "Tour.Settings.Tabs", 6),
                new Step("#cardMemory", "Tour.Settings.Memory", 6, true),
                new Step("#cardJava", "Tour.Settings.Java", 6, true),
                new Step("#navLook", "Tour.Settings.Look", 4),
            }),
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
                seen = SeenWithOldTutorial(),
                ui = new
                {
                    skip = LanguageManager.Get("Tutorial.Skip"),
                    back = LanguageManager.Get("Tutorial.Back"),
                    next = LanguageManager.Get("Tutorial.Next"),
                    done = LanguageManager.Get("Tutorial.Done")
                }
            });
        }

        // The Home page had its own tutorial before it became a form: its old marker counts as the Home tour seen.
        private static List<string> SeenWithOldTutorial()
        {
            var seen = Load();
            string old = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "Microsoft", "Game", "Nelian", "memory", "fdwx");
            if (File.Exists(old) && !seen.Contains("main")) seen.Add("main");
            return seen;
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

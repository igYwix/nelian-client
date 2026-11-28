using System.Text.RegularExpressions;

namespace Nelian.Services.UpdateService
{
    /// <summary>
    /// nelianclient.com/changelog.txt ayrıştırıcısı.
    ///
    /// Biçim (her kayıt):
    ///   === &lt;kanal&gt; v&lt;sürüm&gt; [yyyy-mm-dd]
    ///   ## Başlık
    ///   * **Madde başlığı:** açıklama
    ///   ---
    ///   (aynısının Türkçesi)
    ///
    /// Kanallar: launcher, client (1.8.9), client-1.21. Ayraç yoksa metin iki dilde de kullanılıyor.
    /// </summary>
    public static class Changelog
    {
        public sealed class Item
        {
            public string title { get; set; } = "";
            public string text { get; set; } = "";
        }

        public sealed class Section
        {
            public string title { get; set; } = "";
            public List<Item> items { get; set; } = new();
        }

        public sealed class Entry
        {
            public string channel { get; set; } = "";
            public string version { get; set; } = "";
            public string date { get; set; } = "";
            public List<Section> sections { get; set; } = new();
        }

        private static readonly Regex Header = new(@"^===\s*(\S+)\s+v?(\S+)(?:\s+(\d{4}-\d{2}-\d{2}))?\s*$", RegexOptions.Compiled);
        private static readonly Regex BoldLead = new(@"^\*\*(.+?):?\*\*:?\s*(.*)$", RegexOptions.Compiled);

        /// <summary>Kayıtları dosyadaki sırayla (en yeni üstte) döndürür.</summary>
        public static List<Entry> Parse(string raw, string lang, string? channel = null)
        {
            var result = new List<Entry>();
            if (string.IsNullOrWhiteSpace(raw))
                return result;

            bool tr = lang == "tr";
            Entry? cur = null;
            var en = new List<string>();
            var trl = new List<string>();
            bool inTr = false;

            void Flush()
            {
                if (cur == null)
                    return;
                var lines = tr && trl.Count > 0 ? trl : en;
                cur.sections = ParseBody(lines);
                if (cur.sections.Count > 0 && (channel == null || cur.channel.Equals(channel, StringComparison.OrdinalIgnoreCase)))
                    result.Add(cur);
            }

            foreach (string line in raw.Replace("\r\n", "\n").Replace('\r', '\n').Split('\n'))
            {
                Match h = Header.Match(line.Trim());
                if (h.Success)
                {
                    Flush();
                    cur = new Entry { channel = h.Groups[1].Value, version = h.Groups[2].Value, date = h.Groups[3].Value };
                    en = new List<string>();
                    trl = new List<string>();
                    inTr = false;
                    continue;
                }

                if (cur == null)
                    continue;

                if (line.Trim() == "---")
                {
                    inTr = true;
                    continue;
                }

                (inTr ? trl : en).Add(line);
            }

            Flush();
            return result;
        }

        private static List<Section> ParseBody(List<string> lines)
        {
            var sections = new List<Section>();
            Section? sec = null;

            foreach (string l in lines)
            {
                string s = l.Trim();
                if (s.Length == 0)
                    continue;

                if (s.StartsWith('#'))
                {
                    sec = new Section { title = s.TrimStart('#').Trim() };
                    sections.Add(sec);
                    continue;
                }

                if (sec == null)
                {
                    sec = new Section();
                    sections.Add(sec);
                }

                bool bullet = s.StartsWith("* ") || s.StartsWith("- ");
                string body = bullet ? s[2..].Trim() : s;

                if (!bullet && sec.items.Count > 0)
                {
                    // Madde devamı (alt satıra kaymış açıklama).
                    Item last = sec.items[^1];
                    last.text = (last.text + " " + Clean(body)).Trim();
                    continue;
                }

                var item = new Item();
                Match m = BoldLead.Match(body);
                if (m.Success)
                {
                    item.title = Clean(m.Groups[1].Value).TrimEnd(':');
                    item.text = Clean(m.Groups[2].Value);
                }
                else
                {
                    item.text = Clean(body);
                }
                sec.items.Add(item);
            }

            sections.RemoveAll(x => x.items.Count == 0);
            return sections;
        }

        private static string Clean(string s) => s.Replace("**", "").Replace("__", "").Replace("`", "").Trim();
    }
}

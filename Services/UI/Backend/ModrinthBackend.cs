using Nelian.Platform;
using Nelian.Api.NelianAPI;
using Nelian.Helper;
using Nelian.Models;
using Nelian.Services.Java;
using Nelian.Services.LogService;
using Nelian.Services.Modrinth;
using Nelian.Services.UI.HTML;
using Nelian.Services.UI.LanguageService;
using Nelian.Services.UpdateService;
using System.Collections.Concurrent;
using System.Text.Json;

namespace Nelian.Services.UI.Backend
{
    public class ModrinthBackend : WebPage
    {
        private const int PageSize = 20;
        private const int MaxHttpConnections = 8;
        private const int ProgressThrottleMs = 100;
        private static readonly ConcurrentDictionary<string, string> _titles = new();
        private static readonly ConcurrentDictionary<string, string> _iconUrls = new();
        private static readonly HttpClient Http = CreateClient();
        private static List<string>? _gameVersions;

        private FormView _view = null!;
        private readonly Nelian.Pages.DiscoverForm _form = new();
        private bool _webViewReady;
        private List<string> _i18nKeys = new List<string>();
        private CancellationTokenSource? _searchCts;

        public event EventHandler? BackRequested;

        private readonly TaskCompletionSource _readyTcs = new(TaskCreationOptions.RunContinuationsAsynchronously);
        public Task ReadyTask => _readyTcs.Task;
        // dlCard: the download card; like the HTML pages, every page shows it (MainBackend.DownloadCard, FormView.Cards).
        private void Global(string fn, params object?[] args)
        {
            if (fn == "dlCard" && args.Length >= 5)
                MainBackend.ReportDownload(args[0]?.ToString() ?? "", args[1]?.ToString() ?? "", args[2] is int p ? p : 0, args[3]?.ToString() ?? "", args[4]?.ToString() ?? "");
        }

        private static string L(string key, string fallback)
        {
            return LanguageManager.Get(key, fallback);
        }
        private static HttpClient CreateClient()
        {
            var handler = new SocketsHttpHandler
            {
                MaxConnectionsPerServer = MaxHttpConnections,
                PooledConnectionLifetime = TimeSpan.FromMinutes(5),
                AutomaticDecompression = System.Net.DecompressionMethods.All
            };
            var c = new HttpClient(handler) { Timeout = TimeSpan.FromMinutes(30) };
            c.DefaultRequestHeaders.Add("User-Agent", "Nelian Launcher (Contact: nelianclient.com)");
            return c;
        }

        public ModrinthBackend()
        {
            // the running instance can't take new mods; refresh which one that is
            MainBackend.GameStateChanged += OnGameStateChanged;

            InitializeWebView();
        }

        private void OnGameStateChanged(bool running)
        {
            if (!IsDisposed)
                SendInstances();
        }

        private async void InitializeWebView()
        {
            try
            {
                // The page is a Nelian.Forms form (Pages/DiscoverForm); it sends the old page's { action } messages.
                _form.Send += Handle;
                _form.Toasted += m => AppHost.PageToast(m);
                _form.LinkRequested += url => _ = AskOpenLink(url);
                _view = new FormView("modrinth_discover", _form);
                await _view.LoadAsync();

                _webViewReady = true;
            }
            catch (Exception ex)
            {
                Logger.LogError($"ModrinthBackend WebView initialization failed: {ex.Message}");
            }
        }
        protected override void OnVisibleChanged(EventArgs e)
        {
            base.OnVisibleChanged(e);

            if (Visible && _webViewReady)
            {
                // The language may have changed in Settings while this page was hidden.
                FormView.UseLauncherStrings();
                SendLanguage();
            }
        }
        private static string? GetStr(JsonElement r, string name) =>
            r.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() : null;

        private static int? GetInt(JsonElement r, string name) =>
            r.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.Number && v.TryGetInt32(out int i) ? i : null;

        private void Handle(JsonElement root)
        {
            try
            {

                switch (GetStr(root, "action"))
                {
                    case "get_state":
                        _readyTcs.TrySetResult();
                        if (root.TryGetProperty("keys", out JsonElement keys) && keys.ValueKind == JsonValueKind.Array)
                        {
                            _i18nKeys = keys.EnumerateArray()
                                .Select(k => k.GetString() ?? "")
                                .Where(k => k.Length > 0)
                                .ToList();
                        }
                        SendLanguage();
                        SendInstances();
                        _ = SendVersionsAsync();
                        break;

                    case "search":
                        _ = SearchAsync(root);
                        break;

                    case "install":
                        _ = InstallAsync(root);
                        break;

                    case "project":
                        _ = ProjectAsync(root);
                        break;

                    case "open":
                        OpenLink(GetStr(root, "url"));
                        break;

                    case "back":
                        BackRequested?.Invoke(this, EventArgs.Empty);
                        break;
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"ModrinthBackend WebMessage error: {ex.Message}");
            }
        }

        /// <summary>The old page's window.nelian.fn(args): now a call into the form, on its thread.</summary>
        private void Call(string fn, params object?[] args)
        {
            if (IsDisposed)
                return;
            var a = args.Select(x => JsonSerializer.SerializeToElement(x)).ToArray();
            if (InvokeRequired)
            {
                try { BeginInvoke(new Action(() => Deliver(fn, a))); } catch { }
                return;
            }
            Deliver(fn, a);
        }

        private void Deliver(string fn, JsonElement[] a)
        {
            try { _form.Receive(fn, a); }
            catch (Exception ex) { Logger.LogError($"ModrinthBackend {fn}: {ex.Message}"); }
        }

        /// <summary>Esc / the shell's back button.</summary>
        public void GoBack() => _form.GoBack();

        /// <summary>Links leave the launcher only after a yes in the shell dialog (the old page's own box).</summary>
        private async Task AskOpenLink(string url)
        {
            if (!Uri.TryCreate(url, UriKind.Absolute, out var u) || (u.Scheme != Uri.UriSchemeHttps && u.Scheme != Uri.UriSchemeHttp))
                return;
            bool yes = await AppHost.ConfirmAsync(LanguageManager.Get("Modrinth.LinkTitle"), LanguageManager.Get("Modrinth.LinkText") + "\n" + u.AbsoluteUri,
                LanguageManager.Get("Modrinth.LinkOpen"), LanguageManager.Get("AccountManager.Cancel"));
            if (yes)
                OpenLink(u.AbsoluteUri);
        }

        public void PlayEnterAnimation() => Call("enter");

        public void SendLanguage()
        {
            try
            {
                var strings = new Dictionary<string, string>();
                foreach (string key in _i18nKeys)
                    strings[key] = LanguageManager.Get(key);

                Call("applyLanguage", new { strings });
            }
            catch (Exception ex)
            {
                Logger.LogError($"Modrinth SendLanguage error: {ex.Message}");
            }
        }

        public void SendInstances()
        {
            try
            {
                var items = InstanceManager.GetAll()
                    .Select(i => new
                    {
                        name = i.Name,
                        loader = (i.Loader ?? "").ToLowerInvariant(),
                        version = i.MinecraftVersion ?? "",
                        running = MainBackend.IsInstanceRunning(i)
                    })
                    .ToList();
                Call("setInstances", new { items, runMsg = LanguageManager.Get("Modrinth.RunningNoMods") });
            }
            catch (Exception ex)
            {
                Logger.LogError($"Modrinth SendInstances error: {ex.Message}");
            }
        }

        private async Task SendVersionsAsync()
        {
            try
            {
                if (_gameVersions == null)
                {
                    string json = await Http.GetStringAsync("https://api.modrinth.com/v2/tag/game_version");
                    using var doc = JsonDocument.Parse(json);

                    _gameVersions = doc.RootElement.EnumerateArray()
                        .Where(v => v.TryGetProperty("version_type", out var vt) && vt.GetString() == "release")
                        .OrderByDescending(v => v.TryGetProperty("date", out var d) ? d.GetString() ?? "" : "")
                        .Select(v => v.GetProperty("version").GetString() ?? "")
                        .Where(v => v.Length > 0)
                        .ToList();
                }

                Call("setVersions", _gameVersions);
            }
            catch (Exception ex)
            {
                Logger.LogError($"Modrinth SendVersions error: {ex.Message}");
            }
        }

        private static string FolderForType(string type) => type switch
        {
            "resourcepack" => "resourcepacks",
            "shader" => "shaderpacks",
            _ => "mods"
        };

        /// <summary>Loaders whose mods run on this instance (Quilt also loads Fabric mods). Empty = vanilla.</summary>
        private static string[] LoadersFor(Instance inst)
        {
            string l = (inst.Loader ?? "").Trim().ToLowerInvariant();
            return l switch
            {
                "" or "vanilla" => Array.Empty<string>(),
                "quilt" => new[] { "quilt", "fabric" },
                _ => new[] { l }
            };
        }

        private static Instance? FindInstance(string name) =>
            string.IsNullOrEmpty(name) ? null
                : InstanceManager.GetAll().FirstOrDefault(i => string.Equals(i.Name, name, StringComparison.Ordinal));

        /// <summary>
        /// Projects present in the selected instance's folder for this content type (by file hash),
        /// and those with a newer version for the instance's loader and Minecraft version.
        /// </summary>
        private static async Task<(HashSet<string> Installed, HashSet<string> Updates)> InstanceStateAsync(
            string instanceName, string type, CancellationToken ct = default)
        {
            var installed = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
            var updates = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
            Instance? inst = type == "modpack" ? null : FindInstance(instanceName);
            if (inst == null) return (installed, updates);

            try
            {
                var files = await ModrinthFiles.ScanAsync(Http, Path.Combine(inst.Path, FolderForType(type)), ct);
                foreach (var f in files) installed.Add(f.ProjectId);

                var latest = await ModrinthFiles.LatestAsync(Http, files,
                    type == "mod" ? LoadersFor(inst) : null, inst.MinecraftVersion, ct);
                foreach (var f in files)
                    if (latest.TryGetValue(f.ProjectId, out string? id) && id.Length > 0 && id != f.VersionId)
                        updates.Add(f.ProjectId);
                // a project with several files is up to date if any of them is the latest
                foreach (var f in files)
                    if (latest.TryGetValue(f.ProjectId, out string? id) && id == f.VersionId)
                        updates.Remove(f.ProjectId);
            }
            catch (OperationCanceledException) { throw; }
            catch (Exception ex) { Logger.LogError($"Modrinth instance scan error: {ex.Message}"); }
            return (installed, updates);
        }

        private async Task SearchAsync(JsonElement r)
        {
            int gen = GetInt(r, "gen") ?? 0;
            string query = GetStr(r, "query") ?? "";
            string type = GetStr(r, "type") ?? "mod";
            string loader = GetStr(r, "loader") ?? "";
            string version = GetStr(r, "version") ?? "";
            string instanceName = GetStr(r, "instance") ?? "";
            int page = Math.Max(0, GetInt(r, "page") ?? 0);

            if (type != "mod" && type != "modpack" && type != "resourcepack" && type != "shader")
                type = "mod";

            _searchCts?.Cancel();
            var cts = _searchCts = new CancellationTokenSource();
            var token = cts.Token;

            var facets = new List<string[]> { new[] { $"project_type:{type}" } };
            if (loader.Length > 0) facets.Add(new[] { $"categories:{loader}" });
            if (version.Length > 0) facets.Add(new[] { $"versions:{version}" });

            string url =
                $"https://api.modrinth.com/v2/search?query={Uri.EscapeDataString(query)}" +
                $"&facets={Uri.EscapeDataString(JsonSerializer.Serialize(facets))}" +
                $"&limit={PageSize}&offset={page * PageSize}";

            try
            {
                using HttpResponseMessage response = await Http.GetAsync(url, token);
                if (!response.IsSuccessStatusCode)
                    throw new Exception(Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.ModrinthApi", (int)response.StatusCode));

                string json = await response.Content.ReadAsStringAsync(token);
                token.ThrowIfCancellationRequested();

                using JsonDocument document = JsonDocument.Parse(json);
                JsonElement root = document.RootElement;

                int total = root.TryGetProperty("total_hits", out var th) && th.TryGetInt32(out int tv) ? tv : 0;
                int totalPages = total <= 0 ? 1 : (int)Math.Ceiling(total / (double)PageSize);

                var rawHits = root.GetProperty("hits").EnumerateArray().ToList();
                var hitObjects = new object[rawHits.Count];
                var (installedSet, updateSet) = await InstanceStateAsync(instanceName, type, token);
                token.ThrowIfCancellationRequested();

                for (int i = 0; i < rawHits.Count; i++)
                {
                    int idx = i;
                    JsonElement item = rawHits[i];
                    {
                        var categories = ReadStrings(item, "categories");
                        string loaders = string.Join(", ", categories.Where(c =>
                            c == "fabric" || c == "forge" || c == "quilt" || c == "neoforge"));

                        string projectId = Str(item, "project_id");
                        _titles[projectId] = Str(item, "title");
                        _iconUrls[projectId] = Str(item, "icon_url");
                        bool installed = installedSet.Contains(projectId);
                        bool hasUpdate = installed && updateSet.Contains(projectId);

                        hitObjects[idx] = new
                        {
                            id = projectId,
                            title = Str(item, "title"),
                            desc = Str(item, "description"),
                            author = Str(item, "author"),
                            downloads = item.TryGetProperty("downloads", out var dl) && dl.TryGetInt64(out long dv) ? dv : 0L,
                            icon = Str(item, "icon_url"),
                            loaders,
                            installed,
                            hasUpdate
                        };
                    }
                }

                var hits = hitObjects.ToList();

                Call("setResults", new
                {
                    gen,
                    hits,
                    total,
                    page,
                    totalPages,
                    pageInfo = LanguageManager.GetFormatted("Modrinth.PageInfo", page + 1, totalPages)
                });
            }
            catch (OperationCanceledException)
            {
            }
            catch (Exception ex)
            {
                Logger.LogError($"Modrinth search error: {ex.Message}");
                if (!token.IsCancellationRequested)
                    Call("setSearchError", gen, ex.Message);
            }
        }

        private CancellationTokenSource? _projectCts;

        /// <summary>Only web links leave the launcher (description links, source, issues, …).</summary>
        private static void OpenLink(string? url)
        {
            if (Uri.TryCreate(url, UriKind.Absolute, out var u) && (u.Scheme == Uri.UriSchemeHttps || u.Scheme == Uri.UriSchemeHttp))
                Os.Open(u.AbsoluteUri);
        }

        /// <summary>Mod detail page: the project, its versions and its team, sent as one object.</summary>
        private async Task ProjectAsync(JsonElement r)
        {
            int gen = GetInt(r, "gen") ?? 0;
            string id = GetStr(r, "id") ?? "";
            string type = GetStr(r, "type") ?? "mod";
            string instanceName = GetStr(r, "instance") ?? "";
            if (id.Length == 0 || id.Length > 64 || !id.All(c => char.IsAsciiLetterOrDigit(c) || c is '-' or '_'))
                return;

            _projectCts?.Cancel();
            var cts = _projectCts = new CancellationTokenSource();
            var token = cts.Token;
            string enc = Uri.EscapeDataString(id);

            try
            {
                async Task<JsonDocument?> Get(string url, bool required)
                {
                    using HttpResponseMessage res = await Http.GetAsync(url, token);
                    if (!res.IsSuccessStatusCode)
                    {
                        if (required)
                            throw new Exception(res.StatusCode == System.Net.HttpStatusCode.NotFound
                                ? LanguageManager.GetFormatted("Modrinth.ProjectNotFound", id)
                                : Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.ModrinthApi", (int)res.StatusCode));
                        return null;
                    }
                    return JsonDocument.Parse(await res.Content.ReadAsStringAsync(token));
                }

                var projectTask = Get($"https://api.modrinth.com/v2/project/{enc}", true);
                var versionsTask = Get($"https://api.modrinth.com/v2/project/{enc}/version", false);
                var membersTask = Get($"https://api.modrinth.com/v2/project/{enc}/members", false);
                await Task.WhenAll(projectTask, versionsTask, membersTask);
                token.ThrowIfCancellationRequested();

                using JsonDocument project = projectTask.Result!;
                using JsonDocument? versions = versionsTask.Result;
                using JsonDocument? members = membersTask.Result;
                JsonElement p = project.RootElement;

                var links = new List<object>();
                void AddLink(string key, string url) { if (url.Length > 0) links.Add(new { key, url }); }
                AddLink("source", Str(p, "source_url"));
                AddLink("issues", Str(p, "issues_url"));
                AddLink("wiki", Str(p, "wiki_url"));
                AddLink("discord", Str(p, "discord_url"));
                if (p.TryGetProperty("donation_urls", out var don) && don.ValueKind == JsonValueKind.Array)
                    foreach (var d in don.EnumerateArray())
                        AddLink("donate", Str(d, "url"));

                var gallery = new List<object>();
                if (p.TryGetProperty("gallery", out var gal) && gal.ValueKind == JsonValueKind.Array)
                    foreach (var g in gal.EnumerateArray().OrderByDescending(g => g.TryGetProperty("featured", out var f) && f.ValueKind == JsonValueKind.True))
                        gallery.Add(new { url = Str(g, "url"), raw = Str(g, "raw_url"), title = Str(g, "title"), desc = Str(g, "description") });

                var team = new List<object>();
                if (members?.RootElement.ValueKind == JsonValueKind.Array)
                    foreach (var m in members.RootElement.EnumerateArray())
                    {
                        if (!m.TryGetProperty("user", out var u)) continue;
                        team.Add(new { name = Str(u, "username"), avatar = Str(u, "avatar_url"), role = Str(m, "role") });
                    }

                var list = new List<object>();
                if (versions?.RootElement.ValueKind == JsonValueKind.Array)
                    foreach (var v in versions.RootElement.EnumerateArray())
                    {
                        string file = "";
                        long size = 0;
                        if (v.TryGetProperty("files", out var files) && files.ValueKind == JsonValueKind.Array)
                            foreach (var f in files.EnumerateArray())
                            {
                                bool primary = f.TryGetProperty("primary", out var pr) && pr.ValueKind == JsonValueKind.True;
                                if (file.Length == 0 || primary)
                                {
                                    file = Str(f, "filename");
                                    size = f.TryGetProperty("size", out var sz) && sz.TryGetInt64(out long sv) ? sv : 0;
                                }
                            }
                        list.Add(new
                        {
                            id = Str(v, "id"),
                            name = Str(v, "name"),
                            number = Str(v, "version_number"),
                            kind = Str(v, "version_type"),
                            date = Str(v, "date_published"),
                            downloads = v.TryGetProperty("downloads", out var vd) && vd.TryGetInt64(out long vdl) ? vdl : 0,
                            loaders = ReadStrings(v, "loaders"),
                            games = ReadStrings(v, "game_versions"),
                            file,
                            size
                        });
                    }

                string ptype = Str(p, "project_type");
                if (ptype.Length == 0) ptype = type;
                string pid = Str(p, "id");
                _titles[pid] = Str(p, "title");
                _iconUrls[pid] = Str(p, "icon_url");
                string slug = Str(p, "slug");
                var (installedSet, updateSet) = await InstanceStateAsync(instanceName, ptype, token);
                token.ThrowIfCancellationRequested();

                Call("setProject", new
                {
                    gen,
                    lang = LanguageManager.CurrentLanguage,
                    id = pid,
                    slug,
                    type = ptype,
                    title = Str(p, "title"),
                    desc = Str(p, "description"),
                    body = Str(p, "body"),
                    icon = Str(p, "icon_url"),
                    downloads = p.TryGetProperty("downloads", out var pd) && pd.TryGetInt64(out long pdl) ? pdl : 0,
                    followers = p.TryGetProperty("followers", out var pf) && pf.TryGetInt64(out long pfl) ? pfl : 0,
                    published = Str(p, "published"),
                    updated = Str(p, "updated"),
                    license = p.TryGetProperty("license", out var lic) && lic.ValueKind == JsonValueKind.Object
                        ? new { id = Str(lic, "id"), name = Str(lic, "name"), url = Str(lic, "url") }
                        : null,
                    client = Str(p, "client_side"),
                    server = Str(p, "server_side"),
                    categories = ReadStrings(p, "categories").Concat(ReadStrings(p, "additional_categories")).Distinct().ToList(),
                    loaders = ReadStrings(p, "loaders"),
                    games = ReadStrings(p, "game_versions"),
                    links,
                    gallery,
                    team,
                    versions = list,
                    installed = installedSet.Contains(pid),
                    hasUpdate = updateSet.Contains(pid),
                    url = $"https://modrinth.com/{ptype}/{Uri.EscapeDataString(slug.Length > 0 ? slug : pid)}"
                });
            }
            catch (OperationCanceledException)
            {
            }
            catch (Exception ex)
            {
                Logger.LogError($"Modrinth project error: {ex.Message}");
                if (!token.IsCancellationRequested)
                    Call("projectError", gen, ex.Message);
            }
        }

        private static string Str(JsonElement e, string name) =>
            e.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() ?? "" : "";

        private static List<string> ReadStrings(JsonElement e, string name)
        {
            var list = new List<string>();
            if (e.TryGetProperty(name, out var arr) && arr.ValueKind == JsonValueKind.Array)
            {
                foreach (var x in arr.EnumerateArray())
                {
                    string? s = x.GetString();
                    if (!string.IsNullOrEmpty(s)) list.Add(s.ToLowerInvariant());
                }
            }
            return list;
        }

        private async Task InstallAsync(JsonElement r)
        {
            string id = GetStr(r, "id") ?? "";
            string type = GetStr(r, "type") ?? "mod";
            string instanceName = GetStr(r, "instance") ?? "";
            string requestedLoader = GetStr(r, "loader") ?? "";
            string requestedVersionId = GetStr(r, "versionId") ?? "";
            string requestedGameVersion = GetStr(r, "version") ?? "";
            string title = _titles.TryGetValue(id, out var t) && t.Length > 0 ? t : id;
            string lblRun = L("Modrinth.Downloading", "Downloading");

            int last = -1;
            long lastTick = 0;
            void Report(int pct)
            {
                pct = Math.Clamp(pct, 0, 100);
                long now = Environment.TickCount64;
                if (pct == last && now - lastTick < ProgressThrottleMs) return;
                last = pct;
                lastTick = now;
                Call("installProgress", id, pct);
                Global("dlCard", id, title, pct, "run", lblRun);
            }

            Global("dlCard", id, title, 0, "run", lblRun);

            try
            {
                List<string> missingDeps = new();
                if (type == "modpack")
                    await InstallModpackAsync(id, requestedVersionId, requestedGameVersion, requestedLoader, Report);
                else
                    missingDeps = await InstallFileAsync(id, type, instanceName, requestedVersionId, Report);

                Call("installDone", id, true, "");
                if (missingDeps.Count > 0)
                    Call("notice", LanguageManager.GetFormatted("Modrinth.DepsMissing", string.Join(", ", missingDeps)));
                Global("dlCard", id, title, 100, "ok", L("Modrinth.Installed", "Download complete"));
            }
            catch (PackSafety.DeclinedException ex)
            {
                Logger.LogInfo($"Modrinth install of {id} declined by the user");
                Call("installDone", id, false, ex.Message);
                Global("dlCard", id, title, 0, "err", ex.Message);
            }
            catch (Exception ex)
            {
                Logger.LogError($"Modrinth install error: {ex.Message}");
                string msg = LanguageManager.GetFormatted("Modrinth.InstallFailed", ex.Message);
                Call("installDone", id, false, msg);
                Global("dlCard", id, title, 0, "err", msg);
            }
        }

        private static async Task<JsonDocument> GetVersionsAsync(string projectId, IReadOnlyList<string>? loaders, string? gameVersion)
        {
            string url = $"https://api.modrinth.com/v2/project/{Uri.EscapeDataString(projectId)}/version";
            var query = new List<string>();

            if (loaders is { Count: > 0 })
                query.Add("loaders=" + Uri.EscapeDataString(JsonSerializer.Serialize(loaders)));
            if (!string.IsNullOrEmpty(gameVersion))
                query.Add("game_versions=" + Uri.EscapeDataString(JsonSerializer.Serialize(new[] { gameVersion })));

            if (query.Count > 0)
                url += "?" + string.Join("&", query);

            using HttpResponseMessage response = await Http.GetAsync(url);
            if (!response.IsSuccessStatusCode)
                throw new Exception(Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.ModrinthApi", (int)response.StatusCode));

            return JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        }

        private static string LoaderName(string? loader) => (loader ?? "").ToLowerInvariant() switch
        {
            "" => "",
            "neoforge" => "NeoForge",
            var l => char.ToUpperInvariant(l[0]) + l[1..]
        };

        private static JsonElement PickFile(JsonElement version, bool preferMrpack = false)
        {
            JsonElement files = version.GetProperty("files");

            if (preferMrpack)
            {
                foreach (JsonElement f in files.EnumerateArray())
                    if ((GetStr(f, "filename") ?? "").EndsWith(".mrpack", StringComparison.OrdinalIgnoreCase))
                        return f;
            }

            foreach (JsonElement f in files.EnumerateArray())
                if (f.TryGetProperty("primary", out var p) && p.ValueKind == JsonValueKind.True)
                    return f;

            foreach (JsonElement f in files.EnumerateArray())
                return f;

            throw new Exception(LanguageManager.Get("Modrinth.NoFileForVersion"));
        }

        /// <summary>
        /// Downloads a file the Modrinth API listed. Files outside Modrinth's CDN, or without a hash to
        /// check, are only downloaded after the user confirms; the content must match the API's hash.
        /// </summary>
        private static async Task DownloadApiFileAsync(JsonElement file, string destPath, Action<int>? progress)
        {
            string url = Str(file, "url");
            string name = Str(file, "filename");
            if (!Uri.TryCreate(url, UriKind.Absolute, out Uri? uri) || uri.Scheme != Uri.UriSchemeHttps)
                throw new Exception(LanguageManager.GetFormatted("Safety.NotHttps", name));

            var hashes = file.TryGetProperty("hashes", out JsonElement h) ? h : default;
            var expected = PackSafety.ExpectedHash(
                hashes.ValueKind == JsonValueKind.Object ? Str(hashes, "sha512") : null,
                hashes.ValueKind == JsonValueKind.Object ? Str(hashes, "sha1") : null);

            if (!PackSafety.IsTrusted(uri) || expected == null)
            {
                Logger.LogWarning($"Modrinth: {name} is not on Modrinth's CDN or has no hash ({uri.IdnHost})");
                if (!await PackSafety.AskAsync(LanguageManager.Get("Safety.FileTitle"),
                        LanguageManager.Get("Safety.FileIntro"),
                        new[] { $"{name}  ({LanguageManager.GetFormatted("Safety.From", uri.IdnHost)})" }))
                    throw new PackSafety.DeclinedException();
            }

            await DownloadToFileAsync(uri.AbsoluteUri, destPath, progress, expected);
        }

        private static async Task DownloadToFileAsync(string url, string destPath, Action<int>? progress,
            (string Hex, System.Security.Cryptography.HashAlgorithmName Algorithm)? expected, CancellationToken ct = default)
        {
            using HttpResponseMessage response = await Http.GetAsync(url, HttpCompletionOption.ResponseHeadersRead, ct);
            if (!response.IsSuccessStatusCode)
                throw new Exception(Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.Download", (int)response.StatusCode));

            long? total = response.Content.Headers.ContentLength;

            string dir = Path.GetDirectoryName(destPath) ?? "";
            if (dir.Length > 0) Directory.CreateDirectory(dir);

            // Written next to the target and moved in at the end, so a failed or cancelled
            // download never leaves a broken jar in mods/.
            string part = destPath + ".part";
            try
            {
            using var hash = expected is { } e ? System.Security.Cryptography.IncrementalHash.CreateHash(e.Algorithm) : null;
            await using (Stream src = await response.Content.ReadAsStreamAsync(ct))
            await using (FileStream dst = File.Create(part))
            {

            byte[] buffer = new byte[81920];
            long done = 0;
            int read;
            int lastPct = -1;
            long lastTick = 0;

            while ((read = await src.ReadAsync(buffer, ct)) > 0)
            {
                await dst.WriteAsync(buffer.AsMemory(0, read), ct);
                hash?.AppendData(buffer, 0, read);
                done += read;

                if (total is > 0)
                {
                    int pct = (int)(done * 100 / total.Value);
                    long now = Environment.TickCount64;
                    if (pct != lastPct && now - lastTick >= ProgressThrottleMs)
                    {
                        lastPct = pct;
                        lastTick = now;
                        progress?.Invoke(pct);
                    }
                }
            }
            }
            if (hash != null && !Convert.ToHexString(hash.GetHashAndReset()).Equals(expected!.Value.Hex, StringComparison.OrdinalIgnoreCase))
                throw new Exception(LanguageManager.GetFormatted("Safety.HashMismatch", Path.GetFileName(destPath)));
            File.Move(part, destPath, overwrite: true);
            }
            catch
            {
                try { File.Delete(part); } catch { }
                throw;
            }

            progress?.Invoke(100);
        }

        /// <summary>
        /// Installs a mod, resource pack or shader into an instance. Mods use the instance's own
        /// loader and Minecraft version (not the search filter), bring their required dependencies,
        /// and replace any other version of the same project already in the folder.
        /// Returns the names of required dependencies that could not be found.
        /// </summary>
        private async Task<List<string>> InstallFileAsync(string projectId, string projectType,
            string instanceName, string requestedVersionId, Action<int> progress)
        {
            Instance target = FindInstance(instanceName)
                ?? throw new Exception(LanguageManager.Get("Modrinth.SelectInstance"));

            // mods are loaded (and locked) by the running game; shaders, resource packs etc. are fine
            bool isMod = projectType == "mod";
            if (isMod && MainBackend.IsInstanceRunning(target))
                throw new Exception(LanguageManager.Get("Modrinth.RunningNoMods"));

            string[] loaders = isMod ? LoadersFor(target) : Array.Empty<string>();
            if (isMod && loaders.Length == 0)
                throw new Exception(LanguageManager.Get("Modrinth.NeedsLoader"));

            string gameVersion = target.MinecraftVersion ?? "";
            string dir = Path.Combine(target.Path, FolderForType(projectType));
            Directory.CreateDirectory(dir);

            try
            {
                var present = await ModrinthFiles.ScanAsync(Http, dir);

                JsonElement version;
                if (!string.IsNullOrEmpty(requestedVersionId))
                {
                    using JsonDocument one = await GetVersionAsync(requestedVersionId);
                    version = one.RootElement.Clone();

                    string expectedProject = Str(version, "project_id");
                    if (expectedProject.Length > 0 &&
                        !string.Equals(expectedProject, projectId, StringComparison.OrdinalIgnoreCase))
                        throw new Exception(LanguageManager.Get("Modrinth.VersionNotInProject"));

                    // a jar for another loader would not load (or would crash the game)
                    if (isMod && !ReadStrings(version, "loaders").Intersect(loaders).Any())
                        throw new Exception(LanguageManager.GetFormatted("Modrinth.WrongLoader", LoaderName(loaders[0])));
                }
                else
                {
                    version = await LatestVersionAsync(projectId, loaders, gameVersion)
                        ?? throw new Exception(LanguageManager.Get("Modrinth.NoCompatibleFile"));
                }

                await InstallVersionAsync(projectId, version, dir, present, progress);

                var missing = new List<string>();
                if (isMod)
                    await InstallDependenciesAsync(version, projectId, loaders, gameVersion, dir, present, missing);

                progress(100);
                return missing;
            }
            catch (HttpRequestException ex) { throw new Exception(Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.Network", ex.Message)); }
            catch (JsonException ex) { throw new Exception(Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.ModrinthResponse", ex.Message)); }
        }

        /// <summary>Newest compatible version, preferring releases over betas/alphas.</summary>
        private static async Task<JsonElement?> LatestVersionAsync(string projectId, IReadOnlyList<string> loaders, string gameVersion)
        {
            using JsonDocument doc = await GetVersionsAsync(projectId, loaders,
                string.IsNullOrEmpty(gameVersion) ? null : gameVersion);
            if (doc.RootElement.ValueKind != JsonValueKind.Array || doc.RootElement.GetArrayLength() == 0)
                return null;

            var list = doc.RootElement.EnumerateArray().ToList();
            JsonElement pick = list.FirstOrDefault(v => Str(v, "version_type") == "release");
            if (pick.ValueKind == JsonValueKind.Undefined) pick = list[0];
            return pick.Clone();
        }

        /// <summary>Downloads a version's file into the folder and removes other versions of the same project.</summary>
        private static async Task InstallVersionAsync(string projectId, JsonElement version, string dir,
            List<ModrinthFiles.LocalFile> present, Action<int>? progress)
        {
            JsonElement file = PickFile(version);
            string filename = Path.GetFileName(file.GetProperty("filename").GetString()!);
            if (filename.Length == 0 || filename.TrimEnd('.', ' ').Length == 0 || filename.Contains(':'))
                throw new Exception(LanguageManager.GetFormatted("Modrinth.InvalidPackPath", filename));
            string dest = Path.Combine(dir, filename);

            await DownloadApiFileAsync(file, dest, progress);

            foreach (var old in present.Where(f => string.Equals(f.ProjectId, projectId, StringComparison.OrdinalIgnoreCase)).ToList())
            {
                if (!string.Equals(Path.GetFullPath(old.Path), Path.GetFullPath(dest), StringComparison.OrdinalIgnoreCase))
                {
                    try { File.Delete(old.Path); }
                    catch (Exception ex) { Logger.LogError($"Modrinth: could not remove old file {old.Path}: {ex.Message}"); }
                }
                present.Remove(old);
            }
            present.Add(new ModrinthFiles.LocalFile(dest, "", projectId, Str(version, "id")));
        }

        /// <summary>Installs required dependencies (and theirs) that are not in the folder yet.</summary>
        private async Task InstallDependenciesAsync(JsonElement root, string rootProject, string[] loaders,
            string gameVersion, string dir, List<ModrinthFiles.LocalFile> present, List<string> missing)
        {
            var queue = new Queue<JsonElement>();
            queue.Enqueue(root);
            var seen = new HashSet<string>(StringComparer.OrdinalIgnoreCase) { rootProject };
            int installedCount = 0;

            while (queue.Count > 0 && installedCount < 50)
            {
                JsonElement current = queue.Dequeue();
                if (!current.TryGetProperty("dependencies", out JsonElement deps) || deps.ValueKind != JsonValueKind.Array)
                    continue;

                foreach (JsonElement dep in deps.EnumerateArray())
                {
                    if (Str(dep, "dependency_type") != "required") continue;

                    string depProject = Str(dep, "project_id");
                    string depVersionId = Str(dep, "version_id");
                    try
                    {
                        JsonElement? depVersion = null;
                        if (depVersionId.Length > 0)
                        {
                            using JsonDocument one = await GetVersionAsync(depVersionId);
                            JsonElement v = one.RootElement.Clone();
                            if (depProject.Length == 0) depProject = Str(v, "project_id");
                            // a pinned version for another loader is useless; look for a compatible one instead
                            if (ReadStrings(v, "loaders").Intersect(loaders).Any()) depVersion = v;
                        }
                        if (depProject.Length == 0 || !seen.Add(depProject)) continue;
                        if (present.Any(f => string.Equals(f.ProjectId, depProject, StringComparison.OrdinalIgnoreCase)))
                            continue;

                        depVersion ??= await LatestVersionAsync(depProject, loaders, gameVersion);
                        if (depVersion == null)
                        {
                            missing.Add(await ProjectTitleAsync(depProject));
                            continue;
                        }

                        await InstallVersionAsync(depProject, depVersion.Value, dir, present, null);
                        installedCount++;
                        queue.Enqueue(depVersion.Value);
                    }
                    catch (Exception ex)
                    {
                        Logger.LogError($"Modrinth dependency {depProject} failed: {ex.Message}");
                        if (depProject.Length > 0) missing.Add(await ProjectTitleAsync(depProject));
                    }
                }
            }
        }

        private static async Task<string> ProjectTitleAsync(string projectId)
        {
            if (_titles.TryGetValue(projectId, out string? t) && t.Length > 0) return t;
            try
            {
                using JsonDocument doc = JsonDocument.Parse(
                    await Http.GetStringAsync($"https://api.modrinth.com/v2/project/{Uri.EscapeDataString(projectId)}"));
                string title = Str(doc.RootElement, "title");
                if (title.Length > 0) { _titles[projectId] = title; return title; }
            }
            catch { }
            return projectId;
        }

        private static async Task<JsonDocument> GetVersionAsync(string versionId)
        {
            string url = $"https://api.modrinth.com/v2/version/{Uri.EscapeDataString(versionId)}";
            using HttpResponseMessage response = await Http.GetAsync(url);
            if (!response.IsSuccessStatusCode)
                throw new Exception(Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.ModrinthApi", (int)response.StatusCode));
            return JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        }
        private async Task InstallModpackAsync(string projectId, string requestedVersionId,
                                        string gameVersion, string loader, Action<int> progress)
        {
            try
            {
                // Packs publish one version per loader (and game version); without the loader
                // filter the newest version wins, e.g. a Fabric build when Forge was selected.
                using JsonDocument doc = !string.IsNullOrEmpty(requestedVersionId)
                    ? await GetVersionAsync(requestedVersionId)
                    : await GetVersionsAsync(projectId,
                        string.IsNullOrEmpty(loader) ? null : new[] { loader },
                        string.IsNullOrEmpty(gameVersion) ? null : gameVersion);

                JsonElement selected;
                if (!string.IsNullOrEmpty(requestedVersionId))
                {
                    selected = doc.RootElement;

                    string expectedProject = Str(selected, "project_id");
                    if (expectedProject.Length > 0 &&
                        !string.Equals(expectedProject, projectId, StringComparison.OrdinalIgnoreCase))
                        throw new Exception(LanguageManager.Get("Modrinth.VersionNotInProject"));
                }
                else
                {
                    JsonElement versions = doc.RootElement;
                    if (versions.ValueKind != JsonValueKind.Array || versions.GetArrayLength() == 0)
                    {
                        string what = string.Join(" ", new[] { LoaderName(loader), gameVersion }
                            .Where(x => !string.IsNullOrEmpty(x)));
                        throw new Exception(what.Length == 0
                            ? Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.ModpackNoVersion")
                            : Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.ModpackNoVersionFor", what));
                    }
                    static bool HasMrpack(JsonElement v) => v.GetProperty("files").EnumerateArray()
                        .Any(f => (GetStr(f, "filename") ?? "")
                            .EndsWith(".mrpack", StringComparison.OrdinalIgnoreCase));

                    // Some packs tag one version with several loaders (e.g. fabric + forge), so the
                    // API filter alone can still return a build for another loader. Prefer versions
                    // tagged only with the selected loader, then any match (newest first).
                    bool OnlyLoader(JsonElement v) =>
                        !string.IsNullOrEmpty(loader) &&
                        v.TryGetProperty("loaders", out JsonElement ls) &&
                        ls.ValueKind == JsonValueKind.Array &&
                        ls.GetArrayLength() == 1 &&
                        string.Equals(ls[0].GetString(), loader, StringComparison.OrdinalIgnoreCase);

                    var list = versions.EnumerateArray().ToList();
                    selected = list.FirstOrDefault(v => OnlyLoader(v) && HasMrpack(v));
                    if (selected.ValueKind == JsonValueKind.Undefined)
                        selected = list.FirstOrDefault(HasMrpack);
                    if (selected.ValueKind == JsonValueKind.Undefined)
                        selected = list[0];
                }

                JsonElement file = PickFile(selected, preferMrpack: true);
                string versionId = Str(selected, "id");

                string tempPath = Path.Combine(Path.GetTempPath(),
                    $"nelian_modpack_{Guid.NewGuid():N}.mrpack");

                try
                {
                    await DownloadApiFileAsync(file, tempPath, p => progress(p * 40 / 100));

                    bool success = await MrPackInstaller.InstallAsync(tempPath,
                        onProgress: (status, current, total) =>
                        {
                            if (total > 0) progress(40 + (int)(60.0 * current / total));
                        },
                        iconUrl: _iconUrls.TryGetValue(projectId, out var icon) ? icon : null);

                    if (!success) throw new Exception(LanguageManager.Get("Modrinth.ModpackInstallFailed"));

                    progress(100);
                    SendInstances();
                }
                finally { try { File.Delete(tempPath); } catch { } }
            }
            catch (HttpRequestException ex) { throw new Exception(Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.Network", ex.Message)); }
            catch (JsonException ex) { throw new Exception(Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.ModrinthResponse", ex.Message)); }
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                try { _searchCts?.Cancel(); } catch { }
                MainBackend.GameStateChanged -= OnGameStateChanged;

                _view?.Dispose();
            }

            base.Dispose(disposing);
        }
    }
}
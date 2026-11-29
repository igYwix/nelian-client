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
        private static readonly ConcurrentDictionary<string, string> _installedVersions = new();

        private WebView webView21 = null!;
        private bool _webViewReady;
        private List<string> _i18nKeys = new List<string>();
        private CancellationTokenSource? _searchCts;

        public event EventHandler? BackRequested;

        private readonly TaskCompletionSource _readyTcs = new(TaskCreationOptions.RunContinuationsAsynchronously);
        public Task ReadyTask => _readyTcs.Task;
        private void Global(string fn, params object?[] args)
        {
            string joined = string.Join(",", args.Select(a => JsonSerializer.Serialize(a)));
            SendJavascript($"window.{fn}&&{fn}({joined});");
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
                webView21 = new WebView("modrinth_discover");
                webView21.WebMessageReceived += WebView_WebMessageReceived;
                await WallpaperService.NavigateAsync(webView21, "modrinth_discover", Nelian.Services.UI.HTML.ModrinthIndex.Html);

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
                SendLanguage();
                SendJavascript("window.wpSync&&wpSync();");
            }
        }
        private static string? GetStr(JsonElement r, string name) =>
            r.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() : null;

        private static int? GetInt(JsonElement r, string name) =>
            r.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.Number && v.TryGetInt32(out int i) ? i : null;

        private void WebView_WebMessageReceived(object? sender, WebMessageEventArgs e)
        {
            try
            {
                string raw;
                try { raw = e.TryGetWebMessageAsString(); }
                catch (ArgumentException) { raw = e.WebMessageAsJson; }

                using JsonDocument document = JsonDocument.Parse(raw);
                JsonElement root = document.RootElement.Clone();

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

        private void SendJavascript(string javascript)
        {
            if (IsDisposed)
                return;

            if (InvokeRequired)
            {
                try { BeginInvoke(new Action<string>(SendJavascript), javascript); } catch { }
                return;
            }

            if (!_webViewReady || webView21 == null)
                return;

            try { _ = webView21.ExecuteScriptAsync(javascript); }
            catch (Exception ex) { Logger.LogError($"ModrinthBackend JS execution error: {ex.Message}"); }
        }

        private void Call(string fn, params object?[] args)
        {
            string joined = string.Join(",", args.Select(a => JsonSerializer.Serialize(a)));
            SendJavascript($"window.nelian?.{fn}({joined});");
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

        private static bool IsInstalled(string projectId, string type)
        {
            try
            {
                if (string.IsNullOrEmpty(projectId))
                    return false;

                string folder = FolderForType(type);
                foreach (var inst in InstanceManager.GetAll())
                {
                    string dir = Path.Combine(inst.Path, folder);
                    if (!Directory.Exists(dir)) continue;

                    foreach (var f in Directory.EnumerateFiles(dir))
                    {
                        string name = Path.GetFileNameWithoutExtension(f);
                        if (name.Contains(projectId, StringComparison.OrdinalIgnoreCase))
                            return true;
                    }
                }
            }
            catch { }
            return false;
        }

        private static async Task<bool> HasUpdateAsync(string projectId, string type)
        {
            try
            {
                if (string.IsNullOrEmpty(projectId))
                    return false;

                if (!_installedVersions.TryGetValue(projectId, out var installedId))
                    return false;

                using JsonDocument doc = await GetVersionsAsync(projectId, null, null);
                JsonElement versions = doc.RootElement;
                if (versions.ValueKind != JsonValueKind.Array || versions.GetArrayLength() == 0)
                    return false;

                string latestId = Str(versions[0], "id");
                return latestId.Length > 0 && latestId != installedId;
            }
            catch
            {
                return false;
            }
        }

        private async Task SearchAsync(JsonElement r)
        {
            int gen = GetInt(r, "gen") ?? 0;
            string query = GetStr(r, "query") ?? "";
            string type = GetStr(r, "type") ?? "mod";
            string loader = GetStr(r, "loader") ?? "";
            string version = GetStr(r, "version") ?? "";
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
                    throw new Exception($"API Error: {(int)response.StatusCode} {response.ReasonPhrase}");

                string json = await response.Content.ReadAsStringAsync(token);
                token.ThrowIfCancellationRequested();

                using JsonDocument document = JsonDocument.Parse(json);
                JsonElement root = document.RootElement;

                int total = root.TryGetProperty("total_hits", out var th) && th.TryGetInt32(out int tv) ? tv : 0;
                int totalPages = total <= 0 ? 1 : (int)Math.Ceiling(total / (double)PageSize);

                var rawHits = root.GetProperty("hits").EnumerateArray().ToList();
                var hitObjects = new object[rawHits.Count];
                var tasks = new List<Task>(rawHits.Count);

                for (int i = 0; i < rawHits.Count; i++)
                {
                    int idx = i;
                    JsonElement item = rawHits[i];

                    tasks.Add(Task.Run(async () =>
                    {
                        var categories = ReadStrings(item, "categories");
                        string loaders = string.Join(", ", categories.Where(c =>
                            c == "fabric" || c == "forge" || c == "quilt" || c == "neoforge"));

                        string projectId = Str(item, "project_id");
                        _titles[projectId] = Str(item, "title");
                        _iconUrls[projectId] = Str(item, "icon_url");
                        bool installed = IsInstalled(projectId, type);
                        bool hasUpdate = installed && await HasUpdateAsync(projectId, type);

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
                    }));
                }

                await Task.WhenAll(tasks);
                token.ThrowIfCancellationRequested();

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
                                : $"API Error: {(int)res.StatusCode} {res.ReasonPhrase}");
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
                    installed = IsInstalled(pid, ptype),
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
                if (type == "modpack")
                    await InstallModpackAsync(id, requestedVersionId, requestedGameVersion, Report);
                else
                    await InstallFileAsync(id, type, instanceName, requestedLoader,
                                           requestedVersionId, Report);

                Call("installDone", id, true, "");
                Global("dlCard", id, title, 100, "ok", L("Modrinth.Installed", "Download complete"));
            }
            catch (Exception ex)
            {
                Logger.LogError($"Modrinth install error: {ex.Message}");
                string msg = LanguageManager.GetFormatted("Modrinth.InstallFailed", ex.Message);
                Call("installDone", id, false, msg);
                Global("dlCard", id, title, 0, "err", msg);
            }
        }

        private static async Task<JsonDocument> GetVersionsAsync(string projectId, string? loader, string? gameVersion)
        {
            string url = $"https://api.modrinth.com/v2/project/{Uri.EscapeDataString(projectId)}/version";
            var query = new List<string>();

            if (!string.IsNullOrEmpty(loader))
                query.Add("loaders=" + Uri.EscapeDataString(JsonSerializer.Serialize(new[] { loader })));
            if (!string.IsNullOrEmpty(gameVersion))
                query.Add("game_versions=" + Uri.EscapeDataString(JsonSerializer.Serialize(new[] { gameVersion })));

            if (query.Count > 0)
                url += "?" + string.Join("&", query);

            using HttpResponseMessage response = await Http.GetAsync(url);
            if (!response.IsSuccessStatusCode)
                throw new Exception($"API Error: {(int)response.StatusCode} {response.ReasonPhrase}");

            return JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        }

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

        private static async Task DownloadToFileAsync(string url, string destPath, Action<int>? progress, CancellationToken ct = default)
        {
            using HttpResponseMessage response = await Http.GetAsync(url, HttpCompletionOption.ResponseHeadersRead, ct);
            if (!response.IsSuccessStatusCode)
                throw new Exception($"Download failed: {response.StatusCode}");

            long? total = response.Content.Headers.ContentLength;

            string dir = Path.GetDirectoryName(destPath) ?? "";
            if (dir.Length > 0) Directory.CreateDirectory(dir);

            await using Stream src = await response.Content.ReadAsStreamAsync(ct);
            await using FileStream dst = File.Create(destPath);

            byte[] buffer = new byte[81920];
            long done = 0;
            int read;
            int lastPct = -1;
            long lastTick = 0;

            while ((read = await src.ReadAsync(buffer, ct)) > 0)
            {
                await dst.WriteAsync(buffer.AsMemory(0, read), ct);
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

            progress?.Invoke(100);
        }

        private async Task InstallFileAsync(string projectId, string projectType,
     string instanceName, string requestedLoader, string requestedVersionId,
     Action<int> progress)
        {
            var instances = InstanceManager.GetAll();
            var target = instances.FirstOrDefault(i =>
                string.Equals(i.Name, instanceName, StringComparison.Ordinal));

            if (target == null)
                throw new Exception(LanguageManager.Get("Modrinth.SelectInstance"));

            // mods are loaded (and locked) by the running game; shaders, resource packs etc. are fine
            if (projectType == "mod" && MainBackend.IsInstanceRunning(target))
                throw new Exception(LanguageManager.Get("Modrinth.RunningNoMods"));

            string? loader = null;
            if (!string.IsNullOrWhiteSpace(requestedLoader))
            {
                loader = requestedLoader.ToLowerInvariant();
            }
            else if (projectType == "mod" && !string.IsNullOrWhiteSpace(target.Loader))
            {
                string l = target.Loader.ToLowerInvariant();
                if (l != "vanilla") loader = l;
            }

            try
            {
                using JsonDocument doc = !string.IsNullOrEmpty(requestedVersionId)
                    ? await GetVersionAsync(requestedVersionId)
                    : await GetVersionsAsync(projectId, loader, target.MinecraftVersion);

                JsonElement versionEntry;
                if (!string.IsNullOrEmpty(requestedVersionId))
                {
                    versionEntry = doc.RootElement;

                    string expectedProject = Str(versionEntry, "project_id");
                    if (expectedProject.Length > 0 &&
                        !string.Equals(expectedProject, projectId, StringComparison.OrdinalIgnoreCase))
                        throw new Exception(LanguageManager.Get("Modrinth.VersionNotInProject"));
                }
                else
                {
                    JsonElement versions = doc.RootElement;
                    if (versions.ValueKind != JsonValueKind.Array || versions.GetArrayLength() == 0)
                        throw new Exception(LanguageManager.Get("Modrinth.NoCompatibleFile"));
                    versionEntry = versions[0];
                }

                JsonElement file = PickFile(versionEntry);
                string fileUrl = file.GetProperty("url").GetString()!;
                string filename = Path.GetFileName(file.GetProperty("filename").GetString()!);
                string versionId = Str(versionEntry, "id");

                string folder = FolderForType(projectType);
                string dir = Path.Combine(target.Path, folder);
                Directory.CreateDirectory(dir);

                await DownloadToFileAsync(fileUrl, Path.Combine(dir, filename), progress);

                if (versionId.Length > 0)
                    _installedVersions[projectId] = versionId;

                progress(100);
            }
            catch (HttpRequestException ex) { throw new Exception($"Network error: {ex.Message}"); }
            catch (JsonException ex) { throw new Exception($"Invalid API response: {ex.Message}"); }
        }

        private static async Task<JsonDocument> GetVersionAsync(string versionId)
        {
            string url = $"https://api.modrinth.com/v2/version/{Uri.EscapeDataString(versionId)}";
            using HttpResponseMessage response = await Http.GetAsync(url);
            if (!response.IsSuccessStatusCode)
                throw new Exception($"API Error: {(int)response.StatusCode} {response.ReasonPhrase}");
            return JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        }
        private async Task InstallModpackAsync(string projectId, string requestedVersionId,
                                        string gameVersion, Action<int> progress)
        {
            try
            {
                using JsonDocument doc = !string.IsNullOrEmpty(requestedVersionId)
                    ? await GetVersionAsync(requestedVersionId)
                    : await GetVersionsAsync(projectId, null,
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
                        throw new Exception(string.IsNullOrEmpty(gameVersion)
                            ? "No versions found for this modpack."
                            : $"No version of this modpack supports Minecraft {gameVersion}.");
                    }
                    selected = versions[0];
                    foreach (JsonElement v in versions.EnumerateArray())
                    {
                        bool hasMrpack = v.GetProperty("files").EnumerateArray()
                            .Any(f => (GetStr(f, "filename") ?? "")
                                .EndsWith(".mrpack", StringComparison.OrdinalIgnoreCase));
                        if (hasMrpack) { selected = v; break; }
                    }
                }

                JsonElement file = PickFile(selected, preferMrpack: true);
                string fileUrl = file.GetProperty("url").GetString()!;
                string versionId = Str(selected, "id");

                string tempPath = Path.Combine(Path.GetTempPath(),
                    $"nelian_modpack_{Guid.NewGuid():N}.mrpack");

                try
                {
                    await DownloadToFileAsync(fileUrl, tempPath, p => progress(p * 40 / 100));

                    bool success = await MrPackInstaller.InstallAsync(tempPath,
                        onProgress: (status, current, total) =>
                        {
                            if (total > 0) progress(40 + (int)(60.0 * current / total));
                        },
                        iconUrl: _iconUrls.TryGetValue(projectId, out var icon) ? icon : null);

                    if (!success) throw new Exception(LanguageManager.Get("Modrinth.ModpackInstallFailed"));
                    if (versionId.Length > 0) _installedVersions[projectId] = versionId;

                    progress(100);
                    SendInstances();
                }
                finally { try { File.Delete(tempPath); } catch { } }
            }
            catch (HttpRequestException ex) { throw new Exception($"Network error: {ex.Message}"); }
            catch (JsonException ex) { throw new Exception($"Invalid API response: {ex.Message}"); }
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                try { _searchCts?.Cancel(); } catch { }
                MainBackend.GameStateChanged -= OnGameStateChanged;

                if (webView21 != null)
                {
                    if (webView21 != null)
                        webView21.WebMessageReceived -= WebView_WebMessageReceived;

                    webView21.Dispose();
                    webView21 = null!;
                }
            }

            base.Dispose(disposing);
        }
    }
}
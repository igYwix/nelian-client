using Nelian.Pages;
using Nelian.Platform;
using Nelian.Helper;
using Nelian.Services.LogService;
using Nelian.Services.Modrinth;
using Nelian.Services.UI.HTML;
using Nelian.Services.UI.LanguageService;
using System.Collections.Concurrent;
using System.Diagnostics;
using System.IO.Compression;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace Nelian.Services.UI.Backend
{
    public sealed record Prog(string Status, int Value, int Max, string Detail);

    public class ModrinthMainBackend : WebPage
    {
        public event EventHandler? DiscoverRequested;
        public event EventHandler? BackRequested;

        public Func<Instance, IProgress<Prog>, Task<Process?>>? LaunchFunc { get; set; }

        private FormView _view = null!;
        private readonly InstancesForm _form = new();
        private bool _ready;
        private bool _busy;
        private List<string> _keys = new List<string>();

        public ModrinthMainBackend()
        {

            // The page is a Nelian.Forms form (Pages/InstancesForm); it sends the old page's { action } messages.
            _form.Send += root => _ = HandleAsync(root);
            _form.Toasted += (m, ok) => Cards.Message(m, ok);
            SettingsHelper.SettingsChanged += OnSettingsChanged;
            MainBackend.GameStateChanged += OnGameStateChanged;

            InitializeWebView();
        }

        private readonly TaskCompletionSource _readyTcs = new(TaskCreationOptions.RunContinuationsAsynchronously);
        public Task ReadyTask => _readyTcs.Task;

        private async void InitializeWebView()
        {
            try
            {
                _view = new FormView("modrinth", _form);
                await _view.LoadAsync();

                _ready = true;
            }
            catch (Exception ex)
            {
                Logger.LogError($"ModrinthMainBackend WebView initialization failed: {ex.Message}");
            }
        }

        protected override void OnVisibleChanged(EventArgs e)
        {
            base.OnVisibleChanged(e);

            if (Visible && _ready)
            {
                FormView.UseLauncherStrings();
                LoadInstances();
            }
        }

        // Only Play stays locked while a game runs (one game at a time); everything else is free.
        private void OnGameStateChanged(bool running)
        {
            if (IsDisposed || !_ready)
                return;
            Ui(f => f.SetGame(running));
        }

        private void OnSettingsChanged(object? sender, EventArgs e)
        {
            if (IsDisposed)
                return;
            SendLanguage();
            LoadInstances();
        }

        private async Task HandleAsync(JsonElement root)
        {
            try
            {

                string? action = GetStr(root, "action");
                string? name = GetStr(root, "name");
                string? tab = GetStr(root, "tab");
                string? file = GetStr(root, "file");
                bool enable = root.TryGetProperty("enable", out JsonElement en) && en.ValueKind == JsonValueKind.True;

                switch (action)
                {
                    case "get_state":
                        _readyTcs.TrySetResult();
                        if (root.TryGetProperty("keys", out JsonElement keys) && keys.ValueKind == JsonValueKind.Array)
                        {
                            _keys = keys.EnumerateArray()
                                .Select(k => k.GetString() ?? "")
                                .Where(k => k.Length > 0)
                                .ToList();
                        }
                        SendLanguage();
                        LoadInstances();
                        break;

                    case "back":
                        BackRequested?.Invoke(this, EventArgs.Empty);
                        break;

                    case "discover":
                        DiscoverRequested?.Invoke(this, EventArgs.Empty);
                        break;

                    case "import":
                        await ImportAsync();
                        break;

                    case "play":
                        if (Find(name) is Instance play)
                            await PlayAsync(play);
                        break;

                    case "folder":
                        if (Find(name) is Instance folder && Directory.Exists(folder.Path))
                            Os.OpenFolder(folder.Path);
                        break;

                    case "icon":
                        if (Find(name) is Instance pick)
                            PickIcon(pick);
                        break;

                    case "save_icon":
                        if (Find(name) is Instance save)
                            SaveIcon(save, GetStr(root, "data"));
                        break;

                    case "icon_remove":
                        if (Find(name) is Instance noIcon)
                            RemoveIcon(noIcon);
                        break;

                    case "ask_delete":
                        _ = AskDelete(name);
                        break;

                    case "ask_rename":
                        _ = AskRename(name);
                        break;

                    case "delete":
                        if (Find(name) is Instance delete && !MainBackend.IsInstanceRunning(delete))
                        {
                            InstanceManager.Delete(delete.Name);
                            LoadInstances();
                        }
                        break;

                    case "game_versions":
                        await SendGameVersionsAsync(GetStr(root, "loader") ?? "vanilla");
                        break;

                    case "loader_versions":
                        await SendLoaderVersionsAsync(GetStr(root, "loader") ?? "", GetStr(root, "mc") ?? "");
                        break;

                    case "create":
                        Create(GetStr(root, "name"), GetStr(root, "loader"), GetStr(root, "mc"), GetStr(root, "lv"));
                        break;

                    case "export":
                        if (Find(name) is Instance ex)
                            await ExportAsync(ex);
                        break;

                    case "rename":
                        if (Find(name) is Instance rn && !MainBackend.IsInstanceRunning(rn))
                            Rename(rn, GetStr(root, "newName"));
                        break;

                    case "get_content":
                        if (Find(name) is Instance gi)
                            await SendContentAsync(gi);
                        break;

                    case "toggle_content":
                        if (Find(name) is Instance ti && tab != null && file != null)
                            ToggleContent(ti, tab, file, enable);
                        break;
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"ModrinthMainBackend message error: {ex.Message}");
                SendError(ex.Message);
            }
        }

        private static string? GetStr(JsonElement r, string name) =>
            r.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() : null;

        private static string Get(string key) => LanguageManager.Get(key);

        private static string GetOr(string key, string fallback)
        {
            return LanguageManager.Get(key, fallback);
        }

        private static string Q(string value) => JsonSerializer.Serialize(value);

        private static readonly HashSet<string> Loaders = new() { "vanilla", "fabric", "forge", "neoforge" };

        private async Task SendGameVersionsAsync(string loader)
        {
            try
            {
                var list = await LoaderVersions.GetGameVersionsAsync(loader);
                Ui(f => f.SetGameVersions(loader, list.ToList()));
            }
            catch (Exception ex)
            {
                Logger.LogError($"Game versions error ({loader}): {ex.Message}");
                Ui(f => f.VersionsFailed(string.Format(GetOr("Modrinth.VersionsError", "Could not load versions: {0}"), ex.Message)));
            }
        }

        private async Task SendLoaderVersionsAsync(string loader, string mc)
        {
            try
            {
                var list = await LoaderVersions.GetLoaderVersionsAsync(loader, mc);
                var data = list.Select(v => (v.V, v.S)).ToList();
                Ui(f => f.SetLoaderVersions(loader, mc, data));
            }
            catch (Exception ex)
            {
                Logger.LogError($"Loader versions error ({loader} {mc}): {ex.Message}");
                Ui(f => f.VersionsFailed(string.Format(GetOr("Modrinth.VersionsError", "Could not load versions: {0}"), ex.Message)));
            }
        }

        private void Create(string? name, string? loader, string? mc, string? lv)
        {
            if (_busy)
                return;

            name = (name ?? "").Trim();
            loader = (loader ?? "").ToLowerInvariant();
            lv = (lv ?? "").Trim();

            try
            {
                if (name.Length == 0 || string.IsNullOrWhiteSpace(mc) || !Loaders.Contains(loader) || (loader != "vanilla" && lv.Length == 0))
                    throw new ArgumentException(GetOr("Modrinth.CreateInvalid", "Fill in all fields."));

                if (InstanceManager.GetAll().Any(i => string.Equals(i.Name, name, StringComparison.OrdinalIgnoreCase)))
                {
                    SendError(string.Format(GetOr("Modrinth.RenameExists", "'{0}' already exists."), name));
                    return;
                }

                // Loader ilk "Oynat"ta ResolveVersionAsync ile kurulur.
                InstanceManager.Create(name, mc, loader, loader == "vanilla" ? "" : lv);
                LoadInstances();
                Ui(f => f.Created(name, Get("Modrinth.InstanceCreated")));
            }
            catch (Exception ex)
            {
                Logger.LogError($"Create instance error: {ex.Message}");
                SendError(string.Format(GetOr("Modrinth.CreateError", "Could not create instance: {0}"), ex.Message));
            }
        }

        private async Task ExportAsync(Instance instance)
        {
            if (_busy)
                return;

            using var dialog = new SaveFileDialog
            {
                Filter = Get("Modrinth.PackFilter"),
                Title = GetOr("Modrinth.ExportPack", "Export as .mrpack"),
                FileName = instance.Name + ".mrpack",
                DefaultExt = "mrpack"
            };

            if (dialog.ShowDialog() != DialogResult.OK)
                return;

            string status = GetOr("Modrinth.Exporting", "Exporting");
            SetBusy(true);

            try
            {
                ShowProgress(instance.Name, status, 0);
                await MrPackExporter.ExportAsync(instance, dialog.FileName,
                    (step, pct) => ShowProgress(instance.Name, status, pct));
                ShowResult("ok", instance.Name, string.Format(GetOr("Modrinth.Exported", "Exported '{0}'"), instance.Name));
            }
            catch (Exception ex)
            {
                Logger.LogError($"Export error: {ex.Message}");
                ShowResult("err", instance.Name, string.Format(GetOr("Modrinth.ExportError", "Export failed: {0}"), ex.Message));
            }
            finally
            {
                SetBusy(false);
            }
        }

        private void Rename(Instance instance, string? newName)
        {
            if (_busy)
                return;

            string name = (newName ?? "").Trim();
            if (name.Length == 0 || name == instance.Name)
            {
                LoadInstances();
                return;
            }

            try
            {
                if (InstanceManager.GetAll().Any(i => i.Name != instance.Name && string.Equals(i.Name, name, StringComparison.OrdinalIgnoreCase)))
                {
                    SendError(string.Format(GetOr("Modrinth.RenameExists", "'{0}' already exists."), name));
                    LoadInstances();
                    return;
                }

                InstanceManager.Rename(instance.Name, name);
            }
            catch (IOException ex)
            {
                Logger.LogError($"Rename error: {ex.Message}");
                SendError(GetOr("Modrinth.RenameInUse", "Folder is in use. Close the game and try again."));
            }
            catch (Exception ex)
            {
                Logger.LogError($"Rename error: {ex.Message}");
                SendError(string.Format(GetOr("Modrinth.RenameError", "Rename failed: {0}"), ex.Message));
            }

            LoadInstances();
        }

        private static Instance? Find(string? name) =>
            string.IsNullOrWhiteSpace(name) ? null : InstanceManager.GetAll().FirstOrDefault(x => x.Name == name);

        private static (string label, string color) GetLoader(string? loader) => loader?.ToLower() switch
        {
            "fabric" => (Get("Modrinth.Fabric"), "#dc823c"),
            "forge" => (Get("Modrinth.Forge"), "#8c78ff"),
            "neoforge" => ("NeoForge", "#ff8c3c"),
            "quilt" => (Get("Modrinth.Quilt"), "#965adc"),
            _ => ("Vanilla", "#b66cff")
        };

        // ------------------------------------------------------------------ instance icon

        private const long MaxPickedImageBytes = 25L * 1024 * 1024;
        private const string PngDataPrefix = "data:image/png;base64,";

        /// <summary>Picks a picture; the page crops and scales it (canvas, every platform) and sends back a PNG.</summary>
        private void PickIcon(Instance instance)
        {
            string file;
            using (var dialog = new OpenFileDialog
            {
                Title = Get(string.IsNullOrEmpty(InstanceManager.IconDataUri(instance)) ? "Modrinth.SetIcon" : "Modrinth.ChangeIcon"),
                Filter = Get("Modrinth.IconFilter") + "|*.png;*.jpg;*.jpeg;*.webp;*.gif;*.bmp",
                Multiselect = false
            })
            {
                if (dialog.ShowDialog() != DialogResult.OK || string.IsNullOrEmpty(dialog.FileName))
                    return;
                file = dialog.FileName;
            }

            try
            {
                var fi = new FileInfo(file);
                if (!fi.Exists || fi.Length == 0 || fi.Length > MaxPickedImageBytes)
                {
                    SendError(Get("Modrinth.IconFailed"));
                    return;
                }
                string mime = Path.GetExtension(file).ToLowerInvariant() switch
                {
                    ".jpg" or ".jpeg" => "image/jpeg",
                    ".webp" => "image/webp",
                    ".gif" => "image/gif",
                    ".bmp" => "image/bmp",
                    _ => "image/png"
                };
                string uri = "data:" + mime + ";base64," + Convert.ToBase64String(File.ReadAllBytes(file));
                string name = instance.Name;
                _ = CropAndSave(name, uri);
            }
            catch (Exception ex)
            {
                Logger.LogError($"Icon pick error: {ex.Message}");
                SendError(Get("Modrinth.IconFailed"));
            }
        }

        /// <summary>The cropped 256 px PNG from the page becomes the instance's icon.png.</summary>
        private void SaveIcon(Instance instance, string? data)
        {
            try
            {
                if (data == null || !data.StartsWith(PngDataPrefix, StringComparison.Ordinal))
                    throw new InvalidDataException("not a PNG data URI");
                byte[] png = Convert.FromBase64String(data[PngDataPrefix.Length..]);
                bool isPng = png.Length > 8 && png[0] == 0x89 && png[1] == (byte)'P' && png[2] == (byte)'N' && png[3] == (byte)'G';
                if (!isPng || png.Length > InstanceManager.MaxIconBytes)
                    throw new InvalidDataException("bad PNG");

                File.WriteAllBytes(Path.Combine(instance.Path, InstanceManager.IconFile), png);
                instance.Icon = InstanceManager.IconFile;
                InstanceManager.SaveInstance(instance);
                LoadInstances();
            }
            catch (Exception ex)
            {
                Logger.LogError($"Icon save error: {ex.Message}");
                SendError(Get("Modrinth.IconFailed"));
            }
        }

        private void RemoveIcon(Instance instance)
        {
            try
            {
                if (!string.IsNullOrEmpty(instance.Icon))
                {
                    string file = Path.Combine(instance.Path, Path.GetFileName(instance.Icon));
                    if (File.Exists(file))
                        File.Delete(file);
                }
                instance.Icon = "";
                InstanceManager.SaveInstance(instance);
                LoadInstances();
            }
            catch (Exception ex)
            {
                Logger.LogError($"Icon remove error: {ex.Message}");
                SendError(Get("Modrinth.IconFailed"));
            }
        }

        /// <summary>Delete question in the shell dialog; on yes the page animates the row out and sends "delete".</summary>
        private async Task AskDelete(string? name)
        {
            if (Find(name) is not Instance i || MainBackend.IsInstanceRunning(i))
                return;
            bool yes = await AppHost.ConfirmAsync(Get("Modrinth.DeleteTitle"), string.Format(Get("Modrinth.DeleteText"), i.Name),
                Get("Modrinth.Delete"), Get("Main.CloseCancel"), danger: true);
            if (yes && Find(i.Name) is Instance del && !MainBackend.IsInstanceRunning(del))
            {
                InstanceManager.Delete(del.Name);
                LoadInstances();
            }
        }

        /// <summary>Rename in the shell dialog (text field); the page keeps its selection on the new name.</summary>
        private async Task AskRename(string? name)
        {
            if (Find(name) is not Instance i || MainBackend.IsInstanceRunning(i))
                return;
            string? v = await AppHost.InputAsync(Get("Modrinth.RenameTitle"), null, i.Name, Get("Modrinth.Save"), Get("Main.CloseCancel"), max: 64);
            if (!string.IsNullOrWhiteSpace(v) && v != i.Name)
            {
                _form.Renamed(i.Name, v);
                Rename(i, v);
            }
        }

        /// <summary>Runs on the form's (UI) thread.</summary>
        private void Ui(Action<InstancesForm> action)
        {
            if (IsDisposed)
                return;
            if (InvokeRequired)
            {
                if (IsHandleCreated)
                    BeginInvoke(new Action(() => Ui(action)));
                return;
            }
            try { action(_form); }
            catch (Exception ex) { Logger.LogError($"ModrinthMainBackend UI error: {ex.Message}"); }
        }

        /// <summary>The picked picture cover-cropped to 256 px by the page, then saved as the instance's icon.png.</summary>
        private async Task CropAndSave(string name, string uri)
        {
            string? png = await _view.CropImageAsync(uri, 256);
            if (png == null) { SendError(Get("Modrinth.IconFailed")); return; }
            if (Find(name) is Instance i) SaveIcon(i, png);
        }

        // The form translates its own "@key" texts.
        private void SendLanguage() { }

        public void LoadInstances()
        {
            try
            {
                var instances = InstanceManager.GetAll();
                instances.Sort((a, b) => string.Compare(a.Name, b.Name));

                var data = instances.Select(i =>
                {
                    var (label, color) = GetLoader(i.Loader);
                    return new InstanceItem(i.Name,
                        string.Format(Get("Modrinth.VersionFormat"), i.MinecraftVersion, label, i.LoaderVersion),
                        color, (i.Loader ?? "").ToLowerInvariant(), label, i.MinecraftVersion ?? "", i.LoaderVersion ?? "",
                        InstanceManager.IconDataUri(i));
                }).ToList();

                bool game = MainBackend.IsGameRunning;
                Ui(f => { f.SetInstances(data); f.SetGame(game); });
            }
            catch (Exception ex)
            {
                Logger.LogError($"LoadInstances error: {ex.Message}");
            }
        }

        // Importing, exporting and starting lock each other (_busy), so they share one card.
        private const string JobCard = "instances";

        private static void ShowProgress(string title, string step, int percent) => Cards.Show(JobCard, "run", title, step, percent);

        /// <summary>The progress turns into its result: "ok", "err" or "note".</summary>
        private static void ShowResult(string state, string title, string text) => Cards.Show(JobCard, state, title, text);

        private void SetBusy(bool busy)
        {
            _busy = busy;
            Ui(f => f.SetBusy(busy));
        }

        private void CardState(string name, string state, string text) =>
            Ui(f => f.SetCard(name, state, text));

        private void SendError(string message) =>
            Ui(f => f.Toast(message));

        public void NotifyGameClosed(string instanceName, bool crashed)
        {
            CardState(instanceName, crashed ? "crash" : "done", Get(crashed ? "Modrinth.Crashed" : "Modrinth.Closed"));
            SetBusy(false);
        }

        private async Task ImportAsync()
        {
            if (_busy)
                return;

            using var dialog = new OpenFileDialog
            {
                Filter = Get("Modrinth.PackFilter"),
                Title = Get("Modrinth.SelectPack"),
                Multiselect = false
            };

            if (dialog.ShowDialog() != DialogResult.OK)
                return;

            await ImportFileAsync(dialog.FileName);
        }

        /// <summary>
        /// A .mrpack opened from outside (double click): asks first, then imports it exactly like the Import button,
        /// so the questions about unverified files still come. <paramref name="accepted"/> runs after the yes.
        /// </summary>
        public async Task OpenPackAsync(string path, Action accepted)
        {
            string file = Path.GetFileName(path);
            if (!MrPackInstaller.ReadIndex(path, out var index, out string? error) || index == null)
            {
                Logger.LogWarning($"Opened .mrpack can't be read: {error}");
                await AppHost.ConfirmAsync(Get("Modrinth.Error"), file + "\n\n" + error, Get("Common.OK"), "");
                return;
            }

            if (!await AppHost.ConfirmAsync(Get("Modrinth.OpenPackTitle"),
                    LanguageManager.GetFormatted("Modrinth.OpenPackAsk", MrPackInstaller.DisplayName(index), path),
                    Get("Modrinth.Install"), Get("Safety.Cancel")))
                return;

            if (_busy)
            {
                SendError(LanguageManager.GetFormatted("Modrinth.OpenPackBusy", file));
                return;
            }
            accepted();
            await ImportFileAsync(path);
        }

        private async Task ImportFileAsync(string path)
        {
            string title = Path.GetFileNameWithoutExtension(path);
            SetBusy(true);

            try
            {
                ShowProgress(title, Get("Modrinth.ReadingPack"), 0);

                bool success = await MrPackInstaller.InstallAsync(path,
                    onProgress: (status, current, total) =>
                    {
                        int percent = total > 0 ? (int)((double)current / total * 100) : 0;
                        ShowProgress(title, status, percent);
                    });

                if (success)
                {
                    ShowResult("ok", title, Get("Modrinth.InstanceCreated"));
                    LoadInstances();
                }
            }
            catch (PackSafety.DeclinedException ex)
            {
                // the user turned the pack down: nothing was created
                Logger.LogInfo("mrpack import declined by the user");
                ShowResult("note", title, ex.Message);
            }
            catch (Exception ex)
            {
                Logger.LogError($"mrpack import failed: {ex.Message}");
                ShowResult("err", title, string.Format(Get("Modrinth.ErrorMessage"), ex.Message));
            }
            finally
            {
                SetBusy(false);
            }
        }

        private async Task PlayAsync(Instance instance)
        {
            if (_busy || MainBackend.IsGameRunning)
                return;

            if (MainBackend._session == null)
            {
                SendError(Get("Modrinth.NoSessionFound"));
                return;
            }

            var launch = LaunchFunc;

            if (launch == null)
            {
                SendError(LanguageManager.Get("Modrinth.LaunchUnavailable"));
                return;
            }

            SetBusy(true);
            CardState(instance.Name, "busy", Get("Modrinth.Preparing"));
            bool starting = true;

            try
            {
                await ResolveVersionAsync(instance);

                // its reports are queued: one that comes after the start must not bring the card back
                var progress = new Progress<Prog>(p =>
                {
                    if (starting) ShowProgress(instance.Name, p.Detail.Length > 0 ? p.Detail + "  " + p.Status : p.Status, p.Value * 100 / Math.Max(1, p.Max));
                });
                Process? proc = await launch(instance, progress);

                instance.LastPlayed = DateTime.Now;
                try { InstanceManager.UpdateInstance(instance); } catch { }

                starting = false;
                Cards.Hide(JobCard);
                CardState(instance.Name, "run", Get("Modrinth.Running"));
                SetBusy(false);
                Ui(f => f.SetGame(true));

                bool crashed = false;

                if (proc != null)
                {
                    await proc.WaitForExitAsync();
                    crashed = proc.ExitCode != 0;
                }

                NotifyGameClosed(instance.Name, crashed);
                // an instance made by hand gets its Forge on the first start: ask after the game, not before it
                if (!crashed) _ = ForgeSupport.AskAsync();
            }
            catch (Exception ex)
            {
                starting = false;
                CardState(instance.Name, "crash", Get("Modrinth.Error"));
                ShowResult("err", instance.Name, string.Format(Get("Modrinth.LaunchError"), ex.Message));
                SetBusy(false);
            }
        }

        private async Task<string> ResolveVersionAsync(Instance instance)
        {
            if (!string.IsNullOrWhiteSpace(instance.VersionId))
                return instance.VersionId;

            string loader = instance.Loader?.ToLower() ?? "";
            string mc = instance.MinecraftVersion;
            string lv = instance.LoaderVersion;

            ShowProgress(instance.Name, $"{Get("Modrinth.Preparing")} {loader} {lv}", 0);

            string version = loader switch
            {
                "forge" => await ForgeInstaller.InstallAsync(instance.Path, mc, lv),
                "neoforge" => await NeoForgeInstaller.InstallAsync(instance.Path, mc, lv),
                "fabric" => await FabricInstaller.InstallAsync(instance.Path, mc, lv),
                _ => mc
            };

            instance.VersionId = version;

            try { InstanceManager.UpdateInstance(instance); }
            catch (Exception ex) { Logger.LogError($"UpdateInstance error: {ex.Message}"); }

            return version;
        }

        private sealed record Entry(string FullPath, string File, string Base, bool IsDir, bool On);

        private static readonly (string tab, string folder)[] Tabs =
        {
            ("mods", "mods"),
            ("resourcepacks", "resourcepacks"),
            ("shaderpacks", "shaderpacks")
        };

        private static readonly ConcurrentDictionary<string, string> IconCache = new();

        private async Task SendContentAsync(Instance instance)
        {
            try
            {
                var scans = await Task.WhenAll(Tabs.Select(async t =>
                {
                    string dir = Path.Combine(instance.Path, t.folder);
                    List<Entry> entries = await Task.Run(() => ScanContent(dir, t.tab));
                    return (t.tab, entries);
                }));

                var data = scans.ToDictionary(
                    x => x.tab,
                    x => x.entries.Select(e => new ContentItem { File = e.File, Name = e.Base, On = e.On }).ToList());

                string n = instance.Name;
                Ui(f => f.SetContent(n, data));

                foreach (var (tab, entries) in scans)
                    _ = LoadIconsAsync(instance.Name, tab, entries);
            }
            catch (Exception ex)
            {
                Logger.LogError($"SendContent error: {ex.Message}");
                string n = instance.Name, m = string.Format(Get("Modrinth.ContentLoadError"), ex.Message);
                Ui(f => f.ContentFailed(n, m));
            }
        }

        private static List<Entry> ScanContent(string dir, string tab)
        {
            var items = new List<Entry>();

            if (!Directory.Exists(dir))
                return items;

            foreach (string path in Directory.EnumerateFileSystemEntries(dir))
            {
                string file = Path.GetFileName(path);
                bool disabled = file.EndsWith(".disabled", StringComparison.OrdinalIgnoreCase);
                string baseName = disabled ? file.Substring(0, file.Length - ".disabled".Length) : file;
                bool isDir = Directory.Exists(path);

                bool matches = tab == "mods"
                    ? !isDir && baseName.EndsWith(".jar", StringComparison.OrdinalIgnoreCase)
                    : isDir || baseName.EndsWith(".zip", StringComparison.OrdinalIgnoreCase);

                if (!matches)
                    continue;

                items.Add(new Entry(path, file, baseName, isDir, !disabled));
            }

            items.Sort((a, b) => string.Compare(a.Base, b.Base, StringComparison.OrdinalIgnoreCase));
            return items;
        }

        private void ToggleContent(Instance instance, string tab, string file, bool enable)
        {
            string newName = file;
            bool ok = false;

            try
            {
                string? folder = Tabs.FirstOrDefault(t => t.tab == tab).folder;

                if (folder == null)
                    throw new InvalidOperationException(LanguageManager.Get("Modrinth.UnknownTab"));

                string dir = Path.Combine(instance.Path, folder);
                string safe = Path.GetFileName(file);
                bool disabled = safe.EndsWith(".disabled", StringComparison.OrdinalIgnoreCase);

                newName = enable
                    ? (disabled ? safe.Substring(0, safe.Length - ".disabled".Length) : safe)
                    : (disabled ? safe : safe + ".disabled");

                if (newName != safe)
                {
                    string from = Path.Combine(dir, safe);
                    string to = Path.Combine(dir, newName);

                    if (Directory.Exists(from))
                        Directory.Move(from, to);
                    else
                        File.Move(from, to);
                }

                ok = true;
            }
            catch (Exception ex)
            {
                newName = file;
                Logger.LogError($"ToggleContent error: {ex.Message}");
                SendError(string.Format(GetOr("Modrinth.ToggleError", "Couldn't change the file state: {0}"), ex.Message));
            }

            string inst = instance.Name, nn = newName;
            Ui(f => f.ContentToggled(inst, tab, file, nn, ok));
        }

        private async Task LoadIconsAsync(string instanceName, string tab, List<Entry> entries)
        {
            if (entries.Count == 0)
                return;

            var icons = new ConcurrentDictionary<string, string>();

            using (var throttle = new SemaphoreSlim(4))
            {
                await Task.WhenAll(entries.Select(async e =>
                {
                    await throttle.WaitAsync();

                    try
                    {
                        string? uri = await Task.Run(() => TryGetIcon(e, tab));

                        if (uri != null)
                            icons[e.File] = uri;
                    }
                    catch { }
                    finally
                    {
                        throttle.Release();
                    }
                }));
            }

            if (!icons.IsEmpty)
            {
                var map = new Dictionary<string, string>(icons);
                Ui(f => f.SetIcons(instanceName, tab, map));
            }
        }

        private static string? TryGetIcon(Entry entry, string tab)
        {
            try
            {
                FileSystemInfo info = entry.IsDir ? new DirectoryInfo(entry.FullPath) : new FileInfo(entry.FullPath);
                long size = info is FileInfo fi ? fi.Length : 0;
                string key = $"{entry.FullPath}|{size}|{info.LastWriteTimeUtc.Ticks}";

                if (IconCache.TryGetValue(key, out string? cached))
                    return cached;

                byte[]? image = null;

                if (entry.IsDir)
                {
                    if (tab == "resourcepacks")
                        image = TryGetFolderPackIcon(entry.FullPath);
                }
                else
                {
                    bool zipLike = entry.Base.EndsWith(".zip", StringComparison.OrdinalIgnoreCase)
                                   || entry.Base.EndsWith(".jar", StringComparison.OrdinalIgnoreCase);

                    if (zipLike && File.Exists(entry.FullPath))
                    {
                        using var archive = ZipFile.OpenRead(entry.FullPath);

                        if (tab == "mods")
                            image = TryGetModIcon(archive);
                        else if (tab == "resourcepacks")
                            image = TryReadEntryImage(archive, "pack.png");
                        else
                            image = TryReadEntryImage(archive, "icon.png") ?? TryReadEntryImage(archive, "preview.png");
                    }
                }

                if (image == null)
                    return null;

                string? uri = Encode(image);

                if (uri != null)
                    IconCache[key] = uri;

                return uri;
            }
            catch
            {
                return null;
            }
        }

        private static byte[]? TryGetFolderPackIcon(string folderPath)
        {
            try
            {
                string packPng = Path.Combine(folderPath, "pack.png");

                if (File.Exists(packPng))
                {
                    var fi = new FileInfo(packPng);
                    if (fi.Length <= MaxIconBytes)
                        return File.ReadAllBytes(packPng);
                }
            }
            catch { }

            return null;
        }

        private static byte[]? TryGetModIcon(ZipArchive archive)
        {
            string? iconPath = TryGetJsonIconPath(archive, "fabric.mod.json")
                            ?? TryGetJsonIconPath(archive, "quilt.mod.json");

            if (!string.IsNullOrEmpty(iconPath))
            {
                var img = TryReadEntryImage(archive, iconPath.TrimStart('/'));

                if (img != null)
                    return img;
            }

            var forgeEntry = archive.GetEntry("META-INF/mods.toml");

            if (forgeEntry != null)
            {
                try
                {
                    using var reader = new StreamReader(forgeEntry.Open());
                    string content = reader.ReadToEnd();
                    var match = Regex.Match(content, "logoFile\\s*=\\s*\"([^\"]+)\"");

                    if (match.Success)
                    {
                        var img = TryReadEntryImage(archive, match.Groups[1].Value);

                        if (img != null)
                            return img;
                    }
                }
                catch { }
            }

            return TryReadEntryImage(archive, "icon.png")
                ?? TryReadEntryImage(archive, "logo.png")
                ?? TryReadEntryImage(archive, "assets/icon.png");
        }

        private static string? TryGetJsonIconPath(ZipArchive archive, string entryName)
        {
            var entry = archive.GetEntry(entryName);

            if (entry == null)
                return null;

            try
            {
                using var reader = new StreamReader(entry.Open());
                string json = reader.ReadToEnd();
                using var doc = JsonDocument.Parse(json);

                if (doc.RootElement.TryGetProperty("icon", out var iconProp))
                {
                    if (iconProp.ValueKind == JsonValueKind.String)
                        return iconProp.GetString();

                    if (iconProp.ValueKind == JsonValueKind.Object)
                    {
                        foreach (var prop in iconProp.EnumerateObject())
                            return prop.Value.GetString();
                    }
                }
            }
            catch { }

            return null;
        }

        private static byte[]? TryReadEntryImage(ZipArchive archive, string entryName)
        {
            var entry = archive.GetEntry(entryName);

            if (entry == null)
                return null;

            try
            {
                if (entry.Length <= 0 || entry.Length > MaxIconBytes)
                    return null;

                using var stream = entry.Open();
                using var ms = new MemoryStream();
                stream.CopyTo(ms);
                return ms.ToArray();
            }
            catch
            {
                return null;
            }
        }

        // Icons are sent as-is and scaled by the page (no System.Drawing, which is Windows-only).
        private const long MaxIconBytes = 512 * 1024;

        private static string? Encode(byte[] data)
        {
            string? mime = data.Length >= 12
                ? data[0] == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47 ? "image/png"
                : data[0] == 0xFF && data[1] == 0xD8 ? "image/jpeg"
                : data[0] == 'G' && data[1] == 'I' && data[2] == 'F' ? "image/gif"
                : data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F' && data[8] == 'W' && data[9] == 'E' ? "image/webp"
                : null
                : null;

            return mime == null ? null : $"data:{mime};base64," + Convert.ToBase64String(data);
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                SettingsHelper.SettingsChanged -= OnSettingsChanged;
                MainBackend.GameStateChanged -= OnGameStateChanged;

                _view?.Dispose();
            }

            base.Dispose(disposing);
        }
    }
}
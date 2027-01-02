using CmlLib.Core;
using CmlLib.Core.Auth;
using CmlLib.Core.Installers;
using CmlLib.Core.ProcessBuilder;
using Nelian.Platform;
using Nelian.Api.NelianAPI;
using Nelian.Helper;
using Nelian.Services.Java;
using Nelian.Services.LogService;
using Nelian.Services.Modrinth;
using Nelian.Services.UI.HTML;
using Nelian.Services.UI.LanguageService;
using Nelian.Services.UpdateService;
using System.Diagnostics;
using System.Security.Cryptography;
using System.Text.Json;

namespace Nelian.Services.UI.Backend
{
    public class MainBackend : WebPage
    {
        private FormView? web;
        private readonly Nelian.Pages.HomeForm _home = new();
        private bool _ready;
        private bool _busy;
        private bool _exiting;
        private bool _killed;
        private bool _confirmed;
        private bool _closeAsking;
        /// <summary>Crash/hang watchdog of the running game (null when none runs).</summary>
        private GameWatchdog? _watch;
        private string _token = "";
        private string _error = Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.Unknown");
        private string _walkerSent = "";
        private string _walkerFor = "";
        private NelianLauncher? _nelian;
        private TaskCompletionSource<bool>? _javaTcs;
        private List<string> _keys = new();
        private List<string> _versions = new();
        private readonly MinecraftLauncher _launcher;
        private readonly TaskCompletionSource _readyTcs = new(TaskCreationOptions.RunContinuationsAsynchronously);
        private static readonly JsonSerializerOptions WebJson = new(JsonSerializerDefaults.Web);

        public event EventHandler? GoAccountManagerClicked;

        // ------------------------------------------------------------ the Nelian.Forms settings page (porting)

        /// <summary>The main page asked for the settings page ("See all" changelog: section "changelog").</summary>
        internal event Action<string?>? SettingsRequested;

        /// <summary>Wallpapers were added, removed or selected.</summary>
        internal event Action? WallpapersChanged;

        internal void SelectWallpaper(string name)
        {
            WallpaperService.Select(name);
            _ = SendWallpapers();
        }

        internal void AddWallpapers() => WpAdd();
        internal Task DeleteWallpaper(string name) => WpDelete(name);
        internal Task AskRestartFromForm() => AskRestart();

        internal void RestartLauncher()
        {
            Os.Restart();
            Environment.Exit(0);
        }

        public event EventHandler? OpenModrinthRequested;
        public event EventHandler? OpenSkinsRequested;
        public event Action<Color, Color>? ThemeChanged;
        public Task ReadyTask => _readyTcs.Task;

        public static MSession _session { get; set; } = null!;

        public static Process? _runningGameProcess { get; set; }

        /// <summary>True while the game process is alive. A Process that was never started (Start failed)
        /// throws from HasExited, so this never throws.</summary>
        private static bool GameRunning()
        {
            try { return _runningGameProcess != null && !_runningGameProcess.HasExited; }
            catch { return false; }
        }

        public static bool IsGameRunning => GameRunning();

        /// <summary>Folder of the Modrinth instance the running game was started from (null for Nelian/vanilla).</summary>
        private static string? _runningInstancePath;

        /// <summary>Raised on the UI thread when the game window appears (true) or the game exits (false).</summary>
        public static event Action<bool>? GameStateChanged;

        public static bool IsInstanceRunning(Instance? instance)
        {
            string? path = _runningInstancePath;
            if (instance == null || path == null || string.IsNullOrEmpty(instance.Path) || !GameRunning())
                return false;
            try
            {
                return string.Equals(Path.GetFullPath(instance.Path).TrimEnd(Path.DirectorySeparatorChar, '/'),
                                     Path.GetFullPath(path).TrimEnd(Path.DirectorySeparatorChar, '/'), StringComparison.OrdinalIgnoreCase);
            }
            catch { return false; }
        }

        public static void ForceKillGame()
        {
            try
            {
                if (GameRunning())
                {
                    try { _runningGameProcess.Kill(entireProcessTree: true); } catch { }
                    try { _runningGameProcess.WaitForExit(3000); } catch { }
                }
            }
            catch { }
        }

        private static string T(string key) => LanguageManager.Get(key);

        private static readonly string TutorialFile = Path.Combine(
            Os.AppData, "Microsoft", "Game", "Nelian", "memory", "fdwx");

        private static void MarkTutorial()
        {
            try
            {
                Directory.CreateDirectory(Path.GetDirectoryName(TutorialFile)!);
                using (File.Create(TutorialFile)) { }
            }
            catch (Exception ex)
            {
                Logger.LogError($"MarkTutorial error: {ex.Message}");
            }
        }

        private static bool IsLaptop() => Os.IsLaptop();

        public MainBackend()
        {
            // the shell's theme service measured the wallpaper: same as the page's old wp_theme message
            AppHost.WallpaperTheme += (bg, bar) => WpTheme(bg, bar);
            // vanilla plays in .minecraft like the official launcher; Java runtimes stay in Nelian's folder
            _launcher = new MinecraftLauncher(new MinecraftPath(Os.MinecraftDir)
            {
                Runtime = Path.Combine(Os.NelianData, "runtime")
            });

            SettingsHelper.SettingsChanged += OnSettings;

            InitWeb();
            LoadVersions();
        }

        protected override void OnLoad(EventArgs e)
        {
            base.OnLoad(e);

            LanguageManager.SetLanguage(SettingsHelper.GetLanguage());
            DiscordPresence.SetAccount(_session);

            AppHost.Closing += OnClosing;
            AppHost.Closed += OnClosed;
        }

        private void OnClosed()
        {
            KillRunning();
            Cleanup();
            DiscordPresence.Shutdown();
        }

        private bool BlockClose()
        {
            if (_exiting || _confirmed)
                return false;

            try
            {
                var p = _runningGameProcess;
                return p != null && !p.HasExited;
            }
            catch
            {
                return false;
            }
        }

        private async void InitWeb()
        {
            try
            {
                // The page is a Nelian.Forms form (Pages/HomeForm); it sends the old page's { action } messages.
                Directory.CreateDirectory(WallpaperService.Dir);
                _home.Send += root => Handle(root);
                _home.Toasted += m => Cards.Message(m);
                web = new FormView("main", _home);
                _ready = true;
                await web.LoadAsync();
            }
            catch (Exception ex)
            {
                Logger.LogError($"MainBackend WebView initialization failed: {ex.Message}");
            }
        }

        private async void LoadVersions()
        {
            try
            {
                var all = await _launcher.GetAllVersionsAsync();
                _versions = all.Where(v => v.Type == "release").Select(v => v.Name).OrderByDescending(n => Version.TryParse(n, out var p) ? p : new Version(0, 0)).ToList();
                SendVersions();
            }
            catch (Exception ex)
            {
                // offline: Mojang's list is unreachable, show what is installed in versions/
                Logger.LogError($"LoadVersions error: {ex.Message}");
                try
                {
                    var local = await LocalVersions.ReleaseNamesAsync(_launcher.MinecraftPath);
                    _versions = local.OrderByDescending(n => Version.Parse(n)).ToList();
                    SendVersions();
                }
                catch (Exception le)
                {
                    Logger.LogError($"Local versions error: {le.Message}");
                }
            }
        }

        private void Handle(JsonElement root)
        {
            try
            {

                switch (Str(root, "action"))
                {
                    case "launch":
                        OnLaunch();
                        break;

                    case "qj_join":
                        if (QuickJoin.Normalize(Str(root, "ip")) is string qj && QuickJoin.Contains(qj))
                            OnLaunch(qj);
                        break;

                    case "ui_stall":
                        Logger.LogWarning($"UI stall: {Int(root, "ms") ?? 0} ms ({Str(root, "where")})");
                        break;

                    case "qj_add":
                        QjAdd(Str(root, "ip"));
                        break;

                    case "qj_remove":
                        if (QuickJoin.Normalize(Str(root, "ip")) is string qr)
                        {
                            QuickJoin.Remove(qr);
                            SendQuickJoin();
                        }
                        break;

                    case "get_state":
                        _readyTcs.TrySetResult();
                        if (root.TryGetProperty("keys", out JsonElement keys) && keys.ValueKind == JsonValueKind.Array)
                            _keys = keys.EnumerateArray().Select(k => k.GetString() ?? "").Where(k => k.Length > 0).ToList();
                        SendMainLanguage();
                        SendMainState();
                        SendSettings();
                        SendVersions();
                        SendInfo();
                        _ = SendWallpapers();
                        _ = SendWalker(true);
                        SendQuickJoin();
                        _ = RefreshQuickJoin();
                        if (!File.Exists(TutorialFile))
                        {
                            AppHost.ShowTour("main", true);
                            MarkTutorial();
                        }
                        break;

                    case "open_settings":
                        SettingsRequested?.Invoke(Str(root, "s"));
                        break;

                    case "open_accounts":
                        GoAccountManagerClicked?.Invoke(this, EventArgs.Empty);
                        break;

                    case "open_modrinth":
                        OpenModrinthRequested?.Invoke(this, EventArgs.Empty);
                        break;

                    case "open_skins":
                        OpenSkinsRequested?.Invoke(this, EventArgs.Empty);
                        break;

                    case "open_logger":
                        OpenLog();
                        break;

                    case "save_settings":
                        SaveSettings(root);
                        break;

                    case "wp_add":
                        WpAdd();
                        break;

                    case "java_list":
                        _ = SendJava();
                        break;

                    case "java_set":
                        if (!JavaSelection.Set(Str(root, "path")))
                            Toast(T("Main.JavaInvalid"));
                        _ = SendJava();
                        break;

                    case "java_browse":
                        JavaBrowse();
                        break;

                    case "wp_theme":
                        WpTheme(Str(root, "bg"), Str(root, "bar"));
                        break;

                    case "wp_select":
                        WallpaperService.Select(Str(root, "name"));
                        break;

                    case "wp_delete":
                        _ = WpDelete(Str(root, "name") ?? "");
                        break;

                    case "restart_prompt":
                        _ = AskRestart();
                        break;

                    case "restart":
                        RestartLauncher();
                        break;

                    case "kill":
                        KillGame();
                        break;

                    case "set_high":
                        if (_javaTcs != null)
                            _javaTcs.TrySetResult(true);
                        else
                            JavaUtil.sdecx();
                        break;

                    case "java_skip":
                        _javaTcs?.TrySetResult(false);
                        break;

                    case "tutorial_done":
                        MarkTutorial();
                        break;

                    case "confirm_close":
                        _confirmed = true;
                        FindForm()?.Close();
                        break;
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"MainBackend WebMessage error: {ex.Message}");
            }
        }

        private async Task SendWallpapers()
        {
            WallpapersChanged?.Invoke();
            try
            {
                // the shell plays it and derives the accent / theme colours from it (theme service)
                AppHost.SetWallpapers(JsonSerializer.SerializeToElement(WallpaperService.Snapshot(), WebJson));
            }
            catch (Exception ex) { Logger.LogError($"SendWallpapers (shell) error: {ex.Message}"); }
            if (!_ready || web == null)
                return;

            try
            {
                string json = await Task.Run(() => JsonSerializer.Serialize(WallpaperService.Snapshot(), WebJson));
                _ = json;   // the shell's theme service plays it (SetWallpapers above)
            }
            catch (Exception ex)
            {
                Logger.LogError($"SendWallpapers error: {ex.Message}");
            }
        }

        private static Color? Rgb(string? v)
        {
            if (string.IsNullOrWhiteSpace(v))
                return null;

            string[] p = v.Split(',');
            if (p.Length != 3 || !int.TryParse(p[0], out int r) || !int.TryParse(p[1], out int g) || !int.TryParse(p[2], out int b))
                return null;

            return Color.FromArgb(Math.Clamp(r, 0, 255), Math.Clamp(g, 0, 255), Math.Clamp(b, 0, 255));
        }

        internal void WpTheme(string? bg, string? bar)
        {
            Color b = Rgb(bg) ?? Color.FromArgb(11, 6, 20);
            Color t = Rgb(bar) ?? Color.FromArgb(22, 13, 38);
            ThemeChanged?.Invoke(b, t);
        }

        private void SendQuickJoin()
        {
            if (!_ready || web == null)
                return;

            if (InvokeRequired)
            {
                BeginInvoke((Action)SendQuickJoin);
                return;
            }

            try
            {
                var q = JsonSerializer.SerializeToElement(new { max = QuickJoin.Max, items = QuickJoin.Snapshot() }, WebJson);
                Home(h => h.SetQuick(q));
            }
            catch (Exception ex)
            {
                Logger.LogError($"SendQuickJoin error: {ex.Message}");
            }
        }

        private async Task RefreshQuickJoin(string? only = null)
        {
            try
            {
                await QuickJoin.RefreshAsync(only == null ? null : new[] { only });
                SendQuickJoin();
            }
            catch (Exception ex)
            {
                Logger.LogError($"QuickJoin refresh error: {ex.Message}");
            }
        }

        private void QjAdd(string? raw)
        {
            string? ip = QuickJoin.Normalize(raw);
            if (ip == null)
            {
                Toast(T("Main.QuickJoinInvalid"));
                return;
            }

            if (!QuickJoin.Add(ip))
            {
                Toast(T(QuickJoin.Contains(ip) ? "Main.QuickJoinExists" : "Main.QuickJoinFull"));
                return;
            }

            SendQuickJoin();
            _ = RefreshQuickJoin(ip);
        }

        private void Toast(string message, bool ok = false) =>
            Cards.Message(message, ok);

        /// <summary>Java installations for the settings dropdown, plus the current choice ("" = automatic).</summary>
        private async Task SendJava()
        {
            try
            {
                var list = await Task.Run(JavaSelection.Detect);
                string sel = JavaSelection.Custom ?? "";
                var items = list.Select(i => new
                {
                    path = i.Path,
                    major = i.Major,
                    label = (i.Version.Length > 0 ? "Java " + i.Version : "Java") + (i.Vendor.Length > 0 ? " · " + i.Vendor : "")
                });
                _ = (sel, items);   // the Settings form asks JavaSelection itself
            }
            catch (Exception ex)
            {
                Logger.LogError($"SendJava error: {ex.Message}");
            }
        }

        internal void JavaBrowse()
        {
            try
            {
                using var dlg = new OpenFileDialog
                {
                    Title = T("Main.JavaBrowseTitle"),
                    // java has no extension outside Windows, so no filter there
                    Filter = Os.IsWindows ? "Java (javaw.exe, java.exe)|*.exe" : "",
                    CheckFileExists = true
                };
                if (dlg.ShowDialog(FindForm()) != DialogResult.OK)
                    return;
                if (!JavaSelection.Set(dlg.FileName))
                    Toast(T("Main.JavaInvalid"));
                _ = SendJava();
            }
            catch (Exception ex)
            {
                Logger.LogError($"JavaBrowse error: {ex.Message}");
            }
        }

        private async void WpAdd()
        {
            if (IsDisposed)
                return;

            try
            {
                string[] files;

                using (var dlg = new OpenFileDialog
                {
                    Title = T("Main.WpChoose"),
                    Filter = T("Main.WpFilter") + "|*.png;*.webp;*.jpg;*.jpeg;*.mp4",
                    Multiselect = true,
                    CheckFileExists = true
                })
                {
                    if (dlg.ShowDialog(FindForm()) != DialogResult.OK)
                        return;

                    files = dlg.FileNames;
                }



                var (last, skipped) = await Task.Run(() => WallpaperService.Import(files));
                await SendWallpapers();

                if (skipped > 0)
                    Toast(string.Format(T("Main.WpSkipped"), skipped));
                else if (last != null)
                    Toast(T("Main.WpAdded"), true);
            }
            catch (Exception ex)
            {
                Logger.LogError($"WpAdd error: {ex.Message}");

            }
        }

        private async Task WpDelete(string name)
        {
            try
            {
                bool ok = await Task.Run(() => WallpaperService.Delete(name));
                if (!ok)
                    Toast(T("Main.WpDeleteFail"));

                await SendWallpapers();
            }
            catch (Exception ex)
            {
                Logger.LogError($"WpDelete error: {ex.Message}");
            }
        }

        /// <summary>GPU acceleration changed in settings: it only applies after a restart.</summary>
        private async Task AskRestart()
        {
            if (await AppHost.ConfirmAsync(T("Main.RestartNeeded"), T("Main.GpuRestartPrompt"), T("Main.RestartNow"), T("Main.RestartLater")))
            {
                Os.Restart();
                Environment.Exit(0);
            }
        }

        private async void WarnClose()
        {
            AppWindow? form = FindForm();

            if (form != null)
            {
                form.Show();
                if (form.WindowState == FormWindowState.Minimized)
                    form.WindowState = FormWindowState.Normal;
                form.Activate();
            }

            // a second click on X while the question is open only brings the window forward
            if (_closeAsking)
                return;

            _closeAsking = true;
            try
            {
                // shell dialog (above every page, not only the main one), safe choice focused
                bool close = await AppHost.ConfirmAsync(T("Main.CloseTitle"), T("Main.GameWillClose"),
                    T("Main.CloseAnyway"), T("Main.CloseCancel"), danger: true);
                if (close)
                {
                    _confirmed = true;
                    FindForm()?.Close();
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"WarnClose error: {ex.Message}");
            }
            finally
            {
                _closeAsking = false;
            }
        }

        public void SetMainGameRunning(bool running)
        {
            if (InvokeRequired)
            {
                BeginInvoke(new Action<bool>(SetMainGameRunning), running);
                return;
            }

            Home(h => h.SetGame(running));
            AppHost.PauseWallpaper(running);

            if (!running)
                _runningInstancePath = null;
            try { GameStateChanged?.Invoke(running); }
            catch (Exception ex) { Logger.LogError($"GameStateChanged error: {ex.Message}"); }
        }

        private void KillGame()
        {
            try
            {
                var p = _runningGameProcess;
                if (p == null || p.HasExited)
                    return;

                _killed = true;
                p.Kill(entireProcessTree: true);
            }
            catch (Exception ex)
            {
                Logger.LogError($"Kill error: {ex.Message}");
            }
        }

        private static string? Str(JsonElement r, string n) =>
            r.TryGetProperty(n, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() : null;

        private static int? Int(JsonElement r, string n) =>
            r.TryGetProperty(n, out var v) && v.ValueKind == JsonValueKind.Number && v.TryGetInt32(out int i) ? i : null;

        private static bool? Bool(JsonElement r, string n) =>
            r.TryGetProperty(n, out var v) && (v.ValueKind == JsonValueKind.True || v.ValueKind == JsonValueKind.False) ? v.GetBoolean() : null;

        /// <summary>The Nelian.Forms settings page: same keys and effects as the old page's "save_settings".</summary>
        internal void SaveSettingsFrom(object values)
        {
            using var doc = JsonDocument.Parse(JsonSerializer.Serialize(values));
            SaveSettings(doc.RootElement);
        }

        private void SaveSettings(JsonElement r)
        {
            var s = SettingsHelper.Load();

            if (Str(r, "versionType") is string vt && (vt == "Nelian" || vt == "Vanilla"))
            {
                s.VersionType = vt;
                s.VanillaMode = vt == "Vanilla";
            }

            if (Str(r, "selectedVersion") is string sv && sv.Length > 0)
                s.SelectedVersion = sv;

            if (Str(r, "nelianVersion") is string nv && (nv == "1.21" || nv == "1.8.9"))
                s.NelianVersion = nv;

            if (Str(r, "serverIp") is string ip)
                s.ServerIp = ip.Trim();

            if (Str(r, "launchBehavior") is string lb && Enum.TryParse<LaunchBehavior>(lb, true, out var b))
                s.LaunchBehavior = b;

            if (Str(r, "language") is string lg && (lg == "tr" || lg == "en"))
                s.Language = lg;

            if (Int(r, "memory") is int mem)
                s.Memory = Math.Clamp(mem, 1024, 16384);

            if (Int(r, "windowWidth") is int w)
                s.WindowWidth = Math.Clamp(w, 800, 3840);

            if (Int(r, "windowHeight") is int h)
                s.WindowHeight = Math.Clamp(h, 600, 2160);

            if (Bool(r, "fullscreen") is bool fs)
                s.Fullscreen = fs;

            if (Bool(r, "discordRpc") is bool rpc)
                s.DiscordRpc = rpc;

            if (Bool(r, "openLogger") is bool log)
                s.OpenLogger = log;

            if (Bool(r, "crashWatchdog") is bool wd)
                s.CrashWatchdog = wd;

            if (Bool(r, "gpuAcceleration") is bool gpu)
                s.GpuAcceleration = gpu;

            if (Bool(r, "performanceMode") is bool perf)
                s.PerformanceMode = perf;

            if (Int(r, "uiBlur") is int ub)
                s.UiBlurLevel = Math.Clamp(ub, 0, 200);

            if (Int(r, "uiTransparency") is int ut)
                s.UiTransparencyLevel = Math.Clamp(ut, 0, 100);

            if (Bool(r, "uiSkin3d") is bool u3)
                s.UiSkin3D = u3;

            if (Str(r, "accent") is string ac)
                s.Accent = SettingsHelper.NormalizeAccent(ac);

            if (Str(r, "theme") is string th)
                s.Theme = SettingsHelper.NormalizeTheme(th);

            if (Str(r, "dock") is string dk)
                s.Dock = SettingsHelper.NormalizeDock(dk);

            if (!SettingsHelper.Save(s))
            {
                SendMainError(T("Main.SettingsSaveError"));
                return;
            }

            SendSettings();
            SendMainState();

        }

        internal void OpenLog()
        {
            if (InvokeRequired)
            {
                BeginInvoke((Action)OpenLog);
                return;
            }

            try { LogViewer.OpenLogger(); }
            catch (Exception ex) { Logger.LogError($"OpenLog error: {ex.Message}"); }
        }

        private void OnLaunch() => OnLaunch(null);

        /// <param name="server">Quick Join server for this launch; null uses the Server IP setting.</param>
        private void OnLaunch(string? server)
        {
            if (IsDisposed)
                return;

            if (InvokeRequired)
            {
                BeginInvoke(new Action<string?>(OnLaunch), server);
                return;
            }

            if (_busy || _javaTcs != null)
                return;

            if (server != null && GameRunning())
                return;

            SettingsHelper.ServerOverride = server;

            try
            {
                if (SettingsHelper.IsOpenLoggerEnabled() && !LogViewer.IsOpen)
                    LogViewer.OpenLogger();

                if (SettingsHelper.GetVersionType() == "Vanilla")
                    LaunchVanilla(SettingsHelper.GetSelectedVersion());
                else if (SettingsHelper.GetNelianVersion() == "1.21")
                    LaunchNelian121();
                else
                    LaunchApi();
            }
            catch (Exception ex)
            {
                Logger.LogError($"OnLaunch error: {ex.Message}");
                SendMainError(ex.Message);
            }
        }

        public async Task<Process?> LaunchModrinthAsync(Instance instance, IProgress<Prog> progress)
        {
            if (_session == null)
                throw new InvalidOperationException(T("Main.NoSession"));

            var option = new MLaunchOption { Session = _session, MaximumRamMb = SettingsHelper.GetMemory() };

            string status = T("Modrinth.Preparing");
            string detail = "";
            int percent = 0;

            var files = new Progress<InstallerProgressChangedEventArgs>(e =>
            {
                if (!string.IsNullOrEmpty(e.Name))
                    status = e.Name;

                detail = $"{e.ProgressedTasks}/{e.TotalTasks}";
                progress.Report(new Prog(status, percent, 100, detail));
            });

            var bytes = new Progress<ByteProgress>(b =>
            {
                if (b.TotalBytes > 0)
                    percent = (int)(b.ProgressedBytes * 100 / b.TotalBytes);

                progress.Report(new Prog(status, percent, 100, detail));
            });

            string id = string.IsNullOrWhiteSpace(instance.VersionId) ? instance.MinecraftVersion : instance.VersionId;
            var p = await LocalVersions.InstallAndBuildAsync(new MinecraftPath(instance.Path), id, option, files, bytes);

            _runningGameProcess = p;
            _runningInstancePath = instance.Path;
            _error = Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.Unknown");
            _killed = false;

            Output(p);

            LaunchBehavior behavior = SettingsHelper.GetLaunchBehavior();

            p.EnableRaisingEvents = true;
            p.Start();
            var watch = Watch(p, instance.Name);
            p.BeginOutputReadLine();
            p.BeginErrorReadLine();

            DiscordPresence.Playing(instance.Name, ModpackLine(instance));
            _ = WaitModrinth(p, behavior);

            return p;
        }

#if DEBUG
        /// <summary>NELIAN_TEST_GAME="exe|arguments": that program is the running game, to test the watchdog and the
        /// close question without Minecraft.</summary>
        internal void StartTestGame()
        {
            if (Environment.GetEnvironmentVariable("NELIAN_TEST_GAME") is not { Length: > 0 } cmd)
                return;
            string[] c = cmd.Split('|', 2);
            var p = new Process { StartInfo = new ProcessStartInfo(c[0], c.Length > 1 ? c[1] : ""), EnableRaisingEvents = true };
            _runningGameProcess = p;
            _killed = false;
            Output(p);
            p.Start();
            Watch(p, "Test");
            p.BeginOutputReadLine();
            p.BeginErrorReadLine();
            _ = WaitModrinth(p, LaunchBehavior.KeepOpen);
        }
#endif

        private async Task WaitModrinth(Process p, LaunchBehavior behavior)
        {
            try
            {
                await WaitWindow(p);

                if (!p.HasExited)
                    SetMainGameRunning(true);

                ApplyBehavior(behavior);

                await p.WaitForExitAsync();

                _watch?.Dispose();
                SetMainGameRunning(false);
                DiscordPresence.Launcher();

                int code = _killed ? 0 : p.ExitCode;

                if (behavior == LaunchBehavior.Close)
                {
                    ExitApp();
                    return;
                }

                RestoreForm(behavior);

                if (code != 0 && !CrashShown)
                    MessageBox.Show(string.Format(T("Main.CrashMessage"), _error, code), T("Main.ErrorTitle"), MessageBoxButtons.OK, MessageBoxIcon.Error);
            }
            catch (Exception ex)
            {
                Logger.LogError($"WaitModrinth error: {ex.Message}");
            }
        }

        private void OnSettings(object? sender, EventArgs e)
        {
            if (IsDisposed)
                return;

            if (InvokeRequired)
            {
                BeginInvoke(new Action(() => OnSettings(sender, e)));
                return;
            }

            try
            {
                LanguageManager.SetLanguage(SettingsHelper.GetLanguage());
                SendMainLanguage();
                SendMainState();
                // compared with the language the changelog was last sent in: other SettingsChanged handlers
                // (Tours) switch LanguageManager before this one runs, so "before vs after" here never differed
                if (_infoLang != LanguageManager.CurrentLanguage)
                    SendInfo();
                DiscordPresence.Refresh();
            }
            catch (Exception ex)
            {
                Logger.LogError($"OnSettings error: {ex.Message}");
            }
        }

        public void SendMainState()
        {
            if (!_ready || web == null)
                return;

            if (InvokeRequired)
            {
                BeginInvoke((Action)SendMainState);
                return;
            }

            try
            {
                bool loggedIn = _session != null;
                string username = _session?.Username ?? "";

                if (string.IsNullOrWhiteSpace(username))
                    username = T("Main.Guest");

                string type = SettingsHelper.GetVersionType();
                string version = type == "Vanilla" ? "Minecraft " + SettingsHelper.GetSelectedVersion() : "Nelian Client " + SettingsHelper.NelianVersionLabel();

                string server = SettingsHelper.GetServerIp();
                if (string.IsNullOrWhiteSpace(server))
                    server = T("Main.Default");
                var state = new
                {
                    username,
                    loggedIn,
                    accountType = loggedIn && !string.IsNullOrWhiteSpace(_session?.Xuid)
              ? "microsoft"
              : "offline",
                    avatar = loggedIn ? $"https://mc-heads.net/avatar/{Uri.EscapeDataString(_session!.Username)}/64" : "",
                    versionType = type,
                    version,
                    memory = SettingsHelper.GetMemory(),
                    server
                };

                var st = JsonSerializer.SerializeToElement(state);
                Home(h => h.SetState(st));
                AppHost.SetNavAccount(state.loggedIn ? username : "", state.avatar);
            }
            catch (Exception ex)
            {
                Logger.LogError($"SendMainState error: {ex.Message}");
            }
        }

        private async Task SendWalker(bool force = false)
        {
            if (!_ready || web == null)
                return;

            if (force)
                _walkerSent = "";

            try
            {
                string token = _session?.AccessToken ?? "";
                string who = _session?.UUID + "|" + _session?.Username;
                WalkerData? data;
                try { data = await SkinService.GetWalkerAsync(token, _session?.Username); }
                catch (Exception ex)
                {
                    // Mojang can refuse a request (too many) or the network can drop. The character on screen is
                    // still right for the same account, so it stays; another account's must not.
                    Logger.LogWarning($"Skin for the 3D character not loaded: {ex.Message}");
                    if (who == _walkerFor) return;
                    data = null;
                }
                _walkerFor = who;
                string json = data == null ? "null" : JsonSerializer.Serialize(data, WebJson);

                if (json == _walkerSent)
                    return;

                _walkerSent = json;
                JsonElement? w = data == null ? null : JsonSerializer.SerializeToElement(data, WebJson);
                Home(h => h.SetWalker(w));
            }
            catch (Exception ex)
            {
                Logger.LogError($"SendWalker error: {ex.Message}");
            }
        }

        /// <summary>"Recommended: 4096 MB (4 GB)": the same suggestion as quick setup, from this machine's RAM.</summary>
        internal static string MemoryHint()
        {
            int rec = QuickSetup.MemoryAdvice().RecMb;
            return string.Format(LanguageManager.Get("Main.MemoryRecommend"), rec, (rec / 1024.0).ToString("0.#", System.Globalization.CultureInfo.InvariantCulture));
        }

        public void SendMainLanguage()
        {
            if (!_ready || web == null)
                return;

            if (InvokeRequired)
            {
                BeginInvoke((Action)SendMainLanguage);
                return;
            }

            try
            {
                var strings = new Dictionary<string, string>();
                foreach (string k in _keys)
                    strings[k] = T(k);

                _ = strings;
                FormView.UseLauncherStrings();   // the form translates its own "@key" texts
            }
            catch (Exception ex)
            {
                Logger.LogError($"SendMainLanguage error: {ex.Message}");
            }
        }

        private void SendSettings()
        {
            if (!_ready || web == null)
                return;

            try
            {
                var s = SettingsHelper.Load();

                var data = new
                {
                    versionType = s.VersionType,
                    selectedVersion = s.SelectedVersion,
                    nelianVersion = s.NelianVersion,
                    serverIp = s.ServerIp,
                    launchBehavior = s.LaunchBehavior.ToString(),
                    fullscreen = s.Fullscreen,
                    windowWidth = s.WindowWidth,
                    windowHeight = s.WindowHeight,
                    memory = s.Memory,
                    language = s.Language,
                    discordRpc = s.DiscordRpc,
                    openLogger = s.OpenLogger,
                    crashWatchdog = s.CrashWatchdog,
                    gpuAcceleration = s.GpuAcceleration,
                    performanceMode = s.PerformanceMode,
                    uiBlur = s.UiBlurLevel,
                    uiTransparency = s.UiTransparencyLevel,
                    uiSkin3d = s.UiSkin3D,
                    accent = s.Accent,
                    theme = s.Theme,
                    dock = s.Dock
                };

                // the look (blur, transparency, 3D, accent, theme) goes to the shell's theme service for every page
                AppHost.SetUi(new { blur = s.UiBlurLevel, transp = s.UiTransparencyLevel, skin3d = s.UiSkin3D, accent = s.Accent, theme = s.Theme, dock = s.Dock }, s.PerformanceMode);
                string vt = s.VersionType ?? "Nelian", sv = s.SelectedVersion ?? "", nv = s.NelianVersion ?? "1.8.9";
                Home(h => h.SetSettings(vt, sv, nv));
                bool card = s.UiSkin3D && !s.PerformanceMode;   // 3D Character off: the player card is hidden (user rule)
                Home(h => h.SetPlayerCard(card));
            }
            catch (Exception ex)
            {
                Logger.LogError($"SendSettings error: {ex.Message}");
            }
        }

        private void SendVersions()
        {
            if (!_ready || web == null || _versions.Count == 0)
                return;

            var vs = _versions.ToList();
            Home(h => h.SetVersions(vs));
        }

        /// <summary>Language of the changelog on the page (null = not sent yet).</summary>
        private string? _infoLang;

        private async void SendInfo()
        {
            if (!_ready || web == null)
                return;

            string lang = LanguageManager.CurrentLanguage;
            _infoLang = lang;
            string changelog = "";
            List<Changelog.Entry> entries = new();
            // the home page's "What's new" card also shows the client of the selected Nelian version
            List<Changelog.Entry> c189 = new(), c121 = new();

            try
            {
                var tl = UpdateManager.GetChangelogEntriesAsync(lang, "launcher", 5);
                var t189 = UpdateManager.GetChangelogEntriesAsync(lang, "client", 3);
                var t121 = UpdateManager.GetChangelogEntriesAsync(lang, "client-1.21", 3);
                (entries, changelog) = await tl;
                c189 = (await t189).entries;
                c121 = (await t121).entries;
            }
            catch (Exception ex)
            {
                Logger.LogError($"Changelog error: {ex.Message}");
            }

            if (entries.Count == 0 && string.IsNullOrWhiteSpace(changelog))
                changelog = T("Main.NoChangelog");

            // the language changed again while this one was downloading: the newer call sends its own
            if (_infoLang != lang)
                return;

            string version = "";
            try { version = NelianNetworks.LauncherVersion(); } catch { }

            var info = JsonSerializer.SerializeToElement(new { changelog, entries, version, client = new { v189 = c189, v121 = c121 } });
            Home(h => h.SetInfo(info));
        }

        public void SetMainStatus(string message, bool isError = false)
        {
            if (InvokeRequired)
            {
                BeginInvoke(new Action<string, bool>(SetMainStatus), message, isError);
                return;
            }

            Home(h => h.UpdateStatus(message, isError));
        }

        public void SetMainLaunching(bool launching, string? message = null)
        {
            if (InvokeRequired)
            {
                BeginInvoke(new Action<bool, string?>(SetMainLaunching), launching, message);
                return;
            }

            string lm = message ?? T("Main.PreparingFiles");
            Home(h => h.SetLaunching(launching, lm));
        }

        public void SendMainError(string message)
        {
            if (InvokeRequired)
            {
                BeginInvoke(new Action<string>(SendMainError), message);
                return;
            }

            _busy = false;
            Home(h => h.ShowError(message));
            SetMainLaunching(false);
        }

        /// <summary>Runs on the form's (UI) thread.</summary>
        private void Home(Action<Nelian.Pages.HomeForm> action)
        {
            if (IsDisposed)
                return;
            if (InvokeRequired)
            {
                try { BeginInvoke(new Action(() => Home(action))); } catch { }
                return;
            }
            try { action(_home); }
            catch (Exception ex) { Logger.LogError($"MainBackend UI error: {ex.Message}"); }
        }

        private void Lock()
        {
            _busy = true;
            SetMainLaunching(true, T("Main.PreparingFiles"));
        }

        private void Unlock()
        {
            _busy = false;
            SetMainLaunching(false);
            if (!GameRunning())
                DiscordPresence.Launcher();
        }

        private void Status(string text, bool error = false) => SetMainStatus(text, error);

        private void Fail(string message)
        {
            Logger.LogError($"Launch failed: {message}");
            Cleanup();
            Unlock();
            MessageBox.Show(message, T("Main.ErrorTitle"), MessageBoxButtons.OK, MessageBoxIcon.Error);
        }

        public void SetLaunchButtonsEnabled(bool enabled)
        {
            if (InvokeRequired)
            {
                BeginInvoke(new Action<bool>(SetLaunchButtonsEnabled), enabled);
                return;
            }

            Home(h => h.SetButtonsEnabled(enabled));
            AppHost.SetNavBusy(!enabled);
        }

        public void RefreshUITexts()
        {
            if (InvokeRequired)
            {
                BeginInvoke((Action)RefreshUITexts);
                return;
            }

            SendMainLanguage();
            SendMainState();
        }

        public void UpdateMessage(string mesaj, string altmesaj, string status) => SetMainStatus(mesaj, status == "fail");

        private static (string? ip, int port) Server(string? raw)
        {
            if (string.IsNullOrWhiteSpace(raw))
                return (null, 25565);

            string[] parts = raw.Split(':', 2);
            int port = 25565;

            if (parts.Length == 2 && !int.TryParse(parts[1], out port))
                port = 25565;

            return (parts[0], port);
        }

        private static string Token(int length = 12)
        {
            const string chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
            byte[] data = new byte[length];
            RandomNumberGenerator.Fill(data);

            char[] result = new char[length];
            for (int i = 0; i < length; i++)
                result[i] = chars[data[i] % chars.Length];

            return new string(result);
        }

        public void PlayEnterAnimation()
        {
            if (InvokeRequired)
            {
                BeginInvoke((Action)PlayEnterAnimation);
                return;
            }

            _ = SendWalker();

        }

        public void SetSession(MSession session)
        {
            _session = session;
            DiscordPresence.SetAccount(session);
            SendMainState();
            PlayEnterAnimation();
        }

        private void DelToken()
        {
            if (string.IsNullOrEmpty(_token))
                return;

            string app = Os.AppData;

            foreach (string root in new[] { Path.Combine(app, "Microsoft", "Game", "Nelian", "versions"), Path.Combine(app, ".minecraft", "versions") })
            {
                string dir = Path.Combine(root, _token);
                if (Directory.Exists(dir))
                    NelianLauncher.TryDelete(dir);
            }
        }

        private void Cleanup()
        {
            try { _nelian?.Dispose(); } catch { }
            _nelian = null;
            DeleteLegacySessionFile();
        }

        /// <summary>Older launchers left KFAX.dat in the temp folder; the launch check no longer uses it.</summary>
        private static void DeleteLegacySessionFile()
        {
            try
            {
                string f = Path.Combine(Path.GetTempPath(), "KFAX.dat");
                if (File.Exists(f))
                    File.Delete(f);
            }
            catch (Exception ex)
            {
                Logger.LogError($"KFAX cleanup error: {ex.Message}");
            }
        }

        private void Output(Process p)
        {
            p.StartInfo.RedirectStandardOutput = true;
            p.StartInfo.RedirectStandardError = true;
            p.StartInfo.UseShellExecute = false;

            p.OutputDataReceived += (s, ev) =>
            {
                string? line = Clean(ev.Data);
                if (line == null)
                    return;

                Logger.LogMcOut(line);
                _watch?.OnLine(line);

                if (line.Contains("Exception", StringComparison.OrdinalIgnoreCase) || line.Contains("Error", StringComparison.OrdinalIgnoreCase))
                    _error = line;
            };

            p.ErrorDataReceived += (s, ev) =>
            {
                string? line = Clean(ev.Data);
                if (line == null)
                    return;

                Logger.LogMcError(line);
                _watch?.OnLine(line);
                _error = line;
            };
        }

        // runs for every line the game prints
        private static readonly System.Text.RegularExpressions.Regex Log4jTag =
            new(@"</?log4j:[^>]+>", System.Text.RegularExpressions.RegexOptions.Compiled);

        private static string? Clean(string? data)
        {
            if (string.IsNullOrWhiteSpace(data))
                return null;

            string line = Log4jTag.Replace(data.Trim(), "");
            line = line.Replace("<![CDATA[", "").Replace("]]>", "").Trim();

            if (line.Length == 0)
                return null;

            if (line.Contains("Session ID:", StringComparison.OrdinalIgnoreCase) ||
                line.Contains("Session:", StringComparison.OrdinalIgnoreCase) ||
                line.StartsWith("token", StringComparison.OrdinalIgnoreCase))
                return null;

            return line;
        }

        private static async Task WaitWindow(Process p)
        {
            await Task.Delay(400);

            if (!Os.IsWindows)
            {
                // MainWindowHandle is only available on Windows; give the game time to open its window.
                for (int i = 0; i < 40 && !p.HasExited; i++)
                    await Task.Delay(100);
                return;
            }

            while (!p.HasExited)
            {
                p.Refresh();
                if (p.MainWindowHandle != IntPtr.Zero)
                    break;
                await Task.Delay(100);
            }
        }

        private void ApplyBehavior(LaunchBehavior behavior)
        {
            AppWindow? form = FindForm();

            switch (behavior)
            {
                case LaunchBehavior.KeepOpen:
                case LaunchBehavior.Close:
                    form?.Hide();
                    break;

                case LaunchBehavior.Minimize:
                    if (form != null)
                        form.WindowState = FormWindowState.Minimized;
                    break;
            }
        }

        private void RestoreForm(LaunchBehavior behavior)
        {
            AppWindow? form = FindForm();
            if (form == null)
                return;

            form.Show();
            form.Activate();
            form.BringToFront();

            if (behavior == LaunchBehavior.Minimize)
                form.WindowState = FormWindowState.Normal;
        }

        private void ExitApp()
        {
            _exiting = true;
            FindForm()?.Close();
        }

        /// <param name="game">Shown in the crash question ("Nelian Client 1.21", "Minecraft 1.20.1").</param>
        private async Task<int> Run(Process p, LaunchBehavior behavior, Action? after, string game)
        {
            _killed = false;

            string exe = p.StartInfo.FileName;
            if (!OperatingSystem.IsWindows() && File.Exists(exe))
            {
                // Archives extracted without their file modes leave java without the execute bit.
                try
                {
                    var mode = File.GetUnixFileMode(exe);
                    const UnixFileMode x = UnixFileMode.UserExecute | UnixFileMode.GroupExecute | UnixFileMode.OtherExecute;
                    if ((mode & UnixFileMode.UserExecute) == 0)
                        File.SetUnixFileMode(exe, mode | x);
                }
                catch (Exception ex) { Logger.LogError($"Could not make {exe} executable: {ex.Message}"); }
            }

            try
            {
                p.Start();
            }
            catch (Exception ex)
            {
                // Never started: don't leave a dead Process behind as the "running game".
                if (_runningGameProcess == p)
                    _runningGameProcess = null;
                throw new InvalidOperationException(Nelian.Services.UI.LanguageService.LanguageManager.GetFormatted("Err.JavaStart", exe, ex.Message), ex);
            }
            var watch = Watch(p, game);
            p.BeginOutputReadLine();
            p.BeginErrorReadLine();

            after?.Invoke();

            await WaitWindow(p);

            if (!p.HasExited)
                SetMainGameRunning(true);

            ApplyBehavior(behavior);

            await Task.Delay(700);
            await Task.Run(() => p.WaitForExit());

            watch?.Dispose();
            SetMainGameRunning(false);

            return _killed ? 0 : p.ExitCode;
        }

        /// <summary>Starts the crash/hang watchdog for a game that was just started (null when turned off in settings).</summary>
        private GameWatchdog? Watch(Process p, string game)
        {
            _watch?.Dispose();
            _watch = null;
            if (!SettingsHelper.IsCrashWatchdogEnabled())
                return null;
            string? channel = game.StartsWith("Nelian Client", StringComparison.Ordinal)
                ? (SettingsHelper.GetNelianVersion() == "1.21" ? "client-1.21" : "client")
                : null;
            var w = new GameWatchdog(p, game, channel, KillGame);
            _watch = w;
            return w;
        }

        /// <summary>The crash question was already shown for the game that just ended.</summary>
        private bool CrashShown => _watch?.Fired == true;

        public async Task<bool> CheckJavaPerformance()
        {
            if (!IsLaptop())
                return true;

            try
            {
                if (JavaUtil.sdec())
                    return true;
            }
            catch (Exception ex)
            {
                Logger.LogError($"CheckJavaPerformance error: {ex.Message}");
                return true;
            }

            if (!AppHost.ShellReady)
                return true;

            // _javaTcs: blocks another launch while asking; Dispose answers it with false
            var tcs = new TaskCompletionSource<bool>(TaskCreationOptions.RunContinuationsAsynchronously);
            _javaTcs = tcs;

            var ask = AppHost.ConfirmAsync(T("Main.NoGPUTitle"), T("Main.NoGPUText"), T("Main.SetHighNow"), T("Main.NotNow"));
            await Task.WhenAny(ask, tcs.Task);
            bool apply = ask.IsCompletedSuccessfully && ask.Result;
            _javaTcs = null;

            if (apply)
            {
                try { JavaUtil.sdecx(); }
                catch (Exception ex) { Logger.LogError($"Java performance error: {ex.Message}"); }
            }

            return true;
        }
 
        public async void LaunchApi()
        {
            try
            {
                DiscordPresence.Preparing(DiscordPresence.NelianGame());
                await CheckJavaPerformance();

                // Nelian 1.8.9 runs on the JDK 21 the launcher keeps in its own java folder; install it here if missing.
                if (JavaUtil.GetJavawPath() == null)
                {
                    Lock();
                    Status(T("Splash.InstallingJava"));
                    if (!await JavaUtil.ac(initial: true) || JavaUtil.GetJavawPath() == null)
                    {
                        Status(T("Main.JavaMissing"), true);
                        Fail(T("Main.JavaMissing"));
                        return;
                    }
                }

                Lock();

                Status(T("Main.VerifyingAssets"));
                await AssetsManager.CopyAssetsToMinecraftAsync();

                // The published client holds no Minecraft: the game jar is made here from the player's vanilla 1.8.9.
                string rt;
                try
                {
                    rt = await ClientOverlay.PrepareOrLegacyAsync(UpdateManager.LocalClientPath, UpdateManager.LegacyClientPath, async () =>
                    {
                        Status(T("Main.DownloadingClient"));
                        void OnProgress(int pct) => Ui.Post(() => Status(LanguageManager.GetFormatted("Main.DownloadingClientPercent", pct)));
                        UpdateManager.ProgressChanged += OnProgress;
                        try
                        {
                            if (!await UpdateManager.EnsureClientAsync())
                                throw new InvalidOperationException(T("Main.RuntimeNotFound"));
                        }
                        finally { UpdateManager.ProgressChanged -= OnProgress; }
                    }, () => Task.FromResult(JavaUtil.GetJavawPath()!), new Progress<string>(m => Status(m)));
                }
                catch (Exception ex)
                {
                    Logger.LogError($"Nelian 1.8.9 could not be prepared: {ex}");
                    Status(ex.Message, true);
                    Fail(ex.Message);
                    return;
                }

                if (_session == null)
                {
                    Fail(T("Main.NoSession"));
                    return;
                }

                var (ip, port) = Server(SettingsHelper.GetLaunchServer());

                Status(T("Main.PreparingFiles"));

                _nelian = new NelianLauncher();
                NelianLauncher l = _nelian;
                string tk = Token();
                _token = tk;

                var o = new NelianLaunchOptions
                {
                    gd = Path.Combine(Os.AppData, ".minecraft"),
                    jp = JavaSelection.For(8, "Nelian Client 1.8.9"),
                    rf = rt,
                    vj = NelianVersion.Json
                        .Replace("\"id\": \"Nelian\"", $"\"id\": \"{tk}\"")
                        .Replace("\"name\": \"Nelian\"", $"\"name\": \"{tk}\""),
                    us = _session.Username,
                    uuid = _session.UUID,
                    at = _session.AccessToken ?? "0",
                    mr = SettingsHelper.GetMemory(),
                    fs = SettingsHelper.IsFullscreenEnabled(),
                    sw = SettingsHelper.GetWindowWidth(),
                    sh = SettingsHelper.GetWindowHeight(),
                    si = ip,
                    sp = port,
                    rt = tk,
                    ej = new[]
                    {
                        // G1 with the official launcher's tuning (1.21 gets the same from CmlLib): a larger young
                        // generation and reserve, so the client's short-lived garbage never triggers mixed collections.
                        // Measured on JDK 21 in a 200-hologram scene: young pauses 2-3 ms instead of up to 16 ms.
                        "-XX:+UnlockExperimentalVMOptions",
                        "-XX:+UseG1GC",
                        "-XX:G1NewSizePercent=20",
                        "-XX:G1ReservePercent=20",
                        "-XX:MaxGCPauseMillis=50",
                        "-XX:G1HeapRegionSize=32M",
                        "-XX:+AlwaysPreTouch",
                        "-XX:+UseCompressedOops",
                        "-XX:+DisableExplicitGC",
                        "-XX:+UseStringDeduplication",
                        "-XX:+ParallelRefProcEnabled",
                        "-XX:-OmitStackTraceInFastThrow",
                        "-XX:+OptimizeStringConcat",
                        "-XX:+UseLargePages",
                        "-XX:LargePageSizeInBytes=2m"
                    }
                };

                Process p;

                try
                {
                    await l.efa(o, new Progress<string>(m => Status(m)));
                    p = await Task.Run(() => l.cp(o));
                    // the client checks this one-time ticket with the launcher at start-up (see ClientBridge)
                    ClientBridge.AttachLaunchTicket(p, _session.Username);
                }
                catch (Exception ex)
                {
                    Fail(ex.Message);
                    return;
                }

                _runningGameProcess = p;
                _error = Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.Unknown");

                Output(p);
                Status(T("Main.Launching"));

                LaunchBehavior behavior = SettingsHelper.GetLaunchBehavior();
                Stopwatch sw = Stopwatch.StartNew();

                int code = await Run(p, behavior, () =>
                {
                    DelToken();
                    DiscordPresence.Playing(DiscordPresence.NelianGame());
                }, DiscordPresence.NelianGame());

                sw.Stop();
                Cleanup();
                DelToken();

                if (behavior == LaunchBehavior.Close)
                {
                    ExitApp();
                    return;
                }

                RestoreForm(behavior);
                Unlock();
                if (CrashShown)
                {
                    Status(T("Main.CrashDetected"));
                }
                else if (code != 0)
                {
                    string msg = LanguageManager.GetFormatted("Main.CrashExitCode", code);
                    Status(msg, true);
                    MessageBox.Show(msg, T("Modrinth.CrashDetected"), MessageBoxButtons.OK, MessageBoxIcon.Error);
                }
                else
                {
                    Status(string.Format(T("Main.PlayTime"), sw.Elapsed.ToString("hh\\:mm\\:ss")));
                }
            }
            catch (Exception ex)
            {
                Fail(string.Format(T("Main.PrepareFailed"), ex.Message));
            }
        }

        /// <summary>Nelian Client 1.21: vanilla 1.21.11 through CmlLib plus the Nelian jar (see <see cref="Nelian121"/>).</summary>
        public async void LaunchNelian121()
        {
            try
            {
                if (_session == null)
                {
                    Fail(T("Main.NoSession"));
                    return;
                }

                Lock();
                DiscordPresence.Preparing(DiscordPresence.NelianGame());
                Status(T("Main.PreparingFiles"));
                var status = new Progress<string>(m => Status(m));
                string tk = Token();
                _token = tk;
                var option = new MLaunchOption
                {
                    Session = _session,
                    MaximumRamMb = SettingsHelper.GetMemory(),
                    FullScreen = SettingsHelper.IsFullscreenEnabled(),
                    ScreenWidth = SettingsHelper.GetWindowWidth(),
                    ScreenHeight = SettingsHelper.GetWindowHeight(),
                    GameLauncherName = "Nelian",
                    GameLauncherVersion = NelianNetworks.LauncherVersion(),
                    ExtraGameArguments = new[] { new MArgument("--Integration") },
                    JavaPath = JavaSelection.For(21, "Nelian Client 1.21.11")
                };
                var (ip, port) = Server(SettingsHelper.GetLaunchServer());
                if (!string.IsNullOrWhiteSpace(ip))
                {
                    option.ServerIp = ip;
                    option.ServerPort = port;
                }

                Process p;
                try
                {
                    p = await Nelian121.CreateProcessAsync(tk, option, status);
                    // the client checks this one-time ticket with the launcher at start-up (see ClientBridge)
                    ClientBridge.AttachLaunchTicket(p, _session.Username);
                }
                catch (Exception ex)
                {
                    DelToken();
                    Fail(ex.Message);
                    return;
                }

                _runningGameProcess = p;
                _error = Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.Unknown");
                Output(p);
                Status(T("Main.Launching"));

                LaunchBehavior behavior = SettingsHelper.GetLaunchBehavior();
                Stopwatch sw = Stopwatch.StartNew();
                int code = await Run(p, behavior, () => DiscordPresence.Playing(DiscordPresence.NelianGame()), DiscordPresence.NelianGame());
                sw.Stop();
                DelToken();

                if (behavior == LaunchBehavior.Close)
                {
                    ExitApp();
                    return;
                }

                RestoreForm(behavior);
                Unlock();
                if (CrashShown)
                {
                    Status(T("Main.CrashDetected"));
                }
                else if (code != 0)
                {
                    string msg = LanguageManager.GetFormatted("Main.CrashExitCode", code);
                    Status(msg, true);
                    MessageBox.Show(msg, T("Modrinth.CrashDetected"), MessageBoxButtons.OK, MessageBoxIcon.Error);
                }
                else
                {
                    Status(string.Format(T("Main.PlayTime"), sw.Elapsed.ToString("hh\\:mm\\:ss")));
                }
            }
            catch (Exception ex)
            {
                Fail(string.Format(T("Main.PrepareFailed"), ex.Message));
            }
        }

        public async void LaunchVanilla(string version)
        {
            try
            {
                if (_session == null)
                {
                    MessageBox.Show(T("Main.NoSession"), T("Main.ErrorTitle"), MessageBoxButtons.OK, MessageBoxIcon.Error);
                    return;
                }

                Lock();
                DiscordPresence.Preparing("Minecraft " + version);
                Status(string.Format(T("Main.LaunchingVanilla"), version));

                var option = new MLaunchOption
                {
                    Session = _session,
                    MaximumRamMb = SettingsHelper.GetMemory(),
                    FullScreen = SettingsHelper.IsFullscreenEnabled(),
                    ScreenWidth = SettingsHelper.GetWindowWidth(),
                    ScreenHeight = SettingsHelper.GetWindowHeight(),
                    GameLauncherName = "Nelian",
                    GameLauncherVersion = NelianNetworks.LauncherVersion()
                };

                var (ip, port) = Server(SettingsHelper.GetLaunchServer());
                if (!string.IsNullOrWhiteSpace(ip))
                {
                    option.ServerIp = ip;
                    option.ServerPort = port;
                }

                var p = await LocalVersions.InstallAndBuildAsync(_launcher.MinecraftPath, version, option);
                _runningGameProcess = p;
                _error = Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.Unknown");
                Output(p);

                LaunchBehavior behavior = SettingsHelper.GetLaunchBehavior();
                Stopwatch sw = Stopwatch.StartNew();

                int code = await Run(p, behavior, () => DiscordPresence.Playing("Minecraft " + version), "Minecraft " + version);
                sw.Stop();

                if (behavior == LaunchBehavior.Close)
                {
                    ExitApp();
                    return;
                }

                RestoreForm(behavior);
                Unlock();

                if (code != 0 || CrashShown)
                {
                    Status(T("Main.CrashDetected"), !CrashShown);
                    if (!CrashShown)
                        MessageBox.Show(string.Format(T("Main.CrashMessage"), _error, code), T("Main.ErrorTitle"), MessageBoxButtons.OK, MessageBoxIcon.Error);
                }
                else
                {
                    Status(string.Format(T("Main.PlayTime"), sw.Elapsed.ToString("hh\\:mm\\:ss")));
                }
            }
            catch (Exception ex)
            {
                Unlock();
                MessageBox.Show(ex.ToString(), T("Main.ErrorTitle"), MessageBoxButtons.OK, MessageBoxIcon.Error);
            }
        }

        private static string ModpackLine(Instance instance)
        {
            string loader = instance.Loader ?? "";
            if (loader.Length > 0)
                loader = char.ToUpperInvariant(loader[0]) + loader[1..] + " ";
            return $"Modpack · {loader}{instance.MinecraftVersion}".Trim();
        }

        private void OnClosing(object? sender, System.ComponentModel.CancelEventArgs e)
        {
            if (_exiting)
                return;

            bool running = GameRunning();

            if (running && !_confirmed)
            {
                e.Cancel = true;
                WarnClose();
                return;
            }

            KillRunning();
            Cleanup();
            DiscordPresence.Shutdown();
        }

        private void KillRunning()
        {
            try
            {
                if (!GameRunning())
                    return;

                try
                {
                    _runningGameProcess.Kill(entireProcessTree: true);
                    _runningGameProcess.WaitForExit(5000);
                }
                catch (Exception ex)
                {
                    Logger.LogError($"Kill game error: {ex.Message}");
                }
                finally
                {
                    _runningGameProcess.Dispose();
                    _runningGameProcess = null;
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"KillRunning error: {ex.Message}");
            }
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                SettingsHelper.SettingsChanged -= OnSettings;
                AppHost.Closing -= OnClosing;
                AppHost.Closed -= OnClosed;

                _javaTcs?.TrySetResult(false);
                DiscordPresence.Shutdown();

                web?.Dispose();
            }

            base.Dispose(disposing);
        }
    }
}
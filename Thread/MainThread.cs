using CmlLib.Core.Auth;
using CmlLib.Core.Auth.Microsoft;
using Nelian.Helper;
using Nelian.Platform;
using Nelian.Services.LogService;
using Nelian.Services.UI.Backend;
using Nelian.Services.UI.LanguageService;
using Nelian.Services.UI.NotificationService;
using Nelian.Services.UpdateService;
using System.Diagnostics;

namespace Nelian
{
    /// <summary>
    /// Application controller (formerly the WinForms main form): owns the pages, switches between
    /// them, runs the splash, the update checks and remembers the window size.
    /// </summary>
    public sealed class MainThread
    {
        private const int DefaultWidth = 1254, DefaultHeight = 682, MinWidth = 940, MinHeight = 580;
        private static readonly string WindowCfg = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Nelian", "window.cfg");

        private readonly JELoginHandler _login = BuildLogin();
        private static JELoginHandler BuildLogin()
        {
#if DEBUG
            // NELIAN_DEV_APPDATA: tests must not touch the real accounts
            if (Environment.GetEnvironmentVariable("NELIAN_DEV_APPDATA") is { Length: > 0 })
            {
                Directory.CreateDirectory(Os.MinecraftDir);
                return new JELoginHandlerBuilder().WithAccountManager(Path.Combine(Os.MinecraftDir, "cml_accounts.json")).Build();
            }
#endif
            return JELoginHandlerBuilder.BuildDefault();
        }

        private readonly Dictionary<Type, WebPage> _pages = new();
        private readonly Dictionary<WebPage, string> _ids = new();
        private WebPage? _current;
        // the Instances rail item comes back to Discover when that is where the user left the section
        private bool _inDiscover;
        private MainBackend? _main;
        private Splash? _splash;
        private Task? _preload;
        private bool _starting = true;
        private bool _checking;
        private UpdateCheckResult _state = UpdateCheckResult.NoUpdate;
        private System.Threading.Timer? _updateTimer;

        public UpdateCheckResult result;
        public bool hasUpdate;

        /// <param name="pack">A .mrpack the launcher was opened with (double click).</param>
        public void Run(string? pack = null)
        {
            if (pack != null) _packs.Enqueue(pack);
            ClientBridge.PackOpened += path =>
            {
                _packs.Enqueue(path);
                _ = OpenPacksAsync();
            };

            var cfg = LoadWindow();
            QuickSetup.Detect();
            Tours.Attach();

            AppHost.Ready += OnReady;
            AppHost.UpdateClicked += OnUpdateClicked;
            AppHost.BackClicked += OnBack;
            AppHost.NavClicked += OnNav;
            AppHost.Ready += SendNavLabels;
            SettingsHelper.SettingsChanged += (_, _) => SendNavLabels();
            AppHost.Closed += OnClosed;

            // the game client's Accounts screen adds Microsoft accounts through the launcher
            ClientBridge.Login = _login;
            ClientBridge.AccountsChanged += () =>
            {
                if (_pages.TryGetValue(typeof(AccountManagerbackend), out var page))
                    ((AccountManagerbackend)page).RefreshAccounts();
            };

            AppHost.Run("Nelian Launcher", cfg.W, cfg.H, MinWidth, MinHeight, cfg.Pos);
        }

        /// <summary>
        /// Another launcher is already open (<see cref="SingleInstance"/>): show only the splash, let a panel grow out
        /// of the logo with the warning, then close. Nothing else starts (no pages, bridge, Discord or update checks).
        /// </summary>
        public void RunSecondary()
        {
            var cfg = LoadWindow();
            Logger.LogInfo("Nelian is already running!");
            AppHost.Ready += () => _ = SecondaryAsync();
            AppHost.Run("Nelian Launcher", cfg.W, cfg.H, MinWidth, MinHeight, null, bridge: false);
        }

        private static async Task SecondaryAsync()
        {
            // let the splash logo sit for a moment, like a normal start, before the panel grows out of it
            await Task.Delay(350);
            string T(string k) => LanguageManager.Get(k);
            bool show = await SplashScreen.AskAsync<Nelian.Pages.NoticePanel, bool>(() => new("noticePanel"),
                p => p.Show(T("Instance.Title"), T("Instance.Sub"), T("Instance.Text"), T("Instance.Show"), T("Instance.Close")), none: false);
            if (show)
                await SingleInstance.ShowRunningAsync();
            AppHost.Window?.Close();
        }

        private readonly record struct WindowState(int W, int H, bool Max, Point? Pos);

        /// <summary>window.cfg: "width,height,maximized[,x,y]" (restore bounds, not the maximized ones).</summary>
        private static WindowState LoadWindow()
        {
            try
            {
                var a = File.ReadAllText(WindowCfg).Split(',');
                int w = Math.Max(int.Parse(a[0]), MinWidth);
                int h = Math.Max(int.Parse(a[1]), MinHeight);
                bool max = a.Length > 2 && a[2] == "1";
                Point? pos = a.Length > 4 && int.TryParse(a[3], out int x) && int.TryParse(a[4], out int y)
                    ? new Point(x, y) : null;
                return new WindowState(w, h, max, pos);
            }
            catch
            {
                return new WindowState(DefaultWidth, DefaultHeight, false, null);
            }
        }

        private System.Threading.Timer? _saveWindowTimer;

        /// <summary>Debounced: every move/resize event pushes the save 500 ms further, so it runs once after the drag ends.</summary>
        private void ScheduleSaveWindow()
        {
            _saveWindowTimer ??= new System.Threading.Timer(_ => Ui.Post(SaveWindow), null, Timeout.Infinite, Timeout.Infinite);
            _saveWindowTimer.Change(500, Timeout.Infinite);
        }

        private void SaveWindow()
        {
            try
            {
                var window = AppHost.NativeWindow;
                if (window == null || window.Minimized)
                    return;

                bool max = window.Maximized;
                Directory.CreateDirectory(Path.GetDirectoryName(WindowCfg)!);
                // Photino reports the maximized bounds while maximized; keep the previous restore bounds then.
                if (max && File.Exists(WindowCfg))
                {
                    var o = File.ReadAllText(WindowCfg).Split(',');
                    if (o.Length >= 2)
                    {
                        string tail = o.Length > 4 ? "," + o[3] + "," + o[4] : "";
                        File.WriteAllText(WindowCfg, o[0] + "," + o[1] + ",1" + tail);
                        return;
                    }
                }

                var size = window.Size;
                var loc = window.Location;
                File.WriteAllText(WindowCfg, size.Width + "," + size.Height + "," + (max ? 1 : 0) + "," + loc.X + "," + loc.Y);
            }
            catch(Exception ex)  { Logger.LogError($"Failed to save window state: {ex}"); }
        }

        private void OnReady()
        {
            LinuxWebView.OnReady();
            try
            {
                if (LoadWindow().Max)
                    AppHost.NativeWindow?.SetMaximized(true);
            }
            catch(Exception ex) {Logger.LogError($"I have no idea: {ex}"); }

            // Save once a move/resize settles, so a crash or a forced restart keeps the last bounds.
            if (AppHost.NativeWindow is { } nativewindow)
            {
                nativewindow.RegisterSizeChangedHandler((_, _) => ScheduleSaveWindow());
                nativewindow.RegisterLocationChangedHandler((_, _) => ScheduleSaveWindow());
                nativewindow.RegisterMaximizedHandler((_, _) => ScheduleSaveWindow());
                nativewindow.RegisterRestoredHandler((_, _) => ScheduleSaveWindow());
            }
            if (BuildInfo.isbeta == true)
            {
                NotificationProvider.CreateNotification("Warning", $"This build might not be the most stable, Beta Build:{BuildInfo.Code}");
                Logger.LogWarning($"This build might not be the most stable, Beta Build:{BuildInfo.Code}");
            }
            StartSplash();
        }

        // pages

        private T Get<T>(string id, Func<T> create) where T : WebPage
        {
            if (_pages.TryGetValue(typeof(T), out var p) && !p.IsDisposed)
                return (T)p;

            T page = create();
            _pages[typeof(T)] = page;
            _ids[page] = id;
            page.EnsureLoaded();
            return page;
        }

        private AccountManagerbackend Accounts() => Get("accounts", () =>
        {
            var __accountbackend = new AccountManagerbackend(_login);
            __accountbackend.OpenMainRequested += OpenMain;
            return __accountbackend;
        });

        private MainBackend Main() => Get("main", () =>
        {
            var mainback = new MainBackend();
            _main = mainback;
            mainback.SettingsRequested += section =>
            {
                var page = SettingsPage();
                Show(page);
                if (page.Form is Nelian.Pages.SettingsForm sf) sf.ShowSection(section);
            };
            mainback.GoAccountManagerClicked += (s, e) => Show(Accounts());
            mainback.OpenModrinthRequested += (s, e) => Show(_inDiscover ? Discover() : Instances());
            mainback.OpenSkinsRequested += (s, e) => Show(Skins());
            mainback.ThemeChanged += AppHost.SetTheme;
            if (AppHost.LastWallpaperTheme is { } th) mainback.WpTheme(th.Bg, th.Bar);
            return mainback;
        });

        private ModrinthBackend Discover() => Get("modrinth_discover", () =>
        {
            var s = new ModrinthBackend();
            s.BackRequested += (a, b) => Show(Instances());
            return s;
        });

        private FormPage SettingsPage() => Get("settings", () =>
        {
            var form = new Nelian.Pages.SettingsForm(Main());
            var page = new FormPage("settings", form);
            form.WallpaperInfo = page.View.WallpaperInfoAsync;
            return page;
        });

        private SkinBackend Skins() => Get("skins", () =>
        {
            var s = new SkinBackend();
            s.BackRequested += BackToMain;
            return s;
        });

        private ModrinthMainBackend Instances() => Get("modrinth", () =>
        {
            var m = new ModrinthMainBackend();
            m.BackRequested += BackToMain;
            m.DiscoverRequested += (s, e) => Show(Discover());
            m.LaunchFunc = (i, p) => _main?.LaunchModrinthAsync(i, p) ?? throw new InvalidOperationException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.NotReady"));
            return m;
        });

        private void BackToMain(object? s, EventArgs e)
        {
            var m = Main();
            Show(m);
            m.SetSession(MainBackend._session);
            UpdateBackButton();
        }

        private void OpenMain(MSession session)
        {
            var main__ = Main();
            Show(main__);
            main__.SetSession(session);
            // the rail was locked while there was no account; SetSession set it
            UpdateBackButton();
            _ = OpenPacksAsync();
        }

        // .mrpack files the launcher was opened with, waiting for their question
        private readonly Queue<string> _packs = new();
        private bool _openingPacks, _packSignInShown;

        /// <summary>
        /// Asks about the waiting .mrpack files one after another and installs the ones the user wants. They wait
        /// until the splash (with its update and setup questions) is over and an account is signed in, like the rest of
        /// the Instances section. On the UI thread.
        /// </summary>
        private async Task OpenPacksAsync()
        {
            if (_starting || _openingPacks || _packs.Count == 0)
                return;
            if (MainBackend._session == null)
            {
                // OpenMain comes back here after the sign-in
                if (!_packSignInShown)
                    Cards.Note(LanguageManager.GetFormatted("Modrinth.OpenPackSignIn", Path.GetFileName(_packs.Peek())));
                _packSignInShown = true;
                return;
            }

            _openingPacks = true;
            try
            {
                while (_packs.TryDequeue(out string? path))
                {
                    var instances = Instances();
                    await instances.OpenPackAsync(path, () => Show(instances));
                }
            }
            catch (Exception ex) { Logger.LogError($"Opening a .mrpack failed: {ex}"); }
            finally { _openingPacks = false; }
        }

        private void Show(WebPage page)
        {
            if (page == _current || !_ids.TryGetValue(page, out string? id))
                return;

            var old = _current;
            _current = page;
            if (page is ModrinthBackend) _inDiscover = true;
            else if (page is ModrinthMainBackend) _inDiscover = false;
            AppHost.ShowPage(id);
            UpdateBackButton();
            page.Visible = true;

            if (old != null)
                old.Visible = false;

            if (page is ModrinthBackend mb)
                _ = PlayDiscoverEnter(mb);
        }

        /// <summary>Pages are switched from the shell's nav rail. The back button is only for pages below one
        /// of its items (Discover, under Instances). Without an account the rail is locked to Accounts.</summary>
        private void UpdateBackButton()
        {
            string tip = LanguageManager.Get("Main.Back") is string t && !t.StartsWith("No translation") ? t : "Back";
            AppHost.SetBackButton(_current is ModrinthBackend, tip);
            AppHost.SetNav(locked: MainBackend._session == null);
        }

        private static readonly string[] NavKeys = { "Main.Home", "Main.Instances", "Main.Skins", "Main.Settings", "Main.Logs", "Main.Help", "Main.Accounts" };

        private static void SendNavLabels()
        {
            var labels = new Dictionary<string, string>();
            foreach (string k in NavKeys)
                labels[k] = LanguageManager.Get(k);
            AppHost.SetNav(labels: labels);
        }

        /// <summary>A nav rail item. The settings drawer lives in the main page, so "settings" shows main and opens it;
        /// leaving main with the drawer open saves it first, like Esc does.</summary>
        private void OnNav(string item)
        {
            if (item == "logs") //guess
            {
                if (_main != null) _main.OpenLog(); else Nelian.LogViewer.OpenLogger();
                return;
            }
            if (item == "accounts")
            {
                LeaveSettings();
                Show(Accounts());
                return;
            }
            // everything else needs an account (first start: the accounts page is the only way on)
            if (MainBackend._session == null)
                return;

            switch (item)
            {
                case "main":
                    if (_current is MainBackend) LeaveSettings();
                    else BackToMain(this, EventArgs.Empty);
                    break;
                case "settings":
                    // the settings page is a Nelian.Forms form (Pages/SettingsForm)
                    Show(SettingsPage());
                    break;
                case "instances":
                    LeaveSettings();
                    // from elsewhere: back where the section was left; on Discover itself: up to Instances
                    Show(_inDiscover && _current is not ModrinthBackend ? Discover() : Instances());
                    break;
                case "skins":
                    LeaveSettings();
                    Show(Skins());
                    break;
            }
        }

        // The old settings drawer saved when it was left; the settings form saves every change at once.
        private void LeaveSettings() { }

        private void OnBack()
        {
            var page = _current;
            if (page == null || page is MainBackend)
                return;

            if (page is AccountManagerbackend)
            {
                if (MainBackend._session != null)
                    BackToMain(this, EventArgs.Empty);
                return;
            }

            // The pages' back logic is in C# (closes a detail view first, then leaves).
            if (page is ModrinthBackend discover)
            {
                discover.GoBack();
                return;
            }
            if (page is SkinBackend skins)
            {
                skins.GoBack();
            }
        }

        private async Task PlayDiscoverEnter(ModrinthBackend m)
        {
            try
            {
                var t = m.ReadyTask;
                if (await Task.WhenAny(t, Task.Delay(5000)) != t)
                    return;

                await Task.Delay(100);
                if (!m.IsDisposed && m == _current)
                    m.PlayEnterAnimation();
            }
            catch (Exception ex) { Debug.WriteLine(ex); }
        }

        //splash

        private void StartSplash()
        {
            _starting = true;
            AppHost.SetUpdateIndicator(visible: false, tooltip: LanguageManager.Get("Main.UpdateChecking"));

            _splash = new Splash();
            _splash.LoadingFinished += OnSplashFinished;
            _splash.StartLoading();

            // on first launch the pages load after quick setup, so they start in the chosen language and theme
            _preload = QuickSetup.Pending ? PreloadAfterSetup() : Preload();
        }

        private async Task PreloadAfterSetup()
        {
            await QuickSetup.Completed;
            await Preload();
        }

        private async Task Preload()
        {
            try
            {
                var __main = Main();
                var __instances = Instances();
                var __search = Discover();
                var __skins = Skins();
                // Every page is ready behind the splash, so the first click on the rail never waits.
                Accounts();
                SettingsPage();
                await Task.WhenAny(Task.WhenAll(__main.ReadyTask, __instances.ReadyTask, __search.ReadyTask, __skins.ReadyTask), Task.Delay(10000));
            }
            catch (Exception ex) { Debug.WriteLine(ex); }
        }

        private async void OnSplashFinished()
        {
            if (_preload != null)
                await Task.WhenAny(_preload, Task.Delay(10000));

            _starting = false;
            _splash?.Dispose();
            _splash = null;

            // The accounts page signs in while it loads behind the splash; if that is done the main page is already up.
            if (_current == null)
                Show(Accounts());
            AppHost.SetSplash(show: false);
            AppHost.SetUpdateIndicator(visible: true);
            Tours.Send();
            StartUpdateChecks();
            _ = OpenPacksAsync();
#if DEBUG
            _main?.StartTestGame();
#endif
        }

        //updates

        private void StartUpdateChecks()
        {
            _updateTimer ??= new System.Threading.Timer(_ => Ui.Post(async () => await PerformUpdateCheck()), null,
                TimeSpan.FromSeconds(5), TimeSpan.FromMinutes(30));
        }

        private async void OnUpdateClicked()
        {
            if (_starting)
                return;

            await PerformUpdateCheck();

            if (_state == UpdateCheckResult.LauncherUpdate)
            {
                UpdateManager.ApplyLauncherUpdate();
            }
            else if (_state == UpdateCheckResult.ClientUpdate)
            {
                try
                {
                    AppHost.SetUpdateIndicator(enabled: false, tooltip: LanguageManager.Get("Main.UpdateApplying"));
                    if (await UpdateManager.ApplyClientUpdateAsync())
                    {
                        _state = UpdateCheckResult.NoUpdate;
                        AppHost.SetUpdateIndicator(hasUpdate: false, tooltip: LanguageManager.Get("Main.UpdateNoUpdate"));
                    }
                }
                catch (Exception ex)
                {
                    string msg = string.Format(LanguageManager.Get("Main.UpdateCheckError"), ex.Message);
                    AppHost.SetUpdateIndicator(tooltip: msg);
                    MessageBox.Show(msg, LanguageManager.Get("Main.ErrorTitle"), MessageBoxButtons.OK, MessageBoxIcon.Error);
                    Logger.LogError(ex.Message);
                }
                finally
                {
                    AppHost.SetUpdateIndicator(enabled: true);
                }
            }
            else
            {
                AppHost.SetUpdateIndicator(tooltip: LanguageManager.Get("Main.UpdateNoUpdate"));
            }
        }

        public async Task PerformUpdateCheck()
        {
            if (_checking)
                return;

            _checking = true;
            try
            {
                AppHost.SetUpdateIndicator(checking: true, tooltip: LanguageManager.Get("Main.UpdateChecking"));

                if (!await UpdateManager.IsNelianRepoReachableAsync() && BuildInfo.isbeta == false)
                {
                    NotificationProvider.CreateNotification(LanguageManager.Get("Main.NoConnection"), LanguageManager.Get("Main.NoConnectionSub"));
                    return;
                }

                result = await UpdateManager.CheckAllUpdatesAsync();
                _state = result;
                hasUpdate = result == UpdateCheckResult.LauncherUpdate || result == UpdateCheckResult.ClientUpdate;
                AppHost.SetUpdateIndicator(hasUpdate: hasUpdate, tooltip: LanguageManager.Get(hasUpdate ? "Main.UpdateAvailable" : "Main.UpdateNoUpdate"));
            }
            catch { }
            finally
            {
                AppHost.SetUpdateIndicator(checking: false);
                _checking = false;
            }
        }

        //shutdown

        private void OnClosed()
        {
            _saveWindowTimer?.Dispose();
            SaveWindow();
            _updateTimer?.Dispose();
            _splash?.Dispose();

            foreach (var page in _pages.Values)
            {
                try { page.Dispose(); } catch(Exception err) { Logger.LogError($"Something went wrong while dispoing page: {err}");}
            }

            _pages.Clear();
            _current = null;
        }
    }
}

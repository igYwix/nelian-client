using System.Collections.Concurrent;
using System.ComponentModel;
using System.Text.Json;
using Nelian.Helper;
using Nelian.Services.LogService;
using Photino.NET;

namespace Nelian.Platform
{
    /// <summary>
    /// Owns the single Photino window and the shell document, and routes messages between the
    /// shell, the page iframes and the C# backends.
    /// </summary>
    public static class AppHost
    {
        private const string WebViewArgs = "--disable-background-networking --disable-component-update --disable-sync --no-pings --disable-breakpad --disable-print-preview --disable-features=msSmartScreenProtection,Translate,msEdgeTranslate,OptimizationHints,AutofillServerCommunication,MediaRouter,CalculateNativeWinOcclusion";

        private static readonly JsonSerializerOptions Json = new(JsonSerializerDefaults.Web);
        private static readonly ConcurrentDictionary<string, WebView> Views = new();
        private static readonly ConcurrentDictionary<long, TaskCompletionSource<string>> Evals = new();
        private static readonly ConcurrentDictionary<long, TaskCompletionSource<string?>> Prompts = new();
        private static readonly ConcurrentDictionary<long, TaskCompletionSource<bool>> Confirms = new();
        private static readonly ConcurrentDictionary<long, TaskCompletionSource<int>> Choices = new();
        private static readonly ConcurrentDictionary<long, TaskCompletionSource<string?>> Inputs = new();
        private static readonly List<string> Pending = new();
        private static readonly object PendingLock = new();
        private static long _seq;
        private static bool _shellReady;
        private static bool _closedRaised;

        public static PhotinoWindow? NativeWindow { get; private set; }
        public static string? IconFile { get; private set; }
        public static AppWindow? Window { get; private set; }

        /// <summary>Raised on the UI thread once the shell document is loaded.</summary>
        public static event Action? Ready;

        /// <summary>Raised when the user tries to close the window. Set Cancel to keep it open.</summary>
        public static event EventHandler<CancelEventArgs>? Closing;

        /// <summary>Raised exactly once when the window is really closing.</summary>
        public static event Action? Closed;

        public static event Action? UpdateClicked;

        /// <summary>Quick setup / update sheet ("qs") and page tour ("tour_done") messages from the shell.</summary>
        internal static event Action<string, JsonElement>? ShellEvent;

        internal static void Post(object message) => PostShell(message);
        public static event Action? BackClicked;
        /// <summary>A nav rail item was clicked: main, instances, skins, settings, logs or accounts.</summary>
        public static event Action<string>? NavClicked;

        /// <summary>The shell's theme service measured the wallpaper's colours (window background, bar).</summary>
        public static event Action<string, string>? WallpaperTheme;

        /// <summary>The last one: the shell sends it once, maybe before anyone listens (it remembers the wallpaper's colours).</summary>
        public static (string Bg, string Bar)? LastWallpaperTheme { get; private set; }

        /// <summary>UI preferences for the shell's theme service (blur, transp, skin3d, accent, theme, dock) and Performance Mode.</summary>
        public static void SetUi(object ui, bool perf) => PostShell(new { t = "uiset", d = ui, perf });

        /// <summary>The wallpaper list { selected, items } for the shell's theme service (it plays the selected one).</summary>
        public static void SetWallpapers(object list) => PostShell(new { t = "wpset", d = list });

        /// <summary>The account shown at the bottom of the nav rail (name, head URL).</summary>
        public static void SetNavAccount(string name, string avatar) => PostShell(new { t = "navacc", name, avatar });

        /// <summary>While a game starts the rail locks Instances, Accounts and Settings.</summary>
        public static void SetNavBusy(bool on) => PostShell(new { t = "navbusy", on });

        /// <summary>Shows a page's spotlight tour (Platform/Tours.cs); force = even if it was seen.</summary>
        public static void ShowTour(string page, bool force = false) => PostShell(new { t = "tour", k = page, force });

        /// <summary>Pauses the wallpaper video while a game runs.</summary>
        public static void PauseWallpaper(bool on) => PostShell(new { t = "wppause", on });
        public static event Action? FocusIn;
        public static event Action? FocusOut;

        /// <summary>True when the top strip of the window (where the dock bar is) sits on a monitor's work area enough to grab it.</summary>
        private static bool IsOnScreen(PhotinoWindow w)
        {
            try
            {
                var loc = w.Location;
                var size = w.Size;
                var top = new Rectangle(loc.X, loc.Y, size.Width, 40);
                foreach (var m in w.Monitors)
                {
                    var r = Rectangle.Intersect(m.WorkArea, top);
                    if (r.Width >= 120 && r.Height >= 20)
                        return true;
                }
                return false;
            }
            catch
            {
                return true;
            }
        }

        /// <param name="bridge">False for a second launcher (<see cref="SingleInstance"/>): it must not take over the client bridge.</param>
        public static void Run(string title, int width, int height, int minWidth, int minHeight, Point? location = null, bool bridge = true)
        {
            Ui.InstallContext();
            LocalServer.Start(Os.NelianData, bridge);

            var w = new PhotinoWindow { LogVerbosity = 0 }
                .SetTitle(title)
                .SetUseOsDefaultSize(false)
                .SetUseOsDefaultLocation(false)
                .SetSize(width, height)
                .SetMinSize(minWidth, minHeight)
                .SetResizable(true)
                .SetContextMenuEnabled(false)
                .SetDevToolsEnabled(BuildInfo.isbeta)
                .SetZoom(100);

            // Linux: the shell's bar replaces the system title bar (decided before the window exists)
            if (UnixChrome.WantChromeless())
                w.SetChromeless(true);

            if (location is Point p)
                w.SetLocation(p);
            else
                w.Center();

            string iconDir = Path.Combine(Os.NelianData, "app");
            // December: the santa hat icon (AppAssets.Seasonal)
            string? icon = Os.IsWindows ? AppAssets.Extract(AppAssets.Seasonal("icon.ico"), iconDir)
                         : Os.IsLinux ? AppAssets.Extract(AppAssets.Seasonal("splash-logo.png"), iconDir)
                         : null;
            IconFile = icon;
            if (icon != null)
                w.SetIconFile(icon);

            if (Os.IsWindows)
            {
                string existing = Environment.GetEnvironmentVariable("WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS") ?? "";
                string args = (existing + " " + WebViewArgs + " " + SettingsHelper.BuildBrowserArgs()).Trim();
                Environment.SetEnvironmentVariable("WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS", args);
                w.SetBrowserControlInitParameters(args);

                // NELIAN_WEBVIEW_DATA: separate WebView2 profile for a dev instance next to the installed launcher
                string userData = Environment.GetEnvironmentVariable("NELIAN_WEBVIEW_DATA") is { Length: > 0 } dev ? dev : Path.Combine(Os.NelianData, "HtmlWebView2");
                Directory.CreateDirectory(userData);
                w.SetTemporaryFilesPath(userData);
            }

            w.RegisterWindowCreatedHandler((s, e) =>
            {
                WindowsChrome.StopHiding();
                if (location != null && !IsOnScreen(w))
                    w.Center();
                Ui.Attach(w);
                Nelian.Forms.UiDispatcher.UseWindow(w);   // Nelian.Forms pages run their work on this window's thread
                if (OperatingSystem.IsWindows())
                {
                    AppWindow.Native.StyleTitleBar(w.WindowHandle, Color.FromArgb(22, 13, 38));
                    WindowsChrome.Apply(w.WindowHandle);
                    AppWindow.Native.SetIcon(w.WindowHandle, IconFile);
                }
                else
                {
                    UnixChrome.Apply(title);
                }
            });
            w.RegisterWebMessageReceivedHandler((s, msg) => OnShellMessage(msg));
            w.RegisterWindowClosingHandler((s, e) => OnClosing());
            w.RegisterMaximizedHandler((s, e) => PostShell(new { t = "winstate", max = true }));
            w.RegisterRestoredHandler((s, e) => PostShell(new { t = "winstate", max = w.Maximized }));
            w.RegisterFocusInHandler((s, e) => { PostShell(new { t = "focus", on = true }); FocusIn?.Invoke(); });
            w.RegisterFocusOutHandler((s, e) => { PostShell(new { t = "focus", on = false }); FocusOut?.Invoke(); });

            NativeWindow = w;
            Window = new AppWindow(w);

            // Keep the window off screen until the shell has loaded and painted (Windows only),
            // with a fallback so a broken WebView never leaves an invisible process behind.
            WindowsChrome.HideNextWindow();
            _ = Task.Delay(15000).ContinueWith(_ => Ui.Post(WindowsChrome.Reveal));

            w.Load(new Uri(LocalServer.Origin + "/shell"));
            w.WaitForClose();

            RaiseClosed();
            Ui.Detach();
            LocalServer.Stop();
        }

        // ------------------------------------------------------------------ messaging

        private static void PostShell(object message)
        {
            string s = JsonSerializer.Serialize(message, Json);

            lock (PendingLock)
            {
                if (!_shellReady)
                {
                    Pending.Add(s);
                    return;
                }
            }

            Ui.Post(() =>
            {
                try { NativeWindow?.SendWebMessage(s); }
                catch (Exception ex) { Logger.LogError($"Shell send failed: {ex.Message}"); }
            });
        }

        private static void OnShellMessage(string raw)
        {
            try
            {
                using var doc = JsonDocument.Parse(raw);
                var r = doc.RootElement;
                string? t = Str(r, "t");

                switch (t)
                {
                    case "ready":
                        string[] queued;
                        lock (PendingLock)
                        {
                            _shellReady = true;
                            queued = Pending.ToArray();
                            Pending.Clear();
                        }
                        foreach (string q in queued)
                            NativeWindow?.SendWebMessage(q);
                        if (OperatingSystem.IsWindows() && NativeWindow != null)
                            AppWindow.Native.SetIcon(NativeWindow.WindowHandle, IconFile);
                        NativeWindow?.SendWebMessage(JsonSerializer.Serialize(new { t = "chrome", custom = WindowsChrome.Active || UnixChrome.Active, os = Os.IsWindows ? "win" : Os.IsMac ? "mac" : "linux", max = NativeWindow.Maximized }, Json));
                        Ready?.Invoke();
                        // Queued behind everything Ready posted, so the first painted frame already has it.
                        PostShell(new { t = "reveal" });
                        break;

                    case "painted":
                        WindowsChrome.Reveal();
                        break;

                    case "msg":
                        if (Str(r, "p") is string p && Views.TryGetValue(p, out var view))
                            view.RaiseMessage(Str(r, "d") ?? "");
                        break;

                    case "ret":
                        if (r.TryGetProperty("id", out var idEl) && idEl.TryGetInt64(out long id) && Evals.TryRemove(id, out var tcs))
                            tcs.TrySetResult(Str(r, "v") ?? "null");
                        break;

                    case "prompt":
                        if (r.TryGetProperty("id", out var pidEl) && pidEl.TryGetInt64(out long pid) && Prompts.TryRemove(pid, out var ptcs))
                            ptcs.TrySetResult(Str(r, "v"));
                        break;

                    case "dlg":
                        if (r.TryGetProperty("id", out var didEl) && didEl.TryGetInt64(out long did))
                        {
                            bool yes = r.TryGetProperty("v", out var dv) && dv.ValueKind == JsonValueKind.True;
                            bool alt = dv.ValueKind == JsonValueKind.String && dv.GetString() == "alt";
                            if (Choices.TryRemove(did, out var ctcs))
                                ctcs.TrySetResult(yes ? 1 : alt ? 2 : 0);
                            else if (Confirms.TryRemove(did, out var dtcs))
                                dtcs.TrySetResult(yes);
                            else if (Inputs.TryRemove(did, out var itcs))
                                itcs.TrySetResult(yes ? Str(r, "value") : null);
                        }
                        break;

                    case "win":
                        OnWindowCommand(Str(r, "a"), r.TryGetProperty("ht", out var ht) && ht.TryGetInt32(out int h) ? h : WindowsChrome.HTCAPTION);
                        break;

                    case "back":
                        BackClicked?.Invoke();
                        break;

                    case "wptheme":
                        LastWallpaperTheme = (Str(r, "bg") ?? "", Str(r, "bar") ?? "");
                        WallpaperTheme?.Invoke(LastWallpaperTheme.Value.Bg, LastWallpaperTheme.Value.Bar);
                        break;

                    case "go":
                        if (Str(r, "p") is string go)
                            NavClicked?.Invoke(go);
                        break;

                    case "upd_click":
                        UpdateClicked?.Invoke();
                        break;

                    case "qs":
                    case "tour_done":
                        ShellEvent?.Invoke(t, r.Clone());
                        break;

                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"Shell message error: {ex.Message}");
            }
        }

        private static string? Str(JsonElement r, string n) =>
            r.TryGetProperty(n, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() : null;

        private static void OnWindowCommand(string? action, int hitTest)
        {
            var w = NativeWindow;
            if (w == null)
                return;

            switch (action)
            {
                case "drag":
                    if (OperatingSystem.IsWindows())
                        WindowsChrome.BeginDrag(hitTest);
                    else
                        UnixChrome.BeginDrag(hitTest);
                    break;
                case "min":
                    w.SetMinimized(true);
                    break;
                case "max":
                    w.SetMaximized(!w.Maximized);
                    PostShell(new { t = "winstate", max = w.Maximized });
                    break;
                case "close":
                    w.Close();
                    break;
            }
        }

        // ------------------------------------------------------------------ pages

        internal static void RegisterView(WebView view)
        {
            Views[view.Id] = view;
            PostShell(new { t = "add", p = view.Id });
        }

        internal static void UnregisterView(WebView view)
        {
            if (Views.TryRemove(view.Id, out _))
                PostShell(new { t = "remove", p = view.Id });
        }

        internal static void NavigateView(string id, string url) => PostShell(new { t = "nav", p = id, url });

        /// <summary>A message for a page's chrome.webview "message" listeners (Nelian.Forms pages).</summary>
        internal static void DeliverToView(string id, string data) => PostShell(new { t = "deliver", p = id, d = data });

        internal static Task<string> EvalInView(string id, string js)
        {
            long n = Interlocked.Increment(ref _seq);
            var tcs = new TaskCompletionSource<string>(TaskCreationOptions.RunContinuationsAsynchronously);
            Evals[n] = tcs;
            PostShell(new { t = "eval", p = id, id = n, js });
            return tcs.Task;
        }

        public static void ShowPage(string id) => PostShell(new { t = "show", p = id });

        /// <summary>Shows or hides (animated) the shell's universal back button.
        /// <paramref name="icon"/> "account" shows a non-clickable account badge in its place.</summary>
        /// <summary>Nav rail state: <paramref name="locked"/> leaves only Accounts, Logs and Help usable (no account yet);
        /// <paramref name="labels"/> are the item captions in the launcher's language.</summary>
        public static void SetNav(bool? locked = null, IDictionary<string, string>? labels = null) => PostShell(new { t = "navset", locked, labels });

        public static void SetBackButton(bool visible, string? tooltip = null, string icon = "back") => PostShell(new { t = "back", visible, tip = tooltip ?? "", icon });

        // ------------------------------------------------------------------ chrome

        public static void SetTheme(Color bg, Color bar)
        {
            PostShell(new { t = "theme", bg = $"{bg.R},{bg.G},{bg.B}", bar = $"{bar.R},{bar.G},{bar.B}" });
            var w = NativeWindow;
            if (OperatingSystem.IsWindows() && w != null)
                Ui.Post(() => AppWindow.Native.StyleTitleBar(w.WindowHandle, bar));
        }

        public static void SetUpdateIndicator(bool? visible = null, bool? checking = null, bool? hasUpdate = null, bool? enabled = null, string? tooltip = null)
        {
            var m = new Dictionary<string, object> { ["t"] = "upd" };
            if (visible.HasValue) m["visible"] = visible.Value;
            if (checking.HasValue) m["checking"] = checking.Value;
            if (hasUpdate.HasValue) m["has"] = hasUpdate.Value;
            if (enabled.HasValue) m["enabled"] = enabled.Value;
            if (tooltip != null) m["tip"] = tooltip;
            PostShell(m);
        }

        public static void SetSplash(bool? show = null, string? status = null, int? percent = null)
        {
            var m = new Dictionary<string, object> { ["t"] = "splash" };
            if (show.HasValue) m["show"] = show.Value;
            if (status != null) m["status"] = status;
            if (percent.HasValue) m["pct"] = percent.Value;
            PostShell(m);
        }

        public static void Toast(string title, string text, int ms = 5000) => PostShell(new { t = "toast", title, text, ms });

        /// <summary>A page's message like the old pages showed it: one line, green when it worked, red when not.</summary>
        public static void PageToast(string text, bool ok = false) => PostShell(new { t = "toast", title = "", text, ms = 4200, ok });

        /// <summary>Shows an in-app text prompt. Returns null when cancelled.</summary>
        public static Task<string?> PromptAsync(string title, string text, string placeholder = "", string ok = "OK", string cancel = "Cancel")
        {
            long n = Interlocked.Increment(ref _seq);
            var tcs = new TaskCompletionSource<string?>(TaskCreationOptions.RunContinuationsAsynchronously);
            Prompts[n] = tcs;
            PostShell(new { t = "prompt", id = n, title, text, placeholder, ok, cancel });
            return tcs.Task;
        }

        /// <summary>
        /// Shows a short code (device sign-in) with only a cancel button. The task completes with null
        /// when the user cancels; close it from code with <see cref="ClosePrompt"/>.
        /// </summary>
        public static (long Id, Task<string?> Task) ShowCode(string title, string text, string code, string cancel = "Cancel")
        {
            long n = Interlocked.Increment(ref _seq);
            var tcs = new TaskCompletionSource<string?>(TaskCreationOptions.RunContinuationsAsynchronously);
            Prompts[n] = tcs;
            PostShell(new { t = "prompt", id = n, title, text, code, ok = "", cancel });
            return (n, tcs.Task);
        }

        /// <summary>Closes a prompt opened by <see cref="ShowCode"/> or <see cref="PromptAsync"/> without an answer.</summary>
        public static void ClosePrompt(long id)
        {
            PostShell(new { t = "prompt_close", id });
            if (Prompts.TryRemove(id, out var tcs))
                tcs.TrySetResult("");
        }

        /// <summary>True once the shell document is loaded and can show dialogs.</summary>
        public static bool ShellReady { get { lock (PendingLock) return _shellReady && !_closedRaised; } }

        /// <summary>
        /// Native-looking dialog in the shell, above every page (Windows 11 ContentDialog): title, text, primary +
        /// cancel. An empty <paramref name="cancel"/> shows only the primary button (an alert).
        /// <paramref name="danger"/> paints the primary button red. False on cancel, Esc or when the window closes.
        /// </summary>
        public static Task<bool> ConfirmAsync(string title, string text, string ok, string? cancel, bool danger = false)
        {
            long n = Interlocked.Increment(ref _seq);
            var tcs = new TaskCompletionSource<bool>(TaskCreationOptions.RunContinuationsAsynchronously);
            Confirms[n] = tcs;
            PostShell(new { t = "dlg", id = n, title, text, ok, cancel, danger });
            return tcs.Task;
        }

        /// <summary>
        /// The dialog with a third, middle choice (<paramref name="alt"/>); the buttons are stacked.
        /// 1 = <paramref name="ok"/>, 2 = <paramref name="alt"/>, 0 = cancel, Esc or the window closing.
        /// </summary>
        public static Task<int> ChooseAsync(string title, string text, string ok, string alt, string cancel, bool danger = false)
        {
            long n = Interlocked.Increment(ref _seq);
            var tcs = new TaskCompletionSource<int>(TaskCreationOptions.RunContinuationsAsynchronously);
            Choices[n] = tcs;
            PostShell(new { t = "dlg", id = n, title, text, ok, alt, cancel, danger });
            return tcs.Task;
        }

        /// <summary>The same dialog with a text field (pre-filled with <paramref name="value"/>). The trimmed text, or null on cancel.</summary>
        public static Task<string?> InputAsync(string title, string? text, string value, string ok, string cancel, string placeholder = "", int max = 0)
        {
            long n = Interlocked.Increment(ref _seq);
            var tcs = new TaskCompletionSource<string?>(TaskCreationOptions.RunContinuationsAsynchronously);
            Inputs[n] = tcs;
            PostShell(new { t = "dlg", id = n, title, text = text ?? "", ok, cancel, input = value ?? "", placeholder, max });
            return tcs.Task;
        }

        // ------------------------------------------------------------------ closing

        private static bool OnClosing()
        {
            var e = new CancelEventArgs();
            try { Closing?.Invoke(null, e); }
            catch (Exception ex) { Logger.LogError($"Closing handler error: {ex.Message}"); }

            if (e.Cancel)
                return true;

            RaiseClosed();
            return false;
        }

        private static void RaiseClosed()
        {
            if (_closedRaised)
                return;

            _closedRaised = true;
            try { Closed?.Invoke(); }
            catch (Exception ex) { Logger.LogError($"Closed handler error: {ex.Message}"); }

            foreach (var t in Evals.Values) t.TrySetResult("null");
            foreach (var t in Prompts.Values) t.TrySetResult(null);
            foreach (var t in Confirms.Values) t.TrySetResult(false);
            foreach (var t in Choices.Values) t.TrySetResult(0);
            foreach (var t in Inputs.Values) t.TrySetResult(null);
        }
    }
}

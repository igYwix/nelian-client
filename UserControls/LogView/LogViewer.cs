using Nelian.Platform;
using Nelian.Services.LogService;
using Nelian.Services.UI.LanguageService;
using Photino.NET;

namespace Nelian
{
    /// <summary>
    /// Log console in its own window (a second Photino window owned by the main one), so it stays
    /// visible while the launcher is hidden during play — same as the old WinForms LogViewer.
    /// </summary>
    public static class LogViewer
    {
        private static readonly object Sync = new();
        private static readonly List<string> Buffer = new();
        private static PhotinoWindow? _window;
        // the content is a Nelian.Forms form (Pages/LogsForm) in this window; Photino's window.external is its bridge
        private static Nelian.Pages.LogsForm? _form;
        private static Nelian.Forms.Hosting.EmbeddedHost? _host;

        /// <summary>The page LocalServer serves at /logs (built when the window is created).</summary>
        internal static string? PageHtml { get; private set; }
        private static bool _ready;
        private static bool _hooked;
        private static System.Threading.Timer? _flush;
        private static bool _hidden;       // Windows: closed windows are hidden and reused (no reload flash)
        private static bool _placed;       // first open is created off-screen until the page has painted
        private static bool _appClosing;

        private static readonly string LogPath = Path.Combine(
            Os.AppData, ".minecraft", "logs");

        public static bool IsOpen => _window != null && !_hidden;

        public static void OpenLogger() => Ui.Post(OpenOnUi);

        private static string L(string key, string fallback)
        {
            return LanguageManager.Get(key, fallback);
        }

        private static void OpenOnUi()
        {
            Hook();

            if (_window != null)
            {
                try
                {
                    if (_hidden && Os.IsWindows)
                    {
                        _hidden = false;
                        PlaceOverMain(_window);
                        AppWindow.Native.ShowWindow(_window.WindowHandle, AppWindow.Native.SW_SHOW);
                    }

                    _window.SetMinimized(false);
                    if (Os.IsWindows)
                        AppWindow.Native.SetForegroundWindow(_window.WindowHandle);
                }
                catch { }
                return;
            }

            var main = AppHost.NativeWindow;
            if (main == null)
                return;

            _ready = false;
            _hidden = false;
            _placed = !Os.IsWindows;
            lock (Sync) Buffer.Clear();

            // WebView2 paints this colour before the page arrives (default would be a black/white flash).
            if (Os.IsWindows)
                Environment.SetEnvironmentVariable("WEBVIEW2_DEFAULT_BACKGROUND_COLOR", "FF1C1C1E");

            // the window opens at the form's size (LogsForm.pui.json) and can't get narrower than that; minHeight is the form's too
            FormView.UseLauncherStrings();
            var form = new Nelian.Pages.LogsForm();
            int width = (int)form.DesignWidth, height = (int)form.DesignHeight;
            int minWidth = width, minHeight = (int)form.MinHeight;

            var w = new PhotinoWindow(main) { LogVerbosity = 0 }
                .SetTitle(L("Logs.Text", "Nelian Logs"))
                .SetUseOsDefaultSize(false)
                .SetSize(width, height)
                .SetMinSize(minWidth, minHeight)
                .SetResizable(true)
                .SetContextMenuEnabled(false)
                .SetDevToolsEnabled(false);

            if (Os.IsWindows)
            {
                // Created off-screen, moved into place once the page is ready (see OnMessage "ready").
                w.SetUseOsDefaultLocation(false).SetLocation(new Point(-32000, -32000));
            }
            else
            {
                w.Center();
            }

            if (AppHost.IconFile != null)
                w.SetIconFile(AppHost.IconFile);

            w.RegisterWindowCreatedHandler((s, e) =>
            {
                // PhotinoWindow.WindowHandle throws PlatformNotSupportedException outside Windows.
                if (!Os.IsWindows) return;
                // SetSize is the outer size in pixels: add the title bar and borders, and the screen's scale
                var min = AppWindow.Native.OuterSize(w.WindowHandle, main.WindowHandle, minWidth, minHeight);
                w.SetMinSize(min.Width, min.Height);
                w.SetSize(AppWindow.Native.OuterSize(w.WindowHandle, main.WindowHandle, width, height));
                AppWindow.Native.StyleTitleBar(w.WindowHandle, Color.FromArgb(28, 28, 30));
                AppWindow.Native.SetIcon(w.WindowHandle, AppHost.IconFile);
            });
            w.RegisterWebMessageReceivedHandler((s, msg) => OnMessage(msg));
            w.RegisterWindowClosingHandler((s, e) =>
            {
                if (Os.IsWindows && !_appClosing && _window == w)
                {
                    // Hide instead of destroying so the next open is instant.
                    _hidden = true;
                    AppWindow.Native.ShowWindow(w.WindowHandle, AppWindow.Native.SW_HIDE);
                    return true;
                }

                _window = null;
                _form = null;
                _host = null;
                _ready = false;
                return false;
            });

            _window = w;
            form.FolderRequested += () => { if (Directory.Exists(LogPath)) Os.OpenFolder(LogPath); };
            form.LatestRequested += () => { string latest = Path.Combine(LogPath, "latest.log"); if (File.Exists(latest)) Os.Open(latest); };
            form.ExportRequested += Export;
            _form = form;
            _host = new Nelian.Forms.Hosting.EmbeddedHost(form, json => Ui.Post(() => { try { if (_window == w) w.SendWebMessage(json); } catch { } }));
            PageHtml = _host.BuildPage("");
            w.Load(new Uri(LocalServer.Origin + "/logs"));
            // Photino's message loop is already running, so this only creates the window.
            w.WaitForClose();
        }

        /// <summary>Centers the log window over the launcher window, inside the visible screen.</summary>
        private static void PlaceOverMain(PhotinoWindow w)
        {
            try
            {
                var main = AppHost.NativeWindow;
                if (main == null)
                    return;

                var size = w.Size;
                int x = main.Left + (main.Width - size.Width) / 2;
                int y = main.Top + (main.Height - size.Height) / 2;
                w.MoveTo(Math.Max(0, x), Math.Max(0, y), false);
            }
            catch { }
        }

        private static void Hook()
        {
            if (_hooked)
                return;

            _hooked = true;
            AppHost.Closed += () => _appClosing = true;
            LanguageManager.Changed += () => Ui.Post(() =>
            {
                try { _window?.SetTitle(L("Logs.Text", "Nelian Logs")); } catch { }
                _form?.OnLanguageChanged();
            });
            Logger.LogEntryAdded += (s, line) =>
            {
                if (_window == null)
                    return;

                lock (Sync)
                {
                    Buffer.Add(line);
                    // the page keeps 5000 lines; while the window is hidden nothing is sent, so cap what waits here too
                    if (Buffer.Count > MaxLines + 500)
                        Buffer.RemoveRange(0, Buffer.Count - MaxLines);
                }
            };
            _flush = new System.Threading.Timer(_ => Flush(), null, 150, 150);
        }

        private const int MaxLines = 5000;

        private static void Flush()
        {
            // a closed (hidden) window gets nothing: during play the game logs a lot and the hidden page would
            // keep building and trimming DOM lines; they are delivered at once when the window is shown again
            if (!_ready || _hidden)
                return;

            string[] lines;
            lock (Sync)
            {
                if (Buffer.Count == 0)
                    return;

                lines = Buffer.ToArray();
                Buffer.Clear();
            }

            Ui.Post(() => _form?.Append(lines));
        }

        private static void OnMessage(string raw)
        {
            try
            {
                // the form's own messages (events, "ready" when the page has rendered)
                _host?.Receive(raw);
                if (!raw.Contains("\"t\":\"ready\"", StringComparison.Ordinal))
                    return;

                lock (Sync) Buffer.Clear();
                _ready = true;
                _form?.SetHistory(Logger.GetHistory());
                // Photino sets its own (host exe) icon after WindowCreated; set ours again, like the main window.
                if (Os.IsWindows && _window != null)
                    AppWindow.Native.SetIcon(_window.WindowHandle, AppHost.IconFile);
                if (!_placed && _window != null)
                {
                    _placed = true;
                    var w = _window;
                    // Give the page a frame to paint before it becomes visible on screen.
                    _ = Task.Delay(60).ContinueWith(_ => Ui.Post(() =>
                    {
                        if (_window != w) return;
                        // The taskbar button was made while the window still had the host's (.NET) icon and
                        // keeps it; hiding and showing again rebuilds the button with ours. It is off-screen here.
                        if (Os.IsWindows)
                        {
                            AppWindow.Native.ShowWindow(w.WindowHandle, AppWindow.Native.SW_HIDE);
                            AppWindow.Native.SetIcon(w.WindowHandle, AppHost.IconFile);
                        }
                        PlaceOverMain(w);
                        if (Os.IsWindows)
                        {
                            AppWindow.Native.ShowWindow(w.WindowHandle, AppWindow.Native.SW_SHOW);
                            AppWindow.Native.SetForegroundWindow(w.WindowHandle);
                        }
                    }));
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"Log window message error: {ex.Message}");
            }
        }

        private static void Export(string text)
        {
            using var sfd = new SaveFileDialog
            {
                Filter = "Text|*.txt",
                DefaultExt = "txt",
                FileName = $"Log_{DateTime.Now:yyyyMMdd_HHmmss}.txt"
            };
            if (sfd.ShowDialog() != DialogResult.OK)
                return;
            try { File.WriteAllText(sfd.FileName, text); }
            catch (Exception ex) { Logger.LogError($"Log export failed: {ex.Message}"); }
        }
    }
}

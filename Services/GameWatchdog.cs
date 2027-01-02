using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.RegularExpressions;
using Nelian.Platform;
using Nelian.Services.LogService;
using Nelian.Services.UI.LanguageService;
using Nelian.Services.UpdateService;

namespace Nelian.Services
{
    /// <summary>
    /// Watches a running game for a crash that leaves its window on screen (Minecraft printed
    /// <c>#@!@# Game crashed!</c> but the JVM is still alive, or on Windows the window stopped responding for 15 s).
    /// Then the game window is hidden (Windows), the launcher comes to the front and, once it is really visible,
    /// a panel on the splash (Pages/CrashPanel) asks: wait for it to respond, show the window again, or force stop. The arrow on the crash report row shows the
    /// crash report (or the last lines the game printed) in the same panel.
    /// <para>"Wait" keeps watching: a window that responds again comes back on screen, one still stuck after 30 s
    /// is asked about again. "Show" puts the window back as it is; it is asked about again only when it responded in
    /// between and then hangs anew.</para>
    /// </summary>
    internal sealed class GameWatchdog : IDisposable
    {
        private const int HungSeconds = 15, CrashGraceMs = 4000, AskAgainMs = 30000, KeepLines = 400;

        private static readonly Regex VersionLine = new(@"Nelian v(\d+(?:\.\d+){1,3})", RegexOptions.Compiled);

        private readonly Process _p;
        private readonly string _game;
        private readonly string? _channel;   // changelog channel for the version fallback ("client", "client-1.21")
        private readonly Action _kill;
        private readonly CancellationTokenSource _cts = new();
        private readonly LinkedList<string> _lines = new();
        private readonly object _gate = new();

        private string? _version, _crashFile;
        private bool _crashed, _asking, _hidden, _splash;
        private IntPtr _hwnd;

        /// <summary>True once the user has been told about the crash (the exit-code message is then redundant).</summary>
        public bool Fired { get; private set; }

        /// <param name="game">"Nelian Client 1.21", "Minecraft 1.20.1", an instance name...</param>
        /// <param name="channel">Changelog channel of a Nelian client, used when the game never printed its version.</param>
        /// <param name="kill">Force stop (kills the process tree).</param>
        public GameWatchdog(Process p, string game, string? channel, Action kill)
        {
            _p = p;
            _game = game;
            _channel = channel;
            _kill = kill;
            if (OperatingSystem.IsWindows())
                _ = Task.Run(WatchWindowAsync);
        }

        /// <summary>Every line the game prints (stdout and stderr).</summary>
        public void OnLine(string line)
        {
            lock (_gate)
            {
                _lines.AddLast(line);
                if (_lines.Count > KeepLines)
                    _lines.RemoveFirst();
            }

            if (_version == null && _channel != null && VersionLine.Match(line) is { Success: true } m)
                _version = m.Groups[1].Value;

            if (_crashed || !line.Contains("Game crashed!", StringComparison.Ordinal))
                return;

            _crashed = true;
            // "#@!@# Game crashed! Crash report saved to: #@!@# C:\...\crash-reports\crash-....txt"
            int i = line.LastIndexOf("#@!@#", StringComparison.Ordinal);
            if (i >= 0 && line.IndexOf("#@!@#", StringComparison.Ordinal) != i)
            {
                string path = line[(i + 5)..].Trim();
                if (path.Length > 0)
                    _crashFile = path;
            }

            _ = Task.Run(async () =>
            {
                // a normal crash closes the game by itself; only one still alive after this is stuck on screen
                try { await Task.Delay(CrashGraceMs, _cts.Token); } catch { return; }
                if (!Exited())
                    await FireAsync(crashed: true);
            });
        }

        // ------------------------------------------------------------------ hang detection (Windows)

[System.Runtime.Versioning.SupportedOSPlatform("windows")]
        private async Task WatchWindowAsync()
        {
            int hung = 0, ok = 0;
            while (!_cts.IsCancellationRequested && !Exited())
            {
                try { await Task.Delay(1000, _cts.Token); } catch { return; }
                IntPtr h = GameWindow();
                if (h == IntPtr.Zero)
                    continue;

                if (IsHungAppWindow(h))
                {
                    ok = 0;
                    if (++hung == HungSeconds && !_crashed)
                        await FireAsync(crashed: false);
                }
                else
                {
                    hung = 0;
                    // waited and it came back: put it on screen again (a crashed one stays hidden)
                    if (_hidden && !_crashed && !_asking && ++ok >= 3)
                    {
                        Logger.LogInfo($"{_game} responds again; showing it.");
                        Restore();
                    }
                }
            }
        }

        /// <summary>The game's window. Found once (Process.MainWindowHandle enumerates every top-level window on the
        /// system); later calls only check it still exists, and search again when it is gone.</summary>
        private IntPtr GameWindow()
        {
            if (!OperatingSystem.IsWindows())
                return IntPtr.Zero;
            if (_hwnd != IntPtr.Zero && IsWindow(_hwnd))
                return _hwnd;
            _hwnd = IntPtr.Zero;
            try
            {
                _p.Refresh();
                _hwnd = _p.MainWindowHandle;
            }
            catch { }
            return _hwnd;
        }

        // ------------------------------------------------------------------ the question

        private async Task FireAsync(bool crashed)
        {
            lock (_gate)
            {
                if (_asking || _cts.IsCancellationRequested)
                    return;
                _asking = true;
            }

            Fired = true;
            Logger.LogWarning(crashed
                ? $"{_game} crashed but is still running; hiding it and asking what to do."
                : $"{_game} has not responded for {HungSeconds} s; hiding it and asking what to do.");

            HideGame();
            await BringLauncherAsync();
            // the sheet grows out of the splash logo like the update question; the splash stays until the game
            // responds again or exits, then the page the user was on is back
            ShowSplash(T("Crash.Hidden"));
            await Task.Delay(420);

            string version = await VersionAsync();
            string name = version.Length > 0 ? $"{_game} v{version}" : _game;
            var (logTitle, logText) = CrashLog();

            string title = LanguageManager.GetFormatted(crashed ? "Crash.Title" : "Crash.HungTitle", name);
            bool hidden = _hidden;   // only on Windows, and only when the game had a window
            string text = crashed ? T("Crash.CrashText") : LanguageManager.GetFormatted("Crash.HungText", HungSeconds);
            if (hidden) text += " " + T("Crash.HiddenText");
            string wait = LanguageManager.GetFormatted(crashed ? "Crash.WaitTextCrashed" : "Crash.WaitText", AskAgainMs / 1000);
            // the panel closes by itself when the game exits meanwhile (Dispose cancels _cts)
            var answer = await SplashScreen.AskAsync<Nelian.Pages.CrashPanel, Nelian.Pages.CrashAnswer?>(() => new("crashPanel"), p => p.Show(title, text, wait, hidden, logTitle, logText), none: null, _cts.Token);
            if (answer is { } a && !_cts.IsCancellationRequested)
                OnAnswer(a);
        }

        private void OnAnswer(Nelian.Pages.CrashAnswer answer)
        {
            Logger.LogInfo("Crash prompt: " + answer);
            if (answer == Nelian.Pages.CrashAnswer.Show)
            {
                Restore();
                lock (_gate) _asking = false;
                return;
            }
            if (answer == Nelian.Pages.CrashAnswer.Stop)
            {
                Dispose();
                try { _kill(); } catch (Exception ex) { Logger.LogError($"Force stop failed: {ex.Message}"); }
                return;
            }

            ShowSplash(T("Crash.Waiting"));
            // the question is closed: a window that responds again comes back at once (WatchWindowAsync)
            lock (_gate) _asking = false;
            _ = Task.Run(async () =>
            {
                try { await Task.Delay(AskAgainMs, _cts.Token); } catch { return; }
                // gone, already back on screen, or asked again in the meantime
                if (Exited() || !_hidden || _asking)
                    return;
                // still stuck: ask again
                if (_crashed || (OperatingSystem.IsWindows() && GameWindow() is var h && h != IntPtr.Zero && IsHungAppWindow(h)))
                    await FireAsync(_crashed);
            });
        }

        // ------------------------------------------------------------------ windows

        private void HideGame()
        {
            if (!OperatingSystem.IsWindows())
                return;
            try
            {
                IntPtr h = GameWindow();
                if (h == IntPtr.Zero)
                    return;

                // async: a hung window would block a normal ShowWindow / SetWindowPos. A crashed game that still pumps
                // messages hides at once; a hung one only when it responds again. Until then Windows draws its own
                // "... (Not Responding)" stand-in, which belongs to dwm.exe and can't be hidden from another process
                // (ERROR_ACCESS_DENIED), so the launcher is brought above it instead.
                SetWindowPos(h, HWND_BOTTOM, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_NOACTIVATE | SWP_ASYNCWINDOWPOS);
                ShowWindowAsync(h, SW_HIDE);

                _hidden = true;
            }
            catch (Exception ex)
            {
                Logger.LogError($"Hiding the game failed: {ex.Message}");
            }
        }

        private void ShowSplash(string status)
        {
            _splash = true;
            AppHost.SetSplash(show: true, status: status, percent: 0);
        }

        private void HideSplash()
        {
            if (!_splash)
                return;
            _splash = false;
            AppHost.SetSplash(show: false, status: "");
        }

        /// <summary>Puts the game's window back on screen, above the launcher.</summary>
        private void Restore()
        {
            _hidden = false;
            if (!OperatingSystem.IsWindows())
            {
                HideSplash();
                return;
            }
            try
            {
                if (_hwnd != IntPtr.Zero)
                {
                    // async and in this order: a hung window runs them, after the hiding, once it responds again
                    ShowWindowAsync(_hwnd, SW_SHOW);
                    SetWindowPos(_hwnd, IntPtr.Zero /* HWND_TOP */, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_ASYNCWINDOWPOS);
                    SetForegroundWindow(_hwnd);
                }
                HideSplash();
            }
            catch { }
        }

        /// <summary>Shows the launcher above everything (a fullscreen game included) and waits until it is really
        /// on screen, so the sheet's opening is seen.</summary>
        private static async Task BringLauncherAsync()
        {
            var w = AppHost.Window;
            if (w == null)
                return;
            try
            {
                w.Show();
                w.Activate();
            }
            catch { }

            if (!OperatingSystem.IsWindows() || AppHost.NativeWindow is not { } nw)
            {
                await Task.Delay(300);
                return;
            }

            IntPtr me = Ui.Send(() => nw.WindowHandle);
            for (int i = 0; i < 20; i++)
            {
                Ui.Send(() =>
                {
                    if (!OperatingSystem.IsWindows())
                        return;
                    if (IsIconic(me))
                        ShowWindow(me, SW_RESTORE);
                    // topmost for a moment puts it above a fullscreen game without leaving it always-on-top.
                    // No synthetic key presses to get around the foreground lock: if Windows keeps the focus
                    // elsewhere the launcher is still on top, and its taskbar button flashes.
                    SetWindowPos(me, HWND_TOPMOST, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_SHOWWINDOW);
                    SetWindowPos(me, HWND_NOTOPMOST, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_SHOWWINDOW);
                    SetForegroundWindow(me);
                });
                bool visible = Ui.Send(() => OperatingSystem.IsWindows() && IsWindowVisible(me) && !IsIconic(me));
                if (visible && GetForegroundWindow() == me)
                    break;
                if (visible && i >= 4)
                {
                    var fi = new FLASHWINFO { cbSize = (uint)Marshal.SizeOf<FLASHWINFO>(), hwnd = me, dwFlags = FLASHW_ALL | FLASHW_TIMERNOFG };
                    FlashWindowEx(ref fi);
                    break;
                }
                await Task.Delay(100);
            }
            // let the window paint before the sheet starts growing
            await Task.Delay(250);
        }

        // ------------------------------------------------------------------ texts

        private async Task<string> VersionAsync()
        {
            if (_version != null || _channel == null)
                return _version ?? "";
            try
            {
                var t = UpdateManager.GetChangelogEntriesAsync(LanguageManager.CurrentLanguage, _channel, 1);
                if (await Task.WhenAny(t, Task.Delay(2500)) == t && t.Result.entries.Count > 0)
                    return t.Result.entries[0].version?.Trim().TrimStart('v') ?? "";
            }
            catch { }
            return "";
        }

        // ------------------------------------------------------------------ hiding sensitive text

        private const string Hidden = "[hidden]";

        /// <summary>key=value / key: value pairs whose value is a secret.</summary>
        private static readonly Regex SecretPair = new(
            @"(?i)\b(access[-_]?token|refresh[-_]?token|auth[-_]?token|token|session[-_ ]?id|password|passwd|secret|api[-_]?key|authorization|xuid|client[-_]?id|launch[-_]?ticket)(\s*[:=]\s*)(""[^""]*""|'[^']*'|[^\s,;&\]\)]+)",
            RegexOptions.Compiled);

        /// <summary>Command-line style "--accessToken value".</summary>
        private static readonly Regex CliSecret = new(@"(?i)(--(?:accessToken|session|clientId|xuid|uuid|launchTicket))(\s+)(\S+)", RegexOptions.Compiled);

        private static readonly Regex Bearer = new(@"(?i)\b(bearer)(\s+)([\w.~+/=-]+)", RegexOptions.Compiled);

        /// <summary>JWTs (Minecraft / Xbox tokens) and other long opaque tokens.</summary>
        private static readonly Regex Jwt = new(@"\beyJ[\w-]{8,}\.[\w-]{8,}\.[\w-]{8,}", RegexOptions.Compiled);
        private static readonly Regex LongToken = new(@"\b(?=[A-Za-z0-9+/_-]*\d)(?=[A-Za-z0-9+/_-]*[A-Za-z])[A-Za-z0-9+/_-]{48,}={0,2}", RegexOptions.Compiled);

        /// <summary>The account name in home folder paths (C:\Users\name, /Users/name, /home/name).</summary>
        private static readonly Regex HomePath = new(@"(?i)(\b[A-Z]:[\\/]+(?:Users|Documents and Settings)[\\/]+|/Users/|/home/)([^\\/\s:""']+)", RegexOptions.Compiled);

        private static readonly Regex Email = new(@"\b[\w.+-]+@[\w-]+(?:\.[\w-]+)+\b", RegexOptions.Compiled);

        /// <summary>IPv4 addresses except loopback / 0.0.0.0 (the player's own address or a private server's).</summary>
        private static readonly Regex Ipv4 = new(@"\b(?!127\.|0\.0\.0\.0\b)(?:25[0-5]|2[0-4]\d|1?\d?\d)(?:\.(?:25[0-5]|2[0-4]\d|1?\d?\d)){3}\b", RegexOptions.Compiled);

        /// <summary>
        /// The log is shown on screen and can be copied, so anything that identifies or signs in the user is masked first:
        /// tokens (JWTs, long opaque strings, token/session/password=... pairs), the account name in folder paths,
        /// e-mail addresses and IP addresses. Lines the launcher already drops (Session ID, token...) never get here.
        /// </summary>
        internal static string Redact(string text)
        {
            if (string.IsNullOrEmpty(text))
                return text;
            string user = Environment.UserName;
            // order matters: the token itself before its "Authorization:" label, e-mails before the user name
            text = Jwt.Replace(text, Hidden);
            text = Bearer.Replace(text, m => m.Groups[1].Value + m.Groups[2].Value + Hidden);
            text = SecretPair.Replace(text, m => m.Groups[1].Value + m.Groups[2].Value + Hidden);
            text = CliSecret.Replace(text, m => m.Groups[1].Value + m.Groups[2].Value + Hidden);
            text = LongToken.Replace(text, Hidden);
            text = Email.Replace(text, Hidden);
            text = HomePath.Replace(text, m => m.Groups[1].Value + "<user>");
            if (user.Length >= 3)
                text = Regex.Replace(text, @"(?<![\w])" + Regex.Escape(user) + @"(?![\w])", "<user>", RegexOptions.IgnoreCase);
            text = Ipv4.Replace(text, "x.x.x.x");
            return text;
        }

        /// <summary>The crash report (when Minecraft saved one), otherwise the last lines the game printed.</summary>
        private (string Title, string Text) CrashLog()
        {
            try
            {
                if (_crashFile != null && File.Exists(_crashFile))
                {
                    using var fs = new FileStream(_crashFile, FileMode.Open, FileAccess.Read, FileShare.ReadWrite);
                    using var sr = new StreamReader(fs);
                    var buf = new char[200_000];
                    int n = sr.ReadBlock(buf, 0, buf.Length);
                    return (Path.GetFileName(_crashFile), Redact(new string(buf, 0, n)));
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"Reading the crash report failed: {ex.Message}");
            }

            lock (_gate)
                return (T("Crash.GameLog"), _lines.Count > 0 ? Redact(string.Join("\n", _lines)) : T("Crash.NoLog"));
        }

        private bool Exited()
        {
            try { return _p.HasExited; }
            catch { return true; }
        }

        private static string T(string key) => LanguageManager.Get(key);

        public void Dispose()
        {
            if (_cts.IsCancellationRequested)
                return;
            _cts.Cancel();
            HideSplash();
        }

        // ------------------------------------------------------------------ native

        private const int SW_HIDE = 0, SW_SHOW = 5, SW_RESTORE = 9;
        private const uint SWP_NOSIZE = 0x1, SWP_NOMOVE = 0x2, SWP_NOACTIVATE = 0x10, SWP_SHOWWINDOW = 0x40, SWP_ASYNCWINDOWPOS = 0x4000;
        private const uint FLASHW_ALL = 0x3, FLASHW_TIMERNOFG = 0xC;

        [StructLayout(LayoutKind.Sequential)]
        private struct FLASHWINFO { public uint cbSize; public IntPtr hwnd; public uint dwFlags; public uint uCount; public uint dwTimeout; }
        private static readonly IntPtr HWND_TOPMOST = new(-1), HWND_NOTOPMOST = new(-2), HWND_BOTTOM = new(1);

        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool IsHungAppWindow(IntPtr hWnd);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool ShowWindowAsync(IntPtr hWnd, int nCmdShow);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool ShowWindow(IntPtr hWnd, int nCmdShow);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool SetWindowPos(IntPtr hWnd, IntPtr after, int x, int y, int cx, int cy, uint flags);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool SetForegroundWindow(IntPtr hWnd);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern IntPtr GetForegroundWindow();
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool IsIconic(IntPtr hWnd);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool IsWindowVisible(IntPtr hWnd);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool IsWindow(IntPtr hWnd);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool FlashWindowEx(ref FLASHWINFO info);
    }
}

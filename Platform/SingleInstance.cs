using System.Diagnostics;
using System.Net.Http;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.Json;
using Nelian.Services.LogService;

namespace Nelian.Platform
{
    /// <summary>
    /// One launcher per user session. A second copy does not start the app: it opens the splash, the sheet grows
    /// out of the logo and says Nelian is already open ("Switch to Nelian" brings the running window to the front
    /// through its client bridge, then this copy closes).
    /// <para><c>--restart</c> (<see cref="Os.Restart"/>) waits for the old process to let go first.
    /// <c>NELIAN_WEBVIEW_DATA</c> (a deliberate dev copy next to the installed launcher) skips the check.</para>
    /// </summary>
    internal static class SingleInstance
    {
        private const string Name = "Nelian.Launcher.SingleInstance";
        private static Mutex? _mutex;

        /// <summary>True when this process is the only launcher (or the check could not run).</summary>
        public static bool Acquire()
        {
            // test: show the second-instance notice without another launcher (like NELIAN_UPDATE_PROMPT)
            if (Environment.GetEnvironmentVariable("NELIAN_SECOND_INSTANCE") == "1")
                return false;
            if (Environment.GetEnvironmentVariable("NELIAN_WEBVIEW_DATA") is { Length: > 0 })
                return true;

            bool restarting = Environment.GetCommandLineArgs().Contains("--restart", StringComparer.OrdinalIgnoreCase);
            try
            {
                var m = new Mutex(false, Name);
                bool owned;
                try { owned = m.WaitOne(restarting ? TimeSpan.FromSeconds(15) : TimeSpan.Zero); }
                catch (AbandonedMutexException) { owned = true; } // the previous launcher crashed

                if (owned)
                {
                    _mutex = m;
                    return true;
                }
                m.Dispose();
                return false;
            }
            catch (Exception ex)
            {
                // never keep the launcher from starting because of this check
                Logger.LogError($"Single instance check failed: {ex.Message}");
                return true;
            }
        }

        /// <summary>Asks the running launcher to show and focus its window.</summary>
        public static async Task<bool> ShowRunningAsync()
        {
            if (OperatingSystem.IsWindows())
            {
                // we own the foreground right now (the user just started us); hand it to the other launcher
                try { AllowSetForegroundWindow(-1); } catch { }
            }

            if (await PostAsync("/bridge/window/show", new { }).ConfigureAwait(false))
                return true;

            // older launchers have no /bridge/window/show: bring their window up directly
            if (OperatingSystem.IsWindows())
            {
                try
                {
                    using var self = Process.GetCurrentProcess();
                    foreach (var p in Process.GetProcessesByName(self.ProcessName))
                    {
                        using (p)
                        {
                            if (p.Id == self.Id || p.MainWindowHandle == IntPtr.Zero)
                                continue;
                            if (IsIconic(p.MainWindowHandle))
                                ShowWindow(p.MainWindowHandle, 9); // SW_RESTORE
                            SetForegroundWindow(p.MainWindowHandle);
                            return true;
                        }
                    }
                }
                catch { }
            }
            return false;
        }

        /// <summary>Hands a double-clicked .mrpack to the running launcher, which comes to the front and asks about it.
        /// False when it did not take it (an older launcher).</summary>
        public static async Task<bool> SendPackAsync(string path)
        {
            if (OperatingSystem.IsWindows())
            {
                try { AllowSetForegroundWindow(-1); } catch { }
            }
            return await PostAsync("/bridge/pack/open", new { path }).ConfigureAwait(false);
        }

        /// <summary>A call to the running launcher's client bridge; false when it did not answer with success.</summary>
        private static async Task<bool> PostAsync(string path, object body)
        {
            try
            {
                string file = Path.Combine(Os.NelianData, "bridge.json");
                using var doc = JsonDocument.Parse(await File.ReadAllTextAsync(file).ConfigureAwait(false));
                int port = doc.RootElement.GetProperty("port").GetInt32();
                string token = doc.RootElement.GetProperty("token").GetString() ?? "";
                string host = doc.RootElement.TryGetProperty("host", out var h) && h.GetString() is { Length: > 0 } hs ? hs : "localhost";

                using var http = new HttpClient { Timeout = TimeSpan.FromSeconds(3) };
                using var req = new HttpRequestMessage(HttpMethod.Post, $"http://{host}:{port}{path}")
                {
                    Content = new StringContent(JsonSerializer.Serialize(body), Encoding.UTF8, "application/json")
                };
                req.Headers.Add("X-Nelian-Bridge", token);
                using var res = await http.SendAsync(req).ConfigureAwait(false);
                return res.IsSuccessStatusCode;
            }
            catch (Exception ex)
            {
                Logger.LogInfo($"Running launcher did not answer: {ex.Message}");
            }
            return false;
        }

        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool AllowSetForegroundWindow(int processId);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool SetForegroundWindow(IntPtr hWnd);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool ShowWindow(IntPtr hWnd, int nCmdShow);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool IsIconic(IntPtr hWnd);
    }
}

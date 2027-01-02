using System.Diagnostics;
using System.Net;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using CmlLib.Core.Auth;
using CmlLib.Core.Auth.Microsoft;
using CmlLib.Core.Auth.Microsoft.Sessions;
using Nelian.Services.LogService;

namespace Nelian.Platform
{
    /// <summary>
    /// Lets the game client manage Microsoft accounts through the launcher, so cml_accounts.json has a
    /// single writer (CmlLib in the launcher keeps the accounts in memory and rewrites the whole file;
    /// edits made by another process would be lost or undone on its next save).
    ///
    /// The launcher writes "<c>NelianData/bridge.json</c>" ({port, token, host}) when its local server starts;
    /// that folder is not served over HTTP. Every call is a POST with the token in <c>X-Nelian-Bridge</c>;
    /// a browser page cannot make it (the custom header forces a CORS preflight that is never answered,
    /// and it does not know the token).
    ///
    /// <list type="bullet">
    /// <item><c>/bridge/microsoft/start</c> → <c>{id, mode:"window"}</c> (Windows login window) or
    ///       <c>{id, mode:"code", code, link, open}</c> (device code shown by the client).</item>
    /// <item><c>/bridge/microsoft/status {id}</c> → <c>{state:"pending"|"done"|"cancelled"|"error", name, uuid, error}</c></item>
    /// <item><c>/bridge/microsoft/cancel {id}</c></item>
    /// <item><c>/bridge/session {uuid}</c> → <c>{ok, name, uuid, token}</c>: silent CmlLib authentication
    ///       (refreshes and stores tokens when needed).</item>
    /// <item><c>/bridge/remove {uuid}</c> → <c>{ok}</c>: CmlLib sign-out.</item>
    /// </list>
    /// </summary>
    internal static class ClientBridge
    {
        private static string _token = "";
        private static readonly object Gate = new();
        private static Pending? _pending;

        /// <summary>Set by MainThread before the window starts.</summary>
        public static JELoginHandler? Login { get; set; }

        /// <summary>Raised on the UI thread when a second launcher was started with a .mrpack (SingleInstance.SendPackAsync).</summary>
        public static event Action<string>? PackOpened;

        /// <summary>Raised on the UI thread after the client added or removed an account.</summary>
        public static event Action? AccountsChanged;

        private sealed class Pending
        {
            public string Id = "";
            public Task<MSession> Task = null!;
            public CancellationTokenSource Cts = new();
            public bool Cancelled;
        }

        private static string FilePath => Path.Combine(Os.NelianData, "bridge.json");

        public static void Publish(string origin)
        {
            try
            {
                _token = Convert.ToHexString(RandomNumberGenerator.GetBytes(24));
                int port = new Uri(origin).Port;
                Directory.CreateDirectory(Os.NelianData);
                WritePrivate(FilePath, JsonSerializer.Serialize(new { port, token = _token, host = LocalServer.BridgeHost }));
                // the accounts file holds refresh tokens; CmlLib creates it with the default (world-readable) mode
                Os.RestrictToUser(Path.Combine(CmlLib.Core.MinecraftPath.GetOSDefaultPath(), "cml_accounts.json"));
            }
            catch (Exception ex)
            {
                Logger.LogError($"Client bridge: {ex.Message}");
            }
        }

        /// <summary>Writes a file only the current user can read: the token gives access to Minecraft sessions.
        /// (Windows: the per-user AppData ACL already does this.)</summary>
        private static void WritePrivate(string path, string text)
        {
            if (OperatingSystem.IsWindows())
            {
                File.WriteAllText(path, text);
                return;
            }
            try { File.Delete(path); } catch { } // UnixCreateMode only applies to a new file
            var options = new FileStreamOptions
            {
                Mode = FileMode.CreateNew,
                Access = FileAccess.Write,
                UnixCreateMode = UnixFileMode.UserRead | UnixFileMode.UserWrite,
            };
            using var w = new StreamWriter(path, Encoding.UTF8, options);
            w.Write(text);
        }

        public static void Unpublish()
        {
            // a second launcher (SingleInstance) never published, so it must not delete the running one's file
            if (string.IsNullOrEmpty(_token))
                return;
            try { File.Delete(FilePath); } catch { }
        }

        public static bool Matches(HttpListenerRequest req) =>
            req.HttpMethod == "POST" && req.Url?.AbsolutePath.StartsWith("/bridge/", StringComparison.Ordinal) == true;

        public static void Handle(HttpListenerContext ctx)
        {
            var req = ctx.Request;
            var res = ctx.Response;
            string? token = req.Headers["X-Nelian-Bridge"];
            if (string.IsNullOrEmpty(_token) || token == null ||
                !CryptographicOperations.FixedTimeEquals(Encoding.UTF8.GetBytes(token), Encoding.UTF8.GetBytes(_token)))
            {
                res.StatusCode = 403;
                return;
            }
            // a second launcher being started asks this one to come to the front (SingleInstance)
            if (req.Url!.AbsolutePath == "/bridge/window/show")
            {
                ShowWindow();
                Reply(res, 200, new { ok = true });
                return;
            }

            if (req.Url!.AbsolutePath == "/bridge/pack/open")
            {
                OpenPack(req, res);
                return;
            }

            var handler = Login;
            if (handler == null)
            {
                Reply(res, 503, new { ok = false, error = "Launcher is not ready." });
                return;
            }

            JsonElement body = default;
            try
            {
                using var reader = new StreamReader(req.InputStream, Encoding.UTF8);
                string text = reader.ReadToEnd();
                if (!string.IsNullOrWhiteSpace(text))
                    body = JsonDocument.Parse(text).RootElement.Clone();
            }
            catch (JsonException) { }

            try
            {
                switch (req.Url!.AbsolutePath)
                {
                    case "/bridge/microsoft/start": Start(res, handler); break;
                    case "/bridge/microsoft/status": Status(res, Str(body, "id")); break;
                    case "/bridge/microsoft/cancel": Cancel(res, Str(body, "id")); break;
                    case "/bridge/session": Session(res, handler, Str(body, "uuid")); break;
                    case "/bridge/remove": Remove(res, handler, Str(body, "uuid")); break;
                    case "/bridge/launch/verify": VerifyLaunch(res, body); break;
                    case "/bridge/game/status": GameStatus(res, body); break;
                    default: res.StatusCode = 404; break;
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"Client bridge {req.Url?.AbsolutePath}: {ex.Message}");
                Reply(res, 500, new { ok = false, error = "The launcher couldn't do that." });
            }
        }

        /// <summary>Only passes the path on: nothing is installed before the user says yes (ModrinthMainBackend.OpenPackAsync).</summary>
        private static void OpenPack(HttpListenerRequest req, HttpListenerResponse res)
        {
            string? path = null;
            try
            {
                using var reader = new StreamReader(req.InputStream, Encoding.UTF8);
                using var doc = JsonDocument.Parse(reader.ReadToEnd());
                path = PackFiles.Check(Str(doc.RootElement, "path"));
            }
            catch (JsonException) { }

            if (path == null)
            {
                Reply(res, 400, new { ok = false, error = "Not a .mrpack file." });
                return;
            }
            ShowWindow();
            Ui.Post(() => PackOpened?.Invoke(path));
            Reply(res, 200, new { ok = true });
        }

        private static void ShowWindow()
        {
            var w = AppHost.Window;
            if (w == null)
                return;
            w.Show();
            w.Activate(); // also restores a minimized window
        }

        // ------------------------------------------------------------------ add account

        private static void Start(HttpListenerResponse res, JELoginHandler handler)
        {
            lock (Gate)
            {
                if (_pending != null && !_pending.Task.IsCompleted && !_pending.Cancelled)
                {
                    Reply(res, 409, new { ok = false, error = "A sign-in is already open in the launcher." });
                    return;
                }
            }

            var pending = new Pending { Id = Guid.NewGuid().ToString("N") };
            object reply;
            if (Os.IsWindows)
            {
                pending.Task = Ui.Send(() => MicrosoftLogin.AuthenticateForClient(handler));
                reply = new { ok = true, id = pending.Id, mode = "window" };
            }
            else
            {
                var code = MicrosoftDeviceCode.RequestAsync().GetAwaiter().GetResult();
                var cts = pending.Cts;
                pending.Task = Task.Run(async () =>
                {
                    var response = await MicrosoftDeviceCode.WaitAsync(code, cts.Token);
                    return await Ui.Send(() => MicrosoftLogin.FromMicrosoftTokenAsync(handler, response));
                });
                reply = new { ok = true, id = pending.Id, mode = "code", code = code.UserCode, link = code.Link, open = code.PrefilledLink };
            }

            pending.Task.ContinueWith(t =>
            {
                if (t.Status == TaskStatus.RanToCompletion)
                    Ui.Post(() => AccountsChanged?.Invoke());
                else if (t.Exception != null && t.Exception.InnerException is not OperationCanceledException)
                    Logger.LogError($"Client sign-in failed: {t.Exception.InnerException?.Message}");
            }, TaskScheduler.Default);

            lock (Gate) _pending = pending;
            Reply(res, 200, reply);
        }

        private static void Status(HttpListenerResponse res, string? id)
        {
            Pending? p;
            lock (Gate) p = _pending;
            if (p == null || p.Id != id)
            {
                Reply(res, 200, new { state = "error", error = "No sign-in in progress." });
                return;
            }
            if (p.Cancelled)
            {
                Reply(res, 200, new { state = "cancelled" });
                return;
            }
            var t = p.Task;
            if (!t.IsCompleted)
            {
                Reply(res, 200, new { state = "pending" });
                return;
            }
            if (t.Status == TaskStatus.RanToCompletion)
            {
                Reply(res, 200, new { state = "done", name = t.Result.Username, uuid = t.Result.UUID });
                return;
            }
            Exception? inner = t.Exception?.InnerException;
            if (t.IsCanceled || inner is OperationCanceledException)
                Reply(res, 200, new { state = "cancelled" });
            else if (inner is TimeoutException)
                Reply(res, 200, new { state = "error", error = inner.Message });
            else
                Reply(res, 200, new { state = "error", error = "Sign-in failed." });
        }

        private static void Cancel(HttpListenerResponse res, string? id)
        {
            lock (Gate)
            {
                if (_pending != null && _pending.Id == id)
                {
                    _pending.Cancelled = true;
                    _pending.Cts.Cancel(); // device code: stops polling; a Windows login window stays open
                }
            }
            Reply(res, 200, new { ok = true });
        }

        // ------------------------------------------------------------------ switch / remove

        private static JEGameAccount? Find(JELoginHandler handler, string? uuid)
        {
            if (string.IsNullOrEmpty(uuid))
                return null;
            string want = uuid.Replace("-", "");
            return Ui.Send(() => handler.AccountManager.GetAccounts().OfType<JEGameAccount>()
                .FirstOrDefault(a => string.Equals(a.Identifier?.Replace("-", ""), want, StringComparison.OrdinalIgnoreCase)
                    || string.Equals(a.Profile?.UUID?.Replace("-", ""), want, StringComparison.OrdinalIgnoreCase)));
        }

        private static void Session(HttpListenerResponse res, JELoginHandler handler, string? uuid)
        {
            var account = Find(handler, uuid);
            if (account == null)
            {
                Reply(res, 200, new { ok = false, error = "That account is no longer in the launcher." });
                return;
            }
            try
            {
                MSession s = Ui.Send(() => handler.Authenticate(account)).GetAwaiter().GetResult();
                Reply(res, 200, new { ok = true, name = s.Username, uuid = s.UUID, token = s.AccessToken });
            }
            catch (Exception ex)
            {
                Logger.LogError($"Client account switch failed: {ex.Message}");
                Reply(res, 200, new { ok = false, error = "This account has to be signed in again." });
            }
        }

        private static void Remove(HttpListenerResponse res, JELoginHandler handler, string? uuid)
        {
            var account = Find(handler, uuid);
            if (account == null)
            {
                Reply(res, 200, new { ok = true });
                return;
            }
            Ui.Send(() => handler.Signout(account)).GetAwaiter().GetResult();
            Ui.Post(() => AccountsChanged?.Invoke());
            Reply(res, 200, new { ok = true });
        }

        // ------------------------------------------------------------------ launch check

        /// <summary>
        /// Nelian Client refuses to start unless the launcher that started it confirms the launch
        /// (replaces the old KFAX.dat temp file). The launcher hands the game a one-time ticket in the
        /// <c>NELIAN_LAUNCH_TICKET</c> environment variable; the client sends it back here with its
        /// username, its process id and a random challenge. The ticket must be unused, recent, issued
        /// for that username and for exactly that process; the reply proves knowledge of the ticket
        /// (HMAC-SHA256(ticket, challenge)) so a stand-in server answering "ok" is not enough.
        /// </summary>
        private sealed class LaunchTicket
        {
            public string User = "";
            public Process Process = null!;
            public DateTime Issued;
            public bool Used;
        }

        private static readonly Dictionary<string, LaunchTicket> Tickets = new();
        private const string TicketVariable = "NELIAN_LAUNCH_TICKET";

        /// <summary>Call after building the Nelian Client process and before starting it.</summary>
        public static void AttachLaunchTicket(Process process, string username)
        {
            string ticket = Convert.ToHexString(RandomNumberGenerator.GetBytes(32));
            lock (Gate)
            {
                // a used ticket stays while its game runs (game status reports are checked against it)
                foreach (var old in Tickets.Where(t => DateTime.UtcNow - t.Value.Issued > TimeSpan.FromMinutes(10) && !(t.Value.Used && Alive(t.Value.Process))).Select(t => t.Key).ToList())
                    Tickets.Remove(old);
                Tickets[ticket] = new LaunchTicket { User = username, Process = process, Issued = DateTime.UtcNow };
            }
            process.StartInfo.Environment[TicketVariable] = ticket;
        }

        private static void VerifyLaunch(HttpListenerResponse res, JsonElement body)
        {
            string? ticket = Str(body, "ticket");
            string? user = Str(body, "username");
            string? pid = Str(body, "pid");
            string? challenge = Str(body, "challenge");
            string? reason = null;

            lock (Gate)
            {
                if (string.IsNullOrEmpty(ticket) || string.IsNullOrEmpty(challenge) || !Tickets.TryGetValue(ticket, out var t))
                    reason = "unknown ticket";
                else if (t.Used)
                    reason = "ticket already used";
                else if (DateTime.UtcNow - t.Issued > TimeSpan.FromMinutes(5))
                    reason = "ticket expired";
                else if (!string.Equals(t.User, user, StringComparison.Ordinal))
                    reason = "username mismatch";
                else if (!SameProcess(t.Process, pid))
                    reason = "process mismatch";
                else
                    t.Used = true;
            }

            if (reason != null)
            {
                Logger.LogError($"Client launch check refused: {reason}");
                Reply(res, 200, new { ok = false });
                return;
            }

            using var hmac = new HMACSHA256(Encoding.UTF8.GetBytes(ticket!));
            string proof = Convert.ToHexString(hmac.ComputeHash(Encoding.UTF8.GetBytes(challenge!))).ToLowerInvariant();
            Reply(res, 200, new { ok = true, proof });
        }

        /// <summary>
        /// <c>/bridge/game/status {pid, state:"menu"|"singleplayer"|"server", server}</c>: where the running
        /// client is, for Discord RPC. Only from a client this launcher started (a verified ticket's process).
        /// </summary>
        private static void GameStatus(HttpListenerResponse res, JsonElement body)
        {
            string? pid = Str(body, "pid");
            string state = Str(body, "state") ?? "";
            string? server = Str(body, "server");
            bool known;
            lock (Gate)
                known = Tickets.Values.Any(t => t.Used && SameProcess(t.Process, pid));
            if (!known)
            {
                Reply(res, 200, new { ok = false });
                return;
            }
            Nelian.Services.DiscordPresence.GameStatus(state, server);
            Reply(res, 200, new { ok = true });
        }

        private static bool Alive(Process process)
        {
            try { return !process.HasExited; }
            catch (InvalidOperationException) { return false; }
        }

        private static bool SameProcess(Process process, string? pid)
        {
            if (!int.TryParse(pid, out int id))
                return false;
            try
            {
                return !process.HasExited && process.Id == id;
            }
            catch (InvalidOperationException)
            {
                return false; // not started by the launcher
            }
        }

        // ------------------------------------------------------------------ helpers

        private static string? Str(JsonElement e, string name) =>
            e.ValueKind == JsonValueKind.Object && e.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() : null;

        private static void Reply(HttpListenerResponse res, int status, object body)
        {
            byte[] data = Encoding.UTF8.GetBytes(JsonSerializer.Serialize(body));
            res.StatusCode = status;
            res.ContentType = "application/json";
            res.ContentLength64 = data.Length;
            res.OutputStream.Write(data, 0, data.Length);
        }
    }
}

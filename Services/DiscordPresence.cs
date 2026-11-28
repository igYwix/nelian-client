using CmlLib.Core.Auth;
using DiscordRPC;
using Nelian.Helper;
using Nelian.Services.LogService;
using Nelian.Services.UpdateService;
using System.Text;

namespace Nelian.Services
{
    /// <summary>
    /// Discord Rich Presence for the launcher. Keeps one state (launcher / preparing / playing) and
    /// re-sends it whenever the account or the setting changes. The elapsed timer counts from launcher
    /// start and never resets.
    /// </summary>
    internal static class DiscordPresence
    {
        private const string AppId = "1511077488170893534";
        private const string Website = "https://nelianclient.com";

        private enum Mode { Launcher, Preparing, Playing }

        private static readonly object Gate = new();
        private static readonly DateTime LauncherStart = DateTime.UtcNow;

        private static DiscordRpcClient? _client;
        private static MSession? _session;
        private static Mode _mode = Mode.Launcher;
        private static string _game = "";
        private static string _detail = "";
        private static bool _failLogged;
        private static string _lastLogged = "";

        public static void SetAccount(MSession? session)
        {
            lock (Gate) _session = session;
            Push();
        }

        /// <summary>Back in the launcher (start-up, game closed, launch failed).</summary>
        public static void Launcher()
        {
            lock (Gate)
            {
                _mode = Mode.Launcher;
                _game = "";
                _detail = "";
            }
            Push();
        }

        /// <summary>Downloading / checking files before the game starts.</summary>
        public static void Preparing(string game)
        {
            lock (Gate)
            {
                _mode = Mode.Preparing;
                _game = game;
                _detail = "";
            }
            Push();
        }

        /// <param name="game">e.g. "Nelian Client 1.8.9", "Minecraft 1.20.1", a modpack name.</param>
        /// <param name="detail">Second line; null shows the server (if any) or "In game".</param>
        public static void Playing(string game, string? detail = null)
        {
            lock (Gate)
            {
                _mode = Mode.Playing;
                _game = game;
                _detail = detail ?? ServerLine();
            }
            Push();
        }

        /// <summary>Re-applies the setting (turned on/off in the launcher settings).</summary>
        public static void Refresh() => Push();

        public static void Shutdown()
        {
            lock (Gate)
            {
                try { _client?.Dispose(); } catch { }
                _client = null;
            }
        }

        public static string NelianGame() => "Nelian Client " + SettingsHelper.GetNelianVersion();

        private static string ServerLine()
        {
            string raw = SettingsHelper.GetLaunchServer()?.Trim() ?? "";
            string host = raw.Split(':', 2)[0].Trim();
            return host.Length > 0 ? "Playing on " + host.ToLowerInvariant() : "In game";
        }

        private static void Push()
        {
            if (!SettingsHelper.IsDiscordRpcEnabled())
            {
                Shutdown();
                return;
            }

            lock (Gate)
            {
                try
                {
                    if (_client == null || _client.IsDisposed)
                    {
                        _client = new DiscordRpcClient(AppId) { SkipIdenticalPresence = true };
                        // otherwise a blocked/missing Discord pipe fails silently
                        _client.OnConnectionFailed += (_, e) =>
                        {
                            if (!_failLogged)
                                Logger.LogError($"Discord RPC: could not connect to Discord (pipe {e.FailedPipe}). Is Discord running, and not blocked by another program?");
                            _failLogged = true;
                        };
                        _client.OnReady += (_, _) => _failLogged = false;
                        _client.Initialize();
                    }

                    RichPresence p = Build();
                    string line = p.Details + " | " + p.State;
                    if (line != _lastLogged)
                    {
                        _lastLogged = line;
                        Logger.LogInfo("Discord RPC: " + line);
                    }
                    _client.SetPresence(p);
                }
                catch (Exception ex)
                {
                    Logger.LogError($"Discord RPC error: {ex.Message}");
                }
            }
        }

        private static RichPresence Build()
        {
            string version = NelianNetworks.LauncherVersion();
            string? name = _session?.Username;

            string details, state;
            StatusDisplayType display = StatusDisplayType.Name;
            switch (_mode)
            {
                case Mode.Playing:
                    details = _game;
                    state = _detail;
                    // member list then reads "Playing Nelian Client 1.8.9" instead of just the app name
                    display = StatusDisplayType.Details;
                    break;
                case Mode.Preparing:
                    details = _game;
                    state = "Getting ready to play";
                    break;
                default:
                    details = "Browsing the launcher";
                    state = "Nelian Launcher v" + version;
                    break;
            }

            var assets = new Assets
            {
                LargeImageKey = "nelian",
                LargeImageText = "Nelian Client",
                LargeImageUrl = Website
            };

            if (!string.IsNullOrWhiteSpace(name))
            {
                // the player's own head next to the Nelian logo
                assets.SmallImageKey = "https://mc-heads.net/avatar/" + Uri.EscapeDataString(name) + "/128";
                assets.SmallImageText = Fit(Role(name) + name);
            }
            else
            {
                assets.SmallImageKey = "nelianico";
                assets.SmallImageText = "Nelian Launcher v" + version;
            }

            return new RichPresence
            {
                Type = ActivityType.Playing,
                StatusDisplay = display,
                Details = Fit(details),
                State = Fit(state),
                Assets = assets,
                Timestamps = new Timestamps(LauncherStart), // one timer since the launcher opened, never reset
                Buttons = new[] { new Button { Label = "Get Nelian Client", Url = Website } }
            };
        }

        private static string Role(string name) => name switch
        {
            "Ywix" => "Developer · ",
            "7csx" => "Artist · ",
            _ => ""
        };

        /// <summary>Discord rejects (the library throws on) strings over 128 bytes.</summary>
        private static string Fit(string s)
        {
            if (Encoding.UTF8.GetByteCount(s) <= 128)
                return s;

            while (s.Length > 0 && Encoding.UTF8.GetByteCount(s + "…") > 128)
                s = s[..^1];
            return s + "…";
        }
    }
}

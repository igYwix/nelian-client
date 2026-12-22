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
        private static string _server = "";        // host shown on the large image ("" = Nelian logo)
        private static int _gen;                   // bumps when the server changes; stale icon lookups are dropped
        private static readonly Dictionary<string, string?> IconCache = new(StringComparer.OrdinalIgnoreCase);
        private static readonly HttpClient Http = CreateHttp();

        /// <summary>mcsrvstat.us answers 403 to requests without a User-Agent (no server icon then).</summary>
        private static HttpClient CreateHttp()
        {
            var http = new HttpClient { Timeout = TimeSpan.FromSeconds(6) };
            // a product token may not contain spaces, so not getversion() ("Beta 8.1.36")
            string version = Nelian.Helper.BuildInfo.LauncherVersion + (Nelian.Helper.BuildInfo.isbeta ? "-beta" : "");
            http.DefaultRequestHeaders.UserAgent.ParseAdd("NelianLauncher/" + version + " (+" + Website + ")");
            return http;
        }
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
                SetServer("");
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
                SetServer("");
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
                string any = detail == null ? LaunchHost() : "";
                string host = PublicHost(any);
                _detail = detail ?? (host.Length > 0 ? "Playing on " + host : any.Length > 0 ? "Playing on a server" : "In game");
                SetServer(host, SettingsHelper.GetLaunchServer());
            }
            Push();
        }

        /// <summary>
        /// What the running Nelian Client reports over the bridge: "menu", "singleplayer" or
        /// "server" (with its address). Ignored unless a game is running.
        /// </summary>
        public static void GameStatus(string state, string? server)
        {
            lock (Gate)
            {
                if (_mode != Mode.Playing)
                    return;
                string host = HostOf(server);
                switch (state)
                {
                    case "menu": _detail = "In the main menu"; host = ""; break;
                    case "singleplayer": _detail = "Playing singleplayer"; host = ""; break;
                    case "server" when host.Length > 0:
                        host = PublicHost(host);
                        _detail = host.Length > 0 ? "Playing on " + host : "Playing on a server";
                        break;
                    default: return;
                }
                SetServer(host, server);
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

        public static string NelianGame() => "Nelian Client " + SettingsHelper.NelianVersionLabel();

        private static string LaunchHost() => HostOf(SettingsHelper.GetLaunchServer());

        private static string HostOf(string? raw)
        {
            string s = (raw ?? "").Trim().ToLowerInvariant();
            string host = s.Split(':', 2)[0].Trim().TrimEnd('.');
            // a plain host name or IPv4 only; nothing that could break the image URL
            return host.Length is > 0 and <= 253 && host.All(c => char.IsAsciiLetterOrDigit(c) || c is '.' or '-') ? host : "";
        }

        /// <summary>
        /// The host when it is a public server name that may be shown on the Discord profile and sent to
        /// mcsrvstat.us; "" for IP addresses (often someone's home connection), localhost, LAN names and
        /// single-label hosts. Those show "Playing on a server" and the Nelian logo.
        /// </summary>
        private static string PublicHost(string host)
        {
            if (host.Length == 0 || !host.Contains('.') || System.Net.IPAddress.TryParse(host, out _))
                return "";
            string[] local = { ".local", ".lan", ".home", ".internal", ".localhost", ".localdomain", ".home.arpa" };
            return local.Any(l => host.EndsWith(l, StringComparison.OrdinalIgnoreCase)) || host.All(c => char.IsAsciiDigit(c) || c == '.')
                ? "" : host;
        }

        /// <summary>Address for the icon lookup: host plus the port when it is not the default.</summary>
        private static string Address(string raw, string host)
        {
            string s = (raw ?? "").Trim().ToLowerInvariant();
            int c = s.IndexOf(':');
            return c > 0 && int.TryParse(s.AsSpan(c + 1), out int port) && port is > 0 and < 65536 && port != 25565
                ? host + ":" + port
                : host;
        }

        /// <summary>Caller holds <see cref="Gate"/>. Starts the icon lookup for a new server.</summary>
        private static void SetServer(string host, string? raw = null)
        {
            if (host == _server)
                return;
            _server = host;
            int gen = ++_gen;
            if (host.Length == 0 || IconCache.ContainsKey(host))
                return;

            string address = Address(raw ?? "", host);
            _ = Task.Run(async () =>
            {
                string? url = await LookupIconAsync(address).ConfigureAwait(false);
                lock (Gate)
                {
                    IconCache[host] = url;
                    if (gen != _gen)
                        return;
                }
                Push();
            });
        }

        /// <summary>
        /// Discord can only show images by URL, so the icon comes from mcsrvstat.us. Used only when
        /// the server really has an icon (our own ping) and the URL answers with a PNG; otherwise null
        /// and the Nelian logo stays.
        /// </summary>
        private static async Task<string?> LookupIconAsync(string address)
        {
            try
            {
                if (!await QuickJoin.HasIconAsync(address).ConfigureAwait(false))
                    return null;
                string url = "https://api.mcsrvstat.us/icon/" + address;
                using var res = await Http.GetAsync(url, HttpCompletionOption.ResponseHeadersRead).ConfigureAwait(false);
                return res.IsSuccessStatusCode && res.Content.Headers.ContentType?.MediaType == "image/png" ? url : null;
            }
            catch (Exception ex)
            {
                Logger.LogInfo($"Discord RPC: no server icon for {address} ({ex.Message})");
                return null;
            }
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
            if (_mode == Mode.Playing && _server.Length > 0 && IconCache.TryGetValue(_server, out string? icon) && icon != null)
            {
                assets.LargeImageKey = icon;
                assets.LargeImageText = Fit(_server);
                assets.LargeImageUrl = null;
            }

            if (!string.IsNullOrWhiteSpace(name))
            {
                // the player's own head next to the Nelian logo
                assets.SmallImageKey = "https://mc-heads.net/avatar/" + Uri.EscapeDataString(name) + "/128";
                // the role tag belongs to the real (Microsoft) account, not to anyone using the name offline
                bool microsoft = !string.IsNullOrWhiteSpace(_session?.Xuid);
                assets.SmallImageText = Fit((microsoft ? Role(name) : "") + name);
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

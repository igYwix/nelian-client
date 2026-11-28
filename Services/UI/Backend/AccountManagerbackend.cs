using CmlLib.Core.Auth;
using CmlLib.Core.Auth.Microsoft;
using CmlLib.Core.Auth.Microsoft.Sessions;
using Nelian.Platform;
using Nelian.Services.UI.HTML;
using Nelian.Services.UI.LanguageService;
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Text.Json;
using System.Threading.Tasks;

namespace Nelian.Services.UI.Backend
{
    public partial class AccountManagerbackend : WebPage
    {
        public event Action<MSession>? OpenMainRequested;
        private WebView webView21 = null!;
        private readonly JELoginHandler _loginHandler;
        private bool _isAuthenticating = false;
        private bool _autoLoginDone = false;
        private List<JEGameAccount> _cachedAccounts = new();

        public AccountManagerbackend(JELoginHandler loginHandler)
        {
            _loginHandler = loginHandler;
            InitializeWebView();
        }

        private async void InitializeWebView()
        {
            try
            {
                webView21 = new WebView("accounts");
                webView21.WebMessageReceived += WebView_WebMessageReceived;
                await WallpaperService.NavigateAsync(webView21, "accounts", AccountIndex.Html);

                await Task.Delay(150);

                SendLanguageToUI();
                await AutoLoginAsync();
                SendAccountsToUI();
            }
            catch (Exception ex)
            {
                Debug.Print(ex.ToString());
                SendErrorToUI(ex.Message);
            }
        }

        protected override void OnVisibleChanged(EventArgs e)
        {
            base.OnVisibleChanged(e);

            if (!Visible)
                return;

            if (webView21 == null)
                return;

            SendLanguageToUI();
            SendAccountsToUI();
            ExecuteScript("window.wpSync&&wpSync();");
        }

        private void SendLanguageToUI()
        {
            if (webView21 == null)
                return;

            try
            {
                var language = new Dictionary<string, string>
                {
                    ["accounts"] = LanguageManager.Get("Main.Accounts"),
                    ["subtitle"] = LanguageManager.Get("AccountManager.SelectAccountType"),
                    ["addAccount"] = LanguageManager.Get("AccountManager.AddAccount"),
                    ["microsoft"] = LanguageManager.Get("AccountManager.Microsoft"),
                    ["offline"] = LanguageManager.Get("AccountManager.OfflineMode"),
                    ["offlineTitle"] = LanguageManager.Get("AccountManager.OfflineTitle"),
                    ["offlineDescription"] = LanguageManager.Get("AccountManager.Username"),
                    ["username"] = LanguageManager.Get("AccountManager.Username"),
                    ["cancel"] = LanguageManager.Get("AccountControl.Remove"),
                    ["add"] = LanguageManager.Get("AccountManager.AddAccount"),
                    ["login"] = LanguageManager.Get("AccountControl.Login"),
                    ["remove"] = LanguageManager.Get("AccountControl.Remove"),
                    ["loggingIn"] = LanguageManager.Get("AccountManager.GettingReady"),
                    ["noAccounts"] = LanguageManager.Get("AccountManager.NoAccounts"),
                    ["noAccountsDescription"] = LanguageManager.Get("AccountManager.AddAccount")
                };

                string json = JsonSerializer.Serialize(language);
                ExecuteScript($"applyLanguage({json});");
            }
            catch (Exception ex)
            {
                Debug.Print(ex.ToString());
            }
        }

        private async void WebView_WebMessageReceived(
            object? sender,
            WebMessageEventArgs e)
        {
            try
            {
                string message = e.TryGetWebMessageAsString();

                if (string.IsNullOrWhiteSpace(message))
                    return;

                using JsonDocument doc = JsonDocument.Parse(message);

                if (!doc.RootElement.TryGetProperty(
                    "action",
                    out JsonElement actionElement))
                {
                    return;
                }

                string? action = actionElement.GetString();

                switch (action)
                {
                    case "get_accounts":
                        SendAccountsToUI();
                        break;

                    case "login":
                        if (doc.RootElement.TryGetProperty(
                            "identifier",
                            out JsonElement loginId))
                        {
                            await LoginAccountAsync(loginId.GetString());
                        }
                        break;

                    case "remove":
                        if (doc.RootElement.TryGetProperty(
                            "identifier",
                            out JsonElement removeId))
                        {
                            await RemoveAccountAsync(removeId.GetString());
                        }
                        break;

                    case "offline_login":
                        if (doc.RootElement.TryGetProperty(
                            "username",
                            out JsonElement offlineLogin))
                        {
                          await OfflineLogin(offlineLogin.GetString());
                        }
                        break;

                    case "offline_remove":
                        if (doc.RootElement.TryGetProperty(
                            "username",
                            out JsonElement offlineRemove))
                        {
                            await OfflineRemoveAsync(offlineRemove.GetString());
                        }
                        break;

                    case "add_microsoft":
                        BeginInvoke(new Action(async () =>
                        {
                            await PerformMicrosoftLogin();
                        }));
                        break;

                    case "add_offline":
                        if (doc.RootElement.TryGetProperty(
                            "username",
                            out JsonElement offlineAdd))
                        {
                            PerformOfflineLogin(offlineAdd.GetString());
                        }
                        break;

                    case "refresh":
                        SendAccountsToUI();
                        break;
                }
            }
            catch (Exception ex)
            {
                Debug.Print(ex.ToString());
                SendErrorToUI(ex.Message);
            }
        }

        private string GetOfflineKeyFilePath()
        {
            return Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData),
                "Microsoft",
                "Game",
                "Nelian",
                "Offline.key"
            );
        }

        private List<string> ReadOfflineUsernames()
        {
            string keyFile = GetOfflineKeyFilePath();

            if (!File.Exists(keyFile))
                return new List<string>();

            return File.ReadAllLines(keyFile)
                .Select(x => x.Trim())
                .Where(x => !string.IsNullOrWhiteSpace(x))
                .Distinct(StringComparer.OrdinalIgnoreCase)
                .ToList();
        }

        private void WriteOfflineUsernames(List<string> usernames)
        {
            string keyFile = GetOfflineKeyFilePath();
            string? directory = Path.GetDirectoryName(keyFile);

            if (!string.IsNullOrEmpty(directory))
                Directory.CreateDirectory(directory);

            File.WriteAllLines(keyFile, usernames);
        }

        private object CreateAccountDto(JEGameAccount account)
        {
            return new
            {
                type = "microsoft",
                identifier = account.Identifier,
                username = GetAccountUsername(account)
            };
        }

        private string GetAccountUsername(JEGameAccount account)
        {
            try
            {
                foreach (string prop in new[] { "Username", "Name" })
                {
                    PropertyInfo? p = account.GetType().GetProperty(prop);
                    string? v = p?.GetValue(account)?.ToString();
                    if (!string.IsNullOrWhiteSpace(v))
                        return v;
                }
                foreach (string prop in new[] { "Profile", "XboxProfile", "MinecraftProfile" })
                {
                    PropertyInfo? p = account.GetType().GetProperty(prop);
                    object? profile = p?.GetValue(account);
                    if (profile == null)
                        continue;

                    foreach (string inner in new[] { "Name", "Username", "Gamertag" })
                    {
                        PropertyInfo? ip = profile.GetType().GetProperty(inner);
                        string? v = ip?.GetValue(profile)?.ToString();
                        if (!string.IsNullOrWhiteSpace(v))
                            return v;
                    }
                }
            }
            catch
            {
            }

            return account.Identifier;
        }

        /// <summary>Reloads the account list (e.g. after the game client added an account).</summary>
        public void RefreshAccounts() => SendAccountsToUI();

        private void SendAccountsToUI()
        {
            if (webView21 == null)
                return;

            try
            {
                var accounts = new List<object>();

                var microsoftAccounts = _loginHandler
                    .AccountManager
                    .GetAccounts()
                    .OfType<JEGameAccount>()
                    .ToList();

                _cachedAccounts = microsoftAccounts;

                foreach (JEGameAccount account in microsoftAccounts)
                {
                    accounts.Add(CreateAccountDto(account));
                }

                foreach (string username in ReadOfflineUsernames())
                {
                    accounts.Add(new
                    {
                        type = "offline",
                        identifier = username,
                        username = username
                    });
                }

                string json = JsonSerializer.Serialize(accounts);
                ExecuteScript($"loadAccounts({json});");
            }
            catch (Exception ex)
            {
                Debug.Print(ex.ToString());
                SendErrorToUI(ex.Message);
            }
        }

        private async Task AutoLoginAsync()
        {
            if (_autoLoginDone)
            {
                HideLoading();
                return;
            }

            ShowLoading();

            try
            {
                _cachedAccounts = _loginHandler
                    .AccountManager
                    .GetAccounts()
                    .OfType<JEGameAccount>()
                    .ToList();

                if (_cachedAccounts.Count == 0)
                {
                    List<string> offlineUsernames = ReadOfflineUsernames();

                    if (offlineUsernames.Count > 0)
                    {
                        string username = offlineUsernames.First();

                        MSession offlineSession =
                            MSession.CreateOfflineSession(username);

                        _autoLoginDone = true;
                        HideLoading();
                        OpenMainRequested?.Invoke(offlineSession);
                        return;
                    }

                    HideLoading();
                    return;
                }

                string lastId = Properties.Settings.Default.LastAccountId;
                JEGameAccount? lastAccount = null;

                if (!string.IsNullOrEmpty(lastId))
                {
                    lastAccount = _cachedAccounts.FirstOrDefault(
                        x => x.Identifier == lastId
                    );
                }

                lastAccount ??= _cachedAccounts.First();

                MSession session = await _loginHandler.Authenticate(lastAccount);

                _autoLoginDone = true;
                HideLoading();
                OpenMainRequested?.Invoke(session);
            }
            catch (Exception ex)
            {
                Debug.Print(ex.ToString());
                HideLoading();
            }
        }

        private async Task LoginAccountAsync(string? identifier)
        {
            if (string.IsNullOrWhiteSpace(identifier))
                return;

            if (_isAuthenticating)
                return;

            JEGameAccount? account = _loginHandler
                .AccountManager
                .GetAccounts()
                .OfType<JEGameAccount>()
                .FirstOrDefault(x => x.Identifier == identifier);

            if (account == null)
            {
                HideLoading();
                return;
            }

            _isAuthenticating = true;
            ShowLoading();

            try
            {
                MSession session = await _loginHandler.Authenticate(account);

                Properties.Settings.Default.LastAccountId =
                    account.Identifier;

                Properties.Settings.Default.Save();

                _autoLoginDone = true;
                await OpenMainAsync(session);
            }
            catch (Exception ex)
            {
                Debug.Print(ex.ToString());
                HideLoading();
                SendErrorToUI(ex.Message);
            }
            finally
            {
                _isAuthenticating = false;
            }
        }

        private async Task RemoveAccountAsync(string? identifier)
        {
            if (string.IsNullOrWhiteSpace(identifier))
                return;

            try
            {
                JEGameAccount? account = _loginHandler
                    .AccountManager
                    .GetAccounts()
                    .OfType<JEGameAccount>()
                    .FirstOrDefault(x => x.Identifier == identifier);

                if (account == null)
                    return;

                await _loginHandler.Signout(account);
                await Task.Delay(50);
                SendAccountsToUI();
            }
            catch (Exception ex)
            {
                Debug.Print(ex.ToString());
                SendErrorToUI(ex.Message);
            }
        }
        private async Task PerformMicrosoftLogin()
        {
            if (_isAuthenticating)
                return;

            _isAuthenticating = true;
            ShowLoading();

#if WINDOWS
            // Size XboxAuthNet's login window to match the launcher window, like before.
            using var timer = new System.Windows.Forms.Timer { Interval = 50 };
            timer.Tick += (_, _) =>
            {
                var form = System.Windows.Forms.Application.OpenForms
                    .Cast<System.Windows.Forms.Form>()
                    .FirstOrDefault(x => x.Name == "BrowserAuthenticationWindow");

                if (form == null)
                    return;

                var main = AppHost.NativeWindow;
                if (main != null)
                {
                    form.StartPosition = System.Windows.Forms.FormStartPosition.Manual;
                    form.Size = new Size(main.Width, main.Height);
                    form.Location = new Point(main.Left, main.Top);
                    form.TopMost = true;
                }

                timer.Stop();
            };
            timer.Start();
#endif

            try
            {
                await MicrosoftLogin.AuthenticateInteractively(_loginHandler);
                SendAccountsToUI();
            }
            catch (OperationCanceledException)
            {
                Debug.Print("Microsoft login cancelled.");
            }
            catch (Exception ex)
            {
                Debug.Print(ex.ToString());
                SendErrorToUI(ex.Message);
            }
            finally
            {
#if WINDOWS
                timer.Stop();
#endif
                HideLoading();
                _isAuthenticating = false;
            }
        }

        private async Task PerformOfflineLogin(string? username)
        {
            if (string.IsNullOrWhiteSpace(username))
                return;

            try
            {
                List<string> usernames = ReadOfflineUsernames();

                if (!usernames.Any(x => x.Equals(username, StringComparison.OrdinalIgnoreCase)))
                {
                    usernames.Add(username);
                    WriteOfflineUsernames(usernames);
                }

                MSession session = MSession.CreateOfflineSession(username);

                _autoLoginDone = true;
                await OpenMainAsync(session);
            }
            catch (Exception ex)
            {
                Debug.Print(ex.ToString());
                SendErrorToUI(ex.Message);
            }
        }

        private async Task OfflineLogin(string? username)
        {
            if (string.IsNullOrWhiteSpace(username))
            {
                HideLoading();
                return;
            }

            try
            {
                MSession session = MSession.CreateOfflineSession(username);

                _autoLoginDone = true;
                await OpenMainAsync(session);
            }
            catch (Exception ex)
            {
                Debug.Print(ex.ToString());
                HideLoading();
                SendErrorToUI(ex.Message);
            }
        }

        private async Task OfflineRemoveAsync(string? username)
        {
            if (string.IsNullOrWhiteSpace(username))
                return;

            try
            {
                List<string> usernames = ReadOfflineUsernames();

                usernames.RemoveAll(
                    x => x.Equals(
                        username,
                        StringComparison.OrdinalIgnoreCase)
                );

                WriteOfflineUsernames(usernames);

                await Task.Delay(50);
                SendAccountsToUI();
            }
            catch (Exception ex)
            {
                Debug.Print(ex.ToString());
                SendErrorToUI(ex.Message);
            }
        }

        private void ShowLoading()
        {
            ExecuteScript("showLoading();");
        }

        private void HideLoading()
        {
            ExecuteScript("hideLoading();");
        }

        private void SendErrorToUI(string message)
        {
            string json = JsonSerializer.Serialize(message);
            ExecuteScript($"showError({json});");
        }

        private void ExecuteScript(string script)
        {
            if (webView21 == null)
                return;

            try
            {
                webView21.ExecuteScriptAsync(script);
            }
            catch
            {
            }
        }
        private bool _leaving;

        private async Task OpenMainAsync(MSession session)
        {
            if (_leaving)
                return;

            _leaving = true;

            try
            {
                ExecuteScript("leaveAccounts();");
                await Task.Yield();
                OpenMainRequested?.Invoke(session);
            }
            finally
            {
                _leaving = false;
            }
        }
        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                if (webView21 != null)
                {
                    if (webView21 != null)
                    {
                        webView21.WebMessageReceived -=
                            WebView_WebMessageReceived;
                    }

                    webView21.Dispose();
                    webView21 = null!;
                }
            }

            base.Dispose(disposing);
        }
    }
}

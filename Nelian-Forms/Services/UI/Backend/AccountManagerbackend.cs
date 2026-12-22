using CmlLib.Core.Auth;
using CmlLib.Core.Auth.Microsoft;
using CmlLib.Core.Auth.Microsoft.Sessions;
using Nelian.Pages;
using Nelian.Platform;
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
        private FormView _view = null!;
        private readonly AccountsForm _form = new();
        private readonly JELoginHandler _loginHandler;
        private bool _isAuthenticating = false;
        private bool _autoLoginDone = false;
        private List<JEGameAccount> _cachedAccounts = new();

        public AccountManagerbackend(JELoginHandler loginHandler)
        {
            _loginHandler = loginHandler;
            // The page is a Nelian.Forms form (Pages/AccountsForm); this class keeps the sign-in logic.
            _form.LoginRequested += item => Run(item.Offline ? OfflineLogin(item.Name) : LoginAccountAsync(item.Identifier));
            _form.RemoveRequested += item => Run(item.Offline ? OfflineRemoveAsync(item.Name) : RemoveAccountAsync(item.Identifier));
            _form.AddMicrosoftRequested += () => Run(PerformMicrosoftLogin());
            _form.AddOfflineRequested += name => Run(PerformOfflineLogin(name));
            InitializeView();
        }

        private async void Run(Task task)
        {
            try { await task; }
            catch (Exception ex) { Debug.Print(ex.ToString()); SendErrorToUI(ex.Message); }
        }

        private async void InitializeView()
        {
            try
            {
                _view = new FormView("accounts", _form);
                await _view.LoadAsync();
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

            if (!Visible || _view == null)
                return;

            FormView.UseLauncherStrings();   // the language may have changed in Settings
            if (!_isAuthenticating) HideLoading();
            SendAccountsToUI();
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
            if (_view == null)
                return;

            try
            {
                var items = new List<AccountItem>();

                _cachedAccounts = _loginHandler
                    .AccountManager
                    .GetAccounts()
                    .OfType<JEGameAccount>()
                    .ToList();

                string lastId = Properties.Settings.Default.LastAccountId;
                foreach (JEGameAccount account in _cachedAccounts)
                {
                    // the face is looked up by UUID (like the client); a name lookup can return a stale or default skin
                    string uuid = (account.Profile?.UUID ?? account.Identifier ?? "").Replace("-", "");
                    items.Add(new AccountItem(account.Identifier, GetAccountUsername(account), false, uuid, account.Identifier == lastId));
                }

                foreach (string username in ReadOfflineUsernames())
                    items.Add(new AccountItem(username, username, true, username, false));

                BeginInvoke(new Action(() => _form.SetAccounts(items)));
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
            ShowLoading(account.Identifier);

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
            ShowLoading("add");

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

        private void ShowLoading(string? key = null) => BeginInvoke(new Action(() => _form.SetBusy(true, key)));

        private void HideLoading() => BeginInvoke(new Action(() => _form.SetBusy(false)));

        // Like the old page: errors are a toast (the shell's InfoBar).
        private void SendErrorToUI(string message) => AppHost.PageToast(message);

        private bool _leaving;

        private async Task OpenMainAsync(MSession session)
        {
            if (_leaving)
                return;

            _leaving = true;

            try
            {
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
                _view?.Dispose();

            base.Dispose(disposing);
        }
    }
}

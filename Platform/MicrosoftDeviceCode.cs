using System.Net.Http;
using System.Text.Json;
using Nelian.Services.LogService;
using Nelian.Services.UI.LanguageService;
using XboxAuthNet.OAuth;

namespace Nelian.Platform
{
    /// <summary>
    /// Microsoft sign-in with a device code (microsoft.com/link), for platforms without an embedded
    /// login window. Uses the same Microsoft client and scope as CmlLib's default login, so the
    /// resulting tokens go through the normal CmlLib Xbox/Minecraft chain and are stored as usual.
    /// Replaces the old "paste the address of the blank page" flow, which Microsoft now warns against.
    /// </summary>
    internal static class MicrosoftDeviceCode
    {
        private const string ClientId = "00000000402B5328";
        private const string Scope = "service::user.auth.xboxlive.com::MBI_SSL";
        private static readonly HttpClient Http = new() { Timeout = TimeSpan.FromSeconds(20) };

        /// <summary>A code the user enters at <see cref="Link"/>.</summary>
        public sealed record Code(string UserCode, string DeviceCode, string Link, int Interval, DateTime Deadline)
        {
            /// <summary>Sign-in page with the code already filled in.</summary>
            public string PrefilledLink => Link + "?otc=" + Uri.EscapeDataString(UserCode);
        }

        private static string L(string key, string fallback)
        {
            return LanguageManager.Get(key, fallback);
        }

        /// <summary>Asks Microsoft for a new code.</summary>
        public static async Task<Code> RequestAsync(CancellationToken cancellationToken = default)
        {
            using var start = await Http.PostAsync("https://login.live.com/oauth20_connect.srf", new FormUrlEncodedContent(new Dictionary<string, string>
            {
                ["client_id"] = ClientId,
                ["scope"] = Scope,
                ["response_type"] = "device_code",
            }), cancellationToken).ConfigureAwait(false);
            using var doc = JsonDocument.Parse(await start.Content.ReadAsStringAsync(cancellationToken).ConfigureAwait(false));
            var s = doc.RootElement;
            if (!s.TryGetProperty("device_code", out var dc) || !s.TryGetProperty("user_code", out var uc))
                throw new InvalidOperationException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.MicrosoftNoCode"));

            return new Code(
                uc.GetString()!,
                dc.GetString()!,
                s.TryGetProperty("verification_uri", out var vu) ? vu.GetString()! : "https://www.microsoft.com/link",
                s.TryGetProperty("interval", out var iv) ? Math.Max(1, iv.GetInt32()) : 5,
                DateTime.UtcNow.AddSeconds(s.TryGetProperty("expires_in", out var ex) ? ex.GetInt32() : 900));
        }

        /// <summary>Waits until the user finished signing in with the code.</summary>
        public static async Task<MicrosoftOAuthResponse> WaitAsync(Code code, CancellationToken cancellationToken = default)
        {
            int interval = code.Interval;
            try
            {
                while (true)
                {
                    await Task.Delay(TimeSpan.FromSeconds(interval), cancellationToken).ConfigureAwait(false);
                    if (DateTime.UtcNow > code.Deadline)
                        throw new TimeoutException(L("AccountManager.DeviceCodeExpired", "The sign-in code expired. Try again."));

                    using var poll = await Http.PostAsync("https://login.live.com/oauth20_token.srf", new FormUrlEncodedContent(new Dictionary<string, string>
                    {
                        ["client_id"] = ClientId,
                        ["grant_type"] = "urn:ietf:params:oauth:grant-type:device_code",
                        ["device_code"] = code.DeviceCode,
                    }), cancellationToken).ConfigureAwait(false);
                    string body = await poll.Content.ReadAsStringAsync(cancellationToken).ConfigureAwait(false);

                    if (poll.IsSuccessStatusCode)
                        return JsonSerializer.Deserialize<MicrosoftOAuthResponse>(body)
                            ?? throw new InvalidOperationException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.MicrosoftFailed"));

                    string error = "";
                    try
                    {
                        using var errDoc = JsonDocument.Parse(body);
                        error = errDoc.RootElement.TryGetProperty("error", out var e) ? e.GetString() ?? "" : "";
                    }
                    catch (JsonException) { }

                    switch (error)
                    {
                        case "authorization_pending":
                            continue;
                        case "slow_down":
                            interval += 5;
                            continue;
                        case "authorization_declined":
                            throw new OperationCanceledException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.MicrosoftCancelled"));
                        case "expired_token":
                            throw new TimeoutException(L("AccountManager.DeviceCodeExpired", "The sign-in code expired. Try again."));
                        default:
                            Logger.LogError($"Microsoft device code sign-in failed: {error} (HTTP {(int)poll.StatusCode})");
                            throw new InvalidOperationException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.MicrosoftFailed"));
                    }
                }
            }
            catch (TaskCanceledException) when (cancellationToken.IsCancellationRequested)
            {
                throw new OperationCanceledException(Nelian.Services.UI.LanguageService.LanguageManager.Get("Err.MicrosoftCancelled"));
            }
        }

        /// <summary>Launcher UI: shows the code in the launcher, opens the sign-in page and waits.</summary>
        public static async Task<MicrosoftOAuthResponse> SignInAsync(CancellationToken cancellationToken = default)
        {
            var code = await RequestAsync(cancellationToken).ConfigureAwait(false);
            Os.Open(code.PrefilledLink);
            var (dialogId, dialog) = AppHost.ShowCode(
                L("AccountManager.Microsoft", "Microsoft"),
                L("AccountManager.DeviceCodeText",
                    "A sign-in page opened in your browser. If it asks for a code, enter the one below, then sign in with your Microsoft account.\nThis window closes by itself when you are done."),
                code.UserCode,
                L("AccountManager.Cancel", "Cancel"));

            using var cts = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
            _ = dialog.ContinueWith(t => { if (t.Result == null) cts.Cancel(); }, TaskScheduler.Default);
            try
            {
                return await WaitAsync(code, cts.Token).ConfigureAwait(false);
            }
            finally
            {
                AppHost.ClosePrompt(dialogId);
            }
        }
    }
}

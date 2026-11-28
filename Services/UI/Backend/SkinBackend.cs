using Nelian.Platform;
using Nelian.Services.LogService;
using Nelian.Services.UI.HTML;
using Nelian.Services.UI.LanguageService;
using System.Text.Json;

namespace Nelian.Services.UI.Backend
{
    public class SkinBackend : WebPage
    {
        public event EventHandler? BackRequested;

        private WebView web = null!;
        private bool _ready;
        private bool _busy;
        private List<string> _keys = new();
        private readonly TaskCompletionSource _tcs = new(TaskCreationOptions.RunContinuationsAsynchronously);

        public Task ReadyTask => _tcs.Task;

        public SkinBackend()
        {
            InitWeb();
        }

        private static string L(string key, string fallback)
        {
            string v = LanguageManager.Get(key);
            return string.IsNullOrEmpty(v) || v == key || v.StartsWith("No translation found") ? fallback : v;
        }

        private static string Q(string v) => JsonSerializer.Serialize(v);
        private static string Uri(byte[] b) => "data:image/png;base64," + Convert.ToBase64String(b);
        private static string? S(JsonElement r, string n) => r.TryGetProperty(n, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() : null;
        private static string Token => MainBackend._session?.AccessToken ?? "";

        private async void InitWeb()
        {
            try
            {
                web = new WebView("skins");
                web.WebMessageReceived += OnMsg;
                await WallpaperService.NavigateAsync(web, "skins", SkinIndex.Html);
                _ready = true;
            }
            catch (Exception ex)
            {
                Logger.LogError($"SkinBackend WebView initialization failed: {ex.Message}");
            }
        }

        protected override void OnVisibleChanged(EventArgs e)
        {
            base.OnVisibleChanged(e);

            if (Visible && _ready)
            {
                SendLang();
                _ = LoadAsync(false);
            }
        }

        private async void OnMsg(object? sender, WebMessageEventArgs e)
        {
            try
            {
                string raw;
                try { raw = e.TryGetWebMessageAsString(); }
                catch (ArgumentException) { raw = e.WebMessageAsJson; }

                using JsonDocument doc = JsonDocument.Parse(raw);
                JsonElement r = doc.RootElement;
                string tk = Token;

                switch (S(r, "action"))
                {
                    case "get_state":
                        _tcs.TrySetResult();
                        if (r.TryGetProperty("keys", out var keys) && keys.ValueKind == JsonValueKind.Array)
                            _keys = keys.EnumerateArray().Select(k => k.GetString() ?? "").Where(k => k.Length > 0).ToList();
                        SendLang();
                        await LoadAsync(false);
                        break;

                    case "back":
                        BackRequested?.Invoke(this, EventArgs.Empty);
                        break;

                    case "pick_skin":
                        Pick();
                        break;

                    case "save_skin":
                        if (ReadPng(r) is byte[] sb)
                        {
                            SkinLibrary.Add(Name(r), Variant(r), sb, S(r, "cape"));
                            SendLibrary();
                            Toast(L("Skins.Saved", "Saved to library."), true);
                        }
                        break;

                    case "apply_skin":
                        if (ReadPng(r) is byte[] ab)
                        {
                            string v = Variant(r);
                            string? ac = S(r, "cape");
                            await Do(async () =>
                            {
                                await SkinService.ApplySkinAsync(tk, ab, v);
                                await SkinLibrary.ApplyCapeAsync(tk, ac);
                            }, "Skins.Applied", "Skin applied.");
                        }
                        break;

                    case "apply_saved":
                        {
                            var saved = SkinLibrary.Find(S(r, "id"));
                            var png = saved == null ? null : SkinLibrary.Png(saved.Id);

                            if (saved == null || png == null)
                                break;

                            await Do(async () =>
                            {
                                await SkinService.ApplySkinAsync(tk, png, saved.Variant);
                                await SkinLibrary.ApplyCapeAsync(tk, saved.Cape);
                            }, "Skins.Applied", "Skin applied.");
                        }
                        break;

                    case "delete_saved":
                        if (S(r, "id") is string did)
                        {
                            SkinLibrary.Delete(did);
                            SendLibrary();
                            Toast(L("Skins.Deleted", "Skin deleted."), true);
                        }
                        break;

                    case "set_cape":
                        if (S(r, "id") is string cid && cid.Length > 0)
                            await Do(() => SkinService.SetCapeAsync(tk, cid), "Skins.CapeChanged", "Cape updated.");
                        break;

                    case "hide_cape":
                        await Do(() => SkinService.HideCapeAsync(tk), "Skins.CapeChanged", "Cape updated.");
                        break;
                }
            }
            catch (Exception ex)
            {
                Logger.LogError($"SkinBackend message error: {ex.Message}");
                Toast(ex.Message, false);
            }
        }

        private static string Name(JsonElement r) => (S(r, "name") ?? "Skin").Trim();
        private static string Variant(JsonElement r) => S(r, "variant") == "slim" ? "slim" : "classic";

        private byte[]? ReadPng(JsonElement r)
        {
            try
            {
                byte[] b = Convert.FromBase64String(S(r, "data") ?? "");
                if (SkinLibrary.Valid(b))
                    return b;
            }
            catch { }

            Toast(L("Skins.InvalidFile", "Skin must be a 64x64 or 64x32 PNG."), false);
            return null;
        }

        private void Pick()
        {
            using var dialog = new OpenFileDialog
            {
                Filter = "PNG|*.png",
                Title = L("Skins.Upload", "Upload skin")
            };

            if (dialog.ShowDialog() != DialogResult.OK)
                return;

            byte[] b = File.ReadAllBytes(dialog.FileName);

            if (!SkinLibrary.Valid(b))
            {
                Toast(L("Skins.InvalidFile", "Skin must be a 64x64 or 64x32 PNG."), false);
                return;
            }

            var data = new { png = Uri(b), name = Path.GetFileNameWithoutExtension(dialog.FileName) };
            Js("window.sk?.staged(" + JsonSerializer.Serialize(data) + ");");
        }

        private async Task Do(Func<Task> work, string okKey, string okFallback)
        {
            if (_busy)
                return;

            _busy = true;
            Js("showLoading();");

            try
            {
                await work();
                SkinService.Invalidate();
                await LoadAsync(true);
                Toast(L(okKey, okFallback), true);
            }
            catch (NotPremiumException)
            {
                Js("window.sk?.locked();");
            }
            catch (Exception ex)
            {
                Logger.LogError($"Skin action error: {ex.Message}");
                Toast(ex.Message, false);
            }
            finally
            {
                _busy = false;
                Js("hideLoading();");
            }
        }

        private async Task LoadAsync(bool force)
        {
            SendLibrary();

            string tk = Token;

            if (string.IsNullOrWhiteSpace(tk))
            {
                Js("window.sk?.locked();");
                return;
            }

            try
            {
                SkinProfile p = await SkinService.GetProfileAsync(tk, force);

                var dto = new
                {
                    name = p.Name,
                    skin = p.Skin == null ? null : new { png = Uri(p.Skin.Png), variant = p.Skin.Variant },
                    capes = p.Capes.Select(c => new { id = c.Id, alias = c.Alias, active = c.Active, png = Uri(c.Png) })
                };

                Js("window.sk?.setProfile(" + JsonSerializer.Serialize(dto) + ");");
            }
            catch (NotPremiumException)
            {
                Js("window.sk?.locked();");
            }
            catch (Exception ex)
            {
                Logger.LogError($"Skin profile error: {ex.Message}");
                Toast(ex.Message, false);
            }
        }

        private void SendLibrary()
        {
            var list = new List<object>();

            foreach (SavedSkin s in SkinLibrary.All().OrderBy(x => x.Name, StringComparer.OrdinalIgnoreCase))
            {
                byte[]? png = SkinLibrary.Png(s.Id);

                if (png != null)
                    list.Add(new { id = s.Id, name = s.Name, variant = s.Variant, cape = s.Cape, png = Uri(png) });
            }

            Js("window.sk?.setLibrary(" + JsonSerializer.Serialize(list) + ");");
        }

        private void SendLang()
        {
            var strings = new Dictionary<string, string>();

            foreach (string k in _keys)
            {
                string v = LanguageManager.Get(k);

                if (!string.IsNullOrEmpty(v) && v != k)
                    strings[k] = v;
            }

            Js("window.sk?.applyLanguage(" + JsonSerializer.Serialize(new { strings }) + ");");
        }

        private void Toast(string message, bool ok) => Js($"showToast({Q(message)},{(ok ? "true" : "false")});");

        private void Js(string script)
        {
            if (IsDisposed)
                return;

            if (InvokeRequired)
            {
                if (IsHandleCreated)
                    BeginInvoke(new Action(() => Js(script)));
                return;
            }

            if (!_ready || web == null)
                return;

            try { _ = web.ExecuteScriptAsync(script); }
            catch (Exception ex) { Logger.LogError($"SkinBackend JS error: {ex.Message}"); }
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing && web != null)
            {
                if (web != null)
                    web.WebMessageReceived -= OnMsg;

                web.Dispose();
                web = null!;
            }

            base.Dispose(disposing);
        }
    }
}
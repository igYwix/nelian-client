using Nelian.Helper;
using Nelian.Platform;
using Nelian.Services.Java;
using Nelian.Services.LogService;
using Nelian.Services.UI.LanguageService;
using Nelian.Services.UpdateService;
using System.Buffers;
using System.Collections.Generic;
using System.IO.Compression;
using System.Linq;
using System.Net;
using System.Threading;

namespace Nelian
{
    /// <summary>Startup checks/downloads. The visuals are a Nelian.Forms form (Pages/SplashForm).</summary>
    public sealed class Splash : IDisposable
    {
        private string adr;
        private string tmp;
        private string mcr;
        private string jvr;
        private string pfr;
        public event Action LoadingFinished;
        private bool nu = false;

        private string cfp;
        private volatile float _tp = 0;
        private bool _disposed;
        private System.Threading.Timer? _st;
        private int _lastPct = -1;

        public Splash()
        {
            UpdateManager.ProgressChanged += OnUpdateProgressChanged;
            JavaUtil.ProgressChanged += OnUpdateProgressChanged;
            AppHost.SetSplash(show: true, status: LanguageManager.Get("Splash.CheckingUpdates"), percent: 0);
            _st = new System.Threading.Timer(_ => PushProgress(), null, 100, 100);
        }

        private float tp { get => _tp; set => _tp = value; }

        private void PushProgress()
        {
            int p = Math.Max(0, Math.Min(100, (int)Math.Round(_tp)));
            if (p == _lastPct)
                return;

            _lastPct = p;
            AppHost.SetSplash(percent: p);
        }

        // The line shows the whole start, not one download: every step has its share of it, and a download moves the
        // line only inside the share of the step it belongs to. It never runs backwards.
        private volatile float _from, _to;

        private void Step(float from, float to)
        {
            _from = from;
            _to = to;
            tp = Math.Max(tp, from);
        }

        private void OnUpdateProgressChanged(int progress)
        {
            tp = Math.Max(tp, _from + (_to - _from) * Math.Clamp(progress, 0, 100) / 100f);
        }

        public void StartLoading()
        {
            EnsureFolders();
            _ = Task.Run(() => { Os.MigrateLegacyInstall(); return ProcessDownloads(); });
        }

        private void EnsureFolders()
        {
            string appData = Os.AppData;

            pfr = Os.InstallRoot;
            mcr = Path.Combine(appData, ".minecraft");
            jvr = Path.Combine(mcr, "JRE");
            adr = Path.Combine(appData, "Microsoft", "Game", "Nelian");
            tmp = Path.Combine(adr, "temp");
            cfp = Path.Combine(mcr, "NelianLauncherProperties.txt");

            try
            {
                Directory.CreateDirectory(pfr);
                Directory.CreateDirectory(adr);
                Directory.CreateDirectory(jvr);
                Directory.CreateDirectory(mcr);
                Directory.CreateDirectory(tmp);
            }
            catch (Exception ex)
            {
                MessageBox.Show(
                    string.Format(LanguageManager.Get("Splash.FolderCreateError"), ex.Message),
                    LanguageManager.Get("Splash.Error"),
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error);
            } 
        }

        private void ShowError(string message)
        {
            if (_disposed)
                return;

            Ui.Post(() => MessageBox.Show(
                message,
                LanguageManager.Get("Splash.Error"),
                MessageBoxButtons.OK,
                MessageBoxIcon.Error));
        }

        private async Task ProcessDownloads()
        {
            try
            {
                UpdateStatus(LanguageManager.Get("Splash.CheckingUpdates"));
                Step(5, 20);

                if (await UpdateManager.CheckUpdaterUpdateAsync().ConfigureAwait(false))
                {
                    UpdateStatus(LanguageManager.Get("Splash.InstallingUpdates"));
                    await UpdateManager.ApplyUpdaterUpdateAsync().ConfigureAwait(false);
                }

                UpdateStatus(LanguageManager.Get("Splash.CheckingUpdates"));

                Step(20, 35);

                // launcher + both clients, asked once in the sheet that grows out of the splash logo
                var found = await UpdatePrompt.CheckAsync().ConfigureAwait(false);
                nu = found.Launcher;
                // only the updates left checked in the prompt are installed; unchecked ones wait (top bar icon)
                var chosen = found.Any && !_disposed ? await UpdatePrompt.AskAsync(found).ConfigureAwait(false) : null;
                if (found.Force && chosen == null)
                {
                    Ui.Post(() => AppHost.Window?.Close()); // "Exit": not usable without this update
                    return;
                }
                if (chosen != null)
                {
                    Step(35, 60);
                    if (!await UpdatePrompt.InstallAsync(chosen, UpdateStatus).ConfigureAwait(false))
                        return;
                }

                // vanilla used to keep its versions/assets/worlds in Nelian's folder; they now live in .minecraft
                GameDirMigration.EnsureMarker();
                if (GameDirMigration.Pending)
                {
                    UpdateStatus(LanguageManager.Get("Splash.MovingGameFiles"));
                    try { await Task.Run(GameDirMigration.Run).ConfigureAwait(false); }
                    catch (Exception ex) { Logger.LogError($"Game file move failed: {ex.Message}"); }
                }

                // first launch after install: quick setup on top, Java keeps installing underneath
                Task setup = QuickSetup.Pending ? QuickSetup.RunAsync() : Task.CompletedTask;

                // the client runtime of the selected version is downloaded when Play is pressed (MainBackend)
                UpdateStatus(LanguageManager.Get("Splash.InstallingJava"));
                Step(60, 90);
                await JavaUtil.ac(initial: true).ConfigureAwait(false);
                await setup.ConfigureAwait(false);

                try
                {
                if (Directory.Exists(tmp))
                 Directory.Delete(tmp, true); 
                }
                
                catch (DirectoryNotFoundException)
                {
                    Logger.LogWarning($"Dir. {tmp} does not exist.");
                }
                // this is NOT safer :sob:
               // catch (Exception ex) when (ex is IOException or UnauthorizedAccessException)
                //{
               //     Logger.LogWarning($"Failed to delete temp directory {tmp}: {ex}");
               // }
                catch (Exception ex)
                {
                Logger.LogWarning($"Failed to delete temp directory {tmp}: {ex}");
                }

                UpdateStatus(LanguageManager.Get("Splash.LoadingUI"));
                tp = 100;
                await Task.Delay(600).ConfigureAwait(false);

                PushProgress();
                if (!_disposed)
                    Ui.Post(() => LoadingFinished?.Invoke());
            }
            catch (Exception ex)
            {
                UpdateStatus(string.Format(LanguageManager.Get("Splash.DownloadError"), ex.Message));
                ShowError(string.Format(LanguageManager.Get("Splash.DownloadErrorMessage"), ex.Message));
                Logger.LogError(LanguageManager.Get("Splash.DownloadError")+ $"{ex}: {ex.Message}");
            }
        }

        public void UpdateStatus(string message)
        {
            if (_disposed)
                return;

            AppHost.SetSplash(status: message);
        }

        public void Dispose()
        {
            if (_disposed)
                return;

            _disposed = true;
            UpdateManager.ProgressChanged -= OnUpdateProgressChanged;
            JavaUtil.ProgressChanged -= OnUpdateProgressChanged;
            _st?.Dispose();
            _st = null;
        }
    }
}

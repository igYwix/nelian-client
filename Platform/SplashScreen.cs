using Nelian.Pages;
using Nelian.Services.LogService;

namespace Nelian.Platform
{
    /// <summary>
    /// Shows <see cref="SplashForm"/> above every page: at startup (<see cref="Splash"/>) and while a crashed game is
    /// waited for (GameWatchdog). The form is created once and stays loaded; the shell only shows and hides it.
    /// </summary>
    internal static class SplashScreen
    {
        /// <summary>The shell puts the page with this name in its splash layer instead of among the launcher's pages.</summary>
        public const string PageId = "splash";

        private static SplashForm? _form;
        private static FormView? _view;
        private static readonly TaskCompletionSource Loaded = new(TaskCreationOptions.RunContinuationsAsynchronously);

        /// <summary>The shell loaded the form's page.</summary>
        public static void OnLoaded() => Loaded.TrySetResult();

        /// <summary>Once, on the UI thread, when the shell is loaded. Completes when the splash is on screen (or after 2 s:
        /// the launcher must start without it too).</summary>
        public static async Task CreateAsync()
        {
            try
            {
                _form = new SplashForm();
                _view = new FormView(PageId, _form, downloadCards: false);
                await _view.LoadAsync();
                await Task.WhenAny(Loaded.Task, Task.Delay(2000));
            }
            catch (Exception ex)
            {
                // the launcher still starts, only without the logo and the status text
                Logger.LogError($"Splash form failed: {ex.Message}");
            }
        }

        /// <summary>Changes only what is given. Can be called from any thread.</summary>
        public static void Set(string? status, int? percent) => Ui.Post(() =>
        {
            if (status != null) _form?.SetStatus(status);
            if (percent is int p) _form?.SetProgress(p);
        });

        // ------------------------------------------------------------------ panels

        /// <summary>The open panel's colour ("r,g,b"; null = the launcher's).</summary>
        public static void SetPanelColor(string? rgb) => _form?.SetSheetColor(rgb);

        /// <summary>A blurred picture behind the open panel; it goes when the panel closes.</summary>
        public static async void SetBackground(string picture)
        {
            int turn = ++_backTurn;
            if (_view != null && await _view.BlurImageAsync(picture) is { } blurred && turn == _backTurn)
                _form?.SetBackground(blurred);
        }

        private static int _backTurn;

        /// <summary>See <see cref="FormView.WallpaperInfoAsync"/>.</summary>
        public static Task<string?> WallpaperInfoAsync(string name, string url, bool video, string v) =>
            _view?.WallpaperInfoAsync(name, url, video, v) ?? Task.FromResult<string?>(null);

        private static readonly SemaphoreSlim OnePanel = new(1, 1);

        /// <summary>
        /// Opens a panel out of the splash's logo and completes with its answer once it is closed again. Panels asked for
        /// meanwhile wait in line. <paramref name="none"/> when there is no answer: the launcher is closing,
        /// <paramref name="cancel"/> fired (the panel closes) or the splash isn't there. Can be called from any thread.
        /// </summary>
        /// <param name="create">Makes the panel (on the UI thread).</param>
        /// <param name="fill">Sets its texts; the panel is on the form by then.</param>
        public static Task<T> AskAsync<TPanel, T>(Func<TPanel> create, Action<TPanel> fill, T none, CancellationToken cancel = default)
            where TPanel : Nelian.Forms.UserControl, ISheetPanel<T>
        {
            var result = new TaskCompletionSource<T>(TaskCreationOptions.RunContinuationsAsynchronously);
            void OnClosed() => result.TrySetResult(none);
            AppHost.Closed += OnClosed;
            Ui.Post(async () =>
            {
                try { result.TrySetResult(await RunAsync(create, fill, none, cancel)); }
                catch (Exception ex)
                {
                    Logger.LogError($"Splash panel {typeof(TPanel).Name} failed: {ex}");
                    result.TrySetResult(none);
                }
                finally { AppHost.Closed -= OnClosed; }
            });
            return result.Task;
        }

        private static async Task<T> RunAsync<TPanel, T>(Func<TPanel> create, Action<TPanel> fill, T none, CancellationToken cancel)
            where TPanel : Nelian.Forms.UserControl, ISheetPanel<T>
        {
            if (_form is not { } form || _view is not { } view)
                return none;

            await OnePanel.WaitAsync();
            try
            {
                if (cancel.IsCancellationRequested)
                    return none;

                var panel = create();
                async Task<Size> Measure() => await view.MeasureAsync(panel) ?? new Size((int)panel.DesignWidth, (int)panel.DesignHeight);
                void OnKey(string key, bool onButton) => panel.OnKey(key, onButton);

                form.AddToSheet(panel);
                fill(panel);
                panel.Resized += width =>
                {
                    panel.Width = width;
                    _ = form.FitSheetAsync(panel, Measure);
                };
                await form.OpenSheetAsync(panel, Measure);
                panel.Opened();
                form.Key += OnKey;

                var cancelled = new TaskCompletionSource(TaskCreationOptions.RunContinuationsAsynchronously);
                using (cancel.Register(() => cancelled.TrySetResult()))
                    await Task.WhenAny(panel.Answer, cancelled.Task);

                form.Key -= OnKey;
                _backTurn++;   // a picture still being blurred comes too late
                await form.CloseSheetAsync(panel);
                return panel.Answer.IsCompletedSuccessfully ? panel.Answer.Result : none;
            }
            finally { OnePanel.Release(); }
        }
    }
}

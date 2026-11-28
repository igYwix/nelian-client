using System.Collections.Concurrent;
using Nelian.Services.LogService;
using Photino.NET;

namespace Nelian.Platform
{
    /// <summary>
    /// UI-thread dispatcher for the Photino window. Replaces WinForms' Control.BeginInvoke /
    /// WindowsFormsSynchronizationContext so async code keeps resuming on the UI thread.
    /// </summary>
    public static class Ui
    {
        private static PhotinoWindow? _window;
        private static int _uiThreadId = -1;
        private static readonly ConcurrentQueue<Action> _queue = new();
        private static int _scheduled;
        public static bool IsUiThread => Environment.CurrentManagedThreadId == _uiThreadId;

        /// <summary>Called on the UI thread before the message loop starts.</summary>
        internal static void InstallContext()
        {
            _uiThreadId = Environment.CurrentManagedThreadId;
            SynchronizationContext.SetSynchronizationContext(new UiSynchronizationContext());
        }

        /// <summary>Called once the native window exists; flushes anything posted earlier.</summary>
        internal static void Attach(PhotinoWindow window)
        {
            _window = window;
            if (!_queue.IsEmpty)
                Schedule();
        }

        internal static void Detach()
        {
            _window = null;
        }

        /// <summary>Queues work on the UI thread and returns immediately.</summary>
        public static void Post(Action action)
        {
            _queue.Enqueue(action);
            if (_window != null)
                Schedule();
        }

        /// <summary>Runs work on the UI thread and waits for it.</summary>
        public static void Send(Action action)
        {
            var window = _window;
            if (IsUiThread || window == null)
            {
                action();
                return;
            }

            Exception? error = null;
            window.Invoke(() =>
            {
                try { action(); }
                catch (Exception ex) { error = ex; Logger.LogError("Ui.cs/Send(Action action) {..; " + ex); }
            });

            if (error != null)
                throw new InvalidOperationException(error.Message, error);
        }

        public static T Send<T>(Func<T> func)
        {
            T result = default!;
            // Explicit Action: "() => result = func()" would otherwise bind to Send<T> itself.
            Send((Action)(() => { result = func(); }));
            return result;
        }

        private static void Schedule()
        {
            if (Interlocked.Exchange(ref _scheduled, 1) == 1)
                return;

            // PhotinoWindow.Invoke runs inline on the UI thread and blocks on other threads,
            // so always hop through the pool to keep Post() asynchronous.
            ThreadPool.UnsafeQueueUserWorkItem(_ =>
            {
                var window = _window;
                if (window == null)
                {
                    Interlocked.Exchange(ref _scheduled, 0);
                    return;
                }

                try { window.Invoke(Drain); }
                catch
                {
                    Interlocked.Exchange(ref _scheduled, 0);
                }
            }, null);
        }

        private static void Drain()
        {
            Interlocked.Exchange(ref _scheduled, 0);

            int budget = 512;
            while (budget-- > 0 && _queue.TryDequeue(out var action))
            {
                try { action(); }
                catch (Exception ex) { Logger.LogError($"UI dispatch error: {ex}"); }
            }

            if (!_queue.IsEmpty)
                Schedule();
        }

        private sealed class UiSynchronizationContext : SynchronizationContext
        {
            public override void Post(SendOrPostCallback d, object? state) => Ui.Post(() => d(state));

            public override void Send(SendOrPostCallback d, object? state) => Ui.Send(() => d(state));

            public override SynchronizationContext CreateCopy() => this;
        }
    }
}

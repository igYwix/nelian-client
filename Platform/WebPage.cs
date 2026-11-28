using System.Text.Json;

namespace Nelian.Platform
{
    public sealed class WebMessageEventArgs : EventArgs
    {
        private readonly string _data;

        public WebMessageEventArgs(string data) => _data = data;

        public string TryGetWebMessageAsString() => _data;

        public string WebMessageAsJson => JsonSerializer.Serialize(_data);
    }

    /// <summary>
    /// One page of the launcher UI. Each page lives in its own same-origin iframe inside the
    /// shell document, which keeps the old "one WebView2 per page" behaviour (pages stay alive
    /// while hidden) on every platform.
    /// </summary>
    public sealed class WebView : IDisposable
    {
        public string Id { get; }

        public event EventHandler<WebMessageEventArgs>? WebMessageReceived;

        internal WebView(string id)
        {
            Id = id;
            AppHost.RegisterView(this);
        }

        public void Navigate(string url) => AppHost.NavigateView(Id, url);

        /// <summary>Runs script inside the page and returns the JSON-encoded result (same contract as WebView2).</summary>
        public Task<string> ExecuteScriptAsync(string script) => AppHost.EvalInView(Id, script);

        internal void RaiseMessage(string data) => WebMessageReceived?.Invoke(this, new WebMessageEventArgs(data));

        public void Dispose()
        {
            WebMessageReceived = null;
            AppHost.UnregisterView(this);
        }
    }

    /// <summary>Replacement for the WinForms UserControl the page backends used to derive from.</summary>
    public abstract class WebPage : IDisposable
    {
        private bool _visible;

        public bool Visible
        {
            get => _visible;
            set
            {
                if (_visible == value || IsDisposed)
                    return;

                _visible = value;
                OnVisibleChanged(EventArgs.Empty);
            }
        }

        public bool IsDisposed { get; private set; }

        public bool IsHandleCreated => !IsDisposed;

        public bool InvokeRequired => !Ui.IsUiThread;

        private bool _loaded;

        /// <summary>Called by the app controller once the page has been registered with the window.</summary>
        internal void EnsureLoaded()
        {
            if (_loaded || IsDisposed)
                return;

            _loaded = true;
            OnLoad(EventArgs.Empty);
        }

        protected virtual void OnLoad(EventArgs e) { }

        protected virtual void OnVisibleChanged(EventArgs e) { }

        public void BeginInvoke(Action action) => Ui.Post(() =>
        {
            if (!IsDisposed)
                action();
        });

        public void BeginInvoke(Delegate method, params object?[] args) => Ui.Post(() =>
        {
            if (!IsDisposed)
                method.DynamicInvoke(args);
        });

        public AppWindow? FindForm() => AppHost.Window;

        public void BringToFront() { }

        public void Dispose()
        {
            if (IsDisposed)
                return;

            Dispose(true);
            IsDisposed = true;
            GC.SuppressFinalize(this);
        }

        protected virtual void Dispose(bool disposing) { }
    }
}

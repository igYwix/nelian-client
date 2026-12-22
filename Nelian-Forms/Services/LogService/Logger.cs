using System.Diagnostics;

namespace Nelian.Services.LogService
{
    public static class Logger
    {
        public static event EventHandler<string> LogEntryAdded;

        private static readonly object _lock = new object();

        private static readonly List<string> _history = new List<string>();
        private const int MaxHistory = 1000;

        public static IReadOnlyList<string> GetHistory()
        {
            lock (_lock)
            {
                return _history.ToList();
            }
        }

        public static void ClearHistory()
        {
            lock (_lock)
            {
                _history.Clear();
            }
        }

        public static void Log(string message, string level = "INFO")
        {
            if (string.IsNullOrEmpty(message)) return;

            string logLine = $"[{DateTime.Now:HH:mm:ss}] [{level}] {message}";
            lock (_lock)
            {
                _history.Add(logLine);
                if (_history.Count > MaxHistory)
                    _history.RemoveAt(0);
            }

            try
            {
                LogEntryAdded?.Invoke(null, logLine);
            }
            catch (Exception ex)
            {
                Debug.WriteLine("Failed to invoke LogEntry in Logger.cs: " + ex);
            }
        }

        public static void LogError(string message) => Log(message, "ERROR");
        public static void LogWarning(string message) => Log(message, "WARN");
        public static void LogDebug(string message) => Log(message, "DEBUG");
        public static void LogInfo(string message) => Log(message, "INFO");
        public static void LogCml(string message) => Log(message, "CML");
        public static void LogMcOut(string message) => Log(message, "MC-OUT");
        public static void LogMcError(string message) => Log(message, "MC-ERR");
    }
}
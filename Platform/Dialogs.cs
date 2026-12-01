using Photino.NET;

namespace Nelian.Platform
{
    // Small WinForms-shaped facade over Photino's native dialogs so existing call sites keep working.

    public enum DialogResult { None, OK, Cancel, Abort, Retry, Ignore, Yes, No }

    public enum MessageBoxButtons { OK, OKCancel, AbortRetryIgnore, YesNoCancel, YesNo, RetryCancel }

    public enum MessageBoxIcon { None, Information, Warning, Error, Question }

    public static class MessageBox
    {
        public static DialogResult Show(string text) => Show(text, "Nelian");

        public static DialogResult Show(string text, string caption) =>
            Show(text, caption, MessageBoxButtons.OK, MessageBoxIcon.None);

        public static DialogResult Show(string text, string caption, MessageBoxButtons buttons) =>
            Show(text, caption, buttons, MessageBoxIcon.None);

        public static DialogResult Show(string text, string caption, MessageBoxButtons buttons, MessageBoxIcon icon)
        {
            // Messages with only OK go to the shell's dialog (same look as the rest of the launcher) and don't block.
            // Every caller only shows information there; the native box stays for questions and for errors raised
            // before the shell is up or after the window closed.
            if (buttons == MessageBoxButtons.OK && AppHost.ShellReady)
            {
                string ok = Nelian.Services.UI.LanguageService.LanguageManager.Get("Common.OK", "OK");
                _ = AppHost.ConfirmAsync(string.IsNullOrWhiteSpace(caption) ? "Nelian" : caption, text ?? "", ok, null);
                return DialogResult.OK;
            }

            PhotinoWindow? w = AppHost.NativeWindow;
            if (w == null)
            {
                Console.Error.WriteLine($"[{caption}] {text}");
                return buttons is MessageBoxButtons.YesNo or MessageBoxButtons.YesNoCancel ? DialogResult.No : DialogResult.OK;
            }

            PhotinoDialogButtons b = buttons switch
            {
                MessageBoxButtons.OKCancel => PhotinoDialogButtons.OkCancel,
                MessageBoxButtons.AbortRetryIgnore => PhotinoDialogButtons.AbortRetryIgnore,
                MessageBoxButtons.YesNoCancel => PhotinoDialogButtons.YesNoCancel,
                MessageBoxButtons.YesNo => PhotinoDialogButtons.YesNo,
                MessageBoxButtons.RetryCancel => PhotinoDialogButtons.RetryCancel,
                _ => PhotinoDialogButtons.Ok
            };

            PhotinoDialogIcon i = icon switch
            {
                MessageBoxIcon.Warning => PhotinoDialogIcon.Warning,
                MessageBoxIcon.Error => PhotinoDialogIcon.Error,
                MessageBoxIcon.Question => PhotinoDialogIcon.Question,
                _ => PhotinoDialogIcon.Info
            };

            PhotinoDialogResult r = Ui.Send(() => w.ShowMessage(caption ?? "Nelian", text ?? "", b, i));

            return r switch
            {
                PhotinoDialogResult.Ok => DialogResult.OK,
                PhotinoDialogResult.Yes => DialogResult.Yes,
                PhotinoDialogResult.No => DialogResult.No,
                PhotinoDialogResult.Abort => DialogResult.Abort,
                PhotinoDialogResult.Retry => DialogResult.Retry,
                PhotinoDialogResult.Ignore => DialogResult.Ignore,
                _ => DialogResult.Cancel
            };
        }
    }

    public abstract class FileDialog : IDisposable
    {
        /// <summary>WinForms filter syntax: "Images|*.png;*.jpg|All|*.*".</summary>
        public string Filter { get; set; } = "";
        public string Title { get; set; } = "";
        public string FileName { get; set; } = "";
        public string? InitialDirectory { get; set; }
        public string DefaultExt { get; set; } = "";

        protected (string Name, string[] Extensions)[] NativeFilters()
        {
            var list = new List<(string, string[])>();
            string[] parts = (Filter ?? "").Split('|');

            if (parts.Length == 1 && parts[0].Contains('*'))
                parts = new[] { parts[0], parts[0] };

            for (int i = 0; i + 1 < parts.Length; i += 2)
            {
                string[] ext = parts[i + 1]
                    .Split(';', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries)
                    .Where(e => e.Length > 0)
                    .ToArray();

                if (ext.Length == 0 || ext.Contains("*.*") || ext.Contains("*"))
                    continue;

                list.Add((parts[i].Trim(), ext));
            }

            return list.ToArray();
        }

        public DialogResult ShowDialog() => ShowDialog(null);

        public abstract DialogResult ShowDialog(object? owner);

        public void Dispose() { }
    }

    public sealed class OpenFileDialog : FileDialog
    {
        public bool Multiselect { get; set; }
        public bool CheckFileExists { get; set; } = true;
        public string[] FileNames { get; private set; } = Array.Empty<string>();

        public override DialogResult ShowDialog(object? owner)
        {
            PhotinoWindow? w = AppHost.NativeWindow;
            if (w == null)
                return DialogResult.Cancel;

            var filters = NativeFilters();
            string[] result = Ui.Send(() => w.ShowOpenFile(
                string.IsNullOrEmpty(Title) ? "Open" : Title,
                InitialDirectory,
                Multiselect,
                filters.Length == 0 ? null : filters)) ?? Array.Empty<string>();

            result = result.Where(f => !string.IsNullOrWhiteSpace(f) && (!CheckFileExists || File.Exists(f))).ToArray();

            if (result.Length == 0)
                return DialogResult.Cancel;

            FileNames = result;
            FileName = result[0];
            return DialogResult.OK;
        }
    }

    public sealed class SaveFileDialog : FileDialog
    {
        public override DialogResult ShowDialog(object? owner)
        {
            PhotinoWindow? w = AppHost.NativeWindow;
            if (w == null)
                return DialogResult.Cancel;

            string dir = InitialDirectory ?? Environment.GetFolderPath(Environment.SpecialFolder.Personal);
            string name = SafeFileName(Path.GetFileName(FileName ?? ""));
            string title = string.IsNullOrEmpty(Title) ? "Save" : Title;

#if WINDOWS
            // Windows'ta yerel pencere: konum seçilir, dosya adı önceden dolu gelir, üzerine yazmadan önce sorar.
            // (Photino'nun ShowSaveFile'ı dosya adını dolduramıyor; yol olarak dosya verilince pencere açılmayabiliyor.)
            string? path = Ui.Send(() =>
            {
                using var d = new System.Windows.Forms.SaveFileDialog
                {
                    Title = title,
                    Filter = Filter ?? "",
                    FileName = name,
                    InitialDirectory = Directory.Exists(dir) ? dir : "",
                    DefaultExt = (DefaultExt ?? "").TrimStart('.'),
                    AddExtension = true,
                    OverwritePrompt = true
                };
                return d.ShowDialog(new Owner(w.WindowHandle)) == System.Windows.Forms.DialogResult.OK ? d.FileName : null;
            });
#else
            var filters = NativeFilters();
            string? path = Ui.Send(() => w.ShowSaveFile(title, dir, filters.Length == 0 ? null : filters));
#endif

            if (string.IsNullOrWhiteSpace(path))
                return DialogResult.Cancel;

            if (!string.IsNullOrEmpty(DefaultExt) && string.IsNullOrEmpty(Path.GetExtension(path)))
                path += "." + DefaultExt.TrimStart('.');

            FileName = path;
            return DialogResult.OK;
        }

        private static string SafeFileName(string name)
        {
            var bad = Path.GetInvalidFileNameChars();
            return new string(name.Select(c => bad.Contains(c) ? '_' : c).ToArray());
        }

#if WINDOWS
        private sealed class Owner : System.Windows.Forms.IWin32Window
        {
            public Owner(IntPtr handle) => Handle = handle;
            public IntPtr Handle { get; }
        }
#endif
    }
}

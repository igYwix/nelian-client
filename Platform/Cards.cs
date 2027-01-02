using Nelian.Pages;
using Nelian.Services.LogService;

namespace Nelian.Platform
{
    /// <summary>
    /// Progress, results and errors of the whole launcher, in one place: <see cref="CardsForm"/>, which the shell keeps
    /// above every page (and the splash). Can be called from any thread.
    /// </summary>
    internal static class Cards
    {
        /// <summary>The shell puts the page with this name in its card layer instead of among the launcher's pages.</summary>
        public const string PageId = "cards";

        private static CardsForm? _form;
        private static FormView? _view;

        /// <summary>Once, on the UI thread, when the shell is loaded. Cards shown before the page is there wait in the form.</summary>
        public static async Task CreateAsync()
        {
            try
            {
                _form = new CardsForm();
                _view = new FormView(PageId, _form);
                await _view.LoadAsync();
            }
            catch (Exception ex) { Logger.LogError($"Cards form failed: {ex.Message}"); }
        }

        /// <summary>Shows or changes the card with this id, so a job's progress turns into its result or error in place.</summary>
        /// <param name="state">"info" (text only) and "run" (bar, <paramref name="pct"/> 0-100) stay; "ok", "err" and
        /// "note" (text only) go by themselves.</param>
        public static void Show(string id, string state, string title, string text = "", int pct = 0) =>
            Ui.Post(() => _form?.Show(id, state, title, text, pct));

        /// <summary>The job is over. A result or error its card already shows stays its time.</summary>
        public static void Hide(string id) => Ui.Post(() => _form?.Done(id));

        /// <summary>A message that belongs to no job. The same one again only stays longer.</summary>
        public static void Message(string text, bool ok = false) => Show("msg:" + text, ok ? "ok" : "err", "", text);

        /// <summary>Text only, neither a success nor an error.</summary>
        public static void Note(string title, string text = "") => Show("note:" + title, "note", title, text);
    }
}

using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>
/// A user control the splash shows as a panel growing out of its logo (<see cref="Nelian.Platform.SplashScreen.AskAsync"/>):
/// UpdatePanel, CrashPanel, NoticePanel and SetupPanel.
/// </summary>
internal interface ISheetPanel<T>
{
    /// <summary>Completes when the user is done; the panel then closes.</summary>
    Task<T> Answer { get; }

    /// <summary>The panel now needs this width; its height follows the content.</summary>
    event Action<int>? Resized;

    /// <summary>The panel is fully open: put the focus on its main button.</summary>
    void Opened();

    /// <summary>A key pressed anywhere in the splash; <paramref name="onButton"/>: a button has the focus (it handles Enter itself).</summary>
    void OnKey(string key, bool onButton);
}

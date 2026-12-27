using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>A short question on the splash: title, text and two buttons (another launcher is already open).</summary>
public partial class NoticePanel : ISheetPanel<bool>
{
    private readonly TaskCompletionSource<bool> _answer = new(TaskCreationOptions.RunContinuationsAsynchronously);

    Task<bool> ISheetPanel<bool>.Answer => _answer.Task;
    event Action<int>? ISheetPanel<bool>.Resized { add { } remove { } }

    public void Show(string title, string sub, string text, string yes, string no)
    {
        picLogo.Image = SheetIcons.Logo;
        lblTitle.Text = title;
        lblSub.Text = sub;
        lblText.Text = text;
        btnYes.Text = yes;
        btnNo.Text = no;
    }

    public void Opened() => btnYes.Focus();

    public void OnKey(string key, bool onButton)
    {
        if (key == "Escape") OnNo();
        else if (key == "Enter" && !onButton) OnYes();
    }

    private void OnYes() => _answer.TrySetResult(true);
    private void OnNo() => _answer.TrySetResult(false);
}

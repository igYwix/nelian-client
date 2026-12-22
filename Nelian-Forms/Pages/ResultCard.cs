using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>One Modrinth search result: icon, title, description, author/downloads/loaders, Install.</summary>
public partial class ResultCard
{
    public DiscoverHit Hit { get; private set; } = null!;
    public event Action<ResultCard>? Opened;
    public event Action<ResultCard>? InstallClicked;

    public void Show(DiscoverHit h, string color, string downloadsWord)
    {
        Hit = h;
        lblTitle.Text = h.Title;
        lblDesc.Text = h.Desc.Length > 120 ? h.Desc[..120] + "..." : h.Desc;
        lblMeta.Text = h.Author + "  \u2022  " + h.Downloads.ToString("N0", DiscoverForm.Culture) + " " + downloadsWord
            + (h.Loaders.Length > 0 ? "  \u2022  " + h.Loaders : "");
        DiscoverForm.ShowIcon(picIcon, lblLetter, h.Icon, h.Title, color);
        Click += (_, _) => Opened?.Invoke(this);
    }

    /// <summary>The Install button in one of its states (see DiscoverForm.PaintInstall).</summary>
    public Button InstallButton => btnInstall;

    private void OnOpen() => Opened?.Invoke(this);
    private void OnInstall() => InstallClicked?.Invoke(this);
}

public sealed record DiscoverHit(string Id, string Title, string Desc, string Author, long Downloads, string Icon, string Loaders, bool Installed, bool HasUpdate);

using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>One picture of a Modrinth project's gallery, with its title over the bottom edge.</summary>
public partial class GalleryTile
{
    public event Action? Opened;

    public void Show(string url, string title)
    {
        pic.Image = url;
        lblTitle.Text = title;
        lblTitle.Visible = title.Length > 0;
    }

    private void OnOpen() => Opened?.Invoke();
}

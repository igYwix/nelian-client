using Nelian.Forms;

namespace Nelian.Pages;

/// <summary>One version of a Modrinth project (Versions tab): kind badge, name, loaders/games, date, Install.</summary>
public partial class VersionRow
{
    public DiscoverVersion Version { get; private set; } = null!;
    public event Action<VersionRow>? InstallClicked;

    public void Show(DiscoverVersion v, string kindTip, string info, string meta, string installText)
    {
        Version = v;
        string kind = v.Kind.Length > 0 ? v.Kind : "release";
        lblKind.Text = kind[..1].ToUpperInvariant();
        lblKind.Tooltip = kindTip;
        string c = kind switch { "beta" => "#ffb84d", "alpha" => "#ef6b6b", _ => "#55c878" };
        lblKind.ForeColor = c;
        lblKind.BackColor = c + "24";
        lblName.Text = v.Name.Length > 0 ? v.Name : v.Number;
        lblInfo.Text = info;
        lblInfo.Tooltip = string.Join(", ", v.Games);
        lblMeta.Text = meta;
        btnInstall.Text = installText;
        btnInstall.Tooltip = v.File;
    }

    private void OnInstall() => InstallClicked?.Invoke(this);
}

public sealed record DiscoverVersion(string Id, string Name, string Number, string Kind, string Date, long Downloads, string[] Loaders, string[] Games, string File, long Size);

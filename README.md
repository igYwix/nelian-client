# Nelian Launcher (source)

The C# source of Nelian Launcher: a cross-platform Minecraft launcher built on .NET 8 and
[Photino.NET](https://github.com/tryphotino/photino.NET) (WebView2 on Windows, WKWebView on macOS, WebKitGTK on Linux).
See the [main page](https://github.com/igYwix/nelian-client) for features, downloads and privacy, and
[Information.md](https://github.com/igYwix/nelian-client/blob/main/Information.md) for how it works.

Since 8.1.42 every page and the log window are built with [Nelian.Forms](https://github.com/igYwix/Nelian.Forms), our
open-source C# UI framework. The older source (8.1.41) is in this branch's history.

| Folder | What |
|---|---|
| `Pages/` | The pages: `*.pui.json` (layout) + `*.cs` (code). They open in the designer of [Cheren's IDE](https://github.com/igYwix/Cherens-IDE) |
| `Platform/` | Window, shell, local server, client bridge, OS-specific paths, Microsoft sign-in |
| `Services/` | Updates, Java, Modrinth, Discord, Quick Join, offline launch, page backends |
| `Api/` | Nelian Client 1.8.9 / 1.21 and Modrinth APIs |
| `Thread/`, `UserControls/` | Page switching, splash, log viewer |
| `packages/` | The Nelian.Forms package the project uses (it is not on nuget.org yet) |

## Building

Requires the [.NET 8 SDK](https://dotnet.microsoft.com/download/dotnet/8.0).

```bash
# Windows
dotnet publish -c Release -f net8.0-windows10.0.19041.0 -r win-x64 --self-contained true

# macOS (osx-arm64 or osx-x64)
dotnet publish -c Release -f net8.0 -r osx-arm64

# Linux (linux-x64 or linux-arm64)
dotnet publish -c Release -f net8.0 -r linux-x64
```

Self-compiled builds are used entirely at your own risk. Official builds are on the
[releases page](https://github.com/igYwix/nelian-client/releases).

## License

[PolyForm Noncommercial License 1.0.0](./LICENSE). Third-party components: [NOTICE](./NOTICE).
Artwork: [Resources/LICENSE](./Resources/LICENSE).

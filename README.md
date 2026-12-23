<div align="center">

# Nelian

**A fast, clean Minecraft client and launcher, made for players.**

No ads. No paid features. No bloat.

[Website](https://nelianclient.com) · [Download](#download) · [Releases](https://github.com/igYwix/nelian-client/releases) · [Changelog](./CHANGELOG.md) · [How it works](./Information.md) · [License](#license)

![Minecraft 1.8.9](https://img.shields.io/badge/Minecraft-1.8.9-3c8527)
![Minecraft 1.21](https://img.shields.io/badge/Minecraft-1.21.11-3c8527)
![Platforms](https://img.shields.io/badge/platforms-Windows%20%7C%20macOS%20%7C%20Linux-blue)
![License](https://img.shields.io/badge/license-PolyForm%20Noncommercial%201.0.0-blue)

</div>

---

## Overview

Nelian is a family of products that work together:

| Product | What it does | Built with |
|---|---|---|
| **Nelian Launcher** | Launches Nelian Client, vanilla Minecraft and modded instances. Manages accounts, skins, Modrinth content and wallpapers. | C# / .NET 8, Photino.NET |
| **Nelian Client 1.8.9** | The main PvP client: dozens of built-in mods, a customizable HUD, cosmetics and a clean, modern menu. | Java 8, MCP 1.8.9 + OptiFine |
| **Nelian Client 1.21** | The same experience on modern Minecraft, with the Celeritas renderer for performance. | Java 21, MCP-Reborn 1.21.11 |
| **Nelian Setup** | Installs, updates, repairs and removes the launcher.| C# / .NET 8, Avalonia |

Every feature has a reason to exist. If it doesn't make Minecraft faster, more comfortable or more fun, it doesn't belong in Nelian.

## Features

### Launcher
- **Native and lightweight.** Uses the web view the operating system already has (WebView2, WKWebView, WebKitGTK) instead of shipping its own browser engine.
- **One launcher for everything.** Nelian Client 1.8.9 and 1.21, vanilla releases, and Fabric, Forge and NeoForge instances.
- **Modrinth built in.** Browse and install mods, resource packs, shaders and modpacks; import and export `.mrpack` files.
- **Accounts.** Microsoft accounts and offline profiles, shared with the client. Sign in once, switch accounts in game.
- **Skins.** Change and preview your skin without leaving the launcher.
- **Quick Join.** Pin up to five servers to the home screen and join with one click.
- **Personalization.** Video and image wallpapers, accent colors, themes, blur and transparency controls, and a Performance Mode for older hardware.
- **Works offline.** Installed versions start without an internet connection.
- **Discord Rich Presence**, a guided first-time setup, and updates that only download the files that changed.

### Client
- **Dozens of mods** in one menu: PvP and HUD tools, visual tweaks, camera options, world settings and dedicated optimizations.
- **HUD editor.** Move and scale every widget, with an optional glass style.
- **Performance.** Background FPS limit, chunk update limit, render distance limits for entities and tile entities, particle limit. On 1.21, the Celeritas renderer.
- **Cosmetics** visible to other Nelian players, with full control over what you share (Network tab).
- **In-game account manager**, screenshot previews with copy/open buttons, Nick Hider, configurable key shortcuts and more.

See the [changelog](./CHANGELOG.md) for recent additions.

## Download

The recommended way to install Nelian is **Nelian Setup**. It installs the launcher for your user account, creates shortcuts and keeps everything up to date.

| Platform | Download | Install location |
|---|---|---|
| Windows 10/11 (x64) | [NelianSetup-win-x64.exe](https://github.com/igYwix/nelian-client/releases/download/launcher-latest/NelianSetup-win-x64.exe) | `%LocalAppData%\Programs\Nelian` |
| macOS (Apple Silicon) | [NelianSetup-osx-arm64.zip](https://github.com/igYwix/nelian-client/releases/download/launcher-latest/NelianSetup-osx-arm64.zip) | `/Applications/Nelian.app` |
| macOS (Intel) | [NelianSetup-osx-x64.zip](https://github.com/igYwix/nelian-client/releases/download/launcher-latest/NelianSetup-osx-x64.zip) | `/Applications/Nelian.app` |
| Linux (x64) | [NelianSetup-linux-x64.tar.gz](https://github.com/igYwix/nelian-client/releases/download/launcher-latest/NelianSetup-linux-x64.tar.gz) | `~/.local/share/Nelian` |
| Linux (arm64) | [NelianSetup-linux-arm64.tar.gz](https://github.com/igYwix/nelian-client/releases/download/launcher-latest/NelianSetup-linux-arm64.tar.gz) | `~/.local/share/Nelian` |

> [!NOTE]
> Windows is the primary platform. macOS and Linux builds are available but still in early testing.

Java, the client and the game files are downloaded automatically on first launch. Nothing is written outside your user folder.

## Privacy

A launcher asks for your trust, so here is exactly what Nelian does with your data.

- **Your accounts stay on your device.** Microsoft and offline accounts are stored locally and are only sent to Microsoft's and Mojang's own services, like any normal login.
- **No analytics, no tracking, no ads.**
- **NelianGuard has been removed** from all Nelian products.
- **The launcher and the client talk only over `localhost`**, protected by a key that only the two of them know.

Nelian connects to these services, and only for the reasons listed:

| Service | Why |
|---|---|
| Microsoft / Mojang | Sign-in, game files, skins |
| GitHub (this repository) | Launcher and client updates |
| nelianclient.com | The changelog shown in the launcher (what's new in each update) |
| Adoptium | Downloading the Java runtime |
| Modrinth, Fabric, Forge, NeoForge | Only when you browse or install mods and instances |
| mc-heads.net | Player heads in the account list and Discord status (receives your UUID) |
| Nelian badge service | Showing your Nelian badge and cosmetics to other players. Can be turned off in the client's **Network** tab. |

## Repository layout

Each product has its own branch. Builds are published as [releases](https://github.com/igYwix/nelian-client/releases), which the launcher and Nelian Setup update from.

| Branch | Contents |
|---|---|
| [`main`](https://github.com/igYwix/nelian-client/tree/main) | This page, changelog, license |
| [`launcher`](https://github.com/igYwix/nelian-client/tree/launcher) | Nelian Launcher source (C#) |
| [`setup`](https://github.com/igYwix/nelian-client/tree/setup) | Nelian Setup source (C#, Avalonia): installer, updater, uninstaller |
| [`client-1.8.9`](https://github.com/igYwix/nelian-client/tree/client-1.8.9) | Nelian Client 1.8.9 source, as Gradle patches on MCP + OptiFine |
| [`client-1.21`](https://github.com/igYwix/nelian-client/tree/client-1.21) | Nelian Client 1.21 source, as patches on MCP-Reborn, plus the Celeritas renderer |

| Release | Assets |
|---|---|
| `launcher-latest` | Nelian Setup installers, launcher packages and manifests for every platform |
| `client-1.8.9-latest` | `Nelian-overlay.jar` and its SHA-256 (`Overlay.hash`) |
| `client-1.21-latest` | `Nelian-overlay.jar`, `celeritas.jar` and their SHA-256 hashes |

`Nelian-overlay.jar` holds Nelian's own files and patches; the launcher (8.2 and newer) applies them on your computer to the Minecraft files you have or downloads from Mojang. `Nelian.jar` and `Client.hash` are for launchers older than 8.2 and will be removed.

Minecraft, OptiFine and third-party library code are **not** included. The client branches contain only Nelian's own code and diffs against the decompiled game; Gradle downloads the base and applies them.

## Building from source

### Launcher

Requires the [.NET 8 SDK](https://dotnet.microsoft.com/download/dotnet/8.0).

```bash
git clone -b launcher https://github.com/igYwix/nelian-client.git nelian-launcher
cd nelian-launcher

# Windows
dotnet publish -c Release -f net8.0-windows10.0.19041.0 -r win-x64 --self-contained true

# macOS (osx-arm64 or osx-x64)
dotnet publish -c Release -f net8.0 -r osx-arm64

# Linux
dotnet publish -c Release -f net8.0 -r linux-x64
```

### Nelian Setup

Requires the [.NET 8 SDK](https://dotnet.microsoft.com/download/dotnet/8.0). Produces one self-contained executable.

```bash
git clone -b setup https://github.com/igYwix/nelian-client.git nelian-setup
cd nelian-setup

dotnet publish -c Release -r win-x64      # Windows
dotnet publish -c Release -r osx-arm64    # macOS (or osx-x64)
dotnet publish -c Release -r linux-x64    # Linux (or linux-arm64)
```

### Client 1.8.9

Requires JDK 17+ to run Gradle. A JDK 8 toolchain is downloaded automatically if missing.

```bash
git clone -b client-1.8.9 https://github.com/igYwix/nelian-client.git nelian-client-1.8.9
cd nelian-client-1.8.9
./gradlew setup       # download the base and apply patches -> work/
./gradlew build       # build/libs/Nelian.jar
./gradlew runClient   # start the game for development
```

### Client 1.21

Requires JDK 21.

```bash
git clone -b client-1.21 https://github.com/igYwix/nelian-client.git nelian-client-1.21
```

See [`PORTING.md`](https://github.com/igYwix/nelian-client/blob/client-1.21/PORTING.md) on that branch for setup, build and patch tooling.

> [!IMPORTANT]
> Self-compiled builds are used entirely at your own risk. Official releases are distributed only through Nelian Setup and this repository.

## Credits

Nelian builds on the work of these projects. Third-party code keeps its own license; see [NOTICE](./NOTICE).

- [CmlLib.Core](https://github.com/CmlLib/CmlLib.Core) and [CmlLib.Core.Auth.Microsoft](https://github.com/CmlLib/CmlLib.Core.Auth.Microsoft): launching and Microsoft sign-in
- [Photino.NET](https://github.com/tryphotino/photino.NET): launcher window and web view
- [Avalonia](https://github.com/AvaloniaUI/Avalonia): Nelian Setup
- [OptiFine](https://optifine.net) and MCP: the 1.8.9 client base
- [MCP-Reborn](https://github.com/Hexeption/MCP-Reborn): the 1.21 client base
- [Celeritas](https://git.taumc.org/embeddedt/celeritas) (Embeddium / Sodium 0.5, Oculus): the 1.21 renderer, LGPL-3.0
- [Hyperium](https://github.com/HyperiumClient/Hyperium): cosmetic models, LGPL-3.0

## License

The original code written for Nelian in this repository is licensed under the **[PolyForm Noncommercial License 1.0.0](./LICENSE)**.

- You may use, study, modify and redistribute it **for noncommercial purposes only**.
- Commercial use is not permitted.
- Redistributed copies must include the license and this notice: `Copyright (c) 2026 Nelian / Ywix`

Components under other licenses (Celeritas and the Hyperium cosmetic code, both LGPL-3.0) are listed in [NOTICE](./NOTICE) and keep their own terms.

The software is provided **as is**, without warranty of any kind. To the extent permitted by law, the licensor is not liable for any damages arising from its use. Full text: <https://polyformproject.org/licenses/noncommercial/1.0.0>

## Disclaimer

Minecraft is a trademark of Mojang Studios. Nelian is an independent project and is not affiliated with, endorsed by or sponsored by Mojang Studios or Microsoft.

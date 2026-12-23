# Nelian Setup (source)

The C# source of Nelian Setup: installs, updates, repairs and removes Nelian Launcher on Windows, macOS and Linux.
Native UI with [Avalonia](https://github.com/AvaloniaUI/Avalonia) and its Fluent theme (no web view). It follows the
system's light/dark theme and accent color, and uses Mica on Windows 11.
See the [main page](https://github.com/igYwix/nelian-client) for features, downloads and privacy.

| Path | What |
|---|---|
| `Program.cs` | Command line, startup, elevation |
| `Core/Engine.cs` | Install, update (only changed files, by SHA-1 from the manifest) and uninstall |
| `Core/Sources.cs` | Release URLs (`launcher-latest` on this repository) |
| `Core/Integration.cs` | Shortcuts, Windows "Apps" entry, macOS `.app` bundle, Linux `.desktop` file |
| `Core/Host.cs` | Platform helpers (processes, folders, starting the launcher) |
| `UI/MainWindow.cs`, `Strings.cs` | Window and translations |
| `Assets/legal/`, `tools/legal.py` | Terms of Use and Privacy Policy shown before installing, and the script that copies them from the website source |

## Install locations

No administrator rights are needed.

| Platform | Location |
|---|---|
| Windows | `%LocalAppData%\Programs\Nelian`, Start menu / desktop shortcuts, entry in Settings → Apps |
| macOS | `/Applications/Nelian.app` (or `~/Applications` if not writable), ad-hoc signed |
| Linux | `~/.local/share/Nelian`, `.desktop` file and icon |

A copy of Setup is kept in the launcher folder (`Updater.exe` on Windows, the name older launchers look for;
`NelianSetup` on macOS and Linux). The launcher starts it with `--update` when a new version is available.

## Command line

```
(none)                                     install, or the maintenance page when Nelian is installed
--update --dir D [--wait PID] [--no-launch]  update D, then start the launcher again
--maintain [--dir D]                       update / repair / uninstall page
--uninstall [--dir D] [--quiet]
--install --dir D [--desktop] [--menu]     install without the first pages (used after elevation)
--lang tr|en                               language, instead of the system's
```

## Building

Requires the [.NET 8 SDK](https://dotnet.microsoft.com/download/dotnet/8.0). The result is one self-contained,
trimmed executable (`NelianSetup` / `NelianSetup.exe`).

```bash
dotnet publish -c Release -r win-x64      # Windows
dotnet publish -c Release -r osx-arm64    # macOS (or osx-x64)
dotnet publish -c Release -r linux-x64    # Linux (or linux-arm64)
```

macOS builds made outside macOS are unsigned; sign `NelianSetup.app` (`codesign -s -`) before running it on Apple Silicon.

Self-compiled builds are used entirely at your own risk. Official builds are on the
[releases page](https://github.com/igYwix/nelian-client/releases).

## License

[PolyForm Noncommercial License 1.0.0](./LICENSE). Third-party components: [NOTICE](./NOTICE).

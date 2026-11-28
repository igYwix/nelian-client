# How Nelian Launcher Works

Nelian Launcher is written in C# and runs on Windows, macOS and Linux. The backend is native .NET, the interface is HTML, CSS and JavaScript. The idea is simple: keep things fast, clean, and easy to use without making users deal with unnecessary setup.

Nelian is completely free to use and contains no ads. No annoying promotions, no paid features hiding behind a button, and no unnecessary bloat. Just a launcher that does what it's supposed to do.

There's a lot going on behind that simple interface. Not that it needs to show off or anything.

If you use any of these ideas or parts of this architecture in your own project, please give credit.

## UI and Rendering

Nelian uses Photino.NET to show its interface. Photino opens a native window and puts the web view the operating system already has inside it: WebView2 on Windows, WKWebView on macOS and WebKitGTK on Linux.

It doesn't bundle its own browser engine. There's no reason to bring an entire browser along just to display a UI. Right, Electron?

The whole launcher is a single window. A small shell draws the floating top bar, the splash screen, the back button, prompts and notifications, and every screen (home, accounts, Modrinth, skins) lives inside it as its own page. Pages are served by a tiny local server that only answers on `localhost` and only hands out the launcher's own files.

The frontend and backend talk through a message bridge. The pages were written for WebView2, so the bridge speaks the same language on every platform and the pages didn't have to change.

On Windows the system title bar is gone; the launcher draws its own, and resizing, window snapping and the shadow still work like a normal window.

## .NET Runtime

Nelian comes with its own .NET 8 runtime, so users don't need to install it separately.

This makes installation much easier and avoids unnecessary setup steps. The trade-off is a larger download, but at least everything is ready to go from the start.

## Installing and Updating: Nelian Setup

Nelian Setup installs, updates, repairs and removes the launcher. It's a small native app (no web view) that follows the system's light/dark theme.

Nothing needs administrator rights. On Windows the launcher goes to `%LocalAppData%\Programs\Nelian`, with Start menu and desktop shortcuts and an entry under Apps. On macOS it becomes `Nelian.app` in Applications, on Linux it goes to `~/.local/share/Nelian` with a menu entry. Java, the client and everything else Nelian downloads live in the user's own data folder too. No more UAC prompt every time you open the launcher.

Updates only download what changed. Each release has a manifest with a hash for every file; Setup compares them with what's installed, replaces only the files that differ and removes the ones that are gone. If a file is in use on Windows, it's moved out of the way instead of failing the update.

## Startup

When Nelian starts, it checks that the required components are available and up to date before continuing.

This includes the Java 21 runtime, launcher updates and the client files. The client is checked against a SHA-256 hash; if something is missing or doesn't match, the launcher downloads it again.

These checks help prevent outdated or incomplete files from causing problems later.

## Screen Transitions

Switching between screens should feel smooth, not like the launcher is struggling to keep up.

Pages stay loaded after you've opened them once, so going back is instant. When you switch, the new page shows up right away while the old one finishes its closing animation and fades out on top. Hidden pages are told they're hidden, so they stop animating in the background.

It's a small detail, but it helps the whole thing feel more polished.

## Accounts and Authentication

Nelian supports Microsoft accounts and offline profiles.

Microsoft sign-in opens a login window on Windows. On macOS and Linux you get a short code to enter at microsoft.com/link. When a valid session is already saved, the launcher reuses it instead of asking you to log in again. If there's no usable Microsoft session but exactly one offline profile, it selects that one automatically.

The launcher and the client share the same account list. You can add, switch or remove a Microsoft account from inside the game, and the client asks the running launcher to do it, so the two never overwrite each other's changes. Requests between them go over `localhost` and need a secret key that only the launcher and the client know.

Account management is kept separate from the interface, making it easier to maintain and expand without turning the entire launcher into one giant mess.

Because nobody wants that.

## Launching Minecraft

When you click Play, Nelian prepares the game and starts the client with a one-time launch ticket.

The ticket belongs to that exact game process. When the client starts, it sends the ticket, the player name, its own process ID and a random challenge back to the launcher. The launcher only accepts a ticket that hasn't been used, is less than five minutes old and matches that player and process, then answers with a signature the client can verify. If any of that fails, the client closes before its window even opens.

It's not unbreakable, and it isn't meant to be. Its job is to stop the client from being started casually outside the launcher.

## NelianGuard

NelianGuard, the Windows-only anti-cheat and integrity check, is no longer loaded by the client in this version. It depended on a Windows DLL, and the client now runs on macOS and Linux as well.

## Skin Manager

Nelian includes a dedicated skin management system that communicates with Minecraft's skin services when needed.

It supports authenticated requests, skin uploads, and different player model variants. Saved skin information is also stored locally, allowing the launcher to keep track of custom profiles.

Everything stays organized instead of having skin-related code scattered throughout the entire project.

## Modrinth Integration

Nelian connects to Modrinth's official API to display mods and modpacks directly in the launcher.

It also supports Fabric metadata, allowing the launcher to prepare the required profiles and launch configurations for modded Minecraft.

The goal is to make finding and setting up content easier without forcing users to handle every step manually.

## I don't have the time read all that bracacho

 I got you :D

Nelian Launcher focuses on a few simple things: a clean interface, easy setup, no admin rights, small updates, and a reliable connection between the launcher and the client. It runs on Windows, macOS and Linux.

It's completely free, has no ads, and isn't built around pushing unnecessary extras onto its users. The goal is to keep the experience simple and let people enjoy Minecraft without getting in their way.

The frontend handles the visuals, C# takes care of the underlying logic, and Nelian Setup keeps everything installed and up to date.

There's still room to improve, obviously. But that's part of building software.

And yes, there's a surprising amount of work behind that little Play button. Don't get the wrong idea, though. I'm not bragging.

## Nelian Client v4.7.6 - Changelog (2026-11-23)


 # New

 - Auto GG: you can now write your own message (gear on the Auto GG card). It has to contain "gg"
   as a word of its own: "gg wp", "GG!" and "good game, gg." work, "xgg" or "ggx" don't.
   Messages can't start with "/" and are at most 100 characters.
 - New "Network" tab in the mod menu (above Edit HUD) with the Badge & Cosmetic Manager, on by default.
   Turn it off and nothing about you is sent to Nelian: other players stop seeing your Nelian badge and
   cosmetics right away, and your cosmetics are shown only to you. You still see other Nelian players.
 - Search in the mod menu now looks through every tab (Mods, Optimizations, Camera, Network).
   Clicking a tab clears the search.
 - 1.21: Cape Physics now works, with the same cloth cape as 1.8.9.

 # Fixes

 - 1.8.9: with Nelian Font on, hidden characters that servers like Hypixel put in the scoreboard
   (emoji and other invisible symbols) no longer show up as boxes.


---
## Nelian Client v4.7.2 - Changelog (2026-11-18)


 # New

 - 12 new mods:
   - Block Overlay: outline and fill the block you are looking at (color, outline width, fill, rainbow).
   - Left Hand: hold your item and arm on the left side.
   - Atmosphere: client side weather, fog distance and sky tint.
   - Hit Color: change the red flash on entities you hit (any color or rainbow).
   - Item Physics: dropped items lie flat on the ground instead of floating.
   - Particles: more crit and sharpness particles when you hit (multiplier, always crits / always sharpness).
   - Overlay Tweaks: lower and more transparent fire, hide the pumpkin and water overlays.
   - 1.7 Animations: block hitting, swinging while eating or using a bow, 1.7 rod position, red armor on hit and the 1.7 third person blocking pose. Only your own view changes; nothing extra is sent to the server.
   - Shiny Pots: stronger potion glint in the potion's own color.
   - FOV Mod: keeps your FOV steady with sprint, speed, slowness and flying; bow zoom can be kept or turned off.
   - 2D Items: dropped items face you as flat sprites instead of spinning.
   - TNT Timer: seconds left until lit TNT explodes, shown above it in your Nametags style.
 - 4 new optimizations:
   - Background FPS (on by default): lower FPS while the game is in the background or minimized.
   - Chunk Update Limit: spreads chunk rebuilds over time for smoother frames when loading new areas.
   - Render Distance Limits: skips far away mobs, signs, skulls and banners (players can be included too).
   - Particle Limit: caps how many particles exist at once (explosions, potions).
 - "Reduce Motion" is now two mods in the Camera tab: No Hurt Cam and Reduce Bobbing. Your old settings carry over.
 - New "World" filter in the mod menu: Time Changer, Full Bright, Atmosphere, Item Physics, Particles and 2D Items.
 - Every mod now has its own icon in the mod menu.
 - Time Changer: 5 new skies (Storm, Galaxy, Clouds, Eclipse, Planet). Every sky has its own color names and three sliders of its own, each sky remembers its settings, and there is a reset button.
 - Crosshair settings: the preview now shows the real game view behind the crosshair (or the title panorama when no world is loaded).
 - Redesigned color picker: color square with hue and opacity bars, hex value and preset swatches.


 # Bugfixes

 - Motion Blur no longer leaves a faint permanent trail on the screen.
 - The cape no longer twists into the body on the inventory character preview when Cape Physics is on.
 - Starting the game in fullscreen now also uses borderless fullscreen on Windows; the taskbar no longer stays on top of the game.


---
## Nelian Launcher - v8.1.3 Changelog

### New Features & Enhancements

- **Global Modrinth & Launch Status Banner:** Replaced the center screen launch info card with an integrated top banner. Active Modrinth downloads and launcher updates can now be monitored directly from the top status bar across all pages.

- **UI Loading Flow:** The launcher now initializes and loads UI elements prior to performing update checks, ensuring faster visual startup times.

- **Account Manager & Card Enhancements:** Updated the Account Manager to display online player usernames instead of raw UUIDs. The account card on the main screen now explicitly indicates your account type (`Microsoft` or `Offline`).

- **Logger & LogViewer Upgrades:** Implemented historical logging in the core Logger engine and updated the LogViewer interface to inspect past log histories.

- **System & Core Optimizations:** Conducted major performance optimizations across `Java Util`, `LanguageManager`, `Mrpack Installer`, and the initial Splash loading sequence.

- **Updated Greeting Messages:** Refreshed the main dashboard greeting messages.

### Bug Fixes

- **Modrinth Version Selection:** Fixed an issue on the Modrinth Search Page where modpacks ignored the user-selected version and defaulted to installing the latest release.

- **Windows Compatibility Fix:** Resolved an issue causing the launcher to freeze or crash on older Windows operating systems.

- **LogView Path Fix:** Fixed a file path mapping issue where LogView opened incorrect log files.
---
## Nelian Launcher - v8.1.2 Changelog

### New Features & Enhancements

* **GPU Acceleration Option:** Added a setting for GPU Acceleration, which is enabled by default. When active, interface rendering and graphical processing are offloaded to the graphics card (GPU) instead of the CPU, providing a significantly smoother UI experience while reducing system processor load.

* **Performance Mode Option:** Added a dedicated mode designed for low-end hardware. When enabled, it disables the features that drains the resources; such as main screen skin rendering, background blur effects, and heavy UI animations to maximize system responsiveness.

* **Custom Wallpaper Support:** You can now fully personalize your main launcher screen background with static image formats (`PNG`, `JPEG`, `WEBP`) as well as animated video backgrounds (`MP4`).

* **Dynamic Color Adaptation:** UI elements, accents, and text colors now automatically adjust their color shades to match the dominant colors of your selected background image or video.

* **LanguageManager Optimization:** Rewrote and optimized the language management core, improving language switching speed and lowering overall memory consumption.

### Bug Fixes

* **Modrinth Category Issue:** Resolved an issue where categories in the Modrinth mod loader failed to display or load content properly.

* **Localization Fix:** Fixed an issue where specific UI text strings remained stuck in English regardless of the selected language.

## Nelian Client - v4.6.1 Changelog

### New Features

* **Re-imagined Cape Physics (Verlet Integration):** Cape physics have been completely rebuilt from scratch utilizing an optimized, real Verlet integration physics engine. Capes now respond to movement with natural, smooth, and realistic motion dynamics while delivering significantly better performance and lower CPU utilization.


---
## Nelian Launcher - v8.1.1 Changelog


 # New
 
 - You can resize the Launcher now.
 - Added Blur Effects to the cards on Main Page.
 - Added a warning to the info page on settings.
 - Re-designed top bar.
 - Added minimize & maximize buttons.
 - Automatically remembers the size you last set.
 - Optimized Update and Java checks.
 - Added a wallpaper art by 7csx for the UI.

 # Bugfixes
 

 - Main Thread not responding while checking updates.

## Nelian Client - v4.6.1 Changelog

 # Bugfixes

- Fixed NetClientManager returning null on a busy Hypixel Server.
- Re-imagined Cape Simulation with a 3D verlet system.

---


## Nelian Launcher - v8.1 Changelog


 # New
 

 - Added Skin Manager
 - Added a walking and welcoming animation on the main menu for Microsoft Users.
 - Added tutorial for every UI element. 
 - Added a button that replays the tutorial.
 - Removed the searchbox from top.
 - Now you can click to cards for changing the settings easier.
 - Every button thats in the Main Page is on a flying dock now.
 - Buttons thats been disabled while the game is running is now hidden.
 - Adjusted the animations for UI elements
 - Removed all the Winforms files.
 - Removed the section BETA.
 - Session between Nelian Client & Nelian Launcher is now more secure. 

 # Bugfixes
 

 - Fixed filtering on Modrinth Search Page.
 - Fixed security problems.

## Nelian Client - v4.6 Changelog

 # Bugfixes

- Fixed game crashing with vbos on.
- Fixed game flashing after toggling fast render.
- Fixed the nametag not following the camera on freelook.
- Hud items location not being  the same on fullscreen and windowed.
- Fixed BadgeManager not working properly.

 # New

- Re-designed splash.
- Added Async fast language change.
- Added Async fast resourcepack reloading.
- Added a searchbox to the Nelian Overlay.
- Added Cosmetics as wings and hats.
- Added resourcepack HUD mod.
- Added Server IP HUD mod.
- Added  Resources HUD  mod.
- Added Media Player HUD mod.
- Changed Hud Editors resize and location system.
- Added  tabs for the Mod Overlay Menu.
- Added Motion Blur mod.
- Added custom Crosshairs.
- Added Armor HUD mod.
- NelianGuard now shows a notification first and saves your files incase of an force close moment.
- Added Scoreboard HUD mod.
- Added TAB List HUD mod.
- Added Effects HUD mod.


---
## Nelian Launcher - v8.0.9 Changelog

> [!WARNING]
> **This project uses Webview2 to load its HTML based UI's and stops rendering when the application is not in use or when its in the background.** 

 # New

 - All pages now support HTML based UI.
 - Version selection is now on Main Screen.
 - Log Manager button doesn't lock anymore.

 # Bugfixes

 - Installations and game launch cancelling when the launcher is not focused.
 - Loading text not being centered.
 - Launcher installing Java 21 for Nelian Client but launching with Java 8.
 - Fixed Changelog formatting on Settings page.
 - Instances page failing to detect game closing.
 - Fixed the black screen for half a second when opening the Modrinth Page.
 - Instances page not showing any information about game.
 - Fixed mrpack installations failing for no reason.
 - Fixed NelianGuard not initializing.

---

## Nelian Launcher - v8.0.8 Changelog


 # Bugfixes

 - Reduced CPU and GPU usage during animations and while the launcher is in the background.

---

## Nelian Launcher - v8.0.7 Changelog


 # Bugfixes

 - Reduced CPU and GPU usage during animations and while the launcher is in the background.
 - Removed unnecessary background rendering and blur effects that were being created and not rendering.
 - Fixed major performance issues on UI, idle CPU usage dropped from 17 percent to 2 percent.
 - Removed unnecessary background rendering and blur effects.



---

## Nelian Launcher - v8.0.6 Changelog


 # New
 - Modrinth pages now support HTML based UI.

 - Added the particule effect on the new HTML based UI.

 - Added 2 new warnings about game performance & security.

 - Removed navigation bar when HTML based UI is selected.

 - Caching & setting up UI's before switching.

 # Bugfixes

 -  Fixed a blackscreen showing up before the UI screens on HTML based UI.

 - Fixed transition animations overlapping.

 - Fixed transition animations not syncing.

 - Fixed performance issues.

 - Fixed Java installation overlapping while installing an update.

 - Added animations to the settings page.

 - Fixed Nelian Session failing for no reason.




---


## Nelian Launcher - v8.0.5 Changelog

 # Bugfixes

 - Launcher sending wrong information to web API's.
 
 - Fixed Blur glitching on the HTML based UI system. 

 - Fixed Changelog not Found problem.


 # Added
 - Added an back animation when switching to Account Manager.

 - Re-designed the UI elements on the new HTML based UI system.

 - Added more animations for the settings page.

 - Added smooth cournered selection boxes to the settings page.

 - Added rare and random welcome messages.



---

## Nelian Launcher - v8.0.4 Changelog

 # Bugfixes

- Fixed the screen flickering issue during view transitions.

- Fixed Launcher sending wrong version type to web api's.

- Fixed Changelog not Found error.

- Fixed overlapping on Settings Page.

- Fixed missing language keys.

- Fixed picture caching problem.

- Resolved the bug where the launcher tried to install updates on every startup and threw an invalid update error.



 # BETA!!

- Added a new HTML based UI system.

**Information**: This new system enables richer UI enhancements, smoother animations, and much more! If you prefer the old classic WinForms look, you can easily switch back via the settings.


---
# Nelian Client 1.21.11 port

This folder is MCP-Reborn's `1.21` branch, which targets Minecraft **1.21.11** with Mojang's official mappings and JDK 21. The 1.8.9 client (`../Client`) is untouched.

## Layout

| Path | What |
|---|---|
| `src/main/java` | Decompiled Minecraft 1.21.11 from `gradlew setup`, plus the Nelian hooks listed below. Don't commit or publish it (MCP licence). |
| `src/nelian/java/client/Nelian` | Nelian's own code. Same package as in 1.8.9. Added to the main source set in `build.gradle`, so a new `setup` never deletes it. |
| `src/nelian/resources` | Nelian assets under `assets/minecraft/` (logo `textures/nelian/logo.png`, mod icons `nelian/icons/`). |
| `patches/` | The hooks as one unified diff per Minecraft file, against the pristine decompile (`tools/nelian_patches.py`, see below). Same licence caveat as `src/main/java`: the diffs carry a few lines of context. |
| `tools/nelian_patches.py` | `make` / `check` / `apply` / `hooks` for `patches/`. |
| `run/` | Dev game folder. `run/appdata` stands in for `%APPDATA%` in dev runs, so tests never touch the real `.minecraft/optionsnl.txt`. |

## Commands (JDK 21)

```bash
export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-21.0.13.1+2"   # Gradle finds the JDK 21 toolchain by itself
./gradlew setup        # once: download + decompile into src/main/java (~1.2 GB assets)
./gradlew compileJava
./gradlew runclient    # starts with --betaenv (no launcher check)
NELIAN_DEV_SCREEN=accounts ./gradlew runclient   # dev only: open accounts|mods|hud|options|video|cps|keystrokes|crosshair|nametags|betterchat|timechanger|chat|pause|multiplayer|worlds|disconnected|cosmetics right after loading
NELIAN_DEV_TAB=1 ./gradlew runclient -Pworld="New World"   # dev only: holds the player list key
NELIAN_DEV_VIEW=front ./gradlew runclient -Pworld="New World"   # dev only: third person once in the world
./gradlew runclient -Pworld="New World"          # join that singleplayer world right away
NELIAN_DEV_COMMANDS='give @a potion[potion_contents={potion:"minecraft:swiftness"}];summon tnt 0 80 0' ./gradlew runclient -Pworld="New World"   # dev only: server commands once in the world
./gradlew runclient -Pjdk=25    # no JDK 21 installed: build and run with JDK 25 (classes stay Java 21)
```

The test game window is also titled "Nelian Client", like the 1.8.9 client. To stop a test run, only stop java processes whose command line contains `Client-1.21`, never "the newest Nelian window".

## Build and launcher

```bash
bash tools/build-client-1.21.sh        # build + ProGuard -> Nelian Source Files/1.21/output_obfuscated (Nelian-overlay.jar, mapping.txt, Overlay.hash; see "Client paketleri" in ../CLAUDE.md)
./gradlew runNelianJar                  # smoke test of the obfuscated jar with the dev libraries (-PnelianJar=... for another jar)
NELIAN_DEV_SHOT=200 ./gradlew runclient # dev only: one screenshot (the game's own F2 code) into run/screenshots after 200 ticks
```

- `nelianJar` = what `installClient` builds (classes + `client-extra.jar` assets/data); ProGuard renames only `client.Nelian` (`tools/proguard-1.21.pro`), Minecraft keeps its names. Tested: the obfuscated jar runs.
- Launcher side (`Lite Launcher`): Nelian version picker (1.21 / 1.8.9), `Api/NelianAPI/Nelian121.cs` (download + SHA-256 check from `Updates/Client/1.21/`, CmlLib installs 1.21.11, a per-launch version inheriting it runs the Nelian jar; own game folder `Microsoft/Game/Nelian/minecraft-1.21`, seeded from `.minecraft/options.txt` and `servers.dat`). Tested with a console harness doing the same CmlLib steps: the game starts to the Nelian main menu. Not tested: clicking Launch in the real launcher, and the download (the jar is not on GitLab yet).
- Push: `nelian-push` skill, `push.sh client121` (only when the user says so).

## Porting to another Minecraft version

All Nelian edits to Minecraft's own code are kept as patches against the untouched decompile, so a new version starts from the patches instead of from memory:

```bash
python tools/nelian_patches.py make     # after changing any hook: rewrite patches/ (one .patch per file)
python tools/nelian_patches.py check    # are patches/ up to date with src/main/java?
python tools/nelian_patches.py hooks    # every call into client.Nelian, file:line (118 today, in 58 files)
python tools/nelian_patches.py apply    # pristine decompile + patches/ -> src/main/java (failed hunks -> *.rej)
```

For a new version: clone MCP-Reborn's branch for it and run `./gradlew setup`; copy `src/nelian`, `tools`, `patches` and the Nelian blocks of `build.gradle` (source set, `-Pjdk`, run task settings); run `apply` and fix the `.rej` hunks by hand (renamed methods); compile and fix `src/nelian` against the new APIs; run `make` again. Checked: `apply` onto a fresh copy reproduces all 58 patched files exactly.

Where version changes hit `src/nelian` (most code is plain Java and needs nothing):
- GUI drawing: `gui/Draw`, `gui/Icons`, `gui/MenuStyle`, `gui/MenuBackground` (everything Nelian draws goes through these).
- Render pipelines and shaders: `mods/MotionBlur`, `Render/NelianSky`, `RenderPipelines.NELIAN_*` patches, `shaders/core/nelian_*`.
- Entity/world rendering: `Render/NametagRenderer`, `Render/HitboxRenderer`, `Render/OcclusionCuller`, `mods/BlockOverlay`, `mods/ItemPhysics`, `cosmetics/*`.
- Input and screens: `gui/FittedScreen`, `gui/SettingsPage`, the `Gui*Settings` pages (only through `SettingsPage`/`Draw`).

## Hooks in the Minecraft code

Each hook is one line that calls into `client.Nelian.*`. Search for `client.Nelian` in `src/main/java`.

| File | Hook |
|---|---|
| `client/main/Main.java` | accepts `--Integration` and `--betaenv`; `NelianClient.boot(...)` (game dir, launcher check, options, mod list) before the window opens |
| `client/Minecraft.java` | window title "Nelian Client …"; `NelianClient.tick` at the start of `tick()`; `NelianClient.shutdown` in `destroy()`; **`nelianSetUser(User)`** switches account and rebuilds the user API service, chat signing keys, social manager and profile (fields made non-final) |
| `client/gui/font/FontManager.java` | `NelianFont.reloaded/optionsChanged/close`; the default font id goes through `NelianFont.remap` |
| `client/gui/screens/LoadingOverlay.java` | `NelianSplash.registerTextures`; `render` draws `NelianSplash.render` only; `isReadyToFadeOut` also waits for `NelianSplash.minShown` |
| `client/gui/Gui.java` | `NelianHud.render` at the end of `render` (hidden by F1) |
| `client/KeyboardHandler.java` | `NelianClient.onKey`: Right Shift opens or closes the mod menu |
| `client/MouseHandler.java` | `NelianClient.onMouseButton`: CPS counter |
| `client/gui/components/ChatComponent.java` | `NelianClient.onChat`: Auto GG |
| `client/renderer/LightTexture.java` | `Fullbright.gamma` |
| `client/renderer/GameRenderer.java` | `CameraMods` (hurt shake, view bobbing), `Zoom.applyFov` |
| `client/multiplayer/ClientLevel.java` | `TimeChanger` in `ClientLevelData.getDayTime` |
| `client/Minecraft.java` `setScreen` | `NelianScreens.replace`: TitleScreen → `NelianMainMenu` |
| `client/resources/ClientPackSource.java` | `pushClasspathResources(...)`: Nelian assets (`src/nelian/resources`) in dev runs; in the jar they are found anyway |
| `client/gui/components/AbstractButton.java` | `MenuStyle.buttonFace` instead of the button sprite |
| `client/gui/components/AbstractSliderButton.java` | `MenuStyle.slider` instead of the slider sprites |
| `client/gui/components/EditBox.java` | `MenuStyle.field` instead of the text field sprite |
| `client/gui/components/AbstractSelectionList.java` | `MenuStyle.FLAT_LISTS`: no list background / header-footer bands, `MenuStyle.selection` for the selected row |
| `client/gui/components/AbstractScrollArea.java` | `MenuStyle.scrollbar` (thin) instead of the scroller sprites |
| `client/gui/components/AbstractWidget.java` | `MenuStyle.splitLabel`: option buttons and sliders draw "label ... value" (value in `MenuStyle.VALUE`), label trimmed when long |
| `client/gui/components/OptionsList.java` | `nelianFilter(query)`: search over the rows |
| `client/gui/screens/Screen.java` `renderMenuBackground` | `MenuBackground.drawFor`: wash + vignette (title side) / 1.8.9 dark gradient (in game) instead of vanilla's texture, for every screen |
| `client/gui/Gui.java` `renderCrosshair` | `CrosshairRenderer.render` replaces the vanilla crosshair sprite when the Crosshair mod is on |
| `client/gui/Gui.java` `setNowPlaying` | `NelianHud.recordPlaying`: music disc title for the Media Player HUD |
| `client/renderer/GameRenderer.java` `render` | `CrosshairPreviewView.captureWorld()` right after the world: copies the frame centre (GPU copy) for the Crosshair page preview |
| `client/renderer/debug/EntityHitboxDebugRenderer.java` | `HitboxRenderer.emit`: 1.8.9 hitbox colours/thickness/eye level/look vector through vanilla gizmos |
| `client/gui/Gui.java` `displayScoreboardSidebar` | `ScoreboardHud.renderInGame` |
| `client/gui/components/PlayerTabOverlay.java` `render` | `TabListHud.renderInGame` |
| `com/mojang/blaze3d/platform/FramerateLimitTracker.java` | `OptimizationMods.backgroundFps` (Background FPS) |
| `client/renderer/entity/EntityRenderDispatcher.java` `shouldRender`, `client/renderer/blockentity/BlockEntityRenderDispatcher.java` | `OptimizationMods.entityVisible/blockEntityVisible` (Render Distance Limits) |
| `client/particle/ParticleGroup.java` `add` | `OptimizationMods.particleCap` (Particle Limit) |
| `client/player/AbstractClientPlayer.java` `getFieldOfViewModifier` | `VisualMods.fovMovement/fovBow` (FOV Mod) |
| `client/Minecraft.java` `startAttack` | `VisualMods.onAttack` (Particles) |
| `client/renderer/ScreenEffectRenderer.java`, `client/gui/Gui.java` `renderCameraOverlays` | fire height/opacity, hide water, hide pumpkin (Overlay Tweaks) |
| `client/renderer/texture/OverlayTexture.java` | `nelianSetHitColor` (Hit Color; 1.21 alpha = 255 - 1.8.9 strength) |
| `client/renderer/LevelRenderer.java` `renderBlockOutline` | `BlockOverlay.render` (Block Overlay) |
| `world/level/Level.java` `getRainLevel/getThunderLevel` (client only), `client/renderer/WeatherEffectRenderer.java`, `client/renderer/fog/FogRenderer.java`, `client/renderer/SkyRenderer.java` | `Atmosphere` (weather, fog distance, fog/sky tint) |
| `client/renderer/entity/ItemEntityRenderer.java` (+ `ItemEntityRenderState.nelianOnGround`) | `ItemPhysics.transform` (Item Physics, 2D Items) |
| `client/Options.java` | `keyNelianFreelook` (R), `keyNelianZoom` (C) in a "Nelian" Controls category (`KeyMapping.Category.label`, `NelianKeys`) |
| `client/MouseHandler.java` `turnPlayer`, `client/Camera.java` `setup` | `Freelook.turn` / camera rotation while Freelook is held |
| `client/gui/Gui.java` `renderHotbarAndDecorations` | `CustomHotbar`: replaces the hotbar; health, food, XP, item name drawn under `beginAttached` (move/scale with it) |
| `client/renderer/GameRenderer.java` `render` | `MotionBlur.apply()` after the world: blends the previous frame (own pipeline + `shaders/core/nelian_motion_blur.fsh`), then copies the frame for the next one |
| `client/renderer/GameRenderer.java` `render` | `HudBackdrop.capture()` after `MotionBlur.apply()`: blurred quarter-size copy of the frame for Glass HUD surfaces (`shaders/core/nelian_kawase.fsh`) |
| `client/model/geom/ModelPart.java` `render`, `client/model/player/PlayerModel.java` `setupAnim`, `client/renderer/entity/player/AvatarRenderer.java` `renderHand` | 3D Skin Layers (`mods/SkinLayers3D`): `nelianMesh` replaces the outer layer parts' cubes; chosen in `setupAnim` (runs at draw time) and before the hand is submitted |
| `client/gui/components/ChatComponent.java` `render` | Better Chat smooth scroll (`BetterChat.smoothScroll`): one extra row, scissor at the panel edge, translate by the fraction |
| `client/renderer/item/BlockModelWrapper.java`, `ItemStackRenderState.FoilType.NELIAN_TINTED`, `client/renderer/entity/ItemRenderer.java`, `RenderPipelines.NELIAN_GLINT`, `RenderTypes.nelianGlint` (fixed buffers in `RenderBuffers`) | `ShinyPots`: potions get a glint in their own colour (`shaders/core/nelian_glint.*`). 1.21 potions have no glint at all. A glint render type must be in `RenderBuffers`' fixed buffers, otherwise it is flushed before its vertices arrive |
| `client/renderer/feature/NameTagFeatureRenderer.java` (`Storage.nelianTags`), `EntityRenderer`/`AvatarRenderer.submitNameTag` (`nelianBadge`), `LivingEntityRenderer.shouldShowName`, `InventoryScreen` | `Render/NametagRenderer` (Nametags: HUD/vanilla background, scale, shadow, through walls, badge, own nametag) |
| `client/renderer/feature/NameTagFeatureRenderer.java` `render` | `IrisHooks.beginNameTags/endNameTags`: entity id for shader packs |
| `client/Minecraft.java` (no `Thread.yield`), `com/mojang/blaze3d/opengl/GlCommandEncoder.java` `copyTextureToTexture` (no `glGetError`) | fewer frame time spikes while chunks load |
| `client/renderer/entity/TntRenderer.java` `submit` | `TntTimer.submit` (always in the Nelian nametag style) |
| `client/gui/components/ChatComponent.java` (`getWidth/getHeight`, panel instead of per-line boxes, line alpha, scrollbar, `ChatGraphicsAccess.nelianGraphics`), `client/gui/screens/ChatScreen.java` | `mods/BetterChat` (Better Chat). The vanilla render pass also does click/hover hit-testing, so only the drawing changes |
| `client/renderer/ItemInHandRenderer.java` (`renderArmWithItem`, `renderPlayerArm`, `renderMapHand`) | `BetterHand` (Better First Person: item/arm scale, height, distance) |
| `client/renderer/special/ShieldSpecialRenderer.java` | `ShieldStatus.argument` in `extractArgument` (component map + status colour); in `submit`, when `ShieldStatus.color` is set, the whole shield from `ShieldStatus.greyTexture` times the colour (`entityTranslucent`), then patterns / glint |
| `client/renderer/item/SpecialModelWrapper.java` | `ShieldStatus.owner` around `extractArgument` (the item's holder) |
| `client/GameNarrator.java` | `Nelianoptions.disableNarratorEnabled` in `getStatus`, `isActive`, `narrateMessage`; `nelianSilence()` |
| `client/multiplayer/ClientPacketListener.java` `handleSoundEvent` | `ShieldStatus.sound` (shield-break sound → other player disabled) |
| `world/entity/Entity.java`, `world/level/block/entity/BlockEntity.java` (`nelianCullCheckedAt/nelianCulled`), `LevelRenderer.renderLevel`, `EntityRenderDispatcher.shouldRender`, `BlockEntityRenderDispatcher` | `Render/OcclusionCuller` (Entity Culling, ray marching like 1.8.9) |
| `client/renderer/entity/player/AvatarRenderer.java` (layer, `extractRenderState`, `setupRotations`), `state/AvatarRenderState.nelianCosmetics`, `LivingEntityRenderer.isEntityUpsideDown` | `cosmetics/NelianCosmeticLayer` + `CosmeticDraw` + `CosmeticShapes` (hats, wings, halo, ears, raised name tag, upside-down / spin pose). Hyperium hats and wings are baked `ModelPart`s; animated parts set their rotation inside `submitCustomGeometry`, which runs at draw time |
| `client/renderer/GameRenderer.java` (GUI renderer list), `GuiGraphics.nelianSubmitPictureInPicture` | `cosmetics/CosmeticPreview`: one picture-in-picture pass with every icon of the cosmetics page (1.21 keeps one texture per renderer class) |
| `client/gui/components/PlayerTabOverlay.java` (name width, row drawing, end of `render`) | Nelian badge before the head (1.8.9 order); `HudFade.tabBounds` |
| `client/gui/components/AbstractSelectionList.java` `renderItem` | `MenuStyle.rowCard` (translucent server/world rows) |
| `client/gui/screens/Screen.java` `renderBackground` | `MenuBackground.loadingArt` (Custom Loading Art behind the loading screens, `textures/nelian/loading_background.png`) |
| `client/renderer/LevelRenderer.java` `addSkyPass`, `fog/FogRenderer.java` | `Render/NelianSky` (Time Changer "Advanced" skies: `shaders/core/nelian_sky.*`, uniform block `include/nelian_sky.glsl`; the fragment shader is the 1.8.9 `sky.frag` body). Style data: `Render/SkyStyles` |
| `client/gui/screens/options/OptionsSubScreen.java` | title + search field header (58 px), like the 1.8.9 settings screens |

## What works

- Launcher gate (`LauncherGate`, same ticket and HMAC protocol), with the LWJGL 3 `tinyfd` message box. `--betaenv` skips it.
- `NelianPlatform`, `Nelianinfo`, `Nelianoptions` (same `optionsnl.txt` keys as 1.8.9, so a player's settings carry over).
- Mod system (`ModManager`, `NelianMod`, `Setting`); `ModManager.init` is called now, so settings are saved.
- Accounts: `PremiumAccounts` (bridge and fallback), `OfflineAccountManager`, `NelianSession` → `Minecraft.nelianSetUser`. Switching with a real Microsoft account on a server is not tested yet.
- `BadgeManager` and `CosmeticSync` (Firebase presence and profile sync). Cosmetics are drawn on players (all hats, Dragon Wings, Halo, Cat Ears, Pose) and edited on `gui/GuiCosmeticsSettings` (pause menu → Cosmetics): turntable player (vanilla entity picture-in-picture) and 3D item icons, same layout as 1.8.9.
- Main menu `gui/NelianMainMenu` (1.8.9 layout: logo, title, glass buttons, account panel, quit, footer) over vanilla's blurred panorama + `MenuBackground` (wash + vignette). Logo: `src/nelian/resources/assets/minecraft/textures/nelian/logo.png`.
- Pause menu `gui/NelianPauseScreen` (replaces `PauseScreen(true)`; 1.8.9 `GuiIngameMenu` layout, fade-in, primary/danger buttons through `MenuStyle.kind`, Cosmetics button).
- Multiplayer and Select World keep vanilla's layout (title, centred list, two button rows, as 1.8.9) with flat lists and row cards.
- Accounts screen `gui/GuiAccounts` + `AccountPanel` + `HeadCache` (skins through vanilla's SkinManager).
- `MenuStyle` on every vanilla button, slider and text field.
- `gui/Draw`: rounded rects, rings, glass surface (tint + top-lit rim + soft shadow). Corners, shadows (`shadowCorner`) and icons (`gui/Icons`, the 1.8.9 `Glyphs` as SDF) are small cached textures, so every shape is a few quads. Drawing them row by row froze big windows (Accounts) and lagged the mod menu; don't go back to that. All Nelian UI draws through `Draw`, so another Minecraft version mostly needs a new `Draw`.
- Mod menu `gui/NelianModMenu` (Right Shift, "Mods" on the main menu): port of the 1.8.9 `GuiNelianOverlay` with sidebar icons, sliding indicators, segmented filter, search, 74 px cards (icon, gear, switch), tooltips, empty state. `GuiModSettings` (auto page for `Setting`s) and `UiTheme` ported. Checked in the game on 22 Nov (World filter added with the 1.8.9 sync). `ModIcons` loads `nelian/icons/<key>.png`.
- HUD `hud/NelianHud` + `hud/HudGlass` + `hud/NelianHudEditor`: drawn like the 1.8.9 `HudWidgets` (same sizes, titled panels, colours, option fields): FPS and CPS pills, Keystrokes (1.8.9 key colours/sizes, press inset), Effects, Armor, Resources, Media Player (Windows media session with cover, marquee, progress; music discs as fallback), Server (favicon), Texture Pack (pack icon). Glass HUD (mod 26) switches between the translucent rimmed surface and the flat one. Editor: drag, scroll to scale, R resets, snapping. `hud/HudFade`: widgets under the open tab list fade out (global alpha `Draw.FADE`; item icons hide at half alpha, 1.21's deferred GUI can't fade them).
- Settings pages kit: `GuiStyle`, `FittedScreen` (720x420 design, shrinks on small windows), `ToggleRenderer`, `GuiSlider`, `ColorPicker`, `PreviewBackgrounds`, and **`SettingsPage`**: a page only lists its controls (section, toggle, colour, slider, inline slider, tall slider, card toggle, card colour, chip, mode) at the 1.8.9 positions and optionally draws a preview in `drawExtra`; frame, scrolling, colour picker and input are shared.
- Settings pages done: CPS, Keystrokes, Crosshair (live preview over the real game frame or a panorama strip, 21x21 pixel editor), Hitboxes, Scoreboard, Tab List, Motion Blur, Nametags, Better Chat, Time Changer (live sky preview rendered into its own texture). `SettingsPage` also has `addCardSegment` (two-option card) and `addSwatchCard`.
- Also: Nametags (2, with page), Better Chat (13, with player heads; not yet: light theme text colour, smooth scroll, centred input), Time Changer with the nine Advanced skies (16), Better First Person (14; not yet: Wave Overlay), Freelook (5, off on Hypixel), Raw Input (30, drives vanilla's raw mouse option), Custom Hotbar (29), Motion Blur (17, with its page).
- Mods 32–47 so far: Block Overlay, Atmosphere, Hit Color, Item Physics, Particles, Overlay Tweaks, Shiny Pots, FOV Mod, 2D Items, TNT Timer, Background FPS, Render Distance Limits, Particle Limit (with their `GuiSettingGrid` pages; same setting names, so `nelian_mods.properties` carries over). Chunk Update Limit (40) has no 1.21 counterpart (sections build on worker threads with a time budget) and is not registered.
- **Removed for 1.21** (user decision, 22 Nov): Left Hand (33, 1.21 has Main Hand: Left in its own options) and 1.7 Animations (43). Their `Nelianoptions` keys stay, because 1.8.9 shares `optionsnl.txt` and would lose them otherwise. Don't reuse ids 33 and 43.
- **Shield Status (48, new, 1.21 only)**: `mods/ShieldStatus`, like Walksy's Fabric mod: the shield is drawn from a greyscale copy of its texture times the status colour (green ready, yellow raised but not blocking yet, red disabled, fading to green). Own shield: real cooldown, first and third person. Other players (third person, "Other Players"): their cooldown is never sent, so the shield-break sound the server plays at the defender (`ClientPacketListener.handleSoundEvent`) marks the nearest other player as disabled for the vanilla axe time (100 ticks). The holder comes from `SpecialModelWrapper.update`'s `ItemOwner` (stack identity is not reliable). 1.8.9 does not know the `shieldStatus` key, so running 1.8.9 drops it from `optionsnl.txt` (the mod turns off again).
- **Disable Narrator (49, new, 1.21 only, on by default)**: `GameNarrator.getStatus()` reports OFF, `isActive()` false (so no screen narration and no Ctrl+B in `KeyboardHandler`) and `narrateMessage` is silent while it is on; turning it on stops what is being read (`nelianSilence`). Key `disableNarrator` in `optionsnl.txt` (1.8.9 drops it, it then falls back to on).
- Overlay Tweaks (38) also has Lower Shield + Shield Height (first person, `ItemInHandRenderer` before `renderItem`).
- Mod icons: the 1.8.9 `nelian/icons/*.png` (with `blur` mcmeta), plus `shieldstatus.png`.
- **Mod ids 0–49 are registered except 33 and 43** with the 1.8.9 names, categories and settings. Particle Culling (28) and Chunk Update Limit (40) are shown greyed out ("Built into Minecraft 1.21"). Cape Physics (12) is a toggle only, as in 1.8.9.
- Nelian Font (8): `Render/font/NelianFont`, the 1.8.9 `SmoothFont` on 1.21's FreeType provider. A font set {TrueType face, vanilla default providers as fallback} replaces `minecraft:default` while the mod is on (`FontManager` hooks; `minecraft:alt` etc. stay vanilla). Face: `nelian/fonts/regular.ttf` from resource packs, else Segoe UI / Helvetica Neue / Noto Sans / DejaVu Sans; cap height 6.6, baseline y+7, rasterized at twice the GUI scale (rebuilt on `resizeDisplay`) by `Render/font/SmoothGlyphProvider` (unhinted, fractional size, 1.8.9 stem darkening) into RGBA pages (white RGB, coverage in alpha) that are cleared on creation and sampled LINEAR. Do not go back to `TrueTypeGlyphProvider`: its intensity shader multiplies the colour by the coverage too, which makes the text thin with dark edges.
- Startup / reload splash: `gui/NelianSplash`, the 1.8.9 `MinecraftSplashRenderer` drawn in place of `LoadingOverlay`'s Mojang screen: logo fade-in with the three pulsing dots on the veil colour, at least 1.8 s, then the next screen crossfades in, the logo moves into the main menu's slot (`NelianMainMenu.splashOwnsLogo`) and the level-up sound plays. Not ported: the beta-environment warning that waits for a click.
- Mods: Hitboxes (1.8.9 look), Scoreboard HUD, Tab List (with Nelian badges), Crosshair (lines/dot/custom grid, rainbow, invert blending), No Hurt Cam, Reduce Bobbing, Better Zoom (hold C), Auto GG, Full Bright, Time Changer, and the HUD mods above.

- 4.7.7 (23 Nov, synced with 1.8.9): vector mod icons (128 px, `.png.mcmeta` blur), `Setting.Text.hint`. **Nick Hider (51)** `mods/NickHider`: names swapped on the character stream in `Font.prepareText` (String and FormattedCharSequence) and `Font.width`; obfuscate = `Style.withObfuscated`; Hide Skins via `PlayerInfo.getSkin` (classic wide Steve). **Screenshot (52)** `mods/ScreenshotMod`: preview made on the IO thread in `Screenshot.grab` (not for panoramas), drawn after the toasts in `GameRenderer`, clicks taken in `MouseHandler.onButton` before the screen, chat buttons are `ClickEvent.RunCommand` with a private prefix handled first in `Screen.defaultHandleGameClickEvent` (only .png files inside `screenshots`). 1.21 runs headless AWT, so Copy uses PowerShell / osascript / wl-copy or xclip with the path in `NELIAN_SS_PATH`.

## Not ported yet

- Liquid glass (`Render/glass`), blur panels, `ShaderRect`. 1.21 can only blur the whole screen once per frame (`GuiRenderState.blurBeforeThisStratum`), so panels are flat and translucent. HUD surfaces have a real blurred backdrop since 3 Dec 2026 (`hud/HudBackdrop`, own Kawase pipeline after the world pass); the refraction of the 1.8.9 shader is still missing.
- Settings: done through the vanilla `OptionsSubScreen`s (title, search, two columns, split labels, primary Done). The 1.8.9 OptiFine pages (Details, Animations, Performance, Other) have no 1.21 counterpart.
- Smaller pieces: Better Chat light theme text colour, smooth scrolling, centred input; Better First Person Wave Overlay (`HandOverlay`); "1.7 Third Person Block" (no sword blocking in 1.21).
- OptiFine: there is no 1.21.11 OptiFine source here. Shaders would come from Iris/Sodium-like work or OptiFine's source when available.

## Keeping in step with 1.8.9

Shared files are copies of `../Client/src/minecraft/client/Nelian`: `Nelianoptions` (only the 1.8-only imports removed, sky style limit hard-coded to 8), `Nelianinfo`, `mods/core/*` (`NelianMod` uses `Screen`), `Render/animation/*`, `CosmeticProfile`, `TimeChanger`, `CpsCounter`, `MediaSessionBridge`, `UiTheme`. When the 1.8.9 client changes, diff these and copy again; `LegacyMods` keeps the same ids, names and categories (last synced 22 Nov: v4.7.2, WORLD category, No Hurt Cam / Reduce Bobbing split).

## Notes

- Zoom uses C like OptiFine. Vanilla's "Save Hotbar Activator" is also on C (creative only).
- Text colors in 1.21 need an alpha byte (`0xFF……`), otherwise nothing is drawn.

## Next steps (in order)

1. User test: client in game; launcher picker → 1.21 → Launch.
2. Published 22 Nov 2026: launcher 8.1.16 (picker) and client 4.7.3. Then launcher 8.1.17 (downloads celeritas.jar) `2352a27`, client 4.7.4 / Build 21003 + celeritas.jar `6e655b2`, and this source as `Client-1.21/` on GitLab `1f61804` (`.claude/skills/nelian-source-push/push-source-121.py`). Next release: bump `BLD`/`VER`, `tools/build-client-1.21.sh`, launcher first if it changed, `push.sh client121`, source script.
3. **Celeritas renderer (LGPL, started 22 Nov):** in `celeritas/` (see `celeritas/README.md`), compiled together with the client but to be packaged as its own unobfuscated jar. Terrain renders through it (first test 22 Nov, no errors). Done: loader shim, 26.1→1.21.11 API fixes, all mixins that apply to 1.21.11 as patches (`CeleritasHooks`; optional ones on 22 Nov too), settings page `gui/GuiCeleritasSettings` (Video Settings → Renderer → Celeritas...; dev: `NELIAN_DEV_SCREEN=celeritas`). Packaged as its own jar (`celeritasJar`, launcher downloads it and adds it as a library; publish the launcher first). Its source is public in the repo's `Client-1.21/celeritas/` (LGPL). Shader packs (Iris, 3 Dec): see item 3a. Never take code from Sodium 0.6+/0.5.12+.
3a. **Shader packs (Iris from Celeritas, LGPL, 3 Dec):** `celeritas/java/net/irisshaders/**` (from the 26.1.2-neoforge Stonecutter output, fixed for 1.21.11), in `celeritas.jar` with glsl-transformation-lib + jcpp. Mixins → patches calling `net.irisshaders.iris.nelian.IrisHooks` (no-op without a pack). UI: Video Settings → Renderer → Shader Packs... (`gui/GuiShaderPacks`, dev `NELIAN_DEV_SCREEN=shaders`), packs in `<gameDir>/shaderpacks`, config `<gameDir>/config/embeddium-shaders.properties`. Complementary Reimagined r5.10.1 renders (3 Dec). Not ported yet: entity/item ids and the extended vertex format for entities, animated PBR, see `celeritas/README.md` "Shader packs".
4. Smaller gaps: Better Chat centred input, Better First Person Wave Overlay; real liquid glass shader.

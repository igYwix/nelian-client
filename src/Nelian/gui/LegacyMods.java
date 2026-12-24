package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.NelianPlatform;
import client.Nelian.mods.Fullbright;
import client.Nelian.mods.OptimizationMods;
import client.Nelian.mods.VisualMods;
import client.Nelian.mods.core.ModCategory;
import client.Nelian.mods.core.ModManager;
import client.Nelian.mods.core.NelianMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.Util;
import net.minecraft.util.WindowsRawMouseInput;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

public final class LegacyMods {

    private static boolean registered;

    private LegacyMods() {
    }

    public static synchronized void ensureRegistered() {
        if (registered) return;
        registered = true;

        reg(0, "Hitboxes", "Draw clear hitboxes around entities.", ModCategory.VISUALS,
                () -> Nelianoptions.hitboxesEnabled,
                v -> { GuiNelianOverlay.hitboxesEnabled = v; Nelianoptions.hitboxesEnabled = v; })
                .settingsScreen(screen(GuiHitboxSettings::new));

        reg(1, "Crosshair", "Crosshair overlay customization.", ModCategory.HUD,
                () -> Nelianoptions.crosshairEnabled,
                v -> { GuiNelianOverlay.crosshairEnabled = v; Nelianoptions.crosshairEnabled = v; })
                .settingsScreen(screen(Guicrosshairsettings::new));

        reg(2, "Nametags", "Restyle nametags with HUD backgrounds and show your own.", ModCategory.VISUALS,
                () -> Nelianoptions.nametagsEnabled,
                v -> { GuiNelianOverlay.nametagsEnabled = v; Nelianoptions.nametagsEnabled = v; })
                .settingsScreen(screen(GuiNametagSettings::new));

        reg(3, "FPS Display", "Real time performance frame counter.", ModCategory.HUD,
                () -> Nelianoptions.fpsEnabled,
                v -> { GuiNelianOverlay.fpsEnabled = v; Nelianoptions.fpsEnabled = v; });

        reg(4, "CPS Display", "Tracks left & right clicks per second.", ModCategory.HUD,
                () -> Nelianoptions.cpsEnabled,
                v -> { GuiNelianOverlay.cpsEnabled = v; Nelianoptions.cpsEnabled = v; })
                .settingsScreen(screen(GuiCpsSettings::new));

        reg(5, "Freelook", "360 degree camera rotation control.", ModCategory.CAMERA,
                () -> Nelianoptions.freelookEnabled,
                v -> { GuiNelianOverlay.freelookEnabled = v; Nelianoptions.freelookEnabled = v; });

        reg(6, "No Hurt Cam", "No camera shake when you take damage.", ModCategory.CAMERA,
                () -> Nelianoptions.shakeDisableHurtCam,
                v -> Nelianoptions.shakeDisableHurtCam = v);

        reg(31, "Reduce Bobbing", "Stops the camera from bobbing while walking. Your hand still moves.", ModCategory.CAMERA,
                () -> Nelianoptions.shakeMinimalizeBobbing,
                v -> Nelianoptions.shakeMinimalizeBobbing = v);

        reg(7, "Keystrokes", "Displays your WASD movement keys.", ModCategory.HUD,
                () -> Nelianoptions.keystrokesEnabled,
                v -> { GuiNelianOverlay.keystrokesEnabled = v; Nelianoptions.keystrokesEnabled = v; })
                .settingsScreen(screen(GuiKeystrokesSettings::new));

        reg(8, "Nelian Font", "Smooth antialiased TrueType font.", ModCategory.MISC,
                () -> Nelianoptions.nelianFontEnabled,
                v -> { GuiNelianOverlay.nelianFontEnabled = v; Nelianoptions.nelianFontEnabled = v; HudGlass.invalidateText(); });

        reg(10, "Better Zoom", "Animated Zoom Effect.", ModCategory.CAMERA,
                () -> Nelianoptions.betterZoomEnabled,
                v -> { GuiNelianOverlay.BetterZoomEnabled = v; Nelianoptions.betterZoomEnabled = v; });

        reg(9, "Custom Loading Art", "Use custom loading screen artwork.", ModCategory.MISC,
                () -> Nelianoptions.IsCustomLoadingArtEnabled,
                v -> Nelianoptions.IsCustomLoadingArtEnabled = v);

        NelianMod autoGG = reg(11, "Auto GG", "Sends GG when a game ends.", ModCategory.MISC,
                () -> Nelianoptions.autoGGEnabled,
                v -> { GuiNelianOverlay.autoGGEnabled = v; Nelianoptions.autoGGEnabled = v; });
        autoGG.add(client.Nelian.mods.AutoGG.MESSAGE);
        autoGG.settingsScreen(parent -> new GuiSettingGrid(parent, "Auto GG")
                .section("Message", client.Nelian.mods.AutoGG.MESSAGE));

        reg(12, "Cape Physics", "Enable cape animation physics.", ModCategory.VISUALS,
                () -> Nelianoptions.CapeFizik,
                v -> { GuiNelianOverlay.capeFizikEnabled = v; Nelianoptions.CapeFizik = v; });

        reg(13, "Better Chat", "Better chat interface.", ModCategory.MISC,
                () -> Nelianoptions.betterChatEnabled,
                v -> { GuiNelianOverlay.betterChatEnabled = v; Nelianoptions.betterChatEnabled = v; })
                .settingsScreen(screen(GuiBetterChatSettings::new));

        reg(14, "Better First Person", "Customize your first person view.", ModCategory.VISUALS,
                () -> Nelianoptions.betterHandEnabled,
                v -> { GuiNelianOverlay.betterHandEnabled = v; Nelianoptions.betterHandEnabled = v; })
                .settingsScreen(screen(Guihandsettings::new));

        reg(15, "Full Bright", "No shadows, raw renders.", ModCategory.WORLD,
                () -> Nelianoptions.fullbrightEnabled,
                v -> { GuiNelianOverlay.fullbrightEnabled = v; Nelianoptions.fullbrightEnabled = v; })
                .onToggle(Fullbright::setEnabled);

        reg(16, "Time Changer", "Change the world time & sky.", ModCategory.WORLD,
                () -> Nelianoptions.timeChangerEnabled,
                v -> Nelianoptions.timeChangerEnabled = v)
                .settingsScreen(screen(GuiTimeChangerSettings::new));

        reg(17, "Motion Blur", "Smooth blur trails when moving.", ModCategory.VISUALS,
                () -> Nelianoptions.motionBlurEnabled,
                v -> Nelianoptions.motionBlurEnabled = v)
                .settingsScreen(screen(GuiMotionBlurSettings::new));

        reg(18, "Potion Effects HUD", "Shows active potion effects and timers.", ModCategory.HUD,
                () -> Nelianoptions.potionHudEnabled,
                v -> Nelianoptions.potionHudEnabled = v);

        reg(19, "Armor HUD", "Shows equipped armor and durability.", ModCategory.HUD,
                () -> Nelianoptions.armorHudEnabled,
                v -> Nelianoptions.armorHudEnabled = v);

        reg(20, "Resources HUD", "Counts diamonds, emeralds, gold and iron.", ModCategory.HUD,
                () -> Nelianoptions.resourcesHudEnabled,
                v -> Nelianoptions.resourcesHudEnabled = v);

        reg(21, "Media Player HUD", "Shows the latest Minecraft record track.", ModCategory.HUD,
                () -> Nelianoptions.mediaHudEnabled,
                v -> Nelianoptions.mediaHudEnabled = v);

        reg(22, "Server IP HUD", "Shows the current server address.", ModCategory.HUD,
                () -> Nelianoptions.serverIpHudEnabled,
                v -> Nelianoptions.serverIpHudEnabled = v);

        reg(23, "Texture Pack HUD", "Shows the active resource pack.", ModCategory.HUD,
                () -> Nelianoptions.texturePackHudEnabled,
                v -> Nelianoptions.texturePackHudEnabled = v);

        reg(24, "Scoreboard HUD", "Move, scale and restyle the sidebar scoreboard.", ModCategory.HUD,
                () -> Nelianoptions.scoreboardHudEnabled,
                v -> Nelianoptions.scoreboardHudEnabled = v)
                .settingsScreen(screen(GuiScoreboardSettings::new));

        reg(25, "Tab List", "Restyle the player list shown with Tab.", ModCategory.HUD,
                () -> Nelianoptions.tabHudEnabled,
                v -> Nelianoptions.tabHudEnabled = v)
                .settingsScreen(screen(GuiTabListSettings::new));

        reg(26, "Glass HUD", "Frosted glass behind HUD widgets. Turn off for a flat background and a few more FPS.", ModCategory.HUD,
                () -> Nelianoptions.hudGlassEnabled,
                v -> Nelianoptions.hudGlassEnabled = v);

        reg(27, "Entity Culling", "Skips mobs, items and block entities hidden behind walls. Players are always drawn.", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.entityCullingEnabled,
                v -> Nelianoptions.entityCullingEnabled = v);

        reg(28, "Particle Culling", "Skips particles outside the camera view.", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.particleCullingEnabled,
                v -> Nelianoptions.particleCullingEnabled = v);

        reg(29, "Custom Hotbar", "Rounded hotbar with a sliding selection. Move and scale it in the HUD editor.", ModCategory.HUD,
                () -> Nelianoptions.customHotbarEnabled,
                v -> Nelianoptions.customHotbarEnabled = v);

        reg(30, "Raw Input", "Reads mouse movement straight from Windows, without acceleration. Turn off if aiming feels wrong.", ModCategory.CAMERA,
                () -> Nelianoptions.rawInputEnabled,
                v -> Nelianoptions.rawInputEnabled = v)
                .onToggle(v -> {
                    if (v) WindowsRawMouseInput.install();
                    else WindowsRawMouseInput.uninstall();
                })
                .disabledWhen(() -> Util.getOSType() == Util.EnumOS.WINDOWS ? null : "Windows only");

        NelianMod blockOverlay = reg(32, "Block Overlay", "Outline and fill the block you are looking at.", ModCategory.VISUALS,
                () -> Nelianoptions.blockOverlayEnabled,
                v -> Nelianoptions.blockOverlayEnabled = v);
        blockOverlay.add(VisualMods.BO_OUTLINE);
        blockOverlay.add(VisualMods.BO_WIDTH);
        blockOverlay.add(VisualMods.BO_FILL);
        blockOverlay.add(VisualMods.BO_FILL_COLOR);
        blockOverlay.add(VisualMods.BO_RAINBOW);
        blockOverlay.add(VisualMods.BO_RAINBOW_SPEED);
        blockOverlay.settingsScreen(parent -> new GuiSettingGrid(parent, "Block Overlay")
                .section("Outline", VisualMods.BO_OUTLINE, VisualMods.BO_WIDTH)
                .section("Fill", VisualMods.BO_FILL, VisualMods.BO_FILL_COLOR)
                .section("Effects", VisualMods.BO_RAINBOW, VisualMods.BO_RAINBOW_SPEED));

        reg(33, "Left Hand", "Hold your item and arm on the left side.", ModCategory.VISUALS,
                () -> Nelianoptions.leftHandEnabled,
                v -> Nelianoptions.leftHandEnabled = v);

        NelianMod atmosphere = reg(34, "Atmosphere", "Client side weather, fog distance and sky tint.", ModCategory.WORLD,
                () -> Nelianoptions.atmosphereEnabled,
                v -> Nelianoptions.atmosphereEnabled = v);
        atmosphere.add(VisualMods.AT_WEATHER);
        atmosphere.add(VisualMods.AT_FOG);
        atmosphere.add(VisualMods.AT_TINT);
        atmosphere.add(VisualMods.AT_TINT_COLOR);
        atmosphere.settingsScreen(parent -> new GuiSettingGrid(parent, "Atmosphere")
                .section("Weather & Fog", VisualMods.AT_WEATHER, VisualMods.AT_FOG)
                .section("Sky Tint", VisualMods.AT_TINT, VisualMods.AT_TINT_COLOR));

        NelianMod hitColor = reg(35, "Hit Color", "Change the red flash on entities you hit.", ModCategory.VISUALS,
                () -> Nelianoptions.hitColorEnabled,
                v -> Nelianoptions.hitColorEnabled = v);
        hitColor.add(VisualMods.HC_COLOR);
        hitColor.add(VisualMods.HC_RAINBOW);
        hitColor.settingsScreen(parent -> new GuiSettingGrid(parent, "Hit Color")
                .section("Appearance", VisualMods.HC_COLOR, VisualMods.HC_RAINBOW));

        NelianMod itemPhysics = reg(36, "Item Physics", "Dropped items lie flat on the ground instead of floating.", ModCategory.WORLD,
                () -> Nelianoptions.itemPhysicsEnabled,
                v -> Nelianoptions.itemPhysicsEnabled = v);
        itemPhysics.add(VisualMods.IP_SPIN);
        itemPhysics.settingsScreen(parent -> new GuiSettingGrid(parent, "Item Physics")
                .section("Motion", VisualMods.IP_SPIN));

        NelianMod particles = reg(37, "Particles", "More crit and sharpness particles when you hit.", ModCategory.WORLD,
                () -> Nelianoptions.particlesEnabled,
                v -> Nelianoptions.particlesEnabled = v);
        particles.add(VisualMods.PT_MULTIPLIER);
        particles.add(VisualMods.PT_ALWAYS_CRIT);
        particles.add(VisualMods.PT_ALWAYS_SHARP);
        particles.settingsScreen(parent -> new GuiSettingGrid(parent, "Particles")
                .section("Amount", VisualMods.PT_MULTIPLIER)
                .section("On Every Hit", VisualMods.PT_ALWAYS_CRIT, VisualMods.PT_ALWAYS_SHARP));

        NelianMod overlays = reg(38, "Overlay Tweaks", "Lower fire, hide pumpkin and water overlays.", ModCategory.VISUALS,
                () -> Nelianoptions.overlayTweaksEnabled,
                v -> Nelianoptions.overlayTweaksEnabled = v);
        overlays.add(VisualMods.OT_FIRE_HEIGHT);
        overlays.add(VisualMods.OT_FIRE_OPACITY);
        overlays.add(VisualMods.OT_HIDE_PUMPKIN);
        overlays.add(VisualMods.OT_HIDE_WATER);
        overlays.settingsScreen(parent -> new GuiSettingGrid(parent, "Overlay Tweaks")
                .section("Fire", VisualMods.OT_FIRE_HEIGHT, VisualMods.OT_FIRE_OPACITY)
                .section("Screen Overlays", VisualMods.OT_HIDE_PUMPKIN, VisualMods.OT_HIDE_WATER));

        // ---- optimizations
        NelianMod bgFps = reg(39, "Background FPS", "Lower FPS while the game is in the background or minimized. Saves battery and heat.", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.backgroundFpsEnabled,
                v -> Nelianoptions.backgroundFpsEnabled = v);
        bgFps.add(OptimizationMods.BG_FPS);
        bgFps.add(OptimizationMods.BG_MINIMIZED_FPS);
        bgFps.settingsScreen(parent -> new GuiSettingGrid(parent, "Background FPS")
                .section("Frame Limit", OptimizationMods.BG_FPS, OptimizationMods.BG_MINIMIZED_FPS));

        NelianMod chunks = reg(40, "Chunk Update Limit", "Spreads chunk rebuilds over time for smoother frames when loading new areas.", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.chunkUpdateLimitEnabled,
                v -> Nelianoptions.chunkUpdateLimitEnabled = v);
        chunks.add(OptimizationMods.CU_PER_SECOND);
        chunks.settingsScreen(parent -> new GuiSettingGrid(parent, "Chunk Update Limit")
                .section("Limit", OptimizationMods.CU_PER_SECOND));

        NelianMod limits = reg(41, "Render Distance Limits", "Skips far away mobs, signs, skulls and banners. Big gains in busy lobbies.", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.renderLimitsEnabled,
                v -> Nelianoptions.renderLimitsEnabled = v);
        limits.add(OptimizationMods.RD_ENTITY);
        limits.add(OptimizationMods.RD_TILE);
        limits.add(OptimizationMods.RD_PLAYERS);
        limits.settingsScreen(parent -> new GuiSettingGrid(parent, "Render Distance Limits")
                .section("Entities", OptimizationMods.RD_ENTITY, OptimizationMods.RD_PLAYERS)
                .section("Blocks", OptimizationMods.RD_TILE));

        NelianMod particleLimit = reg(42, "Particle Limit", "Caps how many particles exist at once (explosions, potions).", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.particleLimitEnabled,
                v -> Nelianoptions.particleLimitEnabled = v);
        particleLimit.add(OptimizationMods.PL_MAX);
        particleLimit.settingsScreen(parent -> new GuiSettingGrid(parent, "Particle Limit")
                .section("Limit", OptimizationMods.PL_MAX));

        // ---- visuals
        NelianMod oldAnimations = reg(43, "1.7 Animations", "Block hitting, 1.7 rod and blocking poses, red armor on hit.", ModCategory.VISUALS,
                () -> Nelianoptions.oldAnimationsEnabled,
                v -> Nelianoptions.oldAnimationsEnabled = v);
        oldAnimations.add(VisualMods.OA_BLOCKHIT);
        oldAnimations.add(VisualMods.OA_USE_SWING);
        oldAnimations.add(VisualMods.OA_ROD);
        oldAnimations.add(VisualMods.OA_ARMOR);
        oldAnimations.add(VisualMods.OA_THIRD_PERSON);
        oldAnimations.settingsScreen(parent -> new GuiSettingGrid(parent, "1.7 Animations")
                .section("First Person", VisualMods.OA_BLOCKHIT, VisualMods.OA_USE_SWING, VisualMods.OA_ROD)
                .section("Players", VisualMods.OA_ARMOR, VisualMods.OA_THIRD_PERSON));

        NelianMod shinyPots = reg(44, "Shiny Pots", "Stronger potion glint in the potion's own color.", ModCategory.VISUALS,
                () -> Nelianoptions.shinyPotsEnabled,
                v -> Nelianoptions.shinyPotsEnabled = v);
        shinyPots.add(VisualMods.SP_STRENGTH);
        shinyPots.add(VisualMods.SP_POTION_COLOR);
        shinyPots.settingsScreen(parent -> new GuiSettingGrid(parent, "Shiny Pots")
                .section("Glint", VisualMods.SP_STRENGTH, VisualMods.SP_POTION_COLOR));

        NelianMod fov = reg(45, "FOV Mod", "Keeps your FOV steady when sprinting, with speed or slowness.", ModCategory.CAMERA,
                () -> Nelianoptions.fovModEnabled,
                v -> Nelianoptions.fovModEnabled = v);
        fov.add(VisualMods.FOV_MOVEMENT);
        fov.add(VisualMods.FOV_FLYING);
        fov.add(VisualMods.FOV_BOW);
        fov.settingsScreen(parent -> new GuiSettingGrid(parent, "FOV Mod")
                .section("Field of View", VisualMods.FOV_MOVEMENT, VisualMods.FOV_FLYING)
                .section("Bow", VisualMods.FOV_BOW));

        reg(46, "2D Items", "Dropped items face you as flat sprites instead of spinning.", ModCategory.WORLD,
                () -> Nelianoptions.flatItemsEnabled,
                v -> Nelianoptions.flatItemsEnabled = v)
                .disabledWhen(() -> Nelianoptions.itemPhysicsEnabled ? "Item Physics is on" : null);

        NelianMod tntTimer = reg(47, "TNT Timer", "Seconds left until lit TNT explodes, shown above it in your Nametags style.", ModCategory.VISUALS,
                () -> Nelianoptions.tntTimerEnabled,
                v -> Nelianoptions.tntTimerEnabled = v);
        tntTimer.add(client.Nelian.mods.TntTimer.FORMAT);
        tntTimer.add(client.Nelian.mods.TntTimer.COLOR_BY_TIME);
        tntTimer.add(client.Nelian.mods.TntTimer.MAX_DISTANCE);
        tntTimer.settingsScreen(parent -> new GuiSettingGrid(parent, "TNT Timer")
                .section("Label", client.Nelian.mods.TntTimer.FORMAT, client.Nelian.mods.TntTimer.COLOR_BY_TIME)
                .section("Range", client.Nelian.mods.TntTimer.MAX_DISTANCE));

        // id 48/49 are 1.21-only (Shield Status, Disable Narrator); keep the ids apart.
        reg(50, "Badge & Cosmetic Manager", "Share your Nelian badge and cosmetics and see other players'. Off: nothing is sent or looked up; you only see your own cosmetics.", ModCategory.NETWORK,
                () -> Nelianoptions.badgeSharingEnabled,
                v -> Nelianoptions.badgeSharingEnabled = v);

        NelianMod nickHider = reg(51, "Nick Hider", "Hide your name, other players' names or everyone's, in chat, tab list and nametags.", ModCategory.PLAYER,
                () -> Nelianoptions.nickHiderEnabled,
                v -> { Nelianoptions.nickHiderEnabled = v; client.Nelian.mods.NickHider.invalidate(); });
        nickHider.add(client.Nelian.mods.NickHider.TARGET);
        nickHider.add(client.Nelian.mods.NickHider.OBFUSCATE);
        nickHider.add(client.Nelian.mods.NickHider.HIDE_SKINS);
        nickHider.add(client.Nelian.mods.NickHider.NICK);
        nickHider.settingsScreen(parent -> new GuiSettingGrid(parent, "Nick Hider")
                .section("Players", client.Nelian.mods.NickHider.TARGET)
                .section("Appearance", client.Nelian.mods.NickHider.OBFUSCATE, client.Nelian.mods.NickHider.HIDE_SKINS)
                .section("Your Name", client.Nelian.mods.NickHider.NICK));

        NelianMod screenshot = reg(52, "Screenshot", "After F2, a preview with Copy, Folder and Open. The chat message gets the same buttons.", ModCategory.MISC,
                () -> Nelianoptions.screenshotModEnabled,
                v -> Nelianoptions.screenshotModEnabled = v);
        screenshot.add(client.Nelian.mods.ScreenshotMod.SHOW_PREVIEW);
        screenshot.add(client.Nelian.mods.ScreenshotMod.DURATION);
        screenshot.add(client.Nelian.mods.ScreenshotMod.CHAT_BUTTONS);
        screenshot.settingsScreen(parent -> new GuiSettingGrid(parent, "Screenshot")
                .section("Preview", client.Nelian.mods.ScreenshotMod.SHOW_PREVIEW, client.Nelian.mods.ScreenshotMod.DURATION)
                .section("Chat", client.Nelian.mods.ScreenshotMod.CHAT_BUTTONS));

        NelianMod skinLayers = reg(53, "3D Skin Layers", "The outer layer of player skins (hat, jacket, sleeves, pants) as real 3D pixels.", ModCategory.VISUALS,
                () -> Nelianoptions.skinLayers3dEnabled,
                v -> Nelianoptions.skinLayers3dEnabled = v);
        skinLayers.add(client.Nelian.mods.SkinLayers3D.HEAD);
        skinLayers.add(client.Nelian.mods.SkinLayers3D.BODY);
        skinLayers.add(client.Nelian.mods.SkinLayers3D.ARMS);
        skinLayers.add(client.Nelian.mods.SkinLayers3D.LEGS);
        skinLayers.add(client.Nelian.mods.SkinLayers3D.FIRST_PERSON);
        skinLayers.add(client.Nelian.mods.SkinLayers3D.THICKNESS);
        skinLayers.add(client.Nelian.mods.SkinLayers3D.DISTANCE);
        skinLayers.settingsScreen(parent -> new GuiSettingGrid(parent, "3D Skin Layers")
                .section("Parts", client.Nelian.mods.SkinLayers3D.HEAD, client.Nelian.mods.SkinLayers3D.BODY,
                        client.Nelian.mods.SkinLayers3D.ARMS, client.Nelian.mods.SkinLayers3D.LEGS,
                        client.Nelian.mods.SkinLayers3D.FIRST_PERSON)
                .section("Shape", client.Nelian.mods.SkinLayers3D.THICKNESS)
                .section("Range", client.Nelian.mods.SkinLayers3D.DISTANCE));

        reg(54, "Frame Time Graph", "Frame times of the last frames, average FPS and 1% lows.", ModCategory.HUD,
                () -> Nelianoptions.frameGraphEnabled,
                v -> Nelianoptions.frameGraphEnabled = v);

        reg(55, "Fast Text", "Draws text in one go and reuses text that has not changed. Large gain with many nametags, holograms and long tab lists.", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.fastTextEnabled,
                v -> Nelianoptions.fastTextEnabled = v);

        // sliders/colours of the mods above (their on/off state stays in Nelianoptions)
        ModManager.init(new java.io.File(NelianPlatform.minecraftDir(), "nelian_mods.properties"));
    }

    private static NelianMod reg(int id, String name, String description, ModCategory category,
                                 BooleanSupplier getter, Consumer<Boolean> setter) {
        return ModManager.register(new NelianMod(name, description, category).id(id).state(getter, setter));
    }

    private static Function<GuiScreen, GuiScreen> screen(Function<GuiNelianOverlay, GuiScreen> factory) {
        return parent -> factory.apply((GuiNelianOverlay) parent);
    }
}
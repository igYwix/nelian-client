package client.Nelian.gui;

import client.Nelian.NelianPlatform;
import client.Nelian.Nelianoptions;
import client.Nelian.mods.Fullbright;
import client.Nelian.mods.core.ModCategory;
import client.Nelian.mods.core.ModManager;
import client.Nelian.mods.core.NelianMod;
import java.io.File;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;

/**
 * The mods of the 1.21 port. Ids and names are the same as in the 1.8.9 client (same
 * {@code optionsnl.txt} keys), so a player's choices carry over. Mods that are not ported yet are
 * simply not registered; see PORTING.md.
 */
public final class LegacyMods {

    private static boolean registered;

    private LegacyMods() {
    }

    public static synchronized void ensureRegistered() {
        if (registered) return;
        registered = true;

        reg(0, "Hitboxes", "Draw entity hitboxes (same as F3 + B).", ModCategory.VISUALS,
                () -> Nelianoptions.hitboxesEnabled,
                v -> Nelianoptions.hitboxesEnabled = v)
                .onToggle(LegacyMods::applyHitboxes)
                .settingsScreen(GuiHitboxSettings::new);

        reg(1, "Crosshair", "Crosshair overlay customization.", ModCategory.HUD,
                () -> Nelianoptions.crosshairEnabled,
                v -> Nelianoptions.crosshairEnabled = v)
                .settingsScreen(GuiCrosshairSettings::new);

        reg(2, "Nametags", "Restyle nametags with HUD backgrounds and show your own.", ModCategory.VISUALS,
                () -> Nelianoptions.nametagsEnabled,
                v -> Nelianoptions.nametagsEnabled = v)
                .settingsScreen(GuiNametagSettings::new);

        reg(3, "FPS Display", "Real time performance frame counter.", ModCategory.HUD,
                () -> Nelianoptions.fpsEnabled,
                v -> Nelianoptions.fpsEnabled = v);

        reg(4, "CPS Display", "Tracks left & right clicks per second.", ModCategory.HUD,
                () -> Nelianoptions.cpsEnabled,
                v -> Nelianoptions.cpsEnabled = v)
                .settingsScreen(GuiCpsSettings::new);

        reg(5, "Freelook", "360 degree camera rotation control.", ModCategory.CAMERA,
                () -> Nelianoptions.freelookEnabled,
                v -> Nelianoptions.freelookEnabled = v)
                .disabledWhen(() -> client.Nelian.mods.Freelook.isHypixel() ? "Freelook is disabled on Hypixel." : null);

        // Raw Input: 1.21 has raw mouse input built in (GLFW), so the mod drives vanilla's option.
        reg(30, "Raw Input", "Reads mouse movement straight from the system, without acceleration. Turn off if aiming feels wrong.", ModCategory.CAMERA,
                () -> Nelianoptions.rawInputEnabled,
                v -> Nelianoptions.rawInputEnabled = v)
                .onToggle(LegacyMods::applyRawInput);

        reg(6, "No Hurt Cam", "No camera shake when you take damage.", ModCategory.CAMERA,
                () -> Nelianoptions.shakeDisableHurtCam,
                v -> Nelianoptions.shakeDisableHurtCam = v);

        reg(31, "Reduce Bobbing", "Turns off view bobbing while walking.", ModCategory.CAMERA,
                () -> Nelianoptions.shakeMinimalizeBobbing,
                v -> Nelianoptions.shakeMinimalizeBobbing = v);

        reg(7, "Keystrokes", "Displays your WASD movement keys.", ModCategory.HUD,
                () -> Nelianoptions.keystrokesEnabled,
                v -> Nelianoptions.keystrokesEnabled = v)
                .settingsScreen(GuiKeystrokesSettings::new);

        reg(8, "Nelian Font", "Smooth antialiased TrueType font.", ModCategory.MISC,
                () -> Nelianoptions.nelianFontEnabled,
                v -> { Nelianoptions.nelianFontEnabled = v; client.Nelian.Render.font.NelianFont.changed(); });

        reg(9, "Custom Loading Art", "Use custom loading screen artwork.", ModCategory.MISC,
                () -> Nelianoptions.IsCustomLoadingArtEnabled,
                v -> Nelianoptions.IsCustomLoadingArtEnabled = v);

        reg(10, "Better Zoom", "Hold C to zoom, with a smooth animation. Scroll to zoom further.", ModCategory.CAMERA,
                () -> Nelianoptions.betterZoomEnabled,
                v -> Nelianoptions.betterZoomEnabled = v);

        NelianMod autoGG = reg(11, "Auto GG", "Sends GG when a game ends.", ModCategory.MISC,
                () -> Nelianoptions.autoGGEnabled,
                v -> Nelianoptions.autoGGEnabled = v);
        autoGG.add(client.Nelian.mods.AutoGG.MESSAGE);
        autoGG.settingsScreen(parent -> new GuiSettingGrid(parent, "Auto GG")
                .section("Message", client.Nelian.mods.AutoGG.MESSAGE));

        reg(14, "Better First Person", "Customize your first person view.", ModCategory.VISUALS,
                () -> Nelianoptions.betterHandEnabled,
                v -> Nelianoptions.betterHandEnabled = v)
                .settingsScreen(GuiBetterHandSettings::new);

        reg(15, "Full Bright", "No shadows, raw renders.", ModCategory.WORLD,
                () -> Nelianoptions.fullbrightEnabled,
                v -> Nelianoptions.fullbrightEnabled = v)
                .onToggle(Fullbright::setEnabled);

        reg(16, "Time Changer", "Change the world time & sky.", ModCategory.WORLD,
                () -> Nelianoptions.timeChangerEnabled,
                v -> Nelianoptions.timeChangerEnabled = v)
                .settingsScreen(GuiTimeChangerSettings::new);

        reg(17, "Motion Blur", "Smooth blur trails when moving.", ModCategory.VISUALS,
                () -> Nelianoptions.motionBlurEnabled,
                v -> Nelianoptions.motionBlurEnabled = v)
                .settingsScreen(GuiMotionBlurSettings::new);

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
                .settingsScreen(GuiScoreboardSettings::new);

        reg(25, "Tab List", "Restyle the player list shown with Tab.", ModCategory.HUD,
                () -> Nelianoptions.tabHudEnabled,
                v -> Nelianoptions.tabHudEnabled = v)
                .settingsScreen(GuiTabListSettings::new);

        reg(27, "Entity Culling", "Skips mobs, items and block entities hidden behind walls. Players are always drawn.", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.entityCullingEnabled,
                v -> Nelianoptions.entityCullingEnabled = v);

        reg(28, "Particle Culling", "Skips particles outside the camera view.", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.particleCullingEnabled,
                v -> Nelianoptions.particleCullingEnabled = v)
                .disabledWhen(() -> "Built into Minecraft 1.21");

        reg(29, "Custom Hotbar", "Rounded hotbar with a sliding selection. Move and scale it in the HUD editor.", ModCategory.HUD,
                () -> Nelianoptions.customHotbarEnabled,
                v -> Nelianoptions.customHotbarEnabled = v);

        reg(26, "Glass HUD", "Frosted glass behind HUD widgets. Turn off for a flat background and a few more FPS.", ModCategory.HUD,
                () -> Nelianoptions.hudGlassEnabled,
                v -> Nelianoptions.hudGlassEnabled = v);

        // ---- visual mods (same ids, names and settings as 1.8.9)
        NelianMod blockOverlay = reg(32, "Block Overlay", "Outline and fill the block you are looking at.", ModCategory.VISUALS,
                () -> Nelianoptions.blockOverlayEnabled,
                v -> Nelianoptions.blockOverlayEnabled = v);
        blockOverlay.add(client.Nelian.mods.VisualMods.BO_OUTLINE);
        blockOverlay.add(client.Nelian.mods.VisualMods.BO_WIDTH);
        blockOverlay.add(client.Nelian.mods.VisualMods.BO_FILL);
        blockOverlay.add(client.Nelian.mods.VisualMods.BO_FILL_COLOR);
        blockOverlay.add(client.Nelian.mods.VisualMods.BO_RAINBOW);
        blockOverlay.add(client.Nelian.mods.VisualMods.BO_RAINBOW_SPEED);
        blockOverlay.settingsScreen(parent -> new GuiSettingGrid(parent, "Block Overlay")
                .section("Outline", client.Nelian.mods.VisualMods.BO_OUTLINE, client.Nelian.mods.VisualMods.BO_WIDTH)
                .section("Fill", client.Nelian.mods.VisualMods.BO_FILL, client.Nelian.mods.VisualMods.BO_FILL_COLOR)
                .section("Effects", client.Nelian.mods.VisualMods.BO_RAINBOW, client.Nelian.mods.VisualMods.BO_RAINBOW_SPEED));

        NelianMod atmosphere = reg(34, "Atmosphere", "Client side weather, fog distance and sky tint.", ModCategory.WORLD,
                () -> Nelianoptions.atmosphereEnabled,
                v -> Nelianoptions.atmosphereEnabled = v);
        atmosphere.add(client.Nelian.mods.Atmosphere.AT_WEATHER);
        atmosphere.add(client.Nelian.mods.Atmosphere.AT_FOG);
        atmosphere.add(client.Nelian.mods.Atmosphere.AT_TINT);
        atmosphere.add(client.Nelian.mods.Atmosphere.AT_TINT_COLOR);
        atmosphere.settingsScreen(parent -> new GuiSettingGrid(parent, "Atmosphere")
                .section("Weather & Fog", client.Nelian.mods.Atmosphere.AT_WEATHER, client.Nelian.mods.Atmosphere.AT_FOG)
                .section("Sky Tint", client.Nelian.mods.Atmosphere.AT_TINT, client.Nelian.mods.Atmosphere.AT_TINT_COLOR));

        NelianMod hitColor = reg(35, "Hit Color", "Change the red flash on entities you hit.", ModCategory.VISUALS,
                () -> Nelianoptions.hitColorEnabled,
                v -> Nelianoptions.hitColorEnabled = v);
        hitColor.add(client.Nelian.mods.VisualMods.HC_COLOR);
        hitColor.add(client.Nelian.mods.VisualMods.HC_RAINBOW);
        hitColor.settingsScreen(parent -> new GuiSettingGrid(parent, "Hit Color")
                .section("Appearance", client.Nelian.mods.VisualMods.HC_COLOR, client.Nelian.mods.VisualMods.HC_RAINBOW));

        NelianMod itemPhysics = reg(36, "Item Physics", "Dropped items lie flat on the ground instead of floating.", ModCategory.WORLD,
                () -> Nelianoptions.itemPhysicsEnabled,
                v -> Nelianoptions.itemPhysicsEnabled = v);
        itemPhysics.add(client.Nelian.mods.ItemPhysics.IP_SPIN);
        itemPhysics.settingsScreen(parent -> new GuiSettingGrid(parent, "Item Physics")
                .section("Motion", client.Nelian.mods.ItemPhysics.IP_SPIN));

        NelianMod particles = reg(37, "Particles", "More crit and sharpness particles when you hit.", ModCategory.WORLD,
                () -> Nelianoptions.particlesEnabled,
                v -> Nelianoptions.particlesEnabled = v);
        particles.add(client.Nelian.mods.VisualMods.PT_MULTIPLIER);
        particles.add(client.Nelian.mods.VisualMods.PT_ALWAYS_CRIT);
        particles.add(client.Nelian.mods.VisualMods.PT_ALWAYS_SHARP);
        particles.settingsScreen(parent -> new GuiSettingGrid(parent, "Particles")
                .section("Amount", client.Nelian.mods.VisualMods.PT_MULTIPLIER)
                .section("On Every Hit", client.Nelian.mods.VisualMods.PT_ALWAYS_CRIT, client.Nelian.mods.VisualMods.PT_ALWAYS_SHARP));

        NelianMod overlays = reg(38, "Overlay Tweaks", "Lower fire and shield, hide pumpkin and water overlays.", ModCategory.VISUALS,
                () -> Nelianoptions.overlayTweaksEnabled,
                v -> Nelianoptions.overlayTweaksEnabled = v);
        overlays.add(client.Nelian.mods.VisualMods.OT_FIRE_HEIGHT);
        overlays.add(client.Nelian.mods.VisualMods.OT_FIRE_OPACITY);
        overlays.add(client.Nelian.mods.VisualMods.OT_HIDE_PUMPKIN);
        overlays.add(client.Nelian.mods.VisualMods.OT_HIDE_WATER);
        overlays.add(client.Nelian.mods.VisualMods.OT_LOWER_SHIELD);
        overlays.add(client.Nelian.mods.VisualMods.OT_SHIELD_HEIGHT);
        overlays.settingsScreen(parent -> new GuiSettingGrid(parent, "Overlay Tweaks")
                .section("Fire", client.Nelian.mods.VisualMods.OT_FIRE_HEIGHT, client.Nelian.mods.VisualMods.OT_FIRE_OPACITY)
                .section("Screen Overlays", client.Nelian.mods.VisualMods.OT_HIDE_PUMPKIN, client.Nelian.mods.VisualMods.OT_HIDE_WATER)
                .section("Shield", client.Nelian.mods.VisualMods.OT_LOWER_SHIELD, client.Nelian.mods.VisualMods.OT_SHIELD_HEIGHT));

        reg(46, "2D Items", "Dropped items face you as flat sprites instead of spinning.", ModCategory.WORLD,
                () -> Nelianoptions.flatItemsEnabled,
                v -> Nelianoptions.flatItemsEnabled = v)
                .disabledWhen(() -> Nelianoptions.itemPhysicsEnabled ? "Item Physics is on" : null);

        reg(12, "Cape Physics", "Enable cape animation physics.", ModCategory.VISUALS,
                () -> Nelianoptions.CapeFizik,
                v -> Nelianoptions.CapeFizik = v);

        reg(13, "Better Chat", "Better chat interface.", ModCategory.MISC,
                () -> Nelianoptions.betterChatEnabled,
                v -> Nelianoptions.betterChatEnabled = v)
                .settingsScreen(GuiBetterChatSettings::new);

        NelianMod shield = reg(48, "Shield Status", "Shows if a shield works: green ready, yellow raising, red while an axe has it disabled. Yours and other players'.", ModCategory.VISUALS,
                () -> Nelianoptions.shieldStatusEnabled,
                v -> Nelianoptions.shieldStatusEnabled = v);
        shield.add(client.Nelian.mods.ShieldStatus.READY);
        shield.add(client.Nelian.mods.ShieldStatus.RAISING);
        shield.add(client.Nelian.mods.ShieldStatus.DISABLED);
        shield.add(client.Nelian.mods.ShieldStatus.FADE);
        shield.add(client.Nelian.mods.ShieldStatus.SHOW_READY);
        shield.add(client.Nelian.mods.ShieldStatus.THIRD_PERSON);
        shield.add(client.Nelian.mods.ShieldStatus.OTHERS);
        shield.settingsScreen(parent -> new GuiSettingGrid(parent, "Shield Status")
                .section("Colors", client.Nelian.mods.ShieldStatus.READY, client.Nelian.mods.ShieldStatus.RAISING, client.Nelian.mods.ShieldStatus.DISABLED)
                .section("Behavior", client.Nelian.mods.ShieldStatus.FADE, client.Nelian.mods.ShieldStatus.SHOW_READY, client.Nelian.mods.ShieldStatus.THIRD_PERSON, client.Nelian.mods.ShieldStatus.OTHERS));

        reg(49, "Disable Narrator", "Turns the narrator off everywhere, including the Ctrl+B shortcut.", ModCategory.MISC,
                () -> Nelianoptions.disableNarratorEnabled,
                v -> {
                    Nelianoptions.disableNarratorEnabled = v;
                    if (v && net.minecraft.client.Minecraft.getInstance().getNarrator() != null) {
                        net.minecraft.client.Minecraft.getInstance().getNarrator().nelianSilence();
                    }
                });

        NelianMod shinyPots = reg(44, "Shiny Pots", "Stronger potion glint in the potion's own color.", ModCategory.VISUALS,
                () -> Nelianoptions.shinyPotsEnabled,
                v -> Nelianoptions.shinyPotsEnabled = v);
        shinyPots.add(client.Nelian.mods.ShinyPots.STRENGTH);
        shinyPots.add(client.Nelian.mods.ShinyPots.POTION_COLOR);
        shinyPots.settingsScreen(parent -> new GuiSettingGrid(parent, "Shiny Pots")
                .section("Glint", client.Nelian.mods.ShinyPots.STRENGTH, client.Nelian.mods.ShinyPots.POTION_COLOR));

        NelianMod fov = reg(45, "FOV Mod", "Keeps your FOV steady when sprinting, with speed or slowness.", ModCategory.CAMERA,
                () -> Nelianoptions.fovModEnabled,
                v -> Nelianoptions.fovModEnabled = v);
        fov.add(client.Nelian.mods.VisualMods.FOV_MOVEMENT);
        fov.add(client.Nelian.mods.VisualMods.FOV_FLYING);
        fov.add(client.Nelian.mods.VisualMods.FOV_BOW);
        fov.settingsScreen(parent -> new GuiSettingGrid(parent, "FOV Mod")
                .section("Field of View", client.Nelian.mods.VisualMods.FOV_MOVEMENT, client.Nelian.mods.VisualMods.FOV_FLYING)
                .section("Bow", client.Nelian.mods.VisualMods.FOV_BOW));

        NelianMod tntTimer = reg(47, "TNT Timer", "Seconds left until lit TNT explodes, shown above it in your Nametags style.", ModCategory.VISUALS,
                () -> Nelianoptions.tntTimerEnabled,
                v -> Nelianoptions.tntTimerEnabled = v);
        tntTimer.add(client.Nelian.mods.TntTimer.FORMAT);
        tntTimer.add(client.Nelian.mods.TntTimer.COLOR_BY_TIME);
        tntTimer.add(client.Nelian.mods.TntTimer.MAX_DISTANCE);
        tntTimer.settingsScreen(parent -> new GuiSettingGrid(parent, "TNT Timer")
                .section("Label", client.Nelian.mods.TntTimer.FORMAT, client.Nelian.mods.TntTimer.COLOR_BY_TIME)
                .section("Range", client.Nelian.mods.TntTimer.MAX_DISTANCE));

        reg(50, "Badge & Cosmetic Manager", "Show your Nelian badge and cosmetics to other players. Off: nothing is sent, cosmetics are only visible to you.", ModCategory.NETWORK,
                () -> Nelianoptions.badgeSharingEnabled,
                v -> Nelianoptions.badgeSharingEnabled = v);

        // ---- optimizations (same ids, names and settings as 1.8.9)
        NelianMod bgFps = reg(39, "Background FPS", "Lower FPS while the game is in the background or minimized. Saves battery and heat.", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.backgroundFpsEnabled,
                v -> Nelianoptions.backgroundFpsEnabled = v);
        bgFps.add(client.Nelian.mods.OptimizationMods.BG_FPS);
        bgFps.add(client.Nelian.mods.OptimizationMods.BG_MINIMIZED_FPS);
        bgFps.settingsScreen(parent -> new GuiSettingGrid(parent, "Background FPS")
                .section("Frame Limit", client.Nelian.mods.OptimizationMods.BG_FPS, client.Nelian.mods.OptimizationMods.BG_MINIMIZED_FPS));

        reg(40, "Chunk Update Limit", "Spreads chunk rebuilds over time for smoother frames when loading new areas.", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.chunkUpdateLimitEnabled,
                v -> Nelianoptions.chunkUpdateLimitEnabled = v)
                .disabledWhen(() -> "Built into Minecraft 1.21 (chunks build in the background)");

        NelianMod limits = reg(41, "Render Distance Limits", "Skips far away mobs, signs, skulls and banners. Big gains in busy lobbies.", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.renderLimitsEnabled,
                v -> Nelianoptions.renderLimitsEnabled = v);
        limits.add(client.Nelian.mods.OptimizationMods.RD_ENTITY);
        limits.add(client.Nelian.mods.OptimizationMods.RD_TILE);
        limits.add(client.Nelian.mods.OptimizationMods.RD_PLAYERS);
        limits.settingsScreen(parent -> new GuiSettingGrid(parent, "Render Distance Limits")
                .section("Entities", client.Nelian.mods.OptimizationMods.RD_ENTITY, client.Nelian.mods.OptimizationMods.RD_PLAYERS)
                .section("Blocks", client.Nelian.mods.OptimizationMods.RD_TILE));

        NelianMod particleLimit = reg(42, "Particle Limit", "Caps how many particles exist at once (explosions, potions).", ModCategory.OPTIMIZATION,
                () -> Nelianoptions.particleLimitEnabled,
                v -> Nelianoptions.particleLimitEnabled = v);
        particleLimit.add(client.Nelian.mods.OptimizationMods.PL_MAX);
        particleLimit.settingsScreen(parent -> new GuiSettingGrid(parent, "Particle Limit")
                .section("Limit", client.Nelian.mods.OptimizationMods.PL_MAX));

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

        ModManager.init(new File(NelianPlatform.minecraftDir(), "nelian_mods.properties"));
    }

    public static void applyRawInput(boolean on) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.options == null) return;
        mc.options.rawMouseInput().set(on);
        mc.options.save();
    }

    /** Vanilla's hitbox debug entry is the renderer; keep it in step with the mod. */
    public static void applyHitboxes(boolean on) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.debugEntries == null) return;
        if (mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES) != on) {
            mc.debugEntries.toggleStatus(DebugScreenEntries.ENTITY_HITBOXES);
        }
    }

    private static NelianMod reg(int id, String name, String description, ModCategory category,
                                 BooleanSupplier getter, Consumer<Boolean> setter) {
        return ModManager.register(new NelianMod(name, description, category).id(id).state(getter, setter));
    }
}

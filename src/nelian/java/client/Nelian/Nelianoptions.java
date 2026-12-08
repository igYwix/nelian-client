package client.Nelian;

import java.io.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;


import java.nio.charset.StandardCharsets;


public class Nelianoptions {

    private static final String DIR_PATH  =
            NelianPlatform.minecraftDir().getPath() + File.separator;

    private static final String FILE_PATH = DIR_PATH + File.separator + "optionsnl.txt";

    /**
     * Where HUD elements sit and how big they are. 1.21 keeps these in its own file in its game
     * folder ({@link #hudFile()}): mod toggles and settings stay shared with 1.8.9 through
     * optionsnl.txt, but 1.8.9's positions don't fit 1.21's screen. In optionsnl.txt these keys
     * keep whatever 1.8.9 wrote.
     */
    private static final java.util.Set<String> HUD_LAYOUT_KEYS = new java.util.HashSet<String>(java.util.Arrays.asList(
            "fpsX",
            "fpsY",
            "fpsScale",
            "cpsX",
            "cpsY",
            "cpsScale",
            "keystrokesX",
            "keystrokesY",
            "potionHudX",
            "potionHudY",
            "potionHudScale",
            "armorHudX",
            "armorHudY",
            "armorHudScale",
            "resourcesHudX",
            "resourcesHudY",
            "resourcesHudScale",
            "mediaHudX",
            "mediaHudY",
            "mediaHudScale",
            "serverIpHudX",
            "serverIpHudY",
            "serverIpHudScale",
            "texturePackHudX",
            "texturePackHudY",
            "texturePackHudScale",
            "customHotbarX",
            "customHotbarY",
            "customHotbarScale",
            "scoreboardHudX",
            "scoreboardHudY",
            "scoreboardHudScale",
            "scoreboardHudBoxW",
            "scoreboardHudBoxH",
            "hudRefW",
            "hudRefH",
            "frameGraphX",
            "frameGraphY",
            "frameGraphScale"));

    private static File hudFile() {
        return new File(NelianPlatform.gameDir(), "optionsnl_hud.txt");
    }

    /** key:value lines of a file (comments and blank lines skipped); empty if it can't be read. */
    private static java.util.Map<String, String> readKeyValues(File file) {
        java.util.Map<String, String> out = new java.util.LinkedHashMap<String, String>();
        if (!file.isFile()) return out;
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int sep = line.indexOf(':');
                if (sep < 0) continue;
                out.put(line.substring(0, sep).trim(), line.substring(sep + 1).trim());
            }
        } catch (IOException ignored) {
        }
        return out;
    }
    public static int hudRefW = 0, hudRefH = 0;
    public static boolean keystrokesEnabled = false; 
    public static boolean CapeFizik = true; 
    public static boolean motionBlurEnabled = false;
    public static int     motionBlurStrength = 70;
    // Interface tab (same keys as 1.8.9, shared through optionsnl.txt). uiGlass has no 1.21
    // renderer (no liquid glass here) and is only kept so 1.8.9's value survives.
    public static boolean uiReduceMotion = false;
    public static boolean uiGlass = false;
    public static int uiBlurLevel = 40;           // 0..200 %, 40 = the vanilla Menu Background Blur
    public static int uiTransparencyLevel = 100;  // 0..100 %, 100 = current look
    public static String uiTheme = "Default";     // Default / OLED / Graphite
    public static boolean hitboxesEnabled   = false;
    public static boolean crosshairEnabled  = false;
    public static boolean nametagsEnabled   = true;
    public static boolean fpsEnabled        = true;
    public static boolean hudGlassEnabled   = true;
    public static boolean entityCullingEnabled = true;
    public static boolean particleCullingEnabled = true;
    public static boolean rawInputEnabled = true;
    public static boolean cpsEnabled        = false;
    public static boolean freelookEnabled   = false;
    public static boolean cameraModsEnabled = false;
    public static boolean blockOverlayEnabled  = false;
    public static boolean leftHandEnabled      = false;
    public static boolean atmosphereEnabled    = false;
    public static boolean hitColorEnabled      = false;
    public static boolean itemPhysicsEnabled   = false;
    public static boolean particlesEnabled     = false;
    public static boolean overlayTweaksEnabled = false;
    public static boolean backgroundFpsEnabled = true;
    public static boolean chunkUpdateLimitEnabled = false;
    public static boolean renderLimitsEnabled = false;
    public static boolean particleLimitEnabled = false;
    public static boolean oldAnimationsEnabled = false;
    public static boolean fovModEnabled = false;
    public static boolean flatItemsEnabled = false;
    public static boolean shinyPotsEnabled = false;
    public static boolean shieldStatusEnabled = false;
    public static boolean IsCustomLoadingArtEnabled = false;
    public static int keystrokesX = 5;
    public static int keystrokesY = 60;
    public static boolean freelookForcedOffByHypixel = false;
    public static boolean betterZoomEnabled = true;
    public static boolean autoGGEnabled     = false;
    public static boolean betterHandEnabled = false;
    public static boolean overlayEnabled = false;  
    public static int overlayRed   = 100;  
    public static int overlayGreen = 200; 
    public static int overlayBlue  = 255;   
    public static float overlaySpeed = 100.0F;
    public static boolean tabHudEnabled = false;
    public static boolean tabHudRounded = true;
    public static int tabHudRadius = 6;
    public static int tabHudOpacity = 50;
    public static boolean tabHudRowBackground = true;
    public static boolean tabHudHeads = true;
    public static boolean tabHudPing = true;
    public static boolean tabHudPingNumber = false;
    public static boolean tabHudHeaderFooter = true;
    public static boolean tabHudShadow = true;
    public static boolean tabHudHighlightSelf = true;
    public static int tabHudRowHeight = 10;
    public static int tabHudColumnRows = 20;
    public static float tabHudScale = 1.0F;
    public static float overlayIntensity = 70.0F;   
    public static boolean overlayMovementReaction = true; 
    public static boolean fullbrightEnabled = false;
    public static boolean timeChangerEnabled  = false;
    public static boolean timeChangerAdvanced = false;
    public static int     timeChangerTime     = 6000;
    public static boolean timeChangerFreeze   = true;
    public static boolean timeChangerSmooth   = true;
    public static int     skyStyle            = 0;
    public static int     skyZenith           = 0x2B0F54;
    public static int     skyHorizon          = 0xFF6EC7;
    public static int     skySun              = 0xFFE066;
    public static int     skyAurora           = 0x00E5FF;
    public static int     skyParamA           = 70;
    public static int     skyParamB           = 50;
    public static int     skyParamC           = 55;
    /** Saved settings of the skies that are not selected: "style=z,h,s,a,pa,pb,pc;...". */
    public static String  skySaved            = "";
    public static int     skyCycleSpeed       = 100;
    public static boolean scoreboardHudRounded = true;
    public static int scoreboardHudRadius = 4;
    public static int scoreboardHudOpacity = 35; 
    public static boolean scoreboardHudShowTitle = true;
    public static int scoreboardHudNumberColor = 0xFF5555;
    public static int keystrokesKeySize = 30;
    public static int keystrokesGap = 3;
    public static int keystrokesColorNormal = 0xAA1A1A1A;
    public static int keystrokesColorPressed = 0xAA8EFFFF;
    public static int keystrokesColorText = 0xFFFFFFFF;
    public static float keystrokesAnimationSpeed = 0.20F;
    public static boolean keystrokesShowLMB = true;
    public static boolean keystrokesShowRMB = true;
    public static boolean keystrokesShowSpace = true;
    public static boolean keystrokesShowWASD = true;
    public static boolean keystrokesShowCPS = true;
    public static boolean keystrokesBackground = true;
    public static boolean keystrokesRoundedCorners = true;
    public static int keystrokesCornerRadius = 5;
    public static boolean nelianFontEnabled = true;
    public static boolean chatBackgroundWhenClosed = true;
    public static boolean betterChatEnabled = true;
    public static int betterChatWidth = 320;
    public static int betterChatHeight = 130;
    public static int betterChatBackgroundOpacity = 110;
    public static int betterChatCornerRadius = 6;
    public static int betterChatFadeDuration = 350;
    public static boolean betterChatAnimation = true;
    public static boolean betterChatInputCentered = false;
    public static boolean betterChatLightTheme = false;
    public static boolean betterChatPlayerHeads = false;
    public static int cosmeticHat = 0;
    public static boolean cosmeticWings = false;
    public static int cosmeticWingLeftColor = 0xFF8A2BE2;
    public static int cosmeticWingRightColor = 0xFF35C9FF;
    public static boolean cosmeticEars = false;
    public static boolean cosmeticDragonHead = false;
    public static boolean cosmeticButt = false;
    public static int cosmeticCompanion = 0;
    public static int cosmeticFlip = 0;
    public static int cosmeticHatColor = 0xFF3F51B5;
    public static boolean cosmeticHalo = false;
    public static int cosmeticHaloColor = 0xFFFFC94A;
    public static int cosmeticEarColor = 0xFF242424;
    public static boolean cosmeticScarf = false;
    public static int cosmeticScarfColor = 0xFFE53935;
    public static int handHeight = 0;
    public static int handDistance = 0;
    public static int     crosshairColor     = 0xFFFFFFFF;
    public static int     crosshairGap       = 0;
    public static int     crosshairLength    = 4;
    public static int     crosshairThickness = 1;
    public static int     crosshairAlpha     = 255;
    public static boolean crosshairDot       = false;
    public static boolean crosshairRainbow   = false;
    public static boolean crosshairCustom    = false;
    public static String crosshairCustomPixels = "";
    public static boolean crosshairVanillaBlending = true;
    public static int handItemScale = 100;
    public static int handArmScale  = 100;
    public static int cpsMinCPS = 6;
    public static int cpsMidCPS = 10;
    public static int cpsHighCPS = 15;
    public static int cpsVeryHighCPS = 20;
    public static boolean cpsShowLeft = true;
    public static boolean cpsShowRight = true;
    public static boolean cpsShowTotal = true;
    public static boolean cpsShowBackground = true;
    public static int cpsColorLow = 0xFFAAAAAA;
    public static int cpsColorMedium = 0xFF55FF55;
    public static int cpsColorHigh = 0xFFFFAA55;
    public static int cpsColorVeryHigh = 0xFFFF5555;
    public static boolean shakeDisableHurtCam = false; 
    public static boolean shakeMinimalizeBobbing = false;
    public static boolean minimalizeShakeEnabled = false;
    public static boolean ShowNametagEnabled = false;
    // Nametags mod (id 2)
    public static boolean nametagShowOwn = true;
    public static boolean nametagTextShadow = true;
    public static boolean nametagThroughWalls = true;
    public static int nametagBackground = 2;          // 0 none, 1 vanilla, 2 HUD
    public static int nametagBgOpacity = 60;          // 0..100
    public static int nametagBgColor = 0x0E0E14;      // RGB
    public static float nametagRadius = 3.0F;         // 0..5, HUD style only
    public static boolean nametagBorder = true;
    public static float nametagScale = 1.0F;          // 0.5..1.5
    public static boolean tntTimerEnabled = false;
    public static boolean disableNarratorEnabled = true;
    /** Network tab: share the Nelian badge and cosmetics with other players (Firebase presence). */
    public static boolean badgeSharingEnabled = true;
    /** Nick Hider (mod id 51); its settings live in NickHider / nelian_mods.properties. */
    public static boolean nickHiderEnabled = false;
    /** Screenshot mod (id 52): preview toast + chat buttons after F2. */
    public static boolean screenshotModEnabled = true;
    /** 3D Skin Layers (id 53): outer skin layer as voxels; settings in SkinLayers3D / nelian_mods.properties. */
    public static boolean skinLayers3dEnabled = false;
    /** Frame Time Graph (id 54). Position/scale are HUD layout keys (optionsnl_hud.txt). */
    public static boolean frameGraphEnabled = false;
    public static int frameGraphX = 5, frameGraphY = 250;
    public static float frameGraphScale = 1.0F;
    public static boolean tntTimerShowProgress = true; 
    public static boolean tntTimerShowSeconds = true;
    public static int tntTimerPosition = 1;
    public static int fpsX = 5;
    public static int fpsY = 5;
    public static float fpsScale = 1.0F;
    public static float cpsScale = 1.0F;
    public static int cpsX = 5;
    public static int cpsY = 30;
    public static boolean potionHudEnabled, armorHudEnabled, resourcesHudEnabled, mediaHudEnabled, serverIpHudEnabled, texturePackHudEnabled;
    public static int potionHudX = 5, potionHudY = 90;
    public static int armorHudX = 5, armorHudY = 120;
    public static int resourcesHudX = 5, resourcesHudY = 150;
    public static int mediaHudX = 5, mediaHudY = 180;
    public static int serverIpHudX = 5, serverIpHudY = 210;
    public static int texturePackHudX = 5, texturePackHudY = 240;
    public static float potionHudScale = 1.0F, armorHudScale = 1.0F, resourcesHudScale = 1.0F;
    public static float mediaHudScale = 1.0F, serverIpHudScale = 1.0F, texturePackHudScale = 1.0F;
    public static float hitboxRed = 1.0f;
    public static float hitboxGreen = 1.0f;
    public static float hitboxBlue = 1.0f;
    public static float hitboxAlpha = 0.5f;
    public static int hitboxLineThickness = 2;
    public static boolean hitboxUseCustomColor = false;
    public static boolean hitboxShowEyeHeight = true;
    public static boolean hitboxShowLookVector = true;
    private static final Logger LOGGER = LogManager.getLogger();
    public static boolean scoreboardHudEnabled = false;
    public static int scoreboardHudX = -1, scoreboardHudY = -1;
    // size of the box when it was placed (the saved position is anchored to its nearest edge)
    public static int scoreboardHudBoxW = 0, scoreboardHudBoxH = 0;
    public static boolean customHotbarEnabled = false;
    public static int customHotbarX = -1, customHotbarY = -1;
    public static float customHotbarScale = 1.0F;
    public static float scoreboardHudScale = 1.0F;
    public static boolean scoreboardHudNumbers = true; 
    public static boolean scoreboardHudBackground = true;
    public static boolean scoreboardHudShadow = true;
    public static void load() {
        File file = new File(FILE_PATH);
        if (!file.exists()) {
            save(); 
            return;
        }
   
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int sep = line.indexOf(':');
                if (sep < 0) continue;
                String key = line.substring(0, sep).trim();
                String val = line.substring(sep + 1).trim();
                if (HUD_LAYOUT_KEYS.contains(key)) continue; // 1.8.9's layout, see HUD_LAYOUT_KEYS
                applyOption(key, val);
            }
        } catch (IOException e) {
        }
        for (java.util.Map.Entry<String, String> e : readKeyValues(hudFile()).entrySet()) {
            if (HUD_LAYOUT_KEYS.contains(e.getKey())) applyOption(e.getKey(), e.getValue());
        }
        // Reduce Motion was split into No Hurt Cam and Reduce Bobbing (Camera tab). Its two options
        // used to count only while Reduce Motion itself was on; carry that over once.
        if (!cameraModsEnabled) {
            shakeDisableHurtCam = false;
            shakeMinimalizeBobbing = false;
            cameraModsEnabled = true;
        }
    }

    public static void save() {
        try {
            File dir = new File(DIR_PATH);
            if (!dir.exists()) dir.mkdirs();

            File file = new File(FILE_PATH);
            java.util.Map<String, String> shared = readKeyValues(file);
            StringWriter buffer = new StringWriter();
            try (PrintWriter pw = new PrintWriter(buffer)) {

                pw.println("# Nelian Client Options");
                pw.println("# You can edit your in-game options from here!");
                pw.println("# Its probably better if you don't touch these from here though. :D");
                pw.println();

                pw.println("# === MOD TOGGLES ===");
                pw.println("cape:"   + b(CapeFizik));
                pw.println("hitboxes:"   + b(hitboxesEnabled));
                pw.println("crosshair:"  + b(crosshairEnabled));
                pw.println("nametags:"   + b(nametagsEnabled));
                pw.println("fps:"        + b(fpsEnabled));
                pw.println("hudGlass:"   + b(hudGlassEnabled));
                pw.println("entityCulling:" + b(entityCullingEnabled));
                pw.println("particleCulling:" + b(particleCullingEnabled));
                pw.println("rawInput:" + b(rawInputEnabled));
                pw.println("cps:"        + b(cpsEnabled));
                pw.println("freelook:"   + b(freelookEnabled));
                pw.println("minimalizeShake:"   + b(minimalizeShakeEnabled));
                pw.println("keystrokes:" + b(keystrokesEnabled));
                pw.println("Custom_Wallpaper:" + b(IsCustomLoadingArtEnabled));
                pw.println("betterZoom:" + b(betterZoomEnabled));
                pw.println("autoGG:" + b(autoGGEnabled));
                pw.println("betterHand:" + b(betterHandEnabled));
                pw.println("chatBackgroundWhenClosed:" + b(chatBackgroundWhenClosed));
                pw.println("betterChat:" + b(betterChatEnabled));
                pw.println("betterChatWidth:" + betterChatWidth);
                pw.println("betterChatHeight:" + betterChatHeight);
                pw.println("betterChatBackgroundOpacity:" + betterChatBackgroundOpacity);
                pw.println("betterChatCornerRadius:" + betterChatCornerRadius);
                pw.println("betterChatFadeDuration:" + betterChatFadeDuration);
                pw.println("betterChatAnimation:" + b(betterChatAnimation));
                pw.println("betterChatInputCentered:" + b(betterChatInputCentered));
                pw.println("betterChatLightTheme:" + b(betterChatLightTheme));
                pw.println("betterChatPlayerHeads:" + b(betterChatPlayerHeads));
                pw.println("cosmeticHat:" + cosmeticHat);
                pw.println("cosmeticWings:" + b(cosmeticWings));
                pw.println("cosmeticWingLeftColor:" + cosmeticWingLeftColor);
                pw.println("cosmeticWingRightColor:" + cosmeticWingRightColor);
                pw.println("cosmeticEars:" + b(cosmeticEars));
                pw.println("cosmeticDragonHead:" + b(cosmeticDragonHead));
                pw.println("cosmeticButt:" + b(cosmeticButt));
                pw.println("cosmeticCompanion:" + cosmeticCompanion);
                pw.println("cosmeticFlip:" + cosmeticFlip);
                pw.println("cosmeticHatColor:" + cosmeticHatColor);
                pw.println("cosmeticHalo:" + b(cosmeticHalo));
                pw.println("cosmeticHaloColor:" + cosmeticHaloColor);
                pw.println("cosmeticEarColor:" + cosmeticEarColor);
                pw.println("cosmeticScarf:" + b(cosmeticScarf));
                pw.println("cosmeticScarfColor:" + cosmeticScarfColor);
                pw.println("Fullbright:" + b(fullbrightEnabled));
                pw.println();

                pw.println("# === KEYSTROKES ===");
                pw.println("keystrokesKeySize:" + keystrokesKeySize);
                pw.println("keystrokesGap:" + keystrokesGap);
                pw.println("keystrokesX:" + keystrokesX);
                pw.println("keystrokesY:" + keystrokesY);
                pw.println("keystrokesColorNormal:" + (keystrokesColorNormal & 0xFFFFFFFFL));
                pw.println("keystrokesColorPressed:" + (keystrokesColorPressed & 0xFFFFFFFFL));
                pw.println("keystrokesColorText:" + (keystrokesColorText & 0xFFFFFFFFL));
                pw.println("keystrokesAnimationSpeed:" + keystrokesAnimationSpeed);
                pw.println("keystrokesShowLMB:" + b(keystrokesShowLMB));
                pw.println("keystrokesShowRMB:" + b(keystrokesShowRMB));
                pw.println("keystrokesShowSpace:" + b(keystrokesShowSpace));
                pw.println("keystrokesShowWASD:" + b(keystrokesShowWASD));
                pw.println("keystrokesShowCPS:" + b(keystrokesShowCPS));
                pw.println("keystrokesBackground:" + b(keystrokesBackground));
                pw.println("keystrokesRoundedCorners:" + b(keystrokesRoundedCorners));
                pw.println("keystrokesCornerRadius:" + keystrokesCornerRadius);
                pw.println();

                pw.println("# === CROSSHAIR ===");
                pw.println("crosshairColor:"     + (crosshairColor & 0xFFFFFFFFL));
                pw.println("crosshairGap:"       + crosshairGap);
                pw.println("crosshairLength:"    + crosshairLength);
                pw.println("crosshairThickness:" + crosshairThickness);
                pw.println("crosshairAlpha:"     + crosshairAlpha);
                pw.println("crosshairDot:"       + b(crosshairDot));
                pw.println("crosshairRainbow:"   + b(crosshairRainbow));
                pw.println("crosshairCustom:" + b(crosshairCustom));
                pw.println("crosshairCustomPixels:" + (crosshairCustomPixels == null ? "" : crosshairCustomPixels));
                pw.println("crosshairVanillaBlending:" + b(crosshairVanillaBlending));
                pw.println();

                pw.println("# === HITBOXES ===");
                pw.println("hitboxRed:" + hitboxRed);
                pw.println("hitboxGreen:" + hitboxGreen);
                pw.println("hitboxBlue:" + hitboxBlue);
                pw.println("hitboxAlpha:" + hitboxAlpha);
                pw.println("hitboxLineThickness:" + hitboxLineThickness);
                pw.println("hitboxUseCustomColor:" + b(hitboxUseCustomColor));
                pw.println("hitboxShowEyeHeight:" + b(hitboxShowEyeHeight));
                pw.println("hitboxShowLookVector:" + b(hitboxShowLookVector));
                pw.println();

                pw.println("# === CPS ===");
                pw.println("cpsMinCPS:" + cpsMinCPS);
                pw.println("cpsMidCPS:" + cpsMidCPS);
                pw.println("cpsHighCPS:" + cpsHighCPS);
                pw.println("cpsVeryHighCPS:" + cpsVeryHighCPS);
                pw.println("cpsColorLow:" + (cpsColorLow & 0xFFFFFFFFL));
                pw.println("cpsColorMedium:" + (cpsColorMedium & 0xFFFFFFFFL));
                pw.println("cpsColorHigh:" + (cpsColorHigh & 0xFFFFFFFFL));
                pw.println("cpsColorVeryHigh:" + (cpsColorVeryHigh & 0xFFFFFFFFL));
                pw.println("cpsShowLeft:" + b(cpsShowLeft));
                pw.println("cpsShowRight:" + b(cpsShowRight));
                pw.println("cpsShowTotal:" + b(cpsShowTotal));
                pw.println("cpsShowBackground:" + b(cpsShowBackground));
                pw.println();

                pw.println("# === CAMERA ===");
                pw.println("cameraMods:" + b(cameraModsEnabled));
                pw.println("blockOverlay:" + b(blockOverlayEnabled));
                pw.println("leftHand:" + b(leftHandEnabled));
                pw.println("atmosphere:" + b(atmosphereEnabled));
                pw.println("hitColor:" + b(hitColorEnabled));
                pw.println("itemPhysics:" + b(itemPhysicsEnabled));
                pw.println("particles:" + b(particlesEnabled));
                pw.println("overlayTweaks:" + b(overlayTweaksEnabled));
                pw.println("tntTimerEnabled:" + b(tntTimerEnabled));
                pw.println("disableNarrator:" + b(disableNarratorEnabled));
                pw.println("badgeSharingEnabled:" + b(badgeSharingEnabled));
                pw.println("nickHider:" + b(nickHiderEnabled));
                pw.println("screenshotMod:" + b(screenshotModEnabled));
                pw.println("skinLayers3d:" + b(skinLayers3dEnabled));
                pw.println("frameGraph:" + b(frameGraphEnabled));
                pw.println("frameGraphX:" + frameGraphX); pw.println("frameGraphY:" + frameGraphY);
                pw.println("frameGraphScale:" + frameGraphScale);
                pw.println("backgroundFps:" + b(backgroundFpsEnabled));
                pw.println("chunkUpdateLimit:" + b(chunkUpdateLimitEnabled));
                pw.println("renderLimits:" + b(renderLimitsEnabled));
                pw.println("particleLimit:" + b(particleLimitEnabled));
                pw.println("oldAnimations:" + b(oldAnimationsEnabled));
                pw.println("fovMod:" + b(fovModEnabled));
                pw.println("flatItems:" + b(flatItemsEnabled));
                pw.println("shinyPots:" + b(shinyPotsEnabled));
                pw.println("shieldStatus:" + b(shieldStatusEnabled));
                pw.println("shakeDisableHurtCam:" + b(shakeDisableHurtCam));
                pw.println("shakeMinimalizeBobbing:" + b(shakeMinimalizeBobbing));
                pw.println();
                pw.println("# === HAND ===");
                pw.println("handItemScale:" + handItemScale);
                pw.println("handArmScale:" + handArmScale);
                pw.println("handHeight:" + handHeight);
                pw.println("handDistance:" + handDistance);
                pw.println();

                pw.println("# === NAMETAG ===");
                pw.println("ShowNametagEnabled:" + b(ShowNametagEnabled));
                pw.println("nametagShowOwn:" + b(nametagShowOwn));
                pw.println("nametagTextShadow:" + b(nametagTextShadow));
                pw.println("nametagThroughWalls:" + b(nametagThroughWalls));
                pw.println("nametagBackground:" + nametagBackground);
                pw.println("nametagBgOpacity:" + nametagBgOpacity);
                pw.println("nametagBgColor:" + nametagBgColor);
                pw.println("nametagRadius:" + nametagRadius);
                pw.println("nametagBorder:" + b(nametagBorder));
                pw.println("nametagScale:" + nametagScale);
                pw.println();

                pw.println("# === HUD ===");
                pw.println("fpsX:" + fpsX);
                pw.println("fpsY:" + fpsY);
                pw.println("cpsX:" + cpsX);
                pw.println("cpsY:" + cpsY);
                pw.println("potionHudEnabled:" + b(potionHudEnabled));
                pw.println("armorHudEnabled:" + b(armorHudEnabled));
                pw.println("resourcesHudEnabled:" + b(resourcesHudEnabled));
                pw.println("mediaHudEnabled:" + b(mediaHudEnabled));
                pw.println("serverIpHudEnabled:" + b(serverIpHudEnabled));
                pw.println("texturePackHudEnabled:" + b(texturePackHudEnabled));
                pw.println("potionHudX:" + potionHudX); pw.println("potionHudY:" + potionHudY);
                pw.println("armorHudX:" + armorHudX); pw.println("armorHudY:" + armorHudY);
                pw.println("resourcesHudX:" + resourcesHudX); pw.println("resourcesHudY:" + resourcesHudY);
                pw.println("mediaHudX:" + mediaHudX); pw.println("mediaHudY:" + mediaHudY);
                pw.println("serverIpHudX:" + serverIpHudX); pw.println("serverIpHudY:" + serverIpHudY);
                pw.println("texturePackHudX:" + texturePackHudX); pw.println("texturePackHudY:" + texturePackHudY);
                pw.println("potionHudScale:" + potionHudScale); pw.println("armorHudScale:" + armorHudScale);
                pw.println("resourcesHudScale:" + resourcesHudScale); pw.println("mediaHudScale:" + mediaHudScale);
                pw.println("serverIpHudScale:" + serverIpHudScale); pw.println("texturePackHudScale:" + texturePackHudScale);
                pw.println("hudRefW:" + hudRefW);
                pw.println("hudRefH:" + hudRefH);
                pw.println("keystrokesX:" + keystrokesX);
                pw.println("keystrokesY:" + keystrokesY);
                pw.println("fpsScale:" + fpsScale);
                pw.println("cpsScale:" + cpsScale);
                pw.println("nelianFont:" + b(nelianFontEnabled));
                pw.println("overlayEnabled:" + b(overlayEnabled));
                pw.println("overlayRed:" + overlayRed);
                pw.println("overlayGreen:" + overlayGreen);
                pw.println("overlayBlue:" + overlayBlue);
                pw.println("overlaySpeed:" + overlaySpeed);
                pw.println("overlayIntensity:" + overlayIntensity);
                pw.println("overlayMovementReaction:" + b(overlayMovementReaction));
                pw.println("scoreboardHudEnabled:" + b(scoreboardHudEnabled));
                pw.println("customHotbar:" + b(customHotbarEnabled));
                pw.println("customHotbarX:" + customHotbarX); pw.println("customHotbarY:" + customHotbarY);
                pw.println("customHotbarScale:" + customHotbarScale);
                pw.println("scoreboardHudX:" + scoreboardHudX);
                pw.println("scoreboardHudY:" + scoreboardHudY);
                pw.println("scoreboardHudScale:" + scoreboardHudScale);
                pw.println("scoreboardHudBoxW:" + scoreboardHudBoxW);
                pw.println("scoreboardHudBoxH:" + scoreboardHudBoxH);
                pw.println("scoreboardHudNumbers:" + b(scoreboardHudNumbers));
                pw.println("scoreboardHudBackground:" + b(scoreboardHudBackground));
                pw.println("scoreboardHudShadow:" + b(scoreboardHudShadow));
                pw.println("scoreboardHudRounded:" + b(scoreboardHudRounded));
                pw.println("scoreboardHudRadius:" + scoreboardHudRadius);
                pw.println("scoreboardHudOpacity:" + scoreboardHudOpacity);
                pw.println("scoreboardHudShowTitle:" + b(scoreboardHudShowTitle));
                pw.println("scoreboardHudNumberColor:" + scoreboardHudNumberColor);
                pw.println("tabHudEnabled:" + b(tabHudEnabled));
                pw.println("tabHudRounded:" + b(tabHudRounded));
                pw.println("tabHudRadius:" + tabHudRadius);
                pw.println("tabHudOpacity:" + tabHudOpacity);
                pw.println("tabHudRowBackground:" + b(tabHudRowBackground));
                pw.println("tabHudHeads:" + b(tabHudHeads));
                pw.println("tabHudPing:" + b(tabHudPing));
                pw.println("tabHudPingNumber:" + b(tabHudPingNumber));
                pw.println("tabHudHeaderFooter:" + b(tabHudHeaderFooter));
                pw.println("tabHudShadow:" + b(tabHudShadow));
                pw.println("tabHudHighlightSelf:" + b(tabHudHighlightSelf));
                pw.println("tabHudRowHeight:" + tabHudRowHeight);
                pw.println("tabHudColumnRows:" + tabHudColumnRows);
                pw.println("tabHudScale:" + tabHudScale);
                pw.println();
                pw.println("# === TIME CHANGER ===");
                pw.println("timeChanger:" + b(timeChangerEnabled));
                pw.println("timeChangerAdvanced:" + b(timeChangerAdvanced));
                pw.println("timeChangerTime:" + timeChangerTime);
                pw.println("timeChangerFreeze:" + b(timeChangerFreeze));
                pw.println("timeChangerSmooth:" + b(timeChangerSmooth));
                pw.println("skyStyle:" + skyStyle);
                pw.println("skyZenith:" + skyZenith);
                pw.println("skyHorizon:" + skyHorizon);
                pw.println("skySun:" + skySun);
                pw.println("skyAurora:" + skyAurora);
                pw.println("skyParamA:" + skyParamA);
                pw.println("skyParamB:" + skyParamB);
                pw.println("skyParamC:" + skyParamC);
                pw.println("skySaved:" + skySaved);
                pw.println("skyCycleSpeed:" + skyCycleSpeed);
                pw.println("# === MOTION BLUR ===");
                pw.println("motionBlur:" + b(motionBlurEnabled));
                pw.println("motionBlurStrength:" + motionBlurStrength);
                pw.println("uiReduceMotion:" + b(uiReduceMotion));
                pw.println("uiGlass:" + b(uiGlass));
                pw.println("uiBlurLevel:" + uiBlurLevel);
                pw.println("uiTransparencyLevel:" + uiTransparencyLevel);
                pw.println("uiTheme:" + uiTheme);
                pw.println();
                pw.println();

            }
            writeSplit(buffer.toString(), shared, file);
        } catch (IOException e) {
            LOGGER.error("Save Failed!", e);
        }
    }

    /**
     * optionsnl.txt gets every line, except that HUD layout lines carry the value already in that
     * file (1.8.9's) or are left out; this client's own layout goes to {@link #hudFile()}.
     */
    private static void writeSplit(String all, java.util.Map<String, String> shared, File file) throws IOException {
        StringBuilder common = new StringBuilder();
        StringBuilder hud = new StringBuilder("# Nelian Client 1.21: HUD positions and sizes (not shared with 1.8.9)");
        String nl = System.lineSeparator();
        hud.append(nl);
        for (String line : all.split("\r?\n", -1)) {
            int sep = line.indexOf(':');
            String key = sep > 0 && !line.startsWith("#") ? line.substring(0, sep).trim() : null;
            if (key != null && HUD_LAYOUT_KEYS.contains(key)) {
                if (hud.indexOf(nl + key + ":") < 0) hud.append(line).append(nl);
                String theirs = shared.get(key);
                if (theirs != null) common.append(key).append(':').append(theirs).append(nl);
            } else {
                common.append(line).append(nl);
            }
        }
        // Keys this client does not write (1.8.9-only ones, or newer
        // ones) keep their value instead of disappearing from the shared file.
        java.util.Set<String> written = new java.util.HashSet<String>();
        for (String line : all.split("\r?\n", -1)) {
            int sep = line.indexOf(':');
            if (sep > 0 && !line.startsWith("#")) written.add(line.substring(0, sep).trim());
        }
        for (java.util.Map.Entry<String, String> e : shared.entrySet()) {
            if (!written.contains(e.getKey())) common.append(e.getKey()).append(':').append(e.getValue()).append(nl);
        }
        writeText(file, common.toString());
        File hudFile = hudFile();
        if (hudFile.getParentFile() != null) hudFile.getParentFile().mkdirs();
        writeText(hudFile, hud.toString());
    }

    private static void writeText(File file, String text) throws IOException {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            w.write(text);
        }
    }

    private static void applyOption(String key, String val) {
        try {
            switch (key) {
                case "cape":            CapeFizik  = parseBool(val); break;
                case "hitboxes":            hitboxesEnabled   = parseBool(val); break;
                case "crosshair":           crosshairEnabled  = parseBool(val); break;
                case "nametags":            nametagsEnabled   = parseBool(val); break;
                case "fps":                 fpsEnabled        = parseBool(val); break;
                case "hudGlass":            hudGlassEnabled   = parseBool(val); break;
                case "entityCulling":       entityCullingEnabled = parseBool(val); break;
                case "particleCulling":     particleCullingEnabled = parseBool(val); break;
                case "rawInput":            rawInputEnabled = parseBool(val); break;
                case "potionHudEnabled": potionHudEnabled = parseBool(val); break;
                case "armorHudEnabled": armorHudEnabled = parseBool(val); break;
                case "resourcesHudEnabled": resourcesHudEnabled = parseBool(val); break;
                case "mediaHudEnabled": mediaHudEnabled = parseBool(val); break;
                case "serverIpHudEnabled": serverIpHudEnabled = parseBool(val); break;
                case "texturePackHudEnabled": texturePackHudEnabled = parseBool(val); break;
                case "potionHudX": potionHudX = Integer.parseInt(val); break; case "potionHudY": potionHudY = Integer.parseInt(val); break;
                case "armorHudX": armorHudX = Integer.parseInt(val); break; case "armorHudY": armorHudY = Integer.parseInt(val); break;
                case "resourcesHudX": resourcesHudX = Integer.parseInt(val); break; case "resourcesHudY": resourcesHudY = Integer.parseInt(val); break;
                case "mediaHudX": mediaHudX = Integer.parseInt(val); break; case "mediaHudY": mediaHudY = Integer.parseInt(val); break;
                case "serverIpHudX": serverIpHudX = Integer.parseInt(val); break; case "serverIpHudY": serverIpHudY = Integer.parseInt(val); break;
                case "texturePackHudX": texturePackHudX = Integer.parseInt(val); break; case "texturePackHudY": texturePackHudY = Integer.parseInt(val); break;
                case "potionHudScale": potionHudScale = clampF(Float.parseFloat(val), 0.5F, 4.0F); break;
                case "armorHudScale": armorHudScale = clampF(Float.parseFloat(val), 0.5F, 4.0F); break;
                case "resourcesHudScale": resourcesHudScale = clampF(Float.parseFloat(val), 0.5F, 4.0F); break;
                case "mediaHudScale": mediaHudScale = clampF(Float.parseFloat(val), 0.5F, 4.0F); break;
                case "serverIpHudScale": serverIpHudScale = clampF(Float.parseFloat(val), 0.5F, 4.0F); break;
                case "texturePackHudScale": texturePackHudScale = clampF(Float.parseFloat(val), 0.5F, 4.0F); break;
                case "cps":                 cpsEnabled        = parseBool(val); break;
                case "freelook":            freelookEnabled   = parseBool(val); break;
                case "minimalizeShake":     minimalizeShakeEnabled = parseBool(val); break;
                case "keystrokes":          keystrokesEnabled = parseBool(val); break;
                case "Custom_Wallpaper":	IsCustomLoadingArtEnabled = parseBool(val); break;
                case "betterZoom":          betterZoomEnabled = parseBool(val); break;
                case "autoGG":               autoGGEnabled = parseBool(val); break; 
                case "betterHand":          betterHandEnabled = parseBool(val); break;
                case "overlayEnabled":           overlayEnabled = parseBool(val); break;
                case "overlayRed":               overlayRed   = clampI(Integer.parseInt(val), 0, 255); break;
                case "overlayGreen":             overlayGreen = clampI(Integer.parseInt(val), 0, 255); break;
                case "overlayBlue":              overlayBlue  = clampI(Integer.parseInt(val), 0, 255); break;
                case "overlaySpeed":             overlaySpeed = clampF(Float.parseFloat(val), 10.0F, 500.0F); break;
                case "overlayIntensity":         overlayIntensity = clampF(Float.parseFloat(val), 0.0F, 100.0F); break;
                case "overlayMovementReaction":  overlayMovementReaction = parseBool(val); break;
                case "chatBackgroundWhenClosed": chatBackgroundWhenClosed = parseBool(val); break;
                case "betterChat": betterChatEnabled = parseBool(val); break;
                case "betterChatWidth": betterChatWidth = clampI(Integer.parseInt(val), 160, 500); break;
                case "betterChatHeight": betterChatHeight = clampI(Integer.parseInt(val), 45, 250); break;
                case "betterChatBackgroundOpacity": betterChatBackgroundOpacity = clampI(Integer.parseInt(val), 0, 220); break;
                case "betterChatCornerRadius": betterChatCornerRadius = clampI(Integer.parseInt(val), 0, 16); break;
                case "betterChatFadeDuration": betterChatFadeDuration = clampI(Integer.parseInt(val), 100, 1000); break;
                case "betterChatAnimation": betterChatAnimation = parseBool(val); break;
                case "betterChatInputCentered": betterChatInputCentered = parseBool(val); break;
                case "betterChatLightTheme": betterChatLightTheme = parseBool(val); break;
                case "betterChatPlayerHeads": betterChatPlayerHeads = parseBool(val); break;
                case "cosmeticHat": cosmeticHat = clampI(Integer.parseInt(val), 0, client.Nelian.cosmetics.CosmeticProfile.HAT_COUNT - 1); break;
                case "cosmeticWings": cosmeticWings = parseBool(val); break;
                case "cosmeticWingLeftColor": cosmeticWingLeftColor = Integer.parseInt(val); break;
                case "cosmeticWingRightColor": cosmeticWingRightColor = Integer.parseInt(val); break;
                case "cosmeticEars": cosmeticEars = parseBool(val); break;
                case "cosmeticDragonHead": cosmeticDragonHead = parseBool(val); break;
                case "cosmeticButt": cosmeticButt = parseBool(val); break;
                case "cosmeticCompanion": cosmeticCompanion = clampI(Integer.parseInt(val), 0, 2); break;
                case "cosmeticFlip": cosmeticFlip = clampI(Integer.parseInt(val), 0, 2); break;
                case "cosmeticHatColor": cosmeticHatColor = Integer.parseInt(val); break;
                case "cosmeticHalo": cosmeticHalo = parseBool(val); break;
                case "cosmeticHaloColor": cosmeticHaloColor = Integer.parseInt(val); break;
                case "cosmeticEarColor": cosmeticEarColor = Integer.parseInt(val); break;
                case "cosmeticScarf": cosmeticScarf = parseBool(val); break;
                case "cosmeticScarfColor": cosmeticScarfColor = Integer.parseInt(val); break;
                case "Fullbright" : fullbrightEnabled = parseBool(val); break;
                case "timeChanger":         timeChangerEnabled  = parseBool(val); break;
                case "hudRefW": hudRefW = Integer.parseInt(val); break;
                case "hudRefH": hudRefH = Integer.parseInt(val); break;
                case "timeChangerAdvanced": timeChangerAdvanced = parseBool(val); break;
                case "scoreboardHudEnabled":    scoreboardHudEnabled = parseBool(val); break;
                case "customHotbar": customHotbarEnabled = parseBool(val); break;
                case "customHotbarX": customHotbarX = Integer.parseInt(val); break;
                case "customHotbarY": customHotbarY = Integer.parseInt(val); break;
                case "customHotbarScale": customHotbarScale = clampF(Float.parseFloat(val), 0.5F, 4.0F); break;
                case "scoreboardHudX":          scoreboardHudX = Integer.parseInt(val); break;
                case "scoreboardHudY":          scoreboardHudY = Integer.parseInt(val); break;
                case "scoreboardHudBoxW":       scoreboardHudBoxW = Integer.parseInt(val); break;
                case "scoreboardHudBoxH":       scoreboardHudBoxH = Integer.parseInt(val); break;
                case "scoreboardHudScale":      scoreboardHudScale = clampF(Float.parseFloat(val), 0.5F, 4.0F); break;
                case "scoreboardHudNumbers":    scoreboardHudNumbers = parseBool(val); break;
                case "scoreboardHudBackground": scoreboardHudBackground = parseBool(val); break;
                case "scoreboardHudShadow":     scoreboardHudShadow = parseBool(val); break;
                case "timeChangerTime":     timeChangerTime     = clampI(Integer.parseInt(val), 0, 23999); break;
                case "timeChangerFreeze":   timeChangerFreeze   = parseBool(val); break;
                case "timeChangerSmooth":   timeChangerSmooth   = parseBool(val); break;
                case "skyStyle":            skyStyle            = clampI(Integer.parseInt(val), 0, 8) /* 9 sky styles, see the 1.8.9 SkyRenderer.STYLE_NAMES */; break;
                case "skyZenith":           skyZenith           = Integer.parseInt(val) & 0xFFFFFF; break;
                case "skyHorizon":          skyHorizon          = Integer.parseInt(val) & 0xFFFFFF; break;
                case "skySun":              skySun              = Integer.parseInt(val) & 0xFFFFFF; break;
                case "skyAurora":           skyAurora           = Integer.parseInt(val) & 0xFFFFFF; break;
                case "skyParamA":           skyParamA           = clampI(Integer.parseInt(val), 0, 100); break;
                case "skyParamB":           skyParamB           = clampI(Integer.parseInt(val), 0, 100); break;
                case "skyParamC":           skyParamC           = clampI(Integer.parseInt(val), 0, 100); break;
                case "skySaved":            skySaved            = val.trim(); break;
                case "skyCycleSpeed":       skyCycleSpeed       = clampI(Integer.parseInt(val), 10, 300); break;
                case "scoreboardHudRounded":     scoreboardHudRounded = parseBool(val); break;
                case "tabHudEnabled":        tabHudEnabled = parseBool(val); break;
                case "tabHudRounded":        tabHudRounded = parseBool(val); break;
                case "tabHudRadius":         tabHudRadius = clampI(Integer.parseInt(val), 0, 12); break;
                case "tabHudOpacity":        tabHudOpacity = clampI(Integer.parseInt(val), 0, 100); break;
                case "tabHudRowBackground":  tabHudRowBackground = parseBool(val); break;
                case "tabHudHeads":          tabHudHeads = parseBool(val); break;
                case "tabHudPing":           tabHudPing = parseBool(val); break;
                case "tabHudPingNumber":     tabHudPingNumber = parseBool(val); break;
                case "tabHudHeaderFooter":   tabHudHeaderFooter = parseBool(val); break;
                case "tabHudShadow":         tabHudShadow = parseBool(val); break;
                case "tabHudHighlightSelf":  tabHudHighlightSelf = parseBool(val); break;
                case "tabHudRowHeight":      tabHudRowHeight = clampI(Integer.parseInt(val), 9, 16); break;
                case "tabHudColumnRows":     tabHudColumnRows = clampI(Integer.parseInt(val), 10, 30); break;
                case "tabHudScale":          tabHudScale = clampF(Float.parseFloat(val), 0.5F, 2.0F); break;
                case "scoreboardHudRadius":      scoreboardHudRadius = clampI(Integer.parseInt(val), 0, 12); break;
                case "scoreboardHudOpacity":     scoreboardHudOpacity = clampI(Integer.parseInt(val), 0, 100); break;
                case "scoreboardHudShowTitle":   scoreboardHudShowTitle = parseBool(val); break;
                case "scoreboardHudNumberColor": scoreboardHudNumberColor = Integer.parseInt(val) & 0xFFFFFF; break;
                case "keystrokesKeySize":       keystrokesKeySize = clampI(Integer.parseInt(val), 15, 60); break;
                case "keystrokesGap":           keystrokesGap = clampI(Integer.parseInt(val), 0, 15); break;
                case "keystrokesX":             keystrokesX = clampI(Integer.parseInt(val), 0, 1000); break;
                case "keystrokesY":             keystrokesY = clampI(Integer.parseInt(val), 0, 1000); break;
                case "keystrokesColorNormal":   keystrokesColorNormal = (int) Long.parseLong(val); break;
                case "keystrokesColorPressed":  keystrokesColorPressed = (int) Long.parseLong(val); break;
                case "keystrokesColorText":     keystrokesColorText = (int) Long.parseLong(val); break;
                case "keystrokesAnimationSpeed": keystrokesAnimationSpeed = Float.parseFloat(val); break;
                case "keystrokesShowLMB":       keystrokesShowLMB = parseBool(val); break;
                case "keystrokesShowRMB":       keystrokesShowRMB = parseBool(val); break;
                case "keystrokesShowSpace":     keystrokesShowSpace = parseBool(val); break;
                case "keystrokesShowWASD":      keystrokesShowWASD = parseBool(val); break;
                case "keystrokesShowCPS":       keystrokesShowCPS = parseBool(val); break;
                case "keystrokesBackground":    keystrokesBackground = parseBool(val); break;
                case "keystrokesRoundedCorners": keystrokesRoundedCorners = parseBool(val); break;
                case "keystrokesCornerRadius":  keystrokesCornerRadius = clampI(Integer.parseInt(val), 0, 15); break;

                case "crosshairColor":      crosshairColor     = (int) Long.parseLong(val); break;
                case "crosshairGap":        crosshairGap       = clampI(Integer.parseInt(val), 0, 20); break;
                case "crosshairLength":     crosshairLength    = clampI(Integer.parseInt(val), 1, 30); break;
                case "crosshairThickness":  crosshairThickness = clampI(Integer.parseInt(val), 1, 10); break;
                case "crosshairAlpha":      crosshairAlpha     = clampI(Integer.parseInt(val), 0, 255); break;
                case "crosshairDot":        crosshairDot       = parseBool(val); break;
                case "crosshairRainbow":    crosshairRainbow   = parseBool(val); break;
                case "crosshairCustom":     crosshairCustom     = parseBool(val); break;
                case "crosshairCustomPixels": crosshairCustomPixels = val; break;
                case "crosshairVanillaBlending": crosshairVanillaBlending = parseBool(val); break;

                case "cpsMinCPS":           cpsMinCPS = Integer.parseInt(val); break;
                case "cpsMidCPS":           cpsMidCPS = Integer.parseInt(val); break;
                case "cpsHighCPS":          cpsHighCPS = Integer.parseInt(val); break;
                case "cpsVeryHighCPS":      cpsVeryHighCPS = Integer.parseInt(val); break;
                case "cpsColorLow":         cpsColorLow = (int) Long.parseLong(val); break;
                case "cpsColorMedium":      cpsColorMedium = (int) Long.parseLong(val); break;
                case "cpsColorHigh":        cpsColorHigh = (int) Long.parseLong(val); break;
                case "cpsColorVeryHigh":    cpsColorVeryHigh = (int) Long.parseLong(val); break;
                case "cpsShowLeft":         cpsShowLeft = parseBool(val); break;
                case "cpsShowRight":        cpsShowRight = parseBool(val); break;
                case "cpsShowTotal":        cpsShowTotal = parseBool(val); break;
                case "cpsShowBackground":   cpsShowBackground = parseBool(val); break;

                case "cameraMods":             cameraModsEnabled = parseBool(val); break;
                case "blockOverlay":           blockOverlayEnabled = parseBool(val); break;
                case "leftHand":               leftHandEnabled = parseBool(val); break;
                case "atmosphere":             atmosphereEnabled = parseBool(val); break;
                case "hitColor":               hitColorEnabled = parseBool(val); break;
                case "itemPhysics":            itemPhysicsEnabled = parseBool(val); break;
                case "particles":              particlesEnabled = parseBool(val); break;
                case "overlayTweaks":          overlayTweaksEnabled = parseBool(val); break;
                case "backgroundFps": backgroundFpsEnabled = parseBool(val); break;
                case "chunkUpdateLimit": chunkUpdateLimitEnabled = parseBool(val); break;
                case "renderLimits": renderLimitsEnabled = parseBool(val); break;
                case "particleLimit": particleLimitEnabled = parseBool(val); break;
                case "oldAnimations": oldAnimationsEnabled = parseBool(val); break;
                case "fovMod": fovModEnabled = parseBool(val); break;
                case "flatItems": flatItemsEnabled = parseBool(val); break;
                case "shinyPots": shinyPotsEnabled = parseBool(val); break;
                case "shieldStatus": shieldStatusEnabled = parseBool(val); break;
                case "shakeDisableHurtCam":    shakeDisableHurtCam = parseBool(val); break;
                case "shakeMinimalizeBobbing": shakeMinimalizeBobbing = parseBool(val); break;

                case "ShowNametagEnabled":  ShowNametagEnabled = parseBool(val); break;
                case "nametagShowOwn":      nametagShowOwn = parseBool(val); break;
                case "nametagTextShadow":   nametagTextShadow = parseBool(val); break;
                case "nametagThroughWalls": nametagThroughWalls = parseBool(val); break;
                case "nametagBackground":   nametagBackground = Math.max(0, Math.min(2, Integer.parseInt(val))); break;
                case "nametagBgOpacity":    nametagBgOpacity = Math.max(0, Math.min(100, Integer.parseInt(val))); break;
                case "nametagBgColor":      nametagBgColor = Integer.parseInt(val) & 0xFFFFFF; break;
                case "nametagRadius":       nametagRadius = clampF(Float.parseFloat(val), 0.0F, 5.0F); break;
                case "nametagBorder":       nametagBorder = parseBool(val); break;
                case "nametagScale":        nametagScale = clampF(Float.parseFloat(val), 0.5F, 1.5F); break;

                case "tntTimerEnabled":         tntTimerEnabled = parseBool(val); break;
                case "disableNarrator":         disableNarratorEnabled = parseBool(val); break;
                case "badgeSharingEnabled":     badgeSharingEnabled = parseBool(val); break;
                case "nickHider":               nickHiderEnabled = parseBool(val); break;
                case "screenshotMod":           screenshotModEnabled = parseBool(val); break;
                case "skinLayers3d":            skinLayers3dEnabled = parseBool(val); break;
                case "frameGraph":              frameGraphEnabled = parseBool(val); break;
                case "frameGraphX":             frameGraphX = Integer.parseInt(val); break;
                case "frameGraphY":             frameGraphY = Integer.parseInt(val); break;
                case "frameGraphScale":         frameGraphScale = clampF(Float.parseFloat(val), 0.5F, 4.0F); break;
                case "tntTimerShowProgress":    tntTimerShowProgress = parseBool(val); break;
                case "tntTimerShowSeconds":     tntTimerShowSeconds = parseBool(val); break;
                case "tntTimerPosition":        tntTimerPosition = Integer.parseInt(val); break;

                case "hitboxRed":           hitboxRed = Float.parseFloat(val); break;
                case "hitboxGreen":         hitboxGreen = Float.parseFloat(val); break;
                case "hitboxBlue":          hitboxBlue = Float.parseFloat(val); break;
                case "hitboxAlpha":         hitboxAlpha = Float.parseFloat(val); break;
                case "hitboxLineThickness": hitboxLineThickness = Integer.parseInt(val); break;
                case "hitboxUseCustomColor": hitboxUseCustomColor = parseBool(val); break;
                case "hitboxShowEyeHeight": hitboxShowEyeHeight = parseBool(val); break;
                case "hitboxShowLookVector": hitboxShowLookVector = parseBool(val); break;
                case "fpsX": fpsX = Integer.parseInt(val); break;
                case "fpsY": fpsY = Integer.parseInt(val); break;
                case "cpsX": cpsX = Integer.parseInt(val); break;
                case "cpsY": cpsY = Integer.parseInt(val); break;
                case "fpsScale": fpsScale = clampF(Float.parseFloat(val), 0.5F, 4.0F); break;
                case "cpsScale": cpsScale = clampF(Float.parseFloat(val), 0.5F, 4.0F); break;
                case "nelianFont":          nelianFontEnabled = parseBool(val); break;
                case "handItemScale": handItemScale = clampI(Integer.parseInt(val), 10, 300); break;
                case "handArmScale":  handArmScale  = clampI(Integer.parseInt(val), 10, 300); break;
                case "handHeight":   handHeight   = clampI(Integer.parseInt(val), -50, 50); break;
                case "handDistance": handDistance = clampI(Integer.parseInt(val), -50, 50); break;
                case "motionBlur":          motionBlurEnabled  = parseBool(val); break;
                case "motionBlurStrength":  motionBlurStrength = clampI(Integer.parseInt(val), 10, 95); break;
                case "uiReduceMotion":      uiReduceMotion = parseBool(val); break;
                case "uiGlass":             uiGlass = parseBool(val); break;
                case "uiBlurLevel":         uiBlurLevel = clampI(Integer.parseInt(val.trim()), 0, 200); break;
                case "uiTransparencyLevel": uiTransparencyLevel = clampI(Integer.parseInt(val.trim()), 0, 100); break;
                case "uiTheme":             uiTheme = val.trim(); break;
                
            }
        } catch (NumberFormatException ignored) {}
    }
    public static boolean isNelianFontEnabled() {
        return nelianFontEnabled;
    }

    public static void setNelianFontEnabled(boolean enabled) {
        nelianFontEnabled = enabled;
    }

    private static int  b(boolean v)        { return v ? 1 : 0; }
    private static boolean parseBool(String v) { return "1".equals(v) || "true".equalsIgnoreCase(v); }
    private static int  clampI(int v, int mn, int mx) { return Math.max(mn, Math.min(mx, v)); }

    public static int getCrosshairARGB() {
        int rgb = crosshairColor & 0x00FFFFFF;
        return (crosshairAlpha << 24) | rgb;
    }
    private static float clampF(float v, float mn, float mx) { return Math.max(mn, Math.min(mx, v)); }
    public static void setCrosshairRGB(int r, int g, int b) {
        crosshairColor = (crosshairColor & 0xFF000000)
                | ((r & 0xFF) << 16)
                | ((g & 0xFF) << 8)
                | (b & 0xFF);
    }

    public static int getCrosshairR() { return (crosshairColor >> 16) & 0xFF; }
    public static int getCrosshairG() { return (crosshairColor >>  8) & 0xFF; }
    public static int getCrosshairB() { return  crosshairColor        & 0xFF; }
}

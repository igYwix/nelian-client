package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.hud.NelianHudEditor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * Interface preferences (mod menu -> Interface tab), same options and keys as the 1.8.9 client
 * (shared through optionsnl.txt):
 * <ul>
 * <li>Reduce Motion: {@code Spring} and {@code Animation} jump straight to their target.</li>
 * <li>Blur Level: scales vanilla's Menu Background Blur; 40% (the default) keeps it as it is, 0 turns it off.</li>
 * <li>Transparency Level: how see-through dark menu surfaces are (0 = opaque).</li>
 * <li>Theme: colour of dark menu surfaces and of the dark layer over the world.</li>
 * </ul>
 * "Enable Glassmorphism" has no 1.21 counterpart (there is no liquid glass renderer here); its
 * value is only kept for 1.8.9. Surface changes apply while a menu is open, so the HUD keeps its look.
 */
public final class UiPrefs {

    public static final String[] THEMES = { "Default", "OLED", "Graphite" };
    /** uiBlurLevel that leaves vanilla's blur unchanged. */
    public static final int BLUR_NEUTRAL = 40;

    private UiPrefs() { }

    public static boolean reduceMotion() { return Nelianoptions.uiReduceMotion; }

    /** Vanilla Menu Background Blur radius after the Blur Level (Options.getMenuBackgroundBlurriness). */
    public static int blurRadius(int vanilla) {
        int level = Nelianoptions.uiBlurLevel;
        if (level == BLUR_NEUTRAL) return vanilla;
        return Math.min(20, Math.round(vanilla * level / (float) BLUR_NEUTRAL));
    }

    /** 1 = default translucency, 0 = opaque. */
    public static float transparency() { return Nelianoptions.uiTransparencyLevel / 100.0F; }

    public static int theme() {
        String t = Nelianoptions.uiTheme;
        if ("OLED".equalsIgnoreCase(t)) return 1;
        if ("Graphite".equalsIgnoreCase(t)) return 2;
        return 0;
    }

    /**
     * Applies theme and transparency to a dark, translucent surface colour (panels, windows,
     * cards drawn in a dark tint). Light fills, pure black shadows and faint overlays are kept.
     */
    public static int surface(int argb) {
        int a = argb >>> 24;
        int rgb = argb & 0xFFFFFF;
        if (a == 0 || rgb == 0) return argb;
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        if (Math.max(r, Math.max(g, b)) > 0x40) return argb;
        int theme = theme();
        float t = transparency();
        if (theme == 0 && t >= 1.0F) return argb; // defaults: nothing to do
        if (!menuOpen()) return argb;

        if (t < 1.0F && a >= 0x30 && a < 0xF4) {
            a = Math.round(a + (0xF4 - a) * (1.0F - t));
        }
        switch (theme) {
            case 1: rgb = 0x030304; break;
            case 2: rgb = 0x1C1D21; break;
            default: break;
        }
        return (a << 24) | rgb;
    }

    /** Dark layer over the world behind in-game screens: top and bottom colour. */
    public static int dimTop() {
        switch (theme()) {
            case 1: return 0xE8000000;
            case 2: return 0xC017181B;
            default: return 0xC0101010;
        }
    }

    public static int dimBottom() {
        switch (theme()) {
            case 1: return 0xF0000000;
            case 2: return 0xD017181B;
            default: return 0xD0101010;
        }
    }

    private static boolean menuOpen() {
        Screen s = Minecraft.getInstance().screen;
        return s != null && !(s instanceof ChatScreen) && !(s instanceof NelianHudEditor);
    }
}

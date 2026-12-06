package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;

/**
 * Interface preferences (mod menu -> Interface tab, drawn in GuiNelianOverlay). Values live in {@link Nelianoptions}; the shared
 * drawing helpers read them here:
 * <ul>
 * <li>Reduce Motion: {@code Spring} and {@code Animation} jump straight to their target.</li>
 * <li>Enable Glassmorphism (off by default): without it {@code LiquidGlass} draws flat rounded rects, no backdrop capture.</li>
 * <li>Blur Level: strength of {@link BlurManager} (0 = off).</li>
 * <li>Transparency Level: how see-through dark menu surfaces are (0 = opaque).</li>
 * <li>Theme: colour of dark menu surfaces and of the dark layer over the world.</li>
 * </ul>
 * Surface changes only apply while a menu is open, so the in-game HUD keeps its look.
 */
public final class UiPrefs {

    public static final String[] THEMES = { "Default", "OLED", "Graphite" };

    private UiPrefs() { }

    public static boolean reduceMotion() { return Nelianoptions.uiReduceMotion; }

    public static boolean noGlass() { return !Nelianoptions.uiGlass; }

    /** Blur multiplier, 0..2. */
    public static float blur() { return Nelianoptions.uiBlurLevel / 100.0F; }

    /** 1 = default translucency, 0 = opaque. */
    public static float transparency() { return Nelianoptions.uiTransparencyLevel / 100.0F; }

    public static int theme() {
        String t = Nelianoptions.uiTheme;
        if ("OLED".equalsIgnoreCase(t)) return 1;
        if ("Graphite".equalsIgnoreCase(t)) return 2;
        return 0;
    }

    /** Colour of the dark layer over a blurred world (pause menu, settings). */
    public static int dimRgb() {
        switch (theme()) {
            case 1: return 0x000000;
            case 2: return 0x17181B;
            default: return 0x0A0C11;
        }
    }

    /** Extra alpha for the dark layer (OLED is darker). */
    public static int dimExtraAlpha() {
        return theme() == 1 ? 0x28 : 0;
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
        if (!menuOpen()) return argb;

        float t = transparency();
        if (t < 1.0F && a >= 0x30 && a < 0xF4) {
            a = Math.round(a + (0xF4 - a) * (1.0F - t));
        }
        switch (theme()) {
            case 1: rgb = 0x030304; break;
            case 2: rgb = 0x1C1D21; break;
            default: break;
        }
        return (a << 24) | rgb;
    }

    private static boolean menuOpen() {
        GuiScreen s = Minecraft.getMinecraft().currentScreen;
        return s != null && !(s instanceof GuiChat) && !(s instanceof NelianHudEditor);
    }
}

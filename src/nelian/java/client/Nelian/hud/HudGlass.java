package client.Nelian.hud;

import client.Nelian.Nelianoptions;
import client.Nelian.gui.Draw;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Shared look for HUD widgets, same colours and shapes as the 1.8.9 {@code HudGlass}. "Glass HUD"
 * (mod 26) on: shadow, blurred game frame behind ({@link HudBackdrop}), tint and a top-lit rim.
 * Off: the flat, denser fill with a hairline border of 1.8.9.
 */
public final class HudGlass {
    public static final int TEXT = 0xFFF2F2F5;
    public static final int TEXT_DIM = 0xFFB4B6C0;
    public static final int TEXT_FAINT = 0xFF8C8F9A;
    public static final int ACCENT = 0xFF8F80E8;
    public static final int GOOD = 0xFF7EDB9A;
    public static final int BAD = 0xFFF07A7A;
    public static final int WARN = 0xFFF0C46A;
    public static final int RADIUS = 6;
    public static final int TINT = 0x8A0E0E14;

    private HudGlass() { }

    public static boolean glassEnabled() {
        return Nelianoptions.hudGlassEnabled;
    }

    public static void surface(GuiGraphics g, float x, float y, float w, float h) {
        surface(g, x, y, w, h, RADIUS, TINT);
    }

    public static void surface(GuiGraphics g, float x, float y, float w, float h, float radius, int tint) {
        if (w <= 0 || h <= 0 || (tint >>> 24) == 0) return;
        if (glassEnabled()) {
            // 1.8.9 LiquidGlass look: soft shadow, blurred frame behind, tint, top-lit rim
            Draw.shadow(g, x, y, w, h, radius, 3.0F, 0.6F);
            boolean blurred = HudBackdrop.draw(g, x, y, w, h, radius, Draw.fade(0xFFFFFFFF));
            // without the blur (first frame, previews in screens) a little denser so text stays readable
            int a = blurred ? (tint >>> 24) : Math.min(255, (tint >>> 24) + 30);
            Draw.roundRect(g, x, y, w, h, radius, (a << 24) | (tint & 0xFFFFFF));
            Draw.roundRing(g, x, y, w, h, radius, 1, 0x46FFFFFF, 0x0CFFFFFF);
        } else {
            int a = Math.min(255, (tint >>> 24) + 70);
            Draw.roundRect(g, x, y, w, h, radius, (a << 24) | (tint & 0xFFFFFF));
            Draw.roundRing(g, x, y, w, h, radius, 1, 0x14FFFFFF, 0x14FFFFFF);
        }
    }

    /** Small heading at the top of panel widgets. */
    public static void title(GuiGraphics g, String text, float x, float y) {
        Draw.text(g, text, x, y, TEXT_DIM);
    }

    /** Thin rounded progress bar, value 0..1. */
    public static void bar(GuiGraphics g, float x, float y, float w, float h, float value, int color) {
        value = Math.max(0.0F, Math.min(1.0F, value));
        Draw.roundRect(g, x, y, w, h, h / 2.0F, 0x26FFFFFF);
        if (value > 0.0F) Draw.roundRect(g, x, y, Math.max(h, w * value), h, h / 2.0F, color);
    }

    public static void dot(GuiGraphics g, float cx, float cy, float r, int color) {
        Draw.dot(g, cx, cy, r, color);
    }

    public static int text(GuiGraphics g, String s, float x, float y, int color) {
        Draw.text(g, s, x, y, color);
        return Draw.width(s);
    }

    /** Durability / health colour: green above 50%, amber above 20%, red below. */
    public static int levelColor(float fraction) {
        return fraction > 0.5F ? GOOD : (fraction > 0.2F ? WARN : BAD);
    }

    // ------------------------------------------------------------------ pills (FPS, CPS)

    public static final int PILL_PAD_X = 6;
    public static final int PILL_H = 15;

    public static int pillWidth(String s) {
        return Draw.width(s) + PILL_PAD_X * 2;
    }
}

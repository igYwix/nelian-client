package client.Nelian.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Shared look for every menu screen (vanilla, OptiFine and Nelian): the same quiet, translucent
 * style as the main menu over the blurred panorama.
 *
 * Neutral buttons are a faint white fill that brightens on hover; "primary" buttons use the muted
 * accent; "danger" buttons stay neutral and turn red only on hover. No borders, no shadows, no
 * colour cycling. All shapes go through {@link GuiStyle#rect} (anti-aliased SDF).
 */
public final class MenuStyle {

    private MenuStyle() { }

    public static final int ACCENT = 0x6F5FD0;
    public static final int DANGER = 0xFF5A6E;

    public static final int TEXT = 0xFFE8EAF0;
    public static final int TEXT_DIM = 0xFF9AA0AE;
    public static final int TEXT_OFF = 0xFF666C78;

    /** Window / panel behind a group of controls. */
    public static final int PANEL = 0xB80C0E13;
    public static final int FILL = 0x1AFFFFFF;
    public static final int FILL_HOVER = 0x2EFFFFFF;
    public static final int FILL_OFF = 0x0CFFFFFF;
    public static final int DIVIDER = 0x1AFFFFFF;

    public static final float RADIUS = 4.0F;

    public enum Kind { NEUTRAL, PRIMARY, DANGER }

    // ------------------------------------------------------------------ buttons

    public static int buttonFill(Kind kind, boolean enabled, float hover) {
        if (!enabled) return FILL_OFF;
        switch (kind) {
            case PRIMARY: return mix(0xB0000000 | ACCENT, 0xE0000000 | 0x7E6EDC, hover);
            case DANGER: return mix(FILL, 0x60000000 | DANGER, hover);
            default: return mix(FILL, FILL_HOVER, hover);
        }
    }

    public static int buttonText(boolean enabled, float hover) {
        return enabled ? mix(TEXT, 0xFFFFFFFF, hover) : TEXT_OFF;
    }

    /** Full button: rounded fill and a centred, trimmed label. */
    public static void button(int x, int y, int w, int h, String label, Kind kind, boolean enabled, float hover) {
        GuiStyle.rect(x, y, w, h, Math.min(RADIUS, h / 2.0F), buttonFill(kind, enabled, hover));
        if (label == null || label.isEmpty()) return;
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        String s = fr.getStringWidth(label) > w - 6 ? fr.trimStringToWidth(label, w - 10) + "..." : label;
        fr.drawString(s, x + (w - fr.getStringWidth(s)) / 2.0F, y + (h - 8) / 2.0F + 0.5F, buttonText(enabled, hover), false);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    // ------------------------------------------------------------------ sliders

    /**
     * Slider drawn over an already-drawn button face: a thin track along the bottom with the
     * filled part in the accent colour and a small white knob.
     */
    public static void sliderTrack(int x, int y, int w, int h, float value, boolean enabled) {
        value = Math.max(0.0F, Math.min(1.0F, value));
        float tx = x + 6.0F, tw = w - 12.0F, ty = y + h - 4.5F;
        GuiStyle.rect(tx, ty, tw, 2.0F, 1.0F, 0x2EFFFFFF);
        float fill = tw * value;
        if (fill > 0.5F) GuiStyle.rect(tx, ty, fill, 2.0F, 1.0F, enabled ? 0xFF000000 | ACCENT : 0x40FFFFFF);
        GuiStyle.rect(tx + fill - 2.0F, ty - 2.0F, 4.0F, 6.0F, 2.0F, enabled ? 0xFFFFFFFF : 0x80FFFFFF);
    }

    // -------------------------------------------------------------- text fields

    public static void field(int x, int y, int w, int h, boolean focused) {
        if (focused) GuiStyle.rect(x - 1, y - 1, w + 2, h + 2, RADIUS + 1.0F, 0x80000000 | ACCENT);
        GuiStyle.rect(x, y, w, h, RADIUS, 0xC00A0B10);
    }

    // -------------------------------------------------------------------- lists

    public static void selection(int x, int y, int w, int h) {
        GuiStyle.rect(x, y, w, h, RADIUS, 0x24FFFFFF);
    }

    public static void scrollbar(int x, int top, int bottom, int thumbY, int thumbH) {
        scrollbar(x, top, bottom, thumbY, thumbH, 1.0F);
    }

    /** Scrollbar that fades with the screen's open/close animation. */
    public static void scrollbar(int x, int top, int bottom, int thumbY, int thumbH, float alpha) {
        if (alpha <= 0.01F) return;
        GuiStyle.rect(x, top, 3, bottom - top, 1.5F, alpha(0x14FFFFFF, alpha));
        GuiStyle.rect(x, thumbY, 3, thumbH, 1.5F, alpha(0x66FFFFFF, alpha));
    }

    // -------------------------------------------------------------------- text

    /** Screen title: plain white, slightly larger, no colour codes. */
    public static void title(String text, float centerX, float y) {
        title(text, centerX, y, 1.0F);
    }

    public static void title(String text, float centerX, float y, float alpha) {
        if (alpha <= 0.02F) return;
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        float scale = 1.25F;
        GlStateManager.pushMatrix();
        GlStateManager.translate(centerX - fr.getStringWidth(text) * scale / 2.0F, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        fr.drawString(text, 0, 0, alpha(TEXT, alpha), false);
        GlStateManager.popMatrix();
    }

    /** Centred line of dim secondary text (subtitles, hints). */
    public static void caption(String text, float centerX, float y, float alpha) {
        if (alpha <= 0.02F) return;
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        fr.drawString(text, centerX - fr.getStringWidth(text) / 2.0F, y, alpha(TEXT_DIM, alpha), false);
    }

    /** Multiplies the colour's own alpha (keeps translucent colours translucent). */
    public static int alpha(int argb, float a) {
        a = Math.max(0.0F, Math.min(1.0F, a));
        return Math.round((argb >>> 24) * a) << 24 | (argb & 0xFFFFFF);
    }

    // ------------------------------------------------------------------- colour

    public static int mix(int a, int b, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16
                | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }
}

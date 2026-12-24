package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.ShaderRect;
import client.Nelian.Render.glass.GlassStyle;
import client.Nelian.Render.glass.LiquidGlass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Shared look for HUD widgets: one surface style, one title style, one text style.
 *
 * With "Glass HUD" on (also Interface -> "Draw HUD Elements with Blur"), the backdrop is blurred lazily, at most once per frame and only when a
 * widget actually draws a surface. With it off the same shapes are drawn as flat translucent
 * rounded rectangles, which costs nothing extra.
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

    private static final GlassStyle STYLE = new GlassStyle()
            .refraction(3.0F).edge(5.0F).shadow(4.0F).rim(0.55F);
    private static boolean captured;

    private HudGlass() { }

    /** Call once at the start of every HUD/editor frame. */
    public static void newFrame() {
        captured = false;
    }

    /** Captures the blurred backdrop now if glass is on and it has not been captured this frame. */
    public static void ensureBackdrop() {
        if (!captured && glassEnabled() && LiquidGlass.isSupported()) {
            LiquidGlass.captureBackdrop();
            captured = true;
        }
    }

    public static boolean glassEnabled() {
        return Nelianoptions.hudGlassEnabled;
    }

    /** Standard widget surface. */
    public static void surface(float x, float y, float w, float h) {
        surface(x, y, w, h, RADIUS, 0x8A0E0E14);
    }

    /** Surface with a custom radius and ARGB tint (alpha = density). */
    public static void surface(float x, float y, float w, float h, float radius, int tint) {
        if (w <= 0 || h <= 0 || (tint >>> 24) == 0) return;
        if (glassEnabled() && LiquidGlass.isSupported()) {
            if (!captured) {
                LiquidGlass.captureBackdrop();
                captured = true;
            }
            if (LiquidGlass.hasBackdrop()) {
                LiquidGlass.draw(x, y, w, h, radius, STYLE.tint(tint).alpha(1.0F).noHover());
                restore();
                return;
            }
        }
        int a = Math.min(255, (tint >>> 24) + 70);
        int fill = (a << 24) | (tint & 0xFFFFFF);
        ShaderRect.draw(x, y, w, h, radius, radius, fill, fill, 0x14FFFFFF, 1.0F, 0.0F);
        restore();
    }

    /** Small heading used at the top of panel widgets. */
    public static void title(String text, float x, float y) {
        Minecraft.getMinecraft().fontRendererObj.drawString(text, x, y, TEXT_DIM, false);
    }

    /** Hairline divider. */
    public static void divider(float x, float y, float w) {
        ShaderRect.draw(x, y, w, 0.75F, 0.0F, 0.0F, 0x1AFFFFFF, 0x1AFFFFFF, 0, 0.0F, 0.0F);
        restore();
    }

    /** Thin rounded progress bar, value 0..1. */
    public static void bar(float x, float y, float w, float h, float value, int color) {
        value = Math.max(0.0F, Math.min(1.0F, value));
        ShaderRect.draw(x, y, w, h, h / 2.0F, h / 2.0F, 0x26FFFFFF, 0x26FFFFFF, 0, 0.0F, 0.0F);
        if (value > 0.0F) ShaderRect.draw(x, y, Math.max(h, w * value), h, h / 2.0F, h / 2.0F, color, color, 0, 0.0F, 0.0F);
        restore();
    }

    public static void dot(float cx, float cy, float r, int color) {
        ShaderRect.draw(cx - r, cy - r, r * 2, r * 2, r, r, color, color, 0, 0.0F, 0.0F);
        restore();
    }

    public static int text(String s, float x, float y, int color) {
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        fr.drawString(s, x, y, color, false);
        return fr.getStringWidth(s);
    }

    /** Durability / health style colour: green above 50%, amber above 20%, red below. */
    public static int levelColor(float fraction) {
        return fraction > 0.5F ? GOOD : (fraction > 0.2F ? WARN : BAD);
    }

    private static void restore() {
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    // ------------------------------------------------------------------ text widgets

    public static final int PILL_PAD_X = 6;
    public static final int PILL_H = 15;

    // The FPS number changes once a second; its strings and width are kept until it does.
    private static int fpsValue = Integer.MIN_VALUE, fpsWidthValue;
    private static String fpsNum, fpsFull;
    private static FontRenderer fpsFont;

    private static void updateFps() {
        int fps = Minecraft.getDebugFPS();
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        if (fps == fpsValue && fr == fpsFont && fpsFull != null) return;
        fpsValue = fps;
        fpsFont = fr;
        fpsNum = String.valueOf(fps);
        fpsFull = fpsNum + " FPS";
        fpsWidthValue = -1; // measured lazily: the font may not be ready yet
    }

    public static String fpsText() { updateFps(); return fpsFull; }

    public static int fpsWidth() {
        updateFps();
        if (fpsWidthValue < 0) fpsWidthValue = fpsFont.getStringWidth(fpsFull) + PILL_PAD_X * 2;
        return fpsWidthValue;
    }

    /** Nelian Font or Nick Hider changed how text is measured. */
    public static void invalidateText() {
        fpsFull = null;
    }

    public static void drawFps(int x, int y, float scale) {
        updateFps();
        String num = fpsNum;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        surface(0, 0, fpsWidth(), PILL_H);
        int tx = PILL_PAD_X;
        tx += text(num, tx, 4, TEXT);
        text(" FPS", tx, 4, TEXT_DIM);
        GlStateManager.popMatrix();
    }

    public static String cpsText(int left, int right) { return left + " | " + right + " CPS"; }

    public static int cpsWidth(int left, int right) {
        return Minecraft.getMinecraft().fontRendererObj.getStringWidth(cpsText(left, right)) + PILL_PAD_X * 2;
    }

    public static void drawCps(int x, int y, float scale, int left, int right, int leftColor, int rightColor) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        surface(0, 0, cpsWidth(left, right), PILL_H);
        int tx = PILL_PAD_X;
        tx += text(String.valueOf(left), tx, 4, 0xFF000000 | leftColor);
        tx += text(" | ", tx, 4, TEXT_FAINT);
        tx += text(String.valueOf(right), tx, 4, 0xFF000000 | rightColor);
        text(" CPS", tx, 4, TEXT_DIM);
        GlStateManager.popMatrix();
    }
}

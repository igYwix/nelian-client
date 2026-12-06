package client.Nelian.gui;

import client.Nelian.Render.ShaderRect;
import client.Nelian.Render.glass.GlassStyle;
import client.Nelian.Render.glass.Glyphs;
import client.Nelian.Render.glass.LiquidGlass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;

/** Shared chrome for the mod settings pages (window, back button, title). */
public final class GuiStyle {
    private static final GlassStyle WINDOW = GlassStyle.panel().tint(0x780A0910).shadow(22.0F).refraction(8.0F).edge(14.0F);
    private static final GlassStyle BACK = GlassStyle.control().shadow(3.0F);

    private GuiStyle() { }

    /** Settings window. Keeps the old signature; the colour's alpha still controls density. */
    public static void drawBlurredPanel(int x, int y, int width, int height, double radius, int color) {
        if (FittedScreen.drawingHosted()) return; // the mod menu draws the window
        int a = Math.max(0x60, Math.min(0xA0, (color >>> 24) & 255));
        LiquidGlass.captureBackdrop();
        LiquidGlass.draw(x, y, width, height, (float) Math.max(radius, 14.0), WINDOW.tint((a << 24) | 0x0A0910).noHover());
        restore();
    }

    /** Round glass back button with a chevron. */
    public static void drawBackButton(FontRenderer font, int x, int y, int size, boolean hovered) {
        if (FittedScreen.drawingHosted()) return;
        float s = size - 8.0F;
        float bx = x + 4.0F, by = y + 4.0F;
        LiquidGlass.draw(bx, by, s, s, s / 2.0F, BACK.tint(hovered ? 0x34FFFFFF : 0x1CFFFFFF).noHover());
        Glyphs.chevronLeft(bx + s / 2.0F - 1.0F, by + s / 2.0F, s * 0.42F, hovered ? 0xFFFFFFFF : 0xFFC4C2CE);
        restore();
    }

    /** Page title, same size as the mod menu header. */
    public static void drawTitle(String text, int x, int y) {
        if (FittedScreen.drawingHosted()) return;
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y - 2, 0.0F);
        GlStateManager.scale(1.5F, 1.5F, 1.0F);
        fr.drawString(text, 0, 0, 0xFFFFFFFF, false);
        GlStateManager.popMatrix();
    }

    private static void restore() {
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Colours for settings pages (cards are translucent so the glass window shows through). */
    public static final class Theme {
        public static final int OVERLAY = 0x00000000;
        public static final int PANEL = 0x780A0910;
        public static final int CARD = 0x14FFFFFF;
        public static final int CARD_HOVER = 0x22FFFFFF;
        public static final int TOGGLE_ON = 0xFF6F5FD0;
        public static final int TOGGLE_OFF = 0xFF3A3944;
        public static final int TEXT = 0xFFFFFFFF;
        public static final int DESC = 0xFF9C9AA8;

        private Theme() { }
    }

    /** Shrink factor of a {@link FittedScreen}, 1 for any other screen. */
    public static float fit(net.minecraft.client.gui.GuiScreen screen) {
        return screen instanceof FittedScreen ? ((FittedScreen) screen).fit() : 1.0F;
    }

    /**
     * glScissor for pages that compute the box as {@code virtual * guiScale} pixels with y from
     * the bottom. Applies the FittedScreen shrink (which is anchored at the top-left).
     */
    public static void scissor(net.minecraft.client.gui.GuiScreen screen, int x, int y, int w, int h) {
        if (FittedScreen.hostScissor(x, y, w, h)) return;
        float f = fit(screen);
        int dh = Minecraft.getMinecraft().displayHeight;
        org.lwjgl.opengl.GL11.glScissor(Math.round(x * f), Math.round(dh - (dh - y) * f),
                Math.max(0, Math.round(w * f)), Math.max(0, Math.round(h * f)));
    }

    /** Rounded card/row rectangle for settings pages (SDF, shows translucent colours correctly). */
    public static void rect(float x, float y, float w, float h, float radius, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        ShaderRect.draw(x, y, w, h, radius, radius, color, color, 0, 0.0F, 0.0F);
        restore();
    }

    /** Linear ARGB mix, {@code t} clamped to 0..1. */
    public static int mix(int from, int to, float t) {
        float a = Math.max(0.0F, Math.min(1.0F, t));
        int ra = Math.round(((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * a);
        int rr = Math.round(((from >>> 16) & 255) + (((to >>> 16) & 255) - ((from >>> 16) & 255)) * a);
        int rg = Math.round(((from >>> 8) & 255) + (((to >>> 8) & 255) - ((from >>> 8) & 255)) * a);
        int rb = Math.round((from & 255) + ((to & 255) - (from & 255)) * a);
        return (ra << 24) | (rr << 16) | (rg << 8) | rb;
    }

    /** Theme card; {@code hover} 0..1 fades it to the hover colour. */
    public static void card(float x, float y, float w, float h, float hover) {
        rect(x, y, w, h, 8, mix(Theme.CARD, Theme.CARD_HOVER, hover));
    }

    /** Background of a segmented (two/three option) switch. */
    public static final int SEGMENT_BG = 0x40000000;

    /** Thin rounded rect helper used by the toggle/slider. */
    static void pill(float x, float y, float w, float h, int color) {
        ShaderRect.draw(x, y, w, h, h / 2.0F, h / 2.0F, color, color, 0, 0.0F, 0.0F);
    }
}

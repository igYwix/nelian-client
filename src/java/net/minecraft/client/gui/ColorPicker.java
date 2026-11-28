package net.minecraft.client.gui;

import client.Nelian.gui.GuiStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.Locale;

/**
 * Colour picker dialog used by the settings pages.
 * Layout: header, saturation/brightness square with hue and opacity bars beside it,
 * a preview with the hex value, and two rows of preset swatches.
 * All GL state goes through GlStateManager so the square is never tinted by stale state.
 */
public class ColorPicker {

    private static final Minecraft mc = Minecraft.getMinecraft();

    private static final int W = 300, H = 270;
    private static final int PAD = 16;
    private static final int HEADER = 36;
    private static final int BOX_H = 128;
    private static final int BAR_W = 12, BAR_GAP = 8;
    private static final int SWATCH = 21, SWATCH_GAP = 6, SWATCH_COLS = 10;

    private static final int TEXT = GuiStyle.Theme.TEXT;
    private static final int DESC = GuiStyle.Theme.DESC;

    private float hue, saturation, brightness, alpha = 1.0f;
    private int currentColor = 0xFFFFFFFF;

    private boolean dragBox, dragHue, dragAlpha;

    private int x, y;
    private ColorChangeListener listener;
    private boolean closed = false;

    private static final int[] PRESETS = {
        0xFFFFFFFF, 0xFFC8C8D0, 0xFF808088, 0xFF3A3A42, 0xFF000000,
        0xFFFF4D4D, 0xFFFF8A3C, 0xFFFFC93C, 0xFFFFF15C, 0xFF9BE15D,
        0xFF3DDC84, 0xFF2EC4B6, 0xFF3CC8FF, 0xFF4D8BFF, 0xFF6F5FD0,
        0xFF9B5CFF, 0xFFD45CFF, 0xFFFF5CB8, 0xFFFF8FA3, 0xFFB08968
    };

    public interface ColorChangeListener {
        void onColorChanged(int color);
    }

    public ColorPicker(int x, int y, int initialColor) {
        this.x = x;
        this.y = y;
        setColor(initialColor);
    }

    public void setColor(int color) {
        this.currentColor = color;
        float[] hsb = Color.RGBtoHSB((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, null);
        this.hue = hsb[0];
        this.saturation = hsb[1];
        this.brightness = hsb[2];
        this.alpha = ((color >>> 24) & 0xFF) / 255.0f;
    }

    public int getColor() { return currentColor; }
    public void setListener(ColorChangeListener listener) { this.listener = listener; }
    public void setPosition(int x, int y) { this.x = x; this.y = y; }
    public boolean isClosed() { return closed; }

    // ------------------------------------------------------------------ layout

    private int boxX() { return x + PAD; }
    private int boxY() { return y + HEADER; }
    private int boxW() { return W - PAD * 2 - (BAR_W + BAR_GAP) * 2; }
    private int hueX() { return boxX() + boxW() + BAR_GAP; }
    private int alphaX() { return hueX() + BAR_W + BAR_GAP; }
    private int infoY() { return boxY() + BOX_H + 12; }
    private int swatchY() { return infoY() + 34; }
    private int swatchX(int i) { return x + PAD + (i % SWATCH_COLS) * (SWATCH + SWATCH_GAP); }
    private int swatchRowY(int i) { return swatchY() + (i / SWATCH_COLS) * (SWATCH + SWATCH_GAP); }
    private int closeX() { return x + W - 34; }
    private int closeY() { return y + 8; }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    // ------------------------------------------------------------------ render

    public void render(int mouseX, int mouseY) {
        if (dragBox) applyBox(mouseX, mouseY);
        if (dragHue) applyHue(mouseY);
        if (dragAlpha) applyAlpha(mouseY);
        if (!Mouse.isButtonDown(0)) dragBox = dragHue = dragAlpha = false;

        GuiStyle.drawBlurredPanel(x, y, W, H, 12, GuiStyle.Theme.PANEL);

        mc.fontRendererObj.drawString("Select Color", x + PAD, y + 14, TEXT);
        boolean closeHover = in(mouseX, mouseY, closeX(), closeY(), 26, 26);
        GuiStyle.rect(closeX(), closeY(), 26, 26, 7, closeHover ? 0x33FF5A5A : 0x14FFFFFF);
        mc.fontRendererObj.drawString("✕", closeX() + 9, closeY() + 9, closeHover ? 0xFFFF7070 : DESC);

        int bx = boxX(), by = boxY(), bw = boxW();
        GuiStyle.rect(bx - 2, by - 2, bw + 4, BOX_H + 4, 6, 0x22FFFFFF);
        drawSvSquare(bx, by, bw, BOX_H);

        // hue bar
        int hx = hueX();
        GuiStyle.rect(hx - 2, by - 2, BAR_W + 4, BOX_H + 4, 6, 0x22FFFFFF);
        drawHueBar(hx, by, BAR_W, BOX_H);
        drawBarHandle(hx, by + Math.round(hue * BOX_H), BAR_W);

        // opacity bar
        int ax = alphaX();
        GuiStyle.rect(ax - 2, by - 2, BAR_W + 4, BOX_H + 4, 6, 0x22FFFFFF);
        drawChecker(ax, by, BAR_W, BOX_H, 4);
        int rgb = currentColor & 0xFFFFFF;
        gradient(ax, by, ax + BAR_W, by + BOX_H, 0xFF000000 | rgb, 0xFF000000 | rgb, rgb, rgb);
        drawBarHandle(ax, by + Math.round((1.0f - alpha) * BOX_H), BAR_W);

        // picker ring on the square
        int cx = bx + Math.round(saturation * bw), cy = by + Math.round((1.0f - brightness) * BOX_H);
        GuiStyle.rect(cx - 6, cy - 6, 12, 12, 6, 0xFFFFFFFF);
        GuiStyle.rect(cx - 4, cy - 4, 8, 8, 4, 0xFF000000 | rgb);

        // preview + values
        int iy = infoY();
        GuiStyle.rect(x + PAD, iy, 40, 24, 6, 0x22FFFFFF);
        drawChecker(x + PAD + 2, iy + 2, 36, 20, 4);
        fill(x + PAD + 2, iy + 2, x + PAD + 38, iy + 22, currentColor);
        String hex = String.format(Locale.ROOT, "#%06X", rgb);
        mc.fontRendererObj.drawString(hex, x + PAD + 50, iy + 3, TEXT);
        mc.fontRendererObj.drawString("Opacity " + Math.round(alpha * 100) + "%", x + PAD + 50, iy + 14, DESC);
        String hsb = "H " + Math.round(hue * 360) + "  S " + Math.round(saturation * 100) + "  B " + Math.round(brightness * 100);
        mc.fontRendererObj.drawString(hsb, x + W - PAD - mc.fontRendererObj.getStringWidth(hsb), iy + 8, DESC);

        // presets
        for (int i = 0; i < PRESETS.length; i++) {
            int sx = swatchX(i), sy = swatchRowY(i);
            boolean hover = in(mouseX, mouseY, sx, sy, SWATCH, SWATCH);
            boolean selected = (PRESETS[i] & 0xFFFFFF) == rgb;
            if (selected || hover) GuiStyle.rect(sx - 2, sy - 2, SWATCH + 4, SWATCH + 4, 7, selected ? 0xCCFFFFFF : 0x44FFFFFF);
            GuiStyle.rect(sx, sy, SWATCH, SWATCH, 5, PRESETS[i]);
        }

        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private void drawBarHandle(int bx, int hy, int bw) {
        GuiStyle.rect(bx - 3, hy - 3, bw + 6, 6, 3, 0xFFFFFFFF);
        GuiStyle.rect(bx - 1, hy - 1, bw + 2, 2, 1, 0xFF1A1A20);
    }

    /** Saturation left to right, brightness top to bottom, drawn as exact per-column gradients. */
    private void drawSvSquare(int x0, int y0, int w, int h) {
        int cols = 24;
        begin();
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < cols; i++) {
            float s0 = i / (float) cols, s1 = (i + 1) / (float) cols;
            float l = x0 + w * s0, r = x0 + w * s1;
            int c0 = Color.HSBtoRGB(hue, s0, 1.0f), c1 = Color.HSBtoRGB(hue, s1, 1.0f);
            wr.pos(l, y0 + h, 0).color(0, 0, 0, 255).endVertex();
            wr.pos(r, y0 + h, 0).color(0, 0, 0, 255).endVertex();
            wr.pos(r, y0, 0).color((c1 >> 16) & 255, (c1 >> 8) & 255, c1 & 255, 255).endVertex();
            wr.pos(l, y0, 0).color((c0 >> 16) & 255, (c0 >> 8) & 255, c0 & 255, 255).endVertex();
        }
        t.draw();
        end();
    }

    private void drawHueBar(int x0, int y0, int w, int h) {
        int steps = 12;
        for (int i = 0; i < steps; i++) {
            int top = Color.HSBtoRGB(i / (float) steps, 1, 1), bottom = Color.HSBtoRGB((i + 1) / (float) steps, 1, 1);
            float a = y0 + h * i / (float) steps, b = y0 + h * (i + 1) / (float) steps;
            gradient(x0, a, x0 + w, b, top, top, bottom, bottom);
        }
    }

    private void drawChecker(int x0, int y0, int w, int h, int cell) {
        fill(x0, y0, x0 + w, y0 + h, 0xFFE6E6EA);
        for (int gy = 0; gy < h; gy += cell) {
            for (int gx = ((gy / cell) % 2) * cell; gx < w; gx += cell * 2) {
                fill(x0 + gx, y0 + gy, Math.min(x0 + gx + cell, x0 + w), Math.min(y0 + gy + cell, y0 + h), 0xFFB4B4BC);
            }
        }
    }

    private static void begin() {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static void end() {
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static void fill(float l, float t, float r, float b, int argb) {
        gradient(l, t, r, b, argb, argb, argb, argb);
    }

    /** Quad with a colour per corner (top-left, top-right, bottom-left, bottom-right, ARGB). */
    private static void gradient(float l, float t, float r, float b, int tl, int tr, int bl, int br) {
        begin();
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        vertex(wr, l, b, bl);
        vertex(wr, r, b, br);
        vertex(wr, r, t, tr);
        vertex(wr, l, t, tl);
        tess.draw();
        end();
    }

    private static void vertex(WorldRenderer wr, float x, float y, int argb) {
        wr.pos(x, y, 0).color((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, (argb >>> 24) & 255).endVertex();
    }

    // ------------------------------------------------------------------ input

    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) return false;

        if (in(mouseX, mouseY, closeX(), closeY(), 26, 26)) {
            closed = true;
            return true;
        }
        int by = boxY();
        if (in(mouseX, mouseY, boxX() - 3, by - 3, boxW() + 6, BOX_H + 6)) {
            dragBox = true;
            applyBox(mouseX, mouseY);
            return false;
        }
        if (in(mouseX, mouseY, hueX() - 3, by - 3, BAR_W + 6, BOX_H + 6)) {
            dragHue = true;
            applyHue(mouseY);
            return false;
        }
        if (in(mouseX, mouseY, alphaX() - 3, by - 3, BAR_W + 6, BOX_H + 6)) {
            dragAlpha = true;
            applyAlpha(mouseY);
            return false;
        }
        for (int i = 0; i < PRESETS.length; i++) {
            if (in(mouseX, mouseY, swatchX(i), swatchRowY(i), SWATCH, SWATCH)) {
                float a = alpha;
                setColor(PRESETS[i]);
                alpha = a;
                updateColor();
                return false;
            }
        }
        // a click outside the dialog closes it
        if (!in(mouseX, mouseY, x, y, W, H)) {
            closed = true;
            return true;
        }
        return false;
    }

    private void applyBox(int mouseX, int mouseY) {
        saturation = clamp01((mouseX - boxX()) / (float) boxW());
        brightness = 1.0f - clamp01((mouseY - boxY()) / (float) BOX_H);
        updateColor();
    }

    private void applyHue(int mouseY) {
        hue = Math.min(0.999f, clamp01((mouseY - boxY()) / (float) BOX_H));
        updateColor();
    }

    private void applyAlpha(int mouseY) {
        alpha = 1.0f - clamp01((mouseY - boxY()) / (float) BOX_H);
        updateColor();
    }

    private static float clamp01(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    private void updateColor() {
        int rgb = Color.HSBtoRGB(hue, saturation, brightness);
        currentColor = (Math.round(alpha * 255) << 24) | (rgb & 0x00FFFFFF);
        if (listener != null) listener.onColorChanged(currentColor);
    }
}

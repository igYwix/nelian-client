package client.Nelian.gui;

import java.awt.Color;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Colour picker dialog of the settings pages, port of the 1.8.9 {@code net.minecraft.client.gui.ColorPicker}:
 * header, saturation/brightness square with hue and opacity bars beside it, a preview with the
 * hex value, and two rows of preset swatches. The owning screen forwards drag and release.
 */
public class ColorPicker {
    public static final int W = 300, H = 270;
    private static final int PAD = 16;
    private static final int HEADER = 36;
    private static final int BOX_H = 128;
    private static final int BAR_W = 12, BAR_GAP = 8;
    private static final int SWATCH = 21, SWATCH_GAP = 6, SWATCH_COLS = 10;
    private static final int TEXT = GuiStyle.Theme.TEXT;
    private static final int DESC = GuiStyle.Theme.DESC;
    private static final int[] PRESETS = {
        0xFFFFFFFF, 0xFFC8C8D0, 0xFF808088, 0xFF3A3A42, 0xFF000000,
        0xFFFF4D4D, 0xFFFF8A3C, 0xFFFFC93C, 0xFFFFF15C, 0xFF9BE15D,
        0xFF3DDC84, 0xFF2EC4B6, 0xFF3CC8FF, 0xFF4D8BFF, 0xFF6F5FD0,
        0xFF9B5CFF, 0xFFD45CFF, 0xFFFF5CB8, 0xFFFF8FA3, 0xFFB08968
    };

    private float hue, saturation, brightness, alpha = 1.0f;
    private int currentColor = 0xFFFFFFFF;
    private boolean dragBox, dragHue, dragAlpha;
    private int x, y;
    private ColorChangeListener listener;
    private boolean closed;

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

    public void render(GuiGraphics g, int mouseX, int mouseY) {
        GuiStyle.drawBlurredPanel(g, x, y, W, H, 12, GuiStyle.Theme.PANEL);
        Draw.text(g, "Select Color", x + PAD, y + 14, TEXT);
        boolean closeHover = in(mouseX, mouseY, closeX(), closeY(), 26, 26);
        Draw.roundRect(g, closeX(), closeY(), 26, 26, 7, closeHover ? 0x33FF5A5A : 0x14FFFFFF);
        Draw.cross(g, closeX() + 13, closeY() + 13, 8, closeHover ? 0xFFFF7070 : DESC);

        int bx = boxX(), by = boxY(), bw = boxW();
        Draw.roundRect(g, bx - 2, by - 2, bw + 4, BOX_H + 4, 6, 0x22FFFFFF);
        for (int i = 0; i < bw; i++) {
            int top = Color.HSBtoRGB(hue, (i + 0.5f) / bw, 1.0f) | 0xFF000000;
            g.fillGradient(bx + i, by, bx + i + 1, by + BOX_H, top, 0xFF000000);
        }

        int hx = hueX();
        Draw.roundRect(g, hx - 2, by - 2, BAR_W + 4, BOX_H + 4, 6, 0x22FFFFFF);
        int steps = 12;
        for (int i = 0; i < steps; i++) {
            int top = Color.HSBtoRGB(i / (float) steps, 1, 1) | 0xFF000000;
            int bottom = Color.HSBtoRGB((i + 1) / (float) steps, 1, 1) | 0xFF000000;
            int a = by + BOX_H * i / steps, b = by + BOX_H * (i + 1) / steps;
            g.fillGradient(hx, a, hx + BAR_W, b, top, bottom);
        }
        barHandle(g, hx, by + Math.round(hue * BOX_H), BAR_W);

        int ax = alphaX();
        Draw.roundRect(g, ax - 2, by - 2, BAR_W + 4, BOX_H + 4, 6, 0x22FFFFFF);
        checker(g, ax, by, BAR_W, BOX_H, 4);
        int rgb = currentColor & 0xFFFFFF;
        g.fillGradient(ax, by, ax + BAR_W, by + BOX_H, 0xFF000000 | rgb, rgb);
        barHandle(g, ax, by + Math.round((1.0f - alpha) * BOX_H), BAR_W);

        int cx = bx + Math.round(saturation * bw), cy = by + Math.round((1.0f - brightness) * BOX_H);
        Draw.roundRect(g, cx - 6, cy - 6, 12, 12, 6, 0xFFFFFFFF);
        Draw.roundRect(g, cx - 4, cy - 4, 8, 8, 4, 0xFF000000 | rgb);

        int iy = infoY();
        Draw.roundRect(g, x + PAD, iy, 40, 24, 6, 0x22FFFFFF);
        checker(g, x + PAD + 2, iy + 2, 36, 20, 4);
        g.fill(x + PAD + 2, iy + 2, x + PAD + 38, iy + 22, currentColor);
        Draw.text(g, String.format(Locale.ROOT, "#%06X", rgb), x + PAD + 50, iy + 3, TEXT);
        Draw.text(g, "Opacity " + Math.round(alpha * 100) + "%", x + PAD + 50, iy + 14, DESC);
        String hsb = "H " + Math.round(hue * 360) + "  S " + Math.round(saturation * 100) + "  B " + Math.round(brightness * 100);
        Draw.text(g, hsb, x + W - PAD - Draw.width(hsb), iy + 8, DESC);

        for (int i = 0; i < PRESETS.length; i++) {
            int sx = swatchX(i), sy = swatchRowY(i);
            boolean hover = in(mouseX, mouseY, sx, sy, SWATCH, SWATCH);
            boolean selected = (PRESETS[i] & 0xFFFFFF) == rgb;
            if (selected || hover) Draw.roundRect(g, sx - 2, sy - 2, SWATCH + 4, SWATCH + 4, 7, selected ? 0xCCFFFFFF : 0x44FFFFFF);
            Draw.roundRect(g, sx, sy, SWATCH, SWATCH, 5, PRESETS[i]);
        }
    }

    private static void barHandle(GuiGraphics g, int bx, int hy, int bw) {
        Draw.roundRect(g, bx - 3, hy - 3, bw + 6, 6, 3, 0xFFFFFFFF);
        Draw.roundRect(g, bx - 1, hy - 1, bw + 2, 2, 1, 0xFF1A1A20);
    }

    private static void checker(GuiGraphics g, int x0, int y0, int w, int h, int cell) {
        g.fill(x0, y0, x0 + w, y0 + h, 0xFFE6E6EA);
        for (int gy = 0; gy < h; gy += cell) {
            for (int gx = ((gy / cell) % 2) * cell; gx < w; gx += cell * 2) {
                g.fill(x0 + gx, y0 + gy, Math.min(x0 + gx + cell, x0 + w), Math.min(y0 + gy + cell, y0 + h), 0xFFB4B4BC);
            }
        }
    }

    /** Returns true when the dialog closed (close button or a click outside it). */
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0) return false;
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
        if (!in(mouseX, mouseY, x, y, W, H)) {
            closed = true;
            return true;
        }
        return false;
    }

    public void mouseDragged(int mouseX, int mouseY) {
        if (dragBox) applyBox(mouseX, mouseY);
        if (dragHue) applyHue(mouseY);
        if (dragAlpha) applyAlpha(mouseY);
    }

    public void mouseReleased() {
        dragBox = dragHue = dragAlpha = false;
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

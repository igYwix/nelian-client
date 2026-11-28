package client.Nelian.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Flat backdrops of the settings previews (1.8.9 Scoreboard / Tab List pages). */
public final class PreviewBackgrounds {
    public static final String[] NAMES = {"Sky", "Sunset", "Night", "Grass", "Dark", "Light"};

    private PreviewBackgrounds() { }

    public static void draw(GuiGraphics g, int x, int y, int w, int h, int mode) {
        int horizon = y + (int) (h * 0.62F);
        switch (mode) {
            case 0 -> {
                g.fillGradient(x, y, x + w, horizon, 0xFF5AA9FF, 0xFFBFE3FF);
                checker(g, x, horizon, w, y + h - horizon, 0xFF4C8C2B, 0x14000000);
            }
            case 1 -> {
                g.fillGradient(x, y, x + w, horizon, 0xFF2B1055, 0xFFFF8A3D);
                checker(g, x, horizon, w, y + h - horizon, 0xFF1F1233, 0x14000000);
            }
            case 2 -> {
                g.fillGradient(x, y, x + w, horizon, 0xFF05060F, 0xFF141B3A);
                checker(g, x, horizon, w, y + h - horizon, 0xFF0B1A1F, 0x14000000);
            }
            case 3 -> checker(g, x, y, w, h, 0xFF5BA82F, 0x1A000000);
            case 4 -> g.fillGradient(x, y, x + w, y + h, 0xFF0B0B10, 0xFF1C1C26);
            default -> g.fillGradient(x, y, x + w, y + h, 0xFFE6E6E6, 0xFFFFFFFF);
        }
    }

    private static void checker(GuiGraphics g, int x, int y, int w, int h, int base, int shade) {
        g.fill(x, y, x + w, y + h, base);
        for (int gx = 0; gx < w; gx += 24) {
            for (int gy = 0; gy < h; gy += 24) {
                if (((gx / 24) + (gy / 24)) % 2 == 0) {
                    g.fill(x + gx, y + gy, Math.min(x + gx + 24, x + w), Math.min(y + gy + 24, y + h), shade);
                }
            }
        }
    }

    /** Frame + "Live preview" tag around a preview box. */
    public static void frame(GuiGraphics g, int x, int y, int w, int h) {
        Draw.roundRing(g, x - 4, y - 4, w + 8, h + 8, 12, 4, 0xFF1A1A1A, 0xFF1A1A1A);
        Draw.roundRing(g, x, y, w, h, 8, 1, 0xFF3A3A3A, 0xFF3A3A3A);
        Draw.roundRect(g, x + 8, y + 8, 78, 16, 8, 0x99000000);
        Draw.text(g, "Live preview", x + 14, y + 12, 0xFFFFFFFF);
    }
}

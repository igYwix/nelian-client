package client.Nelian.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Shared chrome for the mod settings pages (window, back button, title). Port of the 1.8.9 class. */
public final class GuiStyle {
    private GuiStyle() { }

    /** Settings window; the colour's alpha still controls density (0x60..0xA0). */
    public static void drawBlurredPanel(GuiGraphics g, int x, int y, int width, int height, double radius, int color) {
        if (FittedScreen.drawingHosted()) return; // the mod menu draws the window
        drawDialog(g, x, y, width, height, radius, color);
    }

    /** Same surface for dialogs over a page (colour picker): also drawn inside the mod menu. */
    public static void drawDialog(GuiGraphics g, int x, int y, int width, int height, double radius, int color) {
        int a = Math.max(0x60, Math.min(0xA0, (color >>> 24) & 255));
        // no blur behind single shapes in 1.21: denser, like the other 1.21 glass surfaces
        int tint = (Math.min(255, a + 0x40) << 24) | 0x0A0910;
        Draw.glass(g, x, y, width, height, (float) Math.max(radius, 14.0), tint, 14.0F, 1.0F);
    }

    /** Round glass back button with a chevron. */
    public static void drawBackButton(GuiGraphics g, int x, int y, int size, boolean hovered) {
        if (FittedScreen.drawingHosted()) return;
        float s = size - 8.0F;
        float bx = x + 4.0F, by = y + 4.0F;
        Draw.glass(g, bx, by, s, s, s / 2.0F, hovered ? 0x34FFFFFF : 0x1CFFFFFF, 2.0F, 1.0F);
        Icons.chevronLeft(g, bx + s / 2.0F - 1.0F, by + s / 2.0F, s * 0.42F, hovered ? 0xFFFFFFFF : 0xFFC4C2CE);
    }

    /** Page title, same size as the mod menu header. */
    public static void drawTitle(GuiGraphics g, String text, int x, int y) {
        if (FittedScreen.drawingHosted()) return;
        g.pose().pushMatrix();
        g.pose().translate(x, y - 2);
        g.pose().scale(1.5F, 1.5F);
        Draw.text(g, text, 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    /** Colours for settings pages (cards are translucent so the window shows through). */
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

    /** Rounded card/row rectangle for settings pages. */
    public static void rect(GuiGraphics g, float x, float y, float w, float h, float radius, int color) {
        Draw.roundRect(g, x, y, w, h, radius, color);
    }

    static void pill(GuiGraphics g, float x, float y, float w, float h, int color) {
        Draw.pill(g, x, y, w, h, color);
    }
}

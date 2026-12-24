package client.Nelian.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Shared chrome for the mod settings pages (window, back button, title). Port of the 1.8.9 class. */
public final class GuiStyle {
    /** Corner radius of cards, rows and controls. */
    public static final float RADIUS = 5.0F;
    /** Flat window colour, the same as the mod menu's. */
    static final int PANEL = 0xD0141519;

    private GuiStyle() { }

    /** Settings window. Keeps the old signature; every page has the same corners and colour. */
    public static void drawBlurredPanel(GuiGraphics g, int x, int y, int width, int height, double radius, int color) {
        if (FittedScreen.drawingHosted()) return; // the mod menu draws the window
        Draw.roundRect(g, x, y, width, height, 8, PANEL);
    }

    /** Dialogs over a page (colour picker), also drawn inside the mod menu: opaque, they cover controls. */
    public static void drawDialog(GuiGraphics g, int x, int y, int width, int height, double radius, int color) {
        Draw.shadow(g, x, y, width, height, 8, 10.0F, 1.0F);
        Draw.roundRect(g, x, y, width, height, 8, 0xF81B1C21);
    }

    /** Back chevron, brighter under the mouse. */
    public static void drawBackButton(GuiGraphics g, int x, int y, int size, boolean hovered) {
        if (FittedScreen.drawingHosted()) return;
        Icons.chevronLeft(g, x + size / 2.0F - 1.0F, y + size / 2.0F, (size - 8.0F) * 0.42F, hovered ? 0xFFFFFFFF : 0xFFC4C2CE);
    }

    /** Page title, same size as the mod menu header. */
    public static void drawTitle(GuiGraphics g, String text, int x, int y) {
        if (FittedScreen.drawingHosted()) return;
        g.pose().pushMatrix();
        g.pose().translate(x, y - 2);
        g.pose().scale(1.25F, 1.25F);
        Draw.text(g, text, 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    /** Colours for settings pages (cards are translucent so the window shows through). */
    public static final class Theme {
        public static final int OVERLAY = 0x00000000;
        public static final int PANEL = 0x780A0910;
        public static final int CARD = 0x0DFFFFFF;
        public static final int CARD_HOVER = 0x17FFFFFF;
        public static final int TOGGLE_ON = 0xFF6F5FD0;
        public static final int TOGGLE_OFF = 0xFF3A3944;
        public static final int TEXT = 0xFFFFFFFF;
        public static final int DESC = 0xFF9AA0AE;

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

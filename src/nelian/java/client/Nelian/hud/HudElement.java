package client.Nelian.hud;

import net.minecraft.client.gui.GuiGraphics;

/**
 * One movable HUD widget. Position is the top left corner in GUI pixels, stored in
 * {@code Nelianoptions} (same keys as the 1.8.9 client). Sizes are unscaled; the widget is drawn
 * scaled by {@link #scale()} around its top left corner.
 */
public abstract class HudElement {
    public final String name;

    protected HudElement(String name) {
        this.name = name;
    }

    public abstract boolean enabled();

    public abstract int x();

    public abstract int y();

    public abstract void setPosition(int x, int y);

    public float scale() {
        return 1.0F;
    }

    public void setScale(float scale) {
    }

    /** Unscaled size. preview = drawn in the HUD editor (show sample content when empty). */
    public abstract int width(boolean preview);

    public abstract int height(boolean preview);

    /** Draws at (0, 0), unscaled; the caller has translated and scaled. */
    public abstract void draw(GuiGraphics g, boolean preview);

    /** False when there is nothing to show (no effects, no server ...). The editor still draws a preview. */
    public boolean hasContent() {
        return true;
    }
}

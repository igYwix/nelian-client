package client.Nelian.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * A screen laid out for a fixed design size (the 720x420 settings window plus a margin), like the
 * 1.8.9 class. When the GUI is smaller, {@code width}/{@code height} become a larger virtual size,
 * drawing is shrunk by {@link #fit()} and the mouse is converted back, so the fixed layouts of the
 * 1.8.9 settings pages work unchanged. Subclasses override the {@code *Fitted} methods.
 */
public abstract class FittedScreen extends Screen {
    private static final float DESIGN_W = 744.0F;
    private static final float DESIGN_H = 444.0F;
    private float fit = 1.0F;

    protected FittedScreen(Component title) {
        super(title);
    }

    public float fit() {
        return fit;
    }

    @Override
    protected final void init() {
        int realW = this.width, realH = this.height;
        fit = Math.max(0.35F, Math.min(1.0F, Math.min(realW / DESIGN_W, realH / DESIGN_H)));
        this.width = Math.round(realW / fit);
        this.height = Math.round(realH / fit);
        initFitted();
    }

    protected void initFitted() { }

    @Override
    public final void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.pose().pushMatrix();
        g.pose().scale(fit, fit);
        renderFitted(g, Math.round(mouseX / fit), Math.round(mouseY / fit), partial);
        g.pose().popMatrix();
    }

    protected abstract void renderFitted(GuiGraphics g, int mouseX, int mouseY, float partial);

    private MouseButtonEvent toVirtual(MouseButtonEvent e) {
        return fit == 1.0F ? e : new MouseButtonEvent(e.x() / fit, e.y() / fit, e.buttonInfo());
    }

    @Override
    public final boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return mouseClickedFitted(toVirtual(event), doubleClick);
    }

    @Override
    public final boolean mouseReleased(MouseButtonEvent event) {
        return mouseReleasedFitted(toVirtual(event));
    }

    @Override
    public final boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return mouseDraggedFitted(toVirtual(event), dx / fit, dy / fit);
    }

    @Override
    public final boolean mouseScrolled(double mx, double my, double h, double v) {
        return mouseScrolledFitted(mx / fit, my / fit, h, v);
    }

    protected boolean mouseClickedFitted(MouseButtonEvent event, boolean doubleClick) { return false; }
    protected boolean mouseReleasedFitted(MouseButtonEvent event) { return false; }
    protected boolean mouseDraggedFitted(MouseButtonEvent event, double dx, double dy) { return false; }
    protected boolean mouseScrolledFitted(double mx, double my, double h, double v) { return false; }

    /** Scissor in virtual coordinates. */
    protected void scissor(GuiGraphics g, int x, int y, int w, int h) {
        g.enableScissor(x, y, x + w, y + h);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

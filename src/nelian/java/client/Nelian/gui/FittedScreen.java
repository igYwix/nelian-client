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
 *
 * <p>A page can also be shown inside the mod menu ({@link NelianModMenu}, as in 1.8.9): {@link #hostAttach}
 * lays it out with its window at 0,0 and {@link #hostDraw} draws the part below the title bar scaled into the
 * menu's content rect. While that runs {@link GuiStyle} skips the window, title and back button. Leaving the
 * page goes through {@link #leave}, which hands control back to the menu instead of opening the parent.</p>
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

    // ------------------------------------------------------------------ shown inside the mod menu

    /** Left / top edge of the page content below the title bar, in page coordinates. */
    private static final int HOST_LEFT = 20, HOST_TOP = 55;
    private static final int PAGE_W = 720, PAGE_H = 420;
    private static final int HOST_PAD_W = HOST_LEFT * 2, HOST_PAD_H = HOST_TOP + 10;
    /** Smallest content area a flexible page is laid out for (two columns; the colour picker is 280 high). */
    private static final int FLEX_MIN_W = 400, FLEX_MIN_H = 290;
    private static FittedScreen hosted;
    private Runnable hostClose;
    private float hostX, hostY, hostScale = 1.0F;

    /** True while a page is being drawn into the mod menu (window, title and back button are skipped). */
    static boolean drawingHosted() {
        return hosted != null;
    }

    /** How much the page being drawn is shrunk, for previews sized in real pixels. */
    static float drawScale() {
        if (hosted != null) return hosted.hostScale;
        return net.minecraft.client.Minecraft.getInstance().screen instanceof FittedScreen f ? f.fit : 1.0F;
    }

    /** Lays the page out at its design size for {@link #hostDraw}; {@code onClose} runs when it is left. */
    void hostAttach(Runnable onClose) {
        hostClose = onClose;
        fit = 1.0F;
        this.width = PAGE_W;
        this.height = PAGE_H;
        initFitted();
    }

    /** Leaves the page: back to the mod menu when shown inside it, otherwise opens {@code parent}. */
    protected final void leave(Screen parent) {
        if (hostClose != null) hostClose.run();
        else this.minecraft.setScreen(parent);
    }

    /** True for pages that lay themselves out for any size: hosted at full size instead of scaled down. */
    protected boolean isFlexible() { return false; }

    protected final boolean isHosted() { return hostClose != null; }

    /** True while typed keys belong to the page (text field), so no shortcut may take them. */
    boolean isTyping() { return false; }

    /** Draws the page content into the rect x,y,w,h of the menu. */
    void hostDraw(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY, float partial) {
        int minW = isFlexible() ? FLEX_MIN_W : PAGE_W - HOST_PAD_W, minH = isFlexible() ? FLEX_MIN_H : PAGE_H - HOST_PAD_H;
        hostScale = Math.min(1.0F, Math.min(w / (float) minW, h / (float) minH));
        if (isFlexible()) {
            this.width = Math.round(w / hostScale) + HOST_PAD_W;
            this.height = Math.round(h / hostScale) + HOST_PAD_H;
        }
        hostX = x + (w - (this.width - HOST_PAD_W) * hostScale) / 2.0F;
        hostY = y;
        g.pose().pushMatrix();
        g.pose().translate(hostX, hostY);
        g.pose().scale(hostScale, hostScale);
        g.pose().translate(-HOST_LEFT, -HOST_TOP);
        hosted = this;
        try {
            boolean off = mouseX <= -10000;
            renderFitted(g, off ? mouseX : (int) Math.floor(pageX(mouseX)), off ? mouseY : (int) Math.floor(pageY(mouseY)), partial);
        } finally {
            hosted = null;
            g.pose().popMatrix();
        }
    }

    double pageX(double mx) { return (mx - hostX) / hostScale + HOST_LEFT; }
    double pageY(double my) { return (my - hostY) / hostScale + HOST_TOP; }

    MouseButtonEvent toPage(MouseButtonEvent e) {
        return new MouseButtonEvent(pageX(e.x()), pageY(e.y()), e.buttonInfo());
    }

    float hostScale() { return hostScale; }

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

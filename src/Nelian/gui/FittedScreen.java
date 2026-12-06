package client.Nelian.gui;

import java.io.IOException;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/**
 * A screen laid out for a fixed design size (the 720x420 settings window plus a margin).
 * When the scaled screen is smaller than that, the screen is given a larger virtual size and
 * drawn shrunk by {@link #fit()} (EntityRenderer applies the scale and converts the mouse), so
 * the fixed-size layouts fit without being rewritten. Mouse events already use the virtual size
 * because GuiScreen maps them through {@code width}/{@code height}.
 *
 * <p>A page can also be shown inside the mod menu ({@link GuiNelianOverlay}): {@link #hostAttach}
 * lays it out with its window at 0,0 and {@link #hostDraw} draws the part below the title bar
 * (x from {@link #HOST_LEFT}, y from {@link #HOST_TOP}) scaled into the menu's content rect. While
 * that runs the window, title, back button and world backdrop are skipped (GuiStyle, BlurManager)
 * and {@link GuiStyle#scissor} maps the page's clip boxes into the rect. Leaving the page goes
 * through {@link #goBack}, which hands control back to the menu instead of opening the parent.</p>
 */
public abstract class FittedScreen extends GuiScreen {
    private static final float DESIGN_W = 744.0F;
    private static final float DESIGN_H = 444.0F;
    private float fit = 1.0F;

    public float fit() {
        return fit;
    }

    @Override
    public void setWorldAndResolution(Minecraft mc, int width, int height) {
        if (hostClose != null) {
            fit = 1.0F;
            super.setWorldAndResolution(mc, NelianInterface.screenwidth, NelianInterface.screenheight);
            return;
        }
        fit = Math.max(0.35F, Math.min(1.0F, Math.min(width / DESIGN_W, height / DESIGN_H)));
        super.setWorldAndResolution(mc, Math.round(width / fit), Math.round(height / fit));
    }

    /** Leaves the page: back to the mod menu when shown inside it, otherwise opens {@code parent}. */
    protected void goBack(GuiScreen parent) {
        if (hostClose != null) {
            hostClose.run();
            return;
        }
        Minecraft.getMinecraft().displayGuiScreen(parent);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (hostClose != null) {
            if (keyCode == Keyboard.KEY_ESCAPE) goBack(null);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    // ------------------------------------------------------------------ shown inside the mod menu

    /** Left / top edge of the page content below the title bar, in page coordinates. */
    static final int HOST_LEFT = 20, HOST_TOP = 55;
    private static final int HOST_W = NelianInterface.screenwidth - HOST_LEFT * 2;
    private static final int HOST_H = NelianInterface.screenheight - HOST_TOP - 10;

    /** Page being drawn inside the mod menu right now (null otherwise). */
    private static FittedScreen hosted;
    private static float hostX, hostY, hostScale = 1.0F;
    private static int clipX, clipY, clipW, clipH;

    private Runnable hostClose;
    private float lastScale = 1.0F;
    private int lastX, lastY;

    /** True while a page is being drawn into the mod menu (window chrome and backdrop are skipped). */
    public static boolean drawingHosted() {
        return hosted != null;
    }

    /** How much the screen being drawn is shrunk (hosted in the mod menu or fitted), for previews sized in real pixels. */
    public static float drawScale() {
        if (hosted != null) return hostScale;
        return GuiStyle.fit(Minecraft.getMinecraft().currentScreen);
    }

    boolean isHosted() {
        return hostClose != null;
    }

    /** Lays the page out at its design size for {@link #hostDraw}; {@code onClose} runs when it is left. */
    void hostAttach(Minecraft mc, Runnable onClose) {
        hostClose = onClose;
        setWorldAndResolution(mc, NelianInterface.screenwidth, NelianInterface.screenheight);
    }

    private static float scaleFor(int w, int h) {
        return Math.min(1.0F, Math.min(w / (float) HOST_W, h / (float) HOST_H));
    }

    /** Draws the page content into the rect x,y,w,h of the current screen. */
    void hostDraw(int x, int y, int w, int h, int mouseX, int mouseY, float partialTicks) {
        float s = scaleFor(w, h);
        float ox = x + (w - HOST_W * s) / 2.0F;
        lastScale = s;
        lastX = Math.round(ox);
        lastY = y;
        hostX = ox;
        hostY = y;
        hostScale = s;
        clipX = x;
        clipY = y;
        clipW = w;
        clipH = h;
        int pmx = toPageX(mouseX), pmy = toPageY(mouseY);

        GlStateManager.pushMatrix();
        GlStateManager.translate(ox, y, 0.0F);
        GlStateManager.scale(s, s, 1.0F);
        GlStateManager.translate(-HOST_LEFT, -HOST_TOP, 0.0F);
        hosted = this;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GuiStyle.scissor(this, 0, 0, 0, 0); // just the content rect
        try {
            drawScreen(pmx, pmy, partialTicks);
        } finally {
            hosted = null;
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GlStateManager.popMatrix();
            GlStateManager.enableBlend();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private int toPageX(int mx) {
        if (mx <= -10000) return mx;
        return (int) Math.floor((mx - lastX) / lastScale) + HOST_LEFT;
    }

    private int toPageY(int my) {
        if (my <= -10000) return my;
        return (int) Math.floor((my - lastY) / lastScale) + HOST_TOP;
    }

    void hostClick(int mx, int my, int button) throws IOException {
        mouseClicked(toPageX(mx), toPageY(my), button);
    }

    void hostDrag(int mx, int my, int button, long time) {
        mouseClickMove(toPageX(mx), toPageY(my), button, time);
    }

    void hostRelease(int mx, int my, int state) {
        mouseReleased(toPageX(mx), toPageY(my), state);
    }

    void hostKey(char c, int key) throws IOException {
        keyTyped(c, key);
    }

    /** Mouse wheel event: the pages read the wheel in handleMouseInput. */
    void hostWheel() throws IOException {
        handleMouseInput();
    }

    /**
     * Maps a scissor box of the hosted page (real pixels from page coordinates, y from the bottom)
     * into the mod menu's content rect. A zero box selects the whole rect.
     */
    static boolean hostScissor(int x, int y, int w, int h) {
        if (hosted == null) return false;
        Minecraft mc = Minecraft.getMinecraft();
        int sf = new ScaledResolution(mc).getScaleFactor();
        int dh = mc.displayHeight;
        float x0 = clipX, y0 = clipY, x1 = clipX + clipW, y1 = clipY + clipH;
        if (w > 0 || h > 0) {
            float gx = x / (float) sf, gw = w / (float) sf, gh = h / (float) sf;
            float gy = (dh - y) / (float) sf - gh;
            float sx = hostX + (gx - HOST_LEFT) * hostScale;
            float sy = hostY + (gy - HOST_TOP) * hostScale;
            x0 = Math.max(x0, sx);
            y0 = Math.max(y0, sy);
            x1 = Math.min(x1, sx + gw * hostScale);
            y1 = Math.min(y1, sy + gh * hostScale);
        }
        int px = Math.round(x0 * sf), pw = Math.max(0, Math.round((x1 - x0) * sf));
        int ph = Math.max(0, Math.round((y1 - y0) * sf));
        GL11.glScissor(px, dh - Math.round(y0 * sf) - ph, pw, ph);
        return true;
    }
}

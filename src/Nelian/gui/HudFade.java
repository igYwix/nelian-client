package client.Nelian.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;

/**
 * Fades HUD widgets out while the tab list covers them and back in when it closes.
 *
 * The tab list is drawn after the widgets, so the overlap test uses the box the tab list
 * reported on its last draw. A widget in the middle of a fade is drawn into an offscreen
 * buffer (premultiplied alpha, see {@link GlStateManager#hudPremultipliedAlpha}) and then
 * composited with the fade alpha; that way glass, text and item icons all fade together.
 *
 * Usage around a widget's draw call:
 * <pre>if (HudFade.begin(HudFade.MEDIA)) { renderMedia(); HudFade.end(); }</pre>
 */
public final class HudFade {
    /** Indexes into {@link HudLayout#ELEMENTS}. */
    public static final int FPS = 0, CPS = 1, KEYSTROKES = 2, POTIONS = 3, ARMOR = 4, RESOURCES = 5,
            MEDIA = 6, SERVER = 7, PACK = 8, SCOREBOARD = 9, FRAMES = 11; // 10 = custom hotbar

    private static final float HIDE_MS = 140.0F;
    private static final float SHOW_MS = 200.0F;

    private static final float[] progress = new float[16];   // 1 = visible, 0 = hidden
    private static final long[] lastUpdate = new long[16];

    private static boolean tabOpen;
    private static boolean tabKnown;
    private static int tabX0, tabY0, tabX1, tabY1;

    private static Framebuffer fbo;
    private static boolean capturing;
    private static float capturingAlpha;

    static {
        java.util.Arrays.fill(progress, 1.0F);
    }

    private HudFade() { }

    /** Called by GuiIngame before the widgets with the same condition that shows the tab list. */
    public static void setTabOpen(boolean open) {
        tabOpen = open;
    }

    /** Called by the tab list renderers with the box they just drew (scaled GUI coordinates). */
    public static void tabBounds(float x0, float y0, float x1, float y1) {
        tabX0 = (int) Math.floor(x0);
        tabY0 = (int) Math.floor(y0);
        tabX1 = (int) Math.ceil(x1);
        tabY1 = (int) Math.ceil(y1);
        tabKnown = true;
    }

    /**
     * Updates the fade of element {@code id} and prepares to draw it.
     * Returns false when it is fully hidden (skip drawing; do not call {@link #end()}).
     */
    public static boolean begin(int id) {
        float a = update(id);
        if (a <= 0.001F) return false;
        if (a >= 0.999F || !OpenGlHelper.isFramebufferEnabled()) {
            capturingAlpha = -1.0F;
            return true;
        }
        Minecraft mc = Minecraft.getMinecraft();
        // Glass widgets blur the main framebuffer; capture it before our buffer is bound.
        HudGlass.ensureBackdrop();
        if (fbo == null) {
            fbo = new Framebuffer(mc.displayWidth, mc.displayHeight, true);
        } else if (fbo.framebufferWidth != mc.displayWidth || fbo.framebufferHeight != mc.displayHeight) {
            fbo.createBindFramebuffer(mc.displayWidth, mc.displayHeight);
        }
        fbo.setFramebufferColor(0.0F, 0.0F, 0.0F, 0.0F);
        fbo.framebufferClear();
        fbo.bindFramebuffer(true);
        GlStateManager.hudPremultipliedAlpha = true;
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
        capturing = true;
        capturingAlpha = a;
        return true;
    }

    public static void end() {
        if (!capturing || capturingAlpha < 0.0F) {
            capturingAlpha = -1.0F;
            return;
        }
        capturing = false;
        GlStateManager.hudPremultipliedAlpha = false;
        Minecraft mc = Minecraft.getMinecraft();
        mc.getFramebuffer().bindFramebuffer(true);
        composite(fbo, capturingAlpha);
        capturingAlpha = -1.0F;
    }

    // ------------------------------------------------------------------ generic layer

    private static Framebuffer layer;
    private static boolean layerOn;
    private static float layerAlpha;

    /**
     * Starts drawing into an offscreen layer that {@link #endLayer()} composites with {@code alpha}
     * (used by the mod menu to fade a hosted settings page as one picture). Returns false when no
     * layer is used (fully opaque, no framebuffers, or a layer is already open).
     */
    public static boolean beginLayer(float alpha) {
        if (alpha >= 0.999F || layerOn || capturing || !OpenGlHelper.isFramebufferEnabled()) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (layer == null) {
            layer = new Framebuffer(mc.displayWidth, mc.displayHeight, true);
        } else if (layer.framebufferWidth != mc.displayWidth || layer.framebufferHeight != mc.displayHeight) {
            layer.createBindFramebuffer(mc.displayWidth, mc.displayHeight);
        }
        layer.setFramebufferColor(0.0F, 0.0F, 0.0F, 0.0F);
        layer.framebufferClear();
        layer.bindFramebuffer(true);
        GlStateManager.hudPremultipliedAlpha = true;
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
        layerOn = true;
        layerAlpha = Math.max(0.0F, alpha);
        return true;
    }

    public static void endLayer() {
        if (!layerOn) return;
        layerOn = false;
        GlStateManager.hudPremultipliedAlpha = false;
        Minecraft mc = Minecraft.getMinecraft();
        mc.getFramebuffer().bindFramebuffer(true);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.translate(0.0F, 0.0F, -2000.0F);
        composite(layer, layerAlpha);
        GlStateManager.popMatrix();
    }

    private static float update(int id) {
        Minecraft mc = Minecraft.getMinecraft();
        long now = Minecraft.getSystemTime();
        long last = lastUpdate[id];
        lastUpdate[id] = now;
        boolean hide = tabOpen && tabKnown && !(mc.currentScreen instanceof NelianHudEditor) && overlapsTab(id);
        if (last == 0L || now - last > 500L) {
            // Not drawn recently (widget was off, or first frame): jump to the target.
            progress[id] = hide ? 0.0F : 1.0F;
        } else {
            float dt = now - last;
            float p = progress[id];
            p = hide ? Math.max(0.0F, p - dt / HIDE_MS) : Math.min(1.0F, p + dt / SHOW_MS);
            progress[id] = p;
        }
        float p = progress[id];
        // ease-out cubic in the direction of travel
        return hide ? p * p * p : 1.0F - (1.0F - p) * (1.0F - p) * (1.0F - p);
    }

    private static boolean overlapsTab(int id) {
        if (id < 0 || id >= HudLayout.ELEMENTS.size()) return false;
        HudLayout.Element e = HudLayout.ELEMENTS.get(id);
        int x0 = e.getX(), y0 = e.getY();
        int x1 = x0 + e.width(), y1 = y0 + e.height();
        return x0 < tabX1 && x1 > tabX0 && y0 < tabY1 && y1 > tabY0;
    }

    private static void composite(Framebuffer fbo, float alpha) {
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution sr = new ScaledResolution(mc);
        double w = sr.getScaledWidth_double(), h = sr.getScaledHeight_double();
        float u = fbo.framebufferWidth / (float) fbo.framebufferTextureWidth;
        float v = fbo.framebufferHeight / (float) fbo.framebufferTextureHeight;

        boolean depth = GlStateManager.isDepthEnabled(); // cached: glIsEnabled is a driver sync
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableAlpha();
        GlStateManager.disableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771);
        GlStateManager.color(alpha, alpha, alpha, alpha);
        fbo.bindFramebufferTexture();

        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(7, DefaultVertexFormats.POSITION_TEX);
        wr.pos(0.0D, h, 0.0D).tex(0.0D, 0.0D).endVertex();
        wr.pos(w, h, 0.0D).tex(u, 0.0D).endVertex();
        wr.pos(w, 0.0D, 0.0D).tex(u, v).endVertex();
        wr.pos(0.0D, 0.0D, 0.0D).tex(0.0D, v).endVertex();
        t.draw();

        fbo.unbindFramebufferTexture();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.enableAlpha();
        GlStateManager.depthMask(true);
        if (depth) GlStateManager.enableDepth();
    }
}

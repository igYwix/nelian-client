package client.Nelian.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.util.glu.Project;

/**
 * Real Minecraft picture behind the crosshair preview.
 * <ul>
 *   <li>World: the centre of the game frame, copied right after the world is drawn and before the
 *   HUD (so the game's own crosshair and HUD are not in it), at the same pixel size as the preview.
 *   The crosshair is drawn on top of exactly what it would sit on in game.</li>
 *   <li>Panorama: the title screen panorama, sharp and slowly turning (also used when no world is loaded).</li>
 * </ul>
 */
public final class CrosshairPreviewView {
    private static final ResourceLocation[] FACES = new ResourceLocation[6];
    static {
        for (int i = 0; i < 6; i++) {
            FACES[i] = new ResourceLocation("textures/gui/title/background/panorama_" + i + ".png");
        }
    }

    private static final int GL_FRAMEBUFFER_BINDING = 0x8CA6;
    private static final java.nio.IntBuffer VIEWPORT = org.lwjgl.BufferUtils.createIntBuffer(16);

    /** Preview box size in GUI units, set by the settings screen every frame. */
    private static int boxW = 300, boxH = 170;
    private static float boxScale = 1.0F;
    /** Last time a settings page asked for the preview (the world is only copied while one is shown). */
    private static long requestedAt;

    private static int worldTex = -1, worldTexW, worldTexH;
    private static boolean worldFresh, worldThisFrame;
    private static boolean worldFailed;

    private static Framebuffer pano;
    private static boolean panoFailed;
    private static float panoYaw;

    private CrosshairPreviewView() { }

    /** Called every frame by a page that shows the preview (crosshair, scoreboard), from its drawScreen. */
    public static void setBox(int w, int h) {
        boxW = w;
        boxH = h;
        boxScale = FittedScreen.drawScale();
        requestedAt = Minecraft.getSystemTime();
    }

    /** Preview size in real pixels (GUI scale and the FittedScreen shrink applied). */
    private static int[] pixelSize(Minecraft mc) {
        float fit = boxScale;
        int sf = new ScaledResolution(mc).getScaleFactor();
        int w = Math.max(16, Math.min(mc.displayWidth, Math.round(boxW * fit * sf)));
        int h = Math.max(16, Math.min(mc.displayHeight, Math.round(boxH * fit * sf)));
        return new int[] { w, h };
    }

    // ------------------------------------------------------------------ world

    /** Called by EntityRenderer after the world (and motion blur) is drawn, before the HUD. */
    public static void captureWorld() {
        Minecraft mc = Minecraft.getMinecraft();
        if (worldFailed || mc.currentScreen == null || mc.theWorld == null) return;
        if (Minecraft.getSystemTime() - requestedAt > 250L) return;
        try {
            int[] size = pixelSize(mc);
            int w = size[0], h = size[1];
            if (worldTex < 0 || worldTexW != w || worldTexH != h) {
                if (worldTex < 0) worldTex = TextureUtil.glGenTextures();
                GlStateManager.bindTexture(worldTex);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB8, w, h, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE,
                        (java.nio.ByteBuffer) null);
                worldTexW = w;
                worldTexH = h;
            }
            GlStateManager.bindTexture(worldTex);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0,
                    (mc.displayWidth - w) / 2, (mc.displayHeight - h) / 2, w, h);
            worldFresh = true;
        } catch (Throwable t) {
            worldFailed = true;
            t.printStackTrace();
        }
    }

    /** True when this frame has a fresh world picture. */
    public static boolean hasWorld() {
        Minecraft mc = Minecraft.getMinecraft();
        return !worldFailed && mc.theWorld != null && worldTex >= 0 && worldThisFrame;
    }

    /** Draws the world picture into the preview box (GUI coordinates). */
    public static void drawWorld(int x, int y, int w, int h) {
        GlStateManager.bindTexture(worldTex);
        quad(x, y, w, h, 0.0F, 1.0F, 1.0F, 0.0F);
    }

    // ------------------------------------------------------------------ panorama

    /**
     * Renders the panorama into its own framebuffer. Must be called before anything else is drawn
     * on the screen this frame (no scissor active), with the yaw speed in degrees per second.
     */
    public static void preparePanorama(float dt, float speed) {
        worldThisFrame = worldFresh;
        worldFresh = false;
        panoYaw += dt * speed;
        Minecraft mc = Minecraft.getMinecraft();
        if (panoFailed || !OpenGlHelper.isFramebufferEnabled()) return;
        int[] size = pixelSize(mc);
        int prevFbo = GL11.glGetInteger(GL_FRAMEBUFFER_BINDING);
        VIEWPORT.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT);
        boolean pushed = false;
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
        try {
            if (pano == null || pano.framebufferWidth != size[0] || pano.framebufferHeight != size[1]) {
                if (pano != null) pano.deleteFramebuffer();
                pano = new Framebuffer(size[0], size[1], false);
                pano.setFramebufferFilter(GL11.GL_LINEAR);
            }
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.pushMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.pushMatrix();
            pushed = true;

            pano.bindFramebuffer(true);
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            drawCube(mc, size[0] / (float) size[1]);
        } catch (Throwable t) {
            panoFailed = true;
            t.printStackTrace();
        } finally {
            if (pushed) {
                GlStateManager.matrixMode(GL11.GL_PROJECTION);
                GlStateManager.popMatrix();
                GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                GlStateManager.popMatrix();
            }
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, prevFbo);
            GL11.glViewport(VIEWPORT.get(0), VIEWPORT.get(1), VIEWPORT.get(2), VIEWPORT.get(3));
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.enableCull();
            GlStateManager.enableAlpha();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
        }
    }

    /** Draws the panorama into the preview box (GUI coordinates). */
    public static void drawPanorama(int x, int y, int w, int h) {
        if (!panoFailed && pano != null && OpenGlHelper.isFramebufferEnabled()) {
            pano.bindFramebufferTexture();
            float u = pano.framebufferWidth / (float) pano.framebufferTextureWidth;
            float v = pano.framebufferHeight / (float) pano.framebufferTextureHeight;
            quad(x, y, w, h, 0.0F, v, u, 0.0F);
            return;
        }
        // no framebuffers: one flat face, cropped to the box
        Minecraft.getMinecraft().getTextureManager().bindTexture(FACES[0]);
        float crop = Math.min(1.0F, (float) h / (float) w);
        quad(x, y, w, h, 0.0F, 0.5F - crop / 2.0F, 1.0F, 0.5F + crop / 2.0F);
    }

    private static void drawCube(Minecraft mc, float aspect) {
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.loadIdentity();
        Project.gluPerspective(70.0F, aspect, 0.05F, 10.0F);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.loadIdentity();
        GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(8.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(-panoYaw, 0.0F, 1.0F, 0.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        for (int k = 0; k < 6; k++) {
            GlStateManager.pushMatrix();
            if (k == 1) GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
            else if (k == 2) GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            else if (k == 3) GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
            else if (k == 4) GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
            else if (k == 5) GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
            mc.getTextureManager().bindTexture(FACES[k]);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            wr.pos(-1.0D, -1.0D, 1.0D).tex(0.0D, 0.0D).endVertex();
            wr.pos(1.0D, -1.0D, 1.0D).tex(1.0D, 0.0D).endVertex();
            wr.pos(1.0D, 1.0D, 1.0D).tex(1.0D, 1.0D).endVertex();
            wr.pos(-1.0D, 1.0D, 1.0D).tex(0.0D, 1.0D).endVertex();
            t.draw();
            GlStateManager.popMatrix();
        }
    }

    private static void quad(float x, float y, float w, float h, float u0, float v0, float u1, float v1) {
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        wr.pos(x, y + h, 0).tex(u0, v1).endVertex();
        wr.pos(x + w, y + h, 0).tex(u1, v1).endVertex();
        wr.pos(x + w, y, 0).tex(u1, v0).endVertex();
        wr.pos(x, y, 0).tex(u0, v0).endVertex();
        t.draw();
        GlStateManager.enableBlend();
    }
}

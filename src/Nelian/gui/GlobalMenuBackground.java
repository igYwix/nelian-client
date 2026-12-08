package client.Nelian.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.util.glu.Project;

import java.nio.ByteBuffer;
import java.util.Random;

/**
 * Menu background: the Minecraft title panorama, slowly turning, heavily blurred and dimmed.
 *
 * Per frame:
 *  1. The six panorama faces are drawn into a small framebuffer (1/{@link #DOWNSCALE} of the window).
 *  2. Two blur rounds ping-pong between two small framebuffers. Each round averages
 *     {@link #TAPS} shifted copies spread over a disc (fixed-function, no shaders needed).
 *  3. The result is stretched over the screen with linear filtering, then a dark wash,
 *     and vignette go on top so white text stays readable. (No grain: per-pixel noise read as
 *     a "QR code" pattern up close.)
 *
 * Without framebuffer support the panorama is drawn directly (sharp) under a stronger wash.
 * Panorama images: assets/minecraft/textures/gui/title/background/panorama_0..5.png (December: winter/panorama_0..5.png).
 * In December snow falls over the whole background ({@link Snowfall}).
 */
public class GlobalMenuBackground {

    private static final GlobalMenuBackground INSTANCE = new GlobalMenuBackground();

    public static GlobalMenuBackground get() {
        return INSTANCE;
    }

    private static ResourceLocation[] faces;

    /** The six faces; in December the winter set ({@code background/winter/}) when the jar has it. */
    private static ResourceLocation[] faces() {
        if (faces == null) {
            boolean winter = client.Nelian.Seasonal.winter()
                    && client.Nelian.Seasonal.exists(new ResourceLocation("textures/gui/title/background/winter/panorama_0.png"));
            ResourceLocation[] f = new ResourceLocation[6];
            for (int i = 0; i < 6; i++) {
                f[i] = new ResourceLocation("textures/gui/title/background/" + (winter ? "winter/" : "") + "panorama_" + i + ".png");
            }
            faces = f;
        }
        return faces;
    }

    private static final int DOWNSCALE = 3;
    private static final int TAPS = 12;
    private static final float BLUR_RADIUS_1 = 2.0F;   // in small-framebuffer pixels
    private static final float BLUR_RADIUS_2 = 1.0F;
    private static final float FOV = 72.0F;
    private static final float YAW_SPEED = 1.6F;        // degrees per second
    private static final int WASH = 0x0A0C11;
    private static final float WASH_TOP = 0.55F;
    private static final float WASH_BOTTOM = 0.72F;

    private long animationTick;
    private long lastNano;
    private float time;
    private float intro;

    private Framebuffer fbA, fbB;
    private boolean fboFailed;

    private int vignetteTexture;
    private int snowTexture;
    private boolean texturesInitialized;

    private GlobalMenuBackground() { }

    public void render(GuiScreen screen, int width, int height) {
        renderInternal(width, height);
    }

    /** Pointer arguments are kept for the splash renderer; the background does not follow the mouse. */
    public void renderForSplash(int width, int height, float pointerX, float pointerY) {
        renderInternal(width, height);
    }

    public void RenderCustom(int width, int height) {
        renderInternal(width, height);
    }

    public long getAnimationTick() {
        return animationTick;
    }

    private void renderInternal(int width, int height) {
        if (width <= 0 || height <= 0) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (!texturesInitialized) {
            initTextures();
            texturesInitialized = true;
        }
        tick();

        GlStateManager.disableAlpha();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();

        // base colour (also what shows while fading in)
        GlStateManager.disableTexture2D();
        GlStateManager.disableBlend();
        solid(width, height, WASH, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();

        Framebuffer blurred = renderBlurredPanorama(mc);

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        float ease = intro * intro * (3.0F - 2.0F * intro);
        float washTop = WASH_TOP, washBottom = WASH_BOTTOM;
        if (blurred != null) {
            blurred.bindFramebufferTexture();
            float u = blurred.framebufferWidth / (float) blurred.framebufferTextureWidth;
            float v = blurred.framebufferHeight / (float) blurred.framebufferTextureHeight;
            texQuad(0, 0, width, height, 0, v, u, 0, 1.0F, 1.0F, 1.0F, ease);
        } else {
            drawPanoramaDirect(mc, width, height, ease);
            washTop = 0.75F;
            washBottom = 0.85F;
        }

        // dark wash keeps text readable on bright panoramas
        GlStateManager.disableTexture2D();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        solid(width, height, WASH, washTop, washBottom);
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableTexture2D();

        GlStateManager.bindTexture(vignetteTexture);
        texQuad(0, 0, width, height, 0, 0, 1, 1, 0.0F, 0.0F, 0.0F, 1.0F);

        if (client.Nelian.Seasonal.winter() && !client.Nelian.Nelianoptions.uiReduceMotion) drawSnow(mc, width, height, ease);

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
    }

    private void tick() {
        long now = System.nanoTime();
        float rawDt = lastNano == 0L ? 0.016F : (now - lastNano) / 1.0E9F;
        lastNano = now;
        if (rawDt > 0.5F) intro = 0.0F;
        float dt = Math.max(0.0F, Math.min(rawDt, 0.05F));
        animationTick++;
        time += dt;
        intro = Math.min(1.0F, intro + dt * 1.8F);
    }

    // ------------------------------------------------------------------ panorama + blur

    /** Returns the framebuffer holding the blurred panorama, or null when FBOs are unavailable. */
    private Framebuffer renderBlurredPanorama(Minecraft mc) {
        if (fboFailed || !OpenGlHelper.isFramebufferEnabled() || mc.getFramebuffer() == null) return null;
        // With an OptiFine shader pack the blurred copy comes out as one flat grey: draw sharp.
        if (shadersOn()) return null;
        int w = Math.max(16, mc.displayWidth / DOWNSCALE);
        int h = Math.max(16, mc.displayHeight / DOWNSCALE);
        // The splash draws into its own framebuffer: remember whatever is bound (and its
        // viewport) and put exactly that back, instead of assuming Minecraft's main one.
        int prevFbo = GL11.glGetInteger(GL_FRAMEBUFFER_BINDING);
        VIEWPORT.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT);
        try {
            if (fbA == null || fbA.framebufferWidth != w || fbA.framebufferHeight != h) {
                if (fbA != null) { fbA.deleteFramebuffer(); fbB.deleteFramebuffer(); }
                fbA = new Framebuffer(w, h, false);
                fbB = new Framebuffer(w, h, false);
                fbA.setFramebufferFilter(GL11.GL_LINEAR);
                fbB.setFramebufferFilter(GL11.GL_LINEAR);
            }

            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.pushMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.pushMatrix();

            fbA.bindFramebuffer(true);
            GlStateManager.disableBlend();
            drawCube(mc, w / (float) h);

            // ndc-space passes: identity matrices, quad covers -1..1
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.loadIdentity();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.loadIdentity();
            blurPass(fbA, fbB, BLUR_RADIUS_1, 0.0F);
            blurPass(fbB, fbA, BLUR_RADIUS_2, 0.7F);

            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
            restoreTarget(prevFbo);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            return fbA;
        } catch (Throwable t) {
            t.printStackTrace();
            fboFailed = true;
            restoreTarget(prevFbo);
            return null;
        }
    }

    static boolean shadersOn() {
        try {
            return net.minecraft.src.Config.isShaders();
        } catch (Throwable t) {
            return false;
        }
    }

    private static final int GL_FRAMEBUFFER_BINDING = 0x8CA6;
    private static final java.nio.IntBuffer VIEWPORT = org.lwjgl.BufferUtils.createIntBuffer(16);

    private static void restoreTarget(int fbo) {
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, fbo);
        GL11.glViewport(VIEWPORT.get(0), VIEWPORT.get(1), VIEWPORT.get(2), VIEWPORT.get(3));
    }

    /** Draws the panorama cube with its own perspective into whatever target is bound. */
    private void drawCube(Minecraft mc, float aspect) {
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.loadIdentity();
        Project.gluPerspective(FOV, aspect, 0.05F, 10.0F);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.loadIdentity();
        // Vanilla also rotates 90 deg about Z here, but only because its renderSkybox samples the
        // result transposed. We sample straight, so the net transform is just this flip.
        GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(12.0F + (float) Math.sin(time * 0.05F) * 4.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(-time * YAW_SPEED, 0.0F, 1.0F, 0.0F);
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
            mc.getTextureManager().bindTexture(faces()[k]);
            // Faces are far larger than the small blur buffer: sample a mip level instead of
            // skipping texels, otherwise the downscale aliases into blocky "QR code" squares.
            boolean mips = !shadersOn() && ensureMipmaps(k);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, mips ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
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

    /** GL texture id each face's mip chain was built for (a resource reload makes new textures). */
    private final int[] mippedTexture = {-1, -1, -1, -1, -1, -1};

    /** Builds the mip chain for the bound face once per texture; false if mipmaps are unavailable. */
    private boolean ensureMipmaps(int face) {
        int tex = GlStateManager.getBoundTexture();
        if (this.mippedTexture[face] == tex) return true;
        try {
            org.lwjgl.opengl.ContextCapabilities caps = org.lwjgl.opengl.GLContext.getCapabilities();
            // Minecraft uploads plain textures with GL_TEXTURE_MAX_LEVEL 0; open the range first
            // or glGenerateMipmap has nothing to build.
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 1000);
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MIN_LOD, -1000.0F);
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LOD, 1000.0F);
            if (caps.OpenGL30) {
                org.lwjgl.opengl.GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            } else if (caps.GL_EXT_framebuffer_object) {
                org.lwjgl.opengl.EXTFramebufferObject.glGenerateMipmapEXT(GL11.GL_TEXTURE_2D);
            } else {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
                return false;
            }
            this.mippedTexture[face] = tex;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Averages TAPS copies of src, offset over a disc of the given radius, into dst.
     * Tap i is blended with alpha 1/(i+1), which leaves an equal-weight mean.
     */
    private static void blurPass(Framebuffer src, Framebuffer dst, float radius, float rotation) {
        dst.bindFramebuffer(true);
        src.bindFramebufferTexture();
        float u = src.framebufferWidth / (float) src.framebufferTextureWidth;
        float v = src.framebufferHeight / (float) src.framebufferTextureHeight;
        float px = 1.0F / src.framebufferTextureWidth;
        float py = 1.0F / src.framebufferTextureHeight;

        // first tap replaces (alpha 1), the rest blend colour only so the target stays opaque
        GlStateManager.disableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        for (int i = 0; i < TAPS; i++) {
            if (i == 1) GlStateManager.enableBlend();
            float ang = rotation + i * 2.3999632F;
            float r = radius * (float) Math.sqrt((i + 0.5F) / TAPS);
            float ox = (float) Math.cos(ang) * r * px;
            float oy = (float) Math.sin(ang) * r * py;
            float a = 1.0F / (i + 1);
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            wr.pos(-1, -1, 0).tex(ox, oy).color(1.0F, 1.0F, 1.0F, a).endVertex();
            wr.pos(1, -1, 0).tex(u + ox, oy).color(1.0F, 1.0F, 1.0F, a).endVertex();
            wr.pos(1, 1, 0).tex(u + ox, v + oy).color(1.0F, 1.0F, 1.0F, a).endVertex();
            wr.pos(-1, 1, 0).tex(ox, v + oy).color(1.0F, 1.0F, 1.0F, a).endVertex();
            t.draw();
        }
        src.unbindFramebufferTexture();
    }

    /** Fallback without framebuffers: the cube straight onto the screen. */
    private void drawPanoramaDirect(Minecraft mc, int width, int height, float alpha) {
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.disableBlend();
        drawCube(mc, width / (float) height);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
        GlStateManager.enableBlend();
        if (alpha < 1.0F) {
            GlStateManager.disableTexture2D();
            solid(width, height, WASH, 1.0F - alpha, 1.0F - alpha);
            GlStateManager.enableTexture2D();
        }
    }

    // ---------------------------------------------------------------------- snow (December)

    /** {@link Snowfall} in window pixels, drawn as soft dots in one batch over the wash and vignette. */
    private void drawSnow(Minecraft mc, int width, int height, float fade) {
        Snowfall snow = Snowfall.MENU;
        int n = snow.update(mc.displayWidth, mc.displayHeight);
        if (n == 0 || fade <= 0.0F) return;
        float sx = width / (float) mc.displayWidth, sy = height / (float) mc.displayHeight;
        GlStateManager.bindTexture(snowTexture);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        for (int i = 0; i < n; i++) {
            float r = snow.size[i] * 0.5F;
            float x0 = (snow.x[i] - r) * sx, x1 = (snow.x[i] + r) * sx;
            float y0 = (snow.y[i] - r) * sy, y1 = (snow.y[i] + r) * sy;
            float a = snow.alpha[i] * fade;
            wr.pos(x0, y1, 0).tex(0, 1).color(1.0F, 1.0F, 1.0F, a).endVertex();
            wr.pos(x1, y1, 0).tex(1, 1).color(1.0F, 1.0F, 1.0F, a).endVertex();
            wr.pos(x1, y0, 0).tex(1, 0).color(1.0F, 1.0F, 1.0F, a).endVertex();
            wr.pos(x0, y0, 0).tex(0, 0).color(1.0F, 1.0F, 1.0F, a).endVertex();
        }
        t.draw();
    }

    // ---------------------------------------------------------------------- helpers

    private static void solid(int width, int height, int rgb, float topAlpha, float bottomAlpha) {
        float r = ((rgb >> 16) & 0xFF) / 255.0F, g = ((rgb >> 8) & 0xFF) / 255.0F, b = (rgb & 0xFF) / 255.0F;
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(0, height, 0).color(r, g, b, bottomAlpha).endVertex();
        wr.pos(width, height, 0).color(r, g, b, bottomAlpha).endVertex();
        wr.pos(width, 0, 0).color(r, g, b, topAlpha).endVertex();
        wr.pos(0, 0, 0).color(r, g, b, topAlpha).endVertex();
        t.draw();
    }

    private static void texQuad(float x0, float y0, float x1, float y1,
                                float u0, float v0, float u1, float v1,
                                float r, float g, float b, float a) {
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        wr.pos(x0, y1, 0).tex(u0, v1).color(r, g, b, a).endVertex();
        wr.pos(x1, y1, 0).tex(u1, v1).color(r, g, b, a).endVertex();
        wr.pos(x1, y0, 0).tex(u1, v0).color(r, g, b, a).endVertex();
        wr.pos(x0, y0, 0).tex(u0, v0).color(r, g, b, a).endVertex();
        t.draw();
    }

    // ---------------------------------------------------------------------- textures

    private void initTextures() {
        vignetteTexture = upload(128, false, new Pixel() {
            public int argb(float nx, float ny) {
                float d = (float) Math.sqrt(nx * nx * 0.85F + ny * ny) / 1.36F;
                float t = Math.max(0.0F, Math.min(1.0F, (d - 0.40F) / 0.60F));
                return clampByte(t * t * (3.0F - 2.0F * t) * 0.55F) << 24;
            }
        });
        snowTexture = upload(32, false, new Pixel() {
            public int argb(float nx, float ny) {
                return snowDot(nx, ny);
            }
        });
    }

    /** Round flake: solid core, soft edge (white, coverage in alpha). */
    static int snowDot(float nx, float ny) {
        float d = (float) Math.sqrt(nx * nx + ny * ny);
        float t = Math.max(0.0F, Math.min(1.0F, (1.0F - d) / 0.55F));
        return clampByte(t * t * (3.0F - 2.0F * t)) << 24 | 0xFFFFFF;
    }

    private interface Pixel {
        int argb(float nx, float ny);
    }

    private static int clampByte(float v) {
        return Math.round(Math.max(0.0F, Math.min(1.0F, v)) * 255.0F);
    }

    private static int upload(int size, boolean tiled, Pixel func) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(size * size * 4);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float nx = ((x + 0.5F) / size) * 2.0F - 1.0F;
                float ny = ((y + 0.5F) / size) * 2.0F - 1.0F;
                int c = func.argb(nx, ny);
                buffer.put((byte) (c >> 16));
                buffer.put((byte) (c >> 8));
                buffer.put((byte) c);
                buffer.put((byte) (c >>> 24));
            }
        }
        buffer.flip();

        int id = GL11.glGenTextures();
        GlStateManager.bindTexture(id);
        int filter = tiled ? GL11.GL_NEAREST : GL11.GL_LINEAR;
        int wrap = tiled ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, size, size, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
        return id;
    }
}

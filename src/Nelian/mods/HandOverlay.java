package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Render.shader.ShaderProgram;
import client.Nelian.Render.shader.ShaderUniforms;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.src.Config;
import net.minecraft.util.MathHelper;
import net.optifine.render.GlBlendState;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

public final class HandOverlay {
    private static ShaderProgram program;
    private static Framebuffer mask;
    private static boolean failed;
    private static Animation impulse;
    private static double phase;
    private static float smoothMove;
    private static long lastNanos;
    private static boolean wasSwinging;
    private static boolean wasOnGround = true;
    private static float amplitude = 1.0F;
    private static float intensity = 0.7F;
    private static final float[] CLEAR_COLOR = new float[4];
    private static int uColor = -2;

    private HandOverlay() { }

    public static boolean isActive() {
        return !failed && Nelianoptions.betterHandEnabled && Nelianoptions.overlayEnabled && OpenGlHelper.isFramebufferEnabled() && !Config.isShaders();
    }

    public static void render(Runnable drawHand) {
        flushTessellator();
        drawHand.run();
        Minecraft mc = Minecraft.getMinecraft();
        if (!isActive() || mc.thePlayer == null) return;
        // Cached GlStateManager state instead of ~13 glGet queries and two direct-buffer
        // allocations per frame. The hand is always drawn into the main framebuffer (shaders,
        // which use their own, disable this overlay), so that is what gets rebound.
        Framebuffer main = mc.getFramebuffer();
        float[] clearColor = GlStateManager.getClearColor(CLEAR_COLOR);
        GlBlendState blendState = new GlBlendState();
        GlStateManager.getBlendState(blendState);
        boolean depth = GlStateManager.isDepthEnabled();
        boolean alpha = GlStateManager.isAlphaEnabled();
        boolean cull = GlStateManager.isCullEnabled();
        boolean depthMask = GlStateManager.getDepthMask();
        ShaderProgram.TextureState textures = ShaderProgram.preserveTextureState();
        try {
            if (program == null) program = new ShaderProgram("hand_wave.frag", "vertex.vsh");
            ensureMask(mc);
            update(mc);
            GlStateManager.depthMask(true);
            mask.framebufferClear();
            mask.bindFramebuffer(true);
            flushTessellator();
            drawHand.run();
            main.bindFramebuffer(true);
            composite(mc);
        } catch (Throwable throwable) {
            failed = true;
            throwable.printStackTrace();
        } finally {
            main.bindFramebuffer(true);
            ShaderProgram.unbind();
            GlStateManager.matrixMode(5888);
            GlStateManager.setBlendState(blendState);
            if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            GlStateManager.depthMask(depthMask);
            if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
            if (cull) GlStateManager.enableCull(); else GlStateManager.disableCull();
            GlStateManager.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            textures.restore();
        }
    }

    private static void flushTessellator() {
        try {
            Tessellator.getInstance().draw();
        } catch (IllegalStateException ignored) {
        }
    }

    private static void ensureMask(Minecraft mc) {
        if (mask != null && (mask.framebufferWidth != mc.displayWidth || mask.framebufferHeight != mc.displayHeight)) {
            mask.deleteFramebuffer();
            mask = null;
        }
        if (mask == null) {
            mask = new Framebuffer(mc.displayWidth, mc.displayHeight, true);
            mask.setFramebufferFilter(9729);
        }
    }

    private static void update(Minecraft mc) {
        EntityPlayerSP player = mc.thePlayer;
        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0.016F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
        lastNanos = now;
        double dx = player.posX - player.prevPosX;
        double dz = player.posZ - player.prevPosZ;
        float target = MathHelper.clamp_float((float)Math.sqrt(dx * dx + dz * dz) / 0.28F, 0.0F, 1.4F);
        smoothMove += (target - smoothMove) * (1.0F - (float)Math.exp(-dt * 8.0F));
        boolean swinging = player.isSwingInProgress;
        if (swinging && !wasSwinging) trigger(1.0F);
        wasSwinging = swinging;
        boolean onGround = player.onGround;
        if (wasOnGround && !onGround && player.motionY > 0.0D) trigger(0.7F);
        wasOnGround = onGround;
        boolean react = Nelianoptions.overlayMovementReaction;
        float move = react ? smoothMove : 0.0F;
        float bounce = 0.0F;
        if (impulse != null) {
            impulse.animateTo(0.0D);
            bounce = react ? (float)Math.abs(impulse.getValue()) : 0.0F;
        }
        float speed = Nelianoptions.overlaySpeed / 100.0F;
        phase += dt * speed * (1.0F + move * 2.5F);
        amplitude = 1.0F + bounce * 1.6F + move * 0.6F;
        intensity = MathHelper.clamp_float(Nelianoptions.overlayIntensity / 100.0F * (1.0F + bounce * 0.35F), 0.0F, 1.0F);
    }

    private static void trigger(float strength) {
        impulse = new Animation(Easing.EASE_OUT_ELASTIC, 750L).exempt();
        impulse.setValue(strength);
    }

    private static void composite(Minecraft mc) {
        int id = program.getProgramId();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        program.bind();
        ShaderUniforms.uniform1i(id, "u_mask", 0);
        if (uColor == -2) uColor = GL20.glGetUniformLocation(id, "u_color");
        GL20.glUniform3f(uColor,Nelianoptions.overlayRed / 255.0F, Nelianoptions.overlayGreen / 255.0F, Nelianoptions.overlayBlue / 255.0F);
        ShaderUniforms.uniform1f(id, "u_time", (float)phase);
        ShaderUniforms.uniform1f(id, "u_intensity", intensity);
        ShaderUniforms.uniform1f(id, "u_amplitude", amplitude);
        ShaderUniforms.uniform1f(id, "u_aspect", (float)mc.displayWidth / (float)mc.displayHeight);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        mask.bindFramebufferTexture();
        GlStateManager.matrixMode(5889);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.matrixMode(5888);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0.0F, 0.0F); GL11.glVertex2f(-1.0F, -1.0F);
        GL11.glTexCoord2f(1.0F, 0.0F); GL11.glVertex2f(1.0F, -1.0F);
        GL11.glTexCoord2f(1.0F, 1.0F); GL11.glVertex2f(1.0F, 1.0F);
        GL11.glTexCoord2f(0.0F, 1.0F); GL11.glVertex2f(-1.0F, 1.0F);
        GL11.glEnd();
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(5889);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(5888);
        ShaderProgram.unbind();
    }
}
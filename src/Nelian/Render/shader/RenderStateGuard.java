package client.Nelian.Render.shader;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.optifine.render.GlAlphaState;
import net.optifine.render.GlBlendState;
import org.lwjgl.opengl.GL20;

/**
 * Saves and restores the state the UI effect passes touch.
 *
 * Reads GlStateManager's cached state instead of glGet*: every glGet stalls the CPU until the
 * driver thread catches up, which used to cost a frame-time spike whenever the chat panel drew.
 * The effects always run while the main framebuffer is bound, so that is what gets rebound.
 */
final class RenderStateGuard
{
    private final GlBlendState blend = new GlBlendState();
    private final GlAlphaState alpha = new GlAlphaState();
    private final boolean depth = GlStateManager.isDepthEnabled();
    private final boolean depthMask = GlStateManager.getDepthMask();
    private final double depthClear = GlStateManager.getClearDepth();
    private final float[] clearColor = GlStateManager.getClearColor(new float[4]);

    RenderStateGuard()
    {
        GlStateManager.getBlendState(this.blend);
        GlStateManager.getAlphaState(this.alpha);
    }

    void restore()
    {
        if (OpenGlHelper.isFramebufferEnabled())
        {
            Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true);
        }
        GL20.glUseProgram(0);
        GlStateManager.setBlendState(this.blend);
        GlStateManager.setAlphaState(this.alpha);
        if (this.depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
        GlStateManager.depthMask(this.depthMask);
        GlStateManager.clearDepth(this.depthClear);
        GlStateManager.clearColor(this.clearColor[0], this.clearColor[1], this.clearColor[2], this.clearColor[3]);
    }
}

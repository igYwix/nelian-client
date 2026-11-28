package client.Nelian.Render.shader;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;

public final class ShaderRenderManager
{
    private static final ShaderRenderManager INSTANCE = new ShaderRenderManager();
    private final EnumMap<RenderEffect, List<Runnable>> queues = new EnumMap<RenderEffect, List<Runnable>>(RenderEffect.class);
    private BlurShader blurShader;
    private BloomShader bloomShader;

    private ShaderRenderManager()
    {
        for (RenderEffect effect : RenderEffect.values()) this.queues.put(effect, new ArrayList<Runnable>());
    }

    public static ShaderRenderManager getInstance() { return INSTANCE; }

    public void queue(RenderEffect effect, Runnable draw)
    {
        this.queues.get(effect).add(draw);
    }

    public void flushOverlay()
    {
        flushOverlay(-1, -1, -1, -1);
    }

    /**
     * Like {@link #flushOverlay()}, but the blur/bloom passes only touch the given rectangle
     * (framebuffer pixels, origin bottom-left). The passes are full-screen otherwise, which is
     * a lot of fill for a chat-sized panel. The rectangle must contain everything the effects
     * sample or output: the shapes plus the blur reach of both passes.
     */
    public void flushOverlay(int x, int y, int w, int h)
    {
        boolean scissor = w > 0 && h > 0;
        RenderStateGuard state = new RenderStateGuard();
        ShaderProgram.TextureState textures = ShaderProgram.preserveTextureState();
        try
        {
            if (scissor)
            {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
                GL11.glScissor(x, y, w, h);
            }
            flush(RenderEffect.BLOOM);
            flush(RenderEffect.BLUR);
            if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
            flush(RenderEffect.REGULAR);
        }
        finally
        {
            if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
            state.restore();
            textures.restore();
        }
    }

    private void flush(RenderEffect effect)
    {
        List<Runnable> commands = this.queues.get(effect);
        if (commands.isEmpty()) return;
        try
        {
            if (effect == RenderEffect.BLUR)
            {
                if (this.blurShader == null) this.blurShader = new BlurShader();
                this.blurShader.render(commands);
            }
            else if (effect == RenderEffect.BLOOM)
            {
                if (this.bloomShader == null) this.bloomShader = new BloomShader();
                this.bloomShader.render(commands);
            }
            else
            {
                Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(false);
                for (Runnable command : commands) command.run();
            }
        }
        finally
        {
            commands.clear();
        }
    }
}

package client.Nelian.Render.shader;

import java.nio.FloatBuffer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL13;
import net.minecraft.client.renderer.GlStateManager;

final class BlurShader
{
    private final ShaderProgram program = new ShaderProgram("blur.frag", "vertex.vsh");
    private Framebuffer mask = new Framebuffer(Minecraft.getMinecraft().displayWidth, Minecraft.getMinecraft().displayHeight, false);
    private Framebuffer horizontal = new Framebuffer(Minecraft.getMinecraft().displayWidth, Minecraft.getMinecraft().displayHeight, false);
    private GaussianKernel kernel = new GaussianKernel(0);
    private static final int RADIUS = 12;
    private static final float COMPRESSION = 3.0F;

    void render(List<Runnable> commands)
    {
        Minecraft mc = Minecraft.getMinecraft();
        if (!OpenGlHelper.isFramebufferEnabled())
        {
            return;
        }
        ShaderProgram.TextureState textureState = ShaderProgram.preserveTextureState();
        try
        {
            resize();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            mask.bindFramebuffer(true);
            for (Runnable command : commands) command.run();
            mc.getFramebuffer().bindFramebuffer(true);

            int id = this.program.getProgramId();
            this.horizontal.bindFramebuffer(true);
            this.program.bind();
            setupUniforms(id, COMPRESSION, 0.0F);
            ShaderUniforms.uniform1i(id, "u_diffuse_sampler", 0);
            ShaderUniforms.uniform1i(id, "u_other_sampler", 1);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            mc.getFramebuffer().bindFramebufferTexture();
            ShaderProgram.drawScreenQuad();

            mc.getFramebuffer().bindFramebuffer(true);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            setupUniforms(id, 0.0F, COMPRESSION);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            horizontal.bindFramebufferTexture();
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE1);
            mask.bindFramebufferTexture();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            ShaderProgram.drawScreenQuad();
            GlStateManager.disableBlend();
            ShaderProgram.unbind();
            // resize() clears both targets before the next use; clearing here too doubled the fill cost.
        }
        finally
        {
            ShaderProgram.unbind();
            mc.getFramebuffer().bindFramebuffer(true);
            textureState.restore();
        }
    }

    private void setupUniforms(int id, float dx, float dy)
    {
        if (this.kernel.getSize() != RADIUS + 1)
        {
            this.kernel = new GaussianKernel(RADIUS + 1);
            FloatBuffer values = BufferUtils.createFloatBuffer(RADIUS + 1);
            values.put(this.kernel.getKernel());
            values.flip();
            ShaderUniforms.uniform1f(id, "u_radius", RADIUS);
            ShaderUniforms.uniformFB(id, "u_kernel", values);
        }
        Minecraft mc = Minecraft.getMinecraft();
        ShaderUniforms.uniform2f(id, "u_texel_size", 1.0F / mc.displayWidth, 1.0F / mc.displayHeight);
        ShaderUniforms.uniform2f(id, "u_direction", dx, dy);
    }

    private void resize()
    {
        Minecraft mc = Minecraft.getMinecraft();
        if (this.mask.framebufferWidth != mc.displayWidth || this.mask.framebufferHeight != mc.displayHeight)
        {
            this.mask.deleteFramebuffer(); this.horizontal.deleteFramebuffer();
            this.mask = new Framebuffer(mc.displayWidth, mc.displayHeight, false);
            this.horizontal = new Framebuffer(mc.displayWidth, mc.displayHeight, false);
        }
        clear();
    }

    private void clear()
    {
        this.mask.bindFramebuffer(true); this.mask.framebufferClear();
        this.horizontal.bindFramebuffer(true); this.horizontal.framebufferClear();
        Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true);
    }
}

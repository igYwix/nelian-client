package client.Nelian.Render.shader;

import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL20;

public final class RoundedRectangleShader
{
    private final ShaderProgram program = new ShaderProgram("rounded.frag", "vertex.vsh");

    public void draw(float x, float y, float width, float height, float radius, float stroke, Color color)
    {
        int id = this.program.getProgramId();
        this.program.bind();
        uniform2f(id, "u_size", width, height);
        uniform1f(id, "u_radius", radius);
        uniform1f(id, "u_stroke", stroke);
        uniform4f(id, "u_color", color.getRed() / 255.0F, color.getGreen() / 255.0F, color.getBlue() / 255.0F, color.getAlpha() / 255.0F);
        uniform4f(id, "u_edges", 1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        ShaderProgram.drawQuad(x, y, width, height);
        GlStateManager.disableBlend();
        ShaderProgram.unbind();
    }

    private static void uniform1f(int program, String name, float value)
    {
        GL20.glUniform1f(GL20.glGetUniformLocation(program, name), value);
    }

    private static void uniform2f(int program, String name, float x, float y)
    {
        GL20.glUniform2f(GL20.glGetUniformLocation(program, name), x, y);
    }

    private static void uniform4f(int program, String name, float x, float y, float z, float w)
    {
        GL20.glUniform4f(GL20.glGetUniformLocation(program, name), x, y, z, w);
    }
}

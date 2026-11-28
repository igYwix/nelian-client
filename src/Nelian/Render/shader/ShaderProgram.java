package client.Nelian.Render.shader;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL13;

public final class ShaderProgram
{
    private final int programId;

    public ShaderProgram(String fragmentPath, String vertexPath)
    {
        String fragment = readShader(fragmentPath);
        String vertex = readShader(vertexPath);
        int fs = compile(GL20.GL_FRAGMENT_SHADER, fragment, fragmentPath);
        int vs = compile(GL20.GL_VERTEX_SHADER, vertex, vertexPath);
        this.programId = GL20.glCreateProgram();
        GL20.glAttachShader(this.programId, fs);
        GL20.glAttachShader(this.programId, vs);
        GL20.glLinkProgram(this.programId);
        if (GL20.glGetProgrami(this.programId, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
        {
            throw new IllegalStateException("Unable to link Nelian UI shader: " + GL20.glGetProgramInfoLog(this.programId, 8192));
        }
        GL20.glDeleteShader(fs);
        GL20.glDeleteShader(vs);
    }

    private static int compile(int type, String source, String name)
    {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE)
        {
            throw new IllegalStateException("Unable to compile " + name + ": " + GL20.glGetShaderInfoLog(shader, 8192));
        }
        return shader;
    }

    private static String readShader(String path)
    {
        StringBuilder source = new StringBuilder();
        try
        {
            InputStream input = Minecraft.getMinecraft().getResourceManager().getResource(new ResourceLocation("nelian/shaders/" + path)).getInputStream();
            BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) source.append(line).append('\n');
            reader.close();
            return source.toString();
        }
        catch (Exception exception)
        {
            throw new IllegalStateException("Unable to load Nelian UI shader: " + path, exception);
        }
    }

    public int getProgramId() { return this.programId; }
    public void bind() { GL20.glUseProgram(this.programId); }
    public static void unbind() { GL20.glUseProgram(0); }

    public static void drawQuad(double x, double y, double width, double height)
    {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0.0F, 0.0F); GL11.glVertex2d(x, y + height);
        GL11.glTexCoord2f(1.0F, 0.0F); GL11.glVertex2d(x + width, y + height);
        GL11.glTexCoord2f(1.0F, 1.0F); GL11.glVertex2d(x + width, y);
        GL11.glTexCoord2f(0.0F, 1.0F); GL11.glVertex2d(x, y);
        GL11.glEnd();
    }

    public static void drawScreenQuad()
    {
        // UI effects only run from overlay rendering, which is always in modelview mode;
        // querying GL_MATRIX_MODE here stalled the pipeline twice per effect pass.
        ScaledResolution resolution = new ScaledResolution(Minecraft.getMinecraft());
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        drawQuad(0.0, 0.0, resolution.getScaledWidth_double(), resolution.getScaledHeight_double());
        GlStateManager.popMatrix();
    }

    public static TextureState preserveTextureState()
    {
        return new TextureState();
    }

    public static final class TextureState
    {
        private final int active;
        private final int texture0;
        private final int texture1;

        private TextureState()
        {
            this.active = GlStateManager.getActiveTextureUnit();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            this.texture0 = GlStateManager.getBoundTexture();
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE1);
            this.texture1 = GlStateManager.getBoundTexture();
            GlStateManager.setActiveTexture(this.active);
        }

        public void restore()
        {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE1);
            GlStateManager.bindTexture(this.texture1);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.bindTexture(this.texture0);
            GlStateManager.setActiveTexture(this.active);
        }
    }
}

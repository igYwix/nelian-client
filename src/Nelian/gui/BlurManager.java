package client.Nelian.gui;

import java.nio.ByteBuffer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

public class BlurManager {

    public static float radious = 5.0F;
    private static boolean enabled = true;
    private static boolean failed = false;
    private static int copyTex = -1;
    private static int copyW = 0;
    private static int copyH = 0;
    private static int program = -1;
    private static int uTex;
    private static int uInSize;
    private static int uBlurDir;
    private static int uRadius;

    private static final String VERT =
            "#version 120\n" +
            "void main(){\n" +
            "  gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;\n" +
            "  gl_TexCoord[0] = gl_MultiTexCoord0;\n" +
            "}";

    private static final String FRAG =
            "#version 120\n" +
            "uniform sampler2D tex;\n" +
            "uniform vec2 inSize;\n" +
            "uniform vec2 blurDir;\n" +
            "uniform float radius;\n" +
            "void main(){\n" +
            "  vec2 stepv = (1.0 / inSize) * blurDir;\n" +
            "  float r = floor(radius);\n" +
            "  if (r < 1.0) {\n" +
            "    gl_FragColor = vec4(texture2D(tex, gl_TexCoord[0].st).rgb, 1.0);\n" +
            "    return;\n" +
            "  }\n" +
            "  vec4 sum = vec4(0.0);\n" +
            "  for (float a = -r + 0.5; a <= r; a += 2.0) {\n" +
            "    sum += texture2D(tex, gl_TexCoord[0].st + stepv * a);\n" +
            "  }\n" +
            "  sum += texture2D(tex, gl_TexCoord[0].st + stepv * r) / 2.0;\n" +
            "  gl_FragColor = vec4(sum.rgb / (r + 0.5), 1.0);\n" +
            "}";

    public static boolean isEnabled() {
        return enabled && !failed;
    }

    public static void setEnabled(boolean e) {
        enabled = e;
    }

    public static void drawblur(float radius) {
        if (!isEnabled()) return;
        if (radius <= 0.0F) radius = radious;

        Minecraft mc = Minecraft.getMinecraft();
        int w = mc.displayWidth;
        int h = mc.displayHeight;
        if (w <= 0 || h <= 0) return;

        // Without a world the framebuffer still holds the previous GUI frame; blurring it
        // smears last frame's text into a glow. Draw the menu background instead.
        if (mc.theWorld == null) {
            net.minecraft.client.gui.ScaledResolution sr = new net.minecraft.client.gui.ScaledResolution(mc);
            // use the screen's own size: a FittedScreen is larger than the scaled resolution
            int bw = mc.currentScreen != null ? mc.currentScreen.width : sr.getScaledWidth();
            int bh = mc.currentScreen != null ? mc.currentScreen.height : sr.getScaledHeight();
            GlobalMenuBackground.get().render(mc.currentScreen, bw, bh);
            return;
        }

        float level = UiPrefs.blur();
        if (level <= 0.0F) return;
        radius *= level;

        if (program == -1 && !initShader()) {
            failed = true;
            return;
        }

        // GlStateManager's cache instead of three glGet queries per GUI frame. GUI code never
        // leaves a program bound, so 0 is restored.
        int prevUnit = net.minecraft.client.renderer.GlStateManager.getActiveTextureUnit();
        net.minecraft.client.renderer.GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        int prevTex = net.minecraft.client.renderer.GlStateManager.getBoundTexture();
        int prevProgram = 0;

        ensure(w, h);

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_VIEWPORT_BIT | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glOrtho(0, 1, 0, 1, -1, 1);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glViewport(0, 0, w, h);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColorMask(true, true, true, true);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

        copyScreen(w, h);
        pass(1.0F, 0.0F, radius, w, h);

        copyScreen(w, h);
        pass(0.0F, 1.0F, radius, w, h);

        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPopMatrix();
        GL11.glPopAttrib();

        GL20.glUseProgram(prevProgram);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
        GL13.glActiveTexture(prevUnit);
    }

    private static void copyScreen(int w, int h) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyTex);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
    }

    private static void pass(float dx, float dy, float r, int w, int h) {
        GL20.glUseProgram(program);
        GL20.glUniform1i(uTex, 0);
        GL20.glUniform2f(uInSize, w, h);
        GL20.glUniform2f(uBlurDir, dx, dy);
        GL20.glUniform1f(uRadius, r);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyTex);
        quad();
        GL20.glUseProgram(0);
    }

    private static void quad() {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0);
        GL11.glVertex2f(0, 0);
        GL11.glTexCoord2f(1, 0);
        GL11.glVertex2f(1, 0);
        GL11.glTexCoord2f(1, 1);
        GL11.glVertex2f(1, 1);
        GL11.glTexCoord2f(0, 1);
        GL11.glVertex2f(0, 1);
        GL11.glEnd();
    }

    private static void ensure(int w, int h) {
        if (copyTex == -1) {
            copyTex = GL11.glGenTextures();
        }
        if (w != copyW || h != copyH) {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyTex);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, w, h, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            copyW = w;
            copyH = h;
        }
    }

    private static boolean initShader() {
        try {
            int v = compile(GL20.GL_VERTEX_SHADER, VERT);
            int f = compile(GL20.GL_FRAGMENT_SHADER, FRAG);
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, v);
            GL20.glAttachShader(program, f);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                System.err.println(GL20.glGetProgramInfoLog(program, 1024));
                return false;
            }
            uTex = GL20.glGetUniformLocation(program, "tex");
            uInSize = GL20.glGetUniformLocation(program, "inSize");
            uBlurDir = GL20.glGetUniformLocation(program, "blurDir");
            uRadius = GL20.glGetUniformLocation(program, "radius");
            return true;
        } catch (Throwable t) {
            t.printStackTrace();
            return false;
        }
    }

    private static int compile(int type, String src) {
        int s = GL20.glCreateShader(type);
        GL20.glShaderSource(s, src);
        GL20.glCompileShader(s);
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            throw new RuntimeException(GL20.glGetShaderInfoLog(s, 1024));
        }
        return s;
    }

    /**
     * Shared backdrop for in-game screens: blurred world plus the same dark layer as the
     * pause menu (GuiIngameMenu). Without a world, drawblur draws the menu background.
     */
    public static void backdrop() {
        if (FittedScreen.drawingHosted()) return; // inside the mod menu: the menu has its own background
        Minecraft mc = Minecraft.getMinecraft();
        drawblur(radious);
        if (mc.theWorld == null || mc.currentScreen == null) return;
        dim(mc.currentScreen.width, mc.currentScreen.height);
    }

    /** GuiIngameMenu's dark layer: 0x70 alpha at the top to 0xA0 at the bottom, in the theme's colour. */
    public static void dim(int w, int h) {
        net.minecraft.client.renderer.GlStateManager.disableTexture2D();
        net.minecraft.client.renderer.GlStateManager.enableBlend();
        net.minecraft.client.renderer.GlStateManager.disableAlpha();
        net.minecraft.client.renderer.GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        net.minecraft.client.renderer.GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GL11.glBegin(GL11.GL_QUADS);
        int rgb = UiPrefs.dimRgb(), extra = UiPrefs.dimExtraAlpha();
        float cr = (rgb >> 16 & 255) / 255F, cg = (rgb >> 8 & 255) / 255F, cb = (rgb & 255) / 255F;
        GL11.glColor4f(cr, cg, cb, (0x70 + extra) / 255F);
        GL11.glVertex2f(w, 0); GL11.glVertex2f(0, 0);
        GL11.glColor4f(cr, cg, cb, Math.min(255, 0xA0 + extra) / 255F);
        GL11.glVertex2f(0, h); GL11.glVertex2f(w, h);
        GL11.glEnd();
        net.minecraft.client.renderer.GlStateManager.shadeModel(GL11.GL_FLAT);
        net.minecraft.client.renderer.GlStateManager.disableBlend();
        net.minecraft.client.renderer.GlStateManager.enableAlpha();
        net.minecraft.client.renderer.GlStateManager.enableTexture2D();
        net.minecraft.client.renderer.GlStateManager.resetColor();
        net.minecraft.client.renderer.GlStateManager.color(1F, 1F, 1F, 1F);
    }
}
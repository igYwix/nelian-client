package client.Nelian.Render;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

public final class ShaderRect {

    private static int program = 0;
    private static boolean inited = false, failed = false;
    private static int uHalf, uRadii, uC1, uC2, uBorder, uBW, uShadow, uMouse, uHover, uTime, uAurora;

    private static final String VERT =
        "#version 120\n" +
        "void main(){ gl_TexCoord[0] = gl_MultiTexCoord0; gl_Position = ftransform(); }";

    private static final String FRAG =
        "#version 120\n" +
        "uniform vec2 uHalf; uniform vec2 uRadii;\n" +
        "uniform vec4 uC1; uniform vec4 uC2; uniform vec4 uBorder;\n" +
        "uniform float uBW; uniform float uShadow;\n" +
        "uniform vec2 uMouse; uniform float uHover;\n" +
        "uniform float uTime; uniform float uAurora;\n" +
        "void main(){\n" +
        "  vec2 p = gl_TexCoord[0].xy;\n" +
        "  float r = p.y < 0.0 ? uRadii.x : uRadii.y;\n" +
        "  vec2 q = abs(p) - uHalf + r;\n" +
        "  float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n" +
        "  float fill = 1.0 - smoothstep(-0.75, 0.75, d);\n" +
        "  float t = clamp(p.y / (uHalf.y * 2.0) + 0.5, 0.0, 1.0);\n" +
        "  vec4 col = mix(uC1, uC2, t);\n" +
        "  vec2 blob = vec2(sin(uTime * 0.5) * uHalf.x * 0.6, -uHalf.y * 0.5 + cos(uTime * 0.35) * uHalf.y * 0.2);\n" +
        "  col.rgb += vec3(0.45, 0.20, 0.95) * uAurora * 0.11 * exp(-length(p - blob) / (uHalf.x * 0.55 + 1.0));\n" +
        "  col.rgb += vec3(1.0) * uHover * 0.07 * exp(-length(p - uMouse) / 55.0);\n" +
        "  float edge = smoothstep(-uBW - 0.75, -uBW + 0.75, d);\n" +
        "  vec4 bc = uBorder; bc.a *= (0.45 + 0.9 * (1.0 - t));\n" +
        "  col.rgb = mix(col.rgb, bc.rgb, clamp(edge * bc.a, 0.0, 1.0));\n" +
        "  float sh = (1.0 - fill) * exp(-max(d, 0.0) / max(uShadow, 0.001) * 2.0) * 0.55 * step(0.001, uShadow);\n" +
        "  float a = col.a * fill + sh;\n" +
        "  gl_FragColor = vec4(mix(vec3(0.0), col.rgb, fill), a);\n" +
        "}";

    private static int compile(int type, String src) {
        int s = GL20.glCreateShader(type);
        GL20.glShaderSource(s, src);
        GL20.glCompileShader(s);
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            System.err.println("[ShaderRect] compile error: " + GL20.glGetShaderInfoLog(s, 4096));
            return 0;
        }
        return s;
    }

    private static void init() {
        inited = true;
        try {
            int v = compile(GL20.GL_VERTEX_SHADER, VERT);
            int f = compile(GL20.GL_FRAGMENT_SHADER, FRAG);
            if (v == 0 || f == 0) { failed = true; return; }
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, v);
            GL20.glAttachShader(program, f);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                System.err.println("[ShaderRect] link error: " + GL20.glGetProgramInfoLog(program, 4096));
                failed = true;
                return;
            }
            uHalf = GL20.glGetUniformLocation(program, "uHalf");
            uRadii = GL20.glGetUniformLocation(program, "uRadii");
            uC1 = GL20.glGetUniformLocation(program, "uC1");
            uC2 = GL20.glGetUniformLocation(program, "uC2");
            uBorder = GL20.glGetUniformLocation(program, "uBorder");
            uBW = GL20.glGetUniformLocation(program, "uBW");
            uShadow = GL20.glGetUniformLocation(program, "uShadow");
            uMouse = GL20.glGetUniformLocation(program, "uMouse");
            uHover = GL20.glGetUniformLocation(program, "uHover");
            uTime = GL20.glGetUniformLocation(program, "uTime");
            uAurora = GL20.glGetUniformLocation(program, "uAurora");
        } catch (Throwable t) {
            t.printStackTrace();
            failed = true;
        }
    }

    private static void col4(int loc, int c) {
        GL20.glUniform4f(loc, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24 & 255) / 255f);
    }

    public static void draw(float x, float y, float w, float h, float r, int c1, int c2,
                            int border, float bw, float shadow) {
        draw(x, y, w, h, r, r, c1, c2, border, bw, shadow, 0f, 0f, 0f, 0f);
    }
    public static void draw(float x, float y, float w, float h, float rTop, float rBot,
                            int c1, int c2, int border, float bw, float shadow) {
        draw(x, y, w, h, rTop, rBot, c1, c2, border, bw, shadow, 0f, 0f, 0f, 0f);
    }
    public static void draw(float x, float y, float w, float h, float rTop, float rBot,
                            int c1, int c2, int border, float bw, float shadow,
                            float hover, float mx, float my, float aurora) {
        c1 = client.Nelian.gui.UiPrefs.surface(c1);
        c2 = client.Nelian.gui.UiPrefs.surface(c2);
        if (!inited) init();
        if (failed) { 
            RenderUtil.roundedRectangle((int) x, (int) y, (int) w, (int) h, (int) Math.max(rTop, rBot), c1);
            return;
        }
        float pad = shadow * 2.5f + 2f;
        float hw = w / 2f, hh = h / 2f;

        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);

        GL20.glUseProgram(program);
        GL20.glUniform2f(uHalf, hw, hh);
        GL20.glUniform2f(uRadii, rTop, rBot);
        col4(uC1, c1);
        col4(uC2, c2);
        col4(uBorder, border);
        GL20.glUniform1f(uBW, bw);
        GL20.glUniform1f(uShadow, shadow);
        GL20.glUniform2f(uMouse, mx, my);
        GL20.glUniform1f(uHover, hover);
        GL20.glUniform1f(uTime, (System.currentTimeMillis() % 1000000L) / 1000f);
        GL20.glUniform1f(uAurora, aurora);

        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(-hw - pad, -hh - pad); GL11.glVertex2f(x - pad, y - pad);
        GL11.glTexCoord2f(-hw - pad,  hh + pad); GL11.glVertex2f(x - pad, y + h + pad);
        GL11.glTexCoord2f( hw + pad,  hh + pad); GL11.glVertex2f(x + w + pad, y + h + pad);
        GL11.glTexCoord2f( hw + pad, -hh - pad); GL11.glVertex2f(x + w + pad, y - pad);
        GL11.glEnd();

        GL20.glUseProgram(0);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
    }
}
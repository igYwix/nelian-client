package client.Nelian.Render.glass;

import client.Nelian.Render.ShaderRect;
import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * "Liquid glass" panels.
 *
 * Usage per frame:
 *   1. draw whatever should be behind the glass (background, world...)
 *   2. {@link #captureBackdrop()}  - copies + blurs the current framebuffer (half resolution)
 *   3. {@link #draw} any number of glass shapes; they sample the blurred copy, refract it
 *      near their edges like a thick lens, add chromatic fringing, a specular rim and a
 *      soft drop shadow.
 *
 * Capturing again later (e.g. after drawing a big panel) lets nested glass show the panel
 * behind it. Without framebuffer/shader support everything falls back to {@link ShaderRect}.
 */
public final class LiquidGlass
{
    private static final int DOWNSCALE = 2;

    private static boolean inited;
    private static boolean failed;
    private static int blurProgram;
    private static int glassProgram;
    private static Framebuffer fbA;
    private static Framebuffer fbB;
    private static boolean backdropReady;
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);

    private static int bTex, bDir, bScale;
    private static int gBack, gScreen, gHalf, gRadius, gTint, gAlpha, gRefract, gEdge, gPx,
            gMouse, gHover, gShadow, gHasBack, gGlow, gRim, gUvScale, gFrost;

    private LiquidGlass() { }

    private static final String VERT =
            "#version 120\n" +
            "void main(){ gl_TexCoord[0] = gl_MultiTexCoord0; gl_Position = ftransform(); }";

    private static final String BLUR_FRAG =
            "#version 120\n" +
            "uniform sampler2D uTex; uniform vec2 uDir; uniform vec2 uScale;\n" +
            "void main(){\n" +
            "  vec2 uv = gl_TexCoord[0].xy * uScale;\n" +
            "  vec3 c = texture2D(uTex, uv).rgb * 0.2270270270;\n" +
            "  c += texture2D(uTex, uv + uDir * 1.3846153846).rgb * 0.3162162162;\n" +
            "  c += texture2D(uTex, uv - uDir * 1.3846153846).rgb * 0.3162162162;\n" +
            "  c += texture2D(uTex, uv + uDir * 3.2307692308).rgb * 0.0702702703;\n" +
            "  c += texture2D(uTex, uv - uDir * 3.2307692308).rgb * 0.0702702703;\n" +
            "  gl_FragColor = vec4(c, 1.0);\n" +
            "}";

    private static final String GLASS_FRAG =
            "#version 120\n" +
            "uniform sampler2D uBack;\n" +
            "uniform vec2 uScreen; uniform vec2 uUvScale; uniform vec2 uHalf; uniform float uRadius;\n" +
            "uniform vec4 uTint; uniform float uAlpha; uniform float uRefract; uniform float uEdge;\n" +
            "uniform vec2 uMouse; uniform float uHover; uniform float uShadow;\n" +
            "uniform float uHasBack; uniform vec4 uGlow; uniform float uRim; uniform float uFrost;\n" +
            "float sdf(vec2 p){ vec2 q = abs(p) - uHalf + uRadius;\n" +
            "  return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - uRadius; }\n" +
            "void main(){\n" +
            "  vec2 p = gl_TexCoord[0].xy;\n" +
            // Screen pixels per GUI unit, from the texcoord derivative. Replaces a CPU-side
            // GL_MODELVIEW_MATRIX read, which stalled the pipeline once per glass shape.
            "  float uPx = 1.0 / max(length(vec2(dFdx(p.x), dFdy(p.x))), 1e-4);\n" +
            "  float d = sdf(p);\n" +
            "  float aa = 0.85 / uPx;\n" +
            "  float fill = 1.0 - smoothstep(-aa, aa, d);\n" +
            "  float sh = 0.0;\n" +
            "  if (uShadow > 0.001) sh = (1.0 - fill) * exp(-max(d, 0.0) / uShadow * 2.2) * 0.42;\n" +
            "  if (fill <= 0.0 && sh <= 0.002) discard;\n" +
            "  vec2 e = vec2(0.35, 0.0);\n" +
            "  vec2 n = vec2(sdf(p + e.xy) - sdf(p - e.xy), sdf(p + e.yx) - sdf(p - e.yx));\n" +
            "  n = n / max(length(n), 1e-4);\n" +
            "  float inside = max(-d, 0.0);\n" +
            "  float k = 1.0 - clamp(inside / max(uEdge, 0.001), 0.0, 1.0);\n" +
            "  k = k * k;\n" +
            "  vec3 col;\n" +
            "  if (uHasBack > 0.5) {\n" +
            "    vec2 uv = gl_FragCoord.xy / uScreen;\n" +
            "    vec2 off = -n * k * uRefract * uPx / uScreen;\n" +
            "    off.y = -off.y;\n" +
            "    float ca = 0.18 + 0.35 * k;\n" +
            "    col.r = texture2D(uBack, (uv + off * (1.0 + ca)) * uUvScale).r;\n" +
            "    col.g = texture2D(uBack, (uv + off) * uUvScale).g;\n" +
            "    col.b = texture2D(uBack, (uv + off * (1.0 - ca)) * uUvScale).b;\n" +
            "  } else {\n" +
            "    col = vec3(0.07, 0.07, 0.10);\n" +
            "  }\n" +
            "  float l = dot(col, vec3(0.299, 0.587, 0.114));\n" +
            "  col = mix(vec3(l), col, 1.22);\n" +
            "  col = mix(col, uTint.rgb, uTint.a);\n" +
            "  col = mix(col, vec3(1.0), uFrost);\n" +
            "  float t = clamp(p.y / (uHalf.y * 2.0) + 0.5, 0.0, 1.0);\n" +
            "  col += vec3(1.0) * (1.0 - t) * (1.0 - t) * 0.06;\n" +
            "  col += vec3(1.0) * k * 0.045;\n" +
            "  float spot = exp(-length(p - uMouse) / (min(uHalf.x, uHalf.y) * 1.4 + 10.0));\n" +
            "  col += vec3(1.0) * uHover * 0.12 * spot;\n" +
            "  float rw = 1.1;\n" +
            "  float rim = (1.0 - smoothstep(0.0, rw, inside)) * fill;\n" +
            "  vec2 light = normalize(vec2(-0.55, -0.83));\n" +
            "  float spec = pow(max(dot(n, light), 0.0), 1.6);\n" +
            "  float back = pow(max(dot(n, -light), 0.0), 2.0);\n" +
            "  float rimI = rim * uRim * (0.14 + 0.62 * spec + 0.28 * back + 0.25 * uHover * spot);\n" +
            "  col = mix(col, vec3(1.0), clamp(rimI, 0.0, 1.0));\n" +
            "  col += uGlow.rgb * uGlow.a * (rim * 0.9 + k * 0.35);\n" +
            "  float a = fill + sh * (1.0 - fill);\n" +
            "  vec3 rgb = col * (fill / max(a, 1e-4));\n" +
            "  gl_FragColor = vec4(rgb, a * uAlpha);\n" +
            "}";

    // ------------------------------------------------------------------ setup

    private static int compile(int type, String src)
    {
        int s = GL20.glCreateShader(type);
        GL20.glShaderSource(s, src);
        GL20.glCompileShader(s);
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE)
        {
            System.err.println("[LiquidGlass] compile error: " + GL20.glGetShaderInfoLog(s, 4096));
            return 0;
        }
        return s;
    }

    private static int link(String frag)
    {
        int v = compile(GL20.GL_VERTEX_SHADER, VERT);
        int f = compile(GL20.GL_FRAGMENT_SHADER, frag);
        if (v == 0 || f == 0) return 0;
        int p = GL20.glCreateProgram();
        GL20.glAttachShader(p, v);
        GL20.glAttachShader(p, f);
        GL20.glLinkProgram(p);
        GL20.glDeleteShader(v);
        GL20.glDeleteShader(f);
        if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
        {
            System.err.println("[LiquidGlass] link error: " + GL20.glGetProgramInfoLog(p, 4096));
            return 0;
        }
        return p;
    }

    private static void init()
    {
        inited = true;
        try
        {
            if (!OpenGlHelper.shadersSupported) { failed = true; return; }
            blurProgram = link(BLUR_FRAG);
            glassProgram = link(GLASS_FRAG);
            if (blurProgram == 0 || glassProgram == 0) { failed = true; return; }
            bTex = GL20.glGetUniformLocation(blurProgram, "uTex");
            bDir = GL20.glGetUniformLocation(blurProgram, "uDir");
            bScale = GL20.glGetUniformLocation(blurProgram, "uScale");
            gBack = u("uBack"); gScreen = u("uScreen"); gHalf = u("uHalf"); gRadius = u("uRadius");
            gTint = u("uTint"); gAlpha = u("uAlpha"); gRefract = u("uRefract"); gEdge = u("uEdge");
            gPx = u("uPx"); gMouse = u("uMouse"); gHover = u("uHover"); gShadow = u("uShadow");
            gHasBack = u("uHasBack"); gGlow = u("uGlow"); gRim = u("uRim"); gUvScale = u("uUvScale");
            gFrost = u("uFrost");
        }
        catch (Throwable t)
        {
            t.printStackTrace();
            failed = true;
        }
    }

    private static int u(String name) { return GL20.glGetUniformLocation(glassProgram, name); }

    public static boolean isSupported()
    {
        if (!inited) init();
        return !failed;
    }

    // --------------------------------------------------------------- backdrop

    /** True when the last {@link #captureBackdrop()} produced a usable blurred copy. */
    public static boolean hasBackdrop() { return backdropReady && fbB != null; }

    /** Copies and blurs what has been drawn so far. Call after the background, before glass. */
    public static void captureBackdrop()
    {
        backdropReady = false;
        if (!isSupported() || !OpenGlHelper.isFramebufferEnabled()) return;
        if (client.Nelian.gui.UiPrefs.noGlass() || client.Nelian.gui.UiPrefs.blur() <= 0.0F) return;
        // Over the menu panorama an OptiFine shader pack turns the blurred copy into flat grey; glass then draws without it.
        if (net.minecraft.src.Config.isShaders() && Minecraft.getMinecraft().theWorld == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer main = mc.getFramebuffer();
        if (main == null) return;
        int w = Math.max(1, mc.displayWidth / DOWNSCALE);
        int h = Math.max(1, mc.displayHeight / DOWNSCALE);
        try
        {
            if (fbA == null || fbA.framebufferWidth != w || fbA.framebufferHeight != h)
            {
                if (fbA != null) { fbA.deleteFramebuffer(); fbB.deleteFramebuffer(); }
                fbA = new Framebuffer(w, h, false);
                fbB = new Framebuffer(w, h, false);
                fbA.setFramebufferFilter(GL11.GL_LINEAR);
                fbB.setFramebufferFilter(GL11.GL_LINEAR);
            }

            int prevTex = GlStateManager.getBoundTexture();
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.enableTexture2D();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

            GL20.glUseProgram(blurProgram);
            GL20.glUniform1i(bTex, 0);

            float mainU = main.framebufferWidth / (float) main.framebufferTextureWidth;
            float mainV = main.framebufferHeight / (float) main.framebufferTextureHeight;
            float aU = fbA.framebufferWidth / (float) fbA.framebufferTextureWidth;
            float aV = fbA.framebufferHeight / (float) fbA.framebufferTextureHeight;
            float tx = 1.0F / fbA.framebufferTextureWidth;
            float ty = 1.0F / fbA.framebufferTextureHeight;
            float mx = 1.0F / main.framebufferTextureWidth;
            float my = 1.0F / main.framebufferTextureHeight;

            pass(main.framebufferTexture, fbA, mainU, mainV, mx * 2.0F, 0.0F);
            pass(fbA.framebufferTexture, fbB, aU, aV, 0.0F, ty * 1.6F);
            pass(fbB.framebufferTexture, fbA, aU, aV, tx * 3.0F, 0.0F);
            pass(fbA.framebufferTexture, fbB, aU, aV, 0.0F, ty * 3.0F);

            GL20.glUseProgram(0);
            main.bindFramebuffer(true);
            GlStateManager.bindTexture(prevTex);
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            backdropReady = true;
        }
        catch (Throwable t)
        {
            t.printStackTrace();
            failed = true;
            GL20.glUseProgram(0);
            main.bindFramebuffer(true);
        }
    }

    private static void pass(int srcTex, Framebuffer dst, float uMax, float vMax, float dx, float dy)
    {
        dst.bindFramebuffer(true);
        GlStateManager.bindTexture(srcTex);
        GL20.glUniform2f(bDir, dx, dy);
        GL20.glUniform2f(bScale, uMax, vMax);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0.0F, 0.0F); GL11.glVertex2f(-1.0F, -1.0F);
        GL11.glTexCoord2f(1.0F, 0.0F); GL11.glVertex2f(1.0F, -1.0F);
        GL11.glTexCoord2f(1.0F, 1.0F); GL11.glVertex2f(1.0F, 1.0F);
        GL11.glTexCoord2f(0.0F, 1.0F); GL11.glVertex2f(-1.0F, 1.0F);
        GL11.glEnd();
    }

    // ------------------------------------------------------------------- draw

    public static void draw(float x, float y, float w, float h, float radius, GlassStyle s)
    {
        if (w <= 0.0F || h <= 0.0F || s.alpha <= 0.003F) return;
        radius = Math.max(0.0F, Math.min(radius, Math.min(w, h) / 2.0F));
        if (client.Nelian.gui.UiPrefs.noGlass())
        {
            flat(x, y, w, h, radius, s);
            return;
        }
        if (!isSupported())
        {
            fallback(x, y, w, h, radius, s);
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        float pad = s.shadow * 2.6F + 2.0F;
        float hw = w / 2.0F, hh = h / 2.0F;

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
        GlStateManager.disableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        int prevTex = GlStateManager.getBoundTexture();
        boolean hasBack = backdropReady && fbB != null;
        if (hasBack) GlStateManager.bindTexture(fbB.framebufferTexture);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        GL20.glUseProgram(glassProgram);
        GL20.glUniform1i(gBack, 0);
        GL20.glUniform2f(gScreen, mc.displayWidth, mc.displayHeight);
        if (hasBack)
        {
            GL20.glUniform2f(gUvScale, fbB.framebufferWidth / (float) fbB.framebufferTextureWidth,
                    fbB.framebufferHeight / (float) fbB.framebufferTextureHeight);
        }
        else
        {
            GL20.glUniform2f(gUvScale, 1.0F, 1.0F);
        }
        GL20.glUniform2f(gHalf, hw, hh);
        GL20.glUniform1f(gRadius, radius);
        col4(gTint, client.Nelian.gui.UiPrefs.surface(s.tint));
        GL20.glUniform1f(gAlpha, Math.min(1.0F, s.alpha));
        GL20.glUniform1f(gRefract, s.refraction);
        GL20.glUniform1f(gEdge, Math.max(1.0F, Math.min(s.edge, Math.min(hw, hh))));
        GL20.glUniform2f(gMouse, s.mouseX - (x + hw), s.mouseY - (y + hh));
        GL20.glUniform1f(gHover, s.hover);
        GL20.glUniform1f(gShadow, s.shadow);
        GL20.glUniform1f(gHasBack, hasBack ? 1.0F : 0.0F);
        col4(gGlow, s.glow);
        GL20.glUniform1f(gRim, s.rim);
        GL20.glUniform1f(gFrost, s.frost);

        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(-hw - pad, -hh - pad); GL11.glVertex2f(x - pad, y - pad);
        GL11.glTexCoord2f(-hw - pad, hh + pad); GL11.glVertex2f(x - pad, y + h + pad);
        GL11.glTexCoord2f(hw + pad, hh + pad); GL11.glVertex2f(x + w + pad, y + h + pad);
        GL11.glTexCoord2f(hw + pad, -hh - pad); GL11.glVertex2f(x + w + pad, y - pad);
        GL11.glEnd();

        GL20.glUseProgram(0);
        GlStateManager.bindTexture(prevTex);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.enableAlpha();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** "Remove Glassmorphism": plain rounded rect, no refraction, rim, shadow or backdrop. */
    private static void flat(float x, float y, float w, float h, float r, GlassStyle s)
    {
        int c = client.Nelian.gui.UiPrefs.surface(s.tint);
        int a = c >>> 24;
        int rgb = c & 0xFFFFFF;
        boolean dark = Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255)) <= 0x40;
        // big windows stay readable over the world; small dark tints (sidebars, wells) keep their alpha
        if (dark && a >= 0x60) a = Math.max(a, 0xA8);
        a = Math.round(a * Math.min(1.0F, s.alpha));
        if (a <= 0) return;
        int col = (a << 24) | rgb;
        ShaderRect.draw(x, y, w, h, r, r, col, col, 0, 0.0F, 0.0F);
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void fallback(float x, float y, float w, float h, float r, GlassStyle s)
    {
        int fa = Math.round(Math.max(170, s.tint >>> 24 & 255) * Math.min(1.0F, s.alpha));
        if (fa <= 0) return;
        int top = (fa << 24) | lighten(s.tint & 0xFFFFFF, 0.08F + s.frost);
        int bot = (fa << 24) | (s.tint & 0xFFFFFF);
        int border = (Math.round(70 * Math.min(1.0F, s.rim) * s.alpha) << 24) | 0xFFFFFF;
        ShaderRect.draw(x, y, w, h, r, r, top, bot, border, 1.0F, s.shadow, s.hover, s.mouseX - (x + w / 2.0F),
                s.mouseY - (y + h / 2.0F), 0.0F);
    }

    private static int lighten(int rgb, float t)
    {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        r += Math.round((255 - r) * t);
        g += Math.round((255 - g) * t);
        b += Math.round((255 - b) * t);
        return (r << 16) | (g << 8) | b;
    }

    private static void col4(int loc, int c)
    {
        GL20.glUniform4f(loc, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24 & 255) / 255f);
    }
}

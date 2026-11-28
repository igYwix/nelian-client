package client.Nelian.Render;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.shader.ShaderProgram;
import client.Nelian.Render.shader.ShaderUniforms;
import client.Nelian.mods.TimeChanger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.src.Config;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;


public final class SkyRenderer
{
    public static final String[] STYLE_NAMES = {
            "Vaporwave", "Nebula", "Aurora", "Dusk", "Storm", "Galaxy", "Clouds", "Eclipse", "Planet" };

    /** What the four colour slots mean in each sky (same order as Zenith, Horizon, Sun, Accent). */
    public static final String[][] COLOR_NAMES = {
            { "Sky", "Horizon", "Sun", "Neon Line" },
            { "Space", "Horizon", "Sun / Moon", "Nebula" },
            { "Sky", "Horizon", "Sun / Moon", "Aurora" },
            { "Sky", "Horizon", "Sun", "Clouds" },
            { "Sky", "Horizon", "Lightning", "Clouds" },
            { "Space", "Horizon", "Sun / Moon", "Galaxy" },
            { "Sky", "Horizon", "Sun", "Clouds" },
            { "Sky", "Horizon", "Corona", "Horizon Glow" },
            { "Sky", "Horizon", "Sun", "Planet" } };

    /** The three sliders each sky has (all 0-100). */
    public static final String[][] PARAM_NAMES = {
            { "Neon Glow", "Sun Stripes", "Star Density" },
            { "Nebula Density", "Swirl", "Star Density" },
            { "Aurora Intensity", "Curtain Height", "Star Density" },
            { "Cloud Bands", "Sun Glow", "Star Density" },
            { "Cloud Cover", "Lightning", "Wind Speed" },
            { "Band Brightness", "Band Tilt", "Star Density" },
            { "Cloud Cover", "Softness", "Wind Speed" },
            { "Corona Size", "Darkness", "Star Density" },
            { "Planet Size", "Ring Tilt", "Star Density" } };

    private static final int[][] COLORS = {
            { 0x2B0F54, 0xFF6EC7, 0xFFE066, 0x00E5FF },
            { 0x070B2A, 0x3A1C71, 0xFFF3C4, 0xB05CFF },
            { 0x04101F, 0x1B4D5C, 0xFFF3C4, 0x50FFBE },
            { 0x2D1B4E, 0xFF9A5A, 0xFFD9A0, 0xC86B8A },
            { 0x1E2630, 0x46505C, 0xDCE6FF, 0x2A3038 },
            { 0x03040C, 0x141A33, 0xFFF3C4, 0xFFD6A8 },
            { 0x3C7FD9, 0xB8D8F5, 0xFFF4D6, 0xFFFFFF },
            { 0x05060C, 0x2A1A3A, 0xFFF0D0, 0xFF7A3C },
            { 0x0E1530, 0x3E5A8C, 0xFFF0D8, 0xD9A26B } };

    private static final int[][] PARAMS = {
            { 70, 50, 55 }, { 65, 45, 90 }, { 80, 50, 70 }, { 50, 60, 35 }, { 75, 45, 50 },
            { 70, 35, 85 }, { 55, 50, 40 }, { 50, 75, 70 }, { 55, 40, 60 } };

    private static ShaderProgram program;
    private static boolean failed;
    private static double animPhase;
    private static long lastNanos;
    private static String lastLog = "";
    private static ShaderProgram previewProgram;
    private static boolean previewFailed;
    private static double previewPhase;
    private static long previewLast;

    private SkyRenderer() { }

    private static void log(String message)
    {
        if (!message.equals(lastLog))
        {
            lastLog = message;
            System.out.println("[NelianSky] " + message);
        }
    }

    public static void reset()
    {
        failed = false;
        program = null;
        previewFailed = false;
        previewProgram = null;
        lastLog = "";
    }

    /** Switches to another sky, keeping each sky's own colours and sliders. */
    public static void selectStyle(int style)
    {
        style = Math.max(0, Math.min(STYLE_NAMES.length - 1, style));
        if (style == Nelianoptions.skyStyle) return;
        java.util.Map<Integer, int[]> saved = readSaved();
        saved.put(Nelianoptions.skyStyle, current());
        int[] next = saved.get(style);
        load(style, next != null ? next : defaults(style));
        writeSaved(saved);
    }

    /** Puts the selected sky back to its designed look. */
    public static void resetStyle()
    {
        load(Nelianoptions.skyStyle, defaults(Nelianoptions.skyStyle));
    }

    /** Kept for old callers: selects the sky with its default look. */
    public static void applyPreset(int style)
    {
        style = Math.max(0, Math.min(STYLE_NAMES.length - 1, style));
        load(style, defaults(style));
    }

    private static int[] defaults(int style)
    {
        return new int[] { COLORS[style][0], COLORS[style][1], COLORS[style][2], COLORS[style][3],
                PARAMS[style][0], PARAMS[style][1], PARAMS[style][2] };
    }

    private static int[] current()
    {
        return new int[] { Nelianoptions.skyZenith, Nelianoptions.skyHorizon, Nelianoptions.skySun, Nelianoptions.skyAurora,
                Nelianoptions.skyParamA, Nelianoptions.skyParamB, Nelianoptions.skyParamC };
    }

    private static void load(int style, int[] v)
    {
        Nelianoptions.skyStyle = style;
        Nelianoptions.skyZenith = v[0] & 0xFFFFFF;
        Nelianoptions.skyHorizon = v[1] & 0xFFFFFF;
        Nelianoptions.skySun = v[2] & 0xFFFFFF;
        Nelianoptions.skyAurora = v[3] & 0xFFFFFF;
        Nelianoptions.skyParamA = Math.max(0, Math.min(100, v[4]));
        Nelianoptions.skyParamB = Math.max(0, Math.min(100, v[5]));
        Nelianoptions.skyParamC = Math.max(0, Math.min(100, v[6]));
    }

    private static java.util.Map<Integer, int[]> readSaved()
    {
        java.util.Map<Integer, int[]> map = new java.util.TreeMap<Integer, int[]>();
        String raw = Nelianoptions.skySaved;
        if (raw == null || raw.isEmpty()) return map;
        for (String entry : raw.split(";"))
        {
            try
            {
                int eq = entry.indexOf('=');
                if (eq < 0) continue;
                int style = Integer.parseInt(entry.substring(0, eq).trim());
                String[] parts = entry.substring(eq + 1).split(",");
                if (style < 0 || style >= STYLE_NAMES.length || parts.length != 7) continue;
                int[] v = new int[7];
                for (int i = 0; i < 7; i++) v[i] = Integer.parseInt(parts[i].trim());
                map.put(style, v);
            }
            catch (NumberFormatException ignored) { }
        }
        return map;
    }

    private static void writeSaved(java.util.Map<Integer, int[]> map)
    {
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<Integer, int[]> e : map.entrySet())
        {
            if (e.getKey() == Nelianoptions.skyStyle) continue;
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append('=');
            int[] v = e.getValue();
            for (int i = 0; i < v.length; i++) { if (i > 0) sb.append(','); sb.append(v[i]); }
        }
        Nelianoptions.skySaved = sb.toString();
    }

    public static boolean isActive()
    {
        return !failed && Nelianoptions.timeChangerEnabled && Nelianoptions.timeChangerAdvanced && !Config.isShaders();
    }

    public static boolean render(float partialTicks)
    {
        Minecraft mc = Minecraft.getMinecraft();

        if (!isActive())
        {
            if (Nelianoptions.timeChangerEnabled && Nelianoptions.timeChangerAdvanced)
            {
                log("INACTIVE -> failed=" + failed + " optifineShaders=" + Config.isShaders());
            }
            return false;
        }

        if (mc.theWorld == null || !mc.theWorld.provider.isSurfaceWorld())
        {
            log("skipped: not a surface world");
            return false;
        }

        // Cached state instead of six glIsEnabled/glGet queries (each one a driver sync) per frame.
        boolean depth = GlStateManager.isDepthEnabled();
        boolean blend = GlStateManager.isBlendEnabled();
        boolean alpha = GlStateManager.isAlphaEnabled();
        boolean cull = GlStateManager.isCullEnabled();
        boolean fog = GlStateManager.isFogEnabled();
        boolean drawn = false;

        try
        {
            if (program == null)
            {
                log("loading sky.frag / sky.vsh ...");
                program = new ShaderProgram("sky.frag", "sky.vsh");
                log("shader compiled + linked OK");
            }

            long now = System.nanoTime();
            double dt = lastNanos == 0L ? 0.0 : Math.min(0.1, (now - lastNanos) / 1.0E9);
            lastNanos = now;
            animPhase += dt * (Nelianoptions.skyCycleSpeed / 100.0);

            float[] sun = sunDirection(TimeChanger.apply(0L));

            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.disableFog();

            int id = program.getProgramId();
            program.bind();
            uploadUniforms(id, (float)animPhase, sun);

            drawCube(15.0F);
            drawn = true;
            log("drawing custom sky (style " + Nelianoptions.skyStyle + ")");
        }
        catch (Throwable throwable)
        {
            failed = true;
            log("FAILED -> " + throwable);
            throwable.printStackTrace();
        }
        finally
        {
            ShaderProgram.unbind();
            if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
            if (cull) GlStateManager.enableCull(); else GlStateManager.disableCull();
            if (fog) GlStateManager.enableFog(); else GlStateManager.disableFog();
            GlStateManager.depthMask(true);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }
        return drawn;
    }

    public static float[] fogColor()
    {
        float sunY = sunDirection(TimeChanger.apply(0L))[1];
        float day = smooth(-0.15F, 0.25F, sunY);
        float k = 0.35F + 0.65F * day;
        if (Nelianoptions.skyStyle == 4) k *= 1.0F - 0.35F * Nelianoptions.skyParamA / 100.0F;
        if (Nelianoptions.skyStyle == 7) k *= 1.0F - 0.6F * Nelianoptions.skyParamB / 100.0F;
        int c = Nelianoptions.skyHorizon;
        return new float[] { ((c >> 16) & 255) / 255.0F * k, ((c >> 8) & 255) / 255.0F * k, (c & 255) / 255.0F * k };
    }

    private static float[] sunDirection(double ticks)
    {

        double a = ((((ticks - 6000.0) % 24000.0) + 24000.0) % 24000.0) / 24000.0;
        double angle = a * Math.PI * 2.0;
        float x = (float)-Math.sin(angle), y = (float)Math.cos(angle), z = 0.2F;
        float len = (float)Math.sqrt(x * x + y * y + z * z);
        return new float[] { x / len, y / len, z / len };
    }

    private static float smooth(float e0, float e1, float x)
    {
        float t = Math.max(0.0F, Math.min(1.0F, (x - e0) / (e1 - e0)));
        return t * t * (3.0F - 2.0F * t);
    }

    private static void rgb(int program, String name, int color)
    {
        GL20.glUniform3f(GL20.glGetUniformLocation(program, name),
                ((color >> 16) & 255) / 255.0F, ((color >> 8) & 255) / 255.0F, (color & 255) / 255.0F);
    }

    private static void uploadUniforms(int id, float time, float[] sun)
    {
        ShaderUniforms.uniform1f(id, "u_time", time);
        GL20.glUniform3f(GL20.glGetUniformLocation(id, "u_sunDir"), sun[0], sun[1], sun[2]);
        rgb(id, "u_zenith", Nelianoptions.skyZenith);
        rgb(id, "u_horizon", Nelianoptions.skyHorizon);
        rgb(id, "u_sun", Nelianoptions.skySun);
        rgb(id, "u_aurora", Nelianoptions.skyAurora);
        GL20.glUniform3f(GL20.glGetUniformLocation(id, "u_p"),
                Nelianoptions.skyParamA / 100.0F, Nelianoptions.skyParamB / 100.0F, Nelianoptions.skyParamC / 100.0F);
        ShaderUniforms.uniform1f(id, "u_style", (float)Nelianoptions.skyStyle);
    }

 
    public static void drawPreview(int x, int y, int w, int h)
    {
        if (previewFailed)
        {
            drawFallback(x, y, w, h);
            return;
        }

        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean drawn = false;

        try
        {
            if (previewProgram == null) previewProgram = new ShaderProgram("sky.frag", "sky_preview.vsh");

            long now = System.nanoTime();
            double dt = previewLast == 0L ? 0.0 : Math.min(0.1, (now - previewLast) / 1.0E9);
            previewLast = now;
            previewPhase += dt * (Nelianoptions.skyCycleSpeed / 100.0);

            GlStateManager.disableBlend();
            GlStateManager.disableDepth();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();

            int id = previewProgram.getProgramId();
            previewProgram.bind();
            uploadUniforms(id, (float)previewPhase, sunDirection(Nelianoptions.timeChangerTime));
            ShaderUniforms.uniform1f(id, "u_aspect", (float)w / (float)h);

            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(0.0F, 1.0F); GL11.glVertex2f(x, y);
            GL11.glTexCoord2f(1.0F, 1.0F); GL11.glVertex2f(x + w, y);
            GL11.glTexCoord2f(1.0F, 0.0F); GL11.glVertex2f(x + w, y + h);
            GL11.glTexCoord2f(0.0F, 0.0F); GL11.glVertex2f(x, y + h);
            GL11.glEnd();
            drawn = true;
        }
        catch (Throwable throwable)
        {
            previewFailed = true;
            previewProgram = null;
            log("preview FAILED -> " + throwable);
            throwable.printStackTrace();
        }
        finally
        {
            ShaderProgram.unbind();
            if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
            if (cull) GlStateManager.enableCull(); else GlStateManager.disableCull();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }

        if (!drawn) drawFallback(x, y, w, h);
    }

    private static void drawFallback(int x, int y, int w, int h)
    {
        int top = Nelianoptions.skyZenith, bottom = Nelianoptions.skyHorizon;
        for (int i = 0; i < h; i += 2)
        {
            float t = (float)i / (float)h;
            int r = (int)(((top >> 16) & 255) * (1.0F - t) + ((bottom >> 16) & 255) * t);
            int g = (int)(((top >> 8) & 255) * (1.0F - t) + ((bottom >> 8) & 255) * t);
            int b = (int)((top & 255) * (1.0F - t) + (bottom & 255) * t);
            Gui.drawRect(x, y + i, x + w, Math.min(y + i + 2, y + h), 0xFF000000 | (r << 16) | (g << 8) | b);
        }
    }

    
    private static void drawCube(float s)
    {
        float[] cb = { -1.0F, 1.0F, 1.0F, -1.0F };
        float[] cc = { -1.0F, -1.0F, 1.0F, 1.0F };
        GL11.glBegin(GL11.GL_QUADS);
        for (int axis = 0; axis < 3; axis++)
        {
            for (int sign = -1; sign <= 1; sign += 2)
            {
                for (int i = 0; i < 4; i++)
                {
                    float[] v = new float[3];
                    v[axis] = sign * s;
                    v[(axis + 1) % 3] = cb[i] * s;
                    v[(axis + 2) % 3] = cc[i] * s;
                    GL11.glVertex3f(v[0], v[1], v[2]);
                }
            }
        }
        GL11.glEnd();
    }
}
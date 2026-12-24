package client.Nelian.Render;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.font.SmoothFont;
import client.Nelian.gui.UiPrefs;
import client.Nelian.mods.NickHider;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.src.Config;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * Batched name tags (part of Fast Text, mod 55). Vanilla draws every label on its own: matrix
 * push/rotate/scale, a handful of state changes, a background draw and two or three text draws,
 * so a lobby with a few hundred holograms costs thousands of GL calls a frame.
 *
 * While the entities of a frame render, {@link NametagRenderer#renderWorld} queues its label here
 * instead ({@link #add}). After the translucent blocks {@link #flush} draws all of them at once:
 * backgrounds, then the faint see-through text, then the normal text (shadow first) and badges,
 * each pass one draw per texture. The billboard rotation is the same for every label, so the
 * vertices are rotated on the CPU and written straight into vertex arrays.
 *
 * The glyph layout of a string (quads, colours, textures in string space) is captured from
 * FontRenderer once ({@link FontRenderer#captureString}) and reused while the string, the font
 * and the shadow option stay the same. Everything else matches the per-label path: the same
 * layout, colours, lightmap (per label), HUD-style background (same SDF as ShaderRect).
 * Sneaking players, shader packs and Fast Text off keep the per-label path.
 *
 * Why after the translucent blocks: water does not write depth but tests against it, so labels drawn
 * before it cut glyph-shaped holes into the water behind them while their background went under the
 * water. Labels on the per-label path wait for the same moment through {@link #defer} (not with a
 * shader pack, whose entity program they need).
 */
public final class NametagBatch {

    private NametagBatch() { }

    // ------------------------------------------------------------------ string layouts

    /** Glyph quads and lines of one string pass, in string space. */
    static final class Part implements FontRenderer.LabelSink {
        int[] tex = new int[32];
        float[] q = new float[32 * 10];
        int[] col = new int[32];
        int n;
        float[] line = new float[0];
        int[] lineCol = new int[0];
        int lines;

        public void glyph(int glTexture, float xTopLeft, float xBottomLeft, float xTopRight, float xBottomRight, float yTop, float yBottom,
                          float u0, float v0, float u1, float v1, int argb) {
            if (n == tex.length) {
                tex = java.util.Arrays.copyOf(tex, n * 2);
                col = java.util.Arrays.copyOf(col, n * 2);
                q = java.util.Arrays.copyOf(q, n * 20);
            }
            int o = n * 10;
            q[o] = xTopLeft; q[o + 1] = xBottomLeft; q[o + 2] = xTopRight; q[o + 3] = xBottomRight;
            q[o + 4] = yTop; q[o + 5] = yBottom; q[o + 6] = u0; q[o + 7] = v0; q[o + 8] = u1; q[o + 9] = v1;
            tex[n] = glTexture;
            col[n] = argb;
            n++;
        }

        public void line(float x0, float y0, float x1, float y1, int argb) {
            if (lines == lineCol.length) {
                lineCol = java.util.Arrays.copyOf(lineCol, Math.max(4, lines * 2));
                line = java.util.Arrays.copyOf(line, Math.max(16, lines * 8));
            }
            int o = lines * 4;
            line[o] = x0; line[o + 1] = y0; line[o + 2] = x1; line[o + 3] = y1;
            lineCol[lines++] = argb;
        }
    }

    static final class Layout {
        Part faint, shadow, main;
        long lastUsed;
    }

    private static final Map<String, Layout> LAYOUTS = new HashMap<String, Layout>();
    private static final Map<String, Integer> WIDTHS = new HashMap<String, Integer>();
    private static final int MAX_ENTRIES = 4096;
    private static long lastSweep;
    // what the cached layouts were built with
    private static FontRenderer stampFont;
    private static boolean stampSmooth, stampUnicode, stampShadow;
    private static int stampReload = -1, stampPages = -1;

    private static void checkStamp(FontRenderer fr) {
        boolean smooth = fr.isSmooth(), unicode = fr.getUnicodeFlag(), shadow = Nelianoptions.nametagTextShadow;
        if (fr != stampFont || smooth != stampSmooth || unicode != stampUnicode || shadow != stampShadow
                || FontRenderer.layoutGeneration != stampReload || SmoothFont.generation() != stampPages) {
            LAYOUTS.clear();
            WIDTHS.clear();
            stampFont = fr;
            stampSmooth = smooth;
            stampUnicode = unicode;
            stampShadow = shadow;
            stampReload = FontRenderer.layoutGeneration;
            stampPages = SmoothFont.generation();
        }
    }

    /** {@code fr.getStringWidth(str)}, remembered per string (labels ask for it every frame). */
    public static int width(FontRenderer fr, String str) {
        checkStamp(fr);
        String key = NickHider.apply(str);
        Integer w = WIDTHS.get(key);
        if (w == null) {
            if (WIDTHS.size() >= MAX_ENTRIES) WIDTHS.clear();
            w = Integer.valueOf(fr.getStringWidth(str));
            WIDTHS.put(key, w);
        }
        return w.intValue();
    }

    private static Layout layout(FontRenderer fr, String str, long now) {
        checkStamp(fr);
        String key = NickHider.apply(str);
        boolean random = key.indexOf('§') >= 0 && hasObfuscated(key); // changes every frame: never kept
        Layout l = random ? null : LAYOUTS.get(key);
        if (l == null) {
            l = new Layout();
            l.faint = new Part();
            fr.captureString(str, 0.0F, 0.0F, NametagRenderer.TEXT_FAINT, false, l.faint);
            if (Nelianoptions.nametagTextShadow) {
                l.shadow = new Part();
                float o = fr.shadowOffset();
                fr.captureString(str, o, o, 0xFFFFFFFF, true, l.shadow);
            }
            l.main = new Part();
            fr.captureString(str, 0.0F, 0.0F, 0xFFFFFFFF, false, l.main);
            if (!random) {
                if (LAYOUTS.size() >= MAX_ENTRIES) LAYOUTS.clear();
                LAYOUTS.put(key, l);
            }
        }
        l.lastUsed = now;
        return l;
    }

    private static boolean hasObfuscated(String s) {
        for (int i = 0, n = s.length() - 1; i < n; i++) {
            if (s.charAt(i) == '§') {
                char c = s.charAt(i + 1);
                if (c == 'k' || c == 'K') return true;
            }
        }
        return false;
    }

    private static void sweep(long now) {
        if (now - lastSweep < 1_000_000_000L) return;
        lastSweep = now;
        for (Iterator<Layout> it = LAYOUTS.values().iterator(); it.hasNext(); ) {
            if (now - it.next().lastUsed > 5_000_000_000L) it.remove();
        }
    }

    // ------------------------------------------------------------------ queue

    /** Off with -Dnelian.noTagBatch=true (A/B measurements). */
    private static final boolean DISABLED = Boolean.getBoolean("nelian.noTagBatch");
    private static boolean collecting;
    private static int count;

    /** A label of the per-label path, with the lightmap coordinate it has to be drawn with. */
    private static final class Deferred {
        final Runnable draw;
        final float lightX, lightY;

        Deferred(Runnable draw, float lightX, float lightY) {
            this.draw = draw;
            this.lightX = lightX;
            this.lightY = lightY;
        }
    }

    private static boolean deferring;
    private static final List<Deferred> DEFERRED = new ArrayList<Deferred>();
    private static float[] ax = new float[64], ay = new float[64], az = new float[64], lift = new float[64];
    private static float[] lmx = new float[64], lmy = new float[64], textX = new float[64], left = new float[64], cw = new float[64];
    private static boolean[] badge = new boolean[64];
    private static Layout[] layouts = new Layout[64];

    /** Start of the entity pass: labels are queued from now on, if the batch can draw them. */
    public static void begin() {
        count = 0;
        DEFERRED.clear();
        deferring = !Config.isShaders();
        collecting = Nelianoptions.fastTextEnabled && !DISABLED && !Config.isShaders()
                && (Nelianoptions.nametagBackground != NametagRenderer.STYLE_HUD || BgShader.ok());
    }

    /** End of the entity pass: labels drawn from now on (inventory, previews) are drawn directly. */
    public static void end() {
        collecting = false;
        deferring = false;
    }

    /**
     * Per-label path: keeps {@code draw} for {@link #flush} and returns true inside the world's entity
     * pass; otherwise returns false and the caller draws the label itself.
     */
    public static boolean defer(Runnable draw) {
        if (!deferring) return false;
        DEFERRED.add(new Deferred(draw, OpenGlHelper.lastBrightnessX, OpenGlHelper.lastBrightnessY));
        return true;
    }

    /** True when labels of this frame wait for {@link #flush}. */
    public static boolean pending() {
        return count > 0 || !DEFERRED.isEmpty();
    }

    /** True while labels can be queued (inside the world's entity pass). */
    public static boolean collecting() {
        return collecting;
    }

    /**
     * Queues one label. {@code x, y, z} is the label anchor in render space (vanilla's translate),
     * {@code liftY} the label-space lift, {@code textXIn} the text origin, {@code leftIn} and
     * {@code width} the content box (text plus badge), all as the per-label path computes them.
     */
    static void add(FontRenderer fr, String str, float x, float y, float z, float liftY,
                    float textXIn, float leftIn, float width, boolean hasBadge) {
        if (count == ax.length) grow();
        int i = count++;
        ax[i] = x; ay[i] = y; az[i] = z; lift[i] = liftY;
        textX[i] = textXIn; left[i] = leftIn; cw[i] = width;
        badge[i] = hasBadge;
        lmx[i] = OpenGlHelper.lastBrightnessX;
        lmy[i] = OpenGlHelper.lastBrightnessY;
        layouts[i] = layout(fr, str, System.nanoTime());
    }

    private static void grow() {
        int n = ax.length * 2;
        ax = java.util.Arrays.copyOf(ax, n); ay = java.util.Arrays.copyOf(ay, n); az = java.util.Arrays.copyOf(az, n);
        lift = java.util.Arrays.copyOf(lift, n); lmx = java.util.Arrays.copyOf(lmx, n); lmy = java.util.Arrays.copyOf(lmy, n);
        textX = java.util.Arrays.copyOf(textX, n); left = java.util.Arrays.copyOf(left, n); cw = java.util.Arrays.copyOf(cw, n);
        badge = java.util.Arrays.copyOf(badge, n);
        layouts = java.util.Arrays.copyOf(layouts, n);
    }

    // ------------------------------------------------------------------ vertex data

    private static float[] pos = new float[4096 * 3], uv = new float[4096 * 2], lm = new float[4096 * 2];
    private static int[] rgba = new int[4096];
    private static int v; // vertices written
    private static FloatBuffer posBuf, uvBuf, lmBuf;
    private static ByteBuffer colBytes;
    private static IntBuffer colBuf;
    private static final boolean LITTLE = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;

    // billboard basis of this frame (label x and y axes, scale included)
    private static float rx, ry, rz, ux, uy, uz;

    private static void ensure(int more) {
        int need = v + more;
        if (need <= rgba.length) return;
        int n = Math.max(need, rgba.length * 2);
        pos = java.util.Arrays.copyOf(pos, n * 3);
        uv = java.util.Arrays.copyOf(uv, n * 2);
        lm = java.util.Arrays.copyOf(lm, n * 2);
        rgba = java.util.Arrays.copyOf(rgba, n);
    }

    private static int glColor(int argb) {
        int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        return LITTLE ? a << 24 | b << 16 | g << 8 | r : r << 24 | g << 16 | b << 8 | a;
    }

    private static void vertex(int i, float lx, float ly, float u, float w, float l1, float l2, int c) {
        float yy = ly + lift[i];
        int p = v * 3;
        pos[p] = ax[i] + rx * lx + ux * yy;
        pos[p + 1] = ay[i] + ry * lx + uy * yy;
        pos[p + 2] = az[i] + rz * lx + uz * yy;
        int t = v * 2;
        uv[t] = u; uv[t + 1] = w;
        lm[t] = l1; lm[t + 1] = l2;
        rgba[v] = c;
        v++;
    }

    /** Quads of {@code part} that use {@code texture}, for label {@code i}. */
    private static void emitGlyphs(int i, Part part, int texture) {
        if (part == null) return;
        float dx = textX[i], l1 = lmx[i], l2 = lmy[i];
        float[] q = part.q;
        ensure(part.n * 4);
        for (int k = 0; k < part.n; k++) {
            if (part.tex[k] != texture) continue;
            int o = k * 10;
            int c = glColor(part.col[k]);
            // same corner order as FontRenderer's batch: TL, BL, BR, TR
            vertex(i, q[o] + dx, q[o + 4], q[o + 6], q[o + 7], l1, l2, c);
            vertex(i, q[o + 1] + dx, q[o + 5], q[o + 6], q[o + 9], l1, l2, c);
            vertex(i, q[o + 3] + dx, q[o + 5], q[o + 8], q[o + 9], l1, l2, c);
            vertex(i, q[o + 2] + dx, q[o + 4], q[o + 8], q[o + 7], l1, l2, c);
        }
    }

    private static void emitLines(int i, Part part) {
        if (part == null || part.lines == 0) return;
        float dx = textX[i], l1 = lmx[i], l2 = lmy[i];
        ensure(part.lines * 4);
        for (int k = 0; k < part.lines; k++) {
            int o = k * 4;
            int c = glColor(part.lineCol[k]);
            float x0 = part.line[o] + dx, y0 = part.line[o + 1], x1 = part.line[o + 2] + dx, y1 = part.line[o + 3];
            vertex(i, x0, y0, 0, 0, l1, l2, c);
            vertex(i, x0, y1, 0, 0, l1, l2, c);
            vertex(i, x1, y1, 0, 0, l1, l2, c);
            vertex(i, x1, y0, 0, 0, l1, l2, c);
        }
    }

    private static int[] textures = new int[8];
    private static int textureCount;

    private static void collectTextures(Part part) {
        if (part == null) return;
        outer:
        for (int k = 0; k < part.n; k++) {
            int t = part.tex[k];
            for (int j = 0; j < textureCount; j++) if (textures[j] == t) continue outer;
            if (textureCount == textures.length) textures = java.util.Arrays.copyOf(textures, textureCount * 2);
            textures[textureCount++] = t;
        }
    }

    // draw ranges: start, count, texture (-1 = untextured)
    private static int[] ranges = new int[48];
    private static int rangeCount;

    private static void range(int start, int texture) {
        if (v == start) return;
        if (rangeCount * 3 + 3 > ranges.length) ranges = java.util.Arrays.copyOf(ranges, ranges.length * 2);
        ranges[rangeCount * 3] = start;
        ranges[rangeCount * 3 + 1] = v - start;
        ranges[rangeCount * 3 + 2] = texture;
        rangeCount++;
    }

    // ------------------------------------------------------------------ flush

    /** Draws every waiting label. Expects the state of the entity pass (lightmap and fog on). */
    public static void flush(RenderManager rm) {
        end();
        flushBatch(rm);
        if (DEFERRED.isEmpty()) return;
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        for (int i = 0; i < DEFERRED.size(); i++) {
            Deferred d = DEFERRED.get(i);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, d.lightX, d.lightY);
            d.draw.run();
        }
        DEFERRED.clear();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
    }

    // draw order of this frame's labels
    private static long[] sortKeys = new long[64];
    private static int[] order = new int[64];

    /** Farthest label first, so the text needs no depth writes to keep nearer labels on top. */
    private static void sortFarToNear(int n) {
        if (sortKeys.length < n) {
            sortKeys = new long[ax.length];
            order = new int[ax.length];
        }
        for (int i = 0; i < n; i++) {
            float d = ax[i] * ax[i] + ay[i] * ay[i] + az[i] * az[i]; // never negative: its bits sort like the value
            sortKeys[i] = (long) Float.floatToRawIntBits(d) << 32 | i;
        }
        java.util.Arrays.sort(sortKeys, 0, n);
        for (int k = 0; k < n; k++) order[k] = (int) sortKeys[n - 1 - k];
    }

    private static void flushBatch(RenderManager rm) {
        if (count == 0) return;
        int n = count;
        count = 0;
        long now = System.nanoTime();
        sweep(now);
        sortFarToNear(n);

        float viewY = rm.playerViewY, viewX = rm.playerViewX;
        if (FreeLookRenderer.isActive()) {
            viewY = FreeLookRenderer.getCameraYaw();
            viewX = FreeLookRenderer.getCameraPitch();
        }
        // label space -> render space: Ry(-viewY) * Rx(viewX) * scale(-s, -s, s), as in renderWorld
        double b = Math.toRadians(-viewY), a = Math.toRadians(viewX);
        float s = -NametagRenderer.BASE_SCALE * Nelianoptions.nametagScale;
        float sb = (float) Math.sin(b), cb = (float) Math.cos(b), sa = (float) Math.sin(a), ca = (float) Math.cos(a);
        rx = cb * s; ry = 0.0F; rz = -sb * s;
        ux = sa * sb * s; uy = ca * s; uz = sa * cb * s;

        boolean seeThrough = Nelianoptions.nametagThroughWalls;
        int style = Nelianoptions.nametagBackground;
        int fill = NametagRenderer.fillColor();
        boolean bg = style != NametagRenderer.STYLE_NONE && (fill >>> 24) != 0;
        v = 0;
        rangeCount = 0;

        // 1. backgrounds
        int bgStart = v;
        if (bg) {
            ensure(n * 4);
            if (style == NametagRenderer.STYLE_VANILLA) {
                int c = glColor(fill);
                for (int k = 0; k < n; k++) {
                    int i = order[k];
                    float l = left[i], r = l + cw[i];
                    vertex(i, l - 1.0F, -1.0F, 0, 0, lmx[i], lmy[i], c);
                    vertex(i, l - 1.0F, 8.0F, 0, 0, lmx[i], lmy[i], c);
                    vertex(i, r + 1.0F, 8.0F, 0, 0, lmx[i], lmy[i], c);
                    vertex(i, r + 1.0F, -1.0F, 0, 0, lmx[i], lmy[i], c);
                }
            } else {
                // HUD style: the SDF shader gets the position inside the box (texcoord 0) and its half size (texcoord 1)
                float pad = 2.0F;
                for (int k = 0; k < n; k++) {
                    int i = order[k];
                    float bx = left[i] - NametagRenderer.HUD_PAD_X, by = -NametagRenderer.HUD_PAD_Y;
                    float bw = cw[i] + NametagRenderer.HUD_PAD_X * 2, bh = 7.0F + NametagRenderer.HUD_PAD_Y * 2;
                    float hw = bw / 2.0F, hh = bh / 2.0F;
                    vertex(i, bx - pad, by - pad, -hw - pad, -hh - pad, hw, hh, -1);
                    vertex(i, bx - pad, by + bh + pad, -hw - pad, hh + pad, hw, hh, -1);
                    vertex(i, bx + bw + pad, by + bh + pad, hw + pad, hh + pad, hw, hh, -1);
                    vertex(i, bx + bw + pad, by - pad, hw + pad, -hh - pad, hw, hh, -1);
                }
            }
        }
        int bgCount = v - bgStart;

        // textures used this frame (usually one)
        textureCount = 0;
        for (int k = 0; k < n; k++) {
            int i = order[k];
            Layout l = layouts[i];
            collectTextures(l.main);
            collectTextures(l.shadow);
            if (seeThrough) collectTextures(l.faint);
        }

        // 2. faint see-through text, 3. normal text (shadow before main, per label)
        int faintFrom = rangeCount;
        if (seeThrough) {
            for (int t = 0; t < textureCount; t++) {
                int start = v;
                for (int k = 0; k < n; k++) emitGlyphs(order[k], layouts[order[k]].faint, textures[t]);
                range(start, textures[t]);
            }
            int start = v;
            for (int k = 0; k < n; k++) emitLines(order[k], layouts[order[k]].faint);
            range(start, -1);
        }
        int normalFrom = rangeCount;
        for (int t = 0; t < textureCount; t++) {
            int start = v;
            for (int k = 0; k < n; k++) {
                int i = order[k];
                emitGlyphs(i, layouts[i].shadow, textures[t]);
                emitGlyphs(i, layouts[i].main, textures[t]);
            }
            range(start, textures[t]);
        }
        int start = v;
        for (int k = 0; k < n; k++) {
            int i = order[k];
            emitLines(i, layouts[i].shadow);
            emitLines(i, layouts[i].main);
        }
        range(start, -1);

        // 4. badges
        int badgeStart = v;
        int white = glColor(0xFFFFFFFF);
        for (int k = 0; k < n; k++) {
            int i = order[k];
            if (!badge[i]) continue;
            ensure(4);
            float l = left[i];
            vertex(i, l, -1.0F, 0, 0, lmx[i], lmy[i], white);
            vertex(i, l, 8.0F, 0, 1, lmx[i], lmy[i], white);
            vertex(i, l + 9.0F, 8.0F, 1, 1, lmx[i], lmy[i], white);
            vertex(i, l + 9.0F, -1.0F, 1, 0, lmx[i], lmy[i], white);
        }
        int badgeCount = v - badgeStart;

        for (int i = 0; i < n; i++) layouts[i] = null;
        upload();
        draw(rm, seeThrough, style, fill, bgStart, bgCount, faintFrom, normalFrom, badgeStart, badgeCount);
    }

    private static void upload() {
        if (posBuf == null || posBuf.capacity() < v * 3) {
            int cap = Math.max(v, 4096) * 2;
            posBuf = BufferUtils.createFloatBuffer(cap * 3);
            uvBuf = BufferUtils.createFloatBuffer(cap * 2);
            lmBuf = BufferUtils.createFloatBuffer(cap * 2);
            colBytes = BufferUtils.createByteBuffer(cap * 4);
            colBuf = colBytes.asIntBuffer();
        }
        posBuf.clear(); posBuf.put(pos, 0, v * 3); posBuf.flip();
        uvBuf.clear(); uvBuf.put(uv, 0, v * 2); uvBuf.flip();
        lmBuf.clear(); lmBuf.put(lm, 0, v * 2); lmBuf.flip();
        colBuf.clear(); colBuf.put(rgba, 0, v); colBuf.flip();
        colBytes.clear(); colBytes.limit(v * 4);
    }

    private static void draw(RenderManager rm, boolean seeThrough, int style, int fill,
                             int bgStart, int bgCount, int faintFrom, int normalFrom, int badgeStart, int badgeCount) {
        GL11.glNormal3f(0.0F, 1.0F, 0.0F);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        if (seeThrough) GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glVertexPointer(3, 0, posBuf);
        GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
        GL11.glColorPointer(4, true, 0, colBytes);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GL11.glTexCoordPointer(2, 0, lmBuf);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GL11.glTexCoordPointer(2, 0, uvBuf);

        try {
            // 1. backgrounds
            if (bgCount > 0) {
                GlStateManager.disableTexture2D();
                if (style == NametagRenderer.STYLE_HUD) {
                    GlStateManager.disableAlpha();
                    BgShader.use(fill);
                    GL11.glDrawArrays(GL11.GL_QUADS, bgStart, bgCount);
                    GL20.glUseProgram(0);
                    GlStateManager.enableAlpha();
                } else {
                    GL11.glDrawArrays(GL11.GL_QUADS, bgStart, bgCount);
                }
                GlStateManager.enableTexture2D();
            }

            // text: Nelian Font keeps its faint antialiased edges (drawString uses alpha func 0 for it)
            GlStateManager.enableAlpha();
            boolean smooth = Minecraft.getMinecraft().fontRendererObj.isSmooth();
            if (smooth) GlStateManager.alphaFunc(516, 0.0F);

            // 2. faint see-through text (depth off), 3. normal text with depth
            drawRanges(faintFrom, normalFrom);
            // no depth writes: shadow and text lie in one plane, and writing it made them cut stripes into each other
            GlStateManager.enableDepth();
            drawRanges(normalFrom, rangeCount);

            if (smooth) GlStateManager.alphaFunc(516, 0.1F);

            // 4. badges
            if (badgeCount > 0) {
                Minecraft.getMinecraft().getTextureManager().bindTexture(NametagRenderer.BADGE_TEX);
                GL11.glDrawArrays(GL11.GL_QUADS, badgeStart, badgeCount);
            }
        } finally {
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
            GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
            GlStateManager.resetColor();
            GlStateManager.enableTexture2D();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.enableLighting();
            GlStateManager.disableBlend();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            // the lightmap coordinate of the last label, as after the per-label path
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, OpenGlHelper.lastBrightnessX, OpenGlHelper.lastBrightnessY);
        }
    }

    private static void drawRanges(int from, int to) {
        for (int r = from; r < to; r++) {
            int first = ranges[r * 3], cnt = ranges[r * 3 + 1], tex = ranges[r * 3 + 2];
            if (tex < 0) {
                GlStateManager.disableTexture2D();
                GL11.glDrawArrays(GL11.GL_QUADS, first, cnt);
                GlStateManager.enableTexture2D();
            } else {
                GlStateManager.bindTexture(tex);
                GL11.glDrawArrays(GL11.GL_QUADS, first, cnt);
            }
        }
    }

    // ------------------------------------------------------------------ HUD-style background shader

    /** ShaderRect's rounded box (no shadow/hover/aurora), with the half size per vertex so many boxes draw at once. */
    static final class BgShader {
        private static int program;
        private static boolean inited, failed;
        private static int uR, uC, uBorder, uBW;

        private static final String VERT =
            "#version 120\n" +
            "void main(){ gl_TexCoord[0] = gl_MultiTexCoord0; gl_TexCoord[1] = gl_MultiTexCoord1; gl_Position = ftransform(); }";

        // same maths as ShaderRect with c1 == c2, shadow 0
        private static final String FRAG =
            "#version 120\n" +
            "uniform float uR; uniform vec4 uC; uniform vec4 uBorder; uniform float uBW;\n" +
            "void main(){\n" +
            "  vec2 p = gl_TexCoord[0].xy; vec2 h = gl_TexCoord[1].xy;\n" +
            "  vec2 q = abs(p) - h + uR;\n" +
            "  float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - uR;\n" +
            "  float fill = 1.0 - smoothstep(-0.75, 0.75, d);\n" +
            "  float t = clamp(p.y / (h.y * 2.0) + 0.5, 0.0, 1.0);\n" +
            "  vec4 col = uC;\n" +
            "  float edge = smoothstep(-uBW - 0.75, -uBW + 0.75, d);\n" +
            "  vec4 bc = uBorder; bc.a *= (0.45 + 0.9 * (1.0 - t));\n" +
            "  col.rgb = mix(col.rgb, bc.rgb, clamp(edge * bc.a, 0.0, 1.0));\n" +
            "  gl_FragColor = vec4(mix(vec3(0.0), col.rgb, fill), col.a * fill);\n" +
            "}";

        static boolean ok() {
            if (!inited) init();
            return !failed;
        }

        private static int compile(int type, String src) {
            int sh = GL20.glCreateShader(type);
            GL20.glShaderSource(sh, src);
            GL20.glCompileShader(sh);
            if (GL20.glGetShaderi(sh, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
                System.err.println("[NametagBatch] compile error: " + GL20.glGetShaderInfoLog(sh, 4096));
                return 0;
            }
            return sh;
        }

        private static void init() {
            inited = true;
            try {
                int vs = compile(GL20.GL_VERTEX_SHADER, VERT);
                int fs = compile(GL20.GL_FRAGMENT_SHADER, FRAG);
                if (vs == 0 || fs == 0) { failed = true; return; }
                program = GL20.glCreateProgram();
                GL20.glAttachShader(program, vs);
                GL20.glAttachShader(program, fs);
                GL20.glLinkProgram(program);
                if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                    System.err.println("[NametagBatch] link error: " + GL20.glGetProgramInfoLog(program, 4096));
                    failed = true;
                    return;
                }
                uR = GL20.glGetUniformLocation(program, "uR");
                uC = GL20.glGetUniformLocation(program, "uC");
                uBorder = GL20.glGetUniformLocation(program, "uBorder");
                uBW = GL20.glGetUniformLocation(program, "uBW");
            } catch (Throwable t) {
                t.printStackTrace();
                failed = true;
            }
        }

        private static void col4(int loc, int c) {
            GL20.glUniform4f(loc, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24 & 255) / 255f);
        }

        static void use(int fill) {
            float bh = 7.0F + NametagRenderer.HUD_PAD_Y * 2;
            float r = Math.max(0.0F, Math.min(Nelianoptions.nametagRadius, bh / 2.0F));
            int border = Nelianoptions.nametagBorder ? NametagRenderer.BORDER : 0;
            GL20.glUseProgram(program);
            GL20.glUniform1f(uR, r);
            col4(uC, UiPrefs.surface(fill));
            col4(uBorder, border);
            GL20.glUniform1f(uBW, border != 0 ? 0.75F : 0.0F);
        }
    }
}

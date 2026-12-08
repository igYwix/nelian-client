package client.Nelian.Render.font;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

/**
 * TrueType font renderer used by the "Nelian Font" mod.
 *
 * Glyphs are rasterized on demand with Java2D (antialiased, fractional metrics)
 * into RGBA atlas pages: white RGB, coverage in alpha. They are rasterized at
 * {@link #SUPERSAMPLE}x the current GUI pixel density and mipmapped, so text
 * stays smooth at any GUI scale, inside scaled HUD widgets and on nametags.
 *
 * Layout matches the vanilla font box: FONT_HEIGHT 9, baseline at y + 7,
 * advances in GUI units (floats).
 *
 * Font lookup: {@code assets/minecraft/nelian/fonts/regular.ttf} (+ optional
 * {@code bold.ttf}) from the resource packs, otherwise a system UI font
 * (Segoe UI / Helvetica Neue / Noto Sans / DejaVu Sans ...), otherwise SansSerif.
 */
public final class SmoothFont
{
    public static final float BASELINE = 7.0F;
    private static final float CAP_HEIGHT = 6.6F;
    private static final int SUPERSAMPLE = 2;
    private static final int MAX_DENSITY = 10;
    private static final int PAGE_SIZE = 1024;
    private static final int MIP_LEVELS = 3;
    private static final int PAD = 1 << MIP_LEVELS;
    private static final float REF_SIZE = 100.0F;

    private static final ResourceLocation REGULAR = new ResourceLocation("nelian/fonts/regular.ttf");
    private static final ResourceLocation BOLD = new ResourceLocation("nelian/fonts/bold.ttf");

    private static final String[] SYSTEM_FAMILIES = {
        "Segoe UI", "Helvetica Neue", "SF Pro Text", "Inter", "Noto Sans", "Ubuntu",
        "Cantarell", "DejaVu Sans", "Liberation Sans", "Arial"
    };

    private static SmoothFont instance;

    /** Base fonts at REF_SIZE: [0] regular, [1] bold. */
    private Font[] refFonts;
    private Font fallbackRef;
    private float emUnits;
    private final float[][] advances = new float[2][65536];

    private int density;
    private Font[] rasterFonts;
    private Font rasterFallback;
    private final Map<Integer, Glyph> glyphs = new HashMap<Integer, Glyph>();
    private final List<Page> pages = new ArrayList<Page>();
    private Boolean mipmaps;

    private int lastW = -1, lastH = -1, lastGuiScale = -1;
    private boolean lastUnicode;

    private SmoothFont()
    {
        this.loadFonts();
    }

    public static SmoothFont get()
    {
        if (instance == null)
        {
            instance = new SmoothFont();
        }

        return instance;
    }

    /** Called on resource reload: picks up a changed font file, frees the atlas. */
    public static void reset()
    {
        if (instance != null)
        {
            instance.freePages();
            instance = null;
        }
    }

    // ------------------------------------------------------------------ fonts

    private void loadFonts()
    {
        Font regular = readResourceFont(REGULAR);
        Font bold = regular != null ? readResourceFont(BOLD) : null;

        if (regular == null)
        {
            String family = pickSystemFamily();
            regular = new Font(family, Font.PLAIN, 1);
            bold = new Font(family, Font.BOLD, 1);
        }

        if (bold == null)
        {
            bold = regular.deriveFont(Font.BOLD);
        }

        this.refFonts = new Font[] { regular.deriveFont(Font.PLAIN, REF_SIZE), bold.deriveFont(Font.BOLD, REF_SIZE) };
        this.fallbackRef = new Font(Font.DIALOG, Font.PLAIN, (int)REF_SIZE);

        Rectangle cap = this.refFonts[0].createGlyphVector(metricsContext(), "H").getPixelBounds(metricsContext(), 0, 0);
        float capRef = cap.height > 0 ? cap.height : REF_SIZE * 0.7F;
        this.emUnits = CAP_HEIGHT * REF_SIZE / capRef;

        for (float[] a : this.advances)
        {
            Arrays.fill(a, Float.NaN);
        }
    }

    private static Font readResourceFont(ResourceLocation location)
    {
        InputStream in = null;

        try
        {
            in = Minecraft.getMinecraft().getResourceManager().getResource(location).getInputStream();
            return Font.createFont(Font.TRUETYPE_FONT, in);
        }
        catch (Exception e)
        {
            return null;
        }
        finally
        {
            if (in != null)
            {
                try { in.close(); } catch (Exception ignored) { }
            }
        }
    }

    private static String pickSystemFamily()
    {
        try
        {
            Set<String> available = new HashSet<String>();

            for (String name : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(Locale.ENGLISH))
            {
                available.add(name.toLowerCase(Locale.ENGLISH));
            }

            for (String family : SYSTEM_FAMILIES)
            {
                if (available.contains(family.toLowerCase(Locale.ENGLISH)))
                {
                    return family;
                }
            }
        }
        catch (Throwable ignored)
        {
        }

        return Font.SANS_SERIF;
    }

    private static FontRenderContext metricsContext()
    {
        return new FontRenderContext(null, true, true);
    }

    // ---------------------------------------------------------------- metrics

    /** Advance of a character in GUI units. */
    public float advance(char c, boolean bold)
    {
        float[] table = this.advances[bold ? 1 : 0];
        float a = table[c];

        if (a != a)
        {
            if (this.invisible(c))
            {
                table[c] = 0.0F;
                return 0.0F;
            }

            Font f = this.fontFor(this.refFonts[bold ? 1 : 0], this.fallbackRef, c);
            GlyphVector gv = f.createGlyphVector(metricsContext(), new char[] { c });
            a = gv.getGlyphMetrics(0).getAdvanceX() * this.emUnits / REF_SIZE;
            table[c] = a;
        }

        return a;
    }

    /**
     * Characters drawn as nothing, like vanilla does: surrogate halves (the renderer
     * works per char, so emoji would become two "missing glyph" boxes; servers such as
     * Hypixel put them in scoreboard lines), zero-width/format characters, private use
     * and anything neither font has a glyph for.
     */
    private boolean invisible(char c)
    {
        if (Character.isSurrogate(c))
        {
            return true;
        }

        int type = Character.getType(c);

        if (type == Character.FORMAT || type == Character.PRIVATE_USE || type == Character.UNASSIGNED
                || type == Character.CONTROL || type == Character.NON_SPACING_MARK && c >= 0xFE00 && c <= 0xFE0F)
        {
            return true;
        }

        return !this.refFonts[0].canDisplay(c) && !this.fallbackRef.canDisplay(c);
    }

    private static Font fontFor(Font primary, Font fallback, char c)
    {
        return primary.canDisplay(c) ? primary : fallback;
    }

    // -------------------------------------------------------------- rendering

    /**
     * Draws one character with its baseline at {@code y + BASELINE} and returns its advance.
     * Expects colour and blending to be set by the caller.
     */
    /** Receives glyph quads instead of drawing them (FontRenderer's Fast Text batch). */
    public interface QuadSink
    {
        /** The texture of the next quads (flush the pending ones if it changes). */
        void texture(int glTexture);

        void quad(float xTopLeft, float xBottomLeft, float xTopRight, float xBottomRight, float yTop, float yBottom,
                  float u0, float v0, float u1, float v1);
    }

    /**
     * Set while FontRenderer compiles a string into a display list. Anything that would upload
     * texture data then (a new glyph, mipmaps, a density change) throws {@link #ABORT} instead;
     * FontRenderer draws that string normally once, which does the upload, and compiles it later.
     */
    public static boolean compiling;
    public static final RuntimeException ABORT = new RuntimeException("SmoothFont: texture upload needed")
    {
        public synchronized Throwable fillInStackTrace()
        {
            return this;
        }
    };
    private static int generation;

    /** Changes whenever page textures are freed (reload, GUI scale/size change): cached lists are stale then. */
    public static int generation()
    {
        return generation;
    }

    /** Same glyph and position as {@link #draw}, handed to the sink instead of drawn with glBegin/glEnd. */
    public float emit(char c, float x, float y, boolean bold, boolean italic, QuadSink sink)
    {
        this.updateDensity();
        Glyph g = this.glyph(c, bold);

        if (g != null)
        {
            Page page = this.pages.get(g.page);

            if (page.dirty && compiling)
            {
                throw ABORT;
            }

            sink.texture(page.texture);

            if (page.dirty)
            {
                page.dirty = false;

                if (this.mipmaps)
                {
                    GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
                }
            }

            float x0 = x + g.xOff;
            float y0 = y + BASELINE + g.yOff;
            float x1 = x0 + g.w;
            float y1 = y0 + g.h;
            float skewTop = 0.0F, skewBottom = 0.0F;

            if (italic)
            {
                skewTop = (y + BASELINE - y0) * 0.21F;
                skewBottom = (y + BASELINE - y1) * 0.21F;
            }

            sink.quad(x0 + skewTop, x0 + skewBottom, x1 + skewTop, x1 + skewBottom, y0, y1, g.u0, g.v0, g.u1, g.v1);
        }

        return this.advance(c, bold);
    }

    public float draw(char c, float x, float y, boolean bold, boolean italic)
    {
        this.updateDensity();
        Glyph g = this.glyph(c, bold);

        if (g != null)
        {
            Page page = this.pages.get(g.page);
            GlStateManager.bindTexture(page.texture);

            if (page.dirty)
            {
                page.dirty = false;

                if (this.mipmaps)
                {
                    GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
                }
            }

            float x0 = x + g.xOff;
            float y0 = y + BASELINE + g.yOff;
            float x1 = x0 + g.w;
            float y1 = y0 + g.h;
            float skewTop = 0.0F, skewBottom = 0.0F;

            if (italic)
            {
                // Shear around the baseline, about 12 degrees.
                skewTop = (y + BASELINE - y0) * 0.21F;
                skewBottom = (y + BASELINE - y1) * 0.21F;
            }

            GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
            GL11.glTexCoord2f(g.u0, g.v0);
            GL11.glVertex3f(x0 + skewTop, y0, 0.0F);
            GL11.glTexCoord2f(g.u0, g.v1);
            GL11.glVertex3f(x0 + skewBottom, y1, 0.0F);
            GL11.glTexCoord2f(g.u1, g.v0);
            GL11.glVertex3f(x1 + skewTop, y0, 0.0F);
            GL11.glTexCoord2f(g.u1, g.v1);
            GL11.glVertex3f(x1 + skewBottom, y1, 0.0F);
            GL11.glEnd();
        }

        return this.advance(c, bold);
    }

    /** Re-rasterizes when the GUI pixel density changes (window resize, GUI scale). */
    private void updateDensity()
    {
        Minecraft mc = Minecraft.getMinecraft();
        int guiScale = mc.gameSettings != null ? mc.gameSettings.guiScale : 0;
        boolean unicode = mc.isUnicode();

        if (this.density != 0 && mc.displayWidth == this.lastW && mc.displayHeight == this.lastH
                && guiScale == this.lastGuiScale && unicode == this.lastUnicode)
        {
            return;
        }

        this.lastW = mc.displayWidth;
        this.lastH = mc.displayHeight;
        this.lastGuiScale = guiScale;
        this.lastUnicode = unicode;

        // Same loop as ScaledResolution, without allocating one per frame.
        int scale = 1;
        int limit = guiScale == 0 ? 1000 : guiScale;

        while (scale < limit && mc.displayWidth / (scale + 1) >= 320 && mc.displayHeight / (scale + 1) >= 240)
        {
            ++scale;
        }

        if (unicode && scale % 2 != 0 && scale != 1)
        {
            --scale;
        }

        int d = Math.min(MAX_DENSITY, Math.max(2, scale * SUPERSAMPLE));

        if (d != this.density)
        {
            if (compiling) throw ABORT;
            this.freePages();
            this.density = d;
            float size = this.emUnits * d;
            this.rasterFonts = new Font[] { this.refFonts[0].deriveFont(size), this.refFonts[1].deriveFont(size) };
            this.rasterFallback = this.fallbackRef.deriveFont(size);
        }
    }

    /** Marks a char that has been rasterized but has no glyph (whitespace, invisible). */
    private static final Glyph NONE = new Glyph();

    /**
     * Glyph lookup without boxing: [bold][high byte][low byte], blocks of 256 made on first use.
     * The old HashMap<Integer, Glyph> boxed every bold or non-ASCII char on every draw.
     */
    private final Glyph[][][] glyphTable = new Glyph[2][256][];

    private Glyph glyph(char c, boolean bold)
    {
        Glyph[][] byHigh = this.glyphTable[bold ? 1 : 0];
        Glyph[] block = byHigh[c >>> 8];

        if (block == null)
        {
            block = byHigh[c >>> 8] = new Glyph[256];
        }

        Glyph g = block[c & 255];

        if (g == null)
        {
            if (compiling) throw ABORT;
            Integer key = Integer.valueOf((bold ? 0x10000 : 0) | c);
            g = this.rasterize(c, bold);
            this.glyphs.put(key, g);
            block[c & 255] = g == null ? NONE : g;
            return g;
        }

        return g == NONE ? null : g;
    }

    private Glyph rasterize(char c, boolean bold)
    {
        if (Character.isWhitespace(c) || c == 160 || this.invisible(c))
        {
            return null;
        }

        Font font = fontFor(this.rasterFonts[bold ? 1 : 0], this.rasterFallback, c);
        FontRenderContext frc = metricsContext();
        GlyphVector gv = font.createGlyphVector(frc, new char[] { c });
        Rectangle pb = gv.getPixelBounds(frc, 0, 0);

        if (pb.width <= 0 || pb.height <= 0)
        {
            return null;
        }

        int w = pb.width + 2;
        int h = pb.height + 2;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setColor(Color.WHITE);
        g2.drawGlyphVector(gv, 1 - pb.x, 1 - pb.y);
        g2.dispose();

        int[] argb = new int[w * h];
        img.getRGB(0, 0, w, h, argb, 0, w);
        ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);

        for (int p : argb)
        {
            int a = p >>> 24;
            // Slight stem darkening: thin AA edges read better on bright text over dark UI.
            a = a == 0 || a == 255 ? a : Math.min(255, (int)(Math.pow(a / 255.0, 0.85) * 255.0 + 0.5));
            buf.put((byte)255).put((byte)255).put((byte)255).put((byte)a);
        }

        buf.flip();

        int[] slot = this.allocate(w, h);
        Page page = this.pages.get(slot[0]);
        GlStateManager.bindTexture(page.texture);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, slot[1], slot[2], w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
        page.dirty = true;

        Glyph g = new Glyph();
        float d = this.density;
        g.page = slot[0];
        g.xOff = (pb.x - 1) / d;
        g.yOff = (pb.y - 1) / d;
        g.w = w / d;
        g.h = h / d;
        g.u0 = slot[1] / (float)PAGE_SIZE;
        g.v0 = slot[2] / (float)PAGE_SIZE;
        g.u1 = (slot[1] + w) / (float)PAGE_SIZE;
        g.v1 = (slot[2] + h) / (float)PAGE_SIZE;
        return g;
    }

    /** Shelf packer. Returns {page, x, y}. */
    private int[] allocate(int w, int h)
    {
        Page page = this.pages.isEmpty() ? null : this.pages.get(this.pages.size() - 1);

        if (page != null && page.x + w + PAD > PAGE_SIZE)
        {
            page.x = PAD;
            page.y += page.rowHeight + PAD;
            page.rowHeight = 0;
        }

        if (page == null || page.y + h + PAD > PAGE_SIZE)
        {
            page = this.newPage();
        }

        int[] slot = { this.pages.size() - 1, page.x, page.y };
        page.x += w + PAD;
        page.rowHeight = Math.max(page.rowHeight, h);
        return slot;
    }

    private Page newPage()
    {
        if (this.mipmaps == null)
        {
            ContextCapabilities caps = GLContext.getCapabilities();
            this.mipmaps = Boolean.valueOf(caps.OpenGL30);
        }

        Page page = new Page();
        page.texture = GlStateManager.generateTexture();
        GlStateManager.bindTexture(page.texture);
        boolean mip = this.mipmaps.booleanValue();
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, mip ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, mip ? MIP_LEVELS : 0);

        // Transparent white, so mip levels and bilinear edges never pull in dark texels.
        ByteBuffer clear = BufferUtils.createByteBuffer(PAGE_SIZE * PAGE_SIZE * 4);

        for (int i = 0; i < PAGE_SIZE * PAGE_SIZE; ++i)
        {
            clear.put((byte)255).put((byte)255).put((byte)255).put((byte)0);
        }

        clear.flip();
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, PAGE_SIZE, PAGE_SIZE, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, clear);
        page.dirty = true;
        page.x = PAD;
        page.y = PAD;
        this.pages.add(page);
        return page;
    }

    private void freePages()
    {
        generation++;
        for (Page page : this.pages)
        {
            GlStateManager.deleteTexture(page.texture);
        }

        this.pages.clear();
        this.glyphs.clear();
        for (Glyph[][] byHigh : this.glyphTable) java.util.Arrays.fill(byHigh, null);
        this.density = 0;
    }

    private static final class Glyph
    {
        int page;
        float xOff, yOff, w, h;
        float u0, v0, u1, v1;
    }

    private static final class Page
    {
        int texture;
        int x, y, rowHeight;
        boolean dirty;
    }
}

package client.Nelian.Render.font;

import com.mojang.blaze3d.font.GlyphBitmap;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.UnbakedGlyph;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EmptyGlyph;
import net.minecraft.client.gui.font.providers.FreeTypeUtil;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.freetype.FT_Bitmap;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FT_GlyphSlot;
import org.lwjgl.util.freetype.FreeType;

/**
 * Glyphs of the Nelian Font, drawn the way 1.8.9's {@code SmoothFont} does it: unhinted, fractional size and
 * advances, white RGB with the coverage in alpha only, slight stem darkening.
 *
 * Vanilla's {@code TrueTypeGlyphProvider} is not used because its one-channel ("intensity") pages multiply the
 * colour by the coverage as well as the alpha: every antialiased edge is darkened twice, which makes small
 * text thin with a dark fringe around it. These bitmaps are "coloured", so they get RGBA pages.
 */
final class SmoothGlyphProvider implements GlyphProvider {
    private static final int LOAD_METRICS = FreeType.FT_LOAD_NO_HINTING | FreeType.FT_LOAD_NO_BITMAP;
    private static final int LOAD_RENDER = LOAD_METRICS | FreeType.FT_LOAD_RENDER;
    /** Transparent border around each bitmap, so the outermost edge texels fade out instead of being cut. */
    private static final int PAD = 1;
    /** Coverage to alpha, same curve as 1.8.9. */
    private static final int[] ALPHA = new int[256];

    static {
        for (int i = 0; i < 256; i++) {
            ALPHA[i] = i == 0 || i == 255 ? i : Math.min(255, (int) (Math.pow(i / 255.0, 0.85) * 255.0 + 0.5));
        }
    }

    private @Nullable ByteBuffer memory;
    private @Nullable FT_Face face;
    private final float density;
    private final Int2ObjectOpenHashMap<UnbakedGlyph> glyphs = new Int2ObjectOpenHashMap<>();
    private final IntSet supported = new IntOpenHashSet();

    /** Takes ownership of {@code memory} (memAlloc) and {@code face}. {@code size} is the em size in GUI pixels. */
    SmoothGlyphProvider(ByteBuffer memory, FT_Face face, float size, float density) {
        this.memory = memory;
        this.face = face;
        this.density = density;
        // 26.6 fixed point at 72 dpi: the exact size, not rounded to whole pixels
        FreeTypeUtil.assertError(FreeType.FT_Set_Char_Size(face, 0L, Math.round(size * density * 64.0F), 72, 72), "Setting font size");
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer index = stack.mallocInt(1);
            long c = FreeType.FT_Get_First_Char(face, index);
            while (index.get(0) != 0) {
                // private use characters belong to server resource packs (icons), which come after this provider
                if (Character.getType((int) c) != Character.PRIVATE_USE) this.supported.add((int) c);
                c = FreeType.FT_Get_Next_Char(face, c, index);
            }
        }
    }

    @Override
    public synchronized @Nullable UnbakedGlyph getGlyph(int codepoint) {
        if (!this.supported.contains(codepoint)) return null;
        UnbakedGlyph glyph = this.glyphs.get(codepoint);
        if (glyph == null) {
            glyph = this.load(codepoint);
            this.glyphs.put(codepoint, glyph);
        }
        return glyph;
    }

    private UnbakedGlyph load(int codepoint) {
        FT_Face f = this.open();
        int index = FreeType.FT_Get_Char_Index(f, codepoint);
        FreeTypeUtil.assertError(FreeType.FT_Load_Glyph(f, index, LOAD_METRICS), "Loading glyph");
        FT_GlyphSlot slot = f.glyph();
        float advance = slot.linearHoriAdvance() / 65536.0F / this.density;
        if (slot.metrics().width() == 0L || slot.metrics().height() == 0L) return new EmptyGlyph(advance);
        FreeTypeUtil.assertError(FreeType.FT_Render_Glyph(slot, FreeType.FT_RENDER_MODE_NORMAL), "Rendering glyph");
        FT_Bitmap bitmap = slot.bitmap();
        if (bitmap.width() == 0 || bitmap.rows() == 0) return new EmptyGlyph(advance);
        return new Glyph(index, bitmap.width(), bitmap.rows(), slot.bitmap_left(), slot.bitmap_top(), advance);
    }

    private FT_Face open() {
        if (this.face == null) throw new IllegalStateException("Provider already closed");
        return this.face;
    }

    @Override
    public IntSet getSupportedGlyphs() {
        return this.supported;
    }

    @Override
    public synchronized void close() {
        if (this.face != null) {
            synchronized (FreeTypeUtil.LIBRARY_LOCK) {
                FreeTypeUtil.checkError(FreeType.FT_Done_Face(this.face), "Deleting face");
            }
            this.face = null;
        }
        MemoryUtil.memFree(this.memory);
        this.memory = null;
    }

    /** One glyph: its own bitmap for the atlas. {@code NelianFont.wantsSmooth} recognizes it by this class. */
    final class Glyph implements UnbakedGlyph, GlyphBitmap {
        private final int index, width, height, left, top;
        private final GlyphInfo info;

        Glyph(int index, int width, int height, int left, int top, float advance) {
            this.index = index;
            this.width = width;
            this.height = height;
            this.left = left;
            this.top = top;
            this.info = GlyphInfo.simple(advance);
        }

        @Override
        public GlyphInfo info() {
            return this.info;
        }

        @Override
        public BakedGlyph bake(UnbakedGlyph.Stitcher stitcher) {
            return stitcher.stitch(this.info, this);
        }

        @Override
        public int getPixelWidth() {
            return this.width + 2 * PAD;
        }

        @Override
        public int getPixelHeight() {
            return this.height + 2 * PAD;
        }

        @Override
        public float getOversample() {
            return SmoothGlyphProvider.this.density;
        }

        @Override
        public float getBearingLeft() {
            return (this.left - PAD) / SmoothGlyphProvider.this.density;
        }

        @Override
        public float getBearingTop() {
            return (this.top + PAD) / SmoothGlyphProvider.this.density;
        }

        @Override
        public boolean isColored() {
            return true;
        }

        @Override
        public void upload(int x, int y, GpuTexture texture) {
            synchronized (SmoothGlyphProvider.this) {
                FT_Face f = open();
                if (FreeTypeUtil.checkError(FreeType.FT_Load_Glyph(f, this.index, LOAD_RENDER), "Loading glyph")) return;
                FT_Bitmap bitmap = f.glyph().bitmap();
                int pitch = bitmap.pitch();
                ByteBuffer coverage = bitmap.buffer(Math.abs(pitch) * bitmap.rows());
                if (coverage == null) return;
                int w = this.getPixelWidth(), h = this.getPixelHeight();
                try (NativeImage image = new NativeImage(NativeImage.Format.RGBA, w, h, false)) {
                    image.fillRect(0, 0, w, h, 0x00FFFFFF);
                    for (int py = 0; py < this.height; py++) {
                        for (int px = 0; px < this.width; px++) {
                            int a = ALPHA[coverage.get(py * pitch + px) & 255];
                            image.setPixel(px + PAD, py + PAD, a << 24 | 0xFFFFFF);
                        }
                    }
                    RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, image, 0, 0, x, y, w, h, 0, 0);
                }
            }
        }
    }
}

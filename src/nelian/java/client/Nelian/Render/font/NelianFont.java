package client.Nelian.Render.font;

import client.Nelian.Nelianoptions;
import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.File;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.FontOption;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.GlyphStitcher;
import net.minecraft.client.gui.font.providers.FreeTypeUtil;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FreeType;

/**
 * "Nelian Font" (mod 1), port of the 1.8.9 {@code SmoothFont}: the default font is drawn with a
 * TrueType face instead of the bitmap font. 1.21 has its own FreeType glyph provider, so this only
 * builds a font set {TrueType face, then the vanilla default providers as fallback} and
 * {@code FontManager} uses it in place of {@code minecraft:default} while the mod is on (other fonts,
 * e.g. the enchanting table's {@code minecraft:alt}, stay vanilla, as in 1.8.9).
 *
 * Face: {@code assets/minecraft/nelian/fonts/regular.ttf} from the resource packs, otherwise the
 * system UI font (Segoe UI / Helvetica Neue / Noto Sans / DejaVu Sans ...). Size: cap height 6.6
 * GUI pixels with the baseline at y + 7 (1.8.9 metrics). Glyphs are rasterized at the GUI scale, so
 * they map 1:1 to screen pixels (the font atlas is sampled NEAREST); a GUI scale change rebuilds.
 */
public final class NelianFont {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("nelian", "smooth");
    private static final Identifier RESOURCE = Identifier.withDefaultNamespace("nelian/fonts/regular.ttf");
    private static final float CAP_HEIGHT = 6.6F;

    private static @Nullable TextureManager textures;
    private static List<GlyphProvider.Conditional> fallback = List.of();
    private static Set<FontOption> options = Set.of();
    private static @Nullable Runnable invalidate;

    private static @Nullable FontSet set;
    private static @Nullable GlyphProvider provider;
    private static int builtScale = -1;
    private static boolean failed;

    private NelianFont() { }

    private static boolean on() {
        return Nelianoptions.nelianFontEnabled;
    }

    /** {@code FontManager.apply}: new resources. {@code defaultProviders} is the default font, lowest priority first. */
    public static void reloaded(TextureManager tm, @Nullable List<GlyphProvider.Conditional> defaultProviders,
                                Set<FontOption> opts, Runnable invalidateCaches) {
        textures = tm;
        invalidate = invalidateCaches;
        options = opts;
        List<GlyphProvider.Conditional> list = new ArrayList<>(defaultProviders == null ? List.of() : defaultProviders);
        java.util.Collections.reverse(list);
        fallback = list;
        free();
        failed = false;
        if (on()) build();
    }

    /** {@code FontManager.updateOptions} (force Unicode font, Japanese variants). */
    public static void optionsChanged(Set<FontOption> opts) {
        options = opts;
        if (set != null) set.reload(opts);
    }

    /** {@code Minecraft.resizeDisplay}: re-rasterize for the new GUI scale. */
    public static void guiScaleChanged(int scale) {
        if (set != null && scale != builtScale) {
            build();
        }
    }

    /** Mod toggled. */
    public static void changed() {
        if (on() && set == null && !failed) build();
        if (invalidate != null) invalidate.run();
    }

    /** {@code FontManager}: the font set to use for {@code id}. */
    public static FontSet remap(Identifier id, FontSet vanilla) {
        if (set != null && on() && Minecraft.DEFAULT_FONT.equals(id)) return set;
        return vanilla;
    }

    public static void close() {
        free();
        invalidate = null;
    }

    // ------------------------------------------------------------------ building

    private static void build() {
        if (textures == null || !RenderSystem.isOnRenderThread()) return;
        int scale = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
        GlyphProvider ttf = loadFace(scale);
        free();
        if (ttf == null) {
            failed = true;
            if (invalidate != null) invalidate.run();
            return;
        }
        List<GlyphProvider.Conditional> providers = new ArrayList<>();
        providers.add(new GlyphProvider.Conditional(ttf, FontOption.Filter.ALWAYS_PASS));
        providers.addAll(fallback);
        FontSet fontSet = new FontSet(new GlyphStitcher(textures, ID));
        fontSet.reload(providers, options);
        set = fontSet;
        provider = ttf;
        builtScale = scale;
        if (invalidate != null) invalidate.run();
    }

    private static void free() {
        if (set != null) {
            set.close();
            set = null;
        }
        if (provider != null) {
            provider.close();
            provider = null;
        }
        builtScale = -1;
    }

    private static @Nullable GlyphProvider loadFace(int oversample) {
        for (byte[] data : candidates()) {
            GlyphProvider p = create(data, oversample);
            if (p != null) return p;
        }
        System.err.println("[Nelian Font] no usable TrueType font found, using the vanilla font");
        return null;
    }

    private static List<byte[]> candidates() {
        List<byte[]> out = new ArrayList<>();
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(RESOURCE);
            if (res.isPresent()) {
                try (InputStream in = res.get().open()) {
                    out.add(in.readAllBytes());
                }
            }
        } catch (Exception ignored) {
        }
        for (String path : systemFonts()) {
            File f = new File(path);
            if (f.isFile()) {
                try {
                    out.add(Files.readAllBytes(f.toPath()));
                } catch (Exception ignored) {
                }
            }
        }
        return out;
    }

    private static String[] systemFonts() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            String win = System.getenv("WINDIR");
            String fonts = (win == null ? "C:\\Windows" : win) + "\\Fonts\\";
            return new String[] { fonts + "segoeui.ttf", fonts + "arial.ttf" };
        }
        if (os.contains("mac")) {
            return new String[] {
                "/System/Library/Fonts/HelveticaNeue.ttc", "/System/Library/Fonts/Helvetica.ttc",
                "/System/Library/Fonts/Supplemental/Arial.ttf", "/Library/Fonts/Arial.ttf"
            };
        }
        return new String[] {
            "/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf", "/usr/share/fonts/noto/NotoSans-Regular.ttf",
            "/usr/share/fonts/google-noto/NotoSans-Regular.ttf", "/usr/share/fonts/truetype/ubuntu/Ubuntu-R.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", "/usr/share/fonts/TTF/DejaVuSans.ttf",
            "/usr/share/fonts/dejavu/DejaVuSans.ttf", "/usr/share/fonts/dejavu-sans-fonts/DejaVuSans.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf"
        };
    }

    /** FreeType face from memory, sized so a capital H is {@link #CAP_HEIGHT} GUI pixels tall. */
    private static @Nullable GlyphProvider create(byte[] data, int oversample) {
        ByteBuffer buf = MemoryUtil.memAlloc(data.length);
        buf.put(data).flip();
        FT_Face face = null;
        try {
            synchronized (FreeTypeUtil.LIBRARY_LOCK) {
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    PointerBuffer ptr = stack.mallocPointer(1);
                    FreeTypeUtil.assertError(FreeType.FT_New_Memory_Face(FreeTypeUtil.getLibrary(), buf, 0L, ptr), "Initializing font face");
                    face = FT_Face.create(ptr.get());
                }
                FreeTypeUtil.assertError(FreeType.FT_Select_Charmap(face, FreeType.FT_ENCODING_UNICODE), "Find unicode charmap");

                float cap = 70.0F;
                FreeType.FT_Set_Pixel_Sizes(face, 0, 100);
                if (FreeType.FT_Load_Char(face, 'H', FreeType.FT_LOAD_DEFAULT) == 0 && face.glyph() != null) {
                    float h = face.glyph().metrics().height() / 64.0F;
                    if (h > 10.0F) cap = h;
                }
                float size = CAP_HEIGHT * 100.0F / cap;
                return new TrueTypeGlyphProvider(buf, face, size, oversample, 0.0F, 0.0F, "");
            }
        } catch (Throwable t) {
            synchronized (FreeTypeUtil.LIBRARY_LOCK) {
                if (face != null) FreeType.FT_Done_Face(face);
            }
            MemoryUtil.memFree(buf);
            return null;
        }
    }
}

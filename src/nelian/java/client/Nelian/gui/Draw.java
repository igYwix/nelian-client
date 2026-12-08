package client.Nelian.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Small drawing kit for the 1.21 UI. Everything is placed in real screen pixels (not GUI pixels);
 * rounded corners, shadows and icons are small cached textures, so shapes stay smooth at every GUI
 * scale and cost a handful of quads each. All Nelian UI draws through here: porting to another
 * Minecraft version mostly means rewriting this class.
 */
public final class Draw {
    /** Same palette as the 1.8.9 menus ({@code MenuStyle}). */
    public static final int ACCENT = 0xFF6F5FD0;
    public static final int ACCENT_SOFT = 0x806F5FD0;
    public static final int SURFACE = 0xC8121318;
    public static final int SURFACE_HUD = 0x78101116;
    public static final int CARD = 0xFF1B1D24;
    public static final int CARD_HOVER = 0xFF23252E;
    public static final int LINE = 0x22FFFFFF;
    public static final int TEXT = 0xFFF2F3F7;
    public static final int TEXT_DIM = 0xFFA4A8B5;
    public static final int TEXT_FAINT = 0xFF6C7080;
    public static final int TOGGLE_OFF = 0xFF3A3D48;

    private Draw() { }

    /** HUD fade (tab list over a widget, {@code HudFade}): multiplies the alpha of everything drawn here. */
    public static float FADE = 1.0F;

    public static int fade(int argb) {
        return FADE >= 1.0F ? argb : alpha(argb, FADE);
    }

    public static Font font() {
        return Minecraft.getInstance().font;
    }

    private static float scale() {
        return Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
    }

    private static final Grid CORNERS = new Grid();

    /**
     * (size, thickness) -> texture without boxing: every rounded shape looks its corner up, many
     * times per frame, and the old Map<Integer, Identifier> allocated an Integer for each lookup.
     */
    private static final class Grid {
        private Identifier[][] rows = new Identifier[64][];

        Identifier get(int a, int b) {
            if (a < 0 || b < 0 || a >= rows.length) return null;
            Identifier[] row = rows[a];
            return row == null || b >= row.length ? null : row[b];
        }

        void put(int a, int b, Identifier id) {
            if (a < 0 || b < 0) return;
            if (a >= rows.length) rows = java.util.Arrays.copyOf(rows, Math.max(a + 1, rows.length * 2));
            Identifier[] row = rows[a];
            if (row == null) rows[a] = row = new Identifier[Math.max(8, b + 1)];
            else if (b >= row.length) rows[a] = row = java.util.Arrays.copyOf(row, Math.max(b + 1, row.length * 2));
            row[b] = id;
        }
    }

    /**
     * Anti-aliased top-left quarter of a rounded corner, R x R screen pixels, white with coverage in
     * alpha. T > 0 makes a ring of that thickness, T = 0 a filled corner. Made once per size, so a
     * rounded rectangle costs four textured quads and three fills however large it is.
     */
    private static Identifier corner(int R, int T) {
        Identifier id = CORNERS.get(R, T);
        if (id != null) return id;
        NativeImage img = new NativeImage(R, R, false);
        for (int py = 0; py < R; py++) {
            for (int px = 0; px < R; px++) {
                float cov = 0;
                for (int sy = 0; sy < 4; sy++) {
                    for (int sx = 0; sx < 4; sx++) {
                        double dx = R - (px + (sx + 0.5) / 4.0), dy = R - (py + (sy + 0.5) / 4.0);
                        double d = Math.sqrt(dx * dx + dy * dy);
                        if (d <= R && (T <= 0 || d >= R - T)) cov++;
                    }
                }
                img.setPixel(px, py, (Math.round(cov / 16.0F * 255) << 24) | 0xFFFFFF);
            }
        }
        id = Identifier.fromNamespaceAndPath("minecraft", "nelian/corner_" + R + "_" + T);
        final String label = "nelian_corner_" + R + "_" + T;
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> label, img));
        CORNERS.put(R, T, id);
        return id;
    }

    /** Four corners of a rounded rectangle; top and bottom corners may have different colors. */
    private static void corners(GuiGraphics g, Identifier tex, int x0, int y0, int x1, int y1, int R, int top, int bottom) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x0, y0, 0, 0, R, R, R, R, R, R, top);
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x1 - R, y0, R, 0, R, R, -R, R, R, R, top);
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x0, y1 - R, 0, R, R, R, R, -R, R, R, bottom);
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x1 - R, y1 - R, R, R, R, R, -R, -R, R, R, bottom);
    }

    /** Rounded rectangle in GUI coordinates; r is the corner radius in GUI pixels. */
    public static void roundRect(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
        color = fade(UiPrefs.surface(color));
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        float s = scale();
        int x0 = Math.round(x * s), y0 = Math.round(y * s);
        int x1 = Math.round((x + w) * s), y1 = Math.round((y + h) * s);
        if (x1 <= x0 || y1 <= y0) return;
        int R = Math.min(Math.round(r * s), Math.min(x1 - x0, y1 - y0) / 2);
        g.pose().pushMatrix();
        g.pose().scale(1.0F / s, 1.0F / s);
        if (R <= 0) {
            g.fill(x0, y0, x1, y1, color);
        } else {
            corners(g, corner(R, 0), x0, y0, x1, y1, R, color, color);
            if (x1 - x0 > 2 * R) {
                g.fill(x0 + R, y0, x1 - R, y0 + R, color);
                g.fill(x0 + R, y1 - R, x1 - R, y1, color);
            }
            if (y1 - y0 > 2 * R) g.fill(x0, y0 + R, x1, y1 - R, color);
        }
        g.pose().popMatrix();
    }

    /**
     * Ring along the inside edge of a rounded rectangle, thickness in screen pixels. The color goes
     * from top to bottom, which gives the specular rim of the glass surfaces (light from the top).
     */
    public static void roundRing(GuiGraphics g, float x, float y, float w, float h, float r, int thickness, int top, int bottom) {
        top = fade(top);
        bottom = fade(bottom);
        if (w <= 0 || h <= 0 || ((top | bottom) >>> 24) == 0) return;
        float s = scale();
        int x0 = Math.round(x * s), y0 = Math.round(y * s);
        int x1 = Math.round((x + w) * s), y1 = Math.round((y + h) * s);
        if (x1 <= x0 || y1 <= y0) return;
        int T = Math.max(1, thickness);
        int R = Math.max(T, Math.min(Math.round(r * s), Math.min(x1 - x0, y1 - y0) / 2));
        int rows = y1 - y0;
        int cTop = mix(top, bottom, R / (float) Math.max(1, rows));
        int cBottom = mix(top, bottom, 1.0F - R / (float) Math.max(1, rows));
        g.pose().pushMatrix();
        g.pose().scale(1.0F / s, 1.0F / s);
        corners(g, corner(R, T), x0, y0, x1, y1, R, top, bottom);
        if (x1 - x0 > 2 * R) {
            g.fill(x0 + R, y0, x1 - R, y0 + T, top);
            g.fill(x0 + R, y1 - T, x1 - R, y1, bottom);
        }
        if (y1 - y0 > 2 * R) {
            g.fillGradient(x0, y0 + R, x0 + T, y1 - R, cTop, cBottom);
            g.fillGradient(x1 - T, y0 + R, x1, y1 - R, cTop, cBottom);
        }
        g.pose().popMatrix();
    }

    private static final Grid SHADOW_CORNERS = new Grid();

    /**
     * Top-left corner of a soft shadow around a rounded rectangle of corner radius R, spreading B
     * pixels outward: a (R+B) square, zero inside the shape. Made once per (R, B) in screen pixels,
     * so the shadow always follows the shape's own corner.
     */
    private static Identifier shadowCorner(int R, int B) {
        Identifier id = SHADOW_CORNERS.get(R, B);
        if (id != null) return id;
        int n = R + B;
        NativeImage img = new NativeImage(n, n, false);
        for (int py = 0; py < n; py++) {
            for (int px = 0; px < n; px++) {
                float d = (float) Math.hypot(n - (px + 0.5F), n - (py + 0.5F)) - R;
                float t = d <= 0 ? 0 : Math.max(0, 1 - d / B);
                img.setPixel(px, py, Math.round(t * t * 255) << 24);
            }
        }
        id = Identifier.fromNamespaceAndPath("minecraft", "nelian/shadow_" + R + "_" + B);
        final int fr = R, fb = B;
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "nelian_shadow_" + fr + "_" + fb, img));
        SHADOW_CORNERS.put(R, B, id);
        return id;
    }

    /** Soft drop shadow around a rounded rectangle (corner textures + stretched edges). size = spread in GUI pixels. */
    public static void shadow(GuiGraphics g, float x, float y, float w, float h, float r, float size, float alpha) {
        alpha *= FADE;
        if (size <= 0 || alpha <= 0) return;
        float s = scale();
        int x0 = Math.round(x * s), y0 = Math.round(y * s);
        int x1 = Math.round((x + w) * s), y1 = Math.round((y + h) * s);
        int R = Math.max(0, Math.min(Math.round(r * s), Math.min(x1 - x0, y1 - y0) / 2));
        int B = Math.max(2, Math.round(size * s));
        int n = R + B;
        Identifier tex = shadowCorner(R, B);
        int color = alpha(0xFFFFFFFF, alpha * 0.55F);
        int L = x0 - B, T = y0 - B, Rr = x1 + B, Bt = y1 + B;
        int midW = Rr - L - 2 * n, midH = Bt - T - 2 * n;
        g.pose().pushMatrix();
        g.pose().scale(1.0F / s, 1.0F / s);
        // corners (mirrored with negative UV spans)
        g.blit(RenderPipelines.GUI_TEXTURED, tex, L, T, 0, 0, n, n, n, n, n, n, color);
        g.blit(RenderPipelines.GUI_TEXTURED, tex, Rr - n, T, n, 0, n, n, -n, n, n, n, color);
        g.blit(RenderPipelines.GUI_TEXTURED, tex, L, Bt - n, 0, n, n, n, n, -n, n, n, color);
        g.blit(RenderPipelines.GUI_TEXTURED, tex, Rr - n, Bt - n, n, n, n, n, -n, -n, n, n, color);
        // straight edges: the last column / row of the corner, stretched
        if (midW > 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, tex, L + n, T, n - 1, 0, midW, B, 1, B, n, n, color);
            g.blit(RenderPipelines.GUI_TEXTURED, tex, L + n, Bt - B, n - 1, B, midW, B, 1, -B, n, n, color);
        }
        if (midH > 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, tex, L, T + n, 0, n - 1, B, midH, B, 1, n, n, color);
            g.blit(RenderPipelines.GUI_TEXTURED, tex, Rr - B, T + n, B, n - 1, B, midH, -B, 1, n, n, color);
        }
        g.pose().popMatrix();
    }

    /**
     * Frosted glass surface for the 1.21 port: translucent tint, top-lit rim, soft shadow. 1.21 can
     * blur only the whole screen once per frame, so screens blur their background and these sit on
     * top of it; the refraction of the 1.8.9 shader is left out.
     */
    public static void glass(GuiGraphics g, float x, float y, float w, float h, float r, int tint, float shadow, float alpha) {
        shadow(g, x, y, w, h, r, shadow, alpha);
        roundRect(g, x, y, w, h, r, alpha(tint, alpha));
        roundRing(g, x, y, w, h, r, 1, alpha(0x40FFFFFF, alpha), alpha(0x0CFFFFFF, alpha));
    }

    /** Power symbol (quit button). size = diameter in GUI pixels. */
    public static void power(GuiGraphics g, float cx, float cy, float size, int color) {
        Icons.power(g, cx, cy, size, color);
    }

    /** "X" glyph (close / remove), size = width in GUI pixels. */
    public static void cross(GuiGraphics g, float cx, float cy, float size, int color) {
        Icons.close(g, cx, cy, size / 0.72F, color);
    }

    /** Filled circle. */
    public static void dot(GuiGraphics g, float cx, float cy, float r, int color) {
        roundRect(g, cx - r, cy - r, r * 2, r * 2, r, color);
    }

    /** Pill: fully rounded ends. */
    public static void pill(GuiGraphics g, float x, float y, float w, float h, int color) {
        roundRect(g, x, y, w, h, h / 2.0F, color);
    }

    /** One pixel outline (screen pixel) around a rounded rectangle, drawn as a slightly larger shape behind. */
    public static void roundOutline(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
        float p = 1.0F / scale();
        roundRect(g, x - p, y - p, w + 2 * p, h + 2 * p, r + p, color);
    }

    /** Text without shadow. Skips nearly transparent colors (the font draws them opaque). */
    public static void text(GuiGraphics g, String s, float x, float y, int color) {
        color = fade(color);
        if ((color >>> 24) < 4) return;
        g.drawString(font(), s, Math.round(x), Math.round(y), color, false);
    }

    public static void textCentered(GuiGraphics g, String s, float cx, float y, int color) {
        text(g, s, cx - font().width(s) / 2.0F, y, color);
    }

    public static int width(String s) {
        return font().width(s);
    }

    /** Cuts the text to the width and adds "..." when it was longer. */
    public static String ellipsize(String s, int maxWidth) {
        if (font().width(s) <= maxWidth) return s;
        String cut = font().plainSubstrByWidth(s, Math.max(0, maxWidth - font().width("...")));
        return cut + "...";
    }

    /** Multiplies the alpha of an ARGB color. */
    public static int alpha(int argb, float a) {
        int al = Math.round(((argb >>> 24) & 0xFF) * Math.max(0.0F, Math.min(1.0F, a)));
        return (al << 24) | (argb & 0x00FFFFFF);
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16)
                | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }

    /** iOS style switch, 18x10. on = 0..1 (animated position). */
    public static void toggle(GuiGraphics g, float x, float y, float on, float alpha) {
        int track = mix(TOGGLE_OFF, ACCENT, on);
        pill(g, x, y, 18, 10, alpha(track, alpha));
        float knob = x + 1 + on * 8;
        roundRect(g, knob, y + 1, 8, 8, 4, alpha(0xFFFFFFFF, alpha));
    }

    public static boolean inside(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }
}

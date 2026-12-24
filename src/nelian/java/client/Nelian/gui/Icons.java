package client.Nelian.gui;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * The 1.8.9 {@code Glyphs} vector icons for 1.21. Each icon is a signed distance function; it is
 * rasterized once per pixel size into a small white texture (anti-aliased) and then drawn as one
 * tinted quad, so icons stay sharp at every GUI scale and cost almost nothing per frame.
 */
public final class Icons {
    private interface Sdf {
        /** Distance (in icon units, icon size = 1, centre = 0,0) to the shape; negative inside. */
        float d(float x, float y);
    }

    private static final Map<String, Sdf> SHAPES = new HashMap<>();
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();

    private Icons() { }

    // ------------------------------------------------------------------ public API

    public static void grid(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "grid", cx, cy, s, c); }
    public static void sliders(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "sliders", cx, cy, s, c); }
    public static void camera(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "camera", cx, cy, s, c); }
    public static void layout(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "layout", cx, cy, s, c); }
    public static void close(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "close", cx, cy, s, c); }
    public static void search(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "search", cx, cy, s, c); }
    public static void gear(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "gear", cx, cy, s, c); }
    public static void power(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "power", cx, cy, s, c); }
    public static void chevronLeft(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "chevronLeft", cx, cy, s, c); }
    public static void user(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "user", cx, cy, s, c); }
    public static void globe(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "globe", cx, cy, s, c); }
    public static void keyboard(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "keyboard", cx, cy, s, c); }
    public static void play(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "play", cx, cy, s, c); }
    public static void chevronDown(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "chevronDown", cx, cy, s, c); }
    public static void plus(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "plus", cx, cy, s, c); }
    public static void check(GuiGraphics g, float cx, float cy, float s, int c) { draw(g, "check", cx, cy, s, c); }

    /** Draws the icon centred on (cx, cy), s = size in GUI pixels, c = ARGB tint. */
    public static void draw(GuiGraphics g, String name, float cx, float cy, float s, int c) {
        c = Draw.fade(c);
        if ((c >>> 24) == 0 || s <= 0) return;
        float scale = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
        int px = Math.max(4, Math.round(s * scale));
        Identifier tex = texture(name, px);
        if (tex == null) return;
        int x = Math.round(cx * scale - px / 2.0F), y = Math.round(cy * scale - px / 2.0F);
        g.pose().pushMatrix();
        g.pose().scale(1.0F / scale, 1.0F / scale);
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0, 0, px, px, px, px, px, px, c);
        g.pose().popMatrix();
    }

    /** name -> textures by pixel size; looked up for every icon every frame, so no key string is built. */
    private static final Map<String, Identifier[]> BY_SIZE = new HashMap<>();

    private static Identifier texture(String name, int px) {
        Identifier[] sizes = BY_SIZE.get(name);
        if (sizes != null && px < sizes.length && sizes[px] != null) return sizes[px];
        Identifier made = makeTexture(name, px);
        if (made != null) {
            if (sizes == null || px >= sizes.length) {
                sizes = sizes == null ? new Identifier[Math.max(64, px + 1)] : java.util.Arrays.copyOf(sizes, Math.max(px + 1, sizes.length * 2));
                BY_SIZE.put(name, sizes);
            }
            sizes[px] = made;
        }
        return made;
    }

    private static Identifier makeTexture(String name, int px) {
        String key = name.toLowerCase(java.util.Locale.ROOT) + "_" + px;
        Identifier id = TEXTURES.get(key);
        if (id != null) return id;
        Sdf sdf = SHAPES.get(name);
        if (sdf == null) return null;
        NativeImage img = new NativeImage(px, px, false);
        // 3x3 supersampling of the edge band for smooth anti-aliasing
        for (int y = 0; y < px; y++) {
            for (int x = 0; x < px; x++) {
                float cov = 0;
                for (int sy = 0; sy < 3; sy++) {
                    for (int sx = 0; sx < 3; sx++) {
                        float ux = (x + (sx + 0.5F) / 3.0F) / px - 0.5F;
                        float uy = (y + (sy + 0.5F) / 3.0F) / px - 0.5F;
                        float d = sdf.d(ux, uy) * px;
                        cov += Math.max(0, Math.min(1, 0.5F - d));
                    }
                }
                int a = Math.round(cov / 9.0F * 255);
                img.setPixel(x, y, (a << 24) | 0xFFFFFF);
            }
        }
        id = Identifier.fromNamespaceAndPath("minecraft", "nelian/icon/" + key);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "nelian_icon_" + key, img));
        TEXTURES.put(key, id);
        return id;
    }

    // ------------------------------------------------------------------ SDF primitives

    private static float box(float x, float y, float cx, float cy, float hw, float hh, float r) {
        float qx = Math.abs(x - cx) - hw + r, qy = Math.abs(y - cy) - hh + r;
        float ox = Math.max(qx, 0), oy = Math.max(qy, 0);
        return (float) Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(qx, qy), 0) - r;
    }

    private static float circle(float x, float y, float cx, float cy, float r) {
        return (float) Math.hypot(x - cx, y - cy) - r;
    }

    private static float ring(float x, float y, float cx, float cy, float r, float th) {
        return Math.abs(circle(x, y, cx, cy, r)) - th / 2;
    }

    private static float boxOutline(float x, float y, float cx, float cy, float hw, float hh, float r, float th) {
        return Math.abs(box(x, y, cx, cy, hw - th / 2, hh - th / 2, Math.max(0, r - th / 2))) - th / 2;
    }

    /** Capsule from a to b with thickness th. */
    private static float seg(float x, float y, float ax, float ay, float bx, float by, float th) {
        float pax = x - ax, pay = y - ay, bax = bx - ax, bay = by - ay;
        float h = Math.max(0, Math.min(1, (pax * bax + pay * bay) / (bax * bax + bay * bay)));
        return (float) Math.hypot(pax - bax * h, pay - bay * h) - th / 2;
    }

    /** Bar of length len centred on (cx, cy), rotated by deg. */
    private static float rotBar(float x, float y, float cx, float cy, float len, float th, float deg) {
        double a = Math.toRadians(deg);
        float dx = (float) Math.cos(a) * (len - th) / 2, dy = (float) Math.sin(a) * (len - th) / 2;
        return seg(x, y, cx - dx, cy - dy, cx + dx, cy + dy, th);
    }

    private static float union(float a, float b) {
        return Math.min(a, b);
    }

    // ------------------------------------------------------------------ shapes (same geometry as 1.8.9 Glyphs)

    static {
        for (int i = 0; i < NavShapes.NAMES.length; i++) {
            int id = i;
            SHAPES.put(NavShapes.NAMES[i], (x, y) -> NavShapes.distance(id, x, y));
        }
        SHAPES.put("grid", (x, y) -> {
            float gp = 0.1F, q = (0.72F - gp) / 2, o = -0.36F, r = q * 0.3F;
            float d = box(x, y, o + q / 2, o + q / 2, q / 2, q / 2, r);
            d = union(d, box(x, y, o + q + gp + q / 2, o + q / 2, q / 2, q / 2, r));
            d = union(d, box(x, y, o + q / 2, o + q + gp + q / 2, q / 2, q / 2, r));
            d = union(d, circle(x, y, o + q + gp + q / 2, o + q + gp + q / 2, q / 2));
            return d;
        });
        SHAPES.put("sliders", (x, y) -> {
            float th = 0.09F, w = 0.74F, d = Float.MAX_VALUE;
            for (int i = -1; i <= 1; i++) {
                float yy = i * 0.27F;
                d = union(d, seg(x, y, -w / 2 + th / 2, yy, w / 2 - th / 2, yy, th));
                float k = i == -1 ? 0.25F : (i == 0 ? 0.7F : 0.45F);
                d = union(d, circle(x, y, -w / 2 + w * k, yy, th * 1.6F));
            }
            return d;
        });
        SHAPES.put("camera", (x, y) -> {
            float th = 0.09F, w = 0.84F, h = 0.58F, top = -h / 2 + 0.06F;
            float d = boxOutline(x, y, 0, top + h / 2, w / 2, h / 2, 0.13F, th);
            d = union(d, box(x, y, 0, top - 0.12F + 0.07F, 0.16F, 0.07F, 0.05F));
            d = union(d, ring(x, y, 0, top + h / 2, 0.15F, th));
            return d;
        });
        SHAPES.put("layout", (x, y) -> {
            float th = 0.09F, w = 0.78F, h = 0.6F;
            float d = boxOutline(x, y, 0, 0, w / 2, h / 2, 0.14F, th);
            float bw = w * 0.32F, bh = th * 1.4F;
            d = union(d, box(x, y, -w / 2 + th * 2.2F + bw / 2, -h / 2 + th * 2.2F + bh / 2, bw / 2, bh / 2, bh / 2));
            float cw = w * 0.22F;
            d = union(d, box(x, y, w / 2 - th * 2.2F - cw / 2, h / 2 - th * 3.6F + bh / 2, cw / 2, bh / 2, bh / 2));
            return d;
        });
        SHAPES.put("close", (x, y) -> union(rotBar(x, y, 0, 0, 0.72F, 0.11F, 45), rotBar(x, y, 0, 0, 0.72F, 0.11F, -45)));
        SHAPES.put("search", (x, y) -> union(ring(x, y, -0.07F, -0.07F, 0.27F, 0.1F), rotBar(x, y, 0.22F, 0.22F, 0.3F, 0.115F, 45)));
        SHAPES.put("gear", (x, y) -> {
            float th = 0.13F, r = 0.25F, tooth = 0.15F;
            float d = ring(x, y, 0, 0, r, th);
            for (int i = 0; i < 8; i++) {
                double a = Math.toRadians(i * 45);
                float c = (float) Math.cos(a), s = (float) Math.sin(a);
                // rotate point into the tooth's frame
                float lx = x * c + y * s, ly = -x * s + y * c;
                d = union(d, box(lx, ly, r + th * 0.2F + tooth / 2, 0, tooth / 2, tooth / 2, tooth * 0.3F));
            }
            return d;
        });
        SHAPES.put("power", (x, y) -> {
            float r = 0.36F, th = 0.1F, cy = 0.04F;
            float ringD = ring(x, y, 0, cy, r, th);
            // remove the top gap of the arc (-50..230 degrees drawn)
            double ang = Math.toDegrees(Math.atan2(y - cy, x));
            boolean gap = ang < -50 && ang > -130;
            float d = gap ? Float.MAX_VALUE : ringD;
            for (double e : new double[]{-50, 230}) {
                double a = Math.toRadians(e);
                d = union(d, circle(x, y, (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, th / 2));
            }
            return union(d, seg(x, y, 0, -0.44F + th / 2, 0, -0.02F - th / 2, th));
        });
        SHAPES.put("chevronDown", (x, y) -> {
            float th = 0.13F;
            return union(seg(x, y, -0.26F, -0.12F, 0, 0.14F, th), seg(x, y, 0.26F, -0.12F, 0, 0.14F, th));
        });
        SHAPES.put("plus", (x, y) -> {
            float th = 0.12F;
            return union(seg(x, y, -0.3F, 0, 0.3F, 0, th), seg(x, y, 0, -0.3F, 0, 0.3F, th));
        });
        SHAPES.put("check", (x, y) -> {
            float th = 0.13F;
            return union(seg(x, y, -0.28F, 0.02F, -0.08F, 0.22F, th), seg(x, y, -0.08F, 0.22F, 0.3F, -0.18F, th));
        });
        SHAPES.put("chevronLeft", (x, y) -> {
            float th = 0.12F, l = 0.42F;
            return union(rotBar(x, y, 0, -l * 0.33F, l, th, -45), rotBar(x, y, 0, l * 0.33F, l, th, 45));
        });
        SHAPES.put("user", (x, y) -> union(circle(x, y, 0, -0.18F, 0.2F), box(x, y, 0, 0.1F + 0.14F, 0.31F, 0.14F, 0.13F)));
        SHAPES.put("globe", (x, y) -> {
            float r = 0.42F, th = 0.09F;
            float d = ring(x, y, 0, 0, r, th);
            // inner ellipse: scale x so the ring becomes the meridian
            float ew = r * 0.45F;
            float e = (float) (Math.hypot(x / (ew / r), y) - r) * (ew / r);
            d = union(d, Math.abs(e) - th / 2);
            return union(d, seg(x, y, -r, 0, r, 0, th));
        });
        SHAPES.put("keyboard", (x, y) -> {
            // same geometry as the 1.8.9 Glyphs.keyboard: outlined key cap, four keys, a space bar
            float th = 0.09F, w = 0.9F, h = 0.6F, k = 0.1F, gx = w * 0.2F, x0 = -gx * 1.5F;
            float d = boxOutline(x, y, 0, 0, w / 2, h / 2, 0.13F, th);
            for (int i = 0; i < 4; i++) d = union(d, box(x, y, x0 + i * gx, -h * 0.2F, k / 2, k / 2, k * 0.3F));
            return union(d, box(x, y, 0, h * 0.14F + k / 2, w * 0.24F, k / 2, k / 2));
        });
        SHAPES.put("play", (x, y) -> {
            float h = 0.62F, w = h * 0.9F, x0 = -w * 0.38F;
            // triangle (x0,-h/2) (x0,h/2) (x0+w,0)
            float d1 = x0 - x;
            float nx = h / 2, ny = w;
            float len = (float) Math.hypot(nx, ny);
            float d2 = ((x - (x0 + w)) * nx + (y) * ny) / len;
            float d3 = ((x - (x0 + w)) * nx - (y) * ny) / len;
            return Math.max(d1, Math.max(d2, d3));
        });
    }
}

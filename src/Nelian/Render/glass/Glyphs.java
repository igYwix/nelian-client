package client.Nelian.Render.glass;

import client.Nelian.Render.RenderUtil;
import client.Nelian.Render.ShaderRect;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/** Small vector icons drawn from SDF rounded rects, so they stay crisp at any GUI scale. */
public final class Glyphs
{
    private Glyphs() { }

    private static void bar(float x, float y, float w, float h, float r, int c)
    {
        ShaderRect.draw(x, y, w, h, r, r, c, c, 0, 0.0F, 0.0F);
    }

    private static void ring(float cx, float cy, float rad, float th, int c)
    {
        outline(cx - rad - th / 2, cy - rad - th / 2, rad * 2 + th, rad * 2 + th, rad + th / 2, th, c);
    }

    private static void outline(float x, float y, float w, float h, float r, float th, int c)
    {
        RenderUtil.roundedOutlineRectangle(x, y, w, h, r, th, new java.awt.Color(c, true));
        GlStateManager.enableBlend();
    }

    private static void dot(float cx, float cy, float rad, int c)
    {
        bar(cx - rad, cy - rad, rad * 2, rad * 2, rad, c);
    }

    /** Bar of length len and thickness th centred on (cx,cy), rotated by deg. */
    private static void rotBar(float cx, float cy, float len, float th, float deg, int c)
    {
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 0.0F);
        GlStateManager.rotate(deg, 0.0F, 0.0F, 1.0F);
        bar(-len / 2.0F, -th / 2.0F, len, th, th / 2.0F, c);
        GlStateManager.popMatrix();
    }

    private static void arc(float cx, float cy, float rad, float th, float fromDeg, float toDeg, int c)
    {
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
        float inner = rad - th / 2.0F, outer = rad + th / 2.0F;
        int seg = 40;
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        for (int i = 0; i <= seg; i++)
        {
            double a = Math.toRadians(fromDeg + (toDeg - fromDeg) * i / (double) seg);
            float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
            GL11.glVertex2f(cx + cs * outer, cy + sn * outer);
            GL11.glVertex2f(cx + cs * inner, cy + sn * inner);
        }
        GL11.glEnd();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
        // round caps
        double a0 = Math.toRadians(fromDeg), a1 = Math.toRadians(toDeg);
        dot(cx + (float) Math.cos(a0) * rad, cy + (float) Math.sin(a0) * rad, th / 2.0F, c);
        dot(cx + (float) Math.cos(a1) * rad, cy + (float) Math.sin(a1) * rad, th / 2.0F, c);
    }

    public static void play(float cx, float cy, float s, int c)
    {
        float h = s * 0.62F, w = h * 0.9F;
        float x0 = cx - w * 0.38F;
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
        GL11.glEnable(GL11.GL_POLYGON_SMOOTH);
        GL11.glBegin(GL11.GL_TRIANGLES);
        GL11.glVertex2f(x0, cy - h / 2.0F);
        GL11.glVertex2f(x0, cy + h / 2.0F);
        GL11.glVertex2f(x0 + w, cy);
        GL11.glEnd();
        GL11.glDisable(GL11.GL_POLYGON_SMOOTH);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    public static void globe(float cx, float cy, float s, int c)
    {
        float r = s * 0.42F, th = Math.max(1.0F, s * 0.09F);
        ring(cx, cy, r, th, c);
        float ew = r * 0.9F;
        outline(cx - ew / 2.0F, cy - r - th / 2, ew, r * 2 + th, ew / 2.0F, th, c);
        bar(cx - r, cy - th / 2.0F, r * 2, th, th / 2.0F, c);
    }

    /** Signed distance to a shape in icon units (icon size 1, centre 0,0); negative inside. */
    private interface Sdf
    {
        float d(float x, float y);
    }

    /** name -> texture by pixel size; looked up for every icon every frame, so no key string is built. */
    private static final java.util.Map<String, int[]> SDF_TEX = new java.util.HashMap<String, int[]>();

    /**
     * Draws an SDF icon the way 1.21's {@code Icons} does: rasterized once per physical pixel size
     * (3x3 supersampled) into a white texture and drawn as one tinted quad, so edges are smooth at
     * every GUI scale. {@code rotDeg} rotates the quad around its centre.
     */
    private static void sdfIcon(String name, Sdf sdf, float cx, float cy, float s, float rotDeg, int c)
    {
        if ((c >>> 24) == 0 || s <= 0) return;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
        int scale = Math.max(1, new net.minecraft.client.gui.ScaledResolution(mc).getScaleFactor());
        int px = Math.max(4, Math.round(s * scale));
        int[] sizes = SDF_TEX.get(name);
        if (sizes == null || px >= sizes.length)
        {
            sizes = sizes == null ? new int[Math.max(64, px + 1)] : java.util.Arrays.copyOf(sizes, px + 1);
            SDF_TEX.put(name, sizes);
        }
        if (sizes[px] == 0) sizes[px] = rasterize(sdf, px);
        int tex = sizes[px];
        float w = px / (float) scale;
        float x = rotDeg == 0 ? Math.round(cx * scale - px / 2.0F) / (float) scale : cx - w / 2.0F;
        float y = rotDeg == 0 ? Math.round(cy * scale - px / 2.0F) / (float) scale : cy - w / 2.0F;
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.bindTexture(tex);
        GlStateManager.color((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
        boolean rot = rotDeg != 0;
        if (rot)
        {
            GlStateManager.pushMatrix();
            GlStateManager.translate(cx, cy, 0.0F);
            GlStateManager.rotate(rotDeg, 0.0F, 0.0F, 1.0F);
            GlStateManager.translate(-cx, -cy, 0.0F);
        }
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0); GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(0, 1); GL11.glVertex2f(x, y + w);
        GL11.glTexCoord2f(1, 1); GL11.glVertex2f(x + w, y + w);
        GL11.glTexCoord2f(1, 0); GL11.glVertex2f(x + w, y);
        GL11.glEnd();
        if (rot) GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static int rasterize(Sdf sdf, int px)
    {
        net.minecraft.client.renderer.texture.DynamicTexture dt = new net.minecraft.client.renderer.texture.DynamicTexture(px, px);
        int[] data = dt.getTextureData();
        for (int y = 0; y < px; y++)
        {
            for (int x = 0; x < px; x++)
            {
                float cov = 0;
                for (int sy = 0; sy < 3; sy++)
                {
                    for (int sx = 0; sx < 3; sx++)
                    {
                        float ux = (x + (sx + 0.5F) / 3.0F) / px - 0.5F;
                        float uy = (y + (sy + 0.5F) / 3.0F) / px - 0.5F;
                        cov += Math.max(0, Math.min(1, 0.5F - sdf.d(ux, uy) * px));
                    }
                }
                data[y * px + x] = Math.round(cov / 9.0F * 255) << 24 | 0xFFFFFF;
            }
        }
        dt.updateDynamicTexture();
        int id = dt.getGlTextureId();
        GlStateManager.bindTexture(id);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        return id;
    }

    /** Capsule from a to b, thickness th. */
    private static float sdfSeg(float x, float y, float ax, float ay, float bx, float by, float th)
    {
        float pax = x - ax, pay = y - ay, bax = bx - ax, bay = by - ay;
        float h = Math.max(0, Math.min(1, (pax * bax + pay * bay) / (bax * bax + bay * bay)));
        return (float) Math.hypot(pax - bax * h, pay - bay * h) - th / 2;
    }

    private static final Sdf POWER = new Sdf()
    {
        public float d(float x, float y)
        {
            float r = 0.36F, th = 0.1F, cy = 0.04F;
            double ang = Math.toDegrees(Math.atan2(y - cy, x));
            float d = ang < -50 && ang > -130 ? Float.MAX_VALUE
                    : Math.abs((float) Math.hypot(x, y - cy) - r) - th / 2;
            for (double e : new double[] { -50, 230 })
            {
                double a = Math.toRadians(e);
                d = Math.min(d, (float) Math.hypot(x - Math.cos(a) * r, y - (cy + Math.sin(a) * r)) - th / 2);
            }
            return Math.min(d, sdfSeg(x, y, 0, -0.44F + th / 2, 0, -0.02F - th / 2, th));
        }
    };

    private static final Sdf CHEVRON_DOWN = new Sdf()
    {
        public float d(float x, float y)
        {
            float th = 0.13F;
            return Math.min(sdfSeg(x, y, -0.26F, -0.12F, 0, 0.14F, th), sdfSeg(x, y, 0.26F, -0.12F, 0, 0.14F, th));
        }
    };

    private static final Sdf PLUS = new Sdf()
    {
        public float d(float x, float y)
        {
            float th = 0.12F;
            return Math.min(sdfSeg(x, y, -0.3F, 0, 0.3F, 0, th), sdfSeg(x, y, 0, -0.3F, 0, 0.3F, th));
        }
    };

    private static final Sdf CROSS = new Sdf()
    {
        public float d(float x, float y)
        {
            float th = 0.12F, l = 0.24F;
            return Math.min(sdfSeg(x, y, -l, -l, l, l, th), sdfSeg(x, y, -l, l, l, -l, th));
        }
    };

    private static final Sdf CHECK = new Sdf()
    {
        public float d(float x, float y)
        {
            float th = 0.13F;
            return Math.min(sdfSeg(x, y, -0.28F, 0.02F, -0.08F, 0.22F, th), sdfSeg(x, y, -0.08F, 0.22F, 0.3F, -0.18F, th));
        }
    };

    private static final Sdf[] NAV = new Sdf[client.Nelian.gui.NavShapes.NAMES.length];
    static
    {
        for (int i = 0; i < NAV.length; i++)
        {
            final int id = i;
            NAV[i] = (x, y) -> client.Nelian.gui.NavShapes.distance(id, x, y);
        }
    }

    /** Mod menu sidebar icon, {@code id} from {@code NavShapes}. */
    public static void nav(int id, float cx, float cy, float s, int c)
    {
        sdfIcon(client.Nelian.gui.NavShapes.NAMES[id], NAV[id], cx, cy, s, 0, c);
    }

    /** Power icon (main menu quit), smooth SDF like 1.21. */
    public static void power(float cx, float cy, float s, int c)
    {
        sdfIcon("power", POWER, cx, cy, s, 0, c);
    }

    /** Downward chevron; {@code rotDeg} 180 points it up. */
    public static void chevronDown(float cx, float cy, float s, float rotDeg, int c)
    {
        sdfIcon("chevronDown", CHEVRON_DOWN, cx, cy, s, rotDeg, c);
    }

    public static void plusSmooth(float cx, float cy, float s, int c)
    {
        sdfIcon("plus", PLUS, cx, cy, s, 0, c);
    }

    public static void crossSmooth(float cx, float cy, float s, int c)
    {
        sdfIcon("cross", CROSS, cx, cy, s, 0, c);
    }

    public static void checkSmooth(float cx, float cy, float s, int c)
    {
        sdfIcon("check", CHECK, cx, cy, s, 0, c);
    }

    public static void gear(float cx, float cy, float s, int c)
    {
        float th = Math.max(1.0F, s * 0.13F), r = s * 0.25F, tooth = s * 0.15F;
        ring(cx, cy, r, th, c);
        for (int i = 0; i < 8; i++)
        {
            GlStateManager.pushMatrix();
            GlStateManager.translate(cx, cy, 0.0F);
            GlStateManager.rotate(i * 45.0F, 0.0F, 0.0F, 1.0F);
            bar(r + th * 0.2F, -tooth / 2.0F, tooth, tooth, tooth * 0.3F, c);
            GlStateManager.popMatrix();
        }
    }

    public static void user(float cx, float cy, float s, int c)
    {
        float hr = s * 0.2F;
        dot(cx, cy - s * 0.18F, hr, c);
        float bw = s * 0.62F, bh = s * 0.28F;
        ShaderRect.draw(cx - bw / 2.0F, cy + s * 0.1F, bw, bh, bh * 0.9F, 1.0F, c, c, 0, 0.0F, 0.0F);
    }

    public static void grid(float cx, float cy, float s, int c)
    {
        float g = s * 0.1F, q = (s * 0.72F - g) / 2.0F, x = cx - s * 0.36F, y = cy - s * 0.36F, r = q * 0.3F;
        bar(x, y, q, q, r, c);
        bar(x + q + g, y, q, q, r, c);
        bar(x, y + q + g, q, q, r, c);
        bar(x + q + g, y + q + g, q, q, q / 2.0F, c);
    }

    public static void layout(float cx, float cy, float s, int c)
    {
        float th = Math.max(1.0F, s * 0.09F), w = s * 0.78F, h = s * 0.6F;
        outline(cx - w / 2, cy - h / 2, w, h, s * 0.14F, th, c);
        bar(cx - w / 2 + th * 2.2F, cy - h / 2 + th * 2.2F, w * 0.32F, th * 1.4F, th * 0.7F, c);
        bar(cx + w / 2 - th * 2.2F - w * 0.22F, cy + h / 2 - th * 3.6F, w * 0.22F, th * 1.4F, th * 0.7F, c);
    }

    public static void camera(float cx, float cy, float s, int c)
    {
        float th = Math.max(1.0F, s * 0.09F), w = s * 0.84F, h = s * 0.58F;
        float top = cy - h / 2 + s * 0.06F;
        outline(cx - w / 2, top, w, h, s * 0.13F, th, c);
        bar(cx - s * 0.16F, top - s * 0.12F, s * 0.32F, s * 0.14F, s * 0.05F, c);
        ring(cx, top + h / 2, s * 0.15F, th, c);
    }

    public static void close(float cx, float cy, float s, int c)
    {
        float th = Math.max(1.0F, s * 0.11F);
        rotBar(cx, cy, s * 0.72F, th, 45.0F, c);
        rotBar(cx, cy, s * 0.72F, th, -45.0F, c);
    }

    public static void search(float cx, float cy, float s, int c)
    {
        float r = s * 0.27F, th = Math.max(1.0F, s * 0.1F);
        ring(cx - s * 0.07F, cy - s * 0.07F, r, th, c);
        rotBar(cx + s * 0.22F, cy + s * 0.22F, s * 0.3F, th * 1.15F, 45.0F, c);
    }

    public static void chevronLeft(float cx, float cy, float s, int c)
    {
        float th = Math.max(1.0F, s * 0.12F), l = s * 0.42F;
        rotBar(cx, cy - l * 0.33F, l, th, -45.0F, c);
        rotBar(cx, cy + l * 0.33F, l, th, 45.0F, c);
    }

    public static void sliders(float cx, float cy, float s, int c)
    {
        float th = Math.max(1.0F, s * 0.09F), w = s * 0.74F;
        for (int i = -1; i <= 1; i++)
        {
            float y = cy + i * s * 0.27F;
            bar(cx - w / 2, y - th / 2, w, th, th / 2, c & 0x99FFFFFF);
            float k = i == -1 ? 0.25F : (i == 0 ? 0.7F : 0.45F);
            dot(cx - w / 2 + w * k, y, th * 1.6F, c);
        }
    }

    public static void keyboard(float cx, float cy, float s, int c)
    {
        float th = Math.max(1.0F, s * 0.09F), w = s * 0.9F, h = s * 0.6F;
        outline(cx - w / 2, cy - h / 2, w, h, s * 0.13F, th, c);
        float k = s * 0.1F, gx = w * 0.2F, x0 = cx - gx * 1.5F;
        for (int i = 0; i < 4; i++)
        {
            bar(x0 + i * gx - k / 2, cy - h * 0.2F - k / 2, k, k, k * 0.3F, c);
        }
        bar(cx - w * 0.24F, cy + h * 0.14F, w * 0.48F, k, k * 0.5F, c);
    }
}

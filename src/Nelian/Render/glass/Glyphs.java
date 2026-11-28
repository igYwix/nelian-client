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

    public static void power(float cx, float cy, float s, int c)
    {
        float r = s * 0.36F, th = Math.max(1.0F, s * 0.1F);
        arc(cx, cy + s * 0.04F, r, th, -50.0F, 230.0F, c);
        bar(cx - th / 2.0F, cy - s * 0.44F, th, s * 0.42F, th / 2.0F, c);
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

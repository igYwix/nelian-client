package client.Nelian.cosmetics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/**
 * Nelian's own cosmetics, built from boxes in head pixel units (1 = 1/16 block). The origin is
 * the centre of the top of the head; negative y is up, negative z is the face side. Parts are
 * tinted with a colour over a faint pixel-noise texture so they read as Minecraft blocks.
 */
final class CosmeticShapes {
    private static ResourceLocation noise;

    private CosmeticShapes() { }

    // ---- hats ------------------------------------------------------------------------------

    static void crown() {
        int gold = 0xFFE8B931, ruby = 0xFFD8324A, sapphire = 0xFF3C6FE0;
        begin(gold);
        // band (hollow, the hair shows through the top)
        box(-4.8F, -2.2F, -4.8F, 4.8F, 0.6F, -4.2F);
        box(-4.8F, -2.2F, 4.2F, 4.8F, 0.6F, 4.8F);
        box(-4.8F, -2.2F, -4.2F, -4.2F, 0.6F, 4.2F);
        box(4.2F, -2.2F, -4.2F, 4.8F, 0.6F, 4.2F);
        // corner points
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                float x = sx * 4.2F, z = sz * 4.2F;
                box(x - 0.6F, -3.4F, z - 0.6F, x + 0.6F, -2.2F, z + 0.6F);
                box(x - 0.3F, -4.0F, z - 0.3F, x + 0.3F, -3.4F, z + 0.3F);
            }
        }
        // middle points, one per side
        box(-0.7F, -3.8F, -4.8F, 0.7F, -2.2F, -4.2F);
        box(-0.35F, -4.6F, -4.8F, 0.35F, -3.8F, -4.2F);
        box(-0.7F, -3.8F, 4.2F, 0.7F, -2.2F, 4.8F);
        box(-0.35F, -4.6F, 4.2F, 0.35F, -3.8F, 4.8F);
        box(-4.8F, -3.8F, -0.7F, -4.2F, -2.2F, 0.7F);
        box(-4.8F, -4.6F, -0.35F, -4.2F, -3.8F, 0.35F);
        box(4.2F, -3.8F, -0.7F, 4.8F, -2.2F, 0.7F);
        box(4.2F, -4.6F, -0.35F, 4.8F, -3.8F, 0.35F);
        end();
        begin(ruby);
        box(-0.7F, -1.5F, -5.05F, 0.7F, -0.1F, -4.8F);
        end();
        begin(sapphire);
        box(-0.6F, -1.4F, 4.8F, 0.6F, -0.2F, 5.05F);
        box(-5.05F, -1.4F, -0.6F, -4.8F, -0.2F, 0.6F);
        box(4.8F, -1.4F, -0.6F, 5.05F, -0.2F, 0.6F);
        end();
    }

    static void witchHat() {
        int cloth = 0xFF2B2635, band = 0xFF6F5FD0, buckle = 0xFFE8B931;
        begin(cloth);
        box(-6.6F, -0.5F, -6.6F, 6.6F, 0.1F, 6.6F);           // brim
        box(-4.6F, -2.5F, -4.6F, 4.6F, -0.5F, 4.6F);
        box(-3.8F, -4.3F, -3.6F, 3.8F, -2.5F, 4.0F);
        box(-3.0F, -6.0F, -2.6F, 3.0F, -4.3F, 3.4F);          // the cone leans back as it rises
        box(-2.2F, -7.5F, -1.4F, 2.2F, -6.0F, 3.0F);
        box(-1.4F, -8.7F, 0.0F, 1.4F, -7.5F, 2.8F);
        box(-0.7F, -9.6F, 1.6F, 0.7F, -8.7F, 3.0F);
        end();
        begin(band);
        box(-4.75F, -1.7F, -4.75F, 4.75F, -0.5F, 4.75F);
        end();
        begin(buckle);
        box(-1.1F, -1.9F, -4.95F, 1.1F, -0.3F, -4.75F);
        end();
    }

    static void beanie(int color) {
        int cuff = shade(color, 0.82F), pom = mix(color, 0xFFFFFFFF, 0.75F);
        begin(color);
        box(-4.65F, -1.4F, -4.65F, 4.65F, 1.6F, 4.65F);
        box(-4.1F, -2.2F, -4.1F, 4.1F, -1.4F, 4.1F);
        box(-3.2F, -2.7F, -3.2F, 3.2F, -2.2F, 3.2F);
        end();
        begin(cuff);
        box(-4.9F, 0.6F, -4.9F, 4.9F, 2.8F, 4.9F);
        end();
        begin(pom);
        box(-1.2F, -4.6F, -1.2F, 1.2F, -2.6F, 1.2F);
        end();
    }

    // ---- body ------------------------------------------------------------------------------

    /**
     * Knitted scarf, in body pixel space: origin at the neck (top centre of the body), -y up, -z front.
     * It wraps the neck and one end hangs down the chest, striped, with a fringe.
     * {@code grow} pushes it out over a chestplate (armour is 1 pixel bigger than the body).
     */
    static void scarf(int color, float grow) {
        int stripe = mix(color, 0xFFFFFFFF, 0.8F), fringe = shade(color, 0.78F);
        float x = 4.45F + grow, z = 2.7F + grow, f = -z;
        begin(color);
        box(-x, -0.5F, -z, x, 1.7F, z);                     // around the neck
        box(0.8F, 0.2F, f - 0.6F, 3.4F, 2.6F, f + 0.1F);    // knot
        box(1.2F, 2.6F, f - 0.45F, 3.0F, 8.3F, f + 0.05F);  // the hanging end
        end();
        begin(stripe);
        box(1.17F, 4.4F, f - 0.48F, 3.03F, 5.1F, f + 0.02F);
        box(1.17F, 6.3F, f - 0.48F, 3.03F, 7.0F, f + 0.02F);
        end();
        begin(fringe);
        for (int i = 0; i < 4; i++) {
            float fx = 1.25F + i * 0.47F;
            box(fx, 8.3F, f - 0.38F, fx + 0.3F, 9.2F, f - 0.02F);
        }
        end();
    }

    // ---- extras ----------------------------------------------------------------------------

    static void catEars(int color) {
        int inner = 0xFFF4A8B9;
        for (int side = -1; side <= 1; side += 2) {
            float cx = side * 2.7F, lean = side * 0.25F;
            begin(color);
            box(cx - 1.4F, -1.3F, -1.7F, cx + 1.4F, 0.3F, -0.7F);
            box(cx + lean - 0.95F, -2.3F, -1.6F, cx + lean + 0.95F, -1.3F, -0.8F);
            box(cx + 2 * lean - 0.5F, -3.1F, -1.5F, cx + 2 * lean + 0.5F, -2.3F, -0.9F);
            end();
            begin(inner);
            box(cx - 0.8F, -1.7F, -1.8F, cx + 0.8F, 0.0F, -1.7F);
            box(cx + lean - 0.4F, -2.4F, -1.7F, cx + lean + 0.4F, -1.7F, -1.6F);
            end();
        }
    }

    /** Glowing ring above the head. {@code time} is in ticks and only moves it up and down a little. */
    static void halo(int color, float time) {
        float y = -3.4F - (float) Math.sin(time * 0.08F) * 0.35F;
        float lx = OpenGlHelper.lastBrightnessX, ly = OpenGlHelper.lastBrightnessY;
        boolean blend = GlStateManager.isBlendEnabled(); // cached: glIsEnabled is a driver sync
        GlStateManager.disableLighting();
        GlStateManager.disableTexture2D();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

        color(color, 1.0F);
        ring(y, 3.3F, 4.5F, 0.5F);

        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GlStateManager.depthMask(false);
        color(color, 0.22F);
        ring(y, 2.7F, 5.1F, 1.1F);
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        if (!blend) GlStateManager.disableBlend();

        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lx, ly);
        GlStateManager.enableTexture2D();
        GlStateManager.enableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    // ---- mesh helpers ----------------------------------------------------------------------

    private static void begin(int color) {
        bindNoise();
        color(color, 1.0F);
        Tessellator.getInstance().getWorldRenderer().begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
    }

    private static void end() {
        Tessellator.getInstance().draw();
    }

    private static void color(int c, float alpha) {
        GlStateManager.color(((c >> 16) & 255) / 255.0F, ((c >> 8) & 255) / 255.0F, (c & 255) / 255.0F, alpha);
    }

    /** Axis-aligned box; UVs follow the pixel grid so the noise texture lines up with it. */
    private static void box(float x0, float y0, float z0, float x1, float y1, float z1) {
        WorldRenderer w = Tessellator.getInstance().getWorldRenderer();
        final float t = 1.0F / 16.0F;
        // top (-y) and bottom (+y)
        quad(w, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, x0 * t, z0 * t, x1 * t, z1 * t, 0, -1, 0);
        quad(w, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, x0 * t, z1 * t, x1 * t, z0 * t, 0, 1, 0);
        // front (-z) and back (+z)
        quad(w, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0 * t, y1 * t, x1 * t, y0 * t, 0, 0, -1);
        quad(w, x1, y1, z1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1 * t, y1 * t, x0 * t, y0 * t, 0, 0, 1);
        // sides
        quad(w, x0, y1, z1, x0, y1, z0, x0, y0, z0, x0, y0, z1, z1 * t, y1 * t, z0 * t, y0 * t, -1, 0, 0);
        quad(w, x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0, z0 * t, y1 * t, z1 * t, y0 * t, 1, 0, 0);
    }

    private static void quad(WorldRenderer w,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float u0, float v0, float u1, float v1, float nx, float ny, float nz) {
        w.pos(ax, ay, az).tex(u0, v0).normal(nx, ny, nz).endVertex();
        w.pos(bx, by, bz).tex(u1, v0).normal(nx, ny, nz).endVertex();
        w.pos(cx, cy, cz).tex(u1, v1).normal(nx, ny, nz).endVertex();
        w.pos(dx, dy, dz).tex(u0, v1).normal(nx, ny, nz).endVertex();
    }

    /** Flat ring around the y axis at height {@code y}, {@code h} thick. */
    private static void ring(float y, float rIn, float rOut, float h) {
        final int n = 32;
        float y0 = y - h / 2.0F, y1 = y + h / 2.0F;
        WorldRenderer w = Tessellator.getInstance().getWorldRenderer();
        w.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_NORMAL);
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            w.pos(c0 * rIn, y0, s0 * rIn).normal(0, -1, 0).endVertex();
            w.pos(c1 * rIn, y0, s1 * rIn).normal(0, -1, 0).endVertex();
            w.pos(c1 * rOut, y0, s1 * rOut).normal(0, -1, 0).endVertex();
            w.pos(c0 * rOut, y0, s0 * rOut).normal(0, -1, 0).endVertex();

            w.pos(c0 * rOut, y1, s0 * rOut).normal(0, 1, 0).endVertex();
            w.pos(c1 * rOut, y1, s1 * rOut).normal(0, 1, 0).endVertex();
            w.pos(c1 * rIn, y1, s1 * rIn).normal(0, 1, 0).endVertex();
            w.pos(c0 * rIn, y1, s0 * rIn).normal(0, 1, 0).endVertex();

            w.pos(c0 * rOut, y0, s0 * rOut).normal(c0, 0, s0).endVertex();
            w.pos(c1 * rOut, y0, s1 * rOut).normal(c1, 0, s1).endVertex();
            w.pos(c1 * rOut, y1, s1 * rOut).normal(c1, 0, s1).endVertex();
            w.pos(c0 * rOut, y1, s0 * rOut).normal(c0, 0, s0).endVertex();

            w.pos(c0 * rIn, y1, s0 * rIn).normal(-c0, 0, -s0).endVertex();
            w.pos(c1 * rIn, y1, s1 * rIn).normal(-c1, 0, -s1).endVertex();
            w.pos(c1 * rIn, y0, s1 * rIn).normal(-c1, 0, -s1).endVertex();
            w.pos(c0 * rIn, y0, s0 * rIn).normal(-c0, 0, -s0).endVertex();
        }
        Tessellator.getInstance().draw();
    }

    private static void bindNoise() {
        if (noise == null) {
            DynamicTexture tex = new DynamicTexture(16, 16);
            int[] px = tex.getTextureData();
            Random r = new Random(0x4E454C49L);
            for (int i = 0; i < px.length; i++) {
                int v = 222 + r.nextInt(34);
                px[i] = 0xFF000000 | v << 16 | v << 8 | v;
            }
            tex.updateDynamicTexture();
            noise = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("nelian_cosmetic_noise", tex);
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(noise);
    }

    private static int shade(int c, float f) {
        return 0xFF000000 | Math.round(((c >> 16) & 255) * f) << 16 | Math.round(((c >> 8) & 255) * f) << 8 | Math.round((c & 255) * f);
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }
}

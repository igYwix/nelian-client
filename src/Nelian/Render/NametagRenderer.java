package client.Nelian.Render;

import client.Nelian.BadgeManager;
import client.Nelian.Nelianoptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.src.Config;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Nametags mod (id 2). Draws entity labels with the same backgrounds the HUD widgets use
 * (flat rounded surface, tint, hairline border) or the vanilla box, and decides whether the
 * local player's own nametag is shown.
 *
 * Everything is laid out in label space: the text row sits at y 0..8, centred on x = 0,
 * exactly like vanilla. The settings page preview calls {@link #drawFlat} with the same layout.
 */
public final class NametagRenderer {

    public static final int STYLE_NONE = 0;
    public static final int STYLE_VANILLA = 1;
    public static final int STYLE_HUD = 2;
    public static final String[] STYLE_NAMES = {"None", "Vanilla", "HUD"};

    static final ResourceLocation BADGE_TEX = new ResourceLocation("textures/gui/logo.png");
    static final float BASE_SCALE = 0.02666667F;
    static final float SNEAK_DROP = 9.374999F;
    static final float ROW_BOTTOM = 8.0F;
    static final int BADGE_W = 11;
    static final int HUD_PAD_X = 3;
    static final int HUD_PAD_Y = 2;
    static final int BORDER = 0x24FFFFFF;
    static final int TEXT_FAINT = 0x20FFFFFF;

    private NametagRenderer() { }

    public static boolean active() {
        return Nelianoptions.nametagsEnabled;
    }

    /** Own nametag: only with the mod on, its toggle on, and never on the inventory preview. */
    public static boolean showOwn(RenderManager rm) {
        return Nelianoptions.nametagsEnabled && Nelianoptions.nametagShowOwn && rm.isRenderShadow();
    }

    /**
     * World label. {@code y} is the entity's feet in render space (child offset already applied).
     */
    public static void renderWorld(RenderManager rm, FontRenderer fr, Entity entity, String str,
                                   double x, double y, double z, boolean sneaking) {
        widthStr = null; // width memo is per label
        float maxDist = Nelianoptions.nametagMaxDistance;
        if (maxDist < 64.0F && x * x + y * y + z * z > maxDist * maxDist) return;
        float k = Nelianoptions.nametagScale;
        float s = BASE_SCALE * k;
        boolean badge = hasBadge(entity, str);

        if (!sneaking && NametagBatch.collecting()) {
            // drawn with every other label after the translucent blocks (NametagBatch.flush)
            float lift = ROW_BOTTOM / k - ROW_BOTTOM;
            if ("deadmau5".equals(str)) lift -= 10.0F;
            float w = contentWidth(fr, str, badge);
            float l = -w / 2.0F;
            NametagBatch.add(fr, str, (float) x, (float) y + entity.height + 0.5F, (float) z, lift,
                    l + (badge ? BADGE_W : 0), l, w, badge);
            return;
        }
        if (NametagBatch.defer(() -> renderWorld(rm, fr, entity, str, x, y, z, sneaking))) return;

        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) y + entity.height + 0.5F, (float) z);
        GL11.glNormal3f(0.0F, 1.0F, 0.0F);
        float viewY = rm.playerViewY;
        float viewX = rm.playerViewX;
        if (FreeLookRenderer.isActive()) {
            viewY = FreeLookRenderer.getCameraYaw();
            viewX = FreeLookRenderer.getCameraPitch();
        }
        GlStateManager.rotate(-viewY, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(viewX, 1.0F, 0.0F, 0.0F);
        GlStateManager.scale(-s, -s, s);
        // Keep the bottom edge where vanilla puts it, so a bigger tag grows upwards, not into the head.
        float lift = ROW_BOTTOM / k - ROW_BOTTOM;
        if (sneaking) lift += SNEAK_DROP / k;
        if ("deadmau5".equals(str)) lift -= 10.0F;
        GlStateManager.translate(0.0F, lift, 0.0F);

        boolean seeThrough = Nelianoptions.nametagThroughWalls && !sneaking;
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        if (seeThrough) GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        drawBackground(fr, str, badge);

        float tx = textX(fr, str, badge);
        if (sneaking) {
            // Vanilla: crouching players only get the faint, depth-tested text.
            GlStateManager.depthMask(true);
            fr.drawString(str, tx, 0.0F, TEXT_FAINT, false);
        } else {
            if (seeThrough) fr.drawString(str, tx, 0.0F, TEXT_FAINT, false);
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            fr.drawString(str, tx, 0.0F, 0xFFFFFFFF, Nelianoptions.nametagTextShadow);
        }
        if (badge) drawBadge(fr, str);

        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    /** Settings preview: background, text and badge at the origin with the current options. */
    public static void drawFlat(FontRenderer fr, String str, boolean badge) {
        widthStr = null;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        drawBackground(fr, str, badge);
        fr.drawString(str, textX(fr, str, badge), 0.0F, 0xFFFFFFFF, Nelianoptions.nametagTextShadow);
        if (badge) drawBadge(fr, str);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static boolean hasBadge(Entity entity, String str) {
        // Badge lookup first: getDisplayName() builds a chat component (team format, hover event)
        // and most players have no badge, so the string compare only runs for those who do.
        return entity instanceof EntityPlayer
                && BadgeManager.hasBadge(entity.getUniqueID())
                && str.equals(entity.getNameTagText());
    }

    // ------------------------------------------------------------------ layout

    private static FontRenderer widthFont;
    private static String widthStr;
    private static int widthValue;

    /** One label asks for its width up to four times; measure it once (same string instance). */
    private static float contentWidth(FontRenderer fr, String str, boolean badge) {
        if (str != widthStr || fr != widthFont) {
            widthStr = str;
            widthFont = fr;
            widthValue = NametagBatch.width(fr, str);
        }
        return widthValue + (badge ? BADGE_W : 0);
    }

    private static float left(FontRenderer fr, String str, boolean badge) {
        return -contentWidth(fr, str, badge) / 2.0F;
    }

    private static float textX(FontRenderer fr, String str, boolean badge) {
        return left(fr, str, badge) + (badge ? BADGE_W : 0);
    }

    static int fillColor() {
        int a = Math.round(Math.max(0, Math.min(100, Nelianoptions.nametagBgOpacity)) * 2.55F);
        return (a << 24) | (Nelianoptions.nametagBgColor & 0xFFFFFF);
    }

    private static void drawBackground(FontRenderer fr, String str, boolean badge) {
        int style = Nelianoptions.nametagBackground;
        int fill = fillColor();
        if (style == STYLE_NONE || (fill >>> 24) == 0) return;

        float l = left(fr, str, badge);
        float w = contentWidth(fr, str, badge);
        if (style == STYLE_VANILLA) {
            GlStateManager.disableTexture2D();
            quad(l - 1.0F, -1.0F, l + w + 1.0F, 8.0F, fill);
            GlStateManager.enableTexture2D();
            return;
        }

        float bx = l - HUD_PAD_X, by = -HUD_PAD_Y;
        float bw = w + HUD_PAD_X * 2, bh = 7.0F + HUD_PAD_Y * 2;
        float r = Math.max(0.0F, Math.min(Nelianoptions.nametagRadius, bh / 2.0F));
        int border = Nelianoptions.nametagBorder ? BORDER : 0;

        if (Config.isShaders()) {
            // Shader packs own the GL program while entities render; stay on plain geometry.
            GlStateManager.disableTexture2D();
            roundedFill(bx, by, bw, bh, r, fill);
            if (border != 0) roundedRing(bx, by, bw, bh, r, 0.75F, border);
            GlStateManager.enableTexture2D();
        } else {
            ShaderRect.draw(bx, by, bw, bh, r, r, fill, fill, border, border != 0 ? 0.75F : 0.0F, 0.0F);
        }
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void drawBadge(FontRenderer fr, String str) {
        float l = left(fr, str, true);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(BADGE_TEX);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(7, DefaultVertexFormats.POSITION_TEX);
        wr.pos(l, -1.0D, 0.0D).tex(0.0D, 0.0D).endVertex();
        wr.pos(l, 8.0D, 0.0D).tex(0.0D, 1.0D).endVertex();
        wr.pos(l + 9.0D, 8.0D, 0.0D).tex(1.0D, 1.0D).endVertex();
        wr.pos(l + 9.0D, -1.0D, 0.0D).tex(1.0D, 0.0D).endVertex();
        t.draw();
    }

    // ------------------------------------------------------------------ geometry fallback

    private static final int CORNER_SEGMENTS = 6;

    private static void quad(float x1, float y1, float x2, float y2, int argb) {
        float a = (argb >>> 24) / 255.0F, r = (argb >> 16 & 255) / 255.0F,
                g = (argb >> 8 & 255) / 255.0F, b = (argb & 255) / 255.0F;
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(x1, y1, 0.0D).color(r, g, b, a).endVertex();
        wr.pos(x1, y2, 0.0D).color(r, g, b, a).endVertex();
        wr.pos(x2, y2, 0.0D).color(r, g, b, a).endVertex();
        wr.pos(x2, y1, 0.0D).color(r, g, b, a).endVertex();
        t.draw();
    }

    /** Perimeter of a rounded rect, clockwise from the top-left corner. */
    private static float[] perimeter(float x, float y, float w, float h, float r) {
        float[] cx = {x + r, x + w - r, x + w - r, x + r};
        float[] cy = {y + r, y + r, y + h - r, y + h - r};
        float[] start = {180.0F, 270.0F, 0.0F, 90.0F};
        float[] out = new float[4 * (CORNER_SEGMENTS + 1) * 2];
        int n = 0;
        for (int c = 0; c < 4; c++) {
            for (int i = 0; i <= CORNER_SEGMENTS; i++) {
                double ang = Math.toRadians(start[c] + 90.0F * i / CORNER_SEGMENTS);
                out[n++] = cx[c] + (float) Math.cos(ang) * r;
                out[n++] = cy[c] + (float) Math.sin(ang) * r;
            }
        }
        return out;
    }

    private static void roundedFill(float x, float y, float w, float h, float r, int argb) {
        float a = (argb >>> 24) / 255.0F, cr = (argb >> 16 & 255) / 255.0F,
                g = (argb >> 8 & 255) / 255.0F, b = (argb & 255) / 255.0F;
        float[] p = perimeter(x, y, w, h, r);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(x + w / 2.0F, y + h / 2.0F, 0.0D).color(cr, g, b, a).endVertex();
        for (int i = 0; i < p.length; i += 2) wr.pos(p[i], p[i + 1], 0.0D).color(cr, g, b, a).endVertex();
        wr.pos(p[0], p[1], 0.0D).color(cr, g, b, a).endVertex();
        t.draw();
    }

    private static void roundedRing(float x, float y, float w, float h, float r, float bw, int argb) {
        float a = (argb >>> 24) / 255.0F, cr = (argb >> 16 & 255) / 255.0F,
                g = (argb >> 8 & 255) / 255.0F, b = (argb & 255) / 255.0F;
        float[] o = perimeter(x, y, w, h, r);
        float[] in = perimeter(x + bw, y + bw, w - bw * 2, h - bw * 2, Math.max(0.0F, r - bw));
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= o.length; i += 2) {
            int j = i % o.length;
            wr.pos(o[j], o[j + 1], 0.0D).color(cr, g, b, a).endVertex();
            wr.pos(in[j], in[j + 1], 0.0D).color(cr, g, b, a).endVertex();
        }
        t.draw();
    }
}

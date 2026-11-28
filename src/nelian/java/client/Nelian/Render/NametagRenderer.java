package client.Nelian.Render;

import client.Nelian.BadgeManager;
import client.Nelian.Nelianoptions;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Nametags mod (id 2), port of the 1.8.9 class: entity labels with the HUD background (rounded,
 * tinted, hairline border) or the vanilla box, a bigger/smaller scale, optional text shadow,
 * see-through text and the Nelian badge; also decides whether your own nametag is shown.
 *
 * 1.21 collects labels first and draws them later ({@code NameTagFeatureRenderer}). With the mod on,
 * {@code NameTagFeatureRenderer.Storage.add} hands every label to {@link #add} instead of the vanilla
 * lists, and {@code render} calls {@link Tags#render}. Layout is in label space like vanilla: the
 * text row is y 0..8, centred on x = 0.
 */
public final class NametagRenderer {
    public static final int STYLE_NONE = 0;
    public static final int STYLE_VANILLA = 1;
    public static final int STYLE_HUD = 2;
    public static final String[] STYLE_NAMES = {"None", "Vanilla", "HUD"};

    public static final Identifier BADGE_TEX = Identifier.withDefaultNamespace("textures/nelian/logo.png");
    private static final float BASE_SCALE = 0.025F;
    private static final float ROW_BOTTOM = 8.0F;
    private static final int BADGE_W = 11;
    private static final int HUD_PAD_X = 3;
    private static final int HUD_PAD_Y = 2;
    private static final int BORDER = 0x24FFFFFF;
    private static final int TEXT_FAINT = 0x20FFFFFF;
    private static final int CORNER_SEGMENTS = 6;

    /** Set by the entity renderers around the player's name submit (not the score line). */
    public static boolean nextBadge;
    /** Set around labels that always use the Nelian style (TNT Timer), even with the mod off. */
    public static boolean forceStyle;

    private NametagRenderer() { }

    public static boolean active() {
        return Nelianoptions.nametagsEnabled;
    }

    /** {@code LivingEntityRenderer.shouldShowName}: your own label in third person. */
    public static boolean showOwn(Entity entity) {
        return Nelianoptions.nametagsEnabled && Nelianoptions.nametagShowOwn && entity == Minecraft.getInstance().player;
    }

    public static boolean hasBadge(Entity entity) {
        return entity instanceof Player && BadgeManager.hasBadge(entity.getUUID());
    }

    // ------------------------------------------------------------------ collecting

    private record Tag(Matrix4f pose, Component text, float left, int light, boolean badge, boolean discrete, double distanceSq) { }

    /** One per {@code NameTagFeatureRenderer.Storage}. */
    public static final class Tags {
        private final List<Tag> tags = new ArrayList<>();

        public void clear() {
            this.tags.clear();
        }

        /** Same arguments as {@code Storage.add}; {@code seeThrough} is vanilla's "not sneaking". */
        public void add(PoseStack pose, Vec3 pos, int y, Component text, boolean seeThrough, int light, double distanceSq, CameraRenderState camera) {
            add(pose, pos, y, text, !seeThrough, light, distanceSq, camera, nextBadge);
        }

        public void add(PoseStack pose, Vec3 pos, int y, Component text, boolean discrete, int light, double distanceSq, CameraRenderState camera, boolean badge) {
            Font font = Minecraft.getInstance().font;
            float k = Nelianoptions.nametagScale;
            pose.pushPose();
            pose.translate(pos.x, pos.y + 0.5, pos.z);
            pose.mulPose(camera.orientation);
            pose.scale(BASE_SCALE * k, -BASE_SCALE * k, BASE_SCALE * k);
            // Keep the bottom edge where vanilla puts it, so a bigger tag grows upwards, not into the head.
            pose.translate(0.0F, ROW_BOTTOM / k - ROW_BOTTOM + y, 0.0F);
            float left = -(font.width(text) + (badge ? BADGE_W : 0)) / 2.0F;
            this.tags.add(new Tag(new Matrix4f(pose.last().pose()), text, left, light, badge, discrete, distanceSq));
            pose.popPose();
        }

        public void render(MultiBufferSource.BufferSource buffers, Font font) {
            if (this.tags.isEmpty()) return;
            this.tags.sort(Comparator.comparingDouble(Tag::distanceSq).reversed());
            boolean throughWalls = Nelianoptions.nametagThroughWalls;
            // pass 1: through walls (faint text over its background, no depth test)
            if (throughWalls) {
                for (Tag t : this.tags) {
                    if (t.discrete) continue;
                    background(buffers.getBuffer(RenderTypes.textBackgroundSeeThrough()), t.pose, font, t);
                    font.drawInBatch(t.text, textX(t), 0.0F, TEXT_FAINT, false, t.pose, buffers, Font.DisplayMode.SEE_THROUGH, 0, t.light);
                }
            }
            // pass 2: depth tested
            for (Tag t : this.tags) {
                if (t.discrete) {
                    background(buffers.getBuffer(RenderTypes.textBackground()), t.pose, font, t);
                    font.drawInBatch(t.text, textX(t), 0.0F, TEXT_FAINT, false, t.pose, buffers, Font.DisplayMode.NORMAL, 0, t.light);
                } else {
                    if (!throughWalls) background(buffers.getBuffer(RenderTypes.textBackground()), t.pose, font, t);
                    font.drawInBatch(t.text, textX(t), 0.0F, -1, Nelianoptions.nametagTextShadow, t.pose, buffers, Font.DisplayMode.NORMAL, 0,
                            LightTexture.lightCoordsWithEmission(t.light, 2));
                }
                if (t.badge) badge(buffers.getBuffer(RenderTypes.text(BADGE_TEX)), t.pose, t.left);
            }
        }
    }

    private static float textX(Tag t) {
        return t.left + (t.badge ? BADGE_W : 0);
    }

    // ------------------------------------------------------------------ drawing (label space)

    private static int fillColor() {
        int a = Math.round(Math.max(0, Math.min(100, Nelianoptions.nametagBgOpacity)) * 2.55F);
        return (a << 24) | (Nelianoptions.nametagBgColor & 0xFFFFFF);
    }

    private static void background(VertexConsumer vc, Matrix4f m, Font font, Tag t) {
        int style = Nelianoptions.nametagBackground;
        int fill = fillColor();
        if (style == STYLE_NONE || (fill >>> 24) == 0) return;
        float l = t.left;
        float w = font.width(t.text) + (t.badge ? BADGE_W : 0);
        int light = LightTexture.FULL_BRIGHT;
        if (style == STYLE_VANILLA) {
            quad(vc, m, l - 1.0F, -1.0F, l + w + 1.0F, 8.0F, fill, light);
            return;
        }
        float bx = l - HUD_PAD_X, by = -HUD_PAD_Y;
        float bw = w + HUD_PAD_X * 2, bh = 7.0F + HUD_PAD_Y * 2;
        float r = Math.max(0.0F, Math.min(Nelianoptions.nametagRadius, bh / 2.0F));
        roundedFill(vc, m, bx, by, bw, bh, r, fill, light);
        if (Nelianoptions.nametagBorder) roundedRing(vc, m, bx, by, bw, bh, r, 0.75F, BORDER, light);
    }

    private static void badge(VertexConsumer vc, Matrix4f m, float left) {
        int light = LightTexture.FULL_BRIGHT;
        vc.addVertex(m, left, -1.0F, 0.0F).setColor(-1).setUv(0.0F, 0.0F).setLight(light);
        vc.addVertex(m, left, 8.0F, 0.0F).setColor(-1).setUv(0.0F, 1.0F).setLight(light);
        vc.addVertex(m, left + 9.0F, 8.0F, 0.0F).setColor(-1).setUv(1.0F, 1.0F).setLight(light);
        vc.addVertex(m, left + 9.0F, -1.0F, 0.0F).setColor(-1).setUv(1.0F, 0.0F).setLight(light);
    }

    private static final float Z = -0.01F;

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, int argb, int light) {
        vc.addVertex(m, x, y, Z).setColor(argb).setLight(light);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float x1, float y1, float x2, float y2, int argb, int light) {
        vertex(vc, m, x1, y1, argb, light);
        vertex(vc, m, x1, y2, argb, light);
        vertex(vc, m, x2, y2, argb, light);
        vertex(vc, m, x2, y1, argb, light);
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

    /** Fan from the centre, written as quads whose last corner repeats (QUADS mode only). */
    private static void roundedFill(VertexConsumer vc, Matrix4f m, float x, float y, float w, float h, float r, int argb, int light) {
        float[] p = perimeter(x, y, w, h, r);
        float mx = x + w / 2.0F, my = y + h / 2.0F;
        int n = p.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            vertex(vc, m, mx, my, argb, light);
            vertex(vc, m, p[j * 2], p[j * 2 + 1], argb, light);
            vertex(vc, m, p[i * 2], p[i * 2 + 1], argb, light);
            vertex(vc, m, p[i * 2], p[i * 2 + 1], argb, light);
        }
    }

    private static void roundedRing(VertexConsumer vc, Matrix4f m, float x, float y, float w, float h, float r, float bw, int argb, int light) {
        float[] o = perimeter(x, y, w, h, r);
        float[] in = perimeter(x + bw, y + bw, w - bw * 2, h - bw * 2, Math.max(0.0F, r - bw));
        int n = o.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            vertex(vc, m, o[i * 2], o[i * 2 + 1], argb, light);
            vertex(vc, m, in[i * 2], in[i * 2 + 1], argb, light);
            vertex(vc, m, in[j * 2], in[j * 2 + 1], argb, light);
            vertex(vc, m, o[j * 2], o[j * 2 + 1], argb, light);
        }
    }

    // ------------------------------------------------------------------ settings preview (GUI)

    /** Settings preview: background, text and badge centred on x = 0, text row y 0..8. */
    public static void drawFlat(net.minecraft.client.gui.GuiGraphics g, String name, boolean badge) {
        Font font = Minecraft.getInstance().font;
        float w = font.width(name) + (badge ? BADGE_W : 0);
        float l = -w / 2.0F;
        int style = Nelianoptions.nametagBackground;
        int fill = fillColor();
        if (style == STYLE_VANILLA && (fill >>> 24) != 0) {
            g.pose().pushMatrix();
            g.pose().translate(l - 1.0F, -1.0F);
            g.fill(0, 0, Math.round(w + 2.0F), 9, fill);
            g.pose().popMatrix();
        } else if (style == STYLE_HUD && (fill >>> 24) != 0) {
            float bx = l - HUD_PAD_X, by = -HUD_PAD_Y, bw = w + HUD_PAD_X * 2, bh = 7.0F + HUD_PAD_Y * 2;
            float r = Math.max(0.0F, Math.min(Nelianoptions.nametagRadius, bh / 2.0F));
            client.Nelian.gui.Draw.roundRect(g, bx, by, bw, bh, r, fill);
            if (Nelianoptions.nametagBorder) client.Nelian.gui.Draw.roundRing(g, bx, by, bw, bh, r, 1, BORDER, BORDER);
        }
        g.pose().pushMatrix();
        g.pose().translate(l + (badge ? BADGE_W : 0), 0.0F);
        g.drawString(font, name, 0, 0, -1, Nelianoptions.nametagTextShadow);
        g.pose().popMatrix();
        if (badge) {
            g.pose().pushMatrix();
            g.pose().translate(l, -1.0F);
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, BADGE_TEX, 0, 0, 0.0F, 0.0F, 9, 9, 9, 9);
            g.pose().popMatrix();
        }
    }
}

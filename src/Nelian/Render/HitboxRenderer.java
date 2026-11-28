package client.Nelian.Render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

import client.Nelian.Nelianoptions;
import client.Nelian.gui.GuiNelianOverlay;

public class HitboxRenderer {

    private static final Minecraft mc = Minecraft.getMinecraft();

    private static final float[] COLOR_PLAYER = {0.2f, 0.5f, 1.0f};
    private static final float[] COLOR_MOB    = {1.0f, 0.2f, 0.2f};
    private static final float[] COLOR_ANIMAL = {0.2f, 1.0f, 0.2f};
    private static final float[] COLOR_OTHER  = {1.0f, 1.0f, 1.0f};

    private static final double MAX_DIST_SQ = 64.0 * 64.0;

    /**
     * Entities are stamped with this id when RenderGlobal actually draws them. A hitbox is only
     * drawn for stamped entities, so anything skipped by frustum, distance or occlusion culling
     * (e.g. a mob behind a wall) gets no box: hitboxes never reveal what the game doesn't show.
     */
    private static int frameId;

    public static int frameId() { return frameId; }

    public static void renderHitboxes(float partialTicks) {
        try {
            draw(partialTicks);
        } finally {
            frameId++;
        }
    }

    private static void draw(float partialTicks) {
        if (!GuiNelianOverlay.hitboxesEnabled) return;
        if (mc.theWorld == null || mc.thePlayer == null) return;

        final double renderX = mc.getRenderManager().viewerPosX;
        final double renderY = mc.getRenderManager().viewerPosY;
        final double renderZ = mc.getRenderManager().viewerPosZ;

        final Tessellator tess = Tessellator.getInstance();
        final WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);

        boolean any = false;
        final double px = mc.thePlayer.posX;
        final double py = mc.thePlayer.posY;
        final double pz = mc.thePlayer.posZ;

        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (entity == mc.thePlayer) continue;
            if (!(entity instanceof EntityLivingBase)) continue;
            if (entity.isInvisible()) continue;
            if (entity.nelianRenderedFrame != frameId) continue;

            final double dx = entity.posX - px;
            final double dy = entity.posY - py;
            final double dz = entity.posZ - pz;
            if (dx * dx + dy * dy + dz * dz > MAX_DIST_SQ) continue;

            if (entity.ticksExisted == 0) {
                entity.lastTickPosX = entity.posX;
                entity.lastTickPosY = entity.posY;
                entity.lastTickPosZ = entity.posZ;
            }

            final double ix = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks;
            final double iy = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks;
            final double iz = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks;

            final double ox = ix - entity.posX;
            final double oy = iy - entity.posY;
            final double oz = iz - entity.posZ;

            final AxisAlignedBB bb = entity.getEntityBoundingBox();
            if (bb == null) continue;

            final double x  = bb.minX + ox - renderX;
            final double y  = bb.minY + oy - renderY;
            final double z  = bb.minZ + oz - renderZ;
            final double x2 = bb.maxX + ox - renderX;
            final double y2 = bb.maxY + oy - renderY;
            final double z2 = bb.maxZ + oz - renderZ;

            float r, g, b, a;
            if (Nelianoptions.hitboxUseCustomColor) {
                r = Nelianoptions.hitboxRed;
                g = Nelianoptions.hitboxGreen;
                b = Nelianoptions.hitboxBlue;
                a = Nelianoptions.hitboxAlpha;
            } else {
                float[] c = getColor(entity);
                r = c[0]; g = c[1]; b = c[2];
                a = Nelianoptions.hitboxAlpha;
            }

            addBox(wr, x, y, z, x2, y2, z2, r, g, b, a);

            final double ex = ix - renderX;
            final double ey = iy - renderY;
            final double ez = iz - renderZ;

            if (Nelianoptions.hitboxShowEyeHeight) {
                final double halfW = entity.width / 2.0D;
                final double eyeY = ey + entity.getEyeHeight();
                addBox(wr,
                        ex - halfW, eyeY - 0.01D, ez - halfW,
                        ex + halfW, eyeY + 0.01D, ez + halfW,
                        r, g, b, a);
            }

            if (Nelianoptions.hitboxShowLookVector) {
                final Vec3 look = entity.getLook(partialTicks);
                final double sx = ex;
                final double sy = ey + entity.getEyeHeight();
                final double sz = ez;
                addLine(wr, sx, sy, sz,
                        sx + look.xCoord * 2.0D,
                        sy + look.yCoord * 2.0D,
                        sz + look.zCoord * 2.0D,
                        r, g, b, a);
            }

            any = true;
        }

        if (!any) {
            tess.draw();
            return;
        }

        // Through GlStateManager so its cache stays in sync (raw GL11 calls desynced it), and
        // with the depth test on so the part of a box behind a block is hidden like the entity.
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(false);
        GL11.glLineWidth(Nelianoptions.hitboxLineThickness);

        tess.draw();

        GL11.glLineWidth(1.0F);
        GlStateManager.depthMask(true);
        GlStateManager.enableTexture2D();
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    private static void addBox(WorldRenderer wr,
                               double x1, double y1, double z1,
                               double x2, double y2, double z2,
                               float r, float g, float b, float a) {
        addLine(wr, x1, y1, z1, x2, y1, z1, r, g, b, a);
        addLine(wr, x2, y1, z1, x2, y1, z2, r, g, b, a);
        addLine(wr, x2, y1, z2, x1, y1, z2, r, g, b, a);
        addLine(wr, x1, y1, z2, x1, y1, z1, r, g, b, a);
        addLine(wr, x1, y2, z1, x2, y2, z1, r, g, b, a);
        addLine(wr, x2, y2, z1, x2, y2, z2, r, g, b, a);
        addLine(wr, x2, y2, z2, x1, y2, z2, r, g, b, a);
        addLine(wr, x1, y2, z2, x1, y2, z1, r, g, b, a);
        addLine(wr, x1, y1, z1, x1, y2, z1, r, g, b, a);
        addLine(wr, x2, y1, z1, x2, y2, z1, r, g, b, a);
        addLine(wr, x2, y1, z2, x2, y2, z2, r, g, b, a);
        addLine(wr, x1, y1, z2, x1, y2, z2, r, g, b, a);
    }

    private static void addLine(WorldRenderer wr,
                                double x1, double y1, double z1,
                                double x2, double y2, double z2,
                                float r, float g, float b, float a) {
        wr.pos(x1, y1, z1).color(r, g, b, a).endVertex();
        wr.pos(x2, y2, z2).color(r, g, b, a).endVertex();
    }

    private static float[] getColor(Entity e) {
        if (e instanceof EntityPlayer) return COLOR_PLAYER;
        if (e instanceof EntityMob)    return COLOR_MOB;
        if (e instanceof EntityAnimal) return COLOR_ANIMAL;
        return COLOR_OTHER;
    }
}
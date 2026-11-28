package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Block Overlay (mod 32), same options as 1.8.9 ({@link VisualMods} BO_*): outline colour and width,
 * translucent fill, rainbow. Replaces vanilla's outline in {@code LevelRenderer.renderBlockOutline}.
 */
public final class BlockOverlay {
    private BlockOverlay() { }

    /** Returns true when the mod drew the outline (vanilla's is skipped). */
    public static boolean render(MultiBufferSource buffers, PoseStack pose, Vec3 cam, BlockPos pos, VoxelShape shape) {
        if (!Nelianoptions.blockOverlayEnabled) return false;
        int outline = VisualMods.BO_OUTLINE.argb();
        int fill = VisualMods.BO_FILL_COLOR.argb();
        if (VisualMods.BO_RAINBOW.isOn()) {
            float speed = VisualMods.BO_RAINBOW_SPEED.getFloat();
            outline = VisualMods.rainbowColor(speed, (outline >>> 24) & 255);
            fill = (fill & 0xFF000000) | (VisualMods.rainbowColor(speed, 255) & 0xFFFFFF);
        }
        double ox = pos.getX() - cam.x, oy = pos.getY() - cam.y, oz = pos.getZ() - cam.z;
        if (VisualMods.BO_FILL.isOn() && (fill >>> 24) != 0) {
            VertexConsumer quads = buffers.getBuffer(RenderTypes.debugFilledBox());
            PoseStack.Pose last = pose.last();
            for (AABB box : shape.toAabbs()) {
                fillBox(quads, last, box.move(ox, oy, oz).inflate(0.002), fill);
            }
        }
        if ((outline >>> 24) != 0) {
            float width = Minecraft.getInstance().getWindow().getAppropriateLineWidth() * VisualMods.BO_WIDTH.getFloat() / 2.5F;
            ShapeRenderer.renderShape(pose, buffers.getBuffer(RenderTypes.lines()), shape, ox, oy, oz, outline, width);
        }
        return true;
    }

    private static void quad(VertexConsumer c, PoseStack.Pose p, double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, double x4, double y4, double z4, int color) {
        c.addVertex(p, (float) x1, (float) y1, (float) z1).setColor(color);
        c.addVertex(p, (float) x2, (float) y2, (float) z2).setColor(color);
        c.addVertex(p, (float) x3, (float) y3, (float) z3).setColor(color);
        c.addVertex(p, (float) x4, (float) y4, (float) z4).setColor(color);
    }

    private static void fillBox(VertexConsumer c, PoseStack.Pose p, AABB b, int color) {
        quad(c, p, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ, color);
        quad(c, p, b.minX, b.maxY, b.minZ, b.minX, b.maxY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.maxY, b.minZ, color);
        quad(c, p, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.minY, b.minZ, color);
        quad(c, p, b.minX, b.minY, b.maxZ, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, color);
        quad(c, p, b.minX, b.minY, b.minZ, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ, color);
        quad(c, p, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.minY, b.maxZ, color);
    }
}

package client.Nelian.Render;

import client.Nelian.Nelianoptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Hitboxes mod (id 0), same look as the 1.8.9 renderer: living entities within 64 blocks, colour
 * per type (players blue, monsters red, animals green, others white) or one custom colour, with
 * the chosen alpha and line thickness, optional eye level and look direction. Emitted through
 * vanilla's gizmos from {@code EntityHitboxDebugRenderer} instead of vanilla's boxes.
 */
public final class HitboxRenderer {
    private static final double MAX_DIST_SQ = 64.0 * 64.0;

    private HitboxRenderer() { }

    /** Returns true when Nelian drew the hitboxes (vanilla's are skipped). */
    public static boolean emit(Minecraft mc, Frustum frustum, float partial) {
        if (!Nelianoptions.hitboxesEnabled || mc.level == null || mc.player == null) return false;
        Vec3 me = mc.player.position();
        float width = Math.max(1.0F, Nelianoptions.hitboxLineThickness);
        int alpha = Math.round(Math.max(0.0F, Math.min(1.0F, Nelianoptions.hitboxAlpha)) * 255);
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player || !(entity instanceof LivingEntity) || entity.isInvisible()) continue;
            if (entity.position().distanceToSqr(me) > MAX_DIST_SQ) continue;
            if (!frustum.isVisible(entity.getBoundingBox())) continue;
            Vec3 pos = entity.getPosition(partial);
            Vec3 offset = pos.subtract(entity.position());
            AABB box = entity.getBoundingBox().move(offset);
            int rgb = Nelianoptions.hitboxUseCustomColor
                    ? rgb(Nelianoptions.hitboxRed, Nelianoptions.hitboxGreen, Nelianoptions.hitboxBlue)
                    : typeColor(entity);
            int color = (alpha << 24) | rgb;
            Gizmos.cuboid(box, GizmoStyle.stroke(color, width));
            if (Nelianoptions.hitboxShowEyeHeight) {
                double eye = box.minY + entity.getEyeHeight();
                Gizmos.cuboid(new AABB(box.minX, eye - 0.01, box.minZ, box.maxX, eye + 0.01, box.maxZ), GizmoStyle.stroke(color, width));
            }
            if (Nelianoptions.hitboxShowLookVector) {
                Vec3 eye = pos.add(0.0, entity.getEyeHeight(), 0.0);
                Gizmos.line(eye, eye.add(entity.getViewVector(partial).scale(2.0)), color, width);
            }
        }
        return true;
    }

    private static int rgb(float r, float g, float b) {
        return (Math.round(r * 255) & 255) << 16 | (Math.round(g * 255) & 255) << 8 | (Math.round(b * 255) & 255);
    }

    private static int typeColor(Entity e) {
        if (e instanceof Player) return rgb(0.2f, 0.5f, 1.0f);
        if (e instanceof Enemy) return rgb(1.0f, 0.2f, 0.2f);
        if (e instanceof Animal) return rgb(0.2f, 1.0f, 0.2f);
        return 0xFFFFFF;
    }
}

package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.phys.AABB;

/**
 * Item Physics (mod 36) and 2D Items (mod 46), same behaviour as 1.8.9: with Item Physics dropped
 * items lie flat on the ground, blocks sit on it, and both tumble while in the air; with 2D Items
 * flat items face the camera instead of spinning. Replaces the bob/spin transform of
 * {@code ItemEntityRenderer.submit}.
 */
public final class ItemPhysics {
    public static final Setting.Slider IP_SPIN = new Setting.Slider("Spin Speed", 1.0F, 0.0F, 3.0F, 0.1F);

    private ItemPhysics() { }

    /** Returns true when the transform was applied (vanilla bob/spin skipped). */
    public static boolean transform(PoseStack pose, ItemEntityRenderState state, AABB model) {
        boolean block = state.item.usesBlockLight();
        if (Nelianoptions.itemPhysicsEnabled) {
            float yaw = state.bobOffset * (180.0F / (float) Math.PI);
            float spin = state.nelianOnGround ? 0.0F : state.ageInTicks * 12.0F * IP_SPIN.getFloat();
            if (block) {
                pose.translate(0.0F, -(float) model.minY, 0.0F);
                pose.mulPose(Axis.YP.rotationDegrees(yaw + spin));
            } else {
                pose.translate(0.0F, 0.03F, 0.0F);
                pose.mulPose(Axis.YP.rotationDegrees(yaw));
                pose.mulPose(Axis.XP.rotationDegrees(90.0F + spin));
                pose.translate(0.0F, 0.0F, -0.03F);
            }
            return true;
        }
        if (Nelianoptions.flatItemsEnabled && !block) {
            float bob = (float) Math.sin(state.ageInTicks / 10.0F + state.bobOffset) * 0.1F + 0.1F;
            pose.translate(0.0F, bob - (float) model.minY + 0.0625F, 0.0F);
            float camYaw = Minecraft.getInstance().gameRenderer.getMainCamera().yRot();
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - camYaw));
            return true;
        }
        return false;
    }
}

/*
 * Adapted from the Hyperium Client cosmetics implementation.
 * Copyright (C) 2018-present Hyperium <https://hyperium.cc/>
 * This file is distributed under the GNU Lesser General Public License v3 or later.
 * https://www.gnu.org/licenses/lgpl-3.0.html
 */
package client.Nelian.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * Draws each player's cosmetics from their {@link CosmeticProfile} (local or synced), port of
 * the 1.8.9 layer. {@code AvatarRenderer.extractRenderState} puts the profile in
 * {@code AvatarRenderState.nelianCosmetics} and raises the name tag ({@link #nametagOffset}).
 */
public class NelianCosmeticLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public NelianCosmeticLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        CosmeticProfile profile = state.nelianCosmetics;
        if (state.isInvisible || profile == null || profile.isEmpty()) return;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        float time = state.ageInTicks;
        boolean helmet = !state.headEquipment.isEmpty();
        if (!helmet && profile.hat > 0) {
            beginHead(pose);
            CosmeticDraw.hat(pose, out, light, overlay, profile.hat, profile.hatColor);
            pose.popPose();
        }
        if (profile.ears && !helmet) {
            beginHead(pose);
            CosmeticDraw.ears(pose, out, light, overlay, profile.earColor);
            pose.popPose();
        }
        if (profile.halo) {
            beginHead(pose);
            CosmeticDraw.halo(pose, out, overlay, profile.haloColor, time);
            pose.popPose();
        }
        if (profile.scarf) {
            pose.pushPose();
            this.getParentModel().root().translateAndRotate(pose);
            this.getParentModel().body.translateAndRotate(pose);
            pose.scale(0.0625F, 0.0625F, 0.0625F);
            boolean chestplate = !state.chestEquipment.isEmpty() && !state.chestEquipment.is(net.minecraft.world.item.Items.ELYTRA);
            CosmeticDraw.scarf(pose, out, light, overlay, profile.scarfColor, chestplate ? 1.0F : 0.0F);
            pose.popPose();
        }
        if (profile.wings) {
            pose.pushPose();
            this.getParentModel().root().translateAndRotate(pose);
            this.getParentModel().body.translateAndRotate(pose);
            CosmeticDraw.wings(pose, out, light, overlay, profile.wingLeft, profile.wingRight, time);
            pose.popPose();
        }
    }

    /** Head-top space for {@link CosmeticDraw}: origin on top of the head, 1 unit = 1 pixel. */
    private void beginHead(PoseStack pose) {
        pose.pushPose();
        this.getParentModel().root().translateAndRotate(pose);
        this.getParentModel().getHead().translateAndRotate(pose);
        pose.translate(0.0F, -0.5F, 0.0F);
        pose.scale(0.0625F, 0.0625F, 0.0625F);
    }

    /** Extra name tag height (blocks) so the tag clears what the player wears on the head. */
    public static double nametagOffset(CosmeticProfile p, boolean helmet) {
        if (p == null) return 0.0D;
        double y = 0.0D;
        if (!helmet) {
            switch (p.hat) {
                case CosmeticProfile.HAT_TOP -> y = 0.65D;
                case CosmeticProfile.HAT_FEZ -> y = 0.40D;
                case CosmeticProfile.HAT_BRICK -> y = 0.42D;
                case CosmeticProfile.HAT_CROWN -> y = 0.36D;
                case CosmeticProfile.HAT_WITCH -> y = 0.66D;
                case CosmeticProfile.HAT_BEANIE -> y = 0.36D;
                default -> { }
            }
            if (p.ears) y = Math.max(y, 0.28D);
        }
        if (p.halo) y = Math.max(y, 0.36D);
        return y;
    }

    /** "Pose" 1: upside down like Dinnerbone ({@code LivingEntityRenderer.isEntityUpsideDown}). */
    public static boolean flipped(net.minecraft.world.entity.LivingEntity entity) {
        if (!(entity instanceof net.minecraft.client.player.AbstractClientPlayer player)) return false;
        CosmeticProfile p = CosmeticSync.profileFor(player);
        return p != null && p.flip == 1;
    }

    /** "Pose" 2: slow spin around the body's middle, as in 1.8.9 ({@code AvatarRenderer.setupRotations}). */
    public static void spin(AvatarRenderState state, PoseStack pose, float scale) {
        CosmeticProfile p = state.nelianCosmetics;
        if (p == null || p.flip != 2) return;
        float center = (state.boundingBoxHeight + 0.1F) / scale;
        pose.translate(0.0F, center / 2.0F, 0.0F);
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees((float) (System.currentTimeMillis() % (360 * 1.75) / 1.75)));
        pose.translate(0.0F, -center / 2.0F, 0.0F);
    }
}

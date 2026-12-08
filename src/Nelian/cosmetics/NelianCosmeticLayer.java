/*
 * Adapted from the Hyperium Client cosmetics implementation.
 * Copyright (C) 2018-present Hyperium <https://hyperium.cc/>
 * This file is distributed under the GNU Lesser General Public License v3 or later.
 * https://www.gnu.org/licenses/lgpl-3.0.html
 */
package client.Nelian.cosmetics;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;

/** Draws each player's cosmetics from their {@link CosmeticProfile} (local or synced). */
public class NelianCosmeticLayer implements LayerRenderer<AbstractClientPlayer> {
    private final ModelPlayer playerModel;
    private final RenderPlayer playerRenderer;

    public NelianCosmeticLayer(RenderPlayer playerRenderer) {
        this.playerRenderer = playerRenderer;
        this.playerModel = playerRenderer.getMainModel();
    }

    @Override
    public void doRenderLayer(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                              float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        if (player.isInvisible()) return;
        CosmeticProfile profile = CosmeticSync.profileFor(player);
        if (profile == null || profile.isEmpty()) return;
        float sneak = playerRenderer.getSneakProgress(player);
        float time = player.ticksExisted + partialTicks;
        boolean helmet = player.getCurrentArmor(3) != null;
        if (!helmet && profile.hat > 0) {
            beginHead(sneak);
            CosmeticDraw.hat(profile.hat, profile.hatColor);
            endHead();
        }
        if (profile.ears && !helmet) {
            beginHead(sneak);
            CosmeticDraw.ears(profile.earColor);
            endHead();
        }
        if (profile.halo) {
            beginHead(sneak);
            CosmeticDraw.halo(profile.haloColor, time);
            endHead();
        }
        if (profile.scarf) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.0F, sneak * 0.2F, 0.0F);
            playerModel.bipedBody.postRender(0.0625F);
            GlStateManager.scale(0.0625F, 0.0625F, 0.0625F);
            CosmeticDraw.scarf(profile.scarfColor, player.getCurrentArmor(2) != null ? 1.0F : 0.0F);
            GlStateManager.popMatrix();
        }
        if (profile.wings) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.0F, sneak * 0.2F, 0.0F);
            playerModel.bipedBody.postRender(0.0625F);
            CosmeticDraw.wings(profile.wingLeft, profile.wingRight, time);
            GlStateManager.popMatrix();
        }
    }

    /** Extra name tag height (blocks) so the tag clears what the player wears on the head. */
    public static double nametagOffset(AbstractClientPlayer player) {
        CosmeticProfile p = CosmeticSync.profileFor(player);
        if (p == null) return 0.0D;
        double y = 0.0D;
        if (player.getCurrentArmor(3) == null) {
            switch (p.hat) {
                case CosmeticProfile.HAT_TOP: y = 0.65D; break;
                case CosmeticProfile.HAT_FEZ: y = 0.40D; break;
                case CosmeticProfile.HAT_BRICK: y = 0.42D; break;
                case CosmeticProfile.HAT_CROWN: y = 0.36D; break;
                case CosmeticProfile.HAT_WITCH: y = 0.66D; break;
                case CosmeticProfile.HAT_BEANIE: y = 0.36D; break;
                default: break;
            }
            if (p.ears) y = Math.max(y, 0.28D);
        }
        if (p.halo) y = Math.max(y, 0.36D);
        return y;
    }

    /** Head-top space for {@link CosmeticDraw}: origin on top of the head, 1 unit = 1 pixel. */
    private void beginHead(float sneak) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, sneak * 0.2F, 0.0F);
        playerModel.bipedHead.postRender(0.0625F);
        GlStateManager.translate(0.0F, -0.5F, 0.0F);
        GlStateManager.scale(0.0625F, 0.0625F, 0.0625F);
    }

    private void endHead() {
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    @Override public boolean shouldCombineTextures() { return false; }
}

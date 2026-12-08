package client.Nelian.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.platform.Lighting;

/**
 * 3D item icons for the cosmetics page (port of the 1.8.9 {@code CosmeticPreview.item}): each item on
 * a head with the player's skin, seen from a three-quarter angle. Registered as a picture-in-picture
 * renderer in {@code GameRenderer}; the page submits one {@link CosmeticIconsState} a frame.
 */
public final class CosmeticPreview extends PictureInPictureRenderer<CosmeticIconsState> {
    /** Item kinds besides the hat ids 0..6. */
    public static final int WINGS = 100, HALO = 101, EARS = 102, SCARF = 103;

    private PlayerModel headModel;

    public CosmeticPreview(MultiBufferSource.BufferSource buffers) {
        super(buffers);
    }

    @Override
    public Class<CosmeticIconsState> getRenderStateClass() {
        return CosmeticIconsState.class;
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0F;
    }

    @Override
    protected void renderToTexture(CosmeticIconsState state, PoseStack pose) {
        Minecraft mc = Minecraft.getInstance();
        mc.gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
        if (headModel == null) headModel = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        FeatureRenderDispatcher features = mc.gameRenderer.getFeatureRenderDispatcher();
        var out = features.getSubmitNodeStorage();
        int light = LightTexture.FULL_BRIGHT, overlay = OverlayTexture.NO_OVERLAY;
        float w = state.x1() - state.x0(), h = state.y1() - state.y0();
        for (CosmeticIconsState.Icon icon : state.icons()) {
            pose.pushPose();
            // pose origin is the centre of the area, GUI pixels, y down
            pose.translate(icon.cx() - w / 2.0F, icon.cy() - h / 2.0F, 0.0F);
            pose.scale(icon.k(), icon.k(), icon.k());
            pose.mulPose(Axis.XP.rotationDegrees(-20.0F));
            // 1.8.9 added 180 here; the picture-in-picture camera looks the other way, so the face needs none
            pose.mulPose(Axis.YP.rotationDegrees(icon.yaw() + (icon.kind() == WINGS ? 180.0F : 0.0F)));
            if (icon.kind() == WINGS) {
                pose.translate(0.0F, 2.0F, 0.0F);
                pose.scale(16.0F, 16.0F, 16.0F);
                CosmeticDraw.wings(pose, out, light, overlay, state.colors().wingLeft, state.colors().wingRight, state.time());
            } else {
                pose.pushPose();
                pose.translate(0.0F, 8.0F, 0.0F);
                pose.scale(16.0F, 16.0F, 16.0F);
                headModel.head.resetPose();
                out.submitModelPart(headModel.head, pose, RenderTypes.entityTranslucent(state.skin()), light, overlay, null);
                if (icon.kind() == SCARF) {
                    // head and shoulders, so the scarf has a neck to go round
                    for (var part : new net.minecraft.client.model.geom.ModelPart[] {headModel.body, headModel.rightArm, headModel.leftArm}) {
                        part.resetPose();
                        out.submitModelPart(part, pose, RenderTypes.entityTranslucent(state.skin()), light, overlay, null);
                    }
                }
                pose.popPose();
                CosmeticProfile c = state.colors();
                if (icon.kind() == HALO) CosmeticDraw.halo(pose, out, overlay, c.haloColor, state.time());
                else if (icon.kind() == EARS) CosmeticDraw.ears(pose, out, light, overlay, c.earColor);
                else if (icon.kind() == SCARF) {
                    pose.translate(0.0F, 8.0F, 0.0F);
                    CosmeticDraw.scarf(pose, out, light, overlay, c.scarfColor, 0.0F);
                } else CosmeticDraw.hat(pose, out, light, overlay, icon.kind(), c.hatColor);
            }
            pose.popPose();
        }
        features.renderAllFeatures();
    }

    @Override
    protected String getTextureLabel() {
        return "nelian cosmetics";
    }
}

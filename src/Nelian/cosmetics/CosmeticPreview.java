package client.Nelian.cosmetics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** 3D previews for the cosmetics page: small item icons and the turntable player. */
public final class CosmeticPreview {
    /** Item kinds besides the hat ids 0..6. */
    public static final int WINGS = 100, HALO = 101, EARS = 102, SCARF = 103;

    private static ModelPlayer headModel;

    private CosmeticPreview() { }

    /**
     * Draws an item on a head, seen from a three-quarter angle.
     * (cx, cy) is the top of the head on screen, {@code k} is GUI pixels per model pixel.
     */
    public static void item(int kind, float cx, float cy, float k, float yaw, float time, CosmeticProfile colors, ResourceLocation skin) {
        if (headModel == null) headModel = new ModelPlayer(0.0F, false);
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 300.0F);
        GlStateManager.scale(k, k, k);
        GlStateManager.rotate(-20.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(180.0F + yaw + (kind == WINGS ? 180.0F : 0.0F), 0.0F, 1.0F, 0.0F);
        // Raw GL on purpose: some GUI renderers switch depth off behind GlStateManager's cache,
        // so enableDepth() can be a no-op and the far faces of the head get drawn on top.
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        // The GUI projection flips y, which reverses the winding: with culling on, the front faces vanish.
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(true);
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableColorMaterial();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        RenderHelper.enableGUIStandardItemLighting();

        if (kind == WINGS) {
            GlStateManager.translate(0.0F, 2.0F, 0.0F);
            GlStateManager.scale(16.0F, 16.0F, 16.0F);
            CosmeticDraw.wings(colors.wingLeft, colors.wingRight, time);
        } else {
            if (skin != null) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(0.0F, 8.0F, 0.0F);
                GlStateManager.scale(16.0F, 16.0F, 16.0F);
                Minecraft.getMinecraft().getTextureManager().bindTexture(skin);
                headModel.bipedHead.render(0.0625F);
                headModel.bipedHeadwear.render(0.0625F);
                if (kind == SCARF) {
                    // head and shoulders, so the scarf has a neck to go round
                    headModel.bipedBody.render(0.0625F);
                    headModel.bipedBodyWear.render(0.0625F);
                    headModel.bipedRightArm.render(0.0625F);
                    headModel.bipedLeftArm.render(0.0625F);
                    headModel.bipedRightArmwear.render(0.0625F);
                    headModel.bipedLeftArmwear.render(0.0625F);
                }
                GlStateManager.popMatrix();
            }
            if (kind == HALO) CosmeticDraw.halo(colors.haloColor, time);
            else if (kind == EARS) CosmeticDraw.ears(colors.earColor);
            else if (kind == SCARF) {
                GlStateManager.translate(0.0F, 8.0F, 0.0F);
                CosmeticDraw.scarf(colors.scarfColor, 0.0F);
            } else CosmeticDraw.hat(kind, colors.hatColor);
        }

        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GL11.glPopAttrib();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    /** Player standing at (x, feetY), facing the viewer turned by {@code yaw} degrees. */
    public static void player(int x, int feetY, int scale, float yaw, AbstractClientPlayer ent) {
        GlStateManager.enableColorMaterial();
        GlStateManager.enableDepth();
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) feetY, 100.0F);
        GlStateManager.scale((float) (-scale), (float) scale, (float) scale);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
        float body = ent.renderYawOffset, prevBody = ent.prevRenderYawOffset, rot = ent.rotationYaw, pitch = ent.rotationPitch,
                prevPitch = ent.prevRotationPitch, head = ent.rotationYawHead, prevHead = ent.prevRotationYawHead;
        GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(-8.0F, 1.0F, 0.0F, 0.0F);
        ent.renderYawOffset = ent.prevRenderYawOffset = yaw;
        ent.rotationYaw = yaw;
        ent.rotationYawHead = ent.prevRotationYawHead = yaw;
        ent.rotationPitch = ent.prevRotationPitch = 0.0F;
        RenderManager rm = Minecraft.getMinecraft().getRenderManager();
        rm.setPlayerViewY(180.0F);
        rm.setRenderShadow(false);
        LayerCape.flat = true;
        try {
            rm.renderEntityWithPosYaw(ent, 0.0D, 0.0D, 0.0D, 0.0F, 1.0F);
        } finally {
            LayerCape.flat = false;
        }
        rm.setRenderShadow(true);
        ent.renderYawOffset = body;
        ent.prevRenderYawOffset = prevBody;
        ent.rotationYaw = rot;
        ent.rotationPitch = pitch;
        ent.prevRotationPitch = prevPitch;
        ent.rotationYawHead = head;
        ent.prevRotationYawHead = prevHead;
        GlStateManager.popMatrix();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }
}

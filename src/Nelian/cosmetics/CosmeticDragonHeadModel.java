/* Adapted from Hyperium Client, please read NOTICE */
package client.Nelian.cosmetics;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;

public class CosmeticDragonHeadModel extends ModelBase {
    private final ModelRenderer head;
    private final ModelRenderer jaw;

    public CosmeticDragonHeadModel() {
        textureWidth = 256;
        textureHeight = 256;
        String[] boxes = {"body.body", "wing.skin", "wingtip.skin", "rearleg.main", "rearfoot.main", "rearlegtip.main", "head.upperhead", "wing.bone", "head.upperlip", "jaw.jaw", "frontleg.main", "wingtip.bone", "frontfoot.main", "neck.box", "frontlegtip.main", "body.scale", "head.scale", "neck.scale", "head.nostril"};
        int[][] offsets = {{0,0},{-56,88},{-56,144},{0,0},{112,0},{196,0},{112,30},{112,88},{176,44},{176,65},{112,104},{112,136},{144,104},{192,104},{226,138},{220,53},{0,0},{48,0},{112,0}};
        for (int i = 0; i < boxes.length; i++) setTextureOffset(boxes[i], offsets[i][0], offsets[i][1]);
        float f = -16F;
        head = new ModelRenderer(this, "head");
        head.addBox("upperlip", -6F, -1F, -8F + f, 12, 5, 16);
        head.addBox("upperhead", -8F, -8F, 6F + f, 16, 16, 16);
        head.mirror = true;
        head.addBox("scale", -5F, -12F, 12F + f, 2, 4, 6);
        head.addBox("nostril", -5F, -3F, -6F + f, 2, 2, 4);
        head.mirror = false;
        head.addBox("scale", 3F, -12F, 12F + f, 2, 4, 6);
        head.addBox("nostril", 3F, -3F, -6F + f, 2, 2, 4);
        jaw = new ModelRenderer(this, "jaw");
        jaw.setRotationPoint(0F, 4F, 8F + f);
        jaw.addBox("jaw", -6F, 0F, -16F, 12, 4, 16);
        head.addChild(jaw);
    }

    @Override public void render(Entity entity, float a, float b, float c, float yaw, float pitch, float scale) {
        jaw.rotateAngleX = entity != null && !entity.onGround ? 0.2F : 0F;
        head.rotateAngleY = yaw / (180F / (float)Math.PI);
        head.rotateAngleX = pitch / (180F / (float)Math.PI);
        head.render(scale);
    }
}

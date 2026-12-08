/*
 * Hat models, wing model and their textures are adapted from the Hyperium Client cosmetics.
 * Copyright (C) 2018-present Hyperium <https://hyperium.cc/>
 * Distributed under the GNU Lesser General Public License v3 or later.
 * https://www.gnu.org/licenses/lgpl-3.0.html
 */
package client.Nelian.cosmetics;

import client.Nelian.cosmetics.hats.ModelHatFez;
import client.Nelian.cosmetics.hats.ModelHatLego;
import client.Nelian.cosmetics.hats.ModelHatTophat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;

/**
 * Draws every cosmetic, shared by the player layer and the cosmetics page previews.
 * Head items use head-top space: origin on top of the head, 1 unit = 1 pixel, -y up, -z front.
 */
public final class CosmeticDraw {
    private static ModelBase[] hats;
    private static ResourceLocation[] hatTextures;
    private static ResourceLocation wingsTexture;
    private static ModelRenderer wing, wingTip;
    private static boolean loaded;

    private CosmeticDraw() { }

    private static final class WingModel extends ModelBase {
        WingModel() {
            textureWidth = 30;
            textureHeight = 30;
            setTextureOffset("wing.bone", 0, 0);
            setTextureOffset("wing.skin", -10, 8);
            setTextureOffset("wingtip.bone", 0, 5);
            setTextureOffset("wingtip.skin", -10, 18);
        }
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        hats = new ModelBase[]{null, new ModelHatTophat(), new ModelHatFez(), new ModelHatLego()};
        hatTextures = new ResourceLocation[]{null, texture("hat_top", "hats/tophat.png"),
                texture("hat_fez", "hats/fez.png"), texture("hat_brick", "hats/lego.png")};
        wingsTexture = texture("dragon_wings", "wings/dragonwings.png");
        ModelBase model = new WingModel();
        wing = new ModelRenderer(model, "wing");
        wing.setTextureSize(30, 30);
        wing.setRotationPoint(-2F, 0F, 0F);
        wing.addBox("bone", -10F, -1F, -1F, 10, 2, 2);
        wing.addBox("skin", -10F, 0F, 0.5F, 10, 0, 10);
        wingTip = new ModelRenderer(model, "wingtip");
        wingTip.setTextureSize(30, 30);
        wingTip.setRotationPoint(-10F, 0F, 0F);
        wingTip.addBox("bone", -10F, -0.5F, -0.5F, 10, 1, 1);
        wingTip.addBox("skin", -10F, 0F, 0.5F, 10, 0, 10);
        wing.addChild(wingTip);
    }

    private static ResourceLocation texture(String name, String relativePath) {
        try {
            String path = "minecraft/textures/cosmetics/" + relativePath;
            File file = new File("assets/" + path);
            if (!file.isFile()) file = new File("src/minecraft/assets/" + path);
            BufferedImage image;
            if (file.isFile()) {
                image = ImageIO.read(file);
            } else {
                InputStream stream = CosmeticDraw.class.getResourceAsStream("/assets/" + path);
                if (stream == null) return null;
                image = ImageIO.read(stream);
                stream.close();
            }
            return Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("nelian_" + name, new DynamicTexture(image));
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Hat {@code id} (see {@link CosmeticProfile}) in head-top space. */
    public static void hat(int id, int color) {
        load();
        switch (id) {
            case CosmeticProfile.HAT_CROWN: CosmeticShapes.crown(); break;
            case CosmeticProfile.HAT_WITCH: CosmeticShapes.witchHat(); break;
            case CosmeticProfile.HAT_BEANIE: CosmeticShapes.beanie(color); break;
            default:
                if (id <= 0 || id >= hats.length || hatTextures[id] == null) return;
                GlStateManager.pushMatrix();
                GlStateManager.scale(16.0F, 16.0F, 16.0F);
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                Minecraft.getMinecraft().getTextureManager().bindTexture(hatTextures[id]);
                hats[id].render(null, 0.0F, 0.0F, -0.1F, 0.0F, 0.0F, 0.0625F);
                GlStateManager.popMatrix();
                break;
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void ears(int color) {
        CosmeticShapes.catEars(color);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void halo(int color, float time) {
        CosmeticShapes.halo(color, time);
    }

    /** Scarf, from the body's model space in pixels (origin at the neck); {@code grow} 1 over a chestplate. */
    public static void scarf(int color, float grow) {
        CosmeticShapes.scarf(color, grow);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Both wings, from the body's model space (after {@code bipedBody.postRender}). */
    public static void wings(int left, int right, float time) {
        load();
        if (wingsTexture == null) return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, 0.25F, 0.18F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(wingsTexture);
        GL11.glEnable(GL11.GL_CULL_FACE);
        float phase = time / 20.0F * (float) Math.PI * 2.0F;
        wing.rotateAngleX = (float) Math.toRadians(-80.0) - (float) Math.cos(phase) * 0.2F;
        wing.rotateAngleY = (float) Math.toRadians(20.0) + (float) Math.sin(phase) * 0.4F;
        wing.rotateAngleZ = (float) Math.toRadians(20.0);
        wingTip.rotateAngleZ = -(float) (Math.sin(phase + 2.0F) + 0.5) * 0.75F;
        int[] colors = {left, right};
        for (int side = 0; side < 2; side++) {
            int c = colors[side];
            GlStateManager.color(((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F, 1F);
            wing.render(0.0625F);
            GlStateManager.scale(-1.0F, 1.0F, 1.0F);
            if (side == 0) GL11.glCullFace(GL11.GL_FRONT);
        }
        GL11.glCullFace(GL11.GL_BACK);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}

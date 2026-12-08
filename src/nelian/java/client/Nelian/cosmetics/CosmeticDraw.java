/*
 * Hat models, wing model and their textures are adapted from the Hyperium Client cosmetics.
 * Copyright (C) 2018-present Hyperium <https://hyperium.cc/>
 * Distributed under the GNU Lesser General Public License v3 or later.
 * https://www.gnu.org/licenses/lgpl-3.0.html
 */
package client.Nelian.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Draws every cosmetic, shared by the player layer and the cosmetics page preview (port of the
 * 1.8.9 class). Head items use head-top space: origin on top of the head, 1 unit = 1 pixel,
 * -y up, -z front. Everything is submitted to the 1.21 {@link SubmitNodeCollector}; animated
 * parts set their rotations inside {@code submitCustomGeometry}, which runs at draw time, so two
 * players never share one pose.
 */
public final class CosmeticDraw {
    private static final Identifier[] HAT_TEXTURES = {null,
            Identifier.withDefaultNamespace("textures/cosmetics/hats/tophat.png"),
            Identifier.withDefaultNamespace("textures/cosmetics/hats/fez.png"),
            Identifier.withDefaultNamespace("textures/cosmetics/hats/lego.png")};
    private static final Identifier WINGS_TEXTURE = Identifier.withDefaultNamespace("textures/cosmetics/wings/dragonwings.png");
    private static ModelPart[] hats;
    private static ModelPart wing, wingTip;

    private CosmeticDraw() { }

    private static void load() {
        if (hats != null) return;
        hats = new ModelPart[] {null, topHat(), fez(), brickHat()};
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition w = mesh.getRoot().addOrReplaceChild("wing", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-10.0F, -1.0F, -1.0F, 10.0F, 2.0F, 2.0F)
                .texOffs(-10, 8).addBox(-10.0F, 0.0F, 0.5F, 10.0F, 0.0F, 10.0F), PartPose.offset(-2.0F, 0.0F, 0.0F));
        w.addOrReplaceChild("tip", CubeListBuilder.create()
                .texOffs(0, 5).addBox(-10.0F, -0.5F, -0.5F, 10.0F, 1.0F, 1.0F)
                .texOffs(-10, 18).addBox(-10.0F, 0.0F, 0.5F, 10.0F, 0.0F, 10.0F), PartPose.offset(-10.0F, 0.0F, 0.0F));
        ModelPart root = LayerDefinition.create(mesh, 30, 30).bakeRoot();
        wing = root.getChild("wing");
        wingTip = wing.getChild("tip");
    }

    private static ModelPart topHat() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("bottom", CubeListBuilder.create().texOffs(1, 1).mirror().addBox(0.0F, 0.0F, 0.0F, 10.0F, 1.0F, 10.0F), PartPose.offset(-5.0F, -1.0F, -5.0F));
        root.addOrReplaceChild("top", CubeListBuilder.create().texOffs(1, 17).mirror().addBox(0.0F, 0.0F, 0.0F, 8.0F, 8.0F, 8.0F), PartPose.offset(-4.0F, -9.0F, -4.0F));
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static ModelPart fez() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("base", CubeListBuilder.create().texOffs(1, 1).mirror().addBox(-3.0F, 0.0F, -3.0F, 6.0F, 4.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, -4.0F, 0.0F, 0.0F, 0.12217305F, 0.0F));
        root.addOrReplaceChild("top", CubeListBuilder.create().texOffs(1, 1).mirror().addBox(0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F), PartPose.offset(-0.5F, -4.75F, -0.5F));
        root.addOrReplaceChild("string", CubeListBuilder.create().texOffs(25, 1).mirror().addBox(-0.5F, -0.5F, -0.5F, 3.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(0.5F, -3.75F, 0.0F, 0.78539816F, 0.0F, 0.0F));
        root.addOrReplaceChild("dangling", CubeListBuilder.create().texOffs(41, 1).mirror().addBox(-0.5F, -0.5F, -0.5F, 3.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(3.0F, -3.5F, 0.0F, 0.2268928F, 0.78539816F, 1.20427718F));
        root.addOrReplaceChild("dangling2", CubeListBuilder.create().texOffs(33, 9).mirror().addBox(-0.5F, -0.5F, -0.5F, 3.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(3.0F, -3.5F, 0.0F, 0.2268928F, -0.9250245F, 1.20427718F));
        return LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }

    private static ModelPart brickHat() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("base", CubeListBuilder.create().texOffs(1, 1).mirror().addBox(-4.5F, 0.0F, -4.5F, 9.0F, 4.0F, 9.0F), PartPose.offset(0.0F, -4.0F, 0.0F));
        root.addOrReplaceChild("tl", CubeListBuilder.create().texOffs(33, 1).mirror().addBox(1.0F, -1.0F, -4.0F, 3.0F, 1.0F, 3.0F), PartPose.offset(0.0F, -4.0F, 0.0F));
        root.addOrReplaceChild("bl", CubeListBuilder.create().texOffs(49, 1).mirror().addBox(1.0F, -1.0F, 1.0F, 3.0F, 1.0F, 3.0F), PartPose.offset(0.0F, -4.0F, 0.0F));
        root.addOrReplaceChild("br", CubeListBuilder.create().texOffs(41, 9).mirror().addBox(-4.0F, -1.0F, 1.0F, 3.0F, 1.0F, 3.0F), PartPose.offset(0.0F, -4.0F, 0.0F));
        root.addOrReplaceChild("tr", CubeListBuilder.create().texOffs(1, 17).mirror().addBox(-4.0F, -1.0F, -4.0F, 3.0F, 1.0F, 3.0F), PartPose.offset(0.0F, -4.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }

    /** Hat {@code id} (see {@link CosmeticProfile}) in head-top space. */
    public static void hat(PoseStack pose, SubmitNodeCollector out, int light, int overlay, int id, int color) {
        load();
        switch (id) {
            case CosmeticProfile.HAT_CROWN -> shapes(pose, out, light, overlay, CosmeticShapes::crown);
            case CosmeticProfile.HAT_WITCH -> shapes(pose, out, light, overlay, CosmeticShapes::witchHat);
            case CosmeticProfile.HAT_BEANIE -> shapes(pose, out, light, overlay, () -> CosmeticShapes.beanie(color));
            default -> {
                if (id <= 0 || id >= hats.length) return;
                // The Hyperium models are in pixels already: ModelPart divides by 16, so scale back up.
                pose.pushPose();
                pose.scale(16.0F, 16.0F, 16.0F);
                out.submitModelPart(hats[id], pose, RenderTypes.entityCutoutNoCull(HAT_TEXTURES[id]), light, overlay, null);
                pose.popPose();
            }
        }
    }

    public static void ears(PoseStack pose, SubmitNodeCollector out, int light, int overlay, int color) {
        shapes(pose, out, light, overlay, () -> CosmeticShapes.catEars(color));
    }

    /** Scarf, from the body's model space in pixels (origin at the neck); {@code grow} 1 over a chestplate. */
    public static void scarf(PoseStack pose, SubmitNodeCollector out, int light, int overlay, int color, float grow) {
        shapes(pose, out, light, overlay, () -> CosmeticShapes.scarf(color, grow));
    }

    /** Full bright ring plus a soft translucent glow. */
    public static void halo(PoseStack pose, SubmitNodeCollector out, int overlay, int color, float time) {
        int full = LightTexture.FULL_BRIGHT;
        shapes(pose, out, full, overlay, () -> CosmeticShapes.halo(color, time, false));
        out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(CosmeticShapes.noise()),
                (p, vc) -> CosmeticShapes.draw(p, vc, full, overlay, () -> CosmeticShapes.halo(color, time, true)));
    }

    private static void shapes(PoseStack pose, SubmitNodeCollector out, int light, int overlay, Runnable shape) {
        out.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(CosmeticShapes.noise()),
                (p, vc) -> CosmeticShapes.draw(p, vc, light, overlay, shape));
    }

    /** Both wings, from the body's model space. */
    public static void wings(PoseStack pose, SubmitNodeCollector out, int light, int overlay, int left, int right, float time) {
        load();
        pose.pushPose();
        pose.translate(0.0F, 0.25F, 0.18F);
        float phase = time / 20.0F * (float) Math.PI * 2.0F;
        float rx = (float) Math.toRadians(-80.0) - (float) Math.cos(phase) * 0.2F;
        float ry = (float) Math.toRadians(20.0) + (float) Math.sin(phase) * 0.4F;
        float rz = (float) Math.toRadians(20.0);
        float tipZ = -(float) (Math.sin(phase + 2.0F) + 0.5) * 0.75F;
        int[] colors = {left, right};
        for (int side = 0; side < 2; side++) {
            int c = 0xFF000000 | colors[side];
            out.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(WINGS_TEXTURE), (p, vc) -> {
                wing.xRot = rx;
                wing.yRot = ry;
                wing.zRot = rz;
                wingTip.zRot = tipZ;
                PoseStack stack = new PoseStack();
                stack.last().set(p);
                wing.render(stack, vc, light, overlay, c);
            });
            pose.scale(-1.0F, 1.0F, 1.0F);
        }
        pose.popPose();
    }
}

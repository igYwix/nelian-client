package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;

/**
 * Shiny Pots (mod 44). 1.8.9 made the potion glint stronger and gave it the potion's colour; 1.21
 * potions have no glint at all, so here the glint is added back, with the same colour and strength
 * as 1.8.9 ({@code VisualMods.glintColor} there).
 *
 * Hooks: {@code BlockModelWrapper.update} marks the layer {@code FoilType.NELIAN_TINTED};
 * {@code ItemRenderer.renderItem} draws it into {@code RenderTypes.nelianGlint} (vanilla glint with a
 * vertex colour, {@code shaders/core/nelian_glint}) through {@link #tint}.
 */
public final class ShinyPots {
    public static final Setting.Slider STRENGTH = new Setting.Slider("Glint Strength", 100.0F, 30.0F, 100.0F, 5.0F);
    public static final Setting.Bool POTION_COLOR = new Setting.Bool("Potion Color Glint", true);

    private ShinyPots() { }

    /** Potions with at least one effect (1.8.9: water bottles had no glint either). */
    public static boolean glints(ItemStack stack) {
        if (!Nelianoptions.shinyPotsEnabled || !(stack.getItem() instanceof PotionItem)) return false;
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents != null && contents.hasEffects();
    }

    /** Part of the item model identity, so GUI items are redrawn when the settings change. */
    public static Integer identity() {
        return Math.round(STRENGTH.getFloat()) * 2 + (POTION_COLOR.isOn() ? 1 : 0);
    }

    /** Wraps the glint buffer so every glint vertex gets the Shiny Pots colour (tint layer 0 = potion colour). */
    public static VertexConsumer tint(VertexConsumer glint, int[] tints) {
        float k = STRENGTH.getFloat() / 100.0F;
        int rgb = POTION_COLOR.isOn() && tints.length > 0 && tints[0] != -1 ? tints[0] & 0xFFFFFF : 0xFFFFFF;
        float boost = POTION_COLOR.isOn() ? 1.3F : 1.0F;
        int color = 0xFF000000 | channel((rgb >> 16) & 255, boost * k) << 16 | channel((rgb >> 8) & 255, boost * k) << 8 | channel(rgb & 255, boost * k);
        return new Tinted(glint, color);
    }

    private static int channel(int v, float scale) {
        return Math.min(255, Math.round(v * scale));
    }

    private record Tinted(VertexConsumer d, int color) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { d.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { d.setColor(color); return this; }
        @Override public VertexConsumer setColor(int argb) { d.setColor(color); return this; }
        @Override public VertexConsumer setUv(float u, float v) { d.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { d.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { d.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { d.setNormal(x, y, z); return this; }
        @Override public VertexConsumer setLineWidth(float w) { d.setLineWidth(w); return this; }
        @Override public void addVertex(float x, float y, float z, int argb, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            d.addVertex(x, y, z, color, u, v, overlay, light, nx, ny, nz);
        }
    }
}

package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.animation.Spring;
import client.Nelian.gui.Draw;
import client.Nelian.hud.HudGlass;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * Custom Hotbar (mod 29), port of the 1.8.9 class: one HUD surface, rounded slots and a selection
 * that slides between slots. Same footprint as vanilla (182x22). X/Y below zero = bottom centre.
 * Health, food, armor, air, XP / jump bar and the item name move and scale with it: {@code Gui}
 * draws them under {@link #beginAttached}, which maps vanilla's hotbar spot onto this one.
 */
public final class CustomHotbar {
    public static final int SLOT = 20, PAD = 1, W = SLOT * 9 + PAD * 2, H = SLOT + PAD * 2;
    private static final int SIDE_GAP = 6;
    private static final Identifier ATTACK_BG = Identifier.withDefaultNamespace("hud/hotbar_attack_indicator_background");
    private static final Identifier ATTACK_PROGRESS = Identifier.withDefaultNamespace("hud/hotbar_attack_indicator_progress");
    private static final Spring SELECT = Spring.smooth(0.0F);
    private static long lastNanos;
    private static boolean initialized;

    private CustomHotbar() { }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    public static boolean active() {
        Minecraft mc = mc();
        return Nelianoptions.customHotbarEnabled && mc.gameMode != null && mc.gameMode.getPlayerMode() != GameType.SPECTATOR;
    }

    public static int getX() {
        if (Nelianoptions.customHotbarX >= 0) return Nelianoptions.customHotbarX;
        return (mc().getWindow().getGuiScaledWidth() - Math.round(W * Nelianoptions.customHotbarScale)) / 2;
    }

    public static int getY() {
        if (Nelianoptions.customHotbarY >= 0) return Nelianoptions.customHotbarY;
        return mc().getWindow().getGuiScaledHeight() - Math.round(H * Nelianoptions.customHotbarScale);
    }

    /** Maps vanilla's hotbar spot (w/2 - 91, h - 22) onto the custom hotbar, with its scale. */
    public static void beginAttached(GuiGraphics g) {
        float s = Nelianoptions.customHotbarScale;
        g.pose().translate(getX(), getY());
        g.pose().scale(s, s);
        g.pose().translate(-(g.guiWidth() / 2 - 91), -(g.guiHeight() - 22));
    }

    /** In game: drawn at vanilla's hotbar spot, inside {@link #beginAttached}. */
    public static void renderAttached(GuiGraphics g, float partialTicks) {
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2 - 91, g.guiHeight() - 22);
        draw(g, partialTicks);
        offhandAndAttack(g, partialTicks);
        g.pose().popMatrix();
    }

    /** Offhand item (own small surface) and the "Hotbar" attack indicator, on vanilla's sides. */
    private static void offhandAndAttack(GuiGraphics g, float partialTicks) {
        Minecraft mc = mc();
        if (!(mc.getCameraEntity() instanceof Player player) || mc.player == null) return;
        boolean offhandLeft = player.getMainArm() == HumanoidArm.RIGHT;
        ItemStack stack = player.getOffhandItem();
        if (!stack.isEmpty()) {
            int x = offhandLeft ? -SIDE_GAP - H : W + SIDE_GAP;
            HudGlass.surface(g, x, 0, H, H);
            Draw.roundRect(g, x + PAD + 1, PAD + 1, SLOT - 2, SLOT - 2, 4, 0x14FFFFFF);
            item(g, player, stack, x + PAD + 2, PAD + 2, partialTicks, 10);
        }
        if (mc.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
            float f = mc.player.getAttackStrengthScale(0.0F);
            if (f < 1.0F) {
                int x = offhandLeft ? W + 6 : -24;
                int h = (int) (f * 19.0F);
                g.blitSprite(RenderPipelines.GUI_TEXTURED, ATTACK_BG, x, 2, 18, 18);
                g.blitSprite(RenderPipelines.GUI_TEXTURED, ATTACK_PROGRESS, 18, 18, 0, 18 - h, x, 20 - h, 18, h);
            }
        }
    }

    private static void item(GuiGraphics g, Player player, ItemStack stack, int ix, int iy, float partialTicks, int seed) {
        float pop = stack.getPopTime() - partialTicks;
        if (pop > 0.0F) {
            float f = 1.0F + pop / 5.0F;
            g.pose().pushMatrix();
            g.pose().translate(ix + 8, iy + 12);
            g.pose().scale(1.0F / f, (f + 1.0F) / 2.0F);
            g.pose().translate(-(ix + 8), -(iy + 12));
        }
        g.renderItem(player, stack, ix, iy, seed);
        if (pop > 0.0F) g.pose().popMatrix();
        g.renderItemDecorations(mc().font, stack, ix, iy);
    }

    /** Draws the hotbar at (0, 0), unscaled (HUD editor and in game). */
    public static void draw(GuiGraphics g, float partialTicks) {
        Minecraft mc = mc();
        if (!(mc.getCameraEntity() instanceof Player player)) return;
        int current = player.getInventory().getSelectedSlot();
        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0.0F : (now - lastNanos) / 1.0E9F;
        lastNanos = now;
        if (!initialized) {
            SELECT.snap(current);
            initialized = true;
        }
        float sel = SELECT.target(current).update(dt);

        HudGlass.surface(g, 0, 0, W, H);
        for (int i = 0; i < 9; i++) Draw.roundRect(g, PAD + i * SLOT + 1, PAD + 1, SLOT - 2, SLOT - 2, 4, 0x14FFFFFF);
        Draw.roundRect(g, PAD + sel * SLOT + 0.5F, PAD + 0.5F, SLOT - 1, SLOT - 1, 5, 0x38FFFFFF);
        Draw.roundRing(g, PAD + sel * SLOT + 0.5F, PAD + 0.5F, SLOT - 1, SLOT - 1, 5, 1, 0x99FFFFFF, 0x99FFFFFF);
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            item(g, player, stack, PAD + i * SLOT + 2, PAD + 2, partialTicks, i + 1);
        }
    }
}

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
    /** Slot of the last frame, and how often the selection went round the end of the bar since it last rested. */
    private static int lastSlot, turns;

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

    /**
     * Selection position (0..9, in slots). Slots 9 and 1 are neighbours, like when scrolling in vanilla: from the last
     * slot it goes on to the right and comes in from the left of the first one. Above 8 both ends show a part of it.
     */
    private static float selection(int current, float dt) {
        if (!initialized) {
            SELECT.snap(current);
            lastSlot = current;
            initialized = true;
        }
        int step = current - lastSlot;
        if (step <= -7) turns++;       // 9 -> 1 (or two notches in one slow frame)
        else if (step >= 7) turns--;   // 1 -> 9
        lastSlot = current;
        float target = current + turns * 9;
        float sel = SELECT.target(target).update(dt);
        if (turns != 0 && Math.abs(sel - target) < 0.002F) {
            turns = 0;
            SELECT.snap(current);
            sel = current;
        }
        return ((sel % 9.0F) + 9.0F) % 9.0F;
    }

    private static void drawSelection(GuiGraphics g, float sel) {
        Draw.roundRect(g, PAD + sel * SLOT + 0.5F, PAD + 0.5F, SLOT - 1, SLOT - 1, 5, 0x38FFFFFF);
        Draw.roundRing(g, PAD + sel * SLOT + 0.5F, PAD + 0.5F, SLOT - 1, SLOT - 1, 5, 1, 0x99FFFFFF, 0x99FFFFFF);
    }

    /** Draws the hotbar at (0, 0), unscaled (HUD editor and in game). */
    public static void draw(GuiGraphics g, float partialTicks) {
        Minecraft mc = mc();
        if (!(mc.getCameraEntity() instanceof Player player)) return;
        int current = player.getInventory().getSelectedSlot();
        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0.0F : (now - lastNanos) / 1.0E9F;
        lastNanos = now;
        float sel = selection(current, dt);

        HudGlass.surface(g, 0, 0, W, H);
        for (int i = 0; i < 9; i++) Draw.roundRect(g, PAD + i * SLOT + 1, PAD + 1, SLOT - 2, SLOT - 2, 4, 0x14FFFFFF);
        if (sel > 8.0F) {
            // going round the end: cut both parts off at the bar's edges
            g.enableScissor(PAD, 0, W - PAD, H);
            drawSelection(g, sel);
            drawSelection(g, sel - 9.0F);
            g.disableScissor();
        } else {
            drawSelection(g, sel);
        }
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            item(g, player, stack, PAD + i * SLOT + 2, PAD + 2, partialTicks, i + 1);
        }
    }
}

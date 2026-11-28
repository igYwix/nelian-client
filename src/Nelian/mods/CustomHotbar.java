package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.ShaderRect;
import client.Nelian.Render.animation.Spring;
import client.Nelian.gui.HudGlass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/**
 * Replacement for the vanilla hotbar: one HudGlass surface, rounded slots and a selection
 * highlight that slides between slots. Same footprint as vanilla (182x22) so the default
 * position matches; X/Y below zero means "bottom centre" and follows the screen size.
 */
public final class CustomHotbar {
    public static final int SLOT = 20, PAD = 1, W = SLOT * 9 + PAD * 2, H = SLOT + PAD * 2;

    private static final Minecraft MC = Minecraft.getMinecraft();
    private static final Spring SELECT = Spring.smooth(0.0F);
    private static long lastNanos;
    private static boolean initialized;

    private CustomHotbar() { }

    public static boolean isAuto() {
        return Nelianoptions.customHotbarX < 0 || Nelianoptions.customHotbarY < 0;
    }

    public static int getX() {
        if (Nelianoptions.customHotbarX >= 0) return Nelianoptions.customHotbarX;
        ScaledResolution sr = new ScaledResolution(MC);
        return (sr.getScaledWidth() - Math.round(W * Nelianoptions.customHotbarScale)) / 2;
    }

    public static int getY() {
        if (Nelianoptions.customHotbarY >= 0) return Nelianoptions.customHotbarY;
        ScaledResolution sr = new ScaledResolution(MC);
        return sr.getScaledHeight() - Math.round(H * Nelianoptions.customHotbarScale);
    }

    /**
     * Moves vanilla elements that sit around the hotbar (health, food, armor, air, XP and
     * horse jump bar, held item name) along with it. Vanilla draws them relative to the
     * default hotbar at (w/2 - 91, h - 22); this maps that spot onto the custom hotbar,
     * including its scale. Must be paired with {@link #endAttached()}.
     */
    public static void beginAttached(ScaledResolution sr) {
        GlStateManager.pushMatrix();
        if (!Nelianoptions.customHotbarEnabled || MC.playerController == null || MC.playerController.isSpectator()) return;
        float s = Nelianoptions.customHotbarScale;
        GlStateManager.translate(getX(), getY(), 0.0F);
        GlStateManager.scale(s, s, 1.0F);
        GlStateManager.translate(-(sr.getScaledWidth() / 2 - 91), -(sr.getScaledHeight() - 22), 0.0F);
    }

    public static void endAttached() {
        GlStateManager.popMatrix();
    }

    /** Draws the hotbar. Called from GuiIngame instead of the vanilla hotbar, and by the HUD editor. */
    public static void render(float partialTicks) {
        if (!(MC.getRenderViewEntity() instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) MC.getRenderViewEntity();
        int current = player.inventory.currentItem;

        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0.0F : (now - lastNanos) / 1.0E9F;
        lastNanos = now;
        if (!initialized) {
            SELECT.snap(current);
            initialized = true;
        }
        float sel = SELECT.target(current).update(dt);

        float scale = Nelianoptions.customHotbarScale;
        GlStateManager.pushMatrix();
        GlStateManager.translate(getX(), getY(), 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);

        HudGlass.surface(0, 0, W, H);
        for (int i = 0; i < 9; i++) {
            ShaderRect.draw(PAD + i * SLOT + 1, PAD + 1, SLOT - 2, SLOT - 2, 4, 4, 0x14FFFFFF, 0x14FFFFFF, 0, 0.0F, 0.0F);
        }
        ShaderRect.draw(PAD + sel * SLOT + 0.5F, PAD + 0.5F, SLOT - 1, SLOT - 1, 5, 5,
                0x40FFFFFF, 0x2EFFFFFF, 0x99FFFFFF, 1.0F, 0.0F);
        restore();

        GlStateManager.enableRescaleNormal();
        RenderHelper.enableGUIStandardItemLighting();
        RenderItem ri = MC.getRenderItem();
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.inventory.mainInventory[i];
            if (stack == null) continue;
            int ix = PAD + i * SLOT + 2, iy = PAD + 2;
            float pop = stack.animationsToGo - partialTicks;
            if (pop > 0.0F) {
                float f = 1.0F + pop / 5.0F;
                GlStateManager.pushMatrix();
                GlStateManager.translate(ix + 8, iy + 12, 0.0F);
                GlStateManager.scale(1.0F / f, (f + 1.0F) / 2.0F, 1.0F);
                GlStateManager.translate(-(ix + 8), -(iy + 12), 0.0F);
            }
            ri.renderItemAndEffectIntoGUI(stack, ix, iy);
            if (pop > 0.0F) GlStateManager.popMatrix();
            ri.renderItemOverlays(MC.fontRendererObj, stack, ix, iy);
        }
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        restore();
    }

    private static void restore() {
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}

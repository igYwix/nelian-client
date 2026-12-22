package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.tileentity.TileEntitySkull;
import org.lwjgl.opengl.Display;

/**
 * Optimization mods (Optimizations tab): Background FPS, Chunk Update Limit,
 * Render Distance Limits and Particle Limit. On/off state lives in {@link Nelianoptions}.
 */
public final class OptimizationMods {
    private OptimizationMods() { }

    // ================================================================== Background FPS

    public static final Setting.Slider BG_FPS = new Setting.Slider("Background FPS", 15.0F, 5.0F, 60.0F, 5.0F);
    public static final Setting.Slider BG_MINIMIZED_FPS = new Setting.Slider("Minimized FPS", 5.0F, 1.0F, 30.0F, 1.0F);

    /** Frame cap while the window is not focused (vanilla: 15). */
    public static int backgroundFps() {
        if (!Nelianoptions.backgroundFpsEnabled) return 15;
        if (!Display.isVisible()) return BG_MINIMIZED_FPS.getInt();
        return BG_FPS.getInt();
    }

    // ================================================================== Chunk Update Limit

    public static final Setting.Slider CU_PER_SECOND = new Setting.Slider("Updates Per Second", 60.0F, 10.0F, 250.0F, 10.0F);

    private static long chunkBudgetAt;
    private static double chunkBudget;

    /** Called before each chunk rebuild is queued; false = wait for the next frame. */
    public static boolean allowChunkUpdate() {
        if (!Nelianoptions.chunkUpdateLimitEnabled) return true;
        // The allowance refills continuously (at most 100 ms worth is saved up). A counter reset once a second let
        // the whole second's updates run in the first frames and then froze every update until the next second.
        long now = System.nanoTime();
        double perSecond = CU_PER_SECOND.getInt();
        chunkBudget = Math.min(Math.max(1.0D, perSecond * 0.1D), chunkBudget + (now - chunkBudgetAt) / 1.0E9D * perSecond);
        chunkBudgetAt = now;
        if (chunkBudget < 1.0D) return false;
        chunkBudget -= 1.0D;
        return true;
    }

    // ================================================================== Render Distance Limits

    public static final Setting.Slider RD_ENTITY = new Setting.Slider("Entity Distance", 64.0F, 16.0F, 128.0F, 8.0F);
    public static final Setting.Slider RD_TILE = new Setting.Slider("Sign & Skull Distance", 32.0F, 8.0F, 64.0F, 4.0F);
    public static final Setting.Bool RD_PLAYERS = new Setting.Bool("Limit Players Too", false);

    /** RenderManager.shouldRender: hides non-player entities beyond the limit. */
    public static boolean entityVisible(Entity entity, double camX, double camY, double camZ) {
        if (!Nelianoptions.renderLimitsEnabled) return true;
        Minecraft mc = Minecraft.getMinecraft();
        if (entity == mc.getRenderViewEntity() || entity == mc.thePlayer) return true;
        if (entity instanceof EntityPlayer && !RD_PLAYERS.isOn()) return true;
        if (entity.riddenByEntity == mc.thePlayer) return true;
        double max = RD_ENTITY.getFloat();
        return entity.getDistanceSq(camX, camY, camZ) <= max * max;
    }

    /** TileEntityRendererDispatcher: signs, skulls and banners have the most expensive renderers. */
    public static boolean tileEntityVisible(TileEntity te, double distanceSq) {
        if (!Nelianoptions.renderLimitsEnabled) return true;
        if (!(te instanceof TileEntitySign) && !(te instanceof TileEntitySkull) && !(te instanceof TileEntityBanner)) return true;
        double max = RD_TILE.getFloat();
        return distanceSq <= max * max;
    }

    // ================================================================== Particle Limit

    public static final Setting.Slider PL_MAX = new Setting.Slider("Max Particles", 1000.0F, 100.0F, 4000.0F, 100.0F);

    /** Cap over all layers together, used by EffectRenderer.addEffect; 0 = off (vanilla: 4000 per layer). */
    public static int particleCap() {
        return Nelianoptions.particleLimitEnabled ? PL_MAX.getInt() : 0;
    }
}

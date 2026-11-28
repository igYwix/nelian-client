package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Optimization mods (Optimizations tab), same settings as 1.8.9: Background FPS, Render Distance
 * Limits and Particle Limit. (Chunk Update Limit has no 1.21 counterpart yet: chunk sections are
 * compiled on worker threads and uploaded in a time budget by vanilla.)
 */
public final class OptimizationMods {
    private OptimizationMods() { }

    // ================================================================== Background FPS

    public static final Setting.Slider BG_FPS = new Setting.Slider("Background FPS", 15.0F, 5.0F, 60.0F, 5.0F);
    public static final Setting.Slider BG_MINIMIZED_FPS = new Setting.Slider("Minimized FPS", 5.0F, 1.0F, 30.0F, 1.0F);

    /** Frame cap while the window is unfocused or minimized; 0 = vanilla decides. */
    public static int backgroundFps(Minecraft mc, int normalLimit) {
        if (!Nelianoptions.backgroundFpsEnabled) return 0;
        if (mc.getWindow().isIconified()) return BG_MINIMIZED_FPS.getInt();
        if (!mc.isWindowActive()) return Math.min(normalLimit, BG_FPS.getInt());
        return 0;
    }

    // ================================================================== Render Distance Limits

    public static final Setting.Slider RD_ENTITY = new Setting.Slider("Entity Distance", 64.0F, 16.0F, 128.0F, 8.0F);
    public static final Setting.Slider RD_TILE = new Setting.Slider("Sign & Skull Distance", 32.0F, 8.0F, 64.0F, 4.0F);
    public static final Setting.Bool RD_PLAYERS = new Setting.Bool("Limit Players Too", false);

    /** EntityRenderDispatcher.shouldRender: hides non-player entities beyond the limit. */
    public static boolean entityVisible(Entity entity, double camX, double camY, double camZ) {
        if (!Nelianoptions.renderLimitsEnabled) return true;
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.getCameraEntity() || entity == mc.player) return true;
        if (entity instanceof Player && !RD_PLAYERS.isOn()) return true;
        if (mc.player != null && entity.hasPassenger(mc.player)) return true;
        double max = RD_ENTITY.getFloat();
        return entity.distanceToSqr(camX, camY, camZ) <= max * max;
    }

    /** BlockEntityRenderDispatcher: signs, skulls and banners have the most expensive renderers. */
    public static boolean blockEntityVisible(BlockEntity be, Vec3 camera) {
        if (!Nelianoptions.renderLimitsEnabled) return true;
        if (!(be instanceof SignBlockEntity) && !(be instanceof SkullBlockEntity) && !(be instanceof BannerBlockEntity)) return true;
        double max = RD_TILE.getFloat();
        return Vec3.atCenterOf(be.getBlockPos()).distanceToSqr(camera) <= max * max;
    }

    // ================================================================== Particle Limit

    public static final Setting.Slider PL_MAX = new Setting.Slider("Max Particles", 1000.0F, 100.0F, 4000.0F, 100.0F);

    /** Per-group cap used by ParticleGroup.add (vanilla: 16384). */
    public static int particleCap() {
        return Nelianoptions.particleLimitEnabled ? Math.max(25, PL_MAX.getInt() / 4) : 16384;
    }
}

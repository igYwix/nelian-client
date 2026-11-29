package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.animation.Easing;
import net.minecraft.client.Minecraft;

/**
 * Better Zoom (mod id 10): hold the Zoom key (C, Controls > Nelian) to zoom, like OptiFine. With the mod on the zoom eases in and out;
 * with it off it snaps. Smooth camera is switched on while zooming, as OptiFine does. With the mod on, the mouse wheel zooms
 * further while the key is held (4x up to 16x, like the 1.8.9 client) instead of changing the hotbar slot.
 */
public final class Zoom {
    private static final float FACTOR = 4.0F;
    private static final long DURATION_MS = 160L;
    private static final float EXTRA_MAX = 12.0F;
    private static final float EXTRA_STEP = 1.0F;

    private static float extra;

    private static boolean zooming;
    private static boolean smoothBefore;
    private static long changedAt;
    private static float from = 1.0F, to = 1.0F;

    private Zoom() { }

    public static void tick(Minecraft mc) {
        boolean down = mc.screen == null && mc.level != null && mc.options.keyNelianZoom.isDown();
        if (down == zooming) return;
        from = current();
        extra = 0.0F;
        to = down ? FACTOR : 1.0F;
        changedAt = System.currentTimeMillis();
        zooming = down;
        if (down) {
            smoothBefore = mc.options.smoothCamera;
            mc.options.smoothCamera = true;
        } else {
            mc.options.smoothCamera = smoothBefore;
        }
    }

    /** {@code MouseHandler.onScroll} in game (no screen). True = the wheel step was used for zoom, so the hotbar keeps its slot. */
    public static boolean onScroll(int direction) {
        if (!zooming || !Nelianoptions.betterZoomEnabled || direction == 0) return false;
        float next = Math.max(0.0F, Math.min(EXTRA_MAX, extra + (direction > 0 ? EXTRA_STEP : -EXTRA_STEP)));
        if (next != extra) {
            from = current();
            extra = next;
            to = FACTOR + extra;
            changedAt = System.currentTimeMillis();
        }
        return true;
    }

    private static float current() {
        if (!Nelianoptions.betterZoomEnabled) return to;
        double t = (System.currentTimeMillis() - changedAt) / (double) DURATION_MS;
        return (float) (from + (to - from) * Easing.EASE_OUT_CUBIC.apply(t));
    }

    /** End of {@code GameRenderer.getFov}. Only the world camera zooms, not the hand. */
    public static float applyFov(float fov, boolean worldCamera) {
        if (!worldCamera) return fov;
        float factor = current();
        return factor <= 1.0001F ? fov : fov / factor;
    }
}

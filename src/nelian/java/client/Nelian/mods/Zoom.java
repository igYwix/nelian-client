package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.animation.Easing;
import net.minecraft.client.Minecraft;

/**
 * Better Zoom (mod id 10): hold the Zoom key (C, Controls > Nelian) to zoom, like OptiFine. With the mod on the zoom eases in and out;
 * with it off it snaps. Smooth camera is switched on while zooming, as OptiFine does.
 */
public final class Zoom {
    private static final float FACTOR = 4.0F;
    private static final long DURATION_MS = 160L;

    private static boolean zooming;
    private static boolean smoothBefore;
    private static long changedAt;
    private static float from = 1.0F, to = 1.0F;

    private Zoom() { }

    public static void tick(Minecraft mc) {
        boolean down = mc.screen == null && mc.level != null && mc.options.keyNelianZoom.isDown();
        if (down == zooming) return;
        from = current();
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

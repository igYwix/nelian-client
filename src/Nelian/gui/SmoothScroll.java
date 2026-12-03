package client.Nelian.gui;

/**
 * Frame-rate independent smooth scrolling for settings pages. The wheel moves the target, the
 * shown offset follows it exponentially (same speed at 30 and 300 FPS).
 */
public final class SmoothScroll {
    private float offset, target, max;
    private long last;

    public void wheel(int dWheel, float step) {
        if (dWheel == 0) return;
        target = clamp(target - Math.signum(dWheel) * step);
    }

    public void setMax(float max) {
        this.max = Math.max(0.0F, max);
        target = clamp(target);
    }

    public void setTarget(float t) {
        target = clamp(t);
    }

    /** Advances the animation; call once per frame before drawing. */
    public float update() {
        long now = System.nanoTime();
        float dt = last == 0L ? 0.0F : Math.min(0.1F, (now - last) / 1.0E9F);
        last = now;
        offset += (target - offset) * (1.0F - (float) Math.exp(-dt * 16.0F));
        if (Math.abs(target - offset) < 0.05F) offset = target;
        offset = clamp(offset);
        return offset;
    }

    public float offset() {
        return offset;
    }

    public float max() {
        return max;
    }

    /**
     * One frame of the same smoothing for pages that keep their own offset/target fields.
     * {@code clock} holds the previous frame's nanoTime (one element, starts at 0).
     */
    public static float follow(float offset, float target, long[] clock) {
        long now = System.nanoTime();
        float dt = clock[0] == 0L ? 0.0F : Math.min(0.1F, (now - clock[0]) / 1.0E9F);
        clock[0] = now;
        offset += (target - offset) * (1.0F - (float) Math.exp(-dt * 16.0F));
        return Math.abs(target - offset) < 0.05F ? target : offset;
    }

    private float clamp(float v) {
        return Math.max(0.0F, Math.min(max, v));
    }
}

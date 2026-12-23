package client.Nelian.gui;

/**
 * Smooth wheel scrolling for vanilla's lists ({@code AbstractScrollArea}: options, worlds, servers, packs ...):
 * the wheel moves a target and the shown position follows it, at the same speed at every frame rate (like the
 * 1.8.9 {@code SmoothScroll} and the Nelian pages). Anything else that moves the list ends the glide.
 */
public final class SmoothScroll {
    private double target;
    private boolean gliding, stepping;
    private long last;

    public void wheel(double shown, double delta, double max) {
        if (!gliding) {
            target = shown;
            last = System.nanoTime();
        }
        target = Math.max(0.0, Math.min(max, target + delta));
        gliding = true;
    }

    public boolean gliding() {
        return gliding;
    }

    /** The position for the next frame; the caller sets it and then calls {@link #stepped()}. */
    public double step(double shown, double max) {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1.0E9);
        last = now;
        stepping = true;
        target = Math.max(0.0, Math.min(max, target));
        double next = shown + (target - shown) * (1.0 - Math.exp(-dt * 16.0));
        if (Math.abs(target - next) < 0.3) {
            gliding = false;
            return target;
        }
        return next;
    }

    public void stepped() {
        stepping = false;
    }

    /** The position changed; not by {@link #step}: the list stays where it was put. */
    public void moved() {
        if (!stepping) gliding = false;
    }
}

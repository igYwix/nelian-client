package client.Nelian.Render.animation;

/**
 * Length of the last frame, for simple "move a part of the way every frame" animations. A fixed factor per frame made
 * them slow at low FPS and instant at high FPS; {@link #ease} gives the factor for the real frame time instead.
 */
public final class FrameTime {
    private static float seconds = 1.0F / 60.0F;

    private FrameTime() { }

    /** Called once per frame by {@code Minecraft.runGameLoop}. */
    public static void frame(long nanos) {
        seconds = Math.max(0.0F, Math.min(0.1F, nanos / 1.0E9F));
    }

    /** The last frame's length counted in frames of 60 FPS (1 at 60 FPS, 0.25 at 240). */
    public static float frames() {
        return seconds * 60.0F;
    }

    /** Factor for this frame that looks like {@code at60} per frame at 60 FPS. */
    public static float ease(float at60) {
        return 1.0F - (float) Math.pow(1.0F - at60, frames());
    }
}

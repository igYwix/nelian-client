package client.Nelian.loading;

/**
 * Lets long loading loops on the render thread show splash frames while they work, so the window
 * never freezes. The splash installs a frame renderer with {@link #begin}; loaders call
 * {@link #tick()} at points where no GL state of theirs is pending (between CPU-only steps).
 * Outside the splash, or on another thread, tick() does nothing.
 */
public final class SplashPump {
    private static final long FRAME_NANOS = 16_000_000L;
    private static volatile Runnable frame;
    private static volatile Thread owner;
    private static boolean drawing;
    private static long lastFrame;

    private SplashPump() { }

    public static void begin(Runnable drawFrame) {
        owner = Thread.currentThread();
        frame = drawFrame;
        lastFrame = System.nanoTime();
    }

    public static void end() {
        frame = null;
        owner = null;
    }

    public static boolean active() {
        return frame != null && Thread.currentThread() == owner;
    }

    public static void tick() {
        Runnable r = frame;
        if (r == null || Thread.currentThread() != owner || drawing) return;
        long now = System.nanoTime();
        if (now - lastFrame < FRAME_NANOS) return;
        lastFrame = now;
        drawing = true;
        try {
            r.run();
        } finally {
            drawing = false;
        }
    }
}

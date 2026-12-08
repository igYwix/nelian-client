package client.Nelian.mods;

import java.util.Arrays;

/**
 * Frame times for the Frame Time Graph. The game loop reports every frame interval
 * ({@link #record}), so the numbers include everything (world, HUD, frame limiter), not just
 * the HUD. Statistics are recomputed four times a second, never per frame.
 *
 * <ul>
 *   <li>average FPS: 1000 / mean frame time over the last ~5 seconds,</li>
 *   <li>1% low: 1000 / mean of the slowest 1% of those frames (how bad the stutters are),</li>
 *   <li>max: the slowest frame of the window.</li>
 * </ul>
 */
public final class FrameStats {
    /** Frames shown in the graph (one pixel each). */
    public static final int GRAPH = 120;
    private static final int N = 1024; // power of two
    private static final float WINDOW_MS = 5000.0F;
    private static final long REFRESH_NS = 250_000_000L;

    private static final float[] MS = new float[N];
    private static final float[] SORT = new float[N];
    private static int head, count;
    private static long lastRefresh;

    private static float avgMs, maxMs, scaleMs = 20.0F;
    private static String avgText = "-- fps", lowText = "1% low --", maxText = "max -- ms";

    private FrameStats() {}

    /** One frame interval in nanoseconds, from the game loop. */
    public static void record(long nanos) {
        if (nanos <= 0L) return;
        MS[head] = nanos / 1_000_000.0F;
        head = (head + 1) & (N - 1);
        if (count < N) count++;
        if (DEV_LOG) devLog();
    }

    // dev only: NELIAN_DEV_FRAMELOG=1 writes the statistics to the log every 5 seconds
    private static final boolean DEV_LOG = System.getenv("NELIAN_DEV_FRAMELOG") != null;
    private static long devLogAt;

    private static void devLog() {
        long now = System.nanoTime();
        if (devLogAt == 0L) { devLogAt = now; return; }
        if (now - devLogAt < 5_000_000_000L) return;
        devLogAt = now;
        lastRefresh = 0L;
        refresh();
        System.out.println("[Frames] " + avgText + ", " + lowText + ", " + maxText + ", avg " + (Math.round(avgMs * 100.0F) / 100.0F) + " ms");
    }

    /** True in dev measurement runs (NELIAN_DEV_FRAMELOG). */
    public static boolean measuring() { return DEV_LOG; }

    public static int count() { return count; }

    /** Frame time in ms; 0 = newest. Only for i < count(). */
    public static float frame(int i) {
        return MS[(head - 1 - i) & (N - 1)];
    }

    /** Recomputes the statistics if they are older than 250 ms. Call before reading them. */
    public static void refresh() {
        long now = System.nanoTime();
        if (now - lastRefresh < REFRESH_NS) return;
        lastRefresh = now;
        int n = 0;
        float total = 0.0F;
        while (n < count && total < WINDOW_MS) {
            float f = frame(n);
            SORT[n++] = f;
            total += f;
        }
        if (n == 0) return;
        avgMs = total / n;
        Arrays.sort(SORT, 0, n);
        int worst = Math.max(1, n / 100);
        float w = 0.0F;
        for (int i = n - worst; i < n; i++) w += SORT[i];
        float lowFps = 1000.0F / (w / worst);
        maxMs = SORT[n - 1];
        // graph height: about three average frames, so both smooth play and spikes stay readable
        scaleMs = Math.max(5.0F, Math.min(50.0F, avgMs * 3.0F));
        avgText = Math.round(1000.0F / avgMs) + " fps";
        lowText = "1% low " + Math.round(lowFps);
        maxText = "max " + (Math.round(maxMs * 10.0F) / 10.0F) + " ms";
    }

    public static float averageMs() { return avgMs; }
    /** Frame time at the top of the graph. */
    public static float scaleMs() { return scaleMs; }
    public static String averageText() { return avgText; }
    public static String lowText() { return lowText; }
    public static String maxText() { return maxText; }

    /** A frame clearly slower than the average (drawn in the warning colour). */
    public static boolean isSpike(float ms) {
        return ms > avgMs * 2.0F && ms > avgMs + 4.0F;
    }
}

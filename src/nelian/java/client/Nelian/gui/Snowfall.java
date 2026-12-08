package client.Nelian.gui;

import java.util.Random;

/**
 * Snow over the menu background in December ({@link client.Nelian.Seasonal}). Plain simulation,
 * the same file in both clients; each client draws the flakes with its own renderer.
 * Flakes sit at random depths: nearer ones are bigger, brighter and faster. They fall straight,
 * sway a little and drift slowly with a light wind. Positions are in window pixels and the look
 * is tuned for a 1080 px tall window, scaled with the window height.
 */
public final class Snowfall {
    public static final Snowfall MENU = new Snowfall();

    private static final int MAX = 220;
    /** Flakes for a 16:9 window; wider or narrower windows get proportionally more or fewer. */
    private static final int PER_16_9 = 150;

    public final float[] x = new float[MAX], y = new float[MAX], size = new float[MAX], alpha = new float[MAX];
    private final float[] depth = new float[MAX], baseX = new float[MAX], phase = new float[MAX], freq = new float[MAX];
    private final Random rnd = new Random();
    private int count, w, h;
    private long last;
    private float time;

    private Snowfall() { }

    /** Moves every flake to now for a {@code w} x {@code h} pixel window; returns how many to draw. */
    public int update(int w, int h) {
        if (w <= 0 || h <= 0) return 0;
        long now = System.nanoTime();
        // a long gap (menu hidden, game was open) just resumes instead of jumping
        float dt = last == 0L ? 0.0F : Math.min((now - last) / 1.0E9F, 0.1F);
        last = now;
        if (w != this.w || h != this.h) resize(w, h);
        time += dt;

        float unit = h / 1080.0F;
        float wind = 9.0F * unit;
        for (int i = 0; i < count; i++) {
            float d = depth[i];
            y[i] += (28.0F + 62.0F * d) * unit * dt;
            baseX[i] += wind * (0.5F + d) * dt;
            if (y[i] - size[i] > h) spawn(i, true);
            if (baseX[i] > w + 20.0F * unit) baseX[i] -= w + 40.0F * unit;
            x[i] = baseX[i] + (float) Math.sin(time * freq[i] + phase[i]) * (4.0F + 10.0F * d) * unit;
        }
        return count;
    }

    private void resize(int w, int h) {
        this.w = w;
        this.h = h;
        count = Math.max(40, Math.min(MAX, Math.round(PER_16_9 * (w / (float) h) / (16.0F / 9.0F))));
        // spread over the whole window, not a curtain coming down from the top
        for (int i = 0; i < count; i++) spawn(i, false);
    }

    private void spawn(int i, boolean atTop) {
        float unit = h / 1080.0F;
        float d = (float) Math.pow(rnd.nextFloat(), 1.7F);   // most flakes far away
        depth[i] = d;
        size[i] = (2.2F + 3.8F * d) * unit;
        alpha[i] = 0.28F + 0.5F * d;
        baseX[i] = rnd.nextFloat() * w;
        y[i] = atTop ? -size[i] - rnd.nextFloat() * 40.0F * unit : rnd.nextFloat() * h;
        phase[i] = rnd.nextFloat() * 6.2831855F;
        freq[i] = 0.5F + rnd.nextFloat() * 0.9F;
        x[i] = baseX[i];
    }
}

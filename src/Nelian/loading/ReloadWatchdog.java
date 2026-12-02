package client.Nelian.loading;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Logs where the startup splash is stuck. While active, a daemon thread checks every second
 * whether the current step (set with {@link #step}) has been running for a long time; if so it
 * writes the step name and the watched thread's stack trace to the log. Only diagnostics: it
 * never interrupts or changes the loading.
 */
public final class ReloadWatchdog {
    private static final Logger LOGGER = LogManager.getLogger("ReloadWatchdog");
    private static final long FIRST_DUMP_MS = 8_000L;
    private static final long DUMP_INTERVAL_MS = 10_000L;
    private static final int MAX_DUMPS = 12;

    private static volatile Thread watched;
    private static volatile String step = "";
    private static volatile long stepStarted;
    private static volatile long beganAt;
    private static Thread checker;

    private ReloadWatchdog() { }

    public static synchronized void begin(String firstStep) {
        watched = Thread.currentThread();
        beganAt = System.currentTimeMillis();
        step(firstStep);
        if (checker != null) return;
        checker = new Thread(ReloadWatchdog::run, "Nelian Reload Watchdog");
        checker.setDaemon(true);
        checker.start();
    }

    public static void end() {
        Thread t = watched;
        watched = null;
        if (t != null && beganAt > 0L) {
            LOGGER.info("[ReloadWatchdog] splash done in " + (System.currentTimeMillis() - beganAt) + " ms");
        }
    }

    /** Names what the watched thread does next. Steps taking 1 s or more are logged when they end. */
    public static void step(String name) {
        if (watched == null || Thread.currentThread() != watched) return;
        long now = System.currentTimeMillis();
        String prev = step;
        long took = now - stepStarted;
        if (stepStarted > 0L && took >= 1_000L && prev != null && !prev.isEmpty()) {
            LOGGER.info("[ReloadWatchdog] '" + prev + "' took " + took + " ms");
        }
        step = name;
        stepStarted = now;
    }

    private static void run() {
        String dumpedStep = null;
        long lastDump = 0L;
        int dumps = 0;
        while (true) {
            try {
                Thread.sleep(1_000L);
            } catch (InterruptedException e) {
                return;
            }
            Thread t = watched;
            if (t == null || dumps >= MAX_DUMPS) continue;
            long now = System.currentTimeMillis();
            String s = step;
            long running = now - stepStarted;
            if (running < FIRST_DUMP_MS) continue;
            if (s.equals(dumpedStep) && now - lastDump < DUMP_INTERVAL_MS) continue;
            dumpedStep = s;
            lastDump = now;
            dumps++;
            StringBuilder sb = new StringBuilder();
            sb.append("[ReloadWatchdog] '").append(s).append("' running for ").append(running)
                    .append(" ms (splash ").append(now - beganAt).append(" ms), thread ")
                    .append(t.getName()).append(" state ").append(t.getState());
            Runtime rt = Runtime.getRuntime();
            sb.append(", heap ").append((rt.totalMemory() - rt.freeMemory()) >> 20).append('/')
                    .append(rt.maxMemory() >> 20).append(" MB");
            for (StackTraceElement e : t.getStackTrace()) {
                sb.append("\n    at ").append(e);
            }
            LOGGER.warn(sb.toString());
        }
    }
}

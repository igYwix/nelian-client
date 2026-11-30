package client.Nelian;

import java.lang.management.ManagementFactory;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Logs how long each startup step took ("[Startup] step: 120 ms (total 1830 ms since JVM start)"). */
public final class StartupTimer {
    private static final Logger LOGGER = LogManager.getLogger("Startup");
    private static final long JVM_START = jvmStart();
    private static long last = System.currentTimeMillis();
    private static long lastFrame;
    private static long longestGap;
    private static String lastStep = "start";
    private static volatile boolean done;

    private StartupTimer() { }

    public static synchronized void mark(String step) {
        long now = System.currentTimeMillis();
        LOGGER.info("[Startup] " + step + ": " + (now - last) + " ms (total " + (now - JVM_START) + " ms)");
        last = now;
        lastStep = step;
    }

    /** Called after every frame shown during startup; logs gaps where the window showed nothing new. */
    public static synchronized void frame() {
        if (done) return;
        long now = System.currentTimeMillis();
        if (lastFrame != 0L) {
            long gap = now - lastFrame;
            if (gap > longestGap) longestGap = gap;
            if (gap >= 100L) LOGGER.info("[Startup] no frame for " + gap + " ms (after " + lastStep + ")");
        }
        lastFrame = now;
    }

    public static synchronized void finish() {
        mark("startup finished, longest frame gap " + longestGap + " ms");
        done = true;
    }

    private static long jvmStart() {
        try {
            return ManagementFactory.getRuntimeMXBean().getStartTime();
        } catch (Throwable t) {
            return System.currentTimeMillis();
        }
    }
}

package client.Nelian.loading;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Runs CPU/IO-only loading work (decoding PNGs, parsing JSON, checking files) on worker threads.
 * The calling thread keeps drawing splash frames ({@link SplashPump#tick()}) while it waits.
 *
 * Results are only a cache: an item whose work failed or returned null is simply missing from
 * the result, and callers fall back to their original sequential code, which then logs or
 * throws exactly as before.
 */
public final class ParallelLoad {
    public interface Work<T, R> {
        R apply(T item) throws Exception;
    }

    private static final int THREADS = Math.max(2, Math.min(8, Runtime.getRuntime().availableProcessors() - 1));
    private static final ExecutorService POOL = Executors.newFixedThreadPool(THREADS, r -> {
        Thread t = new Thread(r, "Nelian Loader");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });

    private ParallelLoad() { }

    public static <T, R> Map<T, R> map(Collection<T> items, Work<T, R> work) {
        final List<T> list = new ArrayList<T>(items);
        final Map<T, R> out = new ConcurrentHashMap<T, R>();
        if (list.isEmpty()) return out;
        final AtomicInteger next = new AtomicInteger();
        int workers = Math.min(THREADS, list.size());
        final CountDownLatch done = new CountDownLatch(workers);
        for (int w = 0; w < workers; w++) {
            POOL.execute(() -> {
                try {
                    int i;
                    while ((i = next.getAndIncrement()) < list.size()) {
                        T item = list.get(i);
                        try {
                            R r = work.apply(item);
                            if (r != null && item != null) out.put(item, r);
                        } catch (Throwable ignored) {
                            // the caller's sequential fallback reports it
                        }
                    }
                } finally {
                    done.countDown();
                }
            });
        }
        try {
            while (!done.await(4L, TimeUnit.MILLISECONDS)) {
                SplashPump.tick();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return out;
    }
}

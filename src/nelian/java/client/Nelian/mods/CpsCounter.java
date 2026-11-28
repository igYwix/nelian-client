package client.Nelian.mods;

import java.util.ArrayDeque;
import java.util.Iterator;

public class CpsCounter {
    private static final long WINDOW_MS = 1000L;
    private final ArrayDeque<Long> leftClicks = new ArrayDeque<Long>();
    private final ArrayDeque<Long> rightClicks = new ArrayDeque<Long>();

    public void registerLeftClick() {
        long now = System.currentTimeMillis();
        leftClicks.addLast(now);
        purgeOld(leftClicks, now);
    }

    public void registerRightClick() {
        long now = System.currentTimeMillis();
        rightClicks.addLast(now);
        purgeOld(rightClicks, now);
    }

    public int getLeftCPS() {
        purgeOld(leftClicks, System.currentTimeMillis());
        return leftClicks.size();
    }

    public int getRightCPS() {
        purgeOld(rightClicks, System.currentTimeMillis());
        return rightClicks.size();
    }

    public int getTotalCPS() {
        return getLeftCPS() + getRightCPS();
    }

    public void reset() {
        leftClicks.clear();
        rightClicks.clear();
    }

    private void purgeOld(ArrayDeque<Long> queue, long now) {
        Iterator<Long> it = queue.iterator();
        while (it.hasNext()) {
            long t = it.next();
            if (now - t > WINDOW_MS) {
                it.remove();
            } else {
                break;
            }
        }
    }
}
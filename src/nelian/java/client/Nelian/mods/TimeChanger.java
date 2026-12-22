package client.Nelian.mods;

import client.Nelian.Nelianoptions;

public final class TimeChanger
{
    private static double current = 6000.0;
    private static int lastTarget = -1;
    private static boolean lastFreeze = true;
    private static boolean gliding;
    private static long lastNanos;

    private TimeChanger() { }

    public static boolean isActive()
    {
        return Nelianoptions.timeChangerEnabled;
    }

    public static double apply(long realTime)
    {
        if (!isActive()) return realTime;
        update();
        // keep the real day number: the moon phase and day-based resource pack skies come from it
        return Math.floorDiv(realTime, 24000L) * 24000L + current;
    }

    private static void update()
    {
        long now = System.nanoTime();
        double dt = lastNanos == 0L ? 0.0 : Math.min(0.1, (now - lastNanos) / 1.0E9);
        lastNanos = now;

        int target = Nelianoptions.timeChangerTime;
        boolean freeze = Nelianoptions.timeChangerFreeze;
        boolean smooth = Nelianoptions.timeChangerSmooth;

        if (target != lastTarget || (freeze && !lastFreeze))
        {
            if (lastTarget == -1 || !smooth) current = target; else gliding = true;
            lastTarget = target;
        }
        lastFreeze = freeze;

        if (gliding)
        {
            double delta = shortest(current, target);
            if (Math.abs(delta) < 1.0)
            {
                current = target;
                gliding = false;
            }
            else
            {
                current = wrap(current + delta * (1.0 - Math.exp(-dt * 3.5)));
            }
        }
        else if (freeze)
        {
            current = target;
        }
        else
        {
            current = wrap(current + dt * 20.0 * (Nelianoptions.skyCycleSpeed / 100.0));
        }
    }

    private static double shortest(double from, double to)
    {
        double d = (to - from) % 24000.0;
        if (d > 12000.0) d -= 24000.0;
        if (d < -12000.0) d += 24000.0;
        return d;
    }

    private static double wrap(double ticks)
    {
        ticks %= 24000.0;
        return ticks < 0.0 ? ticks + 24000.0 : ticks;
    }
}
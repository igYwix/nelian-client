package client.Nelian.Render.animation;

import java.util.function.Function;

public enum Easing
{
    LINEAR(t -> t),
    EASE_IN_QUAD(t -> t * t),
    EASE_OUT_QUAD(t -> t * (2.0 - t)),
    EASE_IN_OUT_QUAD(t -> t < 0.5 ? 2.0 * t * t : -1.0 + (4.0 - 2.0 * t) * t),
    EASE_IN_CUBIC(t -> t * t * t),
    EASE_OUT_CUBIC(t -> { double x = t - 1.0; return x * x * x + 1.0; }),
    EASE_IN_OUT_CUBIC(t -> t < 0.5 ? 4.0 * t * t * t : 1.0 + Math.pow(2.0 * t - 2.0, 3.0) / 2.0),
    EASE_IN_QUART(t -> t * t * t * t),
    EASE_OUT_QUART(t -> 1.0 - Math.pow(t - 1.0, 4.0)),
    EASE_IN_OUT_QUART(t -> t < 0.5 ? 8.0 * Math.pow(t, 4.0) : 1.0 - 8.0 * Math.pow(t - 1.0, 4.0)),
    EASE_IN_QUINT(t -> Math.pow(t, 5.0)),
    EASE_OUT_QUINT(t -> 1.0 + Math.pow(t - 1.0, 5.0)),
    EASE_IN_OUT_QUINT(t -> t < 0.5 ? 16.0 * Math.pow(t, 5.0) : 1.0 + 16.0 * Math.pow(t - 1.0, 5.0)),
    EASE_IN_SINE(t -> 1.0 - Math.cos(t * Math.PI / 2.0)),
    EASE_OUT_SINE(t -> Math.sin(t * Math.PI / 2.0)),
    EASE_IN_OUT_SINE(t -> 1.0 - Math.cos(Math.PI * t) / 2.0),
    EASE_IN_EXPO(t -> t == 0.0 ? 0.0 : Math.pow(2.0, 10.0 * t - 10.0)),
    EASE_OUT_EXPO(t -> t == 1.0 ? 1.0 : 1.0 - Math.pow(2.0, -10.0 * t)),
    EASE_IN_OUT_EXPO(t -> t == 0.0 || t == 1.0 ? t : t < 0.5 ? Math.pow(2.0, 20.0 * t - 10.0) / 2.0 : (2.0 - Math.pow(2.0, -20.0 * t + 10.0)) / 2.0),
    EASE_IN_CIRC(t -> 1.0 - Math.sqrt(1.0 - t * t)),
    EASE_OUT_CIRC(t -> Math.sqrt(1.0 - (t - 1.0) * (t - 1.0))),
    EASE_OUT_ELASTIC(t -> t == 0.0 || t == 1.0 ? t : Math.pow(2.0, -10.0 * t) * Math.sin((t * 10.0 - 0.75) * 2.0943951023931953) * 0.5 + 1.0),
    EASE_IN_BACK(t -> 2.70158 * t * t * t - 1.70158 * t * t),
    EASE_OUT_BACK(t -> { double x = t - 1.0; return 1.0 + 2.70158 * x * x * x + 1.70158 * x * x; });

    private final Function<Double, Double> curve;

    Easing(Function<Double, Double> curve)
    {
        this.curve = curve;
    }

    public double apply(double progress)
    {
        return this.curve.apply(Math.max(0.0, Math.min(1.0, progress)));
    }
}

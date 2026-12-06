package client.Nelian.Render.animation;
public final class Animation
{
    private Easing easing;
    private long duration;
    private long startedAt;
    private double startValue;
    private double destinationValue;
    private double value;
    private boolean initialized;
    private boolean exempt;

    public Animation(Easing easing, long duration)
    {
        this.easing = easing;
        this.duration = Math.max(0L, duration);
        this.startedAt = System.currentTimeMillis();
    }

    public void animateTo(double destination)
    {
        if (!this.initialized || this.destinationValue != destination)
        {
            this.initialized = true;
            this.destinationValue = destination;
            this.startValue = this.value;
            this.startedAt = System.currentTimeMillis();
        }

        if (this.duration == 0L || (!this.exempt && client.Nelian.gui.UiPrefs.reduceMotion()))
        {
            this.value = destination;
            return;
        }

        double progress = Math.min(1.0, (double)(System.currentTimeMillis() - this.startedAt) / (double)this.duration);
        double eased = this.easing.apply(progress);
        this.value = this.startValue + (destination - this.startValue) * eased;
    }

    public double getValue() { return this.value; }
    /** Not a UI animation (e.g. the hand); keeps running with Reduce Motion on. */
    public Animation exempt() { this.exempt = true; return this; }
    public void setValue(double value) { this.value = value; this.startValue = value; }
    public void setEasing(Easing easing) { this.easing = easing; }
    public void setDuration(long duration) { this.duration = Math.max(0L, duration); }
}

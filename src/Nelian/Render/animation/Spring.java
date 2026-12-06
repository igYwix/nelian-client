package client.Nelian.Render.animation;

/**
 * Damped spring, the same model CSS/Framer-style "spring" transitions use.
 * Stiffness ~ 170 and damping ~ 26 behave like a gentle ease-out; lower damping
 * gives a small overshoot (bounce), which is what makes hover/press feel alive.
 */
public final class Spring
{
    private static final float STEP = 1.0F / 240.0F;

    private final float stiffness;
    private final float damping;
    private float value;
    private float velocity;
    private float target;

    public Spring(float stiffness, float damping, float initial)
    {
        this.stiffness = stiffness;
        this.damping = damping;
        this.value = initial;
        this.target = initial;
    }

    /** Gentle, no visible overshoot. */
    public static Spring smooth(float initial) { return new Spring(210.0F, 29.0F, initial); }

    /** Small overshoot, for hover lift / scale. */
    public static Spring bouncy(float initial) { return new Spring(320.0F, 18.0F, initial); }

    public Spring target(float target)
    {
        this.target = target;
        return this;
    }

    public float update(float dt)
    {
        if (client.Nelian.gui.UiPrefs.reduceMotion())
        {
            this.value = this.target;
            this.velocity = 0.0F;
            return this.value;
        }
        if (dt <= 0.0F) return this.value;
        dt = Math.min(dt, 0.1F);
        int steps = Math.max(1, (int) Math.ceil(dt / STEP));
        float h = dt / steps;
        for (int i = 0; i < steps; i++)
        {
            float accel = -this.stiffness * (this.value - this.target) - this.damping * this.velocity;
            this.velocity += accel * h;
            this.value += this.velocity * h;
        }
        if (Math.abs(this.value - this.target) < 0.0005F && Math.abs(this.velocity) < 0.0005F)
        {
            this.value = this.target;
            this.velocity = 0.0F;
        }
        return this.value;
    }

    public void snap(float value)
    {
        this.value = value;
        this.target = value;
        this.velocity = 0.0F;
    }

    public void kick(float impulse) { this.velocity += impulse; }

    public float get() { return this.value; }
    public float getTarget() { return this.target; }
}

package client.Nelian.Render.glass;

/** Mutable look of one glass shape. Reuse instances; setters return this for chaining. */
public final class GlassStyle
{
    /** ARGB; alpha = how much the colour replaces the (blurred) backdrop. */
    public int tint = 0x400C0B14;
    /** Overall opacity, used for fade in/out. */
    public float alpha = 1.0F;
    /** How far (gui units) the backdrop is pulled in at the very edge. */
    public float refraction = 6.0F;
    /** Width (gui units) of the refracting band along the edge. */
    public float edge = 9.0F;
    /** Drop shadow size in gui units, 0 = none. */
    public float shadow = 10.0F;
    /** Specular rim strength. */
    public float rim = 1.0F;
    /** Milky white mix, 0..1. */
    public float frost = 0.0F;
    /** Accent light on the rim (ARGB, alpha = strength). */
    public int glow = 0;
    public float hover;
    public float mouseX = -10000.0F;
    public float mouseY = -10000.0F;

    public GlassStyle copy()
    {
        GlassStyle s = new GlassStyle();
        s.tint = tint; s.alpha = alpha; s.refraction = refraction; s.edge = edge; s.shadow = shadow;
        s.rim = rim; s.frost = frost; s.glow = glow; s.hover = hover; s.mouseX = mouseX; s.mouseY = mouseY;
        return s;
    }

    public GlassStyle tint(int argb) { this.tint = argb; return this; }
    public GlassStyle alpha(float a) { this.alpha = a; return this; }
    public GlassStyle refraction(float r) { this.refraction = r; return this; }
    public GlassStyle edge(float e) { this.edge = e; return this; }
    public GlassStyle shadow(float s) { this.shadow = s; return this; }
    public GlassStyle rim(float r) { this.rim = r; return this; }
    public GlassStyle frost(float f) { this.frost = f; return this; }
    public GlassStyle glow(int argb) { this.glow = argb; return this; }
    public GlassStyle hover(float h, float mx, float my) { this.hover = h; this.mouseX = mx; this.mouseY = my; return this; }
    public GlassStyle noHover() { this.hover = 0.0F; this.mouseX = -10000.0F; this.mouseY = -10000.0F; return this; }

    /** Large surface (cards, windows). */
    public static GlassStyle panel() { return new GlassStyle().tint(0x5A0B0A12).refraction(7.0F).edge(12.0F).shadow(16.0F); }

    /** Interactive control (buttons, chips). */
    public static GlassStyle control() { return new GlassStyle().tint(0x30FFFFFF).refraction(4.0F).edge(7.0F).shadow(6.0F).rim(0.9F); }

    /** Accent filled control, e.g. an enabled toggle. */
    public static GlassStyle accent(int rgb) { return new GlassStyle().tint(0x88000000 | (rgb & 0xFFFFFF)).refraction(4.0F).edge(7.0F).shadow(8.0F); }
}

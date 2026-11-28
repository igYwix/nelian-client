package client.Nelian.gui;


public final class UiTheme {

    private UiTheme() {
    }

    public static final int BACKDROP  = 0x66000000;
    public static final int PANEL     = 0xFF17181C;
    public static final int BORDER    = 0xFF26282F;
    public static final int ROW_HOVER = 0xFF1F2026;
    public static final int CONTROL   = 0xFF2A2B33;
    public static final int CONTROL_HOVER = 0xFF33343D;
    public static final int DIVIDER   = 0xFF24252B;
    public static final int TEXT       = 0xFFE4E5EA;
    public static final int TEXT_DIM   = 0xFF8C8E99;
    public static final int TEXT_FAINT = 0xFF5E6068;
    public static final int KNOB       = 0xFFF1F1F4;
    public static final int ACCENT = 0xFF8C7CF0;
    public static final int RADIUS = 6;

    public static int alpha(int argb, float mul) {
        int a = Math.round(((argb >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, mul)));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = Math.round(((a >>> 24) & 0xFF) * (1 - t) + ((b >>> 24) & 0xFF) * t);
        int ar = Math.round(((a >>> 16) & 0xFF) * (1 - t) + ((b >>> 16) & 0xFF) * t);
        int ag = Math.round(((a >>> 8) & 0xFF) * (1 - t) + ((b >>> 8) & 0xFF) * t);
        int ab = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return (aa << 24) | (ar << 16) | (ag << 8) | ab;
    }

    public static float smooth(float speed, float dt) {
        return 1.0F - (float) Math.exp(-speed * dt);
    }
}
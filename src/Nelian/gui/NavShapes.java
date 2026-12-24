package client.Nelian.gui;

/**
 * Icons of the mod menu's sidebar as signed distance functions (icon size 1, centre 0,0, negative inside).
 * One line weight, the same optical size and no fills, so the column reads as one set. Pure geometry and the
 * same file in both clients: 1.8.9 draws it through {@code Glyphs.icon}, 1.21 through {@code Icons}.
 */
public final class NavShapes {
    public static final int MODS = 0, OPTIMIZATIONS = 1, CAMERA = 2, NETWORK = 3, KEYS = 4, INTERFACE = 5, HUD = 6, CLOSE = 7;
    /** Texture names, by icon id. */
    public static final String[] NAMES = { "navmods", "navoptimizations", "navcamera", "navnetwork", "navkeys", "navinterface", "navhud", "navclose" };

    private static final float LINE = 0.09F;
    private static final float[] BOLT = { 0.07F, -0.40F, -0.27F, 0.07F, -0.02F, 0.07F, -0.07F, 0.40F, 0.27F, -0.07F, 0.02F, -0.07F };

    private NavShapes() { }

    public static float distance(int id, float x, float y) {
        switch (id) {
            case MODS: // four equal squares
                return frame(Math.abs(x), Math.abs(y), 0.22F, 0.22F, 0.155F, 0.155F, 0.05F);
            case OPTIMIZATIONS: { // bolt
                float d = Float.MAX_VALUE;
                for (int i = 0; i < BOLT.length; i += 2) {
                    int j = (i + 2) % BOLT.length;
                    d = Math.min(d, line(x, y, BOLT[i], BOLT[i + 1], BOLT[j], BOLT[j + 1]));
                }
                return d;
            }
            case CAMERA: // video camera: body and lens
                return Math.min(frame(x, y, -0.10F, 0, 0.30F, 0.25F, 0.08F),
                        Math.min(line(x, y, 0.20F, -0.04F, 0.38F, -0.17F),
                                Math.min(line(x, y, 0.38F, -0.17F, 0.38F, 0.17F), line(x, y, 0.38F, 0.17F, 0.20F, 0.04F))));
            case NETWORK: { // globe: outline, one meridian, equator
                float r = 0.36F, squash = 0.44F;
                float outline = Math.abs((float) Math.hypot(x, y) - r) - LINE / 2;
                // distance to the ellipse, from its implicit function and gradient
                float k = (float) Math.hypot(x / squash, y);
                float g = (float) Math.hypot(x / (squash * squash), y) / Math.max(k, 1.0E-4F);
                float meridian = Math.abs(k - r) / Math.max(g, 1.0E-4F) - LINE / 2;
                return Math.min(outline, Math.min(meridian, line(x, y, -r, 0, r, 0)));
            }
            case KEYS: // keyboard: case, three keys, space bar
                return Math.min(frame(x, y, 0, 0, 0.42F, 0.29F, 0.08F),
                        Math.min(line(x, y, -0.13F, 0.11F, 0.13F, 0.11F),
                                Math.min(dot(x, y, 0, -0.09F), dot(Math.abs(x), y, 0.19F, -0.09F))));
            case INTERFACE: // two sliders
                return Math.min(slider(x, y, -0.19F, 0.14F), slider(x, y, 0.19F, -0.14F));
            case HUD: // screen split into panels
                return Math.min(frame(x, y, 0, 0, 0.38F, 0.34F, 0.08F),
                        Math.min(line(x, y, -0.09F, -0.28F, -0.09F, 0.28F), line(x, y, -0.09F, 0, 0.32F, 0)));
            default:
                return Math.min(line(x, y, -0.25F, -0.25F, 0.25F, 0.25F), line(x, y, -0.25F, 0.25F, 0.25F, -0.25F));
        }
    }

    /** Horizontal track at {@code cy} with a ring knob at {@code kx}; the track stops at the ring. */
    private static float slider(float x, float y, float cy, float kx) {
        float r = 0.115F;
        float ring = Math.abs((float) Math.hypot(x - kx, y - cy) - r) - LINE / 2;
        return Math.min(ring, Math.min(line(x, y, -0.36F, cy, kx - r, cy), line(x, y, kx + r, cy, 0.36F, cy)));
    }

    private static float dot(float x, float y, float cx, float cy) {
        return (float) Math.hypot(x - cx, y - cy) - LINE * 0.62F;
    }

    /** Rounded rectangle outline; {@code hw}/{@code hh} are half sizes to the outer edge. */
    private static float frame(float x, float y, float cx, float cy, float hw, float hh, float r) {
        float qx = Math.abs(x - cx) - (hw - LINE / 2) + r, qy = Math.abs(y - cy) - (hh - LINE / 2) + r;
        float d = (float) Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - r;
        return Math.abs(d) - LINE / 2;
    }

    /** Line with round ends. */
    private static float line(float x, float y, float ax, float ay, float bx, float by) {
        float px = x - ax, py = y - ay, dx = bx - ax, dy = by - ay;
        float h = Math.max(0, Math.min(1, (px * dx + py * dy) / (dx * dx + dy * dy)));
        return (float) Math.hypot(px - dx * h, py - dy * h) - LINE / 2;
    }
}

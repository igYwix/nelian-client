package client.Nelian.Render;

/**
 * Cloth cape of the "Cape Physics" mod (id 12), ported 1:1 from the 1.8.9 client: a 6-column
 * verlet grid in world space, pinned at the shoulders, colliding with the body. Coordinates out of
 * {@link #getLocal} are in the player model's space (after the renderer's 0.9375 scale, y down).
 */
public class Capesimulation {
    public static final int cols = 6;
    public static final float width = 10.0F / 16.0F;
    public static final float height = 1.0F;
    public static final float backlimit = -0.075F; // inner face (thickness 0.055) stays clear of the 0.25px jacket layer

    private static final double gravity = 0.030D;
    private static final double damping = 0.94D;
    private static final double drag = 0.35D;
    private static final double flutter = 0.006D;
    private static final double bendv = 0.08D;
    private static final double bendh = 0.08D;
    private static final double dampcontact = 0.6D;
    private static final double shear = 0.30D;
    private static final double maxstretch = 1.03D;
    private static final double MAX_SPEED_SQ = 0.25D;
    private static final int iteration = 14;
    private static final double maxfallwind = 0.03D; // downward body motion per tick the cloth feels as wind
    private static final double floatout = 0.03D;    // push away from the back per tick at full fall speed
    private static final double floatup = 0.06D;     // lift per tick at full fall speed (gravity is 0.03)

    private static final double scaleinv = 1.0D / 0.9375D;
    private static final double originy = 1.501D; // LivingEntityRenderer's model translate (1.8.9: 1.5078125)
    private static final double originz = 0.125D;

    public final int rows;
    private final int count;
    private final double restH, restV, restD;
    private final double[] x, y, z, px, py, pz;
    /** Positions at the start of this tick, where the drawn frames start from (px.. is only the solver's velocity). */
    private final double[] ox, oy, oz;
    private final double[] tmp = new double[3];
    private final double[] nor = new double[3];

    private boolean initialized;
    private int lastTick;
    private double entX, entY, entZ;
    private double cosT = 1.0D, sinT = 0.0D;
    private long time;

    public Capesimulation(int segmentCount) {
        this.rows = Math.max(8, Math.min(segmentCount, 16));
        this.count = rows * cols;
        this.restH = width / (double) (cols - 1);
        this.restV = height / (double) (rows - 1);
        this.restD = Math.sqrt(restH * restH + restV * restV);
        x = new double[count]; y = new double[count]; z = new double[count];
        px = new double[count]; py = new double[count]; pz = new double[count];
        ox = new double[count]; oy = new double[count]; oz = new double[count];
    }

    private double colX(int c) { return -width / 2.0D + c * restH; }

    private void toWorld(double qx, double qy, double qz, double[] out) {
        double p1x = qx;
        double p1y = originy - qy;
        double p1z = originz - qz;
        out[0] = entX + p1x * cosT + p1z * sinT;
        out[1] = entY + p1y;
        out[2] = entZ - p1x * sinT + p1z * cosT;
    }

    private void reset() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int i = r * cols + c;
                toWorld(colX(c), r * restV, backlimit, tmp);
                x[i] = px[i] = ox[i] = tmp[0];
                y[i] = py[i] = oy[i] = tmp[1];
                z[i] = pz[i] = oz[i] = tmp[2];
            }
        }
    }

    /** One step per game tick: position and body yaw (yBodyRot) of the entity this tick. */
    public void update(int t, double posX, double posY, double posZ, float bodyYaw) {
        if (initialized && t == lastTick) return;
        int gap = t - lastTick;
        lastTick = t;

        double ex = posX * scaleinv;
        double ey = posY * scaleinv;
        double ez = posZ * scaleinv;
        double th = Math.toRadians(180.0D - bodyYaw);
        cosT = Math.cos(th);
        sinT = Math.sin(th);

        double mx = ex - entX, my = ey - entY, mz = ez - entZ;
        boolean teleported = (mx * mx + my * my + mz * mz) > 16.0D;
        entX = ex; entY = ey; entZ = ez;

        if (!initialized || gap < 0 || gap > 10 || teleported) {
            reset();
            initialized = true;
            return;
        }

        double speed = Math.sqrt(mx * mx + mz * mz);
        time++;
        System.arraycopy(x, 0, ox, 0, count);
        System.arraycopy(y, 0, oy, 0, count);
        System.arraycopy(z, 0, oz, 0, count);

        for (int c = 0; c < cols; c++) {
            px[c] = x[c]; py[c] = y[c]; pz[c] = z[c];
            toWorld(colX(c), 0.0D, backlimit, tmp);
            x[c] = tmp[0]; y[c] = tmp[1]; z[c] = tmp[2];
        }

        ride(mx, my, mz);
        integrate(Math.max(speed, Math.min(0.25D, -my)));
        for (int it = 0; it < iteration; it++) {
            solveConstraints();
            collide();
        }
        limitStretch();
        collide();

        for (int i = 0; i < count; i++) {
            if (Double.isNaN(x[i]) || Double.isNaN(y[i]) || Double.isNaN(z[i])) {
                reset();
                return;
            }
        }
    }

    /**
     * Going down (flying + sneak is 0.375 blocks per tick, falling): the raw wind turned the cape inside out above
     * the shoulders, where it flipped up and down every few ticks. The cloth rides along with the body instead and
     * a steady force lifts it, so it floats up behind the player. Flying backwards at the same time would press it
     * over the head: that part of the wind is taken away too.
     */
    private void ride(double mx, double my, double mz) {
        double carry = my + maxfallwind;
        if (carry >= 0.0D) return;
        double t = Math.min(1.0D, -carry / 0.35D);
        double back = Math.max(0.0D, mx * sinT + mz * cosT) * t;
        double out = floatout * t, up = floatup * t;
        for (int i = cols; i < count; i++) {
            x[i] += (back + out) * sinT; px[i] += back * sinT;
            y[i] += carry + up; py[i] += carry;
            z[i] += (back + out) * cosT; pz[i] += back * cosT;
        }
    }

    private boolean normal(int r, int c) {
        int r0 = Math.max(r - 1, 0), r1 = Math.min(r + 1, rows - 1);
        int c0 = Math.max(c - 1, 0), c1 = Math.min(c + 1, cols - 1);
        int a = r * cols + c0, b = r * cols + c1;
        int u = r0 * cols + c, d = r1 * cols + c;
        double hx = x[b] - x[a], hy = y[b] - y[a], hz = z[b] - z[a];
        double vx = x[d] - x[u], vy = y[d] - y[u], vz = z[d] - z[u];
        double nx = hy * vz - hz * vy;
        double ny = hz * vx - hx * vz;
        double nz = hx * vy - hy * vx;
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1.0E-6D) return false;
        nor[0] = nx / len; nor[1] = ny / len; nor[2] = nz / len;
        return true;
    }

    private void integrate(double speed) {
        double amp = flutter * Math.min(1.0D, speed * 4.0D);
        for (int r = 1; r < rows; r++) {
            double w = r / (double) (rows - 1);
            for (int c = 0; c < cols; c++) {
                int i = r * cols + c;
                double vx = (x[i] - px[i]) * damping;
                double vy = (y[i] - py[i]) * damping;
                double vz = (z[i] - pz[i]) * damping;

                double sp = vx * vx + vy * vy + vz * vz;
                if (sp > MAX_SPEED_SQ) {
                    double s = 0.5D / Math.sqrt(sp);
                    vx *= s; vy *= s; vz *= s;
                }

                if (normal(r, c)) {
                    double vn = vx * nor[0] + vy * nor[1] + vz * nor[2];
                    vx -= nor[0] * vn * drag;
                    vy -= nor[1] * vn * drag;
                    vz -= nor[2] * vn * drag;
                    double f = Math.sin(time * 0.55D + c * 1.3D + r * 0.4D) * amp * w;
                    vx += nor[0] * f;
                    vy += nor[1] * f;
                    vz += nor[2] * f;
                }

                px[i] = x[i]; py[i] = y[i]; pz[i] = z[i];
                x[i] += vx;
                y[i] += vy - gravity;
                z[i] += vz;
            }
        }
    }

    private void satisfy(int a, int b, double rest, double k) {
        double dx = x[b] - x[a], dy = y[b] - y[a], dz = z[b] - z[a];
        double d2 = dx * dx + dy * dy + dz * dz;
        if (d2 < 1.0E-12D) return;
        double d = Math.sqrt(d2);
        double diff = (d - rest) / d * k;
        double wa = a < cols ? 0.0D : 1.0D;
        double wb = b < cols ? 0.0D : 1.0D;
        double ws = wa + wb;
        if (ws == 0.0D) return;
        double fa = wa / ws * diff, fb = wb / ws * diff;
        x[a] += dx * fa; y[a] += dy * fa; z[a] += dz * fa;
        x[b] -= dx * fb; y[b] -= dy * fb; z[b] -= dz * fb;
    }

    private void solveConstraints() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int i = r * cols + c;
                if (c + 1 < cols) satisfy(i, i + 1, restH, 1.0D);
                if (r + 1 < rows) {
                    satisfy(i, i + cols, restV, 1.0D);
                    if (c + 1 < cols) satisfy(i, i + cols + 1, restD, shear);
                    if (c > 0) satisfy(i, i + cols - 1, restD, shear);
                }
                if (c + 2 < cols) satisfy(i, i + 2, restH * 2.0D, bendh);
                if (r + 2 < rows) satisfy(i, i + 2 * cols, restV * 2.0D, bendv);
            }
        }
    }

    private void limitStretch() {
        double max = restV * maxstretch;
        for (int r = 1; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int i = r * cols + c;
                int up = i - cols;
                double dx = x[i] - x[up], dy = y[i] - y[up], dz = z[i] - z[up];
                double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (d > max) {
                    double s = max / d;
                    x[i] = x[up] + dx * s;
                    y[i] = y[up] + dy * s;
                    z[i] = z[up] + dz * s;
                }
            }
        }
    }

    private void collide() {
        for (int i = cols; i < count; i++) {
            double dx = x[i] - entX, dy = y[i] - entY, dz = z[i] - entZ;
            double p1x = dx * cosT - dz * sinT;
            double p1z = dx * sinT + dz * cosT;
            double qx = p1x;
            double qy = originy - dy;
            double qz = originz - p1z;
            if (qz >= 0.35D) continue;

            double ax = Math.abs(qx);
            double limit = Double.NaN;
            if (qy > -0.6D && qy < 0.0D && ax < 0.30D) {
                limit = -0.175D;
            } else if (qy >= 0.0D && qy < 1.6D && ax < (qy < 0.75D ? 0.52D : 0.33D)) {
                limit = backlimit;
            }
            if (limit != limit || qz <= limit) continue;

            double dP = (originz - limit) - p1z;
            double sx = dP * sinT, sz = dP * cosT;
            x[i] += sx; z[i] += sz;
            px[i] += sx; pz[i] += sz;

            double vzLocal = (x[i] - px[i]) * sinT + (z[i] - pz[i]) * cosT;
            if (vzLocal < 0.0D) {
                px[i] += vzLocal * sinT;
                pz[i] += vzLocal * cosT;
            }
            px[i] = x[i] - (x[i] - px[i]) * dampcontact;
            py[i] = y[i] - (y[i] - py[i]) * dampcontact;
            pz[i] = z[i] - (z[i] - pz[i]) * dampcontact;
        }
    }

    public float getBottomLateral() {
        if (!initialized) return 0.0F;
        double sum = 0.0D;
        int base = (rows - 1) * cols;
        for (int c = 0; c < cols; c++) {
            double dx = x[base + c] - entX;
            double dz = z[base + c] - entZ;
            sum += dx * cosT - dz * sinT;
        }
        return (float) (sum / cols);
    }

    public void getLocal(float pt, double ex, double ey, double ez, float yawDeg, float[] out) {
        double sx = ex * scaleinv, sy = ey * scaleinv, sz = ez * scaleinv;
        double th = Math.toRadians(180.0D - yawDeg);
        double ct = Math.cos(th), st = Math.sin(th);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int i = r * cols + c;
                int o = i * 3;
                if (r == 0) {
                    out[o] = (float) colX(c);
                    out[o + 1] = 0.0F;
                    out[o + 2] = backlimit;
                    continue;
                }
                double wx = ox[i] + (x[i] - ox[i]) * pt;
                double wy = oy[i] + (y[i] - oy[i]) * pt;
                double wz = oz[i] + (z[i] - oz[i]) * pt;
                double dx = wx - sx, dy = wy - sy, dz = wz - sz;
                double p1x = dx * ct - dz * st;
                double p1z = dx * st + dz * ct;
                out[o] = (float) p1x;
                out[o + 1] = (float) (originy - dy);
                out[o + 2] = (float) (originz - p1z);
            }
        }
    }
}
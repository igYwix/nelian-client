package client.Nelian.Render;

import client.Nelian.Nelianoptions;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * "Cape Physics" (mod id 12, {@code Nelianoptions.CapeFizik}) for 1.21, same simulation and mesh as
 * the 1.8.9 {@code LayerCape}. {@link #extract} steps the cloth once per tick while the player's render
 * state is built and stores the interpolated grid on the state; {@link #submit} draws it from
 * {@code CapeLayer} instead of the vanilla cape model. Players the cloth does not suit (swimming,
 * gliding, sleeping, scaled) keep the vanilla cape.
 */
public final class CapePhysics {
    private static final float THICK = 0.055F;
    private static final double MAX_DISTANCE_SQ = 25.0D * 25.0D;
    private static final double HIGH_DETAIL_SQ = 14.0D * 14.0D;
    private static final double MID_DETAIL_SQ = 22.0D * 22.0D;
    private static final long FORGET_MS = 10_000L;

    private static final class Entry {
        final Capesimulation sim = new Capesimulation(17);
        long usedAt;
    }

    private static final Map<UUID, Entry> SIMS = new HashMap<>();
    private static long lastSweep;

    private CapePhysics() { }

    /** Called from {@code AvatarRenderer.extractRenderState} after the vanilla cape state. */
    public static void extract(Avatar entity, AvatarRenderState state, float partialTick) {
        state.nelianCape = null;
        // NELIAN_DEV_CAPE=1 (--betaenv only): the local player wears its skin as a cape, to test without one
        if (state.skin.cape() == null && entity == net.minecraft.client.Minecraft.getInstance().player
                && System.getenv("NELIAN_DEV_CAPE") != null && client.Nelian.Nelianinfo.devLaunchAllowed()) {
            net.minecraft.world.entity.player.PlayerSkin s = state.skin;
            state.skin = new net.minecraft.world.entity.player.PlayerSkin(s.body(), s.body(), s.elytra(), s.model(), s.secure());
        }
        if (!Nelianoptions.CapeFizik || !state.showCape || state.isInvisible) return;
        if (state.distanceToCameraSq > MAX_DISTANCE_SQ) return;
        if (state.isFallFlying || state.swimAmount > 0.0F || state.scale != 1.0F) return;
        if (state.pose != Pose.STANDING && state.pose != Pose.CROUCHING) return;
        UUID id = entity.getUUID();
        if (id == null) return;

        long now = System.currentTimeMillis();
        Entry e;
        synchronized (SIMS) {
            e = SIMS.get(id);
            if (e == null) SIMS.put(id, e = new Entry());
            e.usedAt = now;
            if (now - lastSweep > FORGET_MS) {
                lastSweep = now;
                for (Iterator<Entry> it = SIMS.values().iterator(); it.hasNext(); ) {
                    if (now - it.next().usedAt > FORGET_MS) it.remove();
                }
            }
        }

        Capesimulation sim = e.sim;
        sim.update(entity.tickCount, entity.getX(), entity.getY(), entity.getZ(), entity.yBodyRot);
        float[] grid = new float[sim.rows * Capesimulation.cols * 3];
        sim.getLocal(partialTick,
                Mth.lerp(partialTick, entity.xo, entity.getX()),
                Mth.lerp(partialTick, entity.yo, entity.getY()),
                Mth.lerp(partialTick, entity.zo, entity.getZ()),
                Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot), grid);
        state.nelianCape = grid;
        state.nelianCapeRows = sim.rows;
    }

    /** Draws the cloth cape; false = no simulated cape on this state, draw the vanilla one. */
    public static boolean submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, boolean chestArmor) {
        final float[] src = state.nelianCape;
        if (src == null || state.skin.cape() == null) return false;
        final int srcRows = state.nelianCapeRows;
        final int srcCols = Capesimulation.cols;
        final int oc = state.distanceToCameraSq < MID_DETAIL_SQ ? 10 : 5;
        final int orows = state.distanceToCameraSq < HIGH_DETAIL_SQ ? (srcRows - 1) * 2 + 1 : srcRows;
        final int stride = oc + 1;
        final float[] g = new float[orows * stride * 3];
        resample(src, srcRows, srcCols, g, orows, stride);
        final float[] nb = new float[g.length];
        computeNormals(g, nb, orows, stride);

        pose.pushPose();
        if (chestArmor) pose.translate(0.0F, -0.053125F, 0.06875F);
        // Same transform as the crouching body (HumanoidModel: body.y += 3.2, body.xRot = 0.5), like the
        // vanilla cape, which is a child of the body; otherwise the tilted body pokes through the cloth.
        if (state.isCrouching) {
            pose.translate(0.0F, 3.2F / 16.0F, 0.0F);
            pose.mulPose(Axis.XP.rotation(0.5F));
        }
        pose.translate(0.0F, 0.0F, 0.125F);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(state.skin.cape().texturePath()),
                (p, vc) -> mesh(p, vc, light, g, nb, orows, oc));
        pose.popPose();
        return true;
    }

    /**
     * Quads are wound counter-clockwise seen from the side their normal points to. The no-cull entity
     * shader lights back faces with the flipped normal, so the other order lit the cape from below and
     * it went dark as soon as it lifted (1.8.9's fixed-function lighting ignores the winding).
     */
    private static void mesh(PoseStack.Pose p, VertexConsumer vc, int light, float[] g, float[] nb, int orows, int oc) {
        final int stride = oc + 1;
        final float uPixel = 1.0F / 64.0F;
        final float vPixel = 1.0F / 32.0F;
        final float segV = 16.0F / (orows - 1);
        final float uStep = 10.0F / oc;
        final float T = THICK;
        final float[] nrm = new float[3];

        // inside face (towards the back of the player)
        for (int r = 0; r < orows - 1; r++) {
            float v0 = (1.0F + r * segV) * vPixel;
            float v1 = (1.0F + (r + 1) * segV) * vPixel;
            for (int c = 0; c < oc; c++) {
                int a = (r * stride + c) * 3, b = a + 3;
                int d = ((r + 1) * stride + c) * 3, e = d + 3;
                float u0 = (1.0F + c * uStep) * uPixel;
                float u1 = (1.0F + (c + 1) * uStep) * uPixel;
                vtx(vc, p, light, g[d], g[d + 1], g[d + 2], u0, v1, -nb[d], -nb[d + 1], -nb[d + 2]);
                vtx(vc, p, light, g[e], g[e + 1], g[e + 2], u1, v1, -nb[e], -nb[e + 1], -nb[e + 2]);
                vtx(vc, p, light, g[b], g[b + 1], g[b + 2], u1, v0, -nb[b], -nb[b + 1], -nb[b + 2]);
                vtx(vc, p, light, g[a], g[a + 1], g[a + 2], u0, v0, -nb[a], -nb[a + 1], -nb[a + 2]);
            }
        }
        // outside face, offset by the cape thickness
        for (int r = 0; r < orows - 1; r++) {
            float v0 = (1.0F + r * segV) * vPixel;
            float v1 = (1.0F + (r + 1) * segV) * vPixel;
            for (int c = 0; c < oc; c++) {
                int a = (r * stride + c) * 3, b = a + 3;
                int d = ((r + 1) * stride + c) * 3, e = d + 3;
                float u0 = (1.0F + c * uStep) * uPixel;
                float u1 = (1.0F + (c + 1) * uStep) * uPixel;
                vtx(vc, p, light, g[e] + nb[e] * T, g[e + 1] + nb[e + 1] * T, g[e + 2] + nb[e + 2] * T, u1, v1, nb[e], nb[e + 1], nb[e + 2]);
                vtx(vc, p, light, g[d] + nb[d] * T, g[d + 1] + nb[d + 1] * T, g[d + 2] + nb[d + 2] * T, u0, v1, nb[d], nb[d + 1], nb[d + 2]);
                vtx(vc, p, light, g[a] + nb[a] * T, g[a + 1] + nb[a + 1] * T, g[a + 2] + nb[a + 2] * T, u0, v0, nb[a], nb[a + 1], nb[a + 2]);
                vtx(vc, p, light, g[b] + nb[b] * T, g[b + 1] + nb[b + 1] * T, g[b + 2] + nb[b + 2] * T, u1, v0, nb[b], nb[b + 1], nb[b + 2]);
            }
        }
        // left and right edges
        for (int side = 0; side < 2; side++) {
            int col = side == 0 ? 0 : oc;
            float ua = (side == 0 ? 1.0F : 11.0F) * uPixel;
            float ub = (side == 0 ? 2.0F : 12.0F) * uPixel;
            for (int r = 0; r < orows - 1; r++) {
                float v0 = (1.0F + r * segV) * vPixel;
                float v1 = (1.0F + (r + 1) * segV) * vPixel;
                int t = (r * stride + col) * 3;
                int bt = ((r + 1) * stride + col) * 3;
                if (side == 0) edgeNormal(g, t, t + 3, -1.0F, nrm);
                else edgeNormal(g, t - 3, t, 1.0F, nrm);
                float nx = nrm[0], ny = nrm[1], nz = nrm[2];
                float tfx = g[t] + nb[t] * T, tfy = g[t + 1] + nb[t + 1] * T, tfz = g[t + 2] + nb[t + 2] * T;
                float bfx = g[bt] + nb[bt] * T, bfy = g[bt + 1] + nb[bt + 1] * T, bfz = g[bt + 2] + nb[bt + 2] * T;
                if (side == 0) {
                    vtx(vc, p, light, bfx, bfy, bfz, ua, v1, nx, ny, nz);
                    vtx(vc, p, light, g[bt], g[bt + 1], g[bt + 2], ub, v1, nx, ny, nz);
                    vtx(vc, p, light, g[t], g[t + 1], g[t + 2], ub, v0, nx, ny, nz);
                    vtx(vc, p, light, tfx, tfy, tfz, ua, v0, nx, ny, nz);
                } else {
                    vtx(vc, p, light, g[bt], g[bt + 1], g[bt + 2], ua, v1, nx, ny, nz);
                    vtx(vc, p, light, bfx, bfy, bfz, ub, v1, nx, ny, nz);
                    vtx(vc, p, light, tfx, tfy, tfz, ub, v0, nx, ny, nz);
                    vtx(vc, p, light, g[t], g[t + 1], g[t + 2], ua, v0, nx, ny, nz);
                }
            }
        }
        // bottom edge
        int last = orows - 1;
        float v0 = (1.0F + (last - 1) * segV) * vPixel;
        float v1 = (1.0F + last * segV) * vPixel;
        for (int c = 0; c < oc; c++) {
            int a = (last * stride + c) * 3, b = a + 3;
            float u0 = (1.0F + c * uStep) * uPixel;
            float u1 = (1.0F + (c + 1) * uStep) * uPixel;
            edgeNormal(g, ((last - 1) * stride + c) * 3, a, 1.0F, nrm);
            float nx = nrm[0], ny = nrm[1], nz = nrm[2];
            vtx(vc, p, light, g[a] + nb[a] * T, g[a + 1] + nb[a + 1] * T, g[a + 2] + nb[a + 2] * T, u0, v1, nx, ny, nz);
            vtx(vc, p, light, g[b] + nb[b] * T, g[b + 1] + nb[b + 1] * T, g[b + 2] + nb[b + 2] * T, u1, v1, nx, ny, nz);
            vtx(vc, p, light, g[b], g[b + 1], g[b + 2], u1, v0, nx, ny, nz);
            vtx(vc, p, light, g[a], g[a + 1], g[a + 2], u0, v0, nx, ny, nz);
        }
    }

    private static void vtx(VertexConsumer vc, PoseStack.Pose p, int light, float x, float y, float z, float u, float v, float nx, float ny, float nz) {
        vc.addVertex(p, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }

    private static float cr(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t, t3 = t2 * t;
        return 0.5F * ((2.0F * p1) + (-p0 + p2) * t + (2.0F * p0 - 5.0F * p1 + 4.0F * p2 - p3) * t2 + (-p0 + 3.0F * p1 - 3.0F * p2 + p3) * t3);
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    /** Catmull-Rom resample of the simulation grid to the drawn grid. */
    private static void resample(float[] src, int sr, int sc, float[] dst, int dr, int dc) {
        float[] rv = new float[4];
        for (int r = 0; r < dr; r++) {
            float fr = r * (sr - 1) / (float) (dr - 1);
            int r1 = Math.min((int) fr, sr - 2);
            float tr = fr - r1;
            for (int c = 0; c < dc; c++) {
                float fc = c * (sc - 1) / (float) (dc - 1);
                int c1 = Math.min((int) fc, sc - 2);
                float tc = fc - c1;
                int ca = clamp(c1 - 1, 0, sc - 1), cb = c1, cc = c1 + 1, cd = clamp(c1 + 2, 0, sc - 1);
                for (int k = 0; k < 3; k++) {
                    for (int j = 0; j < 4; j++) {
                        int rr = clamp(r1 - 1 + j, 0, sr - 1);
                        int base = rr * sc;
                        rv[j] = cr(src[(base + ca) * 3 + k], src[(base + cb) * 3 + k], src[(base + cc) * 3 + k], src[(base + cd) * 3 + k], tc);
                    }
                    dst[(r * dc + c) * 3 + k] = cr(rv[0], rv[1], rv[2], rv[3], tr);
                }
            }
        }
    }

    private static void computeNormals(float[] g, float[] n, int rows, int stride) {
        for (int r = 0; r < rows; r++) {
            int ru = Math.max(r - 1, 0), rd = Math.min(r + 1, rows - 1);
            for (int c = 0; c < stride; c++) {
                int cl = Math.max(c - 1, 0), cr2 = Math.min(c + 1, stride - 1);
                int l = (r * stride + cl) * 3, rr = (r * stride + cr2) * 3;
                int u = (ru * stride + c) * 3, d = (rd * stride + c) * 3;
                float ux = g[rr] - g[l], uy = g[rr + 1] - g[l + 1], uz = g[rr + 2] - g[l + 2];
                float wx = g[d] - g[u], wy = g[d + 1] - g[u + 1], wz = g[d + 2] - g[u + 2];
                float nx = uy * wz - uz * wy;
                float ny = uz * wx - ux * wz;
                float nz = ux * wy - uy * wx;
                float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                int o = (r * stride + c) * 3;
                if (len < 1.0E-6F) { n[o] = 0; n[o + 1] = 0; n[o + 2] = 1; }
                else { n[o] = nx / len; n[o + 1] = ny / len; n[o + 2] = nz / len; }
            }
        }
    }

    private static void edgeNormal(float[] g, int i0, int i1, float sign, float[] out) {
        float dx = g[i1] - g[i0], dy = g[i1 + 1] - g[i0 + 1], dz = g[i1 + 2] - g[i0 + 2];
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-6F) { out[0] = sign; out[1] = 0; out[2] = 0; return; }
        out[0] = sign * dx / len; out[1] = sign * dy / len; out[2] = sign * dz / len;
    }
}

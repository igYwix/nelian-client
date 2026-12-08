package client.Nelian.mods;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 3D Skin Layers (mod id 53), Nelian's own implementation; same mesh as the 1.8.9 client.
 *
 * The outer skin layer of each body part becomes a one-pixel-thick shell of voxels around the
 * base box. Per skin and part the mesh is built once: only faces that can be seen are kept and
 * neighbouring faces of the same source face are merged into rectangles (their texture
 * coordinates stay continuous). {@code ModelPart.nelianMesh} makes the wear part write these
 * quads instead of its cube, into the same vertex consumer (so shaders, hurt tint, translucency
 * and the deferred feature renderer all keep working). The mesh is chosen in
 * {@code PlayerModel.setupAnim}, which runs when the model is actually drawn.
 */
public final class SkinLayers3D {

    public static final Setting.Bool HEAD = new Setting.Bool("Hat", true);
    public static final Setting.Bool BODY = new Setting.Bool("Jacket", true);
    public static final Setting.Bool ARMS = new Setting.Bool("Sleeves", true);
    public static final Setting.Bool LEGS = new Setting.Bool("Pants", true);
    public static final Setting.Bool FIRST_PERSON = new Setting.Bool("First Person Sleeves", true);
    public static final Setting.Slider THICKNESS = new Setting.Slider("Thickness", 1.0f, 0.5f, 2.0f, 0.05f);
    public static final Setting.Slider DISTANCE = new Setting.Slider("3D Distance (blocks)", 12f, 4f, 64f, 1f);

    static {
        THICKNESS.onChange(SkinLayers3D::invalidate);
    }

    private static final int HAT = 0, JACKET = 1, R_ARM = 2, L_ARM = 3, R_ARM_SLIM = 4, L_ARM_SLIM = 5, R_LEG = 6, L_LEG = 7;
    private static final int PARTS = 8;

    /** texU, texV, box x, y, z, w, h, d, how far the shell sticks out (model pixels). */
    private static final float[][] PART = {
        {32,  0, -4, -8, -4, 8,  8, 8, 0.60f}, // hat
        {16, 32, -4,  0, -2, 8, 12, 4, 0.30f}, // jacket
        {40, 32, -3, -2, -2, 4, 12, 4, 0.36f}, // right sleeve
        {48, 48, -1, -2, -2, 4, 12, 4, 0.36f}, // left sleeve
        {40, 32, -2, -2, -2, 3, 12, 4, 0.36f}, // right sleeve, slim
        {48, 48, -1, -2, -2, 3, 12, 4, 0.36f}, // left sleeve, slim
        { 0, 32, -2,  0, -2, 4, 12, 4, 0.33f}, // right pants
        { 0, 48, -2,  0, -2, 4, 12, 4, 0.40f}, // left pants (differs from the right one so the touching shells do not z-fight)
    };

    /** Vertex layout of a mesh: x, y, z (blocks), u, v, nx, ny, nz; four vertices per quad. */
    private static final int STRIDE = 8;
    private static final float[] EMPTY = new float[0];

    private static final class Entry {
        AbstractTexture texture;
        int[] pixels;
        int width, height;
        final float[][] meshes = new float[PARTS][];
        int generation;
        long lastUse;
    }

    private static final Map<Identifier, Entry> CACHE = new HashMap<>();
    /** Skins whose pixels could not be read, with the time of the last try. */
    private static final Map<Identifier, Long> MISSING = new HashMap<>();
    private static int generation;
    private static long lastPurge;
    private static long buildWindowStart, buildSpent;

    private SkinLayers3D() { }

    /** Thickness changed: every mesh is rebuilt the next time it is drawn. */
    public static void invalidate() {
        generation++;
    }

    /** {@code PlayerModel.setupAnim}: chooses the meshes of the wear parts for this player (or vanilla). */
    public static void apply(PlayerModel model, AvatarRenderState state, boolean slim) {
        model.hat.nelianMesh = null;
        model.jacket.nelianMesh = null;
        model.rightSleeve.nelianMesh = null;
        model.leftSleeve.nelianMesh = null;
        model.rightPants.nelianMesh = null;
        model.leftPants.nelianMesh = null;
        if (!Nelianoptions.skinLayers3dEnabled || state == null || state.skin == null) return;
        double max = DISTANCE.getFloat();
        if (state.distanceToCameraSq > max * max) return;
        Entry e = entry(state.skin.body().texturePath());
        if (e == null) return;
        if (HEAD.isOn()) model.hat.nelianMesh = mesh(e, HAT);
        if (BODY.isOn()) model.jacket.nelianMesh = mesh(e, JACKET);
        if (ARMS.isOn()) {
            model.rightSleeve.nelianMesh = mesh(e, slim ? R_ARM_SLIM : R_ARM);
            model.leftSleeve.nelianMesh = mesh(e, slim ? L_ARM_SLIM : L_ARM);
        }
        if (LEGS.isOn()) {
            model.rightPants.nelianMesh = mesh(e, R_LEG);
            model.leftPants.nelianMesh = mesh(e, L_LEG);
        }
    }

    /** {@code AvatarRenderer.renderHand}: the first-person arm's sleeve. */
    public static void applyHand(PlayerModel model, Identifier skin, boolean slim) {
        model.rightSleeve.nelianMesh = null;
        model.leftSleeve.nelianMesh = null;
        if (!Nelianoptions.skinLayers3dEnabled || !FIRST_PERSON.isOn() || !ARMS.isOn() || skin == null) return;
        Entry e = entry(skin);
        if (e == null) return;
        model.rightSleeve.nelianMesh = mesh(e, slim ? R_ARM_SLIM : R_ARM);
        model.leftSleeve.nelianMesh = mesh(e, slim ? L_ARM_SLIM : L_ARM);
    }

    private static final Vector3f TMP_POS = new Vector3f();
    private static final Vector3f TMP_NORMAL = new Vector3f();

    /** {@code ModelPart.render}: writes a mesh in place of the part's cubes (render thread). */
    public static void emit(float[] m, PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int color) {
        Matrix4f mat = pose.pose();
        Vector3f p = TMP_POS, n = TMP_NORMAL;
        for (int q = 0; q < m.length; q += STRIDE * 4) {
            n.set(m[q + 5], m[q + 6], m[q + 7]);
            pose.transformNormal(n, n);
            for (int v = 0; v < 4; v++) {
                int o = q + v * STRIDE;
                mat.transformPosition(m[o], m[o + 1], m[o + 2], p);
                out.addVertex(p.x, p.y, p.z, color, m[o + 3], m[o + 4], overlay, light, n.x, n.y, n.z);
            }
        }
    }

    // ---------------------------------------------------------------- cache

    /** An empty mesh (no opaque pixel) stays null so vanilla's (invisible) cube is used. */
    private static float[] mesh(Entry e, int part) {
        if (e.meshes[part] == null) {
            // Joining a lobby brings dozens of new skins at once: build at most ~3 ms of meshes per
            // ~frame, the rest keep the vanilla layer for a few frames (same budget as 1.8.9).
            long now = System.nanoTime();
            if (now - buildWindowStart > 16_000_000L) {
                buildWindowStart = now;
                buildSpent = 0L;
            }
            if (buildSpent >= 3_000_000L) return null;
            e.meshes[part] = build(e, part);
            buildSpent += System.nanoTime() - now;
        }
        return e.meshes[part].length == 0 ? null : e.meshes[part];
    }

    private static Entry entry(Identifier skin) {
        long now = Util.getMillis();
        if (now - lastPurge > 5000L) purge(now);

        AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(skin);
        Entry e = CACHE.get(skin);
        if (e != null && e.texture != tex) { // reloaded (resource packs, F3+T, skin change)
            CACHE.remove(skin);
            e = null;
        }
        if (e == null) {
            Long failed = MISSING.get(skin);
            if (failed != null && now - failed < 2000L) return null;
            e = load(skin, tex);
            if (e == null) {
                MISSING.put(skin, now); // not downloaded yet: try again in a moment, not every frame
                return null;
            }
            MISSING.remove(skin);
            CACHE.put(skin, e);
        }
        if (e.generation != generation) {
            e.generation = generation;
            for (int i = 0; i < PARTS; i++) e.meshes[i] = null;
        }
        e.lastUse = now;
        return e;
    }

    private static void purge(long now) {
        lastPurge = now;
        Iterator<Entry> it = CACHE.values().iterator();
        while (it.hasNext()) {
            if (now - it.next().lastUse > 30000L) it.remove();
        }
        MISSING.values().removeIf(t -> now - t > 60000L);
    }

    private static Entry load(Identifier skin, AbstractTexture tex) {
        int[] px = null;
        int w = 0, h = 0;
        if (tex instanceof DynamicTexture dyn) {
            // downloaded skins keep their (legacy-converted) pixels in memory
            NativeImage img = dyn.getPixels();
            if (img != null) {
                w = img.getWidth();
                h = img.getHeight();
                px = img.getPixels();
            }
        } else {
            // bundled skins (Steve, Alex, ...): read the PNG from the resource packs once
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(skin);
            if (res.isPresent()) {
                try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
                    w = img.getWidth();
                    h = img.getHeight();
                    px = img.getPixels();
                } catch (Exception ignored) {
                    px = null;
                }
            }
        }
        if (px == null || w < 64 || w % 64 != 0 || (h != w && h * 2 != w)) return null;
        Entry e = new Entry();
        e.texture = tex;
        e.pixels = px;
        e.width = w;
        e.height = h;
        e.generation = generation;
        return e;
    }

    // ---------------------------------------------------------------- mesh

    private static float[] build(Entry e, int part) {
        float[] p = PART[part];
        int k = e.width / 64;
        int u0 = (int) p[0] * k, v0 = (int) p[1] * k;
        int W = (int) p[5] * k, H = (int) p[6] * k, D = (int) p[7] * k;
        if ((v0 + D + H) > e.height) return EMPTY; // legacy 64x32 skin: no jacket/sleeves/pants

        byte[] owner = new byte[W * H * D];
        boolean any = false;
        // source faces: 1 front(-z) 2 back(+z) 3 +x 4 -x 5 top(-y) 6 bottom(+y)
        for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) {
            if (opaque(e, u0 + D + i, v0 + D + j)) any |= own(owner, W, H, i, j, 0, 1);
            if (opaque(e, u0 + 2 * D + W + i, v0 + D + j)) any |= own(owner, W, H, W - 1 - i, j, D - 1, 2);
        }
        for (int j = 0; j < H; j++) for (int i = 0; i < D; i++) {
            if (opaque(e, u0 + D + W + i, v0 + D + j)) any |= own(owner, W, H, W - 1, j, i, 3);
            if (opaque(e, u0 + i, v0 + D + j)) any |= own(owner, W, H, 0, j, D - 1 - i, 4);
        }
        for (int j = 0; j < D; j++) for (int i = 0; i < W; i++) {
            if (opaque(e, u0 + D + i, v0 + j)) any |= own(owner, W, H, i, 0, D - 1 - j, 5);
            if (opaque(e, u0 + D + W + i, v0 + j)) any |= own(owner, W, H, i, H - 1, D - 1 - j, 6);
        }
        if (!any) return EMPTY;

        float thick = THICKNESS.getFloat() * p[8];
        int[] n = {W, H, D};
        float[][] pos = new float[3][];
        for (int a = 0; a < 3; a++) {
            float lo = p[2 + a], size = p[5 + a];
            float center = lo + size / 2f, s = (size + 2f * thick) / size;
            pos[a] = new float[n[a] + 1];
            for (int c = 0; c <= n[a]; c++) pos[a][c] = (center + (lo + (float) c / k - center) * s) / 16.0F;
        }

        FloatList out = new FloatList();
        float invW = 1f / e.width, invH = 1f / e.height;
        int[] cell = new int[3];
        for (int dir = 0; dir < 6; dir++) {
            int a = dir >> 1, sign = (dir & 1) == 0 ? -1 : 1;
            int b = (a + 1) % 3, c = (a + 2) % 3;
            int nb = n[b], nc = n[c];
            byte[] mask = new byte[nb * nc];
            for (int layer = 0; layer < n[a]; layer++) {
                boolean has = false;
                for (int ib = 0; ib < nb; ib++) for (int ic = 0; ic < nc; ic++) {
                    cell[a] = layer; cell[b] = ib; cell[c] = ic;
                    byte o = owner[(cell[2] * H + cell[1]) * W + cell[0]];
                    byte m = 0;
                    if (o != 0) {
                        cell[a] = layer + sign;
                        if (visible(owner, W, H, D, cell)) m = o;
                    }
                    mask[ib * nc + ic] = m;
                    has |= m != 0;
                }
                if (!has) continue;
                for (int ib = 0; ib < nb; ib++) for (int ic = 0; ic < nc; ) {
                    byte o = mask[ib * nc + ic];
                    if (o == 0) { ic++; continue; }
                    int ec = ic + 1;
                    while (ec < nc && mask[ib * nc + ec] == o) ec++;
                    int eb = ib + 1;
                    grow:
                    while (eb < nb) {
                        for (int t = ic; t < ec; t++) if (mask[eb * nc + t] != o) break grow;
                        eb++;
                    }
                    for (int rb = ib; rb < eb; rb++) for (int t = ic; t < ec; t++) mask[rb * nc + t] = 0;
                    quad(out, pos, u0, v0, W, D, o, a, sign, layer, b, ib, eb, c, ic, ec, invW, invH);
                    ic = ec;
                }
            }
        }
        return out.toArray();
    }

    private static boolean own(byte[] owner, int W, int H, int x, int y, int z, int face) {
        int i = (z * H + y) * W + x;
        if (owner[i] == 0) owner[i] = (byte) face;
        return true;
    }

    private static boolean opaque(Entry e, int x, int y) {
        if (x < 0 || y < 0 || x >= e.width || y >= e.height) return false;
        return (e.pixels[y * e.width + x] >>> 24) > 25;
    }

    private static boolean visible(byte[] owner, int W, int H, int D, int[] q) {
        int x = q[0], y = q[1], z = q[2];
        if (x < 0 || y < 0 || z < 0 || x >= W || y >= H || z >= D) return true;
        if (owner[(z * H + y) * W + x] != 0) return false;
        boolean interior = x > 0 && x < W - 1 && y > 0 && y < H - 1 && z > 0 && z < D - 1;
        return !interior;
    }

    private static void quad(FloatList out, float[][] pos, int u0, int v0, int W, int D, int face,
                             int a, int sign, int layer, int b, int b0, int b1, int c, int c0, int c1,
                             float invW, float invH) {
        int plane = sign > 0 ? layer + 1 : layer;
        float nx = a == 0 ? sign : 0, ny = a == 1 ? sign : 0, nz = a == 2 ? sign : 0;
        int[] cb = {b0, b1, b1, b0}, cc = {c0, c0, c1, c1};
        boolean flip = sign < 0;
        float[] g = new float[3], P = new float[3];
        for (int v = 0; v < 4; v++) {
            int i = flip ? 3 - v : v;
            g[a] = layer + 0.5f; // texture: middle of the cell along the face normal
            g[b] = cb[i];
            g[c] = cc[i];
            float tu, tv;
            switch (face) {
                case 1 -> { tu = u0 + D + g[0]; tv = v0 + D + g[1]; }
                case 2 -> { tu = u0 + 2 * D + W + (W - g[0]); tv = v0 + D + g[1]; }
                case 3 -> { tu = u0 + D + W + g[2]; tv = v0 + D + g[1]; }
                case 4 -> { tu = u0 + (D - g[2]); tv = v0 + D + g[1]; }
                case 5 -> { tu = u0 + D + g[0]; tv = v0 + (D - g[2]); }
                default -> { tu = u0 + D + W + g[0]; tv = v0 + (D - g[2]); }
            }
            P[a] = pos[a][plane];
            P[b] = pos[b][cb[i]];
            P[c] = pos[c][cc[i]];
            out.add(P[0], P[1], P[2], tu * invW, tv * invH, nx, ny, nz);
        }
    }

    /** Minimal growable float array for mesh building. */
    private static final class FloatList {
        private float[] data = new float[256];
        private int size;

        void add(float... v) {
            if (size + v.length > data.length) data = java.util.Arrays.copyOf(data, Math.max(data.length * 2, size + v.length));
            System.arraycopy(v, 0, data, size, v.length);
            size += v.length;
        }

        float[] toArray() {
            return java.util.Arrays.copyOf(data, size);
        }
    }
}

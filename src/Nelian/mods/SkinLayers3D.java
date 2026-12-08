package client.Nelian.mods;

import java.awt.image.BufferedImage;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.src.Config;
import net.minecraft.util.ResourceLocation;
import net.optifine.shaders.SVertexFormat;
import net.optifine.shaders.Shaders;

/**
 * 3D Skin Layers (mod id 53), Nelian's own implementation.
 *
 * The outer skin layer of each body part becomes a one-pixel-thick shell of voxels around the
 * base box. Per skin and part the mesh is built once: only faces that can be seen are kept,
 * neighbouring faces of the same source face are merged into rectangles (their texture
 * coordinates stay continuous), and everything goes into one display list. While a player is
 * drawn, {@link ModelRenderer#nelianList} points the wear part at that list, so vanilla
 * transforms, animation, hurt tint and invisibility keep working unchanged.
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

    // part ids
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

    private static final class Entry {
        ITextureObject texture;
        int[] pixels;
        int width, height;
        final int[] lists = new int[PARTS];
        final boolean[] built = new boolean[PARTS];
        int generation, shaderResets;
        long lastUse;
    }

    private static final Map<ResourceLocation, Entry> CACHE = new HashMap<ResourceLocation, Entry>();
    private static final Map<ITextureObject, Boolean> UNREADABLE = new java.util.WeakHashMap<ITextureObject, Boolean>();
    private static int generation;
    private static long lastPurge;

    private SkinLayers3D() {}

    /** Thickness changed: every list is rebuilt the next time it is drawn. */
    public static void invalidate() {
        generation++;
    }

    /**
     * Points the wear parts of {@code model} at this player's voxel lists, or back at vanilla.
     * Called every time {@link net.minecraft.client.renderer.entity.RenderPlayer} prepares the model.
     *
     * @param distSq squared distance to the camera, or a negative value for the first-person arm
     */
    public static void apply(ModelPlayer model, AbstractClientPlayer player, boolean slim, double distSq) {
        model.bipedHeadwear.nelianList = 0;
        model.bipedBodyWear.nelianList = 0;
        model.bipedRightArmwear.nelianList = 0;
        model.bipedLeftArmwear.nelianList = 0;
        model.bipedRightLegwear.nelianList = 0;
        model.bipedLeftLegwear.nelianList = 0;

        if (!Nelianoptions.skinLayers3dEnabled || player == null) return;

        boolean firstPerson = distSq < 0;
        if (firstPerson) {
            if (!FIRST_PERSON.isOn() || !ARMS.isOn()) return;
        } else {
            double max = DISTANCE.getFloat();
            if (distSq > max * max) return;
        }

        ResourceLocation skin = player.getLocationSkin();
        if (skin == null) return;
        Entry e = entry(skin);
        if (e == null) return;

        if (ARMS.isOn()) {
            model.bipedRightArmwear.nelianList = list(e, slim ? R_ARM_SLIM : R_ARM);
            model.bipedLeftArmwear.nelianList = list(e, slim ? L_ARM_SLIM : L_ARM);
        }
        if (firstPerson) return;
        if (HEAD.isOn()) model.bipedHeadwear.nelianList = list(e, HAT);
        if (BODY.isOn()) model.bipedBodyWear.nelianList = list(e, JACKET);
        if (LEGS.isOn()) {
            model.bipedRightLegwear.nelianList = list(e, R_LEG);
            model.bipedLeftLegwear.nelianList = list(e, L_LEG);
        }
    }

    // ---------------------------------------------------------------- cache

    private static Entry entry(ResourceLocation skin) {
        long now = Minecraft.getSystemTime();
        if (now - lastPurge > 5000L) purge(now);

        ITextureObject tex = Minecraft.getMinecraft().getTextureManager().getTexture(skin);
        if (tex == null) return null;

        Entry e = CACHE.get(skin);
        if (e != null && e.texture != tex) { // reloaded (resource packs, F3+T)
            free(e);
            CACHE.remove(skin);
            e = null;
        }
        if (e == null) {
            if (UNREADABLE.containsKey(tex)) return null;
            e = load(tex);
            if (e == null) return null; // not downloaded yet; try again next frame
            CACHE.put(skin, e);
        }
        if (e.generation != generation || e.shaderResets != Shaders.countResetDisplayLists) {
            e.generation = generation;
            e.shaderResets = Shaders.countResetDisplayLists; // shaders toggled: vertex format changed
            for (int i = 0; i < PARTS; i++) e.built[i] = false;
        }
        e.lastUse = now;
        return e;
    }

    /**
     * Mesh building budget: joining a lobby can bring dozens of new skins in one frame, and every
     * part is a voxel pass plus a display list compile. At most BUILD_BUDGET_NS of building per
     * BUILD_WINDOW_NS (about a frame); parts over the budget keep the flat vanilla layer for a few
     * frames and are built on the next ones.
     */
    private static final long BUILD_WINDOW_NS = 16_000_000L, BUILD_BUDGET_NS = 3_000_000L;
    private static long buildWindowStart, buildSpent;

    private static boolean mayBuild() {
        long now = System.nanoTime();
        if (now - buildWindowStart > BUILD_WINDOW_NS) {
            buildWindowStart = now;
            buildSpent = 0L;
        }
        return buildSpent < BUILD_BUDGET_NS;
    }

    private static int list(Entry e, int part) {
        if (!e.built[part]) {
            if (!mayBuild()) return 0;
            long t0 = System.nanoTime();
            e.built[part] = true;
            if (e.lists[part] == 0) e.lists[part] = GLAllocation.generateDisplayLists(1);
            if (!build(e, part)) {
                GLAllocation.deleteDisplayLists(e.lists[part]);
                e.lists[part] = 0;
            }
            buildSpent += System.nanoTime() - t0;
        }
        return e.lists[part];
    }

    private static void purge(long now) {
        lastPurge = now;
        Iterator<Entry> it = CACHE.values().iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            if (now - e.lastUse > 30000L) {
                free(e);
                it.remove();
            }
        }
    }

    private static void free(Entry e) {
        for (int i = 0; i < PARTS; i++) {
            if (e.lists[i] != 0) {
                GLAllocation.deleteDisplayLists(e.lists[i]);
                e.lists[i] = 0;
            }
        }
    }

    private static Entry load(ITextureObject tex) {
        int w, h;
        int[] px;
        if (tex instanceof ThreadDownloadImageData) {
            BufferedImage img = ((ThreadDownloadImageData) tex).nelianImage();
            if (img == null) return null;
            w = img.getWidth();
            h = img.getHeight();
            px = img.getRGB(0, 0, w, h, null, 0, w);
        } else {
            // bundled skins (Steve/Alex) and anything else: read the uploaded texture once
            int prev = GlStateManager.getBoundTexture();
            GlStateManager.bindTexture(tex.getGlTextureId());
            w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w <= 0 || h <= 0 || w > 1024 || h > 1024) {
                GlStateManager.bindTexture(prev);
                UNREADABLE.put(tex, Boolean.TRUE); // don't query the driver for it every frame
                return null;
            }
            IntBuffer buf = BufferUtils.createIntBuffer(w * h);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buf);
            GlStateManager.bindTexture(prev);
            px = new int[w * h];
            buf.get(px);
        }
        if (w < 64 || w % 64 != 0 || (h != w && h * 2 != w)) return null;

        Entry e = new Entry();
        e.texture = tex;
        e.pixels = px;
        e.width = w;
        e.height = h;
        e.generation = generation;
        e.shaderResets = Shaders.countResetDisplayLists;
        return e;
    }

    // ---------------------------------------------------------------- mesh

    // grid axes: 0 = x, 1 = y, 2 = z. Source faces (owners): 1 front(-z) 2 back(+z) 3 +x 4 -x 5 top(-y) 6 bottom(+y)
    private static final int[] FACE_AXIS = {0, 2, 2, 0, 0, 1, 1};

    /** Builds the list of one part. False when the part has no opaque pixel (or the skin lacks it). */
    private static boolean build(Entry e, int part) {
        float[] p = PART[part];
        int k = e.width / 64;
        int u0 = (int) p[0] * k, v0 = (int) p[1] * k;
        int W = (int) p[5] * k, H = (int) p[6] * k, D = (int) p[7] * k;
        if ((v0 + D + H) > e.height) return false; // legacy 64x32 skin: no jacket/sleeves/pants

        byte[] owner = new byte[W * H * D];
        boolean any = false;
        // front (z = 0) and back (z = D-1)
        for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) {
            if (opaque(e, u0 + D + i, v0 + D + j)) { any |= own(owner, W, H, i, j, 0, 1); }
            if (opaque(e, u0 + 2 * D + W + i, v0 + D + j)) { any |= own(owner, W, H, W - 1 - i, j, D - 1, 2); }
        }
        // +x (x = W-1) and -x (x = 0)
        for (int j = 0; j < H; j++) for (int i = 0; i < D; i++) {
            if (opaque(e, u0 + D + W + i, v0 + D + j)) { any |= own(owner, W, H, W - 1, j, i, 3); }
            if (opaque(e, u0 + i, v0 + D + j)) { any |= own(owner, W, H, 0, j, D - 1 - i, 4); }
        }
        // top (y = 0) and bottom (y = H-1)
        for (int j = 0; j < D; j++) for (int i = 0; i < W; i++) {
            if (opaque(e, u0 + D + i, v0 + j)) { any |= own(owner, W, H, i, 0, D - 1 - j, 5); }
            if (opaque(e, u0 + D + W + i, v0 + j)) { any |= own(owner, W, H, i, H - 1, D - 1 - j, 6); }
        }
        if (!any) return false;

        // model-space position of every cell boundary along each axis, shell pushed outwards
        float thick = THICKNESS.getFloat() * p[8];
        int[] n = {W, H, D};
        float[][] pos = new float[3][];
        for (int a = 0; a < 3; a++) {
            float lo = p[2 + a], size = p[5 + a];
            float center = lo + size / 2f, s = (size + 2f * thick) / size;
            pos[a] = new float[n[a] + 1];
            for (int c = 0; c <= n[a]; c++) pos[a][c] = (center + (lo + (float) c / k - center) * s) * 0.0625F;
        }

        WorldRenderer wr = Tessellator.getInstance().getWorldRenderer();
        GL11.glNewList(e.lists[part], GL11.GL_COMPILE);
        wr.begin(7, Config.isShaders() ? SVertexFormat.defVertexFormatTextured : DefaultVertexFormats.OLDMODEL_POSITION_TEX_NORMAL);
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
                // greedy rectangles of equal owner; texture stays continuous inside one owner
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
                    quad(wr, pos, e, u0, v0, W, H, D, o, a, sign, layer, b, ib, eb, c, ic, ec, invW, invH);
                    ic = ec;
                }
            }
        }
        Tessellator.getInstance().draw();
        GL11.glEndList();
        return true;
    }

    private static boolean own(byte[] owner, int W, int H, int x, int y, int z, int face) {
        int i = (z * H + y) * W + x;
        if (owner[i] == 0) owner[i] = (byte) face;
        return true;
    }

    private static boolean opaque(Entry e, int x, int y) {
        if (x < 0 || y < 0 || x >= e.width || y >= e.height) return false;
        return (e.pixels[y * e.width + x] >>> 24) > 25; // vanilla entity alpha test is 0.1
    }

    /** A face is drawn when the neighbour is empty and not inside the body. */
    private static boolean visible(byte[] owner, int W, int H, int D, int[] q) {
        int x = q[0], y = q[1], z = q[2];
        if (x < 0 || y < 0 || z < 0 || x >= W || y >= H || z >= D) return true;
        if (owner[(z * H + y) * W + x] != 0) return false;
        boolean interior = x > 0 && x < W - 1 && y > 0 && y < H - 1 && z > 0 && z < D - 1;
        return !interior;
    }

    private static void quad(WorldRenderer wr, float[][] pos, Entry e, int u0, int v0, int W, int H, int D, int face,
                             int a, int sign, int layer, int b, int b0, int b1, int c, int c0, int c1,
                             float invW, float invH) {
        int plane = sign > 0 ? layer + 1 : layer;
        float nx = a == 0 ? sign : 0, ny = a == 1 ? sign : 0, nz = a == 2 ? sign : 0;
        // corners in (b, c): 0 (b0,c0) 1 (b1,c0) 2 (b1,c1) 3 (b0,c1); flipped below if the winding faces inwards
        int[] cb = {b0, b1, b1, b0}, cc = {c0, c0, c1, c1};
        boolean flip = sign < 0;
        for (int v = 0; v < 4; v++) {
            int i = flip ? 3 - v : v;
            float[] g = new float[3], P = new float[3];
            g[a] = layer + 0.5f; // texture: sample the middle of the cell along the face normal
            g[b] = cb[i];
            g[c] = cc[i];
            float tu, tv;
            switch (face) {
                case 1:  tu = u0 + D + g[0];          tv = v0 + D + g[1]; break;
                case 2:  tu = u0 + 2 * D + W + (W - g[0]); tv = v0 + D + g[1]; break;
                case 3:  tu = u0 + D + W + g[2];      tv = v0 + D + g[1]; break;
                case 4:  tu = u0 + (D - g[2]);        tv = v0 + D + g[1]; break;
                case 5:  tu = u0 + D + g[0];          tv = v0 + (D - g[2]); break;
                default: tu = u0 + D + W + g[0];      tv = v0 + (D - g[2]); break;
            }
            P[a] = pos[a][plane];
            P[b] = pos[b][cb[i]];
            P[c] = pos[c][cc[i]];
            wr.pos(P[0], P[1], P[2]).tex(tu * invW, tv * invH).normal(nx, ny, nz).endVertex();
        }
    }
}

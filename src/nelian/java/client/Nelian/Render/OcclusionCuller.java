package client.Nelian.Render;

import client.Nelian.Nelianoptions;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Entity Culling (mod 27), port of the 1.8.9 class: entities and block entities hidden behind
 * opaque blocks are not drawn. Vanilla only culls against the view frustum and by section
 * visibility, so a lobby full of armor stands, chests, signs and heads behind walls is still drawn.
 *
 * Voxel ray marching (Amanatides-Woo) from the eye to the centre and the camera-facing corners of
 * the object's padded box; one clear ray means visible. Results are cached on the object: hidden
 * ones are re-tested about every frame, visible ones every ~100 ms, at most
 * {@link #MAX_TESTS_PER_FRAME} tests a frame. Off in third person, Freelook and spectator/noclip;
 * players are never culled. Hooks: {@code LevelRenderer.renderLevel} (begin),
 * {@code EntityRenderDispatcher.shouldRender}, {@code BlockEntityRenderDispatcher}.
 */
public final class OcclusionCuller {
    private static final long HIDDEN_RECHECK_NS = 10_000_000L;
    private static final long VISIBLE_RECHECK_NS = 100_000_000L;
    private static final int MAX_TESTS_PER_FRAME = 400;
    private static final double MIN_DIST_SQ = 3.0D * 3.0D;
    private static final double MAX_DIST_SQ = 128.0D * 128.0D;
    private static final double PAD = 0.25D;

    private static boolean active;
    private static Entity viewer;
    private static Level world;
    private static double camX, camY, camZ;
    private static long frameNs;
    private static int tests;
    private static int culledThisFrame;
    private static int culledLastFrame;

    private static LevelChunk chunk;
    private static int chunkX, chunkZ;
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    private OcclusionCuller() { }

    /** Once per frame, before entities are collected. */
    public static void beginFrame(Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        culledLastFrame = culledThisFrame;
        culledThisFrame = 0;
        tests = 0;
        chunk = null;
        frameNs = System.nanoTime();
        viewer = camera.entity();
        world = mc.level;
        Vec3 eye = camera.position();
        camX = eye.x;
        camY = eye.y;
        camZ = eye.z;
        active = Nelianoptions.entityCullingEnabled
                && world != null
                && viewer != null
                && !camera.isDetached()
                && !client.Nelian.mods.Freelook.isActive()
                && !viewer.noPhysics
                && !viewer.isSpectator()
                && !isOpaque(floor(camX), floor(camY), floor(camZ));
    }

    /** Objects skipped in the last full frame. */
    public static int culledCount() {
        return culledLastFrame;
    }

    public static boolean isVisible(Entity e) {
        if (!active || e instanceof Player || e.getBoundingBox().getSize() > 8.0 || e == viewer || e.hasPassenger(viewer) || viewer.getVehicle() == e
                || drawnThroughWalls(e)) {
            return true;
        }
        long interval = e.nelianCulled ? HIDDEN_RECHECK_NS : VISIBLE_RECHECK_NS + (e.getId() & 15) * 2_000_000L;
        if (e.nelianCullCheckedAt != 0L && frameNs - e.nelianCullCheckedAt < interval || tests >= MAX_TESTS_PER_FRAME) {
            return count(!e.nelianCulled);
        }
        AABB b = e.getBoundingBox();
        boolean visible = boxVisible(b.minX - PAD, b.minY, b.minZ - PAD, b.maxX + PAD, b.maxY + PAD, b.maxZ + PAD);
        e.nelianCullCheckedAt = frameNs;
        e.nelianCulled = !visible;
        return count(visible);
    }

    /** Glowing outlines show behind blocks; the others are drawn (far) outside their bounding box. */
    private static boolean drawnThroughWalls(Entity e) {
        return e.isCurrentlyGlowing() || e instanceof net.minecraft.world.entity.projectile.FishingHook
                || e instanceof net.minecraft.world.entity.LightningBolt
                || e instanceof net.minecraft.world.entity.Display && !(e instanceof net.minecraft.world.entity.Display.TextDisplay);
    }

    public static boolean isVisible(BlockEntity te) {
        if (!active || te instanceof BeaconBlockEntity || te instanceof net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity
                || te instanceof net.minecraft.world.level.block.entity.BoundingBoxRenderable) return true;
        long interval = te.nelianCulled ? HIDDEN_RECHECK_NS : VISIBLE_RECHECK_NS;
        if (te.nelianCullCheckedAt != 0L && frameNs - te.nelianCullCheckedAt < interval || tests >= MAX_TESTS_PER_FRAME) {
            return count(!te.nelianCulled);
        }
        BlockPos p = te.getBlockPos();
        double minX = p.getX(), minY = p.getY(), minZ = p.getZ();
        double maxX = minX + 1.0D, maxY = minY + 1.0D, maxZ = minZ + 1.0D;
        if (te instanceof ChestBlockEntity) {
            // A double chest is drawn by one of its halves; include the neighbour.
            minX -= 1.0D;
            minZ -= 1.0D;
            maxX += 1.0D;
            maxZ += 1.0D;
        } else if (te instanceof BannerBlockEntity) {
            minY -= 1.0D;
            maxY += 1.0D;
        }
        boolean visible = boxVisible(minX, minY, minZ, maxX, maxY, maxZ);
        te.nelianCullCheckedAt = frameNs;
        te.nelianCulled = !visible;
        return count(visible);
    }

    private static boolean count(boolean visible) {
        if (!visible) culledThisFrame++;
        return visible;
    }

    private static boolean boxVisible(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (camX >= minX && camX <= maxX && camY >= minY && camY <= maxY && camZ >= minZ && camZ <= maxZ) return true;
        double mx = (minX + maxX) * 0.5D, my = (minY + maxY) * 0.5D, mz = (minZ + maxZ) * 0.5D;
        double dx = mx - camX, dy = my - camY, dz = mz - camZ;
        double d2 = dx * dx + dy * dy + dz * dz;
        if (d2 < MIN_DIST_SQ || d2 > MAX_DIST_SQ) return true;
        tests++;
        if (rayClear(mx, my, mz)) return true;
        // Only the corners facing the camera can be seen; testing the far ones is wasted work.
        double nx = camX < mx ? minX : maxX;
        double ny = camY < my ? minY : maxY;
        double nz = camZ < mz ? minZ : maxZ;
        double fx = nx == minX ? maxX : minX;
        double fy = ny == minY ? maxY : minY;
        double fz = nz == minZ ? maxZ : minZ;
        return rayClear(nx, ny, nz)
                || rayClear(fx, ny, nz) || rayClear(nx, fy, nz) || rayClear(nx, ny, fz)
                || rayClear(fx, fy, nz) || rayClear(fx, ny, fz) || rayClear(nx, fy, fz);
    }

    /** True if no opaque block lies strictly between the eye and the point. */
    private static boolean rayClear(double tx, double ty, double tz) {
        double dx = tx - camX, dy = ty - camY, dz = tz - camZ;
        int x = floor(camX), y = floor(camY), z = floor(camZ);
        int ex = floor(tx), ey = floor(ty), ez = floor(tz);
        int sx = dx > 0.0D ? 1 : (dx < 0.0D ? -1 : 0);
        int sy = dy > 0.0D ? 1 : (dy < 0.0D ? -1 : 0);
        int sz = dz > 0.0D ? 1 : (dz < 0.0D ? -1 : 0);
        double tdx = sx != 0 ? 1.0D / Math.abs(dx) : Double.MAX_VALUE;
        double tdy = sy != 0 ? 1.0D / Math.abs(dy) : Double.MAX_VALUE;
        double tdz = sz != 0 ? 1.0D / Math.abs(dz) : Double.MAX_VALUE;
        double tmx = sx > 0 ? (x + 1 - camX) * tdx : (sx < 0 ? (camX - x) * tdx : Double.MAX_VALUE);
        double tmy = sy > 0 ? (y + 1 - camY) * tdy : (sy < 0 ? (camY - y) * tdy : Double.MAX_VALUE);
        double tmz = sz > 0 ? (z + 1 - camZ) * tdz : (sz < 0 ? (camZ - z) * tdz : Double.MAX_VALUE);
        int steps = Math.abs(ex - x) + Math.abs(ey - y) + Math.abs(ez - z);
        for (int i = 0; i < steps; i++) {
            if (tmx < tmy) {
                if (tmx < tmz) {
                    if (tmx > 1.0D) return true;
                    x += sx;
                    tmx += tdx;
                } else {
                    if (tmz > 1.0D) return true;
                    z += sz;
                    tmz += tdz;
                }
            } else if (tmy < tmz) {
                if (tmy > 1.0D) return true;
                y += sy;
                tmy += tdy;
            } else {
                if (tmz > 1.0D) return true;
                z += sz;
                tmz += tdz;
            }
            if (x == ex && y == ey && z == ez) return true;
            if (isOpaque(x, y, z)) return false;
        }
        return true;
    }

    private static boolean isOpaque(int x, int y, int z) {
        if (world == null || world.isOutsideBuildHeight(y)) return false;
        int cx = x >> 4, cz = z >> 4;
        if (chunk == null || cx != chunkX || cz != chunkZ) {
            chunk = world.getChunkSource().getChunkNow(cx, cz);
            chunkX = cx;
            chunkZ = cz;
        }
        if (chunk == null) return false;
        return chunk.getBlockState(POS.set(x, y, z)).isSolidRender();
    }

    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }
}

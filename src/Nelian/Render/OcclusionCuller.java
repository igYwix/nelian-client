package client.Nelian.Render;

import client.Nelian.Nelianoptions;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeacon;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.optifine.shaders.Shaders;

/**
 * Occlusion culling for entities and block entities: things hidden behind opaque blocks are
 * not drawn at all. OptiFine only culls against the view frustum, so a lobby full of armor
 * stands, chests, signs and skulls behind walls is still drawn every frame.
 *
 * Visibility is decided by voxel ray marching (Amanatides-Woo) from the eye to the centre and
 * the eight corners of the object's padded box; one clear ray means visible. It runs on the
 * render thread, so world reads are safe. Results are cached on the object:
 *  - hidden objects are re-tested about every frame, so they pop back in immediately,
 *  - visible objects are re-tested every ~100 ms (hiding late is harmless),
 *  - at most {@link #MAX_TESTS_PER_FRAME} objects are tested per frame; the rest keep their
 *    previous result, which bounds the cost in crowded areas.
 *
 * It is off in third person, free look, spectator and the shader shadow pass (where the
 * camera is not the player's eye), and players are never culled so nametags and cosmetics
 * behave exactly as before.
 */
public final class OcclusionCuller
{
    private static final long HIDDEN_RECHECK_NS = 10_000_000L;
    private static final long VISIBLE_RECHECK_NS = 100_000_000L;
    private static final int MAX_TESTS_PER_FRAME = 400;
    /** Never cull closer than this; avoids edge cases with the camera inside an entity. */
    private static final double MIN_DIST_SQ = 3.0D * 3.0D;
    /** Rays longer than this are not marched; such objects are left to the distance limits. */
    private static final double MAX_DIST_SQ = 128.0D * 128.0D;
    private static final double PAD = 0.25D;

    private static boolean active;
    private static Entity viewer;
    private static World world;
    private static double camX, camY, camZ;
    private static long frameNs;
    private static int tests;
    private static int culledThisFrame;
    private static int culledLastFrame;

    private static Chunk chunk;
    private static int chunkX, chunkZ;

    private OcclusionCuller() { }

    /** Call once per entity pass, with the interpolated position of the render view entity. */
    public static void beginFrame(Entity view, double x, double y, double z)
    {
        Minecraft mc = Minecraft.getMinecraft();
        culledLastFrame = culledThisFrame;
        culledThisFrame = 0;
        tests = 0;
        chunk = null;
        frameNs = System.nanoTime();
        viewer = view;
        world = mc.theWorld;
        camX = x;
        camY = y + (view != null ? view.getEyeHeight() : 0.0F);
        camZ = z;

        active = Nelianoptions.entityCullingEnabled
                && world != null
                && view != null
                && mc.gameSettings.thirdPersonView == 0
                && !FreeLookRenderer.isActive()
                && !Shaders.isShadowPass
                && !view.noClip
                && !(view instanceof EntityPlayer && ((EntityPlayer) view).isSpectator())
                && !isOpaque(floor(camX), floor(camY), floor(camZ));
    }

    /** Number of objects skipped in the last full frame (shown on F3). */
    public static int culledCount() { return culledLastFrame; }

    public static boolean isVisible(Entity e)
    {
        if (!active || e instanceof EntityPlayer || e.ignoreFrustumCheck
                || e == viewer || e.riddenByEntity == viewer || viewer.ridingEntity == e)
        {
            return true;
        }

        long interval = e.nelianCulled ? HIDDEN_RECHECK_NS : VISIBLE_RECHECK_NS + (e.getEntityId() & 15) * 2_000_000L;
        if (e.nelianCullCheckedAt != 0L && frameNs - e.nelianCullCheckedAt < interval || tests >= MAX_TESTS_PER_FRAME)
        {
            return count(!e.nelianCulled);
        }

        AxisAlignedBB b = e.getEntityBoundingBox();
        boolean visible = b == null || boxVisible(b.minX - PAD, b.minY, b.minZ - PAD, b.maxX + PAD, b.maxY + PAD, b.maxZ + PAD);
        e.nelianCullCheckedAt = frameNs;
        e.nelianCulled = !visible;
        return count(visible);
    }

    public static boolean isVisible(TileEntity te)
    {
        if (!active || te instanceof TileEntityBeacon) return true;

        long interval = te.nelianCulled ? HIDDEN_RECHECK_NS : VISIBLE_RECHECK_NS;
        if (te.nelianCullCheckedAt != 0L && frameNs - te.nelianCullCheckedAt < interval || tests >= MAX_TESTS_PER_FRAME)
        {
            return count(!te.nelianCulled);
        }

        BlockPos p = te.getPos();
        double minX = p.getX(), minY = p.getY(), minZ = p.getZ();
        double maxX = minX + 1.0D, maxY = minY + 1.0D, maxZ = minZ + 1.0D;
        if (te instanceof TileEntityChest)
        {
            // A double chest is drawn by one of its halves; include the neighbour.
            minX -= 1.0D; minZ -= 1.0D; maxX += 1.0D; maxZ += 1.0D;
        }
        else if (te instanceof TileEntityBanner)
        {
            minY -= 1.0D; maxY += 1.0D;
        }
        boolean visible = boxVisible(minX, minY, minZ, maxX, maxY, maxZ);
        te.nelianCullCheckedAt = frameNs;
        te.nelianCulled = !visible;
        return count(visible);
    }

    private static boolean count(boolean visible)
    {
        if (!visible) culledThisFrame++;
        return visible;
    }

    private static boolean boxVisible(double minX, double minY, double minZ, double maxX, double maxY, double maxZ)
    {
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
    private static boolean rayClear(double tx, double ty, double tz)
    {
        double dx = tx - camX, dy = ty - camY, dz = tz - camZ;
        int x = floor(camX), y = floor(camY), z = floor(camZ);
        int ex = floor(tx), ey = floor(ty), ez = floor(tz);
        int sx = dx > 0.0D ? 1 : (dx < 0.0D ? -1 : 0);
        int sy = dy > 0.0D ? 1 : (dy < 0.0D ? -1 : 0);
        int sz = dz > 0.0D ? 1 : (dz < 0.0D ? -1 : 0);
        // t runs 0..1 along the segment; tDelta is the t needed to cross one voxel.
        double tdx = sx != 0 ? 1.0D / Math.abs(dx) : Double.MAX_VALUE;
        double tdy = sy != 0 ? 1.0D / Math.abs(dy) : Double.MAX_VALUE;
        double tdz = sz != 0 ? 1.0D / Math.abs(dz) : Double.MAX_VALUE;
        double tmx = sx > 0 ? (x + 1 - camX) * tdx : (sx < 0 ? (camX - x) * tdx : Double.MAX_VALUE);
        double tmy = sy > 0 ? (y + 1 - camY) * tdy : (sy < 0 ? (camY - y) * tdy : Double.MAX_VALUE);
        double tmz = sz > 0 ? (z + 1 - camZ) * tdz : (sz < 0 ? (camZ - z) * tdz : Double.MAX_VALUE);
        int steps = Math.abs(ex - x) + Math.abs(ey - y) + Math.abs(ez - z);

        for (int i = 0; i < steps; i++)
        {
            if (tmx < tmy)
            {
                if (tmx < tmz) { if (tmx > 1.0D) return true; x += sx; tmx += tdx; }
                else { if (tmz > 1.0D) return true; z += sz; tmz += tdz; }
            }
            else
            {
                if (tmy < tmz) { if (tmy > 1.0D) return true; y += sy; tmy += tdy; }
                else { if (tmz > 1.0D) return true; z += sz; tmz += tdz; }
            }
            if (x == ex && y == ey && z == ez) return true;
            if (isOpaque(x, y, z)) return false;
        }
        return true;
    }

    private static boolean isOpaque(int x, int y, int z)
    {
        if (y < 0 || y > 255 || world == null) return false;
        int cx = x >> 4, cz = z >> 4;
        if (chunk == null || cx != chunkX || cz != chunkZ)
        {
            chunk = world.getChunkFromChunkCoords(cx, cz);
            chunkX = cx;
            chunkZ = cz;
        }
        if (chunk == null || chunk.isEmpty()) return false;
        Block block = chunk.getBlock(x, y, z);
        return block != null && block.isOpaqueCube();
    }

    private static int floor(double v)
    {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }
}

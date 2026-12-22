package org.embeddedt.embeddium.impl.nelian;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.EnumMap;
import java.util.SortedSet;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.embeddedt.embeddium.impl.Celeritas;
import org.embeddedt.embeddium.impl.gl.compat.FogHelper;
import org.embeddedt.embeddium.impl.gl.device.RenderDevice;
import org.embeddedt.embeddium.impl.render.CeleritasWorldRenderer;
import org.embeddedt.embeddium.impl.render.terrain.PostmodernRenderPassConfigurationBuilder;
import org.embeddedt.embeddium.impl.render.terrain.SimpleWorldRenderer;
import org.embeddedt.embeddium.impl.render.viewport.ViewportProvider;
import org.joml.Matrix4fc;
import org.embeddedt.embeddium.impl.render.chunk.map.ChunkStatus;
import org.embeddedt.embeddium.impl.render.chunk.map.ChunkTracker;
import org.embeddedt.embeddium.impl.render.chunk.map.ChunkTrackerHolder;
import org.embeddedt.embeddium.impl.compatibility.checks.LateDriverScanner;
import org.embeddedt.embeddium.impl.render.frame.RenderAheadManager;
import org.embeddedt.embeddium.impl.util.ProfilerUtil;
import org.joml.Matrix4f;

/**
 * Nelian: the bodies of Celeritas's former mixins. Nelian has no Mixin; Minecraft's source is patched
 * with one-line calls into these methods instead (see Client-1.21/PORTING.md, "Celeritas").
 * Each method names the mixin it replaces.
 */
public final class CeleritasHooks {
    private static final RenderAheadManager RENDER_AHEAD = new RenderAheadManager();
    private static boolean driverChecked;

    private CeleritasHooks() {
    }

    // ------------------------------------------------------------------ resources

    private static java.nio.file.FileSystem celeritasJarFs;

    /**
     * {@code ClientPackSource.createVanillaPackSource}: Celeritas's language files and textures live in celeritas.jar,
     * but the built-in pack only reads the jar that holds Minecraft (and folders on the classpath). When Celeritas
     * is a separate jar, its {@code assets} folder is added to the built-in pack. In development everything is
     * one folder and already included.
     */
    public static net.minecraft.server.packs.VanillaPackResourcesBuilder addCeleritasAssets(net.minecraft.server.packs.VanillaPackResourcesBuilder builder) {
        try {
            var location = Celeritas.class.getProtectionDomain().getCodeSource().getLocation();
            java.nio.file.Path path = java.nio.file.Path.of(location.toURI());
            if (!java.nio.file.Files.isRegularFile(path)) {
                return builder;
            }
            if (celeritasJarFs == null) {
                celeritasJarFs = java.nio.file.FileSystems.newFileSystem(path);
            }
            java.nio.file.Path assets = celeritasJarFs.getPath("/assets");
            if (java.nio.file.Files.isDirectory(assets)) {
                builder.pushAssetPath(net.minecraft.server.packs.PackType.CLIENT_RESOURCES, assets);
            }
        } catch (Exception e) {
            Celeritas.logger().warn("Could not add celeritas.jar's assets to the built-in resources", e);
        }
        return builder;
    }

    // ------------------------------------------------------------------ Minecraft (MinecraftClientMixin)

    /** Start of {@code Minecraft.runTick}: limits how many frames the CPU may run ahead of the GPU. */
    public static void preRender() {
        var profiler = ProfilerUtil.get();
        profiler.push("wait_for_gpu");
        if (!driverChecked) {
            driverChecked = true;
            LateDriverScanner.onContextInitialized();
        }

        RENDER_AHEAD.startFrame(Celeritas.options().advanced.cpuRenderAheadLimit);
        profiler.pop();
    }

    /** End of {@code Minecraft.runTick}. */
    public static void postRender() {
        RENDER_AHEAD.endFrame();
    }

    // ------------------------------------------------------------------ GameRenderer (GameRendererMixin)

    /** {@code GameRenderer.renderLevel}, right before {@code RenderSystem.setProjectionMatrix}. */
    public static void captureProjection(Matrix4f projection) {
        var renderer = CeleritasWorldRenderer.instanceNullable();
        if (renderer != null) {
            renderer.setCurrentChunkRenderProjection(projection);
        }
    }

    // ------------------------------------------------------------------ chunk tracking (ClientLevelMixin, ClientPacketListenerMixin)

    /** End of {@code ClientLevel.onChunkLoaded}. */
    public static void chunkLoaded(ChunkTracker tracker, ChunkPos pos) {
        tracker.onChunkStatusAdded(pos.x, pos.z, ChunkStatus.FLAG_HAS_BLOCK_DATA);
    }

    /** End of {@code ClientLevel.unload}. */
    public static void chunkUnloaded(ChunkTracker tracker, LevelChunk chunk) {
        var pos = chunk.getPos();
        tracker.onChunkStatusRemoved(pos.x, pos.z, ChunkStatus.FLAG_HAS_BLOCK_DATA);
    }

    /** End of {@code ClientPacketListener.applyLightData}. */
    public static void lightDataReceived(Object level, int x, int z) {
        ChunkTrackerHolder.get(level).onChunkStatusAdded(x, z, ChunkStatus.FLAG_HAS_LIGHT_DATA);
    }

    /** End of {@code ClientPacketListener.handleForgetLevelChunk}. */
    public static void chunkForgotten(Object level, ChunkPos pos) {
        ChunkTrackerHolder.get(level).onChunkStatusRemoved(pos.x, pos.z, ChunkStatus.FLAG_ALL);
    }

    // ------------------------------------------------------------------ LevelRenderer (terrain/LevelRendererMixin)

    /** End of {@code LevelRenderer.allChanged}. */
    public static void reload(CeleritasWorldRenderer renderer) {
        RenderDevice.enterManagedCode();
        try {
            renderer.reload();
        } finally {
            RenderDevice.exitManagedCode();
        }
    }

    /** Start of {@code LevelRenderer.setLevel}. */
    public static void setLevel(CeleritasWorldRenderer renderer, net.minecraft.client.multiplayer.ClientLevel level) {
        RenderDevice.enterManagedCode();
        try {
            renderer.setWorld(level);
        } finally {
            RenderDevice.exitManagedCode();
        }
    }

    /** Replaces {@code LevelRenderer.cullTerrain}. {@code frustumUpdate} = {@code sectionOcclusionGraph.consumeFrustumUpdate()}. */
    /** The frustum the player's terrain was last culled with (26.1 keeps it in {@code Camera.getCullFrustum()}); read by the shadow pass. */
    public static Frustum lastCullFrustum;

    public static void cullTerrain(CeleritasWorldRenderer renderer, boolean frustumUpdate, Camera camera, Frustum frustum, boolean spectator) {
        lastCullFrustum = frustum;
        var viewport = ((ViewportProvider) frustum).sodium$createViewport();
        if (frustumUpdate) {
            renderer.scheduleTerrainUpdate();
        }
        Vec3 pos = camera.position();
        var cameraState = new SimpleWorldRenderer.CameraState(pos.x, pos.y, pos.z, camera.xRot(), camera.yRot(), FogHelper.INSTANCE.getFogCutoff());
        RenderDevice.enterManagedCode();
        try {
            renderer.setupTerrain(viewport, cameraState, renderer.nextFrame(), spectator, false);
        } finally {
            RenderDevice.exitManagedCode();
        }
    }

    /** Replaces {@code LevelRenderer.prepareChunkRenders}: vanilla draws no sections, Celeritas only needs the pose. */
    public static ChunkSectionsToRender prepareChunkRenders(CeleritasWorldRenderer renderer, Matrix4fc pose) {
        var blocksAtlas = Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();
        renderer.setCurrentChunkRenderPose(new Matrix4f(pose));
        return new ChunkSectionsToRender(blocksAtlas, new EnumMap<>(ChunkSectionLayer.class), 0, new GpuBufferSlice[0]);
    }

    /** Replaces each {@code chunkSectionsToRender.renderGroup(group, sampler)} in the main pass. */
    public static void renderGroup(CeleritasWorldRenderer renderer, ChunkSectionLayerGroup group, GpuSampler terrainSampler, double x, double y, double z) {
        RenderDevice.enterManagedCode();
        PostmodernRenderPassConfigurationBuilder.PostmodernPipeline.vanillaTerrainSampler = terrainSampler;
        try {
            for (ChunkSectionLayer layer : group.layers()) {
                renderer.drawChunkLayer(layer, x, y, z);
            }
        } finally {
            RenderDevice.exitManagedCode();
        }
    }

    /** End of {@code LevelRenderer.extractVisibleBlockEntities}. Returns whether a block entity wants the outline pass. */
    public static boolean extractBlockEntities(CeleritasWorldRenderer renderer, Camera camera, float partialTick, LevelRenderState renderState,
                                               Long2ObjectMap<SortedSet<BlockDestructionProgress>> destructionProgress) {
        var cameraPos = camera.position();
        renderer.renderBlockEntities(new CeleritasWorldRenderer.BlockEntityRenderContext(
                new PoseStack(), renderState, cameraPos.x, cameraPos.y, cameraPos.z, destructionProgress, partialTick, null));
        return renderer.didBlockEntityRequestOutline();
    }

    // ------------------------------------------------------------------ culling (EntityRendererMixin, QuadParticleGroupMixin)

    /** Each {@code frustum.isVisible(box)} in {@code EntityRenderer.shouldRender}: also hidden when no visible section holds it. */
    public static boolean entityVisible(Frustum frustum, net.minecraft.world.phys.AABB box, net.minecraft.world.entity.Entity entity) {
        if (!frustum.isVisible(box)) {
            return false;
        }
        var renderer = CeleritasWorldRenderer.instanceNullable();
        return renderer == null || renderer.isEntityVisible(entity, box);
    }

    /** {@code frustum.pointInFrustum} in {@code QuadParticleGroup.extractRenderState}. */
    public static boolean particleVisible(Frustum frustum, double x, double y, double z) {
        var renderer = CeleritasWorldRenderer.instanceNullable();
        if (renderer != null && !renderer.isPointVisible(x, y, z)) {
            return false;
        }
        return frustum.pointInFrustum(x, y, z);
    }

    // ------------------------------------------------------------------ fast vertex writing (QuadParticleRenderStateMixin, BakedSheetGlyphMixin)

    /** Replaces {@code QuadParticleRenderState.renderRotatedQuad}: the rotation without a Quaternionf/Vector3f per vertex. */
    public static void particleQuad(com.mojang.blaze3d.vertex.VertexConsumer builder, float x, float y, float z, float xRot, float yRot, float zRot, float wRot,
                                    float scale, float u0, float u1, float v0, float v1, int color, int lightCoords) {
        float xx = xRot * xRot, yy = yRot * yRot, zz = zRot * zRot, ww = wRot * wRot;
        float xy = xRot * yRot, xz = xRot * zRot, yz = yRot * zRot, xw = xRot * wRot, zw = zRot * wRot, yw = yRot * wRot;
        float k = 1.0F / (xx + yy + zz + ww);
        float r00 = (xx - yy - zz + ww) * k, r01 = 2.0F * (xy - zw) * k;
        float r10 = 2.0F * (xy + zw) * k, r11 = (yy - xx - zz + ww) * k;
        float r20 = 2.0F * (xz - yw) * k, r21 = 2.0F * (yz + xw) * k;
        particleVertex(builder, r00, r01, r10, r11, r20, r21, x, y, z, 1.0F, -1.0F, scale, u1, v1, color, lightCoords);
        particleVertex(builder, r00, r01, r10, r11, r20, r21, x, y, z, 1.0F, 1.0F, scale, u1, v0, color, lightCoords);
        particleVertex(builder, r00, r01, r10, r11, r20, r21, x, y, z, -1.0F, 1.0F, scale, u0, v0, color, lightCoords);
        particleVertex(builder, r00, r01, r10, r11, r20, r21, x, y, z, -1.0F, -1.0F, scale, u0, v1, color, lightCoords);
    }

    private static void particleVertex(com.mojang.blaze3d.vertex.VertexConsumer builder, float r00, float r01, float r10, float r11, float r20, float r21,
                                       float x, float y, float z, float nx, float ny, float scale, float u, float v, int color, int lightCoords) {
        float px = (r00 * nx + r01 * ny) * scale + x;
        float py = (r10 * nx + r11 * ny) * scale + y;
        float pz = (r20 * nx + r21 * ny) * scale + z;
        if (!(builder instanceof org.embeddedt.embeddium.impl.render.vertex.FastVertexWriter writer) || !writer.celeritas$putParticleVertex(px, py, pz, u, v, color, lightCoords)) {
            builder.addVertex(px, py, pz).setUv(u, v).setColor(color).setLight(lightCoords);
        }
    }

    /** One glyph vertex in {@code BakedSheetGlyph.render}. */
    public static void textVertex(com.mojang.blaze3d.vertex.VertexConsumer builder, Matrix4fc pose, float x, float y, float z, int color, float u, float v, int light) {
        if (!(builder instanceof org.embeddedt.embeddium.impl.render.vertex.FastVertexWriter writer) || !writer.celeritas$putTextVertex(pose, x, y, z, color, u, v, light)) {
            builder.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setLight(light);
        }
    }

    /** Replaces {@code LevelRenderer.isSectionCompiledAndVisible}. */
    public static boolean isSectionCompiledAndVisible(CeleritasWorldRenderer renderer, BlockPos pos) {
        return renderer.isSectionReady(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getY()), SectionPos.blockToSectionCoord(pos.getZ()));
    }
}

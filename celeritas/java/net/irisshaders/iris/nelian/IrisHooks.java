package net.irisshaders.iris.nelian;

import com.mojang.blaze3d.opengl.GlRenderPass;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gl.IrisRenderSystem;
import net.irisshaders.iris.samplers.IrisSamplers;
import net.irisshaders.iris.pathways.HandRenderer;
import net.irisshaders.iris.pathways.scaling.RenderScale;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.irisshaders.iris.pipeline.LevelStageEvents;
import net.irisshaders.iris.pipeline.WorldRenderingPhase;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.pipeline.programs.GbufferProgramBinder;
import net.irisshaders.iris.vertices.ImmediateState;
import net.irisshaders.iris.layer.GbufferPrograms;
import net.irisshaders.iris.shaderpack.properties.CloudSetting;
import net.irisshaders.iris.uniforms.CapturedRenderingState;
import net.irisshaders.iris.uniforms.IrisTimeUniforms;
import net.irisshaders.iris.uniforms.SystemTimeUniforms;
import net.irisshaders.iris.compat.dh.DHCompat;
import net.minecraft.client.Camera;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.embeddedt.embeddium.impl.nelian.CeleritasHooks;
import org.joml.Matrix4f;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL40C;
import org.lwjgl.opengl.GL43C;
import org.joml.Vector4f;

/**
 * Nelian: the bodies of the Iris (shader pack) mixins. Like {@link CeleritasHooks}, Minecraft's source is patched with
 * one-line calls into these methods (see Client-1.21/PORTING.md, "Shader packs"). Each method names the mixin it
 * replaces. Every hook is a cheap no-op while no shader pack is loaded, so shaders off behaves as before.
 */
public final class IrisHooks {
    private IrisHooks() {
    }

    private static boolean earlyInitialized;
    private static boolean loadingComplete;

    /** True when a shader pack pipeline (not the vanilla one) is active. */
    public static boolean packInUse() {
        return Iris.getPipelineManager().getPipelineNullable() instanceof IrisRenderingPipeline;
    }

    @Nullable
    private static WorldRenderingPipeline pipeline() {
        return Iris.getPipelineManager().getPipelineNullable() instanceof IrisRenderingPipeline pipeline ? pipeline : null;
    }

    // ------------------------------------------------------------------ init

    /** MixinOptions_Entrypoint: {@code Options.load} HEAD, once. */
    public static void earlyInitialize() {
        if (earlyInitialized) {
            return;
        }
        earlyInitialized = true;
        Iris.onEarlyInitialize();
    }

    /** MixinRenderSystem: {@code RenderSystem.initRenderer} RETURN. */
    public static void renderSystemInit() {
        Iris.duringRenderSystemInit();
        IrisRenderSystem.initRenderer();
        IrisSamplers.initRenderer();
        Iris.onRenderSystemInit();
    }

    /** MixinTitleScreen: the first time the main menu (Nelian's or vanilla's) is initialized. */
    public static void titleScreenInit() {
        if (!loadingComplete) {
            loadingComplete = true;
            Iris.onLoadingComplete();
        }
    }

    // ------------------------------------------------------------------ Minecraft

    /** MixinMinecraft_PipelineManagement: {@code disconnect} / {@code setLevel} HEAD. */
    public static void trackLastDimension() {
        Iris.lastDimension = Iris.getCurrentDimension();
    }

    /** MixinMinecraft_PipelineManagement: {@code updateLevelInEngines} HEAD. */
    public static void updateLevelInEngines(@Nullable ClientLevel level) {
        if (Iris.getCurrentDimension() != Iris.lastDimension) {
            Iris.getPipelineManager().destroyPipeline();
            if (level != null) {
                Iris.getPipelineManager().preparePipeline(Iris.getCurrentDimension());
            }
        }
    }

    /** MixinMinecraft_RenderScale: {@code getMainRenderTarget}. */
    public static RenderTarget mainRenderTarget(RenderTarget original) {
        return RenderScale.isActive() ? RenderScale.getWorldTarget() : original;
    }

    // ------------------------------------------------------------------ GameRenderer

    /** MixinGameRenderer: {@code render} HEAD. */
    public static void beginFrame(DeltaTracker deltaTracker) {
        CapturedRenderingState.INSTANCE.setRealTickDelta(deltaTracker.getGameTimeDeltaPartialTick(true));
        SystemTimeUniforms.COUNTER.beginFrame();
        SystemTimeUniforms.TIMER.beginFrame(Util.getNanos());
    }

    /** MixinGameRenderer: {@code render} TAIL. */
    public static void endFrame() {
        RenderScale.end();
    }

    /** MixinGameRenderer: {@code renderLevel} HEAD. */
    public static void beginRenderLevel() {
        RenderScale.begin();
    }

    /** MixinGameRenderer: {@code renderLevel} at {@code setProjectionMatrix}. */
    public static void captureProjection(Matrix4f projection) {
        CapturedRenderingState.INSTANCE.setGbufferProjection(new Matrix4f(projection));
    }

    /** MixinGameRenderer: {@code renderLevel} TAIL. */
    public static void endRenderLevel() {
        WorldRenderingPipeline pipeline = pipeline();
        if (pipeline != null) {
            pipeline.finalizeGameRendering();
        }
        RenderScale.end();
    }

    /** MixinGameRenderer: vanilla's hand is drawn by {@link HandRenderer} into the pack's gbuffers instead. */
    public static boolean renderVanillaHand() {
        return !packInUse();
    }

    /** MixinItemInHandRenderer: the hands stay submitted for {@link HandRenderer}. */
    public static boolean handFlushes() {
        return !HandRenderer.INSTANCE.isSubmitting();
    }

    // ------------------------------------------------------------------ LevelRenderer

    @Nullable
    private static WorldRenderingPipeline levelPipeline;

    /** MixinLevelRenderer: {@code renderLevel} HEAD. */
    public static void beginLevel(ClientLevel level, DeltaTracker deltaTracker, int ticks, Matrix4f modelView) {
        // The vanilla pipeline (no pack) is still created, but nothing else runs: shaders off stays as it was.
        WorldRenderingPipeline prepared = Iris.getPipelineManager().preparePipeline(Iris.getCurrentDimension());
        if (!(prepared instanceof IrisRenderingPipeline)) {
            levelPipeline = null;
            return;
        }
        levelPipeline = prepared;
        DHCompat.checkFrame();
        IrisTimeUniforms.updateTime();
        CapturedRenderingState.INSTANCE.setGbufferModelView(new Matrix4f(modelView));
        float tickDelta = deltaTracker.getGameTimeDeltaPartialTick(true);
        float fakeTickDelta = level.tickRateManager().runsNormally() ? tickDelta : 1.0F;
        CapturedRenderingState.INSTANCE.setTickDelta(fakeTickDelta);
        CapturedRenderingState.INSTANCE.setCloudTime((ticks + fakeTickDelta) * 0.03F);
        ImmediateState.isRenderingLevel = true;
        IrisRenderSystem.backupAndDisableCullingState(levelPipeline.shouldDisableOcclusionCulling());
        if (Iris.shouldActivateWireframe() && Minecraft.getInstance().isLocalServer()) {
            IrisRenderSystem.setPolygonMode(GL43C.GL_LINE);
        }
    }

    /** MixinLevelRenderer: the {@code iris_begin} frame pass, right after the main target is cleared. */
    public static void beginLevelPass(LevelRenderer levelRenderer) {
        WorldRenderingPipeline pipeline = levelPipeline;
        if (pipeline == null) {
            return;
        }
        pipeline.beginLevelRendering();
        pipeline.renderShadows(levelRenderer, Minecraft.getInstance().gameRenderer.getMainCamera());
        pipeline.setPhase(WorldRenderingPhase.CUSTOM_SKY);
    }

    /** Whether the {@code iris_begin} pass is needed this frame. */
    public static boolean hasLevelPipeline() {
        return levelPipeline != null;
    }

    /** MixinLevelRenderer: {@code renderLevel} RETURN. */
    public static void endLevel() {
        WorldRenderingPipeline pipeline = levelPipeline;
        if (pipeline == null) {
            return;
        }
        HandRenderer.INSTANCE.renderTranslucent();
        pipeline.finalizeLevelRendering();
        ImmediateState.isRenderingLevel = false;
        levelPipeline = null;
        IrisRenderSystem.restoreCullingState();
        if (Iris.shouldActivateWireframe() && Minecraft.getInstance().isLocalServer()) {
            IrisRenderSystem.setPolygonMode(GL43C.GL_FILL);
        }
    }

    /** MixinLevelRenderer: {@code renderBlockOutline} HEAD. */
    public static void beginOutline() {
        if (levelPipeline != null) {
            GbufferPrograms.setPhase(WorldRenderingPhase.OUTLINE);
        }
    }

    /** MixinLevelRenderer: frustum culling off for packs that ask for it. */
    public static Frustum cullFrustum(Frustum frustum) {
        WorldRenderingPipeline pipeline = pipeline();
        return pipeline != null && pipeline.shouldDisableFrustumCulling() ? new net.irisshaders.iris.shadows.frustum.fallback.NonCullingFrustum() : frustum;
    }

    /** MixinLevelRenderer: vanilla clears depth for its late debug pass, but packs read it in their composites. */
    public static boolean clearDepthForDebug() {
        return !(pipeline() instanceof IrisRenderingPipeline);
    }

    /** NeoForge AfterSky. */
    public static void afterSky() {
        if (levelPipeline != null) {
            LevelStageEvents.afterSky();
        }
    }

    /** NeoForge AfterOpaqueFeatures (1.21.11 draws all features at once, so this is after all of them). */
    public static void afterFeatures() {
        if (levelPipeline != null) {
            LevelStageEvents.afterOpaqueFeatures(null);
        }
    }

    /** NeoForge AfterTranslucentFeatures / AfterTranslucentParticles. */
    public static void endPhase() {
        if (levelPipeline != null) {
            GbufferPrograms.setPhase(WorldRenderingPhase.NONE);
        }
    }

    /** MixinFeatureRenderDispatcher: features are drawn in the entities phase. */
    public static void beginEntities() {
        if (levelPipeline != null && !HandRenderer.INSTANCE.isActive()) {
            GbufferPrograms.setPhase(WorldRenderingPhase.ENTITIES);
        }
    }

    /** Attribute location of {@code iris_Entity} (ProgramCreator). */
    private static final int ENTITY_ATTRIBUTE = 11;

    /**
     * Name tags are drawn with the pack's name_tag entity ID (packs switch off directional shading for it). Our text
     * format has no {@code iris_Entity} element, so the ID goes in as the attribute's constant value, which applies to
     * everything drawn until {@link #endNameTags}; hence the flushes.
     */
    public static void beginNameTags(net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers) {
        var ids = levelPipeline == null ? null : net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings.INSTANCE.getEntityIds();
        if (ids == null) return;
        buffers.endBatch();
        org.lwjgl.opengl.GL30C.glVertexAttribI3i(ENTITY_ATTRIBUTE, ids.applyAsInt(net.irisshaders.iris.layer.RenderContextIds.NAME_TAG), 0, 0);
    }

    public static void endNameTags(net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers) {
        if (levelPipeline == null) return;
        buffers.endBatch();
        org.lwjgl.opengl.GL30C.glVertexAttribI3i(ENTITY_ATTRIBUTE, 0, 0, 0);
    }

    /** Sets a phase while the level is being drawn (sky parts, clouds, border, weather, debug, particles). */
    public static WorldRenderingPhase phase(WorldRenderingPhase phase) {
        WorldRenderingPhase previous = GbufferPrograms.getCurrentPhase();
        if (levelPipeline != null) {
            GbufferPrograms.setPhase(phase);
        }
        return previous;
    }

    public static void restorePhase(WorldRenderingPhase phase) {
        if (levelPipeline != null) {
            GbufferPrograms.setPhase(phase);
        }
    }

    public static final WorldRenderingPhase SKY = WorldRenderingPhase.SKY;
    public static final WorldRenderingPhase SUNSET = WorldRenderingPhase.SUNSET;
    public static final WorldRenderingPhase STARS = WorldRenderingPhase.STARS;
    public static final WorldRenderingPhase VOID = WorldRenderingPhase.VOID;
    public static final WorldRenderingPhase CLOUDS = WorldRenderingPhase.CLOUDS;
    public static final WorldRenderingPhase WORLD_BORDER = WorldRenderingPhase.WORLD_BORDER;
    public static final WorldRenderingPhase RAIN_SNOW = WorldRenderingPhase.RAIN_SNOW;
    public static final WorldRenderingPhase PARTICLES = WorldRenderingPhase.PARTICLES;
    public static final WorldRenderingPhase DEBUG = WorldRenderingPhase.DEBUG;
    public static final WorldRenderingPhase NONE = WorldRenderingPhase.NONE;

    // ------------------------------------------------------------------ sky (MixinSkyRenderer*)

    /** MixinSkyRenderer_Phases: {@code renderSkyDisc} HEAD. */
    public static void beginSkyDisc() {
        phase(WorldRenderingPhase.SKY);
        if (pipeline() instanceof IrisRenderingPipeline pipeline) {
            pipeline.renderHorizon();
        }
    }

    /** MixinSkyRenderer_Phases: {@code renderSun} HEAD; false cancels. */
    public static boolean beginSun() {
        phase(WorldRenderingPhase.SUN);
        WorldRenderingPipeline pipeline = pipeline();
        return pipeline == null || pipeline.shouldRenderSun();
    }

    /** MixinSkyRenderer_Phases: {@code renderMoon} HEAD; false cancels. */
    public static boolean beginMoon() {
        phase(WorldRenderingPhase.MOON);
        WorldRenderingPipeline pipeline = pipeline();
        return pipeline == null || pipeline.shouldRenderMoon();
    }

    /** MixinSkyRenderer_Phases: tilts the sun's path. */
    public static void tiltSunPath(PoseStack poseStack) {
        WorldRenderingPipeline pipeline = pipeline();
        if (pipeline != null && pipeline.getSunPathRotation() != 0.0F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(pipeline.getSunPathRotation()));
        }
    }

    /** MixinSkyRenderer: no sunrise/sunset under blindness or in a fluid (only with a pack). */
    public static boolean renderSunrise() {
        phase(WorldRenderingPhase.SUNSET);
        if (!packInUse()) {
            return true;
        }
        Entity cameraEntity = Minecraft.getInstance().getCameraEntity();
        if (cameraEntity instanceof LivingEntity living && living.hasEffect(MobEffects.BLINDNESS)) {
            return false;
        }
        return Minecraft.getInstance().gameRenderer.getMainCamera().getFluidInCamera() == FogType.NONE;
    }

    /** MixinClientLevelData_DisableVoidPlane (only with a pack). */
    public static boolean hideHorizon() {
        return packInUse() && Minecraft.getInstance().gameRenderer.getMainCamera().getFluidInCamera() != FogType.NONE;
    }

    /** MixinOptions_CloudsOverride. */
    public static CloudStatus cloudStatus(CloudStatus original, int renderDistance) {
        WorldRenderingPipeline pipeline = pipeline();
        if (pipeline == null || renderDistance < 4) {
            return original;
        }
        CloudSetting setting = pipeline.getCloudSetting();
        return switch (setting) {
            case OFF -> CloudStatus.OFF;
            case FAST -> CloudStatus.FAST;
            case FANCY -> CloudStatus.FANCY;
            default -> original;
        };
    }

    // ------------------------------------------------------------------ other renderers

    /** MixinWeatherEffectRenderer: weather writes depth for packs that ask for it. */
    public static boolean weatherWritesDepth(boolean useShaderTransparency) {
        WorldRenderingPipeline pipeline = pipeline();
        return useShaderTransparency || (pipeline != null && pipeline.shouldWriteRainAndSnowToDepthBuffer());
    }

    /** MixinScreenEffectRenderer. */
    public static boolean underwaterOverlay(boolean original) {
        WorldRenderingPipeline pipeline = pipeline();
        return original && (pipeline == null || pipeline.shouldRenderUnderwaterOverlay());
    }

    /** MixinGui: vignette. */
    public static boolean renderVignette() {
        WorldRenderingPipeline pipeline = pipeline();
        return pipeline == null || pipeline.shouldRenderVignette();
    }

    /** MixinFogRenderer: {@code setupFog} RETURN. */
    public static Vector4f captureFog(Vector4f color, Camera camera) {
        if (camera.getFluidInCamera() == FogType.WATER) {
            float density = 0.05F;
            if (camera.entity() instanceof LocalPlayer localPlayer) {
                density -= localPlayer.getWaterVision() * localPlayer.getWaterVision() * 0.03F;
                if (localPlayer.level().getBiome(localPlayer.blockPosition()).is(BiomeTags.HAS_RUINED_PORTAL_SWAMP)) {
                    density += 0.005F;
                }
            }
            CapturedRenderingState.INSTANCE.setFogDensity(density);
        } else {
            CapturedRenderingState.INSTANCE.setFogDensity(-1.0F);
        }
        CapturedRenderingState.INSTANCE.setFogColor(color.x, color.y, color.z);
        return color;
    }

    /** MixinLightmapRenderStateExtractor (1.21.11: LightTexture.updateLightTexture). */
    public static void darkness(float value) {
        CapturedRenderingState.INSTANCE.setDarknessLightFactor(value);
    }

    /** MixinEntityRenderDispatcher: packs with a shadow map draw entity shadows themselves. */
    public static boolean vanillaEntityShadows() {
        WorldRenderingPipeline pipeline = pipeline();
        return pipeline == null || !pipeline.shouldDisableVanillaEntityShadows();
    }

    /** MixinDisableFabulousGraphics: {@code LevelRenderer.allChanged} / {@code onResourceManagerReload} HEAD. */
    public static void disableFabulous() {
        // Only with a pack chosen: shaders are "enabled" by default even when no pack is set.
        if (Iris.getIrisConfig() == null || !Iris.getIrisConfig().areShadersEnabled() || Iris.getIrisConfig().getShaderPackName().isEmpty()) {
            return;
        }
        net.minecraft.client.Options options = Minecraft.getInstance().options;
        if (options.improvedTransparency().get()) {
            options.improvedTransparency().set(false);
            options.graphicsPreset().set(net.minecraft.client.GraphicsPreset.CUSTOM);
        }
    }

    // ------------------------------------------------------------------ Blaze3D (MixinGlCommandEncoder)

    /** {@code GlCommandEncoder.createRenderPass} HEAD. */
    public static void createRenderPass(GpuTextureView colorTexture) {
        WorldRenderingPipeline pipeline = pipeline();
        if (pipeline != null) {
            pipeline.getRenderTargetStateListener().setIsMainBound(colorTexture.texture() == Minecraft.getInstance().getMainRenderTarget().getColorTexture());
        }
    }

    /** {@code GlCommandEncoder.trySetup} HEAD. */
    public static void beforeSetup(GlRenderPass renderPass) {
        GbufferProgramBinder.beforeSetup(renderPass);
    }

    /** {@code GlCommandEncoder.trySetup} RETURN. */
    public static boolean afterSetup(GlRenderPass renderPass, boolean result) {
        IrisRenderSystem.invalidateSamplerBindings();
        return result && GbufferProgramBinder.afterSetup(renderPass);
    }

    /** {@code GlCommandEncoder.drawFromBuffers}: meshes built with an extended format. */
    public static VertexFormat meshFormat(VertexFormat format) {
        VertexFormat meshFormat = ImmediateState.meshFormatOverride;
        return meshFormat != null ? meshFormat : format;
    }

    /** {@code GlCommandEncoder.drawFromBuffers}: tessellation. */
    public static int drawMode(int mode) {
        return ImmediateState.usingTessellation && mode == GL40C.GL_TRIANGLES ? GL40C.GL_PATCHES : mode;
    }

    // ---- shader pack language entries (was MixinClientLanguage) ---------------------------------

    /** Language codes of the last {@code ClientLanguage.loadFrom}, primary language first, en_us last. */
    private static final java.util.List<String> LANGUAGE_CODES = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Start of {@code ClientLanguage.loadFrom}. */
    public static void languageCodes(java.util.List<String> definitions) {
        java.util.List<String> codes = new java.util.ArrayList<>(definitions);
        java.util.Collections.reverse(codes); // Minecraft lists English first, then the chosen language
        LANGUAGE_CODES.clear();
        LANGUAGE_CODES.addAll(codes);
    }

    /**
     * The loaded shader pack's own text for {@code key} ({@code shaders/lang/*.lang}: option names and
     * descriptions), in the game's language or else English. Only asked for keys Minecraft does not have,
     * so packs never override the game's translations. {@code null} without a pack.
     */
    public static @Nullable String languageOverride(String key) {
        net.irisshaders.iris.shaderpack.ShaderPack pack = net.irisshaders.iris.Iris.getCurrentPack().orElse(null);
        if (pack == null) return null;
        net.irisshaders.iris.shaderpack.LanguageMap map = pack.getLanguageMap();
        for (String code : LANGUAGE_CODES) {
            java.util.Map<String, String> translations = map.getTranslations(code);
            if (translations != null) {
                String translation = translations.get(key);
                if (translation != null) return translation;
            }
        }
        return null;
    }
}

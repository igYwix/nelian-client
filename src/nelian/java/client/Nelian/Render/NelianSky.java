package client.Nelian.Render;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.TimeChanger;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Time Changer "Advanced" skies (mod 16), port of the 1.8.9 {@code Render/SkyRenderer}: nine
 * procedural skies from one fragment shader ({@code shaders/core/nelian_sky.fsh}, the 1.8.9
 * {@code sky.frag} body). In the world it replaces vanilla's sky pass ({@code LevelRenderer.addSkyPass});
 * the settings page shows a live preview rendered into its own texture.
 * Style data (names, default colours, per-style saves) stays in {@link SkyStyles}.
 */
public final class NelianSky {
    private static final RenderPipeline WORLD = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("minecraft", "pipeline/nelian_sky"))
            .withVertexShader("core/nelian_sky")
            .withFragmentShader("core/nelian_sky")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("NelianSky", UniformType.UNIFORM_BUFFER)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(DefaultVertexFormat.POSITION, VertexFormat.Mode.TRIANGLES)
            .build();
    private static final RenderPipeline PREVIEW = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("minecraft", "pipeline/nelian_sky_preview"))
            .withVertexShader("core/nelian_sky_preview")
            .withFragmentShader("core/nelian_sky")
            .withUniform("NelianSky", UniformType.UNIFORM_BUFFER)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
            .build();
    private static final int UBO_SIZE = 7 * 16;
    private static final Identifier PREVIEW_TEX = Identifier.fromNamespaceAndPath("minecraft", "nelian/sky_preview");

    private static MappableRingBuffer worldUbo, previewUbo;
    private static GpuBuffer cube;
    private static PreviewTexture preview;
    private static boolean failed, previewFailed;
    private static double animPhase, previewPhase;
    private static long lastNanos, previewLast;

    private NelianSky() { }

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return !failed && Nelianoptions.timeChangerEnabled && Nelianoptions.timeChangerAdvanced
                && mc.level != null && mc.level.dimensionType().skybox() == net.minecraft.world.level.dimension.DimensionType.Skybox.OVERWORLD;
    }

    // ------------------------------------------------------------------ world

    /** In the sky pass, instead of vanilla's disc, sunrise, sun, moon and stars. Returns false to draw vanilla. */
    public static boolean renderWorld() {
        if (!active()) return false;
        try {
            long now = System.nanoTime();
            double dt = lastNanos == 0L ? 0.0 : Math.min(0.1, (now - lastNanos) / 1.0E9);
            lastNanos = now;
            animPhase += dt * (Nelianoptions.skyCycleSpeed / 100.0);
            GpuDevice device = RenderSystem.getDevice();
            if (cube == null) cube = device.createBuffer(() -> "Nelian sky cube", GpuBuffer.USAGE_VERTEX, cubeVertices(15.0F));
            if (worldUbo == null) worldUbo = new MappableRingBuffer(() -> "Nelian sky UBO", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, UBO_SIZE);
            worldUbo.rotate();
            write(worldUbo.currentBuffer(), (float) animPhase, sunDirection(TimeChanger.apply(0L)), 1.0F);
            var transforms = RenderSystem.getDynamicUniforms()
                    .writeTransform(RenderSystem.getModelViewMatrix(), new Vector4f(1.0F, 1.0F, 1.0F, 1.0F), new Vector3f(), new Matrix4f());
            var target = Minecraft.getInstance().getMainRenderTarget();
            try (RenderPass pass = device.createCommandEncoder().createRenderPass(() -> "Nelian sky", target.getColorTextureView(), OptionalInt.empty())) {
                pass.setPipeline(WORLD);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.setUniform("NelianSky", worldUbo.currentBuffer());
                pass.setVertexBuffer(0, cube);
                pass.draw(0, 36);
            }
            return true;
        } catch (Throwable t) {
            failed = true;
            t.printStackTrace();
            return false;
        }
    }

    /** Fog colour matching the sky's horizon (1.8.9 {@code SkyRenderer.fogColor}); null when the sky is off. */
    public static float[] fogColor() {
        if (!active()) return null;
        float sunY = sunDirection(TimeChanger.apply(0L))[1];
        float day = smooth(-0.15F, 0.25F, sunY);
        float k = 0.35F + 0.65F * day;
        if (Nelianoptions.skyStyle == 4) k *= 1.0F - 0.35F * Nelianoptions.skyParamA / 100.0F;
        if (Nelianoptions.skyStyle == 7) k *= 1.0F - 0.6F * Nelianoptions.skyParamB / 100.0F;
        int c = Nelianoptions.skyHorizon;
        return new float[] {((c >> 16) & 255) / 255.0F * k, ((c >> 8) & 255) / 255.0F * k, (c & 255) / 255.0F * k};
    }

    // ------------------------------------------------------------------ settings preview

    private static final class PreviewTexture extends AbstractTexture {
        final int w, h;

        PreviewTexture(int w, int h) {
            this.w = w;
            this.h = h;
            GpuDevice device = RenderSystem.getDevice();
            this.texture = device.createTexture(() -> "Nelian sky preview", GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
                    TextureFormat.RGBA8, w, h, 1, 1);
            this.textureView = device.createTextureView(this.texture);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    /** Draws the live preview at (x, y, w, h); {@code pixelScale} = screen pixels per GUI unit. */
    public static void drawPreview(GuiGraphics g, int x, int y, int w, int h, float pixelScale) {
        if (previewFailed || !renderPreview(Math.max(16, Math.round(w * pixelScale)), Math.max(16, Math.round(h * pixelScale)), (float) w / h)) {
            g.fill(x, y, x + w, y + h, 0xFF000000 | Nelianoptions.skyZenith);
            return;
        }
        g.blit(RenderPipelines.GUI_TEXTURED, PREVIEW_TEX, x, y, 0.0F, preview.h, w, h, preview.w, -preview.h, preview.w, preview.h);
    }

    private static boolean renderPreview(int pw, int ph, float aspect) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (preview == null || preview.w != pw || preview.h != ph) {
                preview = new PreviewTexture(pw, ph);
                mc.getTextureManager().register(PREVIEW_TEX, preview);
            }
            long now = System.nanoTime();
            double dt = previewLast == 0L ? 0.0 : Math.min(0.1, (now - previewLast) / 1.0E9);
            previewLast = now;
            previewPhase += dt * (Nelianoptions.skyCycleSpeed / 100.0);
            GpuDevice device = RenderSystem.getDevice();
            if (previewUbo == null) previewUbo = new MappableRingBuffer(() -> "Nelian sky preview UBO", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, UBO_SIZE);
            previewUbo.rotate();
            write(previewUbo.currentBuffer(), (float) previewPhase, sunDirection(Nelianoptions.timeChangerTime), aspect);
            try (RenderPass pass = device.createCommandEncoder().createRenderPass(() -> "Nelian sky preview", preview.getTextureView(), OptionalInt.empty())) {
                pass.setPipeline(PREVIEW);
                pass.setUniform("NelianSky", previewUbo.currentBuffer());
                pass.draw(0, 3);
            }
            return true;
        } catch (Throwable t) {
            previewFailed = true;
            t.printStackTrace();
            return false;
        }
    }

    // ------------------------------------------------------------------ shared

    private static void write(GpuBuffer buffer, float time, float[] sun, float aspect) {
        try (GpuBuffer.MappedView view = RenderSystem.getDevice().createCommandEncoder().mapBuffer(buffer, false, true)) {
            Std140Builder.intoBuffer(view.data())
                    .putVec4(sun[0], sun[1], sun[2], time)
                    .putVec4(rgb(Nelianoptions.skyZenith))
                    .putVec4(rgb(Nelianoptions.skyHorizon))
                    .putVec4(rgb(Nelianoptions.skySun))
                    .putVec4(rgb(Nelianoptions.skyAurora))
                    .putVec4(Nelianoptions.skyParamA / 100.0F, Nelianoptions.skyParamB / 100.0F, Nelianoptions.skyParamC / 100.0F, Nelianoptions.skyStyle)
                    .putVec4(aspect, 0.0F, 0.0F, 0.0F);
        }
    }

    private static Vector4f rgb(int c) {
        return new Vector4f(((c >> 16) & 255) / 255.0F, ((c >> 8) & 255) / 255.0F, (c & 255) / 255.0F, 1.0F);
    }

    /** Same sun path as 1.8.9 (tilted 0.2 towards +z). */
    private static float[] sunDirection(double ticks) {
        double a = ((((ticks - 6000.0) % 24000.0) + 24000.0) % 24000.0) / 24000.0;
        double angle = a * Math.PI * 2.0;
        float x = (float) -Math.sin(angle), y = (float) Math.cos(angle), z = 0.2F;
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[] {x / len, y / len, z / len};
    }

    private static float smooth(float e0, float e1, float x) {
        float t = Math.max(0.0F, Math.min(1.0F, (x - e0) / (e1 - e0)));
        return t * t * (3.0F - 2.0F * t);
    }

    private static ByteBuffer cubeVertices(float s) {
        float[][] c = {{-s, -s, -s}, {s, -s, -s}, {s, s, -s}, {-s, s, -s}, {-s, -s, s}, {s, -s, s}, {s, s, s}, {-s, s, s}};
        int[][] faces = {{0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7}, {1, 5, 6, 2}, {3, 2, 6, 7}, {4, 5, 1, 0}};
        ByteBuffer buf = ByteBuffer.allocateDirect(36 * 12).order(ByteOrder.nativeOrder());
        for (int[] f : faces) {
            int[] order = {f[0], f[1], f[2], f[2], f[3], f[0]};
            for (int i : order) buf.putFloat(c[i][0]).putFloat(c[i][1]).putFloat(c[i][2]);
        }
        buf.flip();
        return buf;
    }
}

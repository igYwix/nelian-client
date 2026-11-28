package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Motion Blur (mod 17), same strength curve as 1.8.9: after the world is drawn (before the HUD) the
 * previous blurred frame is blended over the new one, then the result is kept for the next frame.
 * Called from {@code GameRenderer.render}. Shader: {@code shaders/core/nelian_motion_blur.fsh}.
 */
public final class MotionBlur {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("minecraft", "pipeline/nelian_motion_blur"))
            .withVertexShader("core/screenquad")
            .withFragmentShader("core/nelian_motion_blur")
            .withSampler("InSampler")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withColorWrite(true, false)
            .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
            .build();

    private static GpuTexture history;
    private static GpuTextureView historyView;
    private static int hw, hh;
    private static boolean fresh = true, failed;
    private static long lastNano = System.nanoTime();

    private MotionBlur() { }

    public static void apply() {
        Minecraft mc = Minecraft.getInstance();
        if (failed || !Nelianoptions.motionBlurEnabled || mc.level == null) {
            fresh = true;
            return;
        }
        try {
            RenderTarget main = mc.getMainRenderTarget();
            GpuTexture color = main.getColorTexture();
            if (color == null) return;
            int w = main.width, h = main.height;
            GpuDevice device = RenderSystem.getDevice();
            if (history == null || hw != w || hh != h) {
                if (historyView != null) historyView.close();
                if (history != null) history.close();
                history = device.createTexture(() -> "Nelian motion blur", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                        TextureFormat.RGBA8, w, h, 1, 1);
                historyView = device.createTextureView(history);
                hw = w;
                hh = h;
                fresh = true;
            }
            long now = System.nanoTime();
            float dt = Math.max(0.0005F, Math.min((now - lastNano) / 1.0E9F, 0.1F));
            lastNano = now;
            CommandEncoder encoder = device.createCommandEncoder();
            if (!fresh) {
                float strength = Nelianoptions.motionBlurStrength / 100.0F;
                float alpha = Math.min((float) Math.pow(strength, dt * 60.0), 0.88F);
                var slice = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(), new Vector4f(1.0F, 1.0F, 1.0F, alpha), new Vector3f(), new Matrix4f());
                try (RenderPass pass = encoder.createRenderPass(() -> "Nelian motion blur", main.getColorTextureView(), OptionalInt.empty())) {
                    pass.setPipeline(PIPELINE);
                    RenderSystem.bindDefaultUniforms(pass);
                    pass.setUniform("DynamicTransforms", slice);
                    pass.bindTexture("InSampler", historyView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
                    pass.draw(0, 3);
                }
            }
            encoder.copyTextureToTexture(color, history, 0, 0, 0, 0, 0, w, h);
            fresh = false;
        } catch (Throwable t) {
            failed = true;
            t.printStackTrace();
        }
    }
}

package client.Nelian.hud;

import client.Nelian.Nelianoptions;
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
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Blurred copy of the game frame behind the Glass HUD, the 1.21 counterpart of the 1.8.9
 * {@code LiquidGlass.captureBackdrop()}. Right after the world is drawn (before the HUD, from
 * {@code GameRenderer.render}) the frame is blurred with two down and one up dual-Kawase steps into
 * a quarter resolution texture (three small passes, ~0.2 ms); {@link #draw} lays the matching part of it under a rounded HUD surface.
 * Only done while Glass HUD is on and a surface asked for it in the previous frame. Shader:
 * {@code shaders/core/nelian_kawase.fsh}.
 */
public final class HudBackdrop {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("minecraft", "nelian/hud_backdrop");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("minecraft", "pipeline/nelian_kawase"))
            .withVertexShader("core/screenquad")
            .withFragmentShader("core/nelian_kawase")
            .withSampler("InSampler")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withoutBlend()
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withColorWrite(true, true)
            .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
            .build();

    /** levels[0] = quarter size (also the result), [1] eighth. */
    private static final Level[] levels = new Level[2];
    private static int fw, fh;
    private static boolean wanted = true, ready, failed;
    /** Set while drawing previews inside screens, where the game frame is not what the surface sits on. */
    public static boolean suppressed;

    private HudBackdrop() { }

    private static final class Level extends AbstractTexture {
        final int w, h;

        Level(GpuDevice device, int w, int h) {
            this.w = w;
            this.h = h;
            this.texture = device.createTexture(() -> "Nelian HUD backdrop " + w + "x" + h,
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, w, h, 1, 1);
            this.textureView = device.createTextureView(this.texture);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    /** Called by GameRenderer after the world is drawn, before the GUI. */
    public static void capture() {
        boolean need = wanted;
        wanted = false;
        ready = false;
        Minecraft mc = Minecraft.getInstance();
        if (failed || !need || !Nelianoptions.hudGlassEnabled || mc.level == null) return;
        try {
            RenderTarget main = mc.getMainRenderTarget();
            GpuTextureView src = main.getColorTextureView();
            if (src == null) return;
            GpuDevice device = RenderSystem.getDevice();
            if (levels[0] == null || fw != main.width || fh != main.height) {
                fw = main.width;
                fh = main.height;
                for (int i = 0; i < levels.length; i++) {
                    Level old = levels[i];
                    levels[i] = new Level(device, Math.max(1, fw >> (i + 2)), Math.max(1, fh >> (i + 2)));
                    if (i == 0) mc.getTextureManager().register(ID, levels[0]); // closes the previous one
                    else if (old != null) old.close();
                }
            }
            CommandEncoder encoder = device.createCommandEncoder();
            // 4x down in one step: diagonal taps 1.5 texels out, each a bilinear 2x2 average
            pass(encoder, src, fw / 1.5F, fh / 1.5F, levels[0]);
            pass(encoder, levels[0].getTextureView(), levels[0].w, levels[0].h, levels[1]);
            pass(encoder, levels[1].getTextureView(), levels[1].w, levels[1].h, levels[0]);
            ready = true;
        } catch (Throwable t) {
            failed = true;
            t.printStackTrace();
        }
    }

    /** sw/sh: source size in tap units (tap distance = 1 / sw in UV). */
    private static void pass(CommandEncoder encoder, GpuTextureView src, float sw, float sh, Level dst) {
        var slice = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(), new Vector4f(1.0F, 1.0F, 1.0F, 1.0F),
                new Vector3f(1.0F / sw, 1.0F / sh, 0.0F), new Matrix4f());
        try (RenderPass pass = encoder.createRenderPass(() -> "Nelian HUD backdrop", dst.getTextureView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", slice);
            pass.bindTexture("InSampler", src, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(0, 3);
        }
    }

    /**
     * Draws the blurred frame inside a rounded rectangle (local GUI coordinates of the current pose,
     * which may be translated and scaled but not rotated). Corners are cut per screen pixel row; the
     * tinted fill drawn over it softens them. Returns false when there is no backdrop this frame.
     */
    public static boolean draw(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
        wanted = true;
        if (!ready || suppressed || (color >>> 24) == 0) return false;
        Matrix3x2f m = g.pose();
        float gs = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
        float ppu = m.m00 * gs; // screen pixels per local unit
        if (ppu <= 0.0F) return false;
        int x0 = Math.round(x * ppu), y0 = Math.round(y * ppu);
        int x1 = Math.round((x + w) * ppu), y1 = Math.round((y + h) * ppu);
        if (x1 <= x0 || y1 <= y0) return false;
        float ox = m.m20 * gs, oy = m.m21 * gs; // screen pixel of the local origin
        int R = Math.max(0, Math.min(Math.round(r * ppu), Math.min(x1 - x0, y1 - y0) / 2));
        g.pose().pushMatrix();
        g.pose().scale(1.0F / ppu, 1.0F / ppu);
        for (int row = 0; row < R; row++) {
            float dy = R - (row + 0.5F);
            int inset = Math.round(R - (float) Math.sqrt(Math.max(0.0F, R * R - dy * dy)));
            strip(g, x0 + inset, y0 + row, x1 - inset, y0 + row + 1, ox, oy, color);
            strip(g, x0 + inset, y1 - row - 1, x1 - inset, y1 - row, ox, oy, color);
        }
        strip(g, x0, y0 + R, x1, y1 - R, ox, oy, color);
        g.pose().popMatrix();
        return true;
    }

    private static void strip(GuiGraphics g, int x0, int y0, int x1, int y1, float ox, float oy, int color) {
        if (x1 <= x0 || y1 <= y0) return;
        float sx = ox + x0, sy = oy + y0;
        // the texture is stored bottom-up: v starts at the strip's top and runs down (negative span)
        g.blit(RenderPipelines.GUI_TEXTURED, ID, x0, y0, sx, fh - sy, x1 - x0, y1 - y0, x1 - x0, -(y1 - y0), fw, fh, color);
    }
}

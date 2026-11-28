package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Crosshair mod (id 1), same shapes and options as 1.8.9: lines with gap/length/thickness and an
 * optional dot, or a 21x21 custom pixel grid. "Vanilla blending" inverts the colors behind it like
 * the vanilla crosshair (GUI_INVERT pipeline).
 */
public final class CrosshairRenderer {
    private CrosshairRenderer() { }

    /** Called from {@code Gui.renderCrosshair}. Returns true when Nelian drew the crosshair. */
    public static boolean render(GuiGraphics g) {
        if (!Nelianoptions.crosshairEnabled) return false;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        int color;
        if (Nelianoptions.crosshairRainbow) {
            float hue = (System.currentTimeMillis() % 3600L) / 3600.0F;
            color = ((Nelianoptions.crosshairAlpha & 255) << 24) | (java.awt.Color.HSBtoRGB(hue, 1.0F, 1.0F) & 0xFFFFFF);
        } else {
            color = Nelianoptions.getCrosshairARGB();
        }
        RenderPipeline pipe = Nelianoptions.crosshairVanillaBlending ? RenderPipelines.GUI_INVERT : RenderPipelines.GUI;
        String pixels = Nelianoptions.crosshairCustomPixels;
        if (Nelianoptions.crosshairCustom || (pixels != null && pixels.indexOf('1') >= 0)) {
            renderCustom(g, pipe, cx, cy, pixels, color);
        } else {
            renderLines(g, pipe, cx, cy, Nelianoptions.crosshairGap, Nelianoptions.crosshairLength,
                    Nelianoptions.crosshairThickness, Nelianoptions.crosshairDot, color);
        }
        return true;
    }

    public static void renderCustom(GuiGraphics g, RenderPipeline pipe, int cx, int cy, String pixels, int color) {
        if (pixels == null || pixels.length() != 441) return;
        for (int i = 0; i < pixels.length(); i++) {
            if (pixels.charAt(i) != '1') continue;
            int x = i % 21 - 10, y = i / 21 - 10;
            g.fill(pipe, cx + x, cy + y, cx + x + 1, cy + y + 1, color);
        }
    }

    public static void renderLines(GuiGraphics g, RenderPipeline pipe, int cx, int cy, int gap, int len, int thicknessSetting, boolean dot, int color) {
        int thick = thicknessSetting <= 0 ? 1 : Math.max(1, (thicknessSetting / 2) * 2);
        int near = thick / 2, far = thick - near;
        g.fill(pipe, cx - near - gap - len, cy - near, cx - near - gap, cy + far, color);
        g.fill(pipe, cx + far + gap, cy - near, cx + far + gap + len, cy + far, color);
        g.fill(pipe, cx - near, cy - near - gap - len, cx + far, cy - near - gap, color);
        g.fill(pipe, cx - near, cy + far + gap, cx + far, cy + far + gap + len, color);
        if (dot) g.fill(pipe, cx - near, cy - near, cx + far, cy + far, color);
    }
}

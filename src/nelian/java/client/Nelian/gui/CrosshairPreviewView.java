package client.Nelian.gui;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

/**
 * Real Minecraft picture behind the crosshair preview, like the 1.8.9 class.
 * <ul>
 *   <li>World: the centre of the game frame, copied right after the world is drawn and before the
 *   HUD ({@code GameRenderer.render}), at the preview's pixel size, so the crosshair sits on exactly
 *   what it would sit on in game.</li>
 *   <li>Panorama: the title panorama's side faces as a slowly turning strip (also used when no
 *   world is loaded).</li>
 * </ul>
 */
public final class CrosshairPreviewView {
    private static final Identifier WORLD = Identifier.fromNamespaceAndPath("minecraft", "nelian/crosshair_world");
    private static final Identifier[] FACES = new Identifier[4];
    static {
        for (int i = 0; i < 4; i++) FACES[i] = Identifier.withDefaultNamespace("textures/gui/title/background/panorama_" + i + ".png");
    }

    private static int boxW = 300, boxH = 170;
    private static WorldTexture world;
    private static boolean worldFresh, worldThisFrame, worldFailed;
    private static float panoYaw;

    private CrosshairPreviewView() { }

    /** Texture holding the copied frame region. */
    private static final class WorldTexture extends AbstractTexture {
        final int w, h;

        WorldTexture(int w, int h) {
            this.w = w;
            this.h = h;
            GpuDevice device = RenderSystem.getDevice();
            this.texture = device.createTexture(() -> "Nelian crosshair preview", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    TextureFormat.RGBA8, w, h, 1, 1);
            this.textureView = device.createTextureView(this.texture);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    public static void setBox(int w, int h) {
        boxW = w;
        boxH = h;
    }

    private static int[] pixelSize(Minecraft mc, RenderTarget target) {
        float fit = mc.screen instanceof FittedScreen f ? f.fit() : 1.0F;
        int sf = mc.getWindow().getGuiScale();
        int w = Math.max(16, Math.min(target.width, Math.round(boxW * fit * sf)));
        int h = Math.max(16, Math.min(target.height, Math.round(boxH * fit * sf)));
        return new int[] {w, h};
    }

    /** Called by GameRenderer after the world is drawn, before the GUI. */
    public static void captureWorld() {
        Minecraft mc = Minecraft.getInstance();
        if (worldFailed || !(mc.screen instanceof GuiCrosshairSettings) || mc.level == null) return;
        try {
            RenderTarget target = mc.getMainRenderTarget();
            GpuTexture src = target.getColorTexture();
            if (src == null) return;
            int[] size = pixelSize(mc, target);
            int w = size[0], h = size[1];
            if (world == null || world.w != w || world.h != h) {
                world = new WorldTexture(w, h);
                mc.getTextureManager().register(WORLD, world);
            }
            RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(src, world.getTexture(), 0, 0, 0,
                    (target.width - w) / 2, (target.height - h) / 2, w, h);
            worldFresh = true;
        } catch (Throwable t) {
            worldFailed = true;
            t.printStackTrace();
        }
    }

    /** Called once per frame by the settings screen before drawing. */
    public static void newFrame(float dt, float speed) {
        worldThisFrame = worldFresh;
        worldFresh = false;
        panoYaw += dt * speed;
    }

    public static boolean hasWorld() {
        return !worldFailed && Minecraft.getInstance().level != null && world != null && worldThisFrame;
    }

    /** The copied frame region (stored bottom-up, so drawn with v flipped). */
    public static void drawWorld(GuiGraphics g, int x, int y, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, WORLD, x, y, 0.0F, world.h, w, h, world.w, -world.h, world.w, world.h);
    }

    /** Panorama strip: faces 0..3 side by side, scrolling slowly (one face = 90 degrees). */
    public static void drawPanorama(GuiGraphics g, int x, int y, int w, int h) {
        int face = Math.round(h * 1.15F);
        float offset = (panoYaw / 90.0F) * face;
        int total = face * 4;
        float start = offset % total;
        int faceY = y + (h - face) / 2;
        g.enableScissor(x, y, x + w, y + h);
        for (int i = -1; i < 6; i++) {
            int fx = Math.round(x + i * face - start);
            if (fx + face < x || fx > x + w) continue;
            g.blit(RenderPipelines.GUI_TEXTURED, FACES[Math.floorMod(i, 4)], fx, faceY, 0.0F, 0.0F, face, face, face, face);
        }
        g.disableScissor();
    }
}

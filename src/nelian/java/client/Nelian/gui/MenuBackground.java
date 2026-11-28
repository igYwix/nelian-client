package client.Nelian.gui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * The 1.8.9 {@code GlobalMenuBackground} look on top of 1.21's own blurred panorama: a dark wash
 * (lighter at the top) and a soft vignette, so white text stays readable on bright panoramas.
 * The screen draws vanilla's panorama and blur in {@code renderBackground}; this goes on top.
 */
public final class MenuBackground {
    private static final int WASH = 0x0A0C11;
    private static final float WASH_TOP = 0.55F, WASH_BOTTOM = 0.72F;
    private static final Identifier VIGNETTE = Identifier.fromNamespaceAndPath("minecraft", "nelian/vignette");
    private static boolean vignetteReady;

    private MenuBackground() { }

    public static void draw(GuiGraphics g, int width, int height, float alpha) {
        int top = Math.round(WASH_TOP * 255 * alpha) << 24 | WASH;
        int bottom = Math.round(WASH_BOTTOM * 255 * alpha) << 24 | WASH;
        g.fillGradient(0, 0, width, height, top, bottom);
        ensureVignette();
        g.blit(RenderPipelines.GUI_TEXTURED, VIGNETTE, 0, 0, 0.0F, 0.0F, width, height, 128, 128, 128, 128,
                Draw.alpha(0xFFFFFFFF, alpha));
    }

    /**
     * Vanilla's menu background texture, replaced for every screen ({@code Screen.renderMenuBackground}):
     * on the title side the wash + vignette over the blurred panorama, in game the dark gradient the
     * 1.8.9 menus use. Returns true when drawn (vanilla skips its texture).
     */
    public static boolean drawFor(GuiGraphics g, boolean inWorld, int x, int y, int w, int h) {
        if (inWorld) {
            g.fillGradient(x, y, x + w, y + h, 0xC0101010, 0xD0101010);
        } else if (x == 0 && y == 0) {
            draw(g, w, h, 1.0F);
        } else {
            g.fill(x, y, x + w, y + h, 0x30000000);
        }
        return true;
    }

    private static final net.minecraft.resources.Identifier LOADING_ART =
            net.minecraft.resources.Identifier.withDefaultNamespace("textures/nelian/loading_background.png");
    private static final int ART_W = 1431, ART_H = 814;

    /**
     * Custom Loading Art (mod 9): the 1.8.9 loading artwork behind the loading screens (world
     * loading, connecting, saving, progress) when no world is open. Scaled to cover the screen.
     */
    public static boolean loadingArt(net.minecraft.client.gui.screens.Screen screen, GuiGraphics g) {
        if (!client.Nelian.Nelianoptions.IsCustomLoadingArtEnabled || net.minecraft.client.Minecraft.getInstance().level != null) return false;
        if (!(screen instanceof net.minecraft.client.gui.screens.LevelLoadingScreen
                || screen instanceof net.minecraft.client.gui.screens.ConnectScreen
                || screen instanceof net.minecraft.client.gui.screens.ProgressScreen
                || screen instanceof net.minecraft.client.gui.screens.GenericMessageScreen
                || screen instanceof net.minecraft.client.gui.screens.GenericWaitingScreen)) return false;
        int w = screen.width, h = screen.height;
        float s = Math.max(w / (float) ART_W, h / (float) ART_H);
        int dw = Math.round(ART_W * s), dh = Math.round(ART_H * s);
        g.blit(RenderPipelines.GUI_TEXTURED, LOADING_ART, (w - dw) / 2, (h - dh) / 2, 0.0F, 0.0F, dw, dh, ART_W, ART_H, ART_W, ART_H);
        g.fill(0, 0, w, h, 0x40000000);
        return true;
    }

    /** Same curve as the 1.8.9 vignette texture. */
    private static void ensureVignette() {
        if (vignetteReady) return;
        vignetteReady = true;
        int size = 128;
        NativeImage img = new NativeImage(size, size, false);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float nx = ((x + 0.5F) / size) * 2.0F - 1.0F;
                float ny = ((y + 0.5F) / size) * 2.0F - 1.0F;
                float d = (float) Math.sqrt(nx * nx * 0.85F + ny * ny) / 1.36F;
                float t = Math.max(0.0F, Math.min(1.0F, (d - 0.40F) / 0.60F));
                int a = Math.round(Math.max(0, Math.min(1, t * t * (3.0F - 2.0F * t) * 0.55F)) * 255);
                img.setPixel(x, y, a << 24);
            }
        }
        Minecraft.getInstance().getTextureManager().register(VIGNETTE, new DynamicTexture(() -> "nelian_vignette", img));
    }
}

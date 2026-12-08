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
        if (client.Nelian.Seasonal.winter() && !UiPrefs.reduceMotion()) drawSnow(g, width, height, alpha);
    }

    private static final Identifier SNOW = Identifier.fromNamespaceAndPath("minecraft", "nelian/snow_dot");
    private static boolean snowReady;
    private static GuiGraphics snowFrame;

    /**
     * December: {@link Snowfall} as soft dots over the wash and vignette. A screen can draw this
     * background twice in one frame (its own call plus {@code renderMenuBackground}); the snow only once.
     */
    private static void drawSnow(GuiGraphics g, int width, int height, float alpha) {
        if (g == snowFrame) return;
        snowFrame = g;
        var window = Minecraft.getInstance().getWindow();
        int n = Snowfall.MENU.update(window.getWidth(), window.getHeight());
        if (n == 0) return;
        ensureSnow();
        float sx = width / (float) window.getWidth(), sy = height / (float) window.getHeight();
        float[] x = Snowfall.MENU.x, y = Snowfall.MENU.y, size = Snowfall.MENU.size, a = Snowfall.MENU.alpha;
        for (int i = 0; i < n; i++) {
            float d = size[i];
            g.pose().pushMatrix();
            g.pose().translate((x[i] - d * 0.5F) * sx, (y[i] - d * 0.5F) * sy);
            g.pose().scale(d * sx / 32.0F, d * sy / 32.0F);
            g.blit(RenderPipelines.GUI_TEXTURED, SNOW, 0, 0, 0.0F, 0.0F, 32, 32, 32, 32, Draw.alpha(0xFFFFFFFF, a[i] * alpha));
            g.pose().popMatrix();
        }
    }

    /** Round flake, solid core with a soft edge (same curve as the 1.8.9 texture). */
    private static void ensureSnow() {
        if (snowReady) return;
        snowReady = true;
        int size = 32;
        NativeImage img = new NativeImage(size, size, false);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float nx = ((x + 0.5F) / size) * 2.0F - 1.0F;
                float ny = ((y + 0.5F) / size) * 2.0F - 1.0F;
                float t = Math.max(0.0F, Math.min(1.0F, (1.0F - (float) Math.sqrt(nx * nx + ny * ny)) / 0.55F));
                img.setPixel(x, y, Math.round(t * t * (3.0F - 2.0F * t) * 255) << 24 | 0xFFFFFF);
            }
        }
        // linear: flakes are drawn a few pixels wide and move by fractions of a pixel
        Minecraft.getInstance().getTextureManager().register(SNOW, new DynamicTexture(() -> "nelian_snow_dot", img) {
            {
                this.sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache()
                        .getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR);
            }
        });
    }

    /**
     * Vanilla's menu background texture, replaced for every screen ({@code Screen.renderMenuBackground}):
     * on the title side the wash + vignette over the blurred panorama, in game the dark gradient the
     * 1.8.9 menus use. Returns true when drawn (vanilla skips its texture).
     */
    public static boolean drawFor(GuiGraphics g, boolean inWorld, int x, int y, int w, int h) {
        if (inWorld) {
            g.fillGradient(x, y, x + w, y + h, UiPrefs.dimTop(), UiPrefs.dimBottom()); // Interface tab theme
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

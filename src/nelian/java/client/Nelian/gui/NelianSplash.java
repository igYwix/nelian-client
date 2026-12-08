package client.Nelian.gui;

import client.Nelian.Render.animation.Easing;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * Nelian startup and resource reload screen, port of the 1.8.9 {@code MinecraftSplashRenderer}:
 * the Nelian logo fades in on the dark veil with three pulsing dots under it; it stays at least
 * {@link #MIN_SHOWN_MS}, then the next screen crossfades in and the logo moves into the main
 * menu's logo slot (the menu skips its own logo until then), with the level-up sound.
 *
 * Draws instead of vanilla's {@code LoadingOverlay}; that class still owns the reload, its tick
 * and {@code onFinish}. 1.21 loads resources off the render thread, so the 1.8.9 "frame between
 * reload listeners" trick is not needed. Before resources are loaded the panorama does not exist
 * yet, so the background is the veil colour (the 1.8.9 early splash colour).
 */
public final class NelianSplash {
    // Nelian: like 1.8.9, the splash only stays as long as loading takes; this minimum only lets the
    // logo intro finish when loading is very fast.
    public static final long MIN_SHOWN_MS = 900L;
    private static final long INTRO_MS = 900L;
    private static final long FADE_IN_MS = 300L;
    private static final long CROSSFADE_MS = 450L;
    private static final int VEIL = 0x070810;
    private static final int ACCENT = 0x9D68FF;

    private static final Identifier LOGO = Identifier.fromNamespaceAndPath("minecraft", "textures/nelian/splash_logo.png");
    private static final Identifier LOGO_SOURCE = Identifier.fromNamespaceAndPath("minecraft", "textures/nelian/logo.png");
    /** Cheren in a santa hat, used in December when the jar has it ({@link client.Nelian.Seasonal}). */
    static final Identifier LOGO_XMAS = Identifier.fromNamespaceAndPath("minecraft", "textures/nelian/logo_xmas.png");
    private static final int LOGO_SIZE = 500;

    private static Overlay current;
    private static long shownAt;
    private static boolean soundPlayed;

    private NelianSplash() { }

    /** {@code LoadingOverlay.registerTextures}: the logo must be loadable before the first reload ends. */
    public static void registerTextures(TextureManager textures) {
        textures.registerAndLoad(LOGO, new LogoTexture());
    }

    private static void track(Overlay overlay) {
        if (overlay != current) {
            current = overlay;
            shownAt = Util.getMillis();
            soundPlayed = false;
        }
    }

    /** {@code LoadingOverlay.isReadyToFadeOut}: the splash is shown at least {@link #MIN_SHOWN_MS}. */
    public static boolean minShown(Overlay overlay) {
        track(overlay);
        return Util.getMillis() - shownAt >= MIN_SHOWN_MS;
    }

    /**
     * One frame. {@code fadeOutStart} is set by the overlay's tick once the reload finished.
     * Returns true when the crossfade is over and the overlay can be removed.
     */
    public static boolean render(Overlay overlay, Minecraft mc, GuiGraphics g, boolean fadeIn, long fadeInStart, long fadeOutStart) {
        client.Nelian.StartupTimer.frame();
        track(overlay);
        int w = g.guiWidth(), h = g.guiHeight();
        long now = Util.getMillis();
        long elapsed = now - shownAt;
        float reveal = (float) Easing.EASE_OUT_CUBIC.apply(Mth.clamp(elapsed / (float) INTRO_MS, 0.0F, 1.0F));

        float crossfade = 1.0F; // 1 = splash fully visible, 0 = next screen fully visible
        if (fadeOutStart > -1L) {
            crossfade = 1.0F - Mth.clamp((now - fadeOutStart) / (float) CROSSFADE_MS, 0.0F, 1.0F);
            if (!soundPlayed) {
                soundPlayed = true;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.0F));
            }
        }
        boolean toMenu = mc.screen instanceof NelianMainMenu;

        // background: the next screen under a fading veil, or the veil alone while loading
        if (fadeOutStart > -1L && mc.screen != null) {
            NelianMainMenu.splashOwnsLogo = toMenu && crossfade > 0.0F;
            mc.screen.renderWithTooltipAndSubtitles(g, 0, 0, 0.0F);
            g.nextStratum();
            float veil = (float) Easing.EASE_IN_OUT_CUBIC.apply(crossfade);
            g.fill(0, 0, w, h, Draw.alpha(0xFF000000 | VEIL, veil));
        } else if (fadeIn) {
            float in = fadeInStart > -1L ? Mth.clamp((now - fadeInStart) / (float) FADE_IN_MS, 0.0F, 1.0F) : 0.0F;
            if (mc.screen != null && in < 1.0F) {
                mc.screen.renderWithTooltipAndSubtitles(g, 0, 0, 0.0F);
            } else {
                mc.gui.renderDeferredSubtitles();
            }
            g.nextStratum();
            g.fill(0, 0, w, h, Draw.alpha(0xFF000000 | VEIL, Math.max(0.15F, in)));
            reveal *= in;
        } else {
            RenderSystem.getDevice().createCommandEncoder()
                    .clearColorTexture(mc.getMainRenderTarget().getColorTexture(), 0xFF000000 | VEIL);
        }

        // logo: centred, moves into the main menu's slot during the crossfade
        float logoH = Math.min(94.0F, h * 0.19F) * (0.94F + 0.06F * reveal);
        float logoCenterY = h * 0.5F - (1.0F - reveal) * 8.0F;
        float handoff = toMenu ? (float) Easing.EASE_IN_OUT_CUBIC.apply(1.0F - crossfade) : 0.0F;
        float targetH = NelianMainMenu.MENU_LOGO_H;
        float targetCenterY = NelianMainMenu.menuLogoY(h) + targetH / 2.0F;
        float drawnH = logoH + (targetH - logoH) * handoff;
        float drawnCenterY = logoCenterY + (targetCenterY - logoCenterY) * handoff;
        float logoAlpha = toMenu ? reveal : reveal * crossfade;
        if (logoAlpha > 0.004F) {
            int size = Math.round(drawnH);
            int x = Math.round(w / 2.0F - drawnH / 2.0F);
            int y = Math.round(drawnCenterY - drawnH / 2.0F);
            g.blit(RenderPipelines.GUI_TEXTURED, LOGO, x, y, 0.0F, 0.0F, size, size, LOGO_SIZE, LOGO_SIZE, LOGO_SIZE, LOGO_SIZE,
                    Draw.alpha(0xFFFFFFFF, logoAlpha));
        }

        // loading dots
        float dotsAlpha = reveal * crossfade;
        if (handoff < 1.0F && dotsAlpha > 0.004F) {
            float cx = w / 2.0F, cy = logoCenterY + logoH / 2.0F + 23.0F;
            for (int i = 0; i < 3; i++) {
                float pulse = 0.35F + 0.65F * (0.5F + 0.5F * Mth.sin(elapsed / 190.0F - i * 0.9F));
                float size = 2.5F + pulse * 1.2F;
                Draw.roundRect(g, cx + (i - 1) * 9.0F - size / 2.0F, cy - size / 2.0F, size, size, size / 2.0F,
                        Draw.alpha(0xFF000000 | ACCENT, 0.82F * pulse * dotsAlpha));
            }
        }

        if (crossfade <= 0.0F) {
            NelianMainMenu.splashOwnsLogo = false;
            return true;
        }
        return false;
    }

    /** The logo from the game's own resources, available while the first reload is still running. */
    private static final class LogoTexture extends ReloadableTexture {
        LogoTexture() {
            super(LOGO);
        }

        @Override
        public TextureContents loadContents(ResourceManager resources) throws IOException {
            var pack = Minecraft.getInstance().getVanillaPackResources().asProvider();
            if (client.Nelian.Seasonal.winter()) {
                try (InputStream in = pack.open(LOGO_XMAS)) {
                    return new TextureContents(NativeImage.read(in), new TextureMetadataSection(true, true, MipmapStrategy.MEAN, 0.0F));
                } catch (IOException missing) {
                    // no winter logo in this jar: the normal one
                }
            }
            try (InputStream in = pack.open(LOGO_SOURCE)) {
                return new TextureContents(NativeImage.read(in), new TextureMetadataSection(true, true, MipmapStrategy.MEAN, 0.0F));
            }
        }
    }
}

package net.minecraft.client;

import client.Nelian.Render.RenderUtil;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Nelianinfo;
import client.Nelian.gui.GlobalMenuBackground;
import client.Nelian.gui.GuiMainMenu;
import java.awt.Color;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.MathHelper;
import org.lwjgl.LWJGLException;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Owns the Nelian startup presentation; all methods run on Minecraft's render thread. */
final class MinecraftSplashRenderer {
    // Nelian: the splash only stays as long as loading takes. This minimum (counted from the
    // splash's first frame) just lets the logo intro finish when loading is very fast.
    private static final long SPLASH_DURATION_MS = 900L;
    private static final long CROSSFADE_DURATION_MS = 450L;
    private static final long INTRO_DURATION_MS = 900L;
    private static final Color VEIL = new Color(7, 8, 16);
    private static final Color ACCENT = new Color(157, 104, 255);
    private static final Color WARNING_RED = new Color(255, 74, 68);
    private static final Color[] VEIL_ALPHA = createPalette(VEIL);
    private static final Color[] ACCENT_ALPHA = createPalette(ACCENT);
    private static final Color[] WARNING_ALPHA = createPalette(WARNING_RED);
    private static final Color[] WHITE_ALPHA = createPalette(Color.WHITE);
    private static final int WARMUP_FRAMES = 4;
    private MinecraftSplashRenderer() { }

    static void render(Minecraft minecraft, GuiScreen backgroundScreen) throws LWJGLException {
        render(minecraft, backgroundScreen, true, true, null, true, null);
    }

    static void renderForResourceReload(Minecraft minecraft, GuiScreen targetScreen,
            AtomicBoolean preparationReady, Runnable reloadTask) throws LWJGLException {
        render(minecraft, targetScreen, true, false, preparationReady, false, reloadTask);
    }

    private static void render(Minecraft minecraft, GuiScreen backgroundScreen, boolean showLogo,
            boolean handoffLogo, AtomicBoolean preparationReady, boolean allowBetaWarning,
            Runnable reloadTask) throws LWJGLException {
    	int frames = 0;
    	int warmupFrames = 0;
    	boolean reloadStarted = reloadTask == null;
        ScaledResolution resolution = new ScaledResolution(minecraft);
        int scale = resolution.getScaleFactor();
        int width = resolution.getScaledWidth();
        int height = resolution.getScaledHeight();
        net.minecraft.client.shader.Framebuffer framebuffer = new net.minecraft.client.shader.Framebuffer(width * scale, height * scale, true);
        long start = System.currentTimeMillis();
        Animation intro = new Animation(Easing.EASE_OUT_CUBIC, INTRO_DURATION_MS);
        intro.setValue(0.0D);
        Animation logoHandoff = new Animation(Easing.EASE_IN_OUT_CUBIC, CROSSFADE_DURATION_MS);
        logoHandoff.setValue(0.0D);
        Animation warningSlide = new Animation(Easing.EASE_OUT_CUBIC, 420L);
        warningSlide.setValue(0.0D);
        Mouse.setGrabbed(true);
        float splashPointerX = ThreadLocalRandom.current().nextFloat() * 0.84F + 0.08F;
        float splashPointerY = ThreadLocalRandom.current().nextFloat() * 0.84F + 0.08F;
        boolean cursorReleased = false;
        boolean completed = false;
        boolean showBetaWarning = allowBetaWarning && showLogo && Nelianinfo.isBetaEnvironment();
        boolean betaWarningVisible = false;
        boolean betaWarningAccepted = false;
        long betaWarningStartedAt = -1L;
        long pausedDuration = 0L;
        List<String> betaMessageLines = showBetaWarning
                ? minecraft.fontRendererObj.listFormattedStringToWidth(
                        "This is an UNSTABLE BETA build of Nelian Client (" + Nelianinfo.getAll()
                                + "). Serious bugs, crashes, and lost progress are possible.",
                        Math.max(120, width - 56))
                : java.util.Collections.<String>emptyList();
        long transitionStart = -1L;
        // Scheduled tasks run during the splash; a --server connection can finish meanwhile and
        // change the screen (terrain screen, then in-game). Only restore backgroundScreen if not.
        final GuiScreen screenAtStart = minecraft.currentScreen;
        if (showLogo && backgroundScreen instanceof GuiMainMenu) GuiMainMenu.splashOwnsLogo = true;

        try {
        	while (minecraft.running && !completed) {
        	    // Not before the reload: a --server connection must not join a world before
        	    // models, textures and sounds exist.
        	    if (reloadStarted) minecraft.pumpScheduledTasks();
        	    if (!reloadStarted && frames >= 3) {
        	        reloadStarted = true;
        	        // The reload has to run on this (GL) thread, so it blocks this loop. Loaders
        	        // call SplashPump.tick() between their steps (and while worker threads decode
        	        // and parse), which draws a splash frame at most every 16 ms: the animation
        	        // keeps moving and the OS never marks the window as not responding.
        	        final long reloadStartedAt = System.currentTimeMillis();
        	        final float pointerX = splashPointerX, pointerY = splashPointerY;
        	        reloadFramesFailed = false;
        	        client.Nelian.loading.SplashPump.begin(() -> drawReloadFrame(minecraft, framebuffer, width, height,
        	                scale, intro, pointerX, pointerY, showLogo, System.currentTimeMillis() - reloadStartedAt));
        	        try {
        	            client.Nelian.StartupTimer.mark("splash first frames");
        	            client.Nelian.loading.ReloadWatchdog.begin("resource reload");
        	            reloadTask.run();
        	        } finally {
        	            client.Nelian.loading.SplashPump.end();
        	            client.Nelian.loading.ImagePrefetch.clear();
        	        }
        	        client.Nelian.StartupTimer.mark("resource reload");
        	        client.Nelian.loading.ReloadWatchdog.step("splash after reload (menu warm-up, transition)");
        	    }
        	    frames++;
        	    boolean ready = reloadStarted && (preparationReady == null || preparationReady.get());
        	    long now = System.currentTimeMillis();
                long elapsed = now - start;
                long activeElapsed = elapsed - pausedDuration;
                if (showBetaWarning && !betaWarningVisible && !betaWarningAccepted
                        && activeElapsed >= SPLASH_DURATION_MS
                        && ready) {
                    discardPendingInput();
                    betaWarningVisible = true;
                    betaWarningStartedAt = now;
                    Mouse.setGrabbed(false);
                    cursorReleased = true;
                    Mouse.setCursorPosition(minecraft.displayWidth / 2, minecraft.displayHeight / 2);
                    minecraft.playBetaWarningSound();
                }
                if (betaWarningVisible && now - betaWarningStartedAt >= 250L && hasWarningInput()) {
                    betaWarningVisible = false;
                    betaWarningAccepted = true;
                    pausedDuration += now - betaWarningStartedAt;
                    activeElapsed = elapsed - pausedDuration;
                    Mouse.setGrabbed(true);
                    cursorReleased = false;
                }
                warningSlide.animateTo(betaWarningVisible ? 1.0D : 0.0D);
                if (!betaWarningVisible && transitionStart < 0L && activeElapsed >= SPLASH_DURATION_MS
                        && ready && (backgroundScreen == null || warmupFrames >= WARMUP_FRAMES)) {
                    transitionStart = activeElapsed;
                    client.Nelian.StartupTimer.mark("splash minimum time / warm-up");
                }
                if (transitionStart >= 0L && activeElapsed - transitionStart >= CROSSFADE_DURATION_MS) break;
                intro.animateTo(1.0D);
                if (showLogo && handoffLogo && backgroundScreen != null && transitionStart >= 0L) {
                    logoHandoff.animateTo(1.0D);
                } else {
                    logoHandoff.animateTo(0.0D);
                }

                if (!cursorReleased && transitionStart >= 0L) {
                    cursorReleased = true;
                    Mouse.setGrabbed(false);
                    Mouse.setCursorPosition(minecraft.displayWidth / 2, minecraft.displayHeight / 2);
                    minecraft.playSplashEndSound();
                }

                float crossfade = transitionStart < 0L ? 1.0F
                        : 1.0F - MathHelper.clamp_float((float) (activeElapsed - transitionStart)
                                / CROSSFADE_DURATION_MS, 0.0F, 1.0F);
                framebuffer.bindFramebuffer(false);
                setupOrtho(width, height);
                if (backgroundScreen != null && transitionStart >= 0L) {
                    GlStateManager.color(1, 1, 1, 1);
                    backgroundScreen.drawScreen(0, 0, minecraft.getRenderPartialTicks());
                } else {
                    if (ready && backgroundScreen != null && warmupFrames < WARMUP_FRAMES) {
                        GlStateManager.color(1, 1, 1, 1);
                        backgroundScreen.drawScreen(0, 0, minecraft.getRenderPartialTicks());
                        RenderUtil.rectangle(0, 0, width, height, withAlpha(VEIL, 255));
                        warmupFrames++;
                    }
                    GlobalMenuBackground.get().renderForSplash(width, height, splashPointerX, splashPointerY);
                }

                float reveal = (float) intro.getValue();
                float contentAlpha = reveal * crossfade;
                if (backgroundScreen != null && transitionStart >= 0L) {
                    RenderUtil.rectangle(0, 0, width, height,
                            withAlpha(VEIL, Math.round(185.0F * crossfade)));
                }

                if (showLogo) {
                    float logoHeight = Math.min(94.0F, height * 0.19F) * (0.94F + 0.06F * reveal);
                    float logoWidth = logoHeight * GuiMainMenu.getLogoAspect();
                    float handoff = (float) logoHandoff.getValue();
                    float targetLogoHeight = GuiMainMenu.MENU_LOGO_H;
                    float drawnLogoHeight = logoHeight + (targetLogoHeight - logoHeight) * handoff;
                    float logoCenterY = height * 0.5F - (1.0F - reveal) * 8.0F;
                    float targetLogoCenterY = GuiMainMenu.menuLogoY(height) + targetLogoHeight / 2.0F;
                    float drawnLogoCenterY = logoCenterY + (targetLogoCenterY - logoCenterY) * handoff;
                    float drawnLogoWidth = drawnLogoHeight * GuiMainMenu.getLogoAspect();
                    float logoAlpha = handoffLogo && backgroundScreen != null
                            ? reveal : reveal * crossfade;
                    GuiMainMenu.drawLogo(minecraft, width / 2.0F - drawnLogoWidth / 2.0F,
                            drawnLogoCenterY - drawnLogoHeight / 2.0F, drawnLogoWidth, drawnLogoHeight,
                            logoAlpha);
                    if (handoff < 1.0F) {
                        float dotsY = logoCenterY + logoHeight / 2.0F + 23.0F
                                + 48.0F * (float) warningSlide.getValue();
                        if (betaWarningVisible) {
                            drawBetaWarning(minecraft, width, dotsY, betaMessageLines, reveal);
                        }
                        drawLoadingDots(width / 2.0F, dotsY, elapsed, contentAlpha, betaWarningVisible);
                    }
                }

                GlStateManager.enableTexture2D();
                GlStateManager.disableBlend();
                framebuffer.unbindFramebuffer();
                setupOrtho(width * scale, height * scale);
                framebuffer.framebufferRender(width * scale, height * scale);
                GlStateManager.enableAlpha();
                GlStateManager.alphaFunc(516, 0.1F);
                minecraft.updateDisplay();
                client.Nelian.StartupTimer.frame();

                try {
                    Thread.sleep(8L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    completed = true;
                }
            }
        } finally {
            if (showLogo && handoffLogo && backgroundScreen instanceof GuiMainMenu) {
                ((GuiMainMenu) backgroundScreen).completeSplashLogoHandoff();
            }
            if (backgroundScreen instanceof GuiMainMenu) GuiMainMenu.splashOwnsLogo = false;
            if (!cursorReleased) Mouse.setGrabbed(false);
            if (backgroundScreen != null && minecraft.currentScreen == screenAtStart) {
                minecraft.currentScreen = backgroundScreen;
            } else if (minecraft.currentScreen == null && minecraft.theWorld != null
                    && minecraft.inGameHasFocus && minecraft.mouseHelper != null) {
                minecraft.mouseHelper.grabMouseCursor();
            }
            framebuffer.deleteFramebuffer();
            client.Nelian.loading.ReloadWatchdog.end();
        }
    }

    private static long lastReloadFrame;
    private static boolean reloadFramesFailed;

    /**
     * One splash frame drawn between resource reload listeners: background, logo and loading
     * dots, matching the loop's pre-transition look. Throttled to ~60 FPS so it adds almost no
     * time to the reload; any failure disables further frames instead of breaking the reload.
     */
    private static void drawReloadFrame(Minecraft minecraft, net.minecraft.client.shader.Framebuffer framebuffer,
            int width, int height, int scale, Animation intro, float pointerX, float pointerY,
            boolean showLogo, long elapsed) {
        long now = System.currentTimeMillis();
        if (reloadFramesFailed || now - lastReloadFrame < 16L) return;
        lastReloadFrame = now;
        try {
            // A listener may leave any state behind; reset what the splash relies on.
            GlStateManager.disableLighting();
            GlStateManager.disableFog();
            GlStateManager.disableDepth();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            framebuffer.bindFramebuffer(true);
            setupOrtho(width, height);
            GlobalMenuBackground.get().renderForSplash(width, height, pointerX, pointerY);
            if (showLogo) {
                float reveal = (float) intro.getValue();
                float logoHeight = Math.min(94.0F, height * 0.19F) * (0.94F + 0.06F * reveal);
                float logoWidth = logoHeight * GuiMainMenu.getLogoAspect();
                float logoCenterY = height * 0.5F - (1.0F - reveal) * 8.0F;
                GuiMainMenu.drawLogo(minecraft, width / 2.0F - logoWidth / 2.0F,
                        logoCenterY - logoHeight / 2.0F, logoWidth, logoHeight, reveal);
                drawLoadingDots(width / 2.0F, logoCenterY + logoHeight / 2.0F + 23.0F, elapsed, reveal, false);
            }
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            framebuffer.unbindFramebuffer();
            setupOrtho(width * scale, height * scale);
            framebuffer.framebufferRender(width * scale, height * scale);
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(516, 0.1F);
            GlStateManager.enableDepth();
            // Display.update directly: minecraft.updateDisplay() could resize framebuffers mid-reload.
            org.lwjgl.opengl.Display.update();
            client.Nelian.StartupTimer.frame();
        } catch (Throwable t) {
            reloadFramesFailed = true;
            t.printStackTrace();
        }
    }

    private static boolean hasWarningInput() {
        while (Keyboard.next()) {
            if (Keyboard.getEventKeyState()) return true;
        }
        while (Mouse.next()) {
            if (Mouse.getEventButton() >= 0 && Mouse.getEventButtonState()) return true;
        }
        return false;
    }

    private static void discardPendingInput() {
        while (Keyboard.next()) { }
        while (Mouse.next()) { }
    }

    private static void drawBetaWarning(Minecraft minecraft, int width, float dotsY,
            List<String> messageLines, float alpha) {
        String title = "WARNING";
        minecraft.fontRendererObj.drawStringWithShadow(title,
                width / 2 - minecraft.fontRendererObj.getStringWidth(title) / 2,
                dotsY - messageLines.size() * 11.0F - 46.0F,
                withAlpha(WARNING_RED, Math.round(255.0F * alpha)).getRGB());

        int textY = Math.round(dotsY - messageLines.size() * 11.0F - 29.0F);
        for (String line : messageLines) {
            minecraft.fontRendererObj.drawStringWithShadow(line,
                    width / 2 - minecraft.fontRendererObj.getStringWidth(line) / 2,
                    textY, withAlpha(new Color(218, 220, 232), Math.round(255.0F * alpha)).getRGB());
            textY += 11;
        }

        String continueText = "CLICK ANYTHING TO CONTINUE";
        minecraft.fontRendererObj.drawStringWithShadow(continueText,
                width / 2 - minecraft.fontRendererObj.getStringWidth(continueText) / 2,
                Math.round(dotsY - 15.0F),
                withAlpha(Color.WHITE, Math.round(230.0F * alpha)).getRGB());
    }

    private static void setupOrtho(int width, int height) {
        GlStateManager.matrixMode(5889);
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0.0D, width, height, 0.0D, 1000.0D, 3000.0D);
        GlStateManager.matrixMode(5888);
        GlStateManager.loadIdentity();
        GlStateManager.translate(0.0F, 0.0F, -2000.0F);
    }

    private static Color withAlpha(Color color, int alpha) {
        Color[] palette = color == VEIL ? VEIL_ALPHA
                : color == ACCENT ? ACCENT_ALPHA
                : color == WARNING_RED ? WARNING_ALPHA
                : WHITE_ALPHA;
        return palette[Math.max(0, Math.min(255, alpha))];
    }

    private static Color[] createPalette(Color color) {
        Color[] palette = new Color[256];
        for (int alpha = 0; alpha < palette.length; alpha++) {
            palette[alpha] = new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
        }
        return palette;
    }

    private static void drawLoadingDots(float centerX, float centerY, long elapsed, float alpha,
            boolean warning) {
        Color dotColor = warning ? WARNING_RED : ACCENT;
        for (int i = 0; i < 3; i++) {
            float pulse = 0.35F + 0.65F * (0.5F + 0.5F
                    * MathHelper.sin(elapsed / 190.0F - i * 0.9F));
            float size = 2.5F + pulse * 1.2F;
            RenderUtil.roundedRectangle(centerX + (i - 1) * 9.0F - size / 2.0F,
                    centerY - size / 2.0F, size, size, size / 2.0F,
                    withAlpha(dotColor, Math.round(210.0F * pulse * alpha)));
        }
    }
}

package client.Nelian;

import client.Nelian.cosmetics.CosmeticSync;
import client.Nelian.gui.LegacyMods;
import client.Nelian.gui.NelianModMenu;
import client.Nelian.hud.NelianHud;
import client.Nelian.mods.AutoGG;
import client.Nelian.mods.CpsCounter;
import client.Nelian.mods.Fullbright;
import client.Nelian.mods.Zoom;
import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.glfw.GLFW;

/**
 * Every place the 1.21 game code calls into Nelian goes through here, so the patches in
 * {@code src/main/java} stay one line each.
 */
public final class NelianClient {
    private static final Logger LOGGER = LogManager.getLogger("Nelian");

    public static final CpsCounter CPS = new CpsCounter();
    private static final AutoGG AUTO_GG = new AutoGG();
    private static boolean booted;

    private NelianClient() { }

    /** From {@code Main}, after the arguments are parsed and before the window exists. */
    public static void boot(File gameDir, boolean integration, boolean betaEnv, String username) {
        if (booted) return;
        booted = true;
        NelianPlatform.useGameDir(gameDir);
        Nelianinfo.configureLaunchEnvironment(integration, betaEnv);

        if (Nelianinfo.devLaunchAllowed()) {
            LOGGER.info("--betaenv: launcher check skipped.");
        } else if (!LauncherGate.verify(username)) {
            LauncherGate.refuse();
        }

        Nelianoptions.load();
        LegacyMods.ensureRegistered();
        // Celeritas renderer (LGPL-3.0, separate jar): config in <gameDir>/config, then its client init
        org.embeddedt.embeddium.impl.util.PlatformUtil.setGameDir(gameDir.toPath());
        org.embeddedt.embeddium.impl.Celeritas.init();
        LOGGER.info("{} for Minecraft 1.21.11 started.", Nelianinfo.ALL);
    }

    /** Start of {@code Minecraft.tick()}, client thread, 20 times a second. */
    public static void tick(Minecraft mc) {
        if (mc.level != null) {
            Fullbright.tick();
        }
        Zoom.tick(mc);
        client.Nelian.mods.Freelook.tick(mc);
        BadgeManager.update();
        CosmeticSync.update();
        LauncherStatus.tick(mc);
        NelianHud.tick(mc);
        client.Nelian.mods.VisualMods.tick(mc);
        client.Nelian.gui.NelianScreens.tickDev(mc);
    }

    /**
     * Raw key events from {@code KeyboardHandler.keyPress}. Returns true when Nelian used the key and
     * vanilla must not see it.
     */
    public static boolean onKey(int key, int action) {
        Minecraft mc = Minecraft.getInstance();
        // The mod menu key (Right Shift by default) is a Nelian key mapping, rebindable in the mod
        // menu's Key Shortcuts tab and in Controls. While that tab waits for a key, the key is its.
        if (action == GLFW.GLFW_PRESS && !NelianModMenu.isCapturingKey()
                && mc.options.keyNelianModMenu.matches(new net.minecraft.client.input.KeyEvent(key, 0, 0))) {
            if (mc.screen instanceof NelianModMenu menu) {
                menu.onClose();
                return true;
            }
            if (mc.screen == null && mc.level != null) {
                mc.setScreen(new NelianModMenu(null));
                return true;
            }
        }
        return false;
    }

    /** {@code MouseHandler.onButton}; counts clicks for the CPS display while playing. */
    public static void onMouseButton(int button, boolean pressed) {
        Minecraft mc = Minecraft.getInstance();
        // Mod menu bound to a mouse button (middle / side buttons, like 1.8.9's Key Shortcuts)
        if (pressed && mc.screen == null && mc.level != null && !NelianModMenu.isCapturingKey()
                && mc.options.keyNelianModMenu.matchesMouse(new net.minecraft.client.input.MouseButtonEvent(0, 0,
                        new net.minecraft.client.input.MouseButtonInfo(button, 0)))) {
            mc.setScreen(new NelianModMenu(null));
            return;
        }
        if (!pressed || mc.screen != null) return;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) CPS.registerLeftClick();
        else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) CPS.registerRightClick();
    }

    /** Every line added to the chat window. */
    public static void onChat(Component message) {
        try {
            AUTO_GG.onChat(message.getString());
        } catch (Throwable t) {
            LOGGER.debug("Auto GG failed", t);
        }
    }

    /** Start of {@code Minecraft.destroy()}. Clearing the presence node waits at most 1.5 s. */
    public static void shutdown() {
        Nelianoptions.save();
        Thread offline = new Thread(BadgeManager::goOffline, "Badge-Offline");
        offline.setDaemon(true);
        offline.start();
        try {
            offline.join(1500L);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        LOGGER.info("Shutting down Nelian.");
    }
}

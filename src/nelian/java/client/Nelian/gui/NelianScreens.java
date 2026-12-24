package client.Nelian.gui;

import net.minecraft.network.chat.Component;

import client.Nelian.Nelianinfo;
import client.Nelian.hud.NelianHudEditor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.jspecify.annotations.Nullable;

/**
 * Swaps vanilla screens for Nelian's own. Called from {@code Minecraft.setScreen} (one line), so
 * every place the game opens a vanilla screen gets Nelian's version without patching each caller.
 */
public final class NelianScreens {
    private static boolean devScreenShown;

    private NelianScreens() { }

    public static @Nullable Screen replace(@Nullable Screen screen) {
        if (screen != null && screen.getClass() == TitleScreen.class) {
            return new NelianMainMenu();
        }
        if (screen != null && screen.getClass() == net.minecraft.client.gui.screens.PauseScreen.class
                && ((net.minecraft.client.gui.screens.PauseScreen) screen).showsPauseMenu()) {
            return new NelianPauseScreen();
        }
        return screen;
    }

    /**
     * Development only (--betaenv): {@code NELIAN_DEV_SCREEN=accounts|mods|hud|options|video|cps|keystrokes|crosshair} opens that screen
     * instead of the first main menu, so screens can be checked without clicking through.
     */
    /** In a world with no screen open (testing with -Pworld): open the dev screen once. */
    public static void tickDev(net.minecraft.client.Minecraft mc) {
        if (!devScreenShown && mc.level != null && mc.screen == null && mc.player != null && mc.player.tickCount > 40) {
            // the chat needs the server's command list, which arrives a moment after joining
            Screen dev = "chat".equals(System.getenv("NELIAN_DEV_SCREEN")) && (mc.player == null || mc.player.tickCount < 60) ? null : devScreen(null);
            if (dev != null) mc.setScreen(dev);
            // NELIAN_DEV_CHAT=<text> types that into the chat opened by NELIAN_DEV_SCREEN=chat
            String typed = System.getenv("NELIAN_DEV_CHAT");
            if (typed != null && dev instanceof net.minecraft.client.gui.screens.ChatScreen) {
                typed.codePoints().forEach(c -> dev.charTyped(new net.minecraft.client.input.CharacterEvent(c, 0)));
            }
        }
        // NELIAN_DEV_VIEW=front|back switches to third person once in the world (--betaenv only)
        if (!devViewSet && mc.player != null && mc.player.tickCount > 40 && Nelianinfo.devLaunchAllowed() && System.getenv("NELIAN_DEV_VIEW") != null) {
            devViewSet = true;
            mc.options.setCameraType("back".equals(System.getenv("NELIAN_DEV_VIEW")) ? net.minecraft.client.CameraType.THIRD_PERSON_BACK : net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        }
        // NELIAN_DEV_TAB=1 holds the player list key (testing the HUD fade; --betaenv only)
        if (mc.player != null && Nelianinfo.devLaunchAllowed() && System.getenv("NELIAN_DEV_TAB") != null) {
            mc.options.keyPlayerList.setDown(mc.player.tickCount > 80);
        }
        // NELIAN_DEV_SHOT=<ticks> saves one screenshot (F2's code) after that many client ticks (--betaenv only)
        String shot = Nelianinfo.devLaunchAllowed() ? System.getenv("NELIAN_DEV_SHOT") : null;
        if (shot != null && !devShotTaken && ++devTicks > Integer.parseInt(shot.trim())) {
            devShotTaken = true;
            net.minecraft.client.Screenshot.grab(mc.gameDirectory, mc.getMainRenderTarget(), msg -> System.out.println("[NelianDev] " + msg.getString()));
        }
        // NELIAN_DEV_PANORAMA=<ticks> saves the six title panorama faces (vanilla's Ctrl+F2 code, 1024 px) into
        // run/screenshots after that many ticks in a world (--betaenv only)
        String pano = Nelianinfo.devLaunchAllowed() ? System.getenv("NELIAN_DEV_PANORAMA") : null;
        if (pano != null && !devPanoramaTaken && mc.player != null && mc.screen == null && mc.player.tickCount > Integer.parseInt(pano.trim())) {
            devPanoramaTaken = true;
            System.out.println("[NelianDev] " + mc.grabPanoramixScreenshot(mc.gameDirectory).getString());
        }
        // NELIAN_DEV_COMMANDS="give @p potion[...];summon tnt ~ ~ ~3" runs once in a singleplayer world (--betaenv only)
        if (!devCommandsRun && mc.player != null && mc.player.tickCount > 40 && mc.getSingleplayerServer() != null
                && Nelianinfo.devLaunchAllowed()) {
            devCommandsRun = true;
            String cmds = System.getenv("NELIAN_DEV_COMMANDS");
            if (cmds != null) {
                net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
                server.execute(() -> {
                    for (String cmd : cmds.split(";")) {
                        if (!cmd.isBlank()) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), cmd.trim());
                    }
                });
            }
        }
    }

    private static boolean devCommandsRun, devViewSet, devShotTaken, devPanoramaTaken, devNewWorldDone;
    private static int devTicks;

    static @Nullable Screen devScreen(Screen parent) {
        // NELIAN_DEV_NEWWORLD="name;seed" creates that creative world from the main menu once and joins it
        // (--betaenv only; an existing folder of that name is left alone, use -Pworld for it)
        String newWorld = Nelianinfo.devLaunchAllowed() ? System.getenv("NELIAN_DEV_NEWWORLD") : null;
        if (newWorld != null && !devNewWorldDone) {
            devNewWorldDone = true;
            String[] p = newWorld.split(";", 2);
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (p.length == 2 && !mc.getLevelSource().levelExists(p[0].trim())) {
                String name = p[0].trim();
                var data = net.minecraft.world.level.WorldDataConfiguration.DEFAULT;
                mc.createWorldOpenFlows().createFreshLevel(name,
                        new net.minecraft.world.level.LevelSettings(name, net.minecraft.world.level.GameType.CREATIVE, false,
                                net.minecraft.world.Difficulty.PEACEFUL, true,
                                new net.minecraft.world.level.gamerules.GameRules(data.enabledFeatures()), data),
                        new net.minecraft.world.level.levelgen.WorldOptions(Long.parseLong(p[1].trim()), true, false),
                        net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions, parent);
                return null;
            }
        }
        if (devScreenShown || !Nelianinfo.devLaunchAllowed()) return null;
        devScreenShown = true;
        String name = System.getenv("NELIAN_DEV_SCREEN");
        if (name == null) return null;
        switch (name) {
            case "accounts": return new GuiAccounts(parent);
            case "mods": return new NelianModMenu(parent);
            case "modsettings": return new NelianModMenu(parent).devOpen(String.valueOf(System.getenv("NELIAN_DEV_MOD")));
            case "hud": return new NelianHudEditor(parent);
            case "cps": return new GuiCpsSettings(parent);
            case "keystrokes": return new GuiKeystrokesSettings(parent);
            case "crosshair": return new GuiCrosshairSettings(parent);
            case "nametags": return new GuiNametagSettings(parent);
            case "betterchat": return new GuiBetterChatSettings(parent);
            case "timechanger": return new GuiTimeChangerSettings(parent);
            case "chat": return new net.minecraft.client.gui.screens.ChatScreen("", false);
            case "pause": return new NelianPauseScreen();
            case "cosmetics": return new GuiCosmeticsSettings(parent);
            case "cosmeticextras": return new GuiCosmeticsSettings(parent).extrasTab();
            case "multiplayer": return new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(parent);
            case "worlds": return new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(parent);
            case "disconnected": return new net.minecraft.client.gui.screens.DisconnectedScreen(parent, Component.literal("Connection Lost"), Component.literal("Timed out"));
            case "options": return new net.minecraft.client.gui.screens.options.OptionsScreen(parent, net.minecraft.client.Minecraft.getInstance().options);
            case "controls": return new net.minecraft.client.gui.screens.options.controls.ControlsScreen(parent, net.minecraft.client.Minecraft.getInstance().options);
            case "keybinds": return new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(parent, net.minecraft.client.Minecraft.getInstance().options);
            case "celeritas": return new GuiCeleritasSettings(parent);
            case "shaders": return new GuiShaderPacks(parent);
            case "shaderoptions": { // Iris's screen on the loaded pack's options
                var iris = new net.irisshaders.iris.gui.screen.ShaderPackScreen(new GuiShaderPacks(parent));
                try {
                    var f = iris.getClass().getDeclaredField("optionMenuOpen");
                    f.setAccessible(true);
                    f.setBoolean(iris, true);
                } catch (ReflectiveOperationException ignored) { }
                return iris;
            }
            case "video": return new net.minecraft.client.gui.screens.options.VideoSettingsScreen(parent, net.minecraft.client.Minecraft.getInstance(), net.minecraft.client.Minecraft.getInstance().options);
            default: return null;
        }
    }

    /** End of {@code VideoSettingsScreen.addOptions}: a "Renderer" header with the Celeritas and shader pack buttons. */
    public static void addRendererButton(Screen screen, net.minecraft.client.gui.components.OptionsList list) {
        list.addHeader(net.minecraft.network.chat.Component.literal("Renderer"));
        list.addSmall(net.minecraft.client.gui.components.Button.builder(net.minecraft.network.chat.Component.literal("Celeritas..."),
                b -> net.minecraft.client.Minecraft.getInstance().setScreen(new GuiCeleritasSettings(screen))).build(),
                net.minecraft.client.gui.components.Button.builder(net.minecraft.network.chat.Component.literal("Shader Packs..."),
                b -> net.minecraft.client.Minecraft.getInstance().setScreen(new GuiShaderPacks(screen))).build());
    }
}

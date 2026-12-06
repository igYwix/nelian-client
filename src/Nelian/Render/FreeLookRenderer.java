package client.Nelian.Render;

import net.minecraft.client.Minecraft;
import client.Nelian.Nelianoptions;
import client.Nelian.ToastManager;
import client.Nelian.gui.GuiNelianOverlay;
import client.Nelian.gui.NelianInterface;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.settings.KeyBinding;

public class FreeLookRenderer {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static boolean active = false;
    private static float cameraYaw;
    private static float cameraPitch;
    private static int prevThirdPersonView;
    public static void update() {
        GuiNelianOverlay.updateforcedisabledmods();
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || mc.currentScreen != null) {
            return;
        }

        KeyBinding keyBindFreelook = mc.gameSettings.keyBindFreelook;
        if (!Nelianoptions.freelookEnabled) {
            if (active) stop();

            // the key does its other job when it is shared; only warn when Freelook is its only use
            if (keyBindFreelook.isPressed() && !KeyBinding.isShared(keyBindFreelook)) {
                if (GuiNelianOverlay.isModCardDisabled(5)) {
                	ToastManager.showmessage("Freelook", "This mod is disabled on Hypixel.");
                } else {
                	ToastManager.showmessage("Freelook", "This mod is disabled.");
                }
            }
            return;
        }

        if (keyBindFreelook.isKeyDown()) {
            if (!active) {
                start(player);
            }
        } else if (active) {
            stop();
        }
    }

    private static void start(EntityPlayerSP player) {
        active = true;
        cameraYaw = player.rotationYaw;
        cameraPitch = player.rotationPitch;
        prevThirdPersonView = mc.gameSettings.thirdPersonView;
        mc.gameSettings.thirdPersonView = 1;
        mc.renderGlobal.setDisplayListEntitiesDirty();
    }

    private static void stop() {
        active = false;
        mc.gameSettings.thirdPersonView = prevThirdPersonView;
        mc.renderGlobal.setDisplayListEntitiesDirty();
    }

    public static void updateCamera(float deltaX, float deltaY, boolean invertMouse) {
        float sensitivity = mc.gameSettings.mouseSensitivity * 0.6F + 0.2F;
        float multiplier = sensitivity * sensitivity * sensitivity * 8.0F;
        float yawChange = deltaX * multiplier * 0.15F;
        float pitchChange = deltaY * multiplier * 0.15F;

        cameraYaw += yawChange;
        cameraPitch += invertMouse ? pitchChange : -pitchChange;
        cameraPitch = Math.max(-90.0F, Math.min(90.0F, cameraPitch));
    }

    public static boolean isActive() {
        return active;
    }

    public static float getCameraYaw() {
        return cameraYaw;
    }

    public static float getCameraPitch() {
        return cameraPitch;
    }
}

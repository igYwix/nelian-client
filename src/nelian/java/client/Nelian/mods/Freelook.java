package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Freelook (mod 5), same behaviour as 1.8.9: while the Freelook key (R) is held the camera switches
 * to third person and the mouse turns only the camera; releasing it restores the view. Disabled on
 * Hypixel. Hooks: {@code MouseHandler.turnPlayer} and {@code Camera.setup}.
 */
public final class Freelook {
    private static boolean active;
    private static float yaw, pitch;
    private static CameraType previous;

    private Freelook() { }

    public static boolean isHypixel() {
        Minecraft mc = Minecraft.getInstance();
        ServerData data = mc.hasSingleplayerServer() ? null : mc.getCurrentServer();
        return data != null && data.ip != null && data.ip.toLowerCase(java.util.Locale.ROOT).contains("hypixel");
    }

    public static void tick(Minecraft mc) {
        boolean allowed = Nelianoptions.freelookEnabled && !isHypixel();
        boolean held = allowed && mc.player != null && mc.screen == null && mc.options.keyNelianFreelook.isDown();
        if (held && !active) {
            active = true;
            yaw = mc.player.getYRot();
            pitch = mc.player.getXRot();
            previous = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else if (!held && active) {
            active = false;
            if (previous != null) mc.options.setCameraType(previous);
        }
    }

    public static boolean isActive() {
        return active;
    }

    public static float yaw() {
        return yaw;
    }

    public static float pitch() {
        return pitch;
    }

    /** Mouse movement while active; returns true when it was used (the player does not turn). */
    public static boolean turn(double dx, double dy) {
        if (!active) return false;
        yaw += (float) dx * 0.15F;
        pitch = Math.max(-90.0F, Math.min(90.0F, pitch + (float) dy * 0.15F));
        return true;
    }
}

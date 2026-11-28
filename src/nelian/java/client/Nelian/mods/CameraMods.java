package client.Nelian.mods;

import client.Nelian.Nelianoptions;

/** No Hurt Cam (mod id 6) and Reduce Bobbing (mod id 31), same options as the 1.8.9 client. */
public final class CameraMods {
    private CameraMods() { }

    public static boolean noHurtShake() {
        return Nelianoptions.shakeDisableHurtCam;
    }

    public static boolean noViewBobbing() {
        return Nelianoptions.shakeMinimalizeBobbing;
    }
}

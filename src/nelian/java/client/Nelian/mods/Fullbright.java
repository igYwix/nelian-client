package client.Nelian.mods;

import client.Nelian.Nelianoptions;

/** Full Bright: the light texture is built with a very high gamma, so dark places look lit. */
public final class Fullbright {
    private static final float GAMMA = 16.0F;
    private static float level;

    private Fullbright() { }

    public static void setEnabled(boolean state) {
        Nelianoptions.fullbrightEnabled = state;
    }

    /** Short fade instead of a jump when the mod is switched. */
    public static void tick() {
        float target = Nelianoptions.fullbrightEnabled ? 1.0F : 0.0F;
        level += (target - level) * 0.35F;
        if (Math.abs(target - level) < 0.01F) level = target;
    }

    /** Called from {@code LightTexture.updateLightTexture} with the user's gamma. */
    public static float gamma(float vanilla) {
        if (level <= 0.0F) return vanilla;
        return vanilla + (GAMMA - vanilla) * level;
    }
}

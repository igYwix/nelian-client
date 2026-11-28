package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * Better First Person (mod 14), port of the 1.8.9 {@code Render/HandRenderer}: held item scale, arm
 * scale, and the hand's height and distance. Hooks in {@code ItemInHandRenderer}.
 * Not ported yet: the "Wave Overlay" (1.8.9 {@code HandOverlay}, a hand mask + shader).
 */
public final class BetterHand {
    private BetterHand() { }

    /** Whole hand (item or arm), at the start of {@code renderArmWithItem}. */
    public static void offset(PoseStack pose) {
        if (!Nelianoptions.betterHandEnabled) return;
        pose.translate(0.0F, Nelianoptions.handHeight / 100.0F, -Nelianoptions.handDistance / 100.0F);
    }

    /** Held item, right before it is drawn (1.8.9 scaled vanilla's 0.4 the same way). */
    public static void itemScale(PoseStack pose) {
        if (!Nelianoptions.betterHandEnabled) return;
        float s = clamp(Nelianoptions.handItemScale / 100.0F);
        pose.scale(s, s, s);
    }

    /** Empty hand and the hands holding a map. */
    public static void armScale(PoseStack pose) {
        if (!Nelianoptions.betterHandEnabled) return;
        float s = clamp(Nelianoptions.handArmScale / 100.0F);
        pose.scale(s, s, s);
    }

    private static float clamp(float v) {
        return Math.max(0.1F, Math.min(v, 3.0F));
    }
}

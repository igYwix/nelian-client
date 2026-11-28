package client.Nelian.Render;

import client.Nelian.Nelianoptions;
import net.minecraft.client.renderer.GlStateManager;

public class HandRenderer
{
    public static float itemScale(float vanillaScale)
    {
        if (!Nelianoptions.betterHandEnabled) return vanillaScale;
        return vanillaScale * clamp(Nelianoptions.handItemScale / 100.0F);
    }

    public static void applyArmScale()
    {
        if (!Nelianoptions.betterHandEnabled) return;
        float s = clamp(Nelianoptions.handArmScale / 100.0F);
        GlStateManager.scale(s, s, s);
    }


    public static void applyOffset()
    {
        if (!Nelianoptions.betterHandEnabled) return;
        float y = Nelianoptions.handHeight / 100.0F;
        float z = -Nelianoptions.handDistance / 100.0F;
        GlStateManager.translate(0.0F, y, z);
    }

    private static float clamp(float v)
    {
        return Math.max(0.1F, Math.min(v, 3.0F));
    }
}
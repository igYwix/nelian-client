package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import net.minecraft.client.Minecraft;
import net.minecraft.src.Config;
import net.optifine.shaders.Shaders;

public class Fullbright
{
    public static boolean enabled = false;
    private static Object lastWorld = null;

    public static boolean isShaderActive()
    {
        try
        {
            if (Config.isShaders() && Shaders.shaderPackLoaded)
            {
                return true;
            }
        }
        catch (Throwable t) {}
        return false;
    }

    public static void setEnabled(boolean state)
    {
        Nelianoptions.fullbrightEnabled = state;
        enabled = state && !isShaderActive();
    }

    public static void tick()
    {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc.theWorld != lastWorld)
        {
            lastWorld = mc.theWorld;
            if (lastWorld != null)
            {
                enabled = Nelianoptions.fullbrightEnabled && !isShaderActive();
            }
        }

        if (enabled && isShaderActive())
        {
            enabled = false;
        }
    }
}
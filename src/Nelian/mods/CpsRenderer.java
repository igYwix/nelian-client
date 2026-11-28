package client.Nelian.mods;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Mouse;
import client.Nelian.Nelianoptions;

public class CpsRenderer {
    private static Minecraft mc = Minecraft.getMinecraft();
    private static CpsCounter cpsCounter = new CpsCounter();
    private static boolean wasLeftDown = false;
    private static boolean wasRightDown = false;

    public static void registerLeftClick() {
        if (Nelianoptions.cpsEnabled) {
            cpsCounter.registerLeftClick();
        }
    }

    public static void registerRightClick() {
        if (Nelianoptions.cpsEnabled) {
            cpsCounter.registerRightClick();
        }
    }

    private static void pollInput() {
        boolean leftDown = Mouse.isButtonDown(0);
        boolean rightDown = Mouse.isButtonDown(1);
        if (leftDown && !wasLeftDown) {
            cpsCounter.registerLeftClick();
        }
        if (rightDown && !wasRightDown) {
            cpsCounter.registerRightClick();
        }
        wasLeftDown = leftDown;
        wasRightDown = rightDown;
    }

    public static void renderCPS() {
        if (!Nelianoptions.cpsEnabled) return;
        pollInput();
        if (mc.gameSettings.showDebugInfo) return;

        int leftCPS = cpsCounter.getLeftCPS();
        int rightCPS = cpsCounter.getRightCPS();
        client.Nelian.gui.HudGlass.drawCps(Nelianoptions.cpsX, Nelianoptions.cpsY, Nelianoptions.cpsScale,
                leftCPS, rightCPS, getCpsColor(leftCPS), getCpsColor(rightCPS));
    }

    private static int drawPart(String text, int x, int y, int color) {
        mc.fontRendererObj.drawStringWithShadow(text, x, y, color);
        return mc.fontRendererObj.getStringWidth(text);
    }

    public static int getCpsColor(int cps) {
        if (cps >= Nelianoptions.cpsVeryHighCPS) return Nelianoptions.cpsColorVeryHigh & 0xFFFFFF;
        if (cps >= Nelianoptions.cpsHighCPS) return Nelianoptions.cpsColorHigh & 0xFFFFFF;
        if (cps >= Nelianoptions.cpsMidCPS) return Nelianoptions.cpsColorMedium & 0xFFFFFF;
        return Nelianoptions.cpsColorLow & 0xFFFFFF;
    }
}
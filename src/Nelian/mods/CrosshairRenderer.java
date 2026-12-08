package client.Nelian.mods;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

public class CrosshairRenderer {
    public static void renderCustom(int centerX, int centerY, String pixels, int color, boolean vanillaBlending) {
        if (pixels == null || pixels.length() != 441) return;
        GlStateManager.pushMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        if (vanillaBlending) {
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(775, 769, 1, 0);
        } else GlStateManager.disableBlend();
        GlStateManager.disableTexture2D();
        // One glBegin/glEnd for the whole grid instead of one per pixel (up to 441 per frame).
        setColor(color);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < pixels.length(); i++) {
            if (pixels.charAt(i) == '1') {
                int x = centerX + i % 21 - 10;
                int y = centerY + i / 21 - 10;
                GL11.glVertex2f(x, y + 1);
                GL11.glVertex2f(x + 1, y + 1);
                GL11.glVertex2f(x + 1, y);
                GL11.glVertex2f(x, y);
            }
        }
        GL11.glEnd();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void render(int centerX, int centerY, int gap, int len, int thicknessSetting, boolean dot, int color, boolean vanillaBlending) {
        int thick = thicknessSetting <= 0 ? 1 : (thicknessSetting / 2) * 2;
        if (thick < 1) thick = 1;
        int near = thick / 2;
        int far = thick - near;
        int leftOffset = near + gap;
        int rightOffset = far + gap;
        int topOffset = near + gap;
        int bottomOffset = far + gap;
        GlStateManager.pushMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        if (vanillaBlending) {
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(775, 769, 1, 0);
        } else GlStateManager.disableBlend();
        GlStateManager.disableTexture2D();
        drawRect(centerX - leftOffset - len, centerY - near, centerX - leftOffset, centerY + far, color);
        drawRect(centerX + rightOffset, centerY - near, centerX + rightOffset + len, centerY + far, color);
        drawRect(centerX - near, centerY - topOffset - len, centerX + far, centerY - topOffset, color);
        drawRect(centerX - near, centerY + bottomOffset, centerX + far, centerY + bottomOffset + len, color);
        if (dot) {
            drawRect(centerX - near, centerY - near, centerX + far, centerY + far, color);
        }
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void drawRect(int left, int top, int right, int bottom, int color) {
        if (left > right) { int t = left; left = right; right = t; }
        if (top > bottom) { int t = top; top = bottom; bottom = t; }
        setColor(color);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(left, bottom);
        GL11.glVertex2f(right, bottom);
        GL11.glVertex2f(right, top);
        GL11.glVertex2f(left, top);
        GL11.glEnd();
    }

    /** Through GlStateManager, so its colour cache knows and the final color(1,1,1,1) really resets it. */
    private static void setColor(int color) {
        GlStateManager.color(((color >>> 16) & 255) / 255.0F, ((color >>> 8) & 255) / 255.0F,
                (color & 255) / 255.0F, ((color >>> 24) & 255) / 255.0F);
    }
}

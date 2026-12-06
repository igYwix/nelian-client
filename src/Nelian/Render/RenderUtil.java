package client.Nelian.Render;

import client.Nelian.Render.shader.RoundedRectangleShader;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

public final class RenderUtil
{
    private static final RoundedRectangleShader ROUNDED_RECTANGLE = new RoundedRectangleShader();

    private RenderUtil() { }

    public static void roundedRectangle(double x, double y, double width, double height, double radius, Color color)
    {
        if (width <= 0.0 || height <= 0.0 || color == null || color.getAlpha() == 0) return;
        ROUNDED_RECTANGLE.draw((float)x, (float)y, (float)width, (float)height, (float)Math.max(0.0, Math.min(radius, Math.min(width, height) / 2.0)), 0.0F, color);
    }

    public static void roundedRectangle(double x, double y, double width, double height, double radius, int color)
    {
        roundedRectangle(x, y, width, height, radius, new Color(client.Nelian.gui.UiPrefs.surface(color), true));
    }

    public static void rectangle(double x, double y, double width, double height, Color color)
    {
        if (color == null) return;
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(color.getRed() / 255.0F, color.getGreen() / 255.0F, color.getBlue() / 255.0F, color.getAlpha() / 255.0F);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2d(x, y);
        GL11.glVertex2d(x + width, y);
        GL11.glVertex2d(x + width, y + height);
        GL11.glVertex2d(x, y + height);
        GL11.glEnd();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    public static void horizontalGradient(double x, double y, double width, double height, Color left, Color right)
    {
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GL11.glBegin(GL11.GL_QUADS);
        color(left); GL11.glVertex2d(x, y); GL11.glVertex2d(x, y + height);
        color(right); GL11.glVertex2d(x + width, y + height); GL11.glVertex2d(x + width, y);
        GL11.glEnd();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    public static void roundedOutlineRectangle(double x, double y, double width, double height, double radius, double thickness, Color color)
    {
        if (width <= 0.0 || height <= 0.0 || color == null || color.getAlpha() == 0) return;
        ROUNDED_RECTANGLE.draw((float)x, (float)y, (float)width, (float)height,
                (float)Math.max(0.0, Math.min(radius, Math.min(width, height) / 2.0)),
                (float)Math.max(0.0, Math.min(thickness, Math.min(width, height) / 2.0)), color);
    }

    private static void color(Color color)
    {
        GlStateManager.color(color.getRed() / 255.0F, color.getGreen() / 255.0F, color.getBlue() / 255.0F, color.getAlpha() / 255.0F);
    }
}

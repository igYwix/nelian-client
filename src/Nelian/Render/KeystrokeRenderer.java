package client.Nelian.Render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import client.Nelian.Nelianoptions;
import client.Nelian.gui.HudGlass;
import client.Nelian.gui.NelianHudEditor;

public class KeystrokeRenderer {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static float wAnimation;
    private static float aAnimation;
    private static float sAnimation;
    private static float dAnimation;
    private static float spaceAnimation;
    private static float lmbAnimation;
    private static float rmbAnimation;

    public static void render() {
        if (!Nelianoptions.keystrokesEnabled) {
            return;
        }
        if (mc.gameSettings.showDebugInfo) {
            return;
        }
        renderAt(Nelianoptions.keystrokesX, Nelianoptions.keystrokesY);
    }

    /** Width of the widget at its configured key size and gap. */
    public static int width() {
        return Nelianoptions.keystrokesKeySize * 3 + Nelianoptions.keystrokesGap * 2;
    }

    public static int height() {
        int k = Nelianoptions.keystrokesKeySize, g = Nelianoptions.keystrokesGap;
        return Nelianoptions.keystrokesShowSpace ? k * 3 + g * 2 : k * 2 + g;
    }

    /** Draws the widget with its top left corner at (X, Y); also used by the settings preview. */
    public static void renderAt(int X, int Y) {
        int KEY_SIZE = Nelianoptions.keystrokesKeySize;
        int GAP = Nelianoptions.keystrokesGap;
        int COLOR_NORMAL = Nelianoptions.keystrokesColorNormal;
        int COLOR_PRESSED = Nelianoptions.keystrokesColorPressed;
        int COLOR_TEXT = Nelianoptions.keystrokesColorText;
        float ANIMATION_SPEED = Nelianoptions.keystrokesAnimationSpeed;
        updateAnimations(ANIMATION_SPEED);
        int x = X;
        int y = Y;
        if (Nelianoptions.keystrokesShowLMB) {
            drawMouseKey(x, y, "LMB", NelianHudEditor.INSTANCE.getLeftCPS(), lmbAnimation, KEY_SIZE, COLOR_NORMAL, COLOR_PRESSED, COLOR_TEXT);
        }
        if (Nelianoptions.keystrokesShowWASD) {
            drawKey(x + KEY_SIZE + GAP, y, "W", wAnimation, KEY_SIZE, COLOR_NORMAL, COLOR_PRESSED, COLOR_TEXT);
        }
        if (Nelianoptions.keystrokesShowRMB) {
            drawMouseKey(x + (KEY_SIZE + GAP) * 2, y, "RMB", NelianHudEditor.INSTANCE.getRightCPS(), rmbAnimation, KEY_SIZE, COLOR_NORMAL, COLOR_PRESSED, COLOR_TEXT);
        }
        if (Nelianoptions.keystrokesShowWASD) {
            drawKey(x, y + KEY_SIZE + GAP, "A", aAnimation, KEY_SIZE, COLOR_NORMAL, COLOR_PRESSED, COLOR_TEXT);
        }
        if (Nelianoptions.keystrokesShowWASD) {
            drawKey(x + KEY_SIZE + GAP, y + KEY_SIZE + GAP, "S", sAnimation, KEY_SIZE, COLOR_NORMAL, COLOR_PRESSED, COLOR_TEXT);
        }
        if (Nelianoptions.keystrokesShowWASD) {
            drawKey(x + (KEY_SIZE + GAP) * 2, y + KEY_SIZE + GAP, "D", dAnimation, KEY_SIZE, COLOR_NORMAL, COLOR_PRESSED, COLOR_TEXT);
        }
        if (Nelianoptions.keystrokesShowSpace) {
            drawSpaceKey(x, y + (KEY_SIZE + GAP) * 2, KEY_SIZE * 3 + GAP * 2, spaceAnimation, KEY_SIZE, COLOR_NORMAL, COLOR_PRESSED, COLOR_TEXT);
        }
    }

    private static void updateAnimations(float speed) {
        wAnimation = animate(wAnimation, Keyboard.isKeyDown(Keyboard.KEY_W), speed);
        aAnimation = animate(aAnimation, Keyboard.isKeyDown(Keyboard.KEY_A), speed);
        sAnimation = animate(sAnimation, Keyboard.isKeyDown(Keyboard.KEY_S), speed);
        dAnimation = animate(dAnimation, Keyboard.isKeyDown(Keyboard.KEY_D), speed);
        spaceAnimation = animate(spaceAnimation, Keyboard.isKeyDown(Keyboard.KEY_SPACE), speed);
        lmbAnimation = animate(lmbAnimation, Mouse.isButtonDown(0), speed);
        rmbAnimation = animate(rmbAnimation, Mouse.isButtonDown(1), speed);
    }

    private static float animate(float current, boolean pressed, float speed) {
        float target = pressed ? 1.0F : 0.0F;
        current += (target - current) * speed;
        if (Math.abs(target - current) < 0.01F) {
            current = target;
        }
        return current;
    }

    private static void drawKey(int x, int y, String text, float animation, int KEY_SIZE, int COLOR_NORMAL, int COLOR_PRESSED, int COLOR_TEXT) {
        drawBox(x, y, KEY_SIZE, KEY_SIZE, animation, COLOR_NORMAL, COLOR_PRESSED);
        drawLabel(text, x, y, KEY_SIZE, KEY_SIZE, COLOR_TEXT);
    }

    private static void drawSpaceKey(int x, int y, int width, float animation, int KEY_SIZE, int COLOR_NORMAL, int COLOR_PRESSED, int COLOR_TEXT) {
        drawBox(x, y, width, KEY_SIZE, animation, COLOR_NORMAL, COLOR_PRESSED);
        // a short bar reads as a space bar without spelling it out
        float bw = Math.min(width * 0.3F, 26.0F);
        float bh = Math.max(1.5F, KEY_SIZE * 0.07F);
        int col = COLOR_TEXT;
        ShaderRect.draw(x + (width - bw) / 2.0F, y + (KEY_SIZE - bh) / 2.0F, bw, bh, bh / 2.0F, bh / 2.0F, col, col, 0, 0.0F, 0.0F);
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
    }

    private static void drawMouseKey(int x, int y, String button, int cps, float animation, int KEY_SIZE, int COLOR_NORMAL, int COLOR_PRESSED, int COLOR_TEXT) {
        drawBox(x, y, KEY_SIZE, KEY_SIZE, animation, COLOR_NORMAL, COLOR_PRESSED);
        String label = button;
        int fh = mc.fontRendererObj.FONT_HEIGHT;
        if (Nelianoptions.keystrokesShowCPS && KEY_SIZE >= fh * 2 + 4) {
            int top = y + (KEY_SIZE - (fh * 2 + 1)) / 2;
            String c = String.valueOf(cps);
            mc.fontRendererObj.drawString(label, x + (KEY_SIZE - mc.fontRendererObj.getStringWidth(label)) / 2.0F, top, COLOR_TEXT, false);
            mc.fontRendererObj.drawString(c, x + (KEY_SIZE - mc.fontRendererObj.getStringWidth(c)) / 2.0F, top + fh + 1, dim(COLOR_TEXT), false);
        } else {
            drawLabel(Nelianoptions.keystrokesShowCPS ? String.valueOf(cps) : label, x, y, KEY_SIZE, KEY_SIZE, COLOR_TEXT);
        }
    }

    private static void drawBox(int x, int y, int w, int h, float animation, int normal, int pressed) {
        if (!Nelianoptions.keystrokesBackground) return;
        int color = interpolateColor(normal, pressed, animation);
        if (HudGlass.glassEnabled()) {
            // the glass already darkens what is behind it, so the configured fill is applied lighter
            int a = Math.round(((color >>> 24) & 255) * 0.6F);
            color = (a << 24) | (color & 0xFFFFFF);
        }
        float radius = Nelianoptions.keystrokesRoundedCorners ? Nelianoptions.keystrokesCornerRadius : 0.0F;
        float inset = animation * Math.min(w, h) * 0.03F;
        HudGlass.surface(x + inset, y + inset, w - inset * 2, h - inset * 2, radius, color);
    }

    private static void drawLabel(String text, int x, int y, int w, int h, int color) {
        int textWidth = mc.fontRendererObj.getStringWidth(text);
        mc.fontRendererObj.drawString(text, x + (w - textWidth) / 2.0F, y + (h - mc.fontRendererObj.FONT_HEIGHT) / 2.0F + 0.5F, color, false);
    }

    private static int dim(int color) {
        int a = Math.round(((color >>> 24) & 255) * 0.6F);
        return (a << 24) | (color & 0xFFFFFF);
    }

    private static int interpolateColor(int color1, int color2, float progress) {
        progress = Math.max(0.0F, Math.min(1.0F, progress));
        int a1 = (color1 >> 24) & 255;
        int r1 = (color1 >> 16) & 255;
        int g1 = (color1 >> 8) & 255;
        int b1 = color1 & 255;
        int a2 = (color2 >> 24) & 255;
        int r2 = (color2 >> 16) & 255;
        int g2 = (color2 >> 8) & 255;
        int b2 = color2 & 255;
        int a = (int) (a1 + (a2 - a1) * progress);
        int r = (int) (r1 + (r2 - r1) * progress);
        int g = (int) (g1 + (g2 - g1) * progress);
        int b = (int) (b1 + (b2 - b1) * progress);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static void registerLeftClick() {
        NelianHudEditor.INSTANCE.registerLeftClick();
    }

    public static void registerRightClick() {
        NelianHudEditor.INSTANCE.registerRightClick();
    }
}
package client.Nelian;

import client.Nelian.Render.RenderUtil;
import client.Nelian.gui.NelianInterface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/**
 * Bottom-right toast. Opening: a purple glow swells at the screen edge (like the iPhone
 * camera button press) and a plain opaque card grows out of it; closing: the card fades out.
 */
public class ToastManager {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static String toastMessage = null;
    private static String toastAltMessage = null;
    private static long toastShowTime = 0L;

    private static final long GLOW_PEAK = 260L;    // edge glow at full strength
    private static final long CARD_START = 120L;   // card starts growing out of the glow
    private static final long OPEN = 600L;         // card fully open
    private static final long HOLD = 3000L;
    private static final long CLOSE = 420L;

    private static final int GLOW_A = 0x8C6BFF;    // purple
    private static final int GLOW_B = 0xC27BFF;    // pinkish purple

    public static void showmessage(String message, String altMessage) {
        toastMessage = message;
        toastAltMessage = altMessage;
        toastShowTime = System.currentTimeMillis();
    }

    public static void renderToast() {
        if (toastMessage == null) return;

        long elapsed = System.currentTimeMillis() - toastShowTime;
        if (elapsed >= OPEN + HOLD + CLOSE) {
            toastMessage = null;
            toastAltMessage = null;
            return;
        }

        ScaledResolution sr = new ScaledResolution(mc);
        int screenW = sr.getScaledWidth();
        int screenH = sr.getScaledHeight();

        int pad = 8;
        int textW = mc.fontRendererObj.getStringWidth(toastMessage);
        int altW = toastAltMessage != null ? mc.fontRendererObj.getStringWidth(toastAltMessage) : 0;
        int cardW = Math.max(180, Math.max(textW, altW) + pad * 2 + 24);
        int cardH = toastAltMessage != null ? 34 : 22;
        int margin = 8;
        float right = screenW - margin;
        float cy = screenH - margin - cardH / 2F;

        // Edge glow: rises fast, then dies out while the card takes over.
        float glow;
        if (elapsed < GLOW_PEAK) glow = easeOut(elapsed / (float) GLOW_PEAK);
        else glow = 1F - easeInOut(clamp01((elapsed - GLOW_PEAK) / 640F));

        // Card growth.
        float grow = easeOut(clamp01((elapsed - CARD_START) / (float) (OPEN - CARD_START)));

        if (client.Nelian.gui.UiPrefs.reduceMotion()) {
            glow = 0F;
            grow = 1F;
        }

        // Overall fade (closing).
        float fade = 1F;
        boolean closing = elapsed > OPEN + HOLD;
        if (closing) fade = 1F - easeInOut(clamp01((elapsed - OPEN - HOLD) / (float) CLOSE));

        GlStateManager.disableAlpha();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO);

        if (glow > 0.01F) {
            float rx = 26F + 70F * glow;
            float ry = cardH * (0.9F + 1.4F * glow);
            softEllipse(screenW, cy, rx, ry, GLOW_A, 0.75F * glow);
            softEllipse(screenW, cy - ry * 0.25F, rx * 0.55F, ry * 0.6F, GLOW_B, 0.55F * glow);
        }

        float w = lerp(cardH * 0.7F, cardW, grow);
        float h = lerp(cardH * 0.55F, cardH, grow);
        float scale = closing ? lerp(0.96F, 1F, fade) : 1F;
        w *= scale;
        h *= scale;
        float x = right - w - (closing ? (cardW - cardW * scale) / 2F : 0F);
        float y = cy - h / 2F;
        float r = Math.min(8F, h / 2F);

        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.resetColor();
        GlStateManager.color(1F, 1F, 1F, 1F);

        if (grow <= 0F) return;

        float cardAlpha = clamp01(grow * 1.8F) * fade;
        int panel = NelianInterface.colorpanelbackground & 0x00FFFFFF;
        RenderUtil.roundedRectangle(x, y, w, h, r, ((int) (0xFF * cardAlpha) << 24) | panel);

        // Text appears once the card has room for it.
        float textAlpha = clamp01((grow - 0.65F) / 0.35F) * fade;
        if (textAlpha > 0.03F) {
            int tx = (int) x + pad + 2;
            int ty = (int) y + (toastAltMessage != null ? 6 : (cardH - 8) / 2);
            drawText(toastMessage, tx, ty, NelianInterface.colortitle, textAlpha);
            if (toastAltMessage != null) drawText(toastAltMessage, tx, ty + 12, NelianInterface.colordesc, textAlpha);
        }
    }

    private static void drawText(String s, int x, int y, int color, float a) {
        int c = al(color | 0xFF000000, a);
        if (((c >>> 24) & 255) < 5) return; // font renderer draws alpha < 4 as opaque
        GlStateManager.enableBlend();
        mc.fontRendererObj.drawString(s, x, y, c);
    }

    /** Radial glow: full color in the middle, transparent at the rim. */
    private static void softEllipse(float cx, float cy, float rx, float ry, int rgb, float a) {
        int seg = 48;
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        color(rgb, a);
        GL11.glVertex2f(cx, cy);
        color(rgb, 0F);
        for (int i = 0; i <= seg; i++) {
            double t = Math.PI * 2 * i / seg;
            GL11.glVertex2d(cx + Math.cos(t) * rx, cy + Math.sin(t) * ry);
        }
        GL11.glEnd();
    }

    private static void color(int rgb, float a) {
        GL11.glColor4f(((rgb >> 16) & 255) / 255F, ((rgb >> 8) & 255) / 255F, (rgb & 255) / 255F, clamp01(a));
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float clamp01(float v) {
        return v < 0F ? 0F : (v > 1F ? 1F : v);
    }

    private static float easeOut(float t) {
        float f = 1F - clamp01(t);
        return 1F - f * f * f;
    }

    private static float easeInOut(float t) {
        t = clamp01(t);
        return t < 0.5F ? 4F * t * t * t : 1F - (float) Math.pow(-2F * t + 2F, 3) / 2F;
    }

    private static int al(int color, float a) {
        int na = (int) (((color >>> 24) & 255) * clamp01(a));
        return (na << 24) | (color & 0x00FFFFFF);
    }
}

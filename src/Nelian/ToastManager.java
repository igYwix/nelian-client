package client.Nelian;

import client.Nelian.Render.RenderUtil;
import client.Nelian.gui.NelianInterface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

public class ToastManager {
	 private static final Minecraft mc = Minecraft.getMinecraft();
	 private static String toastMessage = null;
	 private static String toastAltMessage = null;
	    private static long toastShowTime = 0L;
	    private static final long hold = 3000L;
	    private static final long complete = 380L;
	    private static final long fuckoff = 240L;
	    
	public static void showmessage(String message, String altMessage)
	{
			toastMessage = message;
	        toastAltMessage = altMessage;
	        toastShowTime = System.currentTimeMillis();
	}
	

    public static void renderToast() {
        if (toastMessage == null) return;

        long now = System.currentTimeMillis();
        long elapsed = now - toastShowTime;
        long total = complete + hold + fuckoff;

        if (elapsed >= total) {
            toastMessage = null;
            toastAltMessage = null;
            return;
        }

        float p;
        boolean closing = elapsed > complete + hold;
        if (closing) {
            float ct = (float) (elapsed - complete - hold) / (float) fuckoff;
            p = 1.0F - ease(clamp01(ct));
        } else {
            float ot = (float) elapsed / (float) complete;
            p = ease(clamp01(ot));
        }

        if (p <= 0.01F) return;

        ScaledResolution sr = new ScaledResolution(mc);
        int screenW = sr.getScaledWidth();
        int screenH = sr.getScaledHeight();

        int pad = 8;
        int textW = mc.fontRendererObj.getStringWidth(toastMessage);
        int altW = toastAltMessage != null ? mc.fontRendererObj.getStringWidth(toastAltMessage) : 0;
        int contentW = Math.max(textW, altW);
        int cardW = Math.max(120, contentW + pad * 2 + 6);
        int cardH = toastAltMessage != null ? 34 : 22;
        int margin = 8;
        int targetX = screenW - cardW - margin;
        int targetY = screenH - cardH - margin;
        int slide = (int) ((1.0F - p) * (cardW + 30));
        int x = targetX + slide;
        int y = targetY;
        int panelcolor = NelianInterface.colorpanelbackground;
        int titlecolor = NelianInterface.colortitle;
        int desccolor = NelianInterface.colordesc;
        int accent = 0xFF6F5FD0;
        RenderUtil.roundedRectangle(x - 2, y + 3, cardW + 4, cardH + 2, 10, al(0x55000000, p));
        RenderUtil.roundedRectangle(x, y, cardW, cardH, 8, (0xC8 << 24) | (panelcolor & 0x00FFFFFF));
        RenderUtil.roundedRectangle(x + 1, y + 5, 2, cardH - 10, 1, al(accent, p));
        if (p > 0.15F) {
            int tx = x + pad + 4;
            int ty = y + (toastAltMessage != null ? 6 : (cardH - 8) / 2);
            mc.fontRendererObj.drawString(toastMessage, tx, ty, al(titlecolor, p));

            if (toastAltMessage != null) {
                mc.fontRendererObj.drawString(toastAltMessage, tx, ty + 12, al(desccolor, p));
            }
        }
    }
    private static float clamp01(float v) {
        return v < 0F ? 0F : (v > 1F ? 1F : v);
    }

    private static float ease(float t) {
        float f = 1F - t;
        return 1F - f * f * f;
    }
    
    private static int al(int color, float a) {
        int na = (int) (((color >>> 24) & 255) * clamp01(a));
        return (na << 24) | (color & 0x00FFFFFF);
    }
    
    
	
}

package client.Nelian.gui;

import client.Nelian.Render.ShaderRect;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.gui.FontRenderer;

public final class GuiSlider {
    private static final int KNOB_SIZE = 10;
    private static final float SMOOTHING = 0.35F;
    private float renderedValue = Float.NaN;

    public float getRenderedValue(float fallback) {
        return Float.isNaN(this.renderedValue) ? fallback : this.renderedValue;
    }

    public float draw(FontRenderer font, String label, String valueText, float value,
                      float min, float max, int x, int y, int width, int height,
                      int mouseX, int mouseY) {
        if (Float.isNaN(this.renderedValue)) this.renderedValue = value;
        this.renderedValue += (value - this.renderedValue) * SMOOTHING;
        if (Math.abs(value - this.renderedValue) < 0.04F) this.renderedValue = value;

        boolean hovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
        ShaderRect.draw(x, y, width, height, GuiStyle.RADIUS, GuiStyle.RADIUS, hovered ? GuiStyle.Theme.CARD_HOVER : GuiStyle.Theme.CARD,
                hovered ? GuiStyle.Theme.CARD_HOVER : GuiStyle.Theme.CARD, 0, 0.0F, 0.0F);
        font.drawString(label, x + 14, y + 5, GuiStyle.Theme.TEXT, false);
        font.drawString(valueText, x + width - 14 - font.getStringWidth(valueText), y + 5, GuiStyle.Theme.DESC, false);

        int trackX = x + 14;
        int trackWidth = width - 28;
        int trackY = y + height - 11;
        float ratio = clamp01((this.renderedValue - min) / (max - min));
        float knobX = trackX + (trackWidth - KNOB_SIZE) * ratio;
        GuiStyle.pill(trackX, trackY + 0.5F, trackWidth, 3, 0x30FFFFFF);
        float fill = knobX + KNOB_SIZE / 2.0F - trackX;
        if (fill > 0) GuiStyle.pill(trackX, trackY + 0.5F, fill, 3, GuiStyle.Theme.TOGGLE_ON);
        ShaderRect.draw(knobX, trackY - 3, KNOB_SIZE, KNOB_SIZE, KNOB_SIZE / 2.0F, KNOB_SIZE / 2.0F,
                0xFFFFFFFF, 0xFFFFFFFF, 0, 0.0F, 0.0F);
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        return this.renderedValue;
    }

    public static boolean hitTest(int mouseX, int mouseY, int x, int y, int width, int height,
                                  float displayedValue, float min, float max) {
        int trackX = x + 14;
        int trackWidth = width - 28;
        int trackY = y + height - 11;
        float ratio = clamp01((displayedValue - min) / (max - min));
        int knobX = trackX + Math.round((trackWidth - KNOB_SIZE) * ratio);
        boolean overTrack = mouseX >= trackX - 2 && mouseX <= trackX + trackWidth + 2
                && mouseY >= trackY - 4 && mouseY <= trackY + 8;
        boolean overKnob = mouseX >= knobX - 3 && mouseX <= knobX + KNOB_SIZE + 3
                && mouseY >= trackY - 5 && mouseY <= trackY + KNOB_SIZE + 2;
        return overTrack || overKnob;
    }

    public static int valueFromMouse(int mouseX, int x, int width, int min, int max) {
        int trackX = x + 14;
        int travel = width - 28 - KNOB_SIZE;
        float ratio = travel <= 0 ? 0.0F : (mouseX - trackX - KNOB_SIZE / 2.0F) / (float)travel;
        ratio = clamp01(ratio);
        if (ratio < 0.04F) ratio = 0.0F;
        else if (ratio > 0.96F) ratio = 1.0F;
        return min + Math.round((max - min) * ratio);
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}

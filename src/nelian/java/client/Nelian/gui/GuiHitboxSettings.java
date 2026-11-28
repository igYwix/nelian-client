package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Hitboxes settings (mod 0), same layout as the 1.8.9 page: Appearance and Display. */
public class GuiHitboxSettings extends SettingsPage {
    private static final int CARD_W = 210, GAP = 15;
    private static final int ROW_A = 26, LABEL_B = ROW_A + 34 + 16, ROW_B = LABEL_B + 16, ROW_C = ROW_B + 34 + ROW_GAP;

    public GuiHitboxSettings(Screen parent) {
        super(parent, "Hitboxes");
    }

    private int contentW() { return CARD_W * 3 + GAP * 2; }
    private int colW() { return (contentW() - ROW_GAP) / 2; }
    private int colX(int col) { return startX() + col * (colW() + ROW_GAP); }

    @Override
    protected float contentHeight() {
        return ROW_C + CARD_H + 20;
    }

    private static int color() {
        return (Math.round(Nelianoptions.hitboxAlpha * 255) & 255) << 24 | (Math.round(Nelianoptions.hitboxRed * 255) & 255) << 16
                | (Math.round(Nelianoptions.hitboxGreen * 255) & 255) << 8 | (Math.round(Nelianoptions.hitboxBlue * 255) & 255);
    }

    private static void setColor(int c) {
        Nelianoptions.hitboxRed = ((c >> 16) & 0xFF) / 255.0f;
        Nelianoptions.hitboxGreen = ((c >> 8) & 0xFF) / 255.0f;
        Nelianoptions.hitboxBlue = (c & 0xFF) / 255.0f;
        Nelianoptions.hitboxAlpha = ((c >> 24) & 0xFF) / 255.0f;
    }

    @Override
    protected void build() {
        int top = top();
        addSection("Appearance", startX(), top);
        addColor("Color", colX(0), top + ROW_A - 10, colW(), GuiHitboxSettings::color, GuiHitboxSettings::setColor);
        addInlineSlider("Line Thickness", colX(1), top + ROW_A - 10, colW(), () -> Nelianoptions.hitboxLineThickness,
                v -> Nelianoptions.hitboxLineThickness = v, 1, 5, v -> String.format(java.util.Locale.ROOT, "%.1f", (float) v));
        addSection("Display", startX(), top + LABEL_B - 10);
        addToggle("Solid Color", colX(0), top + ROW_B - 10, colW(), () -> Nelianoptions.hitboxUseCustomColor, () -> Nelianoptions.hitboxUseCustomColor ^= true);
        addToggle("Eye Level", colX(1), top + ROW_B - 10, colW(), () -> Nelianoptions.hitboxShowEyeHeight, () -> Nelianoptions.hitboxShowEyeHeight ^= true);
        addToggle("Look Direction", colX(0), top + ROW_C - 10, colW(), () -> Nelianoptions.hitboxShowLookVector, () -> Nelianoptions.hitboxShowLookVector ^= true);
    }

    @Override
    protected void drawExtra(GuiGraphics g, int mouseX, int mouseY) {
        if (!Nelianoptions.hitboxUseCustomColor) {
            String note = "Turn on Solid Color to use a custom colour.";
            Draw.text(g, note, startX() + contentW() - Draw.width(note), top(), GuiStyle.Theme.DESC);
        }
    }
}

package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.hud.HudBackdrop;
import client.Nelian.hud.HudElement;
import client.Nelian.hud.NelianHud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Keystrokes settings (mod 7), same layout as the 1.8.9 page. */
public class GuiKeystrokesSettings extends SettingsPage {
    private static final int CARD_W = 210, GAP = 15;
    /** Row y of each section (keys, size, colours, display) relative to the list top. */
    private static final int[] SECTION_Y = {16, 126, 186, 296};
    private static final int PREVIEW_Y = 344;
    private static final String[] SECTION_NAMES = {"Keys", "Size", "Colors", "Display"};

    public GuiKeystrokesSettings(Screen parent) {
        super(parent, "Keystrokes");
    }

    private int contentW() { return CARD_W * 3 + GAP * 2; }
    private int colW() { return (contentW() - ROW_GAP) / 2; }
    private int cellX(int i) { return startX() + (i % 2) * (colW() + ROW_GAP); }
    private int cellY(int section, int i) { return top() + SECTION_Y[section] + (i / 2) * (CARD_H + ROW_GAP); }

    @Override
    protected float contentHeight() {
        return PREVIEW_Y + 110;
    }

    @Override
    protected void build() {
        for (int s = 0; s < SECTION_NAMES.length; s++) addSection(SECTION_NAMES[s], startX(), top() + SECTION_Y[s] - 14);
        addToggle("WASD", cellX(0), cellY(0, 0), colW(), () -> Nelianoptions.keystrokesShowWASD, () -> Nelianoptions.keystrokesShowWASD ^= true);
        addToggle("Space Bar", cellX(1), cellY(0, 1), colW(), () -> Nelianoptions.keystrokesShowSpace, () -> Nelianoptions.keystrokesShowSpace ^= true);
        addToggle("Left Mouse", cellX(2), cellY(0, 2), colW(), () -> Nelianoptions.keystrokesShowLMB, () -> Nelianoptions.keystrokesShowLMB ^= true);
        addToggle("Right Mouse", cellX(3), cellY(0, 3), colW(), () -> Nelianoptions.keystrokesShowRMB, () -> Nelianoptions.keystrokesShowRMB ^= true);

        addSlider("Key Size", cellX(0), cellY(1, 0), colW(), () -> Nelianoptions.keystrokesKeySize, v -> Nelianoptions.keystrokesKeySize = v, 15, 60);
        addSlider("Gap", cellX(1), cellY(1, 1), colW(), () -> Nelianoptions.keystrokesGap, v -> Nelianoptions.keystrokesGap = v, 0, 15);

        addColor("Key Color", cellX(0), cellY(2, 0), colW(), () -> Nelianoptions.keystrokesColorNormal, c -> Nelianoptions.keystrokesColorNormal = c);
        addColor("Pressed Color", cellX(1), cellY(2, 1), colW(), () -> Nelianoptions.keystrokesColorPressed, c -> Nelianoptions.keystrokesColorPressed = c);
        addColor("Text Color", cellX(2), cellY(2, 2), colW(), () -> Nelianoptions.keystrokesColorText, c -> Nelianoptions.keystrokesColorText = c);
        addToggle("Rounded Corners", cellX(3), cellY(2, 3), colW(), () -> Nelianoptions.keystrokesRoundedCorners, () -> Nelianoptions.keystrokesRoundedCorners ^= true);

        addToggle("Show CPS", cellX(0), cellY(3, 0), colW(), () -> Nelianoptions.keystrokesShowCPS, () -> Nelianoptions.keystrokesShowCPS ^= true);
        addToggle("Background", cellX(1), cellY(3, 1), colW(), () -> Nelianoptions.keystrokesBackground, () -> Nelianoptions.keystrokesBackground ^= true);
        addSection("Preview", startX(), top() + PREVIEW_Y);
    }

    @Override
    protected void drawExtra(GuiGraphics g, int mouseX, int mouseY) {
        // the in-game widget itself, so the preview always matches the HUD
        HudElement e = null;
        for (HudElement h : NelianHud.ELEMENTS) if (h.name.equals("Keystrokes")) e = h;
        if (e == null) return;
        int w = e.width(true), h = e.height(true);
        if (w <= 0 || h <= 0) return;
        float s = Math.min(1.0F, Math.min(contentW() * 0.8F / w, 86.0F / h));
        float x = startX() + (contentW() - w * s) / 2.0F, y = top() + PREVIEW_Y + 14 + (86 - h * s) / 2.0F;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        HudBackdrop.suppressed = true;
        try {
            e.draw(g, true);
        } finally {
            HudBackdrop.suppressed = false;
            g.pose().popMatrix();
        }
    }
}

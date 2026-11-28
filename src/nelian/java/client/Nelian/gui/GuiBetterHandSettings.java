package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import net.minecraft.client.gui.screens.Screen;

/**
 * Better First Person settings (mod 14), same layout as the 1.8.9 {@code Guihandsettings}: Size,
 * Position, Options. The 1.8.9 Wave Overlay rows are left out until the overlay is ported.
 */
public class GuiBetterHandSettings extends SettingsPage {
    private static final int CARD = 38;

    public GuiBetterHandSettings(Screen parent) {
        super(parent, "Better First Person");
    }

    private int colW() { return (PANEL_W - 40 - ROW_GAP) / 2; }
    private int slotX(int slot) { return panelX() + 20 + (slot % 2) * (colW() + ROW_GAP); }

    private int slotY(int slot) {
        int row = slot / 2;
        int y = panelY() + 55 + 5 + 14 + row * (CARD + ROW_GAP);
        if (row >= 1) y += 16;
        if (row >= 2) y += 16;
        return y;
    }

    @Override
    protected float contentHeight() {
        return slotY(4) + CARD + 20 - (panelY() + 55);
    }

    @Override
    protected void build() {
        int x = panelX() + 20, w = colW();
        addSection("Size", x, slotY(0) - 14);
        addSection("Position", x, slotY(2) - 14);
        addSection("Options", x, slotY(4) - 14);
        addTallSlider("Item Scale", slotX(0), slotY(0), w, () -> Nelianoptions.handItemScale, v -> Nelianoptions.handItemScale = v, 10, 300, v -> v + "%");
        addTallSlider("Arm Scale", slotX(1), slotY(1), w, () -> Nelianoptions.handArmScale, v -> Nelianoptions.handArmScale = v, 10, 300, v -> v + "%");
        addTallSlider("Height", slotX(2), slotY(2), w, () -> Nelianoptions.handHeight, v -> Nelianoptions.handHeight = v, -50, 50, GuiBetterHandSettings::signed);
        addTallSlider("Distance", slotX(3), slotY(3), w, () -> Nelianoptions.handDistance, v -> Nelianoptions.handDistance = v, -50, 50, GuiBetterHandSettings::signed);
        addCardToggle("Better Hand", "Custom first person renderer.", slotX(4), slotY(4), w, CARD,
                () -> Nelianoptions.betterHandEnabled, () -> Nelianoptions.betterHandEnabled ^= true);
    }

    private static String signed(int v) {
        return v > 0 ? "+" + v : String.valueOf(v);
    }
}

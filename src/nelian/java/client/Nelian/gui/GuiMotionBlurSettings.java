package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import net.minecraft.client.gui.screens.Screen;

/** Motion Blur settings (mod 17), same layout as the 1.8.9 page. */
public class GuiMotionBlurSettings extends SettingsPage {
    public GuiMotionBlurSettings(Screen parent) {
        super(parent, "Motion Blur");
    }

    @Override
    protected float contentHeight() {
        return 0;
    }

    @Override
    protected void build() {
        int rx = panelX() + 20, ry = panelY() + 58, rw = PANEL_W - 40;
        addCardToggle("Enabled", "Turn motion blur on or off.", rx, ry, rw, 52, () -> Nelianoptions.motionBlurEnabled, () -> Nelianoptions.motionBlurEnabled ^= true);
        addTallSlider("Blur Strength", rx, ry + 64, rw, () -> Nelianoptions.motionBlurStrength, v -> Nelianoptions.motionBlurStrength = v, 10, 95, v -> v + "%");
    }
}

package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import net.minecraft.client.gui.screens.Screen;

/** Better Chat settings (mod 13), same layout as the 1.8.9 page. */
public class GuiBetterChatSettings extends SettingsPage {
    public GuiBetterChatSettings(Screen parent) {
        super(parent, "Better Chat");
    }

    @Override
    protected float contentHeight() {
        return 180 + 5 * 44 + 4;
    }

    @Override
    protected void build() {
        int rx = panelX() + 20, ry = panelY() + 58, rw = PANEL_W - 40;
        int half = (rw - 12) / 2, half2 = rw - half - 12;
        addCardToggle("Show Background", "Keep the panel visible while chat is closed.", rx, ry, rw, 52,
                () -> Nelianoptions.chatBackgroundWhenClosed, () -> Nelianoptions.chatBackgroundWhenClosed ^= true);
        addCardToggle("Open Animation", "Fade and scale on open.", rx, ry + 60, half, 52,
                () -> Nelianoptions.betterChatAnimation, () -> Nelianoptions.betterChatAnimation ^= true);
        addCardToggle("Player Heads", "Show skin heads in chat.", rx + half + 12, ry + 60, half2, 52,
                () -> Nelianoptions.betterChatPlayerHeads, () -> Nelianoptions.betterChatPlayerHeads ^= true);
        addCardSegment("Textbox Alignment", "Align chat input text.", rx, ry + 120, half, "Left", "Center",
                () -> Nelianoptions.betterChatInputCentered, () -> Nelianoptions.betterChatInputCentered = false, () -> Nelianoptions.betterChatInputCentered = true);
        addCardSegment("Chat Theme", "Dark or light chat panel.", rx + half + 12, ry + 120, half2, "Dark", "Light",
                () -> Nelianoptions.betterChatLightTheme, () -> Nelianoptions.betterChatLightTheme = false, () -> Nelianoptions.betterChatLightTheme = true);
        addTallSlider("Chat Width", rx, ry + 180, rw, () -> Nelianoptions.betterChatWidth, v -> Nelianoptions.betterChatWidth = v, 160, 500, String::valueOf);
        addTallSlider("Chat Height", rx, ry + 224, rw, () -> Nelianoptions.betterChatHeight, v -> Nelianoptions.betterChatHeight = v, 45, 250, String::valueOf);
        addTallSlider("Background Opacity", rx, ry + 268, rw, () -> Nelianoptions.betterChatBackgroundOpacity, v -> Nelianoptions.betterChatBackgroundOpacity = v, 0, 220, String::valueOf);
        addTallSlider("Corner Radius", rx, ry + 312, rw, () -> Nelianoptions.betterChatCornerRadius, v -> Nelianoptions.betterChatCornerRadius = v, 0, 16, String::valueOf);
        addTallSlider("Animation Duration", rx, ry + 356, rw, () -> Nelianoptions.betterChatFadeDuration, v -> Nelianoptions.betterChatFadeDuration = v, 100, 1000, v -> v + " ms");
    }
}

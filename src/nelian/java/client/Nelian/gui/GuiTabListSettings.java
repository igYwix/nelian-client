package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.TabListHud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Tab List settings (mod 25), same layout as the 1.8.9 page. */
public class GuiTabListSettings extends SettingsPage {
    private static final int LW = 300;
    private static int previewBg = 0;

    public GuiTabListSettings(Screen parent) {
        super(parent, "Tab List");
    }

    private int rx() { return panelX() + 20; }
    private int ry() { return panelY() + 58; }

    @Override
    protected float contentHeight() {
        return 536 + 38 + 4;
    }

    @Override
    protected void build() {
        int rx = rx(), ry = ry(), rx2 = rx + LW + 14, rw2 = PANEL_W - 40 - LW - 14;
        addSection("PREVIEW", rx, ry);
        int cw = (LW - 5 * 4) / 6;
        for (int i = 0; i < PreviewBackgrounds.NAMES.length; i++) {
            final int bg = i;
            addChip(PreviewBackgrounds.NAMES[i], rx + i * (cw + 4), ry + 144, cw, 28, () -> previewBg == bg, () -> previewBg = bg);
        }
        addSection("STYLE", rx, ry + 182);
        addTallSlider("Corner Radius", rx, ry + 198, LW, () -> Nelianoptions.tabHudRadius, v -> Nelianoptions.tabHudRadius = v, 0, 12, String::valueOf);
        addTallSlider("Background Opacity", rx, ry + 242, LW, () -> Nelianoptions.tabHudOpacity, v -> Nelianoptions.tabHudOpacity = v, 0, 100, v -> v + "%");
        addTallSlider("Scale", rx, ry + 286, LW, () -> Math.round(Nelianoptions.tabHudScale * 100.0F), v -> Nelianoptions.tabHudScale = v / 100.0F, 50, 200, v -> v + "%");

        addSection("OPTIONS", rx2, ry);
        addCardToggle("Rounded Corners", "Soft corners on the panel.", rx2, ry + 16, rw2, 48, () -> Nelianoptions.tabHudRounded, () -> Nelianoptions.tabHudRounded ^= true);
        addCardToggle("Row Backgrounds", "Light box behind each player.", rx2, ry + 70, rw2, 48, () -> Nelianoptions.tabHudRowBackground, () -> Nelianoptions.tabHudRowBackground ^= true);
        addCardToggle("Player Heads", "Show the skin face next to names.", rx2, ry + 124, rw2, 48, () -> Nelianoptions.tabHudHeads, () -> Nelianoptions.tabHudHeads ^= true);
        addCardToggle("Highlight Self", "Tint your own row.", rx2, ry + 178, rw2, 48, () -> Nelianoptions.tabHudHighlightSelf, () -> Nelianoptions.tabHudHighlightSelf ^= true);
        addCardToggle("Text Shadow", "Shadow behind all text.", rx2, ry + 232, rw2, 48, () -> Nelianoptions.tabHudShadow, () -> Nelianoptions.tabHudShadow ^= true);
        addCardToggle("Header & Footer", "Show the server header/footer.", rx2, ry + 286, rw2, 48, () -> Nelianoptions.tabHudHeaderFooter, () -> Nelianoptions.tabHudHeaderFooter ^= true);
        addSection("PING", rx2, ry + 346);
        addCardToggle("Show Ping", "Show each player's latency.", rx2, ry + 362, rw2, 48, () -> Nelianoptions.tabHudPing, () -> Nelianoptions.tabHudPing ^= true);
        addCardToggle("Numeric Ping", "Show ms instead of bars.", rx2, ry + 416, rw2, 48, () -> Nelianoptions.tabHudPingNumber, () -> Nelianoptions.tabHudPingNumber ^= true);
        addSection("LAYOUT", rx2, ry + 476);
        addTallSlider("Row Height", rx2, ry + 492, rw2, () -> Nelianoptions.tabHudRowHeight, v -> Nelianoptions.tabHudRowHeight = v, 9, 16, String::valueOf);
        addTallSlider("Players Per Column", rx2, ry + 536, rw2, () -> Nelianoptions.tabHudColumnRows, v -> Nelianoptions.tabHudColumnRows = v, 10, 30, String::valueOf);
    }

    @Override
    protected void drawExtra(GuiGraphics g, int mouseX, int mouseY) {
        int x = rx(), y = ry() + 16, w = LW, h = 120;
        PreviewBackgrounds.draw(g, x, y, w, h, previewBg);
        g.enableScissor(x, y, x + w, y + h);
        TabListHud.drawPreview(g, x, y, w, h);
        g.disableScissor();
        PreviewBackgrounds.frame(g, x, y, w, h);
    }
}

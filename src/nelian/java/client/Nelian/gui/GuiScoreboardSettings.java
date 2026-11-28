package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.ScoreboardHud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Scoreboard HUD settings (mod 24), same layout as the 1.8.9 page. */
public class GuiScoreboardSettings extends SettingsPage {
    private static final int LW = 300;
    private static int previewBg = 0;

    public GuiScoreboardSettings(Screen parent) {
        super(parent, "Scoreboard");
    }

    private int rx() { return panelX() + 20; }
    private int ry() { return panelY() + 58; }
    private int rx2() { return rx() + LW + 14; }
    private int rw2() { return PANEL_W - 40 - LW - 14; }

    @Override
    protected float contentHeight() {
        return 0;
    }

    @Override
    protected void build() {
        int rx = rx(), ry = ry(), rx2 = rx2(), rw2 = rw2();
        addSection("PREVIEW", rx, ry);
        int cw = (LW - 5 * 4) / 6;
        for (int i = 0; i < PreviewBackgrounds.NAMES.length; i++) {
            final int bg = i;
            addChip(PreviewBackgrounds.NAMES[i], rx + i * (cw + 4), ry + 144, cw, 28, () -> previewBg == bg, () -> previewBg = bg);
        }
        addSection("STYLE", rx, ry + 182);
        addTallSlider("Corner Radius", rx, ry + 198, LW, () -> Nelianoptions.scoreboardHudRadius, v -> Nelianoptions.scoreboardHudRadius = v, 0, 12, String::valueOf);
        addTallSlider("Background Opacity", rx, ry + 242, LW, () -> Nelianoptions.scoreboardHudOpacity, v -> Nelianoptions.scoreboardHudOpacity = v, 0, 100, v -> v + "%");
        addTallSlider("Scale", rx, ry + 286, LW, () -> Math.round(Nelianoptions.scoreboardHudScale * 100.0F), v -> Nelianoptions.scoreboardHudScale = v / 100.0F, 50, 300, v -> v + "%");

        addSection("OPTIONS", rx2, ry);
        addCardToggle("Show Numbers", "Show the score numbers.", rx2, ry + 16, rw2, 48, () -> Nelianoptions.scoreboardHudNumbers, () -> Nelianoptions.scoreboardHudNumbers ^= true);
        addCardColor("Number Color", rx2, ry + 70, rw2, 48, () -> Nelianoptions.scoreboardHudNumberColor, c -> Nelianoptions.scoreboardHudNumberColor = c & 0xFFFFFF);
        addCardToggle("Background", "Dark box behind the lines.", rx2, ry + 124, rw2, 48, () -> Nelianoptions.scoreboardHudBackground, () -> Nelianoptions.scoreboardHudBackground ^= true);
        addCardToggle("Rounded Corners", "Soft corners on the background.", rx2, ry + 178, rw2, 48, () -> Nelianoptions.scoreboardHudRounded, () -> Nelianoptions.scoreboardHudRounded ^= true);
        addCardToggle("Text Shadow", "Shadow behind all text.", rx2, ry + 232, rw2, 48, () -> Nelianoptions.scoreboardHudShadow, () -> Nelianoptions.scoreboardHudShadow ^= true);
        addCardToggle("Show Title", "Show the objective title.", rx2, ry + 286, rw2, 48, () -> Nelianoptions.scoreboardHudShowTitle, () -> Nelianoptions.scoreboardHudShowTitle ^= true);
    }

    @Override
    protected void drawExtra(GuiGraphics g, int mouseX, int mouseY) {
        int x = rx(), y = ry() + 16, w = LW, h = 120;
        PreviewBackgrounds.draw(g, x, y, w, h, previewBg);
        ScoreboardHud.Layout l = ScoreboardHud.buildLayout(null, true);
        float s = Math.min(Nelianoptions.scoreboardHudScale, Math.min((w - 24F) / l.width, (h - 24F) / l.height));
        ScoreboardHud.draw(g, l, Math.round(x + w - 12 - l.width * s), Math.round(y + (h - l.height * s) / 2F), s);
        PreviewBackgrounds.frame(g, x, y, w, h);
    }
}

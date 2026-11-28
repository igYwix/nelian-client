package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.NelianSky;
import client.Nelian.Render.SkyStyles;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * Time Changer settings (mod 16), same layout as the 1.8.9 page. Normal: presets, time slider,
 * freeze, smooth. Advanced: time slider, live sky preview, the nine skies, the selected sky's
 * three sliders and animation speed, its four colours (select one, edit it with R/G/B), reset.
 */
public class GuiTimeChangerSettings extends SettingsPage {
    private static final String[] PRESETS = {"Sunrise", "Day", "Noon", "Sunset", "Night", "Midnight"};
    private static final int[] TICKS = {23000, 1000, 6000, 12000, 13000, 18000};
    private static final int LW = 300, PREVIEW_H = 190;
    private int selectedColor;

    public GuiTimeChangerSettings(Screen parent) {
        super(parent, "Time Changer");
    }

    @Override
    protected float contentHeight() {
        return Nelianoptions.timeChangerAdvanced ? 690.0F : 282.0F;
    }

    private int rx() { return panelX() + 20; }
    private int ry() { return panelY() + 58; }

    @Override
    protected void build() {
        int rx = rx(), ry = ry(), rw = PANEL_W - 40;
        addCardToggle("Enable Time Changer", "Change world's time.", rx, ry, rw, 52,
                () -> Nelianoptions.timeChangerEnabled, () -> Nelianoptions.timeChangerEnabled ^= true);
        addCardSegment("Mode", "Normal uses vanilla time. Advanced adds shader skies.", rx, ry + 60, rw, "Normal", "Advanced",
                () -> Nelianoptions.timeChangerAdvanced, () -> Nelianoptions.timeChangerAdvanced = false, () -> Nelianoptions.timeChangerAdvanced = true);
        if (Nelianoptions.timeChangerAdvanced) buildAdvanced(rx, ry, rw);
        else buildNormal(rx, ry, rw);
    }

    private void buildNormal(int rx, int ry, int rw) {
        addSection("PRESETS", rx, ry + 120);
        int cw = (rw - 5 * 6) / 6;
        for (int i = 0; i < PRESETS.length; i++) {
            final int t = TICKS[i];
            addChip(PRESETS[i], rx + i * (cw + 6), ry + 136, cw, 34, () -> Nelianoptions.timeChangerTime == t, () -> Nelianoptions.timeChangerTime = t);
        }
        timeSlider(rx, ry + 180, rw);
        int hw = (rw - 12) / 2;
        freezeAndSmooth(rx, ry + 230, hw, rx + hw + 12, ry + 230, rw - hw - 12);
    }

    private void buildAdvanced(int rx, int ry, int rw) {
        timeSlider(rx, ry + 120, rw);
        int top = ry + 170, rx2 = rx + LW + 14, rw2 = rw - LW - 14;
        int sky = Nelianoptions.skyStyle;

        addSection("SKY", rx, top + 202);
        int cols = 3, cw = (LW - (cols - 1) * 6) / cols;
        for (int i = 0; i < SkyStyles.STYLE_NAMES.length; i++) {
            final int style = i;
            addChip(SkyStyles.STYLE_NAMES[i], rx + (i % cols) * (cw + 6), top + 218 + (i / cols) * 34, cw, 28,
                    () -> Nelianoptions.skyStyle == style, () -> SkyStyles.selectStyle(style));
        }
        int rows = (SkyStyles.STYLE_NAMES.length + cols - 1) / cols;
        int st = top + 218 + rows * 34 + 8;
        addSection(SkyStyles.STYLE_NAMES[sky].toUpperCase(Locale.ROOT) + " SETTINGS", rx, st);
        String[] params = SkyStyles.PARAM_NAMES[sky];
        addTallSlider(params[0], rx, st + 16, LW, () -> Nelianoptions.skyParamA, v -> Nelianoptions.skyParamA = v, 0, 100, v -> v + "%");
        addTallSlider(params[1], rx, st + 60, LW, () -> Nelianoptions.skyParamB, v -> Nelianoptions.skyParamB = v, 0, 100, v -> v + "%");
        addTallSlider(params[2], rx, st + 104, LW, () -> Nelianoptions.skyParamC, v -> Nelianoptions.skyParamC = v, 0, 100, v -> v + "%");
        addTallSlider("Animation Speed", rx, st + 148, LW, () -> Nelianoptions.skyCycleSpeed, v -> Nelianoptions.skyCycleSpeed = v, 10, 300, v -> v + "%");

        addSection("SKY COLORS", rx2, top);
        int cardW = (rw2 - 6) / 2;
        for (int i = 0; i < 4; i++) {
            final int slot = i;
            addSwatchCard(SkyStyles.COLOR_NAMES[sky][i], rx2 + (i % 2) * (cardW + 6), top + 16 + (i / 2) * 46, cardW, 40,
                    () -> getColor(slot), () -> selectedColor == slot, () -> selectedColor = slot);
        }
        addSection("EDIT " + SkyStyles.COLOR_NAMES[sky][selectedColor].toUpperCase(Locale.ROOT), rx2, top + 112);
        addTallSlider("Red", rx2, top + 128, rw2, () -> (getColor(selectedColor) >> 16) & 255,
                v -> setColor(selectedColor, (getColor(selectedColor) & 0x00FFFF) | (v << 16)), 0, 255, String::valueOf);
        addTallSlider("Green", rx2, top + 172, rw2, () -> (getColor(selectedColor) >> 8) & 255,
                v -> setColor(selectedColor, (getColor(selectedColor) & 0xFF00FF) | (v << 8)), 0, 255, String::valueOf);
        addTallSlider("Blue", rx2, top + 216, rw2, () -> getColor(selectedColor) & 255,
                v -> setColor(selectedColor, (getColor(selectedColor) & 0xFFFF00) | v), 0, 255, String::valueOf);
        freezeAndSmooth(rx2, top + 264, rw2, rx2, top + 322, rw2);
        addChip("Reset " + SkyStyles.STYLE_NAMES[sky], rx2, top + 386, rw2, 28, () -> false, SkyStyles::resetStyle);
    }

    private void timeSlider(int x, int y, int w) {
        addTallSlider("Time of Day", x, y, w, () -> Nelianoptions.timeChangerTime, v -> Nelianoptions.timeChangerTime = v, 0, 23999,
                GuiTimeChangerSettings::timeText);
    }

    private void freezeAndSmooth(int x1, int y1, int w1, int x2, int y2, int w2) {
        addCardToggle("Freeze Time", "Stop the clock at this time.", x1, y1, w1, 52,
                () -> Nelianoptions.timeChangerFreeze, () -> Nelianoptions.timeChangerFreeze ^= true);
        addCardToggle("Smooth Transition", "Fade between times.", x2, y2, w2, 52,
                () -> Nelianoptions.timeChangerSmooth, () -> Nelianoptions.timeChangerSmooth ^= true);
    }

    @Override
    protected void drawExtra(GuiGraphics g, int mouseX, int mouseY) {
        if (!Nelianoptions.timeChangerAdvanced) return;
        int x = rx(), y = ry() + 170, w = LW, h = PREVIEW_H;
        Minecraft mc = Minecraft.getInstance();
        float pixelScale = (float) mc.getWindow().getGuiScale() * fit();
        Draw.roundRect(g, x - 4, y - 4, w + 8, h + 8, 12, 0xFF16171C);
        g.enableScissor(x, y, x + w, y + h);
        NelianSky.drawPreview(g, x, y, w, h, pixelScale);
        g.disableScissor();
        Draw.roundRing(g, x, y, w, h, 8, 1, 0xFF3A3A3A, 0xFF3A3A3A);
        Draw.roundRect(g, x + 8, y + 8, 78, 16, 8, 0x99000000);
        Draw.text(g, "Live preview", x + 14, y + 12, 0xFFFFFFFF);
        String name = SkyStyles.STYLE_NAMES[Nelianoptions.skyStyle];
        int nw = Draw.width(name) + 14;
        Draw.roundRect(g, x + w - 8 - nw, y + 8, nw, 16, 8, 0x99000000);
        Draw.text(g, name, x + w - 8 - nw + 7, y + 12, 0xFFFFFFFF);
    }

    private static int getColor(int i) {
        return switch (i) {
            case 0 -> Nelianoptions.skyZenith;
            case 1 -> Nelianoptions.skyHorizon;
            case 2 -> Nelianoptions.skySun;
            default -> Nelianoptions.skyAurora;
        };
    }

    private static void setColor(int i, int c) {
        c &= 0xFFFFFF;
        switch (i) {
            case 0 -> Nelianoptions.skyZenith = c;
            case 1 -> Nelianoptions.skyHorizon = c;
            case 2 -> Nelianoptions.skySun = c;
            default -> Nelianoptions.skyAurora = c;
        }
    }

    private static String timeText(int ticks) {
        int totalMinutes = (int) ((ticks % 24000) * 60L / 1000L);
        int hour24 = (6 + totalMinutes / 60) % 24;
        int minute = totalMinutes % 60;
        int hour12 = hour24 % 12 == 0 ? 12 : hour24 % 12;
        return String.format(Locale.ROOT, "%d:%02d %s - %d ticks", hour12, minute, hour24 >= 12 ? "PM" : "AM", ticks);
    }
}

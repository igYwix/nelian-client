package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.NametagRenderer;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Nametags settings (mod 2), same layout as the 1.8.9 page: Preview, Display, Background. */
public class GuiNametagSettings extends SettingsPage {
    private static final int CARD_W = 210, GAP = 15;
    private static final int PREVIEW_Y = 14, PREVIEW_H = 48;
    private static final int LABEL_DISPLAY = PREVIEW_Y + PREVIEW_H + 14;
    private static final int ROW_A = LABEL_DISPLAY + 16;
    private static final int ROW_B = ROW_A + CARD_H + ROW_GAP;
    private static final int LABEL_BG = ROW_B + CARD_H + 16;
    private static final int ROW_C = LABEL_BG + 16;
    private static final int ROW_D = ROW_C + CARD_H + ROW_GAP;
    private static final int ROW_E = ROW_D + CARD_H + ROW_GAP;

    public GuiNametagSettings(Screen parent) {
        super(parent, "Nametags");
    }

    private int contentW() { return CARD_W * 3 + GAP * 2; }
    private int colW() { return (contentW() - ROW_GAP) / 2; }
    private int colX(int col) { return startX() + col * (colW() + ROW_GAP); }

    @Override
    protected float contentHeight() {
        return ROW_E + CARD_H + 20;
    }

    @Override
    protected void build() {
        int top = top() - 10;
        addSection("Preview", startX(), top);
        addSection("Display", startX(), top + LABEL_DISPLAY);
        addToggle("Show Own Nametag", colX(0), top + ROW_A, colW(), () -> Nelianoptions.nametagShowOwn, () -> Nelianoptions.nametagShowOwn ^= true);
        addToggle("Text Shadow", colX(1), top + ROW_A, colW(), () -> Nelianoptions.nametagTextShadow, () -> Nelianoptions.nametagTextShadow ^= true);
        addToggle("Through Walls", colX(0), top + ROW_B, colW(), () -> Nelianoptions.nametagThroughWalls, () -> Nelianoptions.nametagThroughWalls ^= true);
        addInlineSlider("Scale", colX(1), top + ROW_B, colW(), () -> Math.round(Nelianoptions.nametagScale * 20.0F),
                v -> Nelianoptions.nametagScale = v / 20.0F, 10, 30, v -> String.format(Locale.ROOT, "%.2fx", v / 20.0F));

        addSection("Background", startX(), top + LABEL_BG);
        addMode("Style", colX(0), top + ROW_C, colW(), () -> NametagRenderer.STYLE_NAMES[Nelianoptions.nametagBackground],
                () -> Nelianoptions.nametagBackground = (Nelianoptions.nametagBackground + 1) % 3,
                () -> Nelianoptions.nametagBackground = (Nelianoptions.nametagBackground + 2) % 3);
        addInlineSlider("Opacity", colX(1), top + ROW_C, colW(), () -> Nelianoptions.nametagBgOpacity, v -> Nelianoptions.nametagBgOpacity = v, 0, 100, v -> v + "%");
        addColor("Color", colX(0), top + ROW_D, colW(), () -> 0xFF000000 | Nelianoptions.nametagBgColor, v -> Nelianoptions.nametagBgColor = v & 0xFFFFFF);
        addInlineSlider("Corner Radius", colX(1), top + ROW_D, colW(), () -> Math.round(Nelianoptions.nametagRadius * 10.0F),
                v -> Nelianoptions.nametagRadius = v / 10.0F, 0, 50, v -> String.format(Locale.ROOT, "%.1f", v / 10.0F));
        addToggle("Border", colX(0), top + ROW_E, colW(), () -> Nelianoptions.nametagBorder, () -> Nelianoptions.nametagBorder ^= true);
    }

    @Override
    protected void drawExtra(GuiGraphics g, int mouseX, int mouseY) {
        int x = startX(), y = top() - 10 + PREVIEW_Y, w = contentW(), h = PREVIEW_H;
        // Neutral mid-tone stands in for the world so both dark and light backgrounds read.
        Draw.roundRect(g, x, y, w, h, 6, 0xFF5C616C);
        Minecraft mc = Minecraft.getInstance();
        String name = mc.player != null ? mc.player.getDisplayName().getString() : mc.getUser().getName();
        boolean badge = mc.player != null && NametagRenderer.hasBadge(mc.player);
        if (!Nelianoptions.nametagsEnabled) {
            String note = "Turn the mod on to use these settings in game.";
            Draw.text(g, note, x + w - Draw.width(note), top() - 10 + LABEL_DISPLAY, Draw.TEXT_FAINT);
        }
        float s = 2.0F * Nelianoptions.nametagScale;
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2.0F, y + h / 2.0F);
        g.pose().scale(s, s);
        g.pose().translate(0.0F, -3.5F);
        NametagRenderer.drawFlat(g, name, badge);
        g.pose().popMatrix();
    }
}

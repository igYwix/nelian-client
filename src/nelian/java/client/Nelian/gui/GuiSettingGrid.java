package client.Nelian.gui;

import client.Nelian.mods.core.Setting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

/**
 * Settings page for mods whose options are {@link Setting}s, port of the 1.8.9 class: section
 * labels and a two-column grid of compact rows (colour box, slider, toggle, option switcher).
 * Values are saved through ModManager.
 *
 * <pre>
 * new GuiSettingGrid(parent, "Block Overlay")
 *         .section("Outline", OUTLINE_COLOR, OUTLINE_WIDTH)
 *         .section("Fill", FILL, FILL_COLOR);
 * </pre>
 */
public class GuiSettingGrid extends SettingsPage {
    private static final int CARD_W = 210, GAP = 15, LABEL_H = 16;

    private record Section(String label, Setting<?>[] settings) { }

    private final List<Section> sections = new ArrayList<>();
    private int contentBottom;

    public GuiSettingGrid(Screen parent, String title) {
        super(parent, title);
    }

    public GuiSettingGrid section(String label, Setting<?>... settings) {
        sections.add(new Section(label, settings));
        return this;
    }

    @Override
    protected boolean isFlexible() { return true; }

    private int rowW() { return isHosted() ? panelW() - 40 : CARD_W * 3 + GAP * 2; }
    private int colW() { return (rowW() - ROW_GAP) / 2; }

    @Override
    protected float contentHeight() {
        build();
        return contentBottom - (panelY() + 55) + 10;
    }

    @Override
    protected void build() {
        int startX = panelX() + 20;
        int y = panelY() + 55 + 5 - 10;
        for (Section s : sections) {
            addSection(s.label(), startX, y + 10);
            y += LABEL_H;
            int col = 0, rowH = CARD_H;
            for (int i = 0; i < s.settings().length; i++) {
                Setting<?> st = s.settings()[i];
                boolean wide = st instanceof Setting.Text;
                if (i > 0 && (col == 0 || wide)) {
                    y += rowH + ROW_GAP;
                    col = 0;
                    rowH = CARD_H;
                }
                addSetting(st, startX + col * (colW() + ROW_GAP), y + 10, wide ? rowW() : colW());
                rowH = Math.max(rowH, wide ? TEXT_H : CARD_H);
                col = wide ? 0 : (col + 1) % 2;
            }
            y += rowH + ROW_GAP + 8;
        }
        contentBottom = y + 10;
    }
}

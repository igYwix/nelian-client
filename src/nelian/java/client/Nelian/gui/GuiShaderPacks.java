package client.Nelian.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gui.screen.ShaderPackScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;

/**
 * Shader packs (Iris, inside the LGPL celeritas.jar) in Nelian's layout. Opened from Video Settings → Renderer.
 * Lists {@code <gameDir>/shaderpacks}; picking one loads it at once, "Off" turns shaders off. The pack's own
 * options stay in Iris's screen ("Pack Options...").
 */
public class GuiShaderPacks extends SettingsPage {
    private static final int COLS = 2;

    private final List<String> packs = new ArrayList<>();
    private String error;
    private int contentBottom;

    public GuiShaderPacks(Screen parent) {
        super(parent, "Shader Packs");
        refresh();
    }

    private void refresh() {
        packs.clear();
        try {
            packs.addAll(Iris.getShaderpacksDirectoryManager().enumerate());
        } catch (IOException e) {
            error = "Could not read the shaderpacks folder: " + e.getMessage();
        }
    }

    private static boolean enabled() {
        return Iris.getIrisConfig().areShadersEnabled() && Iris.getIrisConfig().getShaderPackName().isPresent();
    }

    private static boolean selected(String pack) {
        return enabled() && pack.equals(Iris.getIrisConfig().getShaderPackName().orElse(null));
    }

    private void select(String pack) {
        error = null;
        try {
            if (pack == null) {
                Iris.getIrisConfig().setShadersEnabled(false);
            } else {
                Iris.getIrisConfig().setShaderPackName(pack);
                Iris.getIrisConfig().setShadersEnabled(true);
            }
            Iris.getIrisConfig().save();
            Iris.reload();
        } catch (Exception e) {
            error = "Could not load the pack: " + e.getMessage();
        }
        Iris.getStoredError().ifPresent(e -> error = "The pack failed to load (see the log): " + e.getMessage());
    }

    private int colW() {
        return (PANEL_W - 40 - ROW_GAP) / COLS;
    }

    @Override
    protected void build() {
        int x = startX();
        int y = top();
        int w = colW();

        addSection("Shader Pack", x, y);
        y += 16;
        addChip("Off", x, y, w, CARD_H, () -> !enabled(), () -> select(null));
        for (int i = 0; i < packs.size(); i++) {
            int slot = i + 1;
            int col = slot % COLS;
            if (col == 0) y += CARD_H + ROW_GAP;
            String pack = packs.get(i);
            addChip(Draw.ellipsize(displayName(pack), w - 20), x + col * (w + ROW_GAP), y, w, CARD_H, () -> selected(pack), () -> select(pack));
        }
        y += CARD_H + ROW_GAP + 8;

        addSection("Manage", x, y);
        y += 16;
        int bw = (PANEL_W - 40 - ROW_GAP * 2) / 3;
        addChip("Open Folder", x, y, bw, CARD_H, () -> false, () -> Util.getPlatform().openPath(Iris.getShaderpacksDirectory()));
        addChip("Refresh", x + bw + ROW_GAP, y, bw, CARD_H, () -> false, this::refresh);
        addChip("Pack Options...", x + (bw + ROW_GAP) * 2, y, bw, CARD_H, () -> false,
                () -> Minecraft.getInstance().setScreen(new ShaderPackScreen(this)));
        y += CARD_H + ROW_GAP;
        contentBottom = y + 6;
    }

    private static String displayName(String pack) {
        return pack.endsWith(".zip") ? pack.substring(0, pack.length() - 4) : pack;
    }

    @Override
    protected float contentHeight() {
        build();
        return contentBottom - top() + 40;
    }

    @Override
    protected void drawExtra(GuiGraphics g, int mouseX, int mouseY) {
        int y = contentBottom;
        if (error != null) {
            Draw.text(g, Draw.ellipsize(error, PANEL_W - 40), startX(), y, 0xFFFF6B6B);
            y += 14;
        } else if (packs.isEmpty()) {
            Draw.text(g, "No shader packs yet. Put .zip packs into the shaderpacks folder.", startX(), y, 0xFF8A91A2);
            y += 14;
        }
        Draw.text(g, "Shaders: Iris (in celeritas.jar), LGPL-3.0.", startX(), y, 0xFF8A91A2);
    }
}

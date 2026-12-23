package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.hud.HudGlass;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** CPS Display settings (mod 4). Port of the 1.8.9 page: Colors, Show and Preview sections. */
public class GuiCpsSettings extends FittedScreen {
    private static final int PANEL_W = 720, PANEL_H = 420;
    private static final int CARD_H = 34;
    private static final int ROW_GAP = 8;
    private static final int ANIM_MS = 200;
    private static final String[] COLOR_NAMES = {"Low CPS", "Medium CPS", "High CPS", "Very High CPS"};
    private static final String[] TOGGLE_NAMES = {"Left Click CPS", "Right Click CPS", "Total CPS", "Background"};
    private static final int COLORS_Y = 22, TOGGLES_Y = COLORS_Y + 2 * (34 + 8) + 26, PREVIEW_Y = TOGGLES_Y + 2 * (34 + 8) + 26;

    private final Screen parent;
    private final long openTime = System.currentTimeMillis();
    private final ToggleRenderer toggles = new ToggleRenderer();
    private float scrollOffset, targetScroll, maxScroll;
    private long scrollClock;
    private int selectedColorType = -1;
    private ColorPicker colorPicker;

    public GuiCpsSettings(Screen parent) {
        super(Component.literal("CPS Display"));
        this.parent = parent;
    }

    private int panelX() { return (width - PANEL_W) / 2; }
    private int panelY() { return (height - PANEL_H) / 2; }
    private int contentW() { return PANEL_W - 40; }
    private int colW() { return (contentW() - ROW_GAP) / 2; }
    private int cellX(int startX, int i) { return startX + (i % 2) * (colW() + ROW_GAP); }
    private int cellY(int top, int i) { return top + (i / 2) * (CARD_H + ROW_GAP); }

    private static int colorOf(int i) {
        switch (i) {
            case 0: return Nelianoptions.cpsColorLow;
            case 1: return Nelianoptions.cpsColorMedium;
            case 2: return Nelianoptions.cpsColorHigh;
            default: return Nelianoptions.cpsColorVeryHigh;
        }
    }

    private static boolean toggleOf(int i) {
        switch (i) {
            case 0: return Nelianoptions.cpsShowLeft;
            case 1: return Nelianoptions.cpsShowRight;
            case 2: return Nelianoptions.cpsShowTotal;
            default: return Nelianoptions.cpsShowBackground;
        }
    }

    @Override
    protected void renderFitted(GuiGraphics g, int mouseX, int mouseY, float partial) {
        int pickerMouseX = mouseX, pickerMouseY = mouseY;
        if (colorPicker != null) mouseX = mouseY = Integer.MIN_VALUE;
        float t = Math.min(1f, (System.currentTimeMillis() - openTime) / (float) ANIM_MS);
        float ease = 1f - (1f - t) * (1f - t) * (1f - t);
        float sc = 0.97f + 0.03f * ease;
        int px = panelX(), py = panelY();
        maxScroll = Math.max(0, PREVIEW_Y + 80 - (PANEL_H - 75));
        long now = System.nanoTime(); // same glide at every frame rate, like SettingsPage
        float dt = scrollClock == 0L ? 0.0F : Math.min(0.1F, (now - scrollClock) / 1.0E9F);
        scrollClock = now;
        scrollOffset += (targetScroll - scrollOffset) * (1.0F - (float) Math.exp(-dt * 16.0F));
        if (Math.abs(targetScroll - scrollOffset) < 0.1f) scrollOffset = targetScroll;
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        g.pose().pushMatrix();
        g.pose().translate(px + PANEL_W * 0.5f, py + PANEL_H * 0.5f);
        g.pose().scale(sc, sc);
        g.pose().translate(-(px + PANEL_W * 0.5f), -(py + PANEL_H * 0.5f));

        GuiStyle.drawBlurredPanel(g, px, py, PANEL_W, PANEL_H, 12, GuiStyle.Theme.PANEL);
        GuiStyle.drawTitle(g, "CPS Display", px + 25, py + 20);
        int backSize = 35, backX = px + PANEL_W - backSize - 15, backY = py + 10;
        GuiStyle.drawBackButton(g, backX, backY, backSize,
                mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize);

        int listStartY = py + 55, startX = px + 20;
        scissor(g, px, listStartY, PANEL_W, PANEL_H - 65);
        g.pose().pushMatrix();
        g.pose().translate(0, -scrollOffset);
        int top = listStartY + 5;
        int cmy = (int) (mouseY + scrollOffset);
        section(g, "Colors", startX, top);
        for (int i = 0; i < 4; i++) colorRow(g, COLOR_NAMES[i], colorOf(i), cellX(startX, i), cellY(top + COLORS_Y - 6, i), colW(), mouseX, cmy);
        section(g, "Show", startX, top + TOGGLES_Y - 22);
        for (int i = 0; i < 4; i++) toggleRow(g, TOGGLE_NAMES[i], toggleOf(i), cellX(startX, i), cellY(top + TOGGLES_Y - 6, i), colW(), mouseX, cmy, 4 + i);
        section(g, "Preview", startX, top + PREVIEW_Y - 22);
        preview(g, startX + contentW() / 2, top + PREVIEW_Y + 20);
        g.pose().popMatrix();
        g.disableScissor();
        g.pose().popMatrix();

        if (colorPicker != null) {
            colorPicker.setPosition(px + PANEL_W / 2 - 150, py + PANEL_H / 2 - 140);
            colorPicker.render(g, pickerMouseX, pickerMouseY);
        }
    }

    private static void section(GuiGraphics g, String text, int x, int y) {
        Draw.text(g, text.toUpperCase(Locale.ROOT), x, y, GuiStyle.Theme.DESC);
    }

    private static void preview(GuiGraphics g, int cx, int cy) {
        int l = Nelianoptions.cpsMidCPS, r = Nelianoptions.cpsVeryHighCPS;
        float scale = 1.5F;
        String s = l + " | " + r + " CPS";
        int w = HudGlass.pillWidth(s);
        g.pose().pushMatrix();
        g.pose().translate(cx - w * scale / 2, cy - HudGlass.PILL_H * scale / 2);
        g.pose().scale(scale, scale);
        HudGlass.surface(g, 0, 0, w, HudGlass.PILL_H);
        int tx = HudGlass.PILL_PAD_X;
        tx += HudGlass.text(g, String.valueOf(l), tx, 4, 0xFF000000 | cpsColor(l));
        tx += HudGlass.text(g, " | ", tx, 4, HudGlass.TEXT_FAINT);
        tx += HudGlass.text(g, String.valueOf(r), tx, 4, 0xFF000000 | cpsColor(r));
        HudGlass.text(g, " CPS", tx, 4, HudGlass.TEXT_DIM);
        g.pose().popMatrix();
    }

    private static int cpsColor(int cps) {
        if (cps >= Nelianoptions.cpsVeryHighCPS) return Nelianoptions.cpsColorVeryHigh;
        if (cps >= Nelianoptions.cpsHighCPS) return Nelianoptions.cpsColorHigh;
        if (cps >= Nelianoptions.cpsMidCPS) return Nelianoptions.cpsColorMedium;
        return Nelianoptions.cpsColorLow;
    }

    private void toggleRow(GuiGraphics g, String label, boolean value, int x, int y, int w, int mouseX, int mouseY, int id) {
        boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + CARD_H;
        card(g, x, y, w, CARD_H, hover ? GuiStyle.Theme.CARD_HOVER : GuiStyle.Theme.CARD);
        Draw.text(g, label, x + 12, y + (CARD_H - 8) / 2, GuiStyle.Theme.TEXT);
        toggles.draw(g, id, x + w - 36 - 10, y + (CARD_H - 20) / 2, value, false, mouseX, mouseY);
    }

    private void colorRow(GuiGraphics g, String label, int color, int x, int y, int w, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + CARD_H;
        card(g, x, y, w, CARD_H, hover ? GuiStyle.Theme.CARD_HOVER : GuiStyle.Theme.CARD);
        Draw.text(g, label, x + 12, y + (CARD_H - 8) / 2, GuiStyle.Theme.TEXT);
        int box = CARD_H - 14, bx = x + w - box - 24, by = y + 7;
        card(g, bx - 2, by - 2, box + 4, box + 4, 0x33FFFFFF);
        card(g, bx, by, box, box, color);
        Draw.text(g, "▾", bx + box + 8, by + 4, GuiStyle.Theme.DESC);
    }

    private static void card(GuiGraphics g, int x, int y, int w, int h, int color) {
        GuiStyle.rect(g, x, y, w, h, (float) Math.min(8.0, Math.min(w, h) / 2.0), color);
    }

    @Override
    protected boolean mouseClickedFitted(MouseButtonEvent event, boolean doubleClick) {
        int mouseX = (int) event.x(), mouseY = (int) event.y();
        if (event.button() != 0) return false;
        if (colorPicker != null) {
            if (colorPicker.mouseClicked(mouseX, mouseY, 0)) {
                colorPicker = null;
                selectedColorType = -1;
                Nelianoptions.save();
            }
            return true;
        }
        int px = panelX(), py = panelY();
        int backSize = 35, backX = px + PANEL_W - backSize - 15, backY = py + 10;
        if (mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize) {
            onClose();
            return true;
        }
        int startX = px + 20;
        int adjY = mouseY + (int) scrollOffset;
        int top = py + 55 + 5;
        for (int i = 0; i < 4; i++) {
            int cx = cellX(startX, i), cy = cellY(top + COLORS_Y - 6, i);
            if (mouseX >= cx && mouseX <= cx + colW() && adjY >= cy && adjY <= cy + CARD_H) {
                selectedColorType = i;
                colorPicker = new ColorPicker(0, 0, colorOf(i));
                colorPicker.setListener(c -> {
                    switch (selectedColorType) {
                        case 0 -> Nelianoptions.cpsColorLow = c;
                        case 1 -> Nelianoptions.cpsColorMedium = c;
                        case 2 -> Nelianoptions.cpsColorHigh = c;
                        case 3 -> Nelianoptions.cpsColorVeryHigh = c;
                        default -> { }
                    }
                });
                return true;
            }
        }
        for (int i = 0; i < 4; i++) {
            int cx = cellX(startX, i), cy = cellY(top + TOGGLES_Y - 6, i);
            if (mouseX >= cx && mouseX <= cx + colW() && adjY >= cy && adjY <= cy + CARD_H) {
                switch (i) {
                    case 0 -> Nelianoptions.cpsShowLeft = !Nelianoptions.cpsShowLeft;
                    case 1 -> Nelianoptions.cpsShowRight = !Nelianoptions.cpsShowRight;
                    case 2 -> Nelianoptions.cpsShowTotal = !Nelianoptions.cpsShowTotal;
                    default -> Nelianoptions.cpsShowBackground = !Nelianoptions.cpsShowBackground;
                }
                Nelianoptions.save();
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean mouseDraggedFitted(MouseButtonEvent event, double dx, double dy) {
        if (colorPicker != null) colorPicker.mouseDragged((int) event.x(), (int) event.y());
        return true;
    }

    @Override
    protected boolean mouseReleasedFitted(MouseButtonEvent event) {
        if (colorPicker != null) colorPicker.mouseReleased();
        return true;
    }

    @Override
    protected boolean mouseScrolledFitted(double mx, double my, double h, double v) {
        if (colorPicker == null && v != 0) {
            targetScroll = Math.max(0, Math.min(maxScroll, targetScroll - (float) Math.signum(v) * 30));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (colorPicker != null) {
                colorPicker = null;
                selectedColorType = -1;
                return true;
            }
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Nelianoptions.save();
        leave(parent);
    }
}

package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ColorPicker;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import java.io.IOException;
import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
public class GuiKeystrokesSettings extends FittedScreen {

    private static final int C_BG_OVERLAY = GuiStyle.Theme.OVERLAY;
    private static final int C_PANEL_BG = GuiStyle.Theme.PANEL;
    private static final int C_CARD_BG = GuiStyle.Theme.CARD;
    private static final int C_CARD_HOVER = GuiStyle.Theme.CARD_HOVER;
    private static final int C_TOGGLE_ON = GuiStyle.Theme.TOGGLE_ON;
    private static final int C_TOGGLE_OFF = GuiStyle.Theme.TOGGLE_OFF;
    private static final int C_TEXT_TITLE = 0xFFFFFFFF;
    private static final int C_TEXT_DESC = GuiStyle.Theme.DESC;
    private final ToggleRenderer toggleRenderer = new ToggleRenderer();
    private static final int PANEL_W = 720;
    private static final int PANEL_H = 420;
    private static final int CARD_W = 210;
    private static final int CARD_H = 34;
    private static final int GAP = 15;

    private float scrollOffset = 0f;
    private float targetScroll = 0f;
    private float maxScroll = 0f;

    private long openTime;
    private static final int ANIM_MS = 200;

    private final GuiScreen parent;

    private int draggingSlider = -1;
    private int dragSliderX = 0;
    private int dragSliderW = 0;
    private final GuiSlider keySizeSlider = new GuiSlider();
    private final GuiSlider gapSlider = new GuiSlider();

    private int selectedColorType = -1;
    private boolean colorPickerOpen = false;
    private ColorPicker colorPicker;
    private int colorPickerX = 0;
    private int colorPickerY = 0;

    public GuiKeystrokesSettings(GuiScreen parent) {
        this.parent = parent;
        this.openTime = System.currentTimeMillis();
    }

    private int panelX() { return (width - PANEL_W) / 2; }
    private int panelY() { return (height - PANEL_H) / 2; }

    private static final int ROW_GAP = 8;
    /** Row y of each section (keys, size, colours, display) relative to the list top. */
    private static final int[] SECTION_Y = {16, 126, 186, 296};
    private static final int PREVIEW_Y = 344;
    private static final String[] SECTION_NAMES = {"Keys", "Size", "Colors", "Display"};

    private int contentW() { return CARD_W * 3 + GAP * 2; }
    private int colW() { return (contentW() - ROW_GAP) / 2; }
    private int cellX(int startX, int i) { return startX + (i % 2) * (colW() + ROW_GAP); }
    private int cellY(int top, int section, int i) { return top + SECTION_Y[section] + (i / 2) * (CARD_H + ROW_GAP); }
    private boolean inCell(int mx, int my, int startX, int top, int section, int i) {
        int x = cellX(startX, i), y = cellY(top, section, i);
        return mx >= x && mx <= x + colW() && my >= y && my <= y + CARD_H;
    }

    private float computeContentHeight() {
        return PREVIEW_Y + 110;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int pickerMouseX = mouseX;
        int pickerMouseY = mouseY;
        if (colorPickerOpen) {
            mouseX = Integer.MIN_VALUE;
            mouseY = Integer.MIN_VALUE;
        }
        float t = Math.min(1f, (System.currentTimeMillis() - openTime) / (float) ANIM_MS);
        float ease = 1f - (1f - t) * (1f - t) * (1f - t);
        float sc = 0.97f + 0.03f * ease;

        int px = panelX();
        int py = panelY();

        int contentHeight = PANEL_H - 75;
        float totalH = computeContentHeight();
        maxScroll = Math.max(0, totalH - contentHeight);

        scrollOffset += (targetScroll - scrollOffset) * 0.2f;
        if (Math.abs(targetScroll - scrollOffset) < 0.1f) {
            scrollOffset = targetScroll;
        }
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        drawSettingsRect(0, 0, width, height, C_BG_OVERLAY);

        GlStateManager.pushMatrix();
        GlStateManager.translate(px + PANEL_W * 0.5f, py + PANEL_H * 0.5f, 0);
        GlStateManager.scale(sc, sc, 1.0f);
        GlStateManager.translate(-(px + PANEL_W * 0.5f), -(py + PANEL_H * 0.5f), 0);

        GuiStyle.drawBlurredPanel(px, py, PANEL_W, PANEL_H, 12, C_PANEL_BG);

        GuiStyle.drawTitle("Keystrokes", px + 25, py + 20);

        int backSize = 35;
        int backX = px + PANEL_W - backSize - 15;
        int backY = py + 10;
        boolean backHovered = mouseX >= backX && mouseX <= backX + backSize && 
                              mouseY >= backY && mouseY <= backY + backSize;

        GuiStyle.drawBackButton(mc.fontRendererObj, backX, backY, backSize, backHovered);

        int listStartY = py + 55;
        int startX = px + 20;

        enableScissor(px, listStartY, PANEL_W, PANEL_H - 65);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, -scrollOffset, 0);

        int top = listStartY + 5;
        int cmy = (int) (mouseY + scrollOffset);
        for (int sec = 0; sec < SECTION_NAMES.length; sec++) drawSectionLabel(SECTION_NAMES[sec], startX, top + SECTION_Y[sec] - 14);

        drawToggleRow("WASD", Nelianoptions.keystrokesShowWASD, cellX(startX, 0), cellY(top, 0, 0), colW(), mouseX, cmy, 0);
        drawToggleRow("Space Bar", Nelianoptions.keystrokesShowSpace, cellX(startX, 1), cellY(top, 0, 1), colW(), mouseX, cmy, 1);
        drawToggleRow("Left Mouse", Nelianoptions.keystrokesShowLMB, cellX(startX, 2), cellY(top, 0, 2), colW(), mouseX, cmy, 2);
        drawToggleRow("Right Mouse", Nelianoptions.keystrokesShowRMB, cellX(startX, 3), cellY(top, 0, 3), colW(), mouseX, cmy, 3);

        drawIntSlider("Key Size", Nelianoptions.keystrokesKeySize, 15, 60, cellX(startX, 0), cellY(top, 1, 0), colW(), mouseX, cmy, 4);
        drawIntSlider("Gap", Nelianoptions.keystrokesGap, 0, 15, cellX(startX, 1), cellY(top, 1, 1), colW(), mouseX, cmy, 5);

        drawColorPickerRow("Key Color", Nelianoptions.keystrokesColorNormal, cellX(startX, 0), cellY(top, 2, 0), colW(), mouseX, cmy, 8);
        drawColorPickerRow("Pressed Color", Nelianoptions.keystrokesColorPressed, cellX(startX, 1), cellY(top, 2, 1), colW(), mouseX, cmy, 9);
        drawColorPickerRow("Text Color", Nelianoptions.keystrokesColorText, cellX(startX, 2), cellY(top, 2, 2), colW(), mouseX, cmy, 10);
        drawToggleRow("Rounded Corners", Nelianoptions.keystrokesRoundedCorners, cellX(startX, 3), cellY(top, 2, 3), colW(), mouseX, cmy, 11);

        drawToggleRow("Show CPS", Nelianoptions.keystrokesShowCPS, cellX(startX, 0), cellY(top, 3, 0), colW(), mouseX, cmy, 12);
        drawToggleRow("Background", Nelianoptions.keystrokesBackground, cellX(startX, 1), cellY(top, 3, 1), colW(), mouseX, cmy, 13);

        drawSectionLabel("Preview", startX, top + PREVIEW_Y);
        drawKeystrokesPreview(startX + contentW() / 2, top + PREVIEW_Y + 56, mouseX, cmy);

        GlStateManager.popMatrix();
        disableScissor();

        GlStateManager.popMatrix();

        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

        if (colorPickerOpen && colorPicker != null) {
            colorPicker.setPosition(colorPickerX, colorPickerY);
            colorPicker.render(pickerMouseX, pickerMouseY);
        }

        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void enableScissor(int x, int y, int w, int h) {
        ScaledResolution sr = new ScaledResolution(this.mc);
        int scale = sr.getScaleFactor();
        int scissorX = x * scale;
        int scissorY = mc.displayHeight - (y + h) * scale;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GuiStyle.scissor(this, scissorX, scissorY, w * scale, h * scale);
    }

    private void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && !colorPickerOpen) {
            targetScroll -= Math.signum(wheel) * 30;
            targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        }
    }

    private void drawSectionLabel(String text, int x, int y) {
        mc.fontRendererObj.drawString(text.toUpperCase(), x, y, C_TEXT_DESC);
    }

    private void drawKeystrokesPreview(int cx, int cy, int mouseX, int mouseY) {
        int size = Math.min(Nelianoptions.keystrokesKeySize, 20);
        int gap = Math.min(Nelianoptions.keystrokesGap, 5);
        int startX = cx - (size * 3 + gap * 2) / 2;
        int startY = cy - size / 2;

        int previewW = size * 3 + gap * 2 + 30;
        int previewH = size * 3 + gap * 2 + 20;
        int bgX = cx - previewW / 2;
        int bgY = cy - previewH / 2 - 10;


        drawPreviewKey(startX + size + gap, startY, size, size, "W");
        drawPreviewKey(startX, startY + size + gap, size, size, "A");
        drawPreviewKey(startX + size + gap, startY + size + gap, size, size, "S");
        drawPreviewKey(startX + (size + gap) * 2, startY + size + gap, size, size, "D");

        if (Nelianoptions.keystrokesShowLMB) {
            drawPreviewKey(startX - size - 5, startY, size, size, "LMB");
        }
        if (Nelianoptions.keystrokesShowRMB) {
            drawPreviewKey(startX + (size + gap) * 3 + 5, startY, size, size, "RMB");
        }
        if (Nelianoptions.keystrokesShowSpace) {
            drawPreviewKey(startX, startY + (size + gap) * 2, size * 3 + gap * 2, size, "SPACE");
        }


    }

    private void drawPreviewKey(int x, int y, int width, int height, String text) {
        int normalColor = Nelianoptions.keystrokesColorNormal;
        int pressedColor = Nelianoptions.keystrokesColorPressed;
        
        int color = normalColor;
        if (text.equals("W") && Keyboard.isKeyDown(Keyboard.KEY_W)) color = pressedColor;
        else if (text.equals("A") && Keyboard.isKeyDown(Keyboard.KEY_A)) color = pressedColor;
        else if (text.equals("S") && Keyboard.isKeyDown(Keyboard.KEY_S)) color = pressedColor;
        else if (text.equals("D") && Keyboard.isKeyDown(Keyboard.KEY_D)) color = pressedColor;
        else if (text.equals("SPACE") && Keyboard.isKeyDown(Keyboard.KEY_SPACE)) color = pressedColor;
        else if (text.equals("LMB") && Mouse.isButtonDown(0)) color = pressedColor;
        else if (text.equals("RMB") && Mouse.isButtonDown(1)) color = pressedColor;

        if (Nelianoptions.keystrokesBackground) {
            HudGlass.surface(x, y, width, height, Nelianoptions.keystrokesRoundedCorners ? Nelianoptions.keystrokesCornerRadius : 0, color);
        }

        int textWidth = mc.fontRendererObj.getStringWidth(text);
        int textX = x + (width - textWidth) / 2;
        int textY = y + (height - mc.fontRendererObj.FONT_HEIGHT) / 2;

        mc.fontRendererObj.drawString(text, textX, textY, Nelianoptions.keystrokesColorText);
    }

    private void drawRoundedRect(int left, int top, int right, int bottom, int radius, int color) {
        drawSettingsRect(left + radius, top, right - radius, bottom, color);
        drawSettingsRect(left, top + radius, right, bottom - radius, color);
        drawSettingsRect(left, top, left + radius, top + radius, color);
        drawSettingsRect(right - radius, top, right, top + radius, color);
        drawSettingsRect(left, bottom - radius, left + radius, bottom, color);
        drawSettingsRect(right - radius, bottom - radius, right, bottom, color);
    }
    
    int tgW = ToggleRenderer.getWidth();
    int tgH = ToggleRenderer.getHeight();
    
    private int drawToggleRow(String label, boolean value, int x, int y, int w, int mouseX, int mouseY, int id) {
        boolean hRow = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + CARD_H;
        drawSettingsRect(x, y, x + w, y + CARD_H, hRow ? C_CARD_HOVER : C_CARD_BG);


        mc.fontRendererObj.drawString(label, x + 12, y + (CARD_H - 8) / 2, C_TEXT_TITLE);

        int tgW = ToggleRenderer.getWidth();
        int tgH = ToggleRenderer.getHeight();
        int tgX = x + w - tgW - 10;
        int tgY = y + (CARD_H - tgH) / 2;

        toggleRenderer.draw(id, tgX, tgY, value, false, mouseX, mouseY);

        return y;
    }
    private static int interpolateColor(int from, int to, float progress) {
        float amount = Math.max(0.0F, Math.min(1.0F, progress));
        int a = Math.round(((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * amount);
        int r = Math.round(((from >>> 16) & 255) + (((to >>> 16) & 255) - ((from >>> 16) & 255)) * amount);
        int g = Math.round(((from >>> 8) & 255) + (((to >>> 8) & 255) - ((from >>> 8) & 255)) * amount);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
    private int drawIntSlider(String label, int value, int min, int max,
            int x, int y, int w, int mouseX, int mouseY, int id) {
        GuiSlider slider = id == 4 ? this.keySizeSlider : this.gapSlider;
        slider.draw(this.mc.fontRendererObj, label, String.valueOf(value), value, min, max, x, y, w, CARD_H, mouseX, mouseY);

        return y;
    }

    private int drawColorPickerRow(String label, int color, int x, int y, int w, int mouseX, int mouseY, int id) {
        boolean hRow = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + CARD_H;
        drawSettingsRect(x, y, x + w, y + CARD_H, hRow ? C_CARD_HOVER : C_CARD_BG);

        mc.fontRendererObj.drawString(label, x + 12, y + (CARD_H - 8) / 2, C_TEXT_TITLE);

        int colorBoxSize = CARD_H - 14;
        int colorBoxX = x + w - colorBoxSize - 24;
        int colorBoxY = y + 7;

        drawSettingsRect(colorBoxX - 2, colorBoxY - 2, colorBoxX + colorBoxSize + 2, colorBoxY + colorBoxSize + 2, 0x33FFFFFF);
        drawSettingsRect(colorBoxX, colorBoxY, colorBoxX + colorBoxSize, colorBoxY + colorBoxSize, color);

        mc.fontRendererObj.drawString("▾", colorBoxX + colorBoxSize + 8, colorBoxY + 4, C_TEXT_DESC);

        return y;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) {
            super.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }

        if (colorPickerOpen && colorPicker != null) {
            boolean closed = colorPicker.mouseClicked(mouseX, mouseY, mouseButton);
            if (closed) {
                colorPickerOpen = false;
                colorPicker = null;
                selectedColorType = -1;
                Nelianoptions.save();
            }
            return;
        }

        int px = panelX();
        int py = panelY();

        int backSize = 35;
        int backX = px + PANEL_W - backSize - 15;
        int backY = py + 10;
        if (mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize) {
            Nelianoptions.save();
            Minecraft.getMinecraft().displayGuiScreen(parent);
            return;
        }

        int startX = px + 20;
        int adjustedMouseY = mouseY + (int) scrollOffset;
        int top = py + 55 + 5;

        for (int i = 0; i < 4; i++) {
            if (inCell(mouseX, adjustedMouseY, startX, top, 0, i)) {
                switch (i) {
                    case 0: Nelianoptions.keystrokesShowWASD = !Nelianoptions.keystrokesShowWASD; break;
                    case 1: Nelianoptions.keystrokesShowSpace = !Nelianoptions.keystrokesShowSpace; break;
                    case 2: Nelianoptions.keystrokesShowLMB = !Nelianoptions.keystrokesShowLMB; break;
                    default: Nelianoptions.keystrokesShowRMB = !Nelianoptions.keystrokesShowRMB; break;
                }
                Nelianoptions.save();
                return;
            }
        }

        for (int i = 0; i < 2; i++) {
            GuiSlider slider = i == 0 ? this.keySizeSlider : this.gapSlider;
            int min = i == 0 ? 15 : 0;
            int max = i == 0 ? 60 : 15;
            float shown = slider.getRenderedValue(i == 0 ? Nelianoptions.keystrokesKeySize : Nelianoptions.keystrokesGap);
            int sx = cellX(startX, i), sy = cellY(top, 1, i);
            if (GuiSlider.hitTest(mouseX, adjustedMouseY, sx, sy, colW(), CARD_H, shown, min, max)) {
                draggingSlider = 4 + i;
                dragSliderX = sx;
                dragSliderW = colW();
                applyIntDrag(mouseX);
                return;
            }
        }

        for (int i = 0; i < 3; i++) {
            if (inCell(mouseX, adjustedMouseY, startX, top, 2, i)) {
                selectedColorType = i;
                int color = i == 0 ? Nelianoptions.keystrokesColorNormal
                        : (i == 1 ? Nelianoptions.keystrokesColorPressed : Nelianoptions.keystrokesColorText);
                colorPicker = new ColorPicker(colorPickerX, colorPickerY, color);
                colorPicker.setListener(new ColorPicker.ColorChangeListener() {
                    @Override
                    public void onColorChanged(int newColor) {
                        switch (selectedColorType) {
                            case 0: Nelianoptions.keystrokesColorNormal = newColor; break;
                            case 1: Nelianoptions.keystrokesColorPressed = newColor; break;
                            case 2: Nelianoptions.keystrokesColorText = newColor; break;
                        }
                    }
                });
                colorPickerX = panelX() + PANEL_W / 2 - 150;
                colorPickerY = panelY() + PANEL_H / 2 - 140;
                colorPickerOpen = true;
                return;
            }
        }
        if (inCell(mouseX, adjustedMouseY, startX, top, 2, 3)) {
            Nelianoptions.keystrokesRoundedCorners = !Nelianoptions.keystrokesRoundedCorners;
            Nelianoptions.save();
            return;
        }

        for (int i = 0; i < 2; i++) {
            if (inCell(mouseX, adjustedMouseY, startX, top, 3, i)) {
                if (i == 0) Nelianoptions.keystrokesShowCPS = !Nelianoptions.keystrokesShowCPS;
                else Nelianoptions.keystrokesBackground = !Nelianoptions.keystrokesBackground;
                Nelianoptions.save();
                return;
            }
        }

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (draggingSlider != -1 && !colorPickerOpen) {
            applyIntDrag(mouseX);
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (draggingSlider != -1) {
            Nelianoptions.save();
            draggingSlider = -1;
        }
        super.mouseReleased(mouseX, mouseY, state);
    }

    private void applyIntDrag(int mouseX) {
        switch (draggingSlider) {
            case 4:
                Nelianoptions.keystrokesKeySize = GuiSlider.valueFromMouse(mouseX, dragSliderX, dragSliderW, 15, 60);
                break;
            case 5:
                Nelianoptions.keystrokesGap = GuiSlider.valueFromMouse(mouseX, dragSliderX, dragSliderW, 0, 15);
                break;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (colorPickerOpen) {
                colorPickerOpen = false;
                colorPicker = null;
                selectedColorType = -1;
                return;
            }
            Nelianoptions.save();
            Minecraft.getMinecraft().displayGuiScreen(parent);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void onGuiClosed() {
        if (!colorPickerOpen) {
            Nelianoptions.save();
        }
        super.onGuiClosed();
    }
    private void drawSettingsRect(int x1, int y1, int x2, int y2, int color) {
        if (x1 == 0 && y1 == 0 && x2 == this.width && y2 == this.height) {
            net.minecraft.client.gui.Gui.drawRect(x1, y1, x2, y2, color);
            BlurManager.drawblur(BlurManager.radious);
            return;
        }
        int left = Math.min(x1, x2);
        int top = Math.min(y1, y2);
        int rectWidth = Math.abs(x2 - x1);
        int rectHeight = Math.abs(y2 - y1);
        if (rectWidth == 0 || rectHeight == 0) return;
        double radius = Math.min(8.0, Math.min(rectWidth, rectHeight) / 2.0);
        GuiStyle.rect(left, top, rectWidth, rectHeight, (float) radius, color);
    }
}

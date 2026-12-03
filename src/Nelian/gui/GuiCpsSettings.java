package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ColorPicker;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import java.io.IOException;

public class GuiCpsSettings extends FittedScreen {

    private static final int coloroverlay = GuiStyle.Theme.OVERLAY;
    private static final int panelbackground = GuiStyle.Theme.PANEL;
    private static final int cardbackground = GuiStyle.Theme.CARD;
    private static final int cardhover = GuiStyle.Theme.CARD_HOVER;
    private static final int coloron = GuiStyle.Theme.TOGGLE_ON;
    private static final int coloroff = GuiStyle.Theme.TOGGLE_OFF;
    private static final int colortext = GuiStyle.Theme.TEXT;
    private static final int colordesc = GuiStyle.Theme.DESC;
    private static final int panelwidth = NelianInterface.screenwidth;
    private static final int panelheight = NelianInterface.screenheight;
    private static final int cardw = NelianInterface.cardwidth;
    private static final int cardh = 34;
    private static final int gap = NelianInterface.gap;
    private float scrollOffset = 0f;
    private final long[] scrollClock = new long[1];
    private float targetScroll = 0f;
    private float maxScroll = 0f;
    private long openTime;
    private static final int ANIM_MS = 200;
    private final GuiScreen parent;

    private int selectedColorType = -1;
    private boolean colorPickerOpen = false;
    private ColorPicker colorPicker;
    private int colorPickerX = 0;
    private int colorPickerY = 0;

    public GuiCpsSettings(GuiScreen parent) {
        this.parent = parent;
        this.openTime = System.currentTimeMillis();
    }

    private int panelX() { return (width - panelwidth) / 2; }
    private int panelY() { return (height - panelheight) / 2; }

    private static final String[] COLOR_NAMES = {"Low CPS", "Medium CPS", "High CPS", "Very High CPS"};
    private static final String[] TOGGLE_NAMES = {"Left Click CPS", "Right Click CPS", "Total CPS", "Background"};
    private static final int ROW_GAP = 8;

    private int contentW() { return panelwidth - 40; }
    private int colW() { return (contentW() - ROW_GAP) / 2; }
    private int cellX(int startX, int i) { return startX + (i % 2) * (colW() + ROW_GAP); }
    private int cellY(int top, int i) { return top + (i / 2) * (cardh + ROW_GAP); }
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
    /** y of the colour grid, toggle grid and preview, relative to the list top. */
    private static final int COLORS_Y = 22, TOGGLES_Y = COLORS_Y + 2 * (34 + 8) + 26, PREVIEW_Y = TOGGLES_Y + 2 * (34 + 8) + 26;

    private float computeContentHeight() {
        return PREVIEW_Y + 80;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    	BlurManager.drawblur(BlurManager.radious);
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

        int contentHeight = panelheight - 75;
        float totalH = computeContentHeight();
        maxScroll = Math.max(0, totalH - contentHeight);

        scrollOffset = SmoothScroll.follow(scrollOffset, targetScroll, scrollClock);
        if (Math.abs(targetScroll - scrollOffset) < 0.1f) {
            scrollOffset = targetScroll;
        }
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        drawSettingsRect(0, 0, width, height, coloroverlay);

        GlStateManager.pushMatrix();
        GlStateManager.translate(px + panelwidth * 0.5f, py + panelheight * 0.5f, 0);
        GlStateManager.scale(sc, sc, 1.0f);
        GlStateManager.translate(-(px + panelwidth * 0.5f), -(py + panelheight * 0.5f), 0);

        GuiStyle.drawBlurredPanel(px, py, panelwidth, panelheight, 12, panelbackground);

        GuiStyle.drawTitle("CPS Display", px + 25, py + 20);

        int backSize = 35;
        int backX = px + panelwidth - backSize - 15;
        int backY = py + 10;
        boolean backHovered = mouseX >= backX && mouseX <= backX + backSize &&
                              mouseY >= backY && mouseY <= backY + backSize;

        GuiStyle.drawBackButton(mc.fontRendererObj, backX, backY, backSize, backHovered);

        int listStartY = py + 55;
        int startX = px + 20;

        enableScissor(px, listStartY, panelwidth, panelheight - 65);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, -scrollOffset, 0);

        int top = listStartY + 5;
        int cmy = (int) (mouseY + scrollOffset);
        drawSectionLabel("Colors", startX, top);
        for (int i = 0; i < 4; i++) {
            drawColorPickerRow(COLOR_NAMES[i], colorOf(i), cellX(startX, i), cellY(top + COLORS_Y - 6, i), colW(), mouseX, cmy, i);
        }
        drawSectionLabel("Show", startX, top + TOGGLES_Y - 22);
        for (int i = 0; i < 4; i++) {
            drawToggleRow(TOGGLE_NAMES[i], toggleOf(i), cellX(startX, i), cellY(top + TOGGLES_Y - 6, i), colW(), mouseX, cmy, 4 + i);
        }
        drawSectionLabel("Preview", startX, top + PREVIEW_Y - 22);
        drawCpsPreview(startX + contentW() / 2, top + PREVIEW_Y + 20, mouseX, cmy);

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
        int wheel = org.lwjgl.input.Mouse.getEventDWheel();
        if (wheel != 0 && !colorPickerOpen) {
            targetScroll -= Math.signum(wheel) * 30;
            targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        }
    }

    private void drawSectionLabel(String text, int x, int y) {
        mc.fontRendererObj.drawString(text.toUpperCase(), x, y, colordesc);
    }

    private int getCpsColor(int cps) {
        if (cps >= Nelianoptions.cpsVeryHighCPS) return Nelianoptions.cpsColorVeryHigh;
        if (cps >= Nelianoptions.cpsHighCPS) return Nelianoptions.cpsColorHigh;
        if (cps >= Nelianoptions.cpsMidCPS) return Nelianoptions.cpsColorMedium;
        return Nelianoptions.cpsColorLow;
    }

    private void drawCpsPreview(int cx, int cy, int mouseX, int mouseY) {
        int l = Nelianoptions.cpsMidCPS, r = Nelianoptions.cpsVeryHighCPS;
        float scale = 1.5F;
        int w = Math.round(HudGlass.cpsWidth(l, r) * scale);
        int h = Math.round(HudGlass.PILL_H * scale);
        HudGlass.newFrame();
        HudGlass.drawCps(cx - w / 2, cy - h / 2, scale, l, r,
                client.Nelian.mods.CpsRenderer.getCpsColor(l), client.Nelian.mods.CpsRenderer.getCpsColor(r));
    }

    private int drawPreviewPart(String text, int x, int y, int color) {
        mc.fontRendererObj.drawStringWithShadow(text, x, y, color);
        return mc.fontRendererObj.getStringWidth(text);
    }

    private int drawToggleRow(String label, boolean value, int x, int y, int w, int mouseX, int mouseY, int id) {
        boolean hRow = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + cardh;
        drawSettingsRect(x, y, x + w, y + cardh, hRow ? cardhover : cardbackground);


        mc.fontRendererObj.drawString(label, x + 12, y + (cardh - 8) / 2, colortext);

        int tgW = 36;
        int tgH = 20;
        int tgX = x + w - tgW - 10;
        int tgY = y + (cardh - tgH) / 2;

        drawSettingsRect(tgX, tgY, tgX + tgW, tgY + tgH, value ? coloron : coloroff);

        int thumbSize = tgH - 4;
        int thumbX = value ? tgX + tgW - thumbSize - 2 : tgX + 2;
        int thumbY = tgY + 2;
        drawSettingsRect(thumbX, thumbY, thumbX + thumbSize, thumbY + thumbSize, 0xFFFFFFFF);

        if (mouseX >= tgX && mouseX <= tgX + tgW && mouseY >= tgY && mouseY <= tgY + tgH) {
            drawSettingsRect(tgX, tgY, tgX + tgW, tgY + tgH, 0x22FFFFFF);
        }

        return y;
    }

    private int drawColorPickerRow(String label, int color, int x, int y, int w, int mouseX, int mouseY, int id) {
        boolean hRow = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + cardh;
        drawSettingsRect(x, y, x + w, y + cardh, hRow ? cardhover : cardbackground);

        mc.fontRendererObj.drawString(label, x + 12, y + (cardh - 8) / 2, colortext);

        int colorBoxSize = cardh - 14;
        int colorBoxX = x + w - colorBoxSize - 24;
        int colorBoxY = y + 7;

        drawSettingsRect(colorBoxX - 2, colorBoxY - 2, colorBoxX + colorBoxSize + 2, colorBoxY + colorBoxSize + 2, 0x33FFFFFF);
        drawSettingsRect(colorBoxX, colorBoxY, colorBoxX + colorBoxSize, colorBoxY + colorBoxSize, color);

        mc.fontRendererObj.drawString("▾", colorBoxX + colorBoxSize + 8, colorBoxY + 4, colordesc);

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
        int backX = px + panelwidth - backSize - 15;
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
            int cx = cellX(startX, i), cy = cellY(top + COLORS_Y - 6, i);
            if (mouseX >= cx && mouseX <= cx + colW() && adjustedMouseY >= cy && adjustedMouseY <= cy + cardh) {
                selectedColorType = i;
                colorPicker = new ColorPicker(colorPickerX, colorPickerY, colorOf(i));
                colorPicker.setListener(new ColorPicker.ColorChangeListener() {
                    @Override
                    public void onColorChanged(int newColor) {
                        switch (selectedColorType) {
                            case 0: Nelianoptions.cpsColorLow = newColor; break;
                            case 1: Nelianoptions.cpsColorMedium = newColor; break;
                            case 2: Nelianoptions.cpsColorHigh = newColor; break;
                            case 3: Nelianoptions.cpsColorVeryHigh = newColor; break;
                        }
                    }
                });
                colorPickerX = panelX() + panelwidth / 2 - 150;
                colorPickerY = panelY() + panelheight / 2 - 140;
                colorPickerOpen = true;
                return;
            }
        }
        for (int i = 0; i < 4; i++) {
            int cx = cellX(startX, i), cy = cellY(top + TOGGLES_Y - 6, i);
            if (mouseX >= cx && mouseX <= cx + colW() && adjustedMouseY >= cy && adjustedMouseY <= cy + cardh) {
                switch (i) {
                    case 0: Nelianoptions.cpsShowLeft = !Nelianoptions.cpsShowLeft; break;
                    case 1: Nelianoptions.cpsShowRight = !Nelianoptions.cpsShowRight; break;
                    case 2: Nelianoptions.cpsShowTotal = !Nelianoptions.cpsShowTotal; break;
                    default: Nelianoptions.cpsShowBackground = !Nelianoptions.cpsShowBackground; break;
                }
                Nelianoptions.save();
                return;
            }
        }

        super.mouseClicked(mouseX, mouseY, mouseButton);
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
    public boolean doesGuiPauseGame() { return false; }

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

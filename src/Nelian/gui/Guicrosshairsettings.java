package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.mods.CrosshairRenderer;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ColorPicker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public class Guicrosshairsettings extends FittedScreen {
    private static final int panelbackground = GuiStyle.Theme.PANEL;
    private static final int cardbackground = GuiStyle.Theme.CARD;
    private static final int cardhover = GuiStyle.Theme.CARD_HOVER;
    private static final int oncolor = GuiStyle.Theme.TOGGLE_ON;
    private static final int offcolor = GuiStyle.Theme.TOGGLE_OFF;
    private static final int titlecolor = GuiStyle.Theme.TEXT;
    private static final int desccolor = GuiStyle.Theme.DESC;
    private static final int panelwidth = NelianInterface.screenwidth;
    private static final int panelheight = NelianInterface.screenheight;

    private static final int LW = 300;
    /** Content heights (from the first row) of the Static and Custom tabs, for the scroll range. */
    private static final int CONTENT_STATIC = 470, CONTENT_CUSTOM = 388;
    private static final int PREVIEW_H = 170;
    private static final int apick = 0, adot = 1, arainbow = 2, abg = 3, afollow = 5, ablend = 6;

    private static final String[] namesbg = {"World", "Panorama"};
    private static final String[] sliderstrings = {"Gap", "Length", "Thickness", "Panorama Speed"};
    private static final int[] min = {0, 1, 0, 10};
    private static final int[] max = {20, 30, 10, 300};

    private static int previewBg = 0;
    private static boolean followOn = true;
    private static int animSpeed = 100;

    private final GuiScreen parent;
    private long openTime;
    private long lastFrame = System.nanoTime();
    private float frameDt = 0.016F;
    private float crossOffX = 0F, crossOffY = 0F, hoverAmt = 0F;
    private int dragging = -1;
    private float scrollOffset = 0F, targetScroll = 0F, maxScroll = 0F;
    private boolean colorPickerOpen = false;
    private ColorPicker colorPicker;
    private int colorPickerX = 0, colorPickerY = 0;
    private boolean customTab = false, painting = false, erasing = false;
    private int canvasX, canvasY, canvasCell = 9;

    private final GuiSlider[] sliders = new GuiSlider[min.length];
    private final Map<Integer, Animation> toggleAnimations = new HashMap<Integer, Animation>();
    private final List<int[]> hits = new ArrayList<int[]>();
    private final int[] sliderX = new int[min.length];
    private final int[] sliderY = new int[min.length];
    private final int[] sliderW = new int[min.length];
    private final boolean[] sliderOn = new boolean[min.length];

    public Guicrosshairsettings(GuiScreen parent) {
        this.parent = parent;
        this.openTime = System.currentTimeMillis();
        Nelianoptions.crosshairThickness = Math.max(0, (Nelianoptions.crosshairThickness / 2) * 2);
        for (int i = 0; i < sliders.length; i++) sliders[i] = new GuiSlider();
    }

    @Override public void initGui() { this.openTime = System.currentTimeMillis(); }

    private int px() { return (width - panelwidth) / 2; }
    private int py() { return (height - panelheight) / 2; }

    private void enableScissor(int x, int y, int w, int h) {
        ScaledResolution sr = new ScaledResolution(this.mc);
        int s = sr.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GuiStyle.scissor(this, x * s, this.mc.displayHeight - (y + h) * s, w * s, h * s);
    }

    private void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && !colorPickerOpen) {
            targetScroll -= Math.signum(wheel) * 30;
            targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        }
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int pickerMouseX = mouseX;
        int pickerMouseY = mouseY;
        if (colorPickerOpen) {
            mouseX = Integer.MIN_VALUE;
            mouseY = Integer.MIN_VALUE;
        }

        long now = System.nanoTime();
        frameDt = Math.min(0.1F, (now - lastFrame) / 1.0E9F);
        lastFrame = now;
        CrosshairPreviewView.setBox(LW, PREVIEW_H);
        CrosshairPreviewView.preparePanorama(frameDt, 4.0F * animSpeed / 100.0F);

        float t = Math.min(1, (System.currentTimeMillis() - openTime) / 200.0F);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t), scale = 0.97F + 0.03F * ease;
        int x = px(), y = py();

        maxScroll = Math.max(0, (customTab ? CONTENT_CUSTOM : CONTENT_STATIC) + 11F - (panelheight - 65F));
        targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        scrollOffset += (targetScroll - scrollOffset) * 0.2F;
        if (Math.abs(targetScroll - scrollOffset) < 0.1F) scrollOffset = targetScroll;
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
        int cmy = (int) (mouseY + scrollOffset);

        hits.clear();
        Arrays.fill(sliderOn, false);
        BlurManager.drawblur(BlurManager.radious);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + panelwidth / 2F, y + panelheight / 2F, 0);
        GlStateManager.scale(scale, scale, 1);
        GlStateManager.translate(-(x + panelwidth / 2F), -(y + panelheight / 2F), 0);
        GuiStyle.drawBlurredPanel(x, y, panelwidth, panelheight, 12, panelbackground);
        GuiStyle.drawTitle("Crosshair", x + 25, y + 20);
        int back = 35, bx = x + panelwidth - back - 15, by = y + 10;
        GuiStyle.drawBackButton(fontRendererObj, bx, by, back,
                mouseX >= bx && mouseX <= bx + back && mouseY >= by && mouseY <= by + back);

        enableScissor(x, y + 55, panelwidth, panelheight - 65);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, -scrollOffset, 0);

        int rx = x + 20, ry = y + 58, rw = panelwidth - 40;
        int rx2 = rx + LW + 14, rw2 = rw - LW - 14;

        label("PREVIEW", rx, ry);
        drawPreview(rx, ry + 16, LW, PREVIEW_H, mouseX, cmy);
        int cw = (LW - 4 * (namesbg.length - 1)) / namesbg.length;
        for (int i = 0; i < namesbg.length; i++) {
            chip(rx + i * (cw + 4), ry + 194, cw, 28, namesbg[i], previewBg == i, mouseX, cmy, abg, i);
        }
        label("STYLE", rx, ry + 236);
        drawSlider(0, rx, ry + 252, LW, mouseX, cmy);
        drawSlider(1, rx, ry + 296, LW, mouseX, cmy);
        drawSlider(2, rx, ry + 340, LW, mouseX, cmy);

        if (customTab) {
            drawCustomTab(rx2, ry, rw2, mouseX, cmy);
        } else {
            drawModeSelector(rx2, ry, rw2, mouseX, cmy);
            label("COLOR", rx2, ry + 64);
            colorCard(rx2, ry + 80, rw2, mouseX, cmy);
            label("OPTIONS", rx2, ry + 148);
            toggleCard(0, rx2, ry + 164, rw2, "MidPoint", "Show a dot in the center.",
                    Nelianoptions.crosshairDot, mouseX, cmy, adot);
            toggleCard(1, rx2, ry + 222, rw2, "Rainbow", "Cycle through all colors.",
                    Nelianoptions.crosshairRainbow, mouseX, cmy, arainbow);
            label("PREVIEW SETTINGS", rx2, ry + 290);
            toggleCard(3, rx2, ry + 306, rw2, "Follow Cursor", "Move the crosshair inside the preview.",
                    followOn, mouseX, cmy, afollow);
            toggleCard(4, rx2, ry + 364, rw2, "Use vanilla blending", "Match vanilla crosshair blending.",
                    Nelianoptions.crosshairVanillaBlending, mouseX, cmy, ablend);
            drawSlider(3, rx2, ry + 422, rw2, mouseX, cmy);
        }

        GlStateManager.popMatrix();
        disableScissor();
        GlStateManager.popMatrix();

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        if (colorPickerOpen && colorPicker != null) {
            colorPicker.setPosition(colorPickerX, colorPickerY);
            colorPicker.render(pickerMouseX, pickerMouseY);
        }

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawCustomTab(int x, int y, int w, int mx, int my) {
        drawModeSelector(x, y, w, mx, my);
        label("DRAW YOUR CROSSHAIR", x, y + 62);
        fontRendererObj.drawString("Click/drag to paint; right-click to erase.", x, y + 78, desccolor);
        canvasCell = 8;
        canvasX = x;
        canvasY = y + 101;
        int size = 21 * canvasCell;
        RenderUtil.roundedRectangle(canvasX - 8, canvasY - 8, size + 16, size + 16, 8, cardbackground);
        String bits = customBits();
        for (int row = 0; row < 21; row++) for (int col = 0; col < 21; col++) {
            int px = canvasX + col * canvasCell, py = canvasY + row * canvasCell;
            int shade = ((row + col) & 1) == 0 ? 0xFF303038 : 0xFF27272E;
            Gui.drawRect(px, py, px + canvasCell - 1, py + canvasCell - 1,
                    bits.charAt(row * 21 + col) == '1' ? Nelianoptions.getCrosshairARGB() : shade);
        }
        int cx = x + size + 18, cw = w - size - 18;
        label("COLOR", cx, y + 62);
        colorCard(cx, y + 101, cw, mx, my);
        chip(cx, y + 161, cw, 32, "Clear drawing", false, mx, my, 23, 0);
        fontRendererObj.drawString("21 x 21 pixels", cx, y + 204, desccolor);
        fontRendererObj.drawString("Any pixel activates Custom.", cx, y + 219, desccolor);
        toggleCard(4, x, y + 290, w, "Use vanilla blending", "Match vanilla crosshair blending.",
                Nelianoptions.crosshairVanillaBlending, mx, my, ablend);
    }

    private void drawModeSelector(int x, int y, int w, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 52;
        RenderUtil.roundedRectangle(x, y, w, 52, 8, hover ? cardhover : cardbackground);
        fontRendererObj.drawString("Crosshair Type", x + 14, y + 8, titlecolor);
        fontRendererObj.drawString("Choose Static or Custom.", x + 14, y + 29, desccolor);
        int bw = Math.min(132, Math.max(110, w - 170));
        int bh = 28, bx = x + w - bw - 12, by = y + 12, half = (bw - 6) / 2;
        RenderUtil.roundedRectangle(bx, by, bw, bh, 8, 0xFF1D1D20);
        Animation mode = toggleAnimations.get(5);
        if (mode == null) {
            mode = new Animation(Easing.EASE_OUT_CUBIC, 180L);
            mode.setValue(customTab ? 1.0 : 0.0);
            toggleAnimations.put(5, mode);
        }
        mode.animateTo(customTab ? 1.0 : 0.0);
        float progress = (float) mode.getValue();
        RenderUtil.roundedRectangle(bx + 3 + Math.round((half + 3) * progress), by + 3, half, 22, 7, oncolor);
        fontRendererObj.drawString("Static", bx + 10, by + 10,
                interpolateColor(0xFFAAAAAA, 0xFFFFFFFF, 1.0F - progress));
        fontRendererObj.drawString("Custom", bx + half + 12, by + 10,
                interpolateColor(0xFFAAAAAA, 0xFFFFFFFF, progress));
        hits.add(new int[]{bx, by, half + 3, bh, 20, 0});
        hits.add(new int[]{bx + half + 3, by, bw - half - 3, bh, 21, 0});
    }

    private String customBits() {
        String bits = Nelianoptions.crosshairCustomPixels;
        if (bits != null && bits.length() == 441) return bits;
        char[] empty = new char[441]; Arrays.fill(empty, '0'); return new String(empty);
    }

    private void paintPixel(int mx, int my) {
        int col = (mx - canvasX) / canvasCell, row = (my - canvasY) / canvasCell;
        if (col < 0 || col >= 21 || row < 0 || row >= 21) return;
        char[] bits = customBits().toCharArray(); bits[row * 21 + col] = '1';
        Nelianoptions.crosshairCustomPixels = new String(bits);
        Nelianoptions.crosshairCustom = true;
    }

    private void erasePixel(int mx, int my) {
        int col = (mx - canvasX) / canvasCell, row = (my - canvasY) / canvasCell;
        if (col < 0 || col >= 21 || row < 0 || row >= 21) return;
        char[] bits = customBits().toCharArray(); bits[row * 21 + col] = '0';
        Nelianoptions.crosshairCustomPixels = new String(bits);
        if (Nelianoptions.crosshairCustomPixels.indexOf('1') < 0) Nelianoptions.crosshairCustom = false;
    }

    private void drawPreview(int x, int y, int w, int h, int mx, int my) {
        boolean hover = followOn && mx >= x && mx < x + w && my >= y && my < y + h;
        int cx0 = x + w / 2;
        int cy0 = y + h / 2;
        float tx = 0F, ty = 0F;
        if (hover) {
            int mxr = (w / 2) - 6;
            int myr = (h / 2) - 6;
            tx = Math.max(-mxr, Math.min(mxr, mx - cx0));
            ty = Math.max(-myr, Math.min(myr, my - cy0));
        }
        float follow = 1.0F - (float) Math.exp(-frameDt * 16.0F);
        crossOffX += (tx - crossOffX) * follow;
        crossOffY += (ty - crossOffY) * follow;
        hoverAmt += ((hover ? 1.0F : 0.0F) - hoverAmt) * (1.0F - (float) Math.exp(-frameDt * 10.0F));
        float cx = cx0 + crossOffX;
        float cy = cy0 + crossOffY;

        boolean world = previewBg == 0 && CrosshairPreviewView.hasWorld();
        Gui.drawRect(x, y, x + w, y + h, 0xFF000000);
        if (world) CrosshairPreviewView.drawWorld(x, y, w, h);
        else CrosshairPreviewView.drawPanorama(x, y, w, h);
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        RenderUtil.roundedOutlineRectangle(x - 4, y - 4, w + 8, h + 8, 12, 4.0, new Color(0x1A, 0x1A, 0x1A));
        RenderUtil.roundedOutlineRectangle(x, y, w, h, 8, 1.0,
                hover ? new Color(0x8A, 0x2B, 0xE2) : new Color(0x3A, 0x3A, 0x3A));

        int color = Nelianoptions.getCrosshairARGB();
        if (Nelianoptions.crosshairRainbow) {
            int rgb = Color.HSBtoRGB((System.currentTimeMillis() % 3000L) / 3000.0F, 1.0F, 1.0F) & 0xFFFFFF;
            color = (Nelianoptions.crosshairAlpha << 24) | rgb;
        }
        if (Nelianoptions.crosshairCustom) {
            CrosshairRenderer.renderCustom(Math.round(cx), Math.round(cy), Nelianoptions.crosshairCustomPixels,
                    color, Nelianoptions.crosshairVanillaBlending);
        } else {
            CrosshairRenderer.render(Math.round(cx), Math.round(cy), Nelianoptions.crosshairGap,
                    Nelianoptions.crosshairLength, Nelianoptions.crosshairThickness, Nelianoptions.crosshairDot,
                    color, Nelianoptions.crosshairVanillaBlending);
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        RenderUtil.roundedRectangle(x + 8, y + 8, 78, 16, 8, 0x99000000);
        fontRendererObj.drawString("Live preview", x + 14, y + 12, 0xFFFFFFFF);

        String tag = world ? "In game" : previewBg == 0 ? "No world loaded" : "Panorama";
        int tw = fontRendererObj.getStringWidth(tag) + 14;
        RenderUtil.roundedRectangle(x + w - 8 - tw, y + 8, tw, 16, 8, 0x99000000);
        fontRendererObj.drawString(tag, x + w - 8 - tw + 7, y + 12, 0xFFFFFFFF);

        String info = "Gap " + Nelianoptions.crosshairGap + "  Length " + Nelianoptions.crosshairLength
                + "  Thickness " + Nelianoptions.crosshairThickness;
        int iw = fontRendererObj.getStringWidth(info) + 12;
        RenderUtil.roundedRectangle(x + 8, y + h - 24, iw, 16, 8, 0x99000000);
        fontRendererObj.drawString(info, x + 14, y + h - 20, 0xFFCCCCCC);

        if (followOn && hoverAmt < 0.5F) {
            String hint = "Hover to move";
            int hw = fontRendererObj.getStringWidth(hint) + 12;
            if (x + 8 + iw + 4 + hw <= x + w - 8) {
                RenderUtil.roundedRectangle(x + w - 8 - hw, y + h - 24, hw, 16, 8, 0x99000000);
                fontRendererObj.drawString(hint, x + w - 8 - hw + 6, y + h - 20, 0xFFAAAAAA);
            }
        }
    }

    private void label(String text, int x, int y) {
        fontRendererObj.drawString(text, x, y, desccolor);
    }

    private void card(int x, int y, int w, int h, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        RenderUtil.roundedRectangle(x, y, w, h, 8, hover ? cardhover : cardbackground);
    }

    private float anim(int id, boolean on) {
        Animation a = toggleAnimations.get(id);
        if (a == null) {
            a = new Animation(Easing.EASE_OUT_CUBIC, 180L);
            a.setValue(on ? 1.0 : 0.0);
            toggleAnimations.put(id, a);
        }
        a.animateTo(on ? 1.0 : 0.0);
        return (float) a.getValue();
    }

    private void toggleCard(int id, int x, int y, int w, String title, String desc, boolean on, int mx, int my, int action) {
        card(x, y, w, 52, mx, my);
        fontRendererObj.drawString(title, x + 14, y + 8, titlecolor);
        fontRendererObj.drawString(desc, x + 14, y + 29, desccolor);
        float p = anim(id, on);
        int tx = x + w - 52, ty = y + 16;
        RenderUtil.roundedRectangle(tx, ty, 38, 20, 10, interpolateColor(offcolor, oncolor, p));
        RenderUtil.roundedRectangle(tx + 2 + Math.round(18 * p), ty + 2, 16, 16, 8, 0xFFFFFFFF);
        hits.add(new int[]{x, y, w, 52, action, 0});
    }

    private void chip(int x, int y, int w, int h, String text, boolean active, int mx, int my, int action, int param) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        RenderUtil.roundedRectangle(x, y, w, h, 8, active ? oncolor : hover ? cardhover : cardbackground);
        drawCenteredString(fontRendererObj, text, x + w / 2, y + (h - 8) / 2, active ? titlecolor : 0xFFCCCCCC);
        hits.add(new int[]{x, y, w, h, action, param});
    }

    private void colorCard(int x, int y, int w, int mx, int my) {
        card(x, y, w, 52, mx, my);
        int rgb = Nelianoptions.getCrosshairARGB() & 0xFFFFFF;
        fontRendererObj.drawString("Crosshair Color", x + 14, y + 8, titlecolor);
        fontRendererObj.drawString(String.format("#%06X", rgb), x + 14, y + 29, desccolor);
        RenderUtil.roundedRectangle(x + w - 62, y + 10, 42, 32, 8, 0x33FFFFFF);
        RenderUtil.roundedRectangle(x + w - 60, y + 12, 38, 28, 7, 0xFF000000 | rgb);
        fontRendererObj.drawString("\u25BE", x + w - 16, y + 22, desccolor);
        hits.add(new int[]{x, y, w, 52, apick, 0});
    }

    private void drawSlider(int id, int x, int y, int w, int mx, int my) {
        sliderX[id] = x; sliderY[id] = y; sliderW[id] = w; sliderOn[id] = true;
        if (dragging == id) setSlider(id, GuiSlider.valueFromMouse(mx, x, w, min[id], max[id]));
        int value = getSlider(id);
        this.sliders[id].draw(this.fontRendererObj, sliderstrings[id], id == 3 ? value + "%" : String.valueOf(value),
                value, min[id], max[id], x, y, w, 38, mx, my);
    }

    private static int interpolateColor(int from, int to, float progress) {
        float amount = Math.max(0.0F, Math.min(1.0F, progress));
        int a = Math.round(((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * amount);
        int r = Math.round(((from >>> 16) & 255) + (((to >>> 16) & 255) - ((from >>> 16) & 255)) * amount);
        int g = Math.round(((from >>> 8) & 255) + (((to >>> 8) & 255) - ((from >>> 8) & 255)) * amount);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private int getSlider(int id) {
        switch (id) {
            case 0: return Nelianoptions.crosshairGap;
            case 1: return Nelianoptions.crosshairLength;
            case 2: return Nelianoptions.crosshairThickness;
            default: return animSpeed;
        }
    }

    private void setSlider(int id, int v) {
        switch (id) {
            case 0: Nelianoptions.crosshairGap = v; break;
            case 1: Nelianoptions.crosshairLength = v; break;
            case 2: Nelianoptions.crosshairThickness = (v / 2) * 2; break;
            default: animSpeed = v;
        }
    }

    private void openPicker() {
        colorPickerX = px() + panelwidth / 2 - 150;
        colorPickerY = py() + panelheight / 2 - 140;
        colorPicker = new ColorPicker(colorPickerX, colorPickerY, Nelianoptions.getCrosshairARGB());
        colorPicker.setListener(new ColorPicker.ColorChangeListener() {
            @Override
            public void onColorChanged(int newColor) {
                Nelianoptions.crosshairColor = newColor;
            }
        });
        colorPickerOpen = true;
    }

    private void onHit(int action, int param) {
        switch (action) {
            case apick: openPicker(); break;
            case adot: Nelianoptions.crosshairDot = !Nelianoptions.crosshairDot; break;
            case arainbow: Nelianoptions.crosshairRainbow = !Nelianoptions.crosshairRainbow; break;
            case abg: previewBg = param; break;
            case afollow: followOn = !followOn; break;
            case ablend: Nelianoptions.crosshairVanillaBlending = !Nelianoptions.crosshairVanillaBlending; break;
            case 20: customTab = false; break;
            case 21: customTab = true; break;
            case 23: Nelianoptions.crosshairCustomPixels = ""; Nelianoptions.crosshairCustom = false; break;
            default: break;
        }
    }

    @Override protected void mouseClicked(int mx, int rawMy, int button) throws IOException {
        if (colorPickerOpen && colorPicker != null) {
            if (button != 0) { super.mouseClicked(mx, rawMy, button); return; }
            boolean closed = colorPicker.mouseClicked(mx, rawMy, button);
            if (closed) {
                colorPickerOpen = false;
                colorPicker = null;
                Nelianoptions.save();
            }
            return;
        }

        int y0 = py();
        boolean inContent = rawMy >= y0 + 55 && rawMy <= y0 + panelheight - 10;
        int canvasMy = (int) (rawMy + scrollOffset);
        boolean onCanvas = inContent && customTab && mx >= canvasX && mx < canvasX + 21 * canvasCell
                && canvasMy >= canvasY && canvasMy < canvasY + 21 * canvasCell;

        if (button != 0 && !(button == 1 && onCanvas)) {
            super.mouseClicked(mx, rawMy, button);
            return;
        }

        if (onCanvas) {
            if (button == 1) { erasing = true; erasePixel(mx, canvasMy); }
            else { painting = true; paintPixel(mx, canvasMy); }
            Nelianoptions.save(); return;
        }

        int x = px(), y = py(), bs = 35, bx = x + panelwidth - bs - 15, by = y + 10;
        if (mx >= bx && mx <= bx + bs && rawMy >= by && rawMy <= by + bs) {
            Nelianoptions.save();
            Minecraft.getMinecraft().displayGuiScreen(parent);
            return;
        }

        if (rawMy >= y + 55 && rawMy <= y + panelheight - 10) {
            int my = (int) (rawMy + scrollOffset);
            for (int i = 0; i < sliders.length; i++) {
                if (!sliderOn[i]) continue;
                float shown = this.sliders[i].getRenderedValue(getSlider(i));
                if (GuiSlider.hitTest(mx, my, sliderX[i], sliderY[i], sliderW[i], 38, shown, min[i], max[i])) {
                    dragging = i;
                    setSlider(i, GuiSlider.valueFromMouse(mx, sliderX[i], sliderW[i], min[i], max[i]));
                    return;
                }
            }
            for (int[] h : hits) {
                if (mx >= h[0] && mx < h[0] + h[2] && my >= h[1] && my < h[1] + h[3]) {
                    onHit(h[4], h[5]);
                    Nelianoptions.save();
                    return;
                }
            }
        }
        super.mouseClicked(mx, rawMy, button);
    }

    @Override protected void mouseReleased(int mx, int my, int state) {
        boolean changedDrawing = painting || erasing;
        painting = false;
        erasing = false;
        if (changedDrawing) Nelianoptions.save();
        if (dragging >= 0) {
            dragging = -1;
            Nelianoptions.save();
        }
        super.mouseReleased(mx, my, state);
    }

    @Override protected void mouseClickMove(int mx, int my, int button, long elapsed) {
        int canvasMy = (int) (my + scrollOffset);
        if (painting && button == 0) paintPixel(mx, canvasMy);
        if (erasing && button == 1) erasePixel(mx, canvasMy);
        super.mouseClickMove(mx, my, button, elapsed);
    }

    @Override protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (colorPickerOpen) {
                colorPickerOpen = false;
                colorPicker = null;
                return;
            }
            Nelianoptions.save();
            Minecraft.getMinecraft().displayGuiScreen(parent);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override public void onGuiClosed() {
        if (!colorPickerOpen) {
            Nelianoptions.save();
        }
        super.onGuiClosed();
    }

    @Override public boolean doesGuiPauseGame() { return false; }
}

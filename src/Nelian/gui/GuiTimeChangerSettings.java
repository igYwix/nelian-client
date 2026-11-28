package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;
import client.Nelian.Render.SkyRenderer;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public class GuiTimeChangerSettings extends FittedScreen {
    private static final int panelwidth = NelianInterface.screenwidth, panelheight = NelianInterface.screenheight;
    private static final int enable = 0, normal = 1, advanced = 2, now = 3,
            stoptime = 4, smooth = 5, style = 6, color = 7, reset = 8;

    private static final String[] names = {"Sunrise", "Day", "Noon", "Sunset", "Night", "Midnight"};
    private static final int[] ticks = {23000, 1000, 6000, 12000, 13000, 18000};
    private static final String[] sliderlabes = {"Time of Day", "Red", "Green", "Blue", "", "", "", "Animation Speed"};
    private static final int[] min = {0, 0, 0, 0, 0, 0, 0, 10};
    private static final int[] max = {23999, 255, 255, 255, 100, 100, 100, 300};

    private static final int[] starx = {8, 17, 26, 34, 41, 49, 57, 63, 70, 78, 85, 92, 13, 45, 66, 88};
    private static final int[] stary = {20, 48, 12, 66, 30, 8, 52, 24, 70, 16, 40, 58, 82, 76, 36, 84};

    private final GuiScreen parent;
    private long openTime;
    private int dragging = -1;
    private int selectedColor = 0;
    private float scrollOffset = 0F, targetScroll = 0F, maxScroll = 0F;

    private final GuiSlider[] sliders = new GuiSlider[min.length];
    private final Map<Integer, Animation> toggleAnimations = new HashMap<Integer, Animation>();
    private final List<int[]> hits = new ArrayList<int[]>();
    private final int[] sliderX = new int[min.length];
    private final int[] sliderY = new int[min.length];
    private final int[] sliderW = new int[min.length];
    private final boolean[] sliderOn = new boolean[min.length];

    public GuiTimeChangerSettings(GuiScreen parent) {
        this.parent = parent;
        this.openTime = System.currentTimeMillis();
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
        if (wheel != 0) {
            targetScroll -= Math.signum(wheel) * 30;
            targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        }
    }

    @Override public void drawScreen(int mx, int my, float partialTicks) {
        float t = Math.min(1, (System.currentTimeMillis() - openTime) / 200.0F);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t), scale = 0.97F + 0.03F * ease;
        int x = px(), y = py();
        boolean advanced = Nelianoptions.timeChangerAdvanced;

        maxScroll = Math.max(0, (advanced ? 690F : 282F) - 350F);
        targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        scrollOffset += (targetScroll - scrollOffset) * 0.2F;
        if (Math.abs(targetScroll - scrollOffset) < 0.1F) scrollOffset = targetScroll;
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
        int cmy = (int)(my + scrollOffset);

        hits.clear();
        Arrays.fill(sliderOn, false);
        BlurManager.drawblur(BlurManager.radious);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + panelwidth / 2F, y + panelheight / 2F, 0);
        GlStateManager.scale(scale, scale, 1);
        GlStateManager.translate(-(x + panelwidth / 2F), -(y + panelheight / 2F), 0);
        GuiStyle.drawBlurredPanel(x, y, panelwidth, panelheight, 12, 0xFF1A1A1A);
        GuiStyle.drawTitle("Time Changer", x + 25, y + 20);
        int back = 35, bx = x + panelwidth - back - 15, by = y + 10;
        GuiStyle.drawBackButton(fontRendererObj, bx, by, back, mx >= bx && mx <= bx + back && my >= by && my <= by + back);

        enableScissor(x, y + 55, panelwidth, panelheight - 65);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, -scrollOffset, 0);

        int rx = x + 20, ry = y + 58, rw = panelwidth - 40;
        toggleCard(0, rx, ry, rw, "Enable Time Changer", "Change world's time.",
                Nelianoptions.timeChangerEnabled, mx, cmy, enable);
        modeCard(rx, ry + 60, rw, mx, cmy);
        if (advanced) drawAdvanced(rx, ry, rw, mx, cmy);
        else drawNormal(rx, ry, rw, mx, cmy);

        GlStateManager.popMatrix();
        disableScissor();

        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        super.drawScreen(mx, my, partialTicks);
    }



    private void drawNormal(int rx, int ry, int rw, int mx, int my) {
        label("PRESETS", rx, ry + 120);
        int cw = (rw - 5 * 6) / 6;
        for (int i = 0; i < names.length; i++) {
            chip(rx + i * (cw + 6), ry + 136, cw, 34, names[i],
                    Nelianoptions.timeChangerTime == ticks[i], mx, my, now, i);
        }
        drawSlider(0, rx, ry + 180, rw, mx, my);
        int hw = (rw - 12) / 2;
        toggleCard(3, rx, ry + 230, hw, "Freeze Time", "Stop the clock at this time.",
                Nelianoptions.timeChangerFreeze, mx, my, stoptime);
        toggleCard(4, rx + hw + 12, ry + 230, rw - hw - 12, "Smooth Transition", "Fade between times.",
                Nelianoptions.timeChangerSmooth, mx, my, smooth);
    }

    private void drawAdvanced(int rx, int ry, int rw, int mx, int my) {
        drawSlider(0, rx, ry + 120, rw, mx, my);

        int top = ry + 170, lw = 300, rx2 = rx + lw + 14, rw2 = rw - lw - 14;
        int sky = Nelianoptions.skyStyle;

        drawPreview(rx, top, lw, 190);
        label("SKY", rx, top + 202);
        int cols = 3, cw = (lw - (cols - 1) * 6) / cols;
        for (int i = 0; i < SkyRenderer.STYLE_NAMES.length; i++) {
            chip(rx + (i % cols) * (cw + 6), top + 218 + (i / cols) * 34, cw, 28, SkyRenderer.STYLE_NAMES[i],
                    sky == i, mx, my, style, i);
        }
        int rows = (SkyRenderer.STYLE_NAMES.length + cols - 1) / cols;
        int st = top + 218 + rows * 34 + 8;
        label(SkyRenderer.STYLE_NAMES[sky].toUpperCase() + " SETTINGS", rx, st);
        for (int k = 0; k < 3; k++) drawSlider(4 + k, rx, st + 16 + k * 44, lw, mx, my);
        drawSlider(7, rx, st + 16 + 3 * 44, lw, mx, my);

        label("SKY COLORS", rx2, top);
        int cardW = (rw2 - 6) / 2;
        for (int i = 0; i < 4; i++) {
            colorCard(i, rx2 + (i % 2) * (cardW + 6), top + 16 + (i / 2) * 46, cardW, mx, my);
        }
        label("EDIT " + colorName(selectedColor).toUpperCase(), rx2, top + 112);
        for (int k = 0; k < 3; k++) drawSlider(1 + k, rx2, top + 128 + k * 44, rw2, mx, my);
        toggleCard(3, rx2, top + 264, rw2, "Freeze Time", "Stop the clock at this time.",
                Nelianoptions.timeChangerFreeze, mx, my, stoptime);
        toggleCard(4, rx2, top + 322, rw2, "Smooth Transition", "Fade between times.",
                Nelianoptions.timeChangerSmooth, mx, my, smooth);
        chip(rx2, top + 386, rw2, 28, "Reset " + SkyRenderer.STYLE_NAMES[sky], false, mx, my, reset, 0);
    }

    private static String colorName(int i) {
        return SkyRenderer.COLOR_NAMES[Nelianoptions.skyStyle][i];
    }

    private void drawPreview(int x, int y, int w, int h) {
        SkyRenderer.drawPreview(x, y, w, h);
        RenderUtil.roundedOutlineRectangle(x - 4, y - 4, w + 8, h + 8, 12, 4.0, new Color(0x1A, 0x1A, 0x1A));
        RenderUtil.roundedOutlineRectangle(x, y, w, h, 8, 1.0, new Color(0x3A, 0x3A, 0x3A));
        RenderUtil.roundedRectangle(x + 8, y + 8, 78, 16, 8, 0x99000000);
        fontRendererObj.drawString("Live preview", x + 14, y + 12, 0xFFFFFFFF);
        String name = SkyRenderer.STYLE_NAMES[Nelianoptions.skyStyle];
        int nw = fontRendererObj.getStringWidth(name) + 14;
        RenderUtil.roundedRectangle(x + w - 8 - nw, y + 8, nw, 16, 8, 0x99000000);
        fontRendererObj.drawString(name, x + w - 8 - nw + 7, y + 12, 0xFFFFFFFF);
    }

  

    private void label(String text, int x, int y) {
        fontRendererObj.drawString(text, x, y, 0xFFAAAAAA);
    }

    private void card(int x, int y, int w, int h, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        RenderUtil.roundedRectangle(x, y, w, h, 8, hover ? 0xFF36363A : 0xFF2A2A2A);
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
        fontRendererObj.drawString(title, x + 14, y + 8, 0xFFFFFFFF);
        fontRendererObj.drawString(desc, x + 14, y + 29, 0xFFAAAAAA);
        float p = anim(id, on);
        int tx = x + w - 52, ty = y + 16;
        RenderUtil.roundedRectangle(tx, ty, 38, 20, 10, interpolateColor(0xFF555555, 0xFF8A2BE2, p));
        RenderUtil.roundedRectangle(tx + 2 + Math.round(18 * p), ty + 2, 16, 16, 8, 0xFFFFFFFF);
        hits.add(new int[]{x, y, w, 52, action, 0});
    }

    private void modeCard(int x, int y, int w, int mx, int my) {
        card(x, y, w, 52, mx, my);
        fontRendererObj.drawString("Mode", x + 14, y + 8, 0xFFFFFFFF);
        fontRendererObj.drawString("Normal uses vanilla time. Advanced adds shader skies.", x + 14, y + 29, 0xFFAAAAAA);
        int bw = 200, bh = 28, bx = x + w - bw - 12, by = y + 12;
        RenderUtil.roundedRectangle(bx, by, bw, bh, 8, 0xFF1D1D20);
        float p = anim(1, Nelianoptions.timeChangerAdvanced);
        RenderUtil.roundedRectangle(bx + 3 + Math.round(94 * p), by + 3, 94, 22, 7, 0xFF8A2BE2);
        drawCenteredString(fontRendererObj, "Normal", bx + 50, by + 10, interpolateColor(0xFFAAAAAA, 0xFFFFFFFF, 1.0F - p));
        drawCenteredString(fontRendererObj, "Advanced", bx + 150, by + 10, interpolateColor(0xFFAAAAAA, 0xFFFFFFFF, p));
        hits.add(new int[]{bx, by, bw / 2, bh, normal, 0});
        hits.add(new int[]{bx + bw / 2, by, bw / 2, bh, advanced, 0});
    }

    private void chip(int x, int y, int w, int h, String text, boolean active, int mx, int my, int action, int param) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        RenderUtil.roundedRectangle(x, y, w, h, 8, active ? 0xFF8A2BE2 : hover ? 0xFF36363A : 0xFF2A2A2A);
        drawCenteredString(fontRendererObj, text, x + w / 2, y + (h - 8) / 2, active ? 0xFFFFFFFF : 0xFFCCCCCC);
        hits.add(new int[]{x, y, w, h, action, param});
    }

    private void colorCard(int i, int x, int y, int w, int mx, int my) {
        card(x, y, w, 40, mx, my);
        int c = getColor(i) & 0xFFFFFF;
        RenderUtil.roundedRectangle(x + 10, y + 9, 22, 22, 6, 0xFF000000 | c);
        fontRendererObj.drawString(fontRendererObj.trimStringToWidth(colorName(i), w - 46), x + 40, y + 9, 0xFFFFFFFF);
        fontRendererObj.drawString(String.format("#%06X", c), x + 40, y + 22, 0xFFAAAAAA);
        if (selectedColor == i) RenderUtil.roundedOutlineRectangle(x, y, w, 40, 8, 2.0, new Color(0x8A, 0x2B, 0xE2));
        hits.add(new int[]{x, y, w, 40, color, i});
    }

    private void drawSlider(int id, int x, int y, int w, int mx, int my) {
        sliderX[id] = x; sliderY[id] = y; sliderW[id] = w; sliderOn[id] = true;
        if (dragging == id) setSlider(id, GuiSlider.valueFromMouse(mx, x, w, min[id], max[id]));
        int value = getSlider(id);
        String text = id >= 4 && id <= 6 ? SkyRenderer.PARAM_NAMES[Nelianoptions.skyStyle][id - 4] : sliderlabes[id];
        this.sliders[id].draw(this.fontRendererObj, text, valueLabel(id, value), value,
                min[id], max[id], x, y, w, 38, mx, my);
    }

    private static int interpolateColor(int from, int to, float progress) {
        float amount = Math.max(0.0F, Math.min(1.0F, progress));
        int a = Math.round(((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * amount);
        int r = Math.round(((from >>> 16) & 255) + (((to >>> 16) & 255) - ((from >>> 16) & 255)) * amount);
        int g = Math.round(((from >>> 8) & 255) + (((to >>> 8) & 255) - ((from >>> 8) & 255)) * amount);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }


    private int getColor(int i) {
        switch (i) {
            case 0: return Nelianoptions.skyZenith;
            case 1: return Nelianoptions.skyHorizon;
            case 2: return Nelianoptions.skySun;
            default: return Nelianoptions.skyAurora;
        }
    }

    private void setColor(int i, int c) {
        c &= 0xFFFFFF;
        switch (i) {
            case 0: Nelianoptions.skyZenith = c; break;
            case 1: Nelianoptions.skyHorizon = c; break;
            case 2: Nelianoptions.skySun = c; break;
            default: Nelianoptions.skyAurora = c;
        }
    }

    private int getSlider(int id) {
        int c = getColor(selectedColor);
        switch (id) {
            case 0: return Nelianoptions.timeChangerTime;
            case 1: return (c >> 16) & 255;
            case 2: return (c >> 8) & 255;
            case 3: return c & 255;
            case 4: return Nelianoptions.skyParamA;
            case 5: return Nelianoptions.skyParamB;
            case 6: return Nelianoptions.skyParamC;
            default: return Nelianoptions.skyCycleSpeed;
        }
    }

    private void setSlider(int id, int v) {
        int c = getColor(selectedColor);
        switch (id) {
            case 0: Nelianoptions.timeChangerTime = v; break;
            case 1: setColor(selectedColor, (c & 0x00FFFF) | (v << 16)); break;
            case 2: setColor(selectedColor, (c & 0xFF00FF) | (v << 8)); break;
            case 3: setColor(selectedColor, (c & 0xFFFF00) | v); break;
            case 4: Nelianoptions.skyParamA = v; break;
            case 5: Nelianoptions.skyParamB = v; break;
            case 6: Nelianoptions.skyParamC = v; break;
            default: Nelianoptions.skyCycleSpeed = v;
        }
    }

    private static String valueLabel(int id, int v) {
        if (id == 0) return timeText(v);
        if (id >= 4) return v + "%";
        return String.valueOf(v);
    }


    private static String timeText(int ticks) {
        int totalMinutes = (int)((ticks % 24000) * 60L / 1000L);
        int hour24 = (6 + totalMinutes / 60) % 24;
        int minute = totalMinutes % 60;
        int hour12 = hour24 % 12 == 0 ? 12 : hour24 % 12;
        return String.format("%d:%02d %s - %d ticks", hour12, minute, hour24 >= 12 ? "PM" : "AM", ticks);
    }


    @Override protected void mouseClicked(int mx, int rawMy, int button) throws IOException {
        if (button == 0) {
            int x = px(), y = py(), bs = 35, bx = x + panelwidth - bs - 15, by = y + 10;
            if (mx >= bx && mx <= bx + bs && rawMy >= by && rawMy <= by + bs) {
                Nelianoptions.save();
                mc.displayGuiScreen(parent);
                return;
            }
            if (rawMy >= y + 55 && rawMy <= y + panelheight - 10) {
                int my = (int)(rawMy + scrollOffset);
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
        }
        super.mouseClicked(mx, rawMy, button);
    }

    private void onHit(int action, int param) {
        switch (action) {
            case enable: Nelianoptions.timeChangerEnabled = !Nelianoptions.timeChangerEnabled; break;
            case normal: Nelianoptions.timeChangerAdvanced = false; break;
            case advanced: Nelianoptions.timeChangerAdvanced = true; break;
            case now: Nelianoptions.timeChangerTime = ticks[param]; break;
            case stoptime: Nelianoptions.timeChangerFreeze = !Nelianoptions.timeChangerFreeze; break;
            case smooth: Nelianoptions.timeChangerSmooth = !Nelianoptions.timeChangerSmooth; break;
            case style: SkyRenderer.selectStyle(param); break;
            case reset: SkyRenderer.resetStyle(); break;
            case color: selectedColor = param; break;
            default: break;
        }
    }

    @Override protected void mouseReleased(int mx, int my, int state) {
        if (dragging >= 0) { dragging = -1; Nelianoptions.save(); }
        super.mouseReleased(mx, my, state);
    }

    @Override protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            Nelianoptions.save();
            mc.displayGuiScreen(parent);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override public void onGuiClosed() {
        Nelianoptions.save();
        super.onGuiClosed();
    }

    @Override public boolean doesGuiPauseGame() { return false; }
}
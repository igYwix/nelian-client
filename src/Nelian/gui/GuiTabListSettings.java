package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.mods.TabListHud;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public class GuiTabListSettings extends FittedScreen {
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
    private static final int ch = 650;
    private static final int around = 0, arowbg = 1, aheads = 2, aself = 3, ashadow = 4,
            ahf = 5, aping = 6, apingnum = 7, apbg = 8;

    private static final String[] bgn = {"Sky", "Sunset", "Night", "Grass", "Dark", "Light"};
    private static final String[] strings = {"Corner Radius", "Background Opacity", "Scale", "Row Height", "Players Per Column"};
    private static final int[] MIN = {0, 0, 50, 9, 10};
    private static final int[] MAX = {12, 100, 200, 16, 30};
    private static final boolean[] SLIDER_SCROLLED = {false, false, false, true, true};

    private static int previewBg = 0;

    private final GuiScreen parent;
    private long openTime;
    private int dragging = -1;
    private float scrollOffset = 0F, targetScroll = 0F, maxScroll = 0F;
    private final long[] scrollClock = new long[1];

    private final GuiSlider[] sliders = new GuiSlider[MIN.length];
    private final Map<Integer, Animation> toggleAnimations = new HashMap<Integer, Animation>();
    private final List<int[]> hits = new ArrayList<int[]>(); 
    private final int[] sliderX = new int[MIN.length];
    private final int[] sliderY = new int[MIN.length];
    private final int[] sliderW = new int[MIN.length];

    public GuiTabListSettings(GuiScreen parent) {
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

    private void disableScissor() { GL11.glDisable(GL11.GL_SCISSOR_TEST); }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            targetScroll -= Math.signum(wheel) * 30;
            targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        }
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float t = Math.min(1, (System.currentTimeMillis() - openTime) / 200.0F);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t), scale = 0.97F + 0.03F * ease;
        int x = px(), y = py();

        maxScroll = Math.max(0, ch - (panelheight - 65F));
        targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        scrollOffset = SmoothScroll.follow(scrollOffset, targetScroll, scrollClock);
        if (Math.abs(targetScroll - scrollOffset) < 0.1F) scrollOffset = targetScroll;
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
        int cmy = (int) (mouseY + scrollOffset);

        hits.clear();
        BlurManager.drawblur(BlurManager.radious);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + panelwidth / 2F, y + panelheight / 2F, 0);
        GlStateManager.scale(scale, scale, 1);
        GlStateManager.translate(-(x + panelwidth / 2F), -(y + panelheight / 2F), 0);
        GuiStyle.drawBlurredPanel(x, y, panelwidth, panelheight, 12, panelbackground);
        GuiStyle.drawTitle("Tab List", x + 25, y + 20);
        int back = 35, bx = x + panelwidth - back - 15, by = y + 10;
        GuiStyle.drawBackButton(fontRendererObj, bx, by, back,
                mouseX >= bx && mouseX <= bx + back && mouseY >= by && mouseY <= by + back);

        enableScissor(x, y + 55, panelwidth, panelheight - 65);
        GlStateManager.pushMatrix();

        int rx = x + 20, ry = y + 58, rw = panelwidth - 40;
        int rx2 = rx + LW + 14, rw2 = rw - LW - 14;
        label("PREVIEW", rx, ry);
        drawPreview(rx, ry + 16, LW, 120);
        int cw = (LW - 5 * 4) / 6;
        for (int i = 0; i < bgn.length; i++) {
            chip(rx + i * (cw + 4), ry + 144, cw, 28, bgn[i], previewBg == i, mouseX, mouseY, apbg, i);
        }
        label("STYLE", rx, ry + 182);
        drawSlider(0, rx, ry + 198, LW, mouseX, mouseY);
        drawSlider(1, rx, ry + 242, LW, mouseX, mouseY);
        drawSlider(2, rx, ry + 286, LW, mouseX, mouseY);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, -scrollOffset, 0);
        label("OPTIONS", rx2, ry);
        toggleCard(0, rx2, ry + 16, rw2, "Rounded Corners", "Soft corners on the panel.",
                Nelianoptions.tabHudRounded, mouseX, cmy, around);
        toggleCard(1, rx2, ry + 70, rw2, "Row Backgrounds", "Light box behind each player.",
                Nelianoptions.tabHudRowBackground, mouseX, cmy, arowbg);
        toggleCard(2, rx2, ry + 124, rw2, "Player Heads", "Show the skin face next to names.",
                Nelianoptions.tabHudHeads, mouseX, cmy, aheads);
        toggleCard(3, rx2, ry + 178, rw2, "Highlight Self", "Tint your own row.",
                Nelianoptions.tabHudHighlightSelf, mouseX, cmy, aself);
        toggleCard(4, rx2, ry + 232, rw2, "Text Shadow", "Shadow behind all text.",
                Nelianoptions.tabHudShadow, mouseX, cmy, ashadow);
        toggleCard(5, rx2, ry + 286, rw2, "Header & Footer", "Show the server header/footer.",
                Nelianoptions.tabHudHeaderFooter, mouseX, cmy, ahf);
        label("PING", rx2, ry + 346);
        toggleCard(6, rx2, ry + 362, rw2, "Show Ping", "Show each player's latency.",
                Nelianoptions.tabHudPing, mouseX, cmy, aping);
        toggleCard(7, rx2, ry + 416, rw2, "Numeric Ping", "Show ms instead of bars.",
                Nelianoptions.tabHudPingNumber, mouseX, cmy, apingnum);
        label("LAYOUT", rx2, ry + 476);
        drawSlider(3, rx2, ry + 492, rw2, mouseX, cmy);
        drawSlider(4, rx2, ry + 536, rw2, mouseX, cmy);
        GlStateManager.popMatrix();

        GlStateManager.popMatrix();
        disableScissor();
        GlStateManager.popMatrix();

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawPreview(int x, int y, int w, int h) {
        drawFlatBackground(x, y, w, h, previewBg);
        TabListHud.drawPreview(x, y, w, h);
        RenderUtil.roundedOutlineRectangle(x - 4, y - 4, w + 8, h + 8, 12, 4.0, new Color(0x1A, 0x1A, 0x1A));
        RenderUtil.roundedOutlineRectangle(x, y, w, h, 8, 1.0, new Color(0x3A, 0x3A, 0x3A));
        RenderUtil.roundedRectangle(x + 8, y + 8, 78, 16, 8, 0x99000000);
        fontRendererObj.drawString("Live preview", x + 14, y + 12, 0xFFFFFFFF);
    }

    private void drawFlatBackground(int x, int y, int w, int h, int mode) {
        int horizon = y + (int) (h * 0.62F);
        switch (mode) {
            case 0:
                drawGradientRect(x, y, x + w, horizon, 0xFF5AA9FF, 0xFFBFE3FF);
                drawChecker(x, horizon, w, y + h - horizon, 0xFF4C8C2B, 0x14000000);
                break;
            case 1:
                drawGradientRect(x, y, x + w, horizon, 0xFF2B1055, 0xFFFF8A3D);
                drawChecker(x, horizon, w, y + h - horizon, 0xFF1F1233, 0x14000000);
                break;
            case 2:
                drawGradientRect(x, y, x + w, horizon, 0xFF05060F, 0xFF141B3A);
                drawChecker(x, horizon, w, y + h - horizon, 0xFF0B1A1F, 0x14000000);
                break;
            case 3:
                drawChecker(x, y, w, h, 0xFF5BA82F, 0x1A000000);
                break;
            case 4:
                drawGradientRect(x, y, x + w, y + h, 0xFF0B0B10, 0xFF1C1C26);
                break;
            default:
                drawGradientRect(x, y, x + w, y + h, 0xFFE6E6E6, 0xFFFFFFFF);
                break;
        }
    }

    private void drawChecker(int x, int y, int w, int h, int base, int shade) {
        Gui.drawRect(x, y, x + w, y + h, base);
        for (int gx = 0; gx < w; gx += 24) {
            for (int gy = 0; gy < h; gy += 24) {
                if (((gx / 24) + (gy / 24)) % 2 == 0) {
                    Gui.drawRect(x + gx, y + gy, Math.min(x + gx + 24, x + w), Math.min(y + gy + 24, y + h), shade);
                }
            }
        }
    }

    private void label(String text, int x, int y) { fontRendererObj.drawString(text, x, y, desccolor); }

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
        card(x, y, w, 48, mx, my);
        fontRendererObj.drawString(title, x + 14, y + 7, titlecolor);
        fontRendererObj.drawString(desc, x + 14, y + 27, desccolor);
        float p = anim(id, on);
        int tx = x + w - 52, ty = y + 14;
        RenderUtil.roundedRectangle(tx, ty, 38, 20, 10, interpolateColor(offcolor, oncolor, p));
        RenderUtil.roundedRectangle(tx + 2 + Math.round(18 * p), ty + 2, 16, 16, 8, 0xFFFFFFFF);
        hits.add(new int[]{x, y, w, 48, action, 0, 1});
    }

    private void chip(int x, int y, int w, int h, String text, boolean active, int mx, int my, int action, int param) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        RenderUtil.roundedRectangle(x, y, w, h, 8, active ? oncolor : hover ? cardhover : cardbackground);
        drawCenteredString(fontRendererObj, text, x + w / 2, y + (h - 8) / 2, active ? titlecolor : 0xFFCCCCCC);
        hits.add(new int[]{x, y, w, h, action, param, 0});
    }

    private void drawSlider(int id, int x, int y, int w, int mx, int my) {
        sliderX[id] = x; sliderY[id] = y; sliderW[id] = w;
        if (dragging == id) setSlider(id, GuiSlider.valueFromMouse(mx, x, w, MIN[id], MAX[id]));
        int value = getSlider(id);
        String shown = (id == 1 || id == 2) ? value + "%" : String.valueOf(value);
        this.sliders[id].draw(this.fontRendererObj, strings[id], shown, value, MIN[id], MAX[id], x, y, w, 38, mx, my);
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
            case 0: return Nelianoptions.tabHudRadius;
            case 1: return Nelianoptions.tabHudOpacity;
            case 2: return Math.round(Nelianoptions.tabHudScale * 100.0F);
            case 3: return Nelianoptions.tabHudRowHeight;
            default: return Nelianoptions.tabHudColumnRows;
        }
    }

    private void setSlider(int id, int v) {
        switch (id) {
            case 0: Nelianoptions.tabHudRadius = v; break;
            case 1: Nelianoptions.tabHudOpacity = v; break;
            case 2: Nelianoptions.tabHudScale = v / 100.0F; break;
            case 3: Nelianoptions.tabHudRowHeight = v; break;
            default: Nelianoptions.tabHudColumnRows = v;
        }
    }

    private void onHit(int action, int param) {
        switch (action) {
            case around: Nelianoptions.tabHudRounded = !Nelianoptions.tabHudRounded; break;
            case arowbg: Nelianoptions.tabHudRowBackground = !Nelianoptions.tabHudRowBackground; break;
            case aheads: Nelianoptions.tabHudHeads = !Nelianoptions.tabHudHeads; break;
            case aself: Nelianoptions.tabHudHighlightSelf = !Nelianoptions.tabHudHighlightSelf; break;
            case ashadow: Nelianoptions.tabHudShadow = !Nelianoptions.tabHudShadow; break;
            case ahf: Nelianoptions.tabHudHeaderFooter = !Nelianoptions.tabHudHeaderFooter; break;
            case aping: Nelianoptions.tabHudPing = !Nelianoptions.tabHudPing; break;
            case apingnum: Nelianoptions.tabHudPingNumber = !Nelianoptions.tabHudPingNumber; break;
            case apbg: previewBg = param; break;
            default: break;
        }
    }

    @Override protected void mouseClicked(int mx, int rawMy, int button) throws IOException {
        if (button != 0) {
            super.mouseClicked(mx, rawMy, button);
            return;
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
                int sliderMouseY = SLIDER_SCROLLED[i] ? my : rawMy;
                float shown = this.sliders[i].getRenderedValue(getSlider(i));
                if (GuiSlider.hitTest(mx, sliderMouseY, sliderX[i], sliderY[i], sliderW[i], 38, shown, MIN[i], MAX[i])) {
                    dragging = i;
                    setSlider(i, GuiSlider.valueFromMouse(mx, sliderX[i], sliderW[i], MIN[i], MAX[i]));
                    return;
                }
            }
            for (int[] h : hits) {
                int hitY = h[6] == 1 ? my : rawMy;
                if (mx >= h[0] && mx < h[0] + h[2] && hitY >= h[1] && hitY < h[1] + h[3]) {
                    onHit(h[4], h[5]);
                    Nelianoptions.save();
                    return;
                }
            }
        }
        super.mouseClicked(mx, rawMy, button);
    }

    @Override protected void mouseReleased(int mx, int my, int state) {
        if (dragging >= 0) {
            dragging = -1;
            Nelianoptions.save();
        }
        super.mouseReleased(mx, my, state);
    }

    @Override protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            Nelianoptions.save();
            Minecraft.getMinecraft().displayGuiScreen(parent);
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
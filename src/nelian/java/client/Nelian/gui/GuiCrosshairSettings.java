package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.mods.CrosshairRenderer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Crosshair settings (mod 1), port of the 1.8.9 page: live preview over the real game frame or the
 * panorama, Gap/Length/Thickness sliders, Static/Custom type, colour, MidPoint, Rainbow, preview
 * options, and a 21x21 pixel editor for the custom crosshair.
 */
public class GuiCrosshairSettings extends FittedScreen {
    private static final int PANEL_W = 720, PANEL_H = 420;
    private static final int LW = 300;
    private static final int CONTENT_STATIC = 470, CONTENT_CUSTOM = 388;
    private static final int PREVIEW_H = 170;
    private static final int A_PICK = 0, A_DOT = 1, A_RAINBOW = 2, A_BG = 3, A_FOLLOW = 5, A_BLEND = 6;
    private static final String[] BG_NAMES = {"World", "Panorama"};
    private static final String[] SLIDER_NAMES = {"Gap", "Length", "Thickness", "Panorama Speed"};
    private static final int[] MIN = {0, 1, 0, 10};
    private static final int[] MAX = {20, 30, 10, 300};
    private static final int CARD = GuiStyle.Theme.CARD, CARD_HOVER = GuiStyle.Theme.CARD_HOVER;
    private static final int ON = GuiStyle.Theme.TOGGLE_ON, OFF = GuiStyle.Theme.TOGGLE_OFF;
    private static final int TITLE = GuiStyle.Theme.TEXT, DESC = GuiStyle.Theme.DESC;

    private static int previewBg = 0;
    private static boolean followOn = true;
    private static int animSpeed = 100;

    private final Screen parent;
    private final long openTime = System.currentTimeMillis();
    private long lastFrame = System.nanoTime();
    private float frameDt = 0.016F;
    private float crossOffX, crossOffY, hoverAmt;
    private int dragging = -1;
    private float scrollOffset, targetScroll, maxScroll;
    private ColorPicker colorPicker;
    private boolean customTab, painting, erasing;
    private int canvasX, canvasY, canvasCell = 8;
    private final GuiSlider[] sliders = new GuiSlider[MIN.length];
    private final Map<Integer, Animation> anims = new HashMap<>();
    private final List<int[]> hits = new ArrayList<>();
    private final int[] sliderX = new int[MIN.length], sliderY = new int[MIN.length], sliderW = new int[MIN.length];
    private final boolean[] sliderOn = new boolean[MIN.length];

    public GuiCrosshairSettings(Screen parent) {
        super(Component.literal("Crosshair"));
        this.parent = parent;
        Nelianoptions.crosshairThickness = Math.max(0, (Nelianoptions.crosshairThickness / 2) * 2);
        for (int i = 0; i < sliders.length; i++) sliders[i] = new GuiSlider();
    }

    private int px() { return (width - PANEL_W) / 2; }
    private int py() { return (height - PANEL_H) / 2; }

    @Override
    protected void renderFitted(GuiGraphics g, int mouseX, int mouseY, float partial) {
        int pickerMouseX = mouseX, pickerMouseY = mouseY;
        if (colorPicker != null) mouseX = mouseY = Integer.MIN_VALUE;
        long now = System.nanoTime();
        frameDt = Math.min(0.1F, (now - lastFrame) / 1.0E9F);
        lastFrame = now;
        CrosshairPreviewView.setBox(LW, PREVIEW_H);
        CrosshairPreviewView.newFrame(frameDt, 4.0F * animSpeed / 100.0F);

        float t = Math.min(1, (System.currentTimeMillis() - openTime) / 200.0F);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t), scale = 0.97F + 0.03F * ease;
        int x = px(), y = py();
        maxScroll = Math.max(0, (customTab ? CONTENT_CUSTOM : CONTENT_STATIC) + 11F - (PANEL_H - 65F));
        targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        scrollOffset += (targetScroll - scrollOffset) * 0.2F;
        if (Math.abs(targetScroll - scrollOffset) < 0.1F) scrollOffset = targetScroll;
        int cmy = mouseY == Integer.MIN_VALUE ? mouseY : (int) (mouseY + scrollOffset);

        hits.clear();
        Arrays.fill(sliderOn, false);
        g.pose().pushMatrix();
        g.pose().translate(x + PANEL_W / 2F, y + PANEL_H / 2F);
        g.pose().scale(scale, scale);
        g.pose().translate(-(x + PANEL_W / 2F), -(y + PANEL_H / 2F));
        GuiStyle.drawBlurredPanel(g, x, y, PANEL_W, PANEL_H, 12, GuiStyle.Theme.PANEL);
        GuiStyle.drawTitle(g, "Crosshair", x + 25, y + 20);
        int back = 35, bx = x + PANEL_W - back - 15, by = y + 10;
        GuiStyle.drawBackButton(g, bx, by, back, mouseX >= bx && mouseX <= bx + back && mouseY >= by && mouseY <= by + back);

        scissor(g, x, y + 55, PANEL_W, PANEL_H - 65);
        g.pose().pushMatrix();
        g.pose().translate(0, -scrollOffset);
        int rx = x + 20, ry = y + 58, rw = PANEL_W - 40;
        int rx2 = rx + LW + 14, rw2 = rw - LW - 14;

        label(g, "PREVIEW", rx, ry);
        drawPreview(g, rx, ry + 16, LW, PREVIEW_H, mouseX, cmy);
        int cw = (LW - 4 * (BG_NAMES.length - 1)) / BG_NAMES.length;
        for (int i = 0; i < BG_NAMES.length; i++) chip(g, rx + i * (cw + 4), ry + 194, cw, 28, BG_NAMES[i], previewBg == i, mouseX, cmy, A_BG, i);
        label(g, "STYLE", rx, ry + 236);
        drawSlider(g, 0, rx, ry + 252, LW, mouseX, cmy);
        drawSlider(g, 1, rx, ry + 296, LW, mouseX, cmy);
        drawSlider(g, 2, rx, ry + 340, LW, mouseX, cmy);

        if (customTab) {
            drawCustomTab(g, rx2, ry, rw2, mouseX, cmy);
        } else {
            drawModeSelector(g, rx2, ry, rw2, mouseX, cmy);
            label(g, "COLOR", rx2, ry + 64);
            colorCard(g, rx2, ry + 80, rw2, mouseX, cmy);
            label(g, "OPTIONS", rx2, ry + 148);
            toggleCard(g, 0, rx2, ry + 164, rw2, "MidPoint", "Show a dot in the center.", Nelianoptions.crosshairDot, mouseX, cmy, A_DOT);
            toggleCard(g, 1, rx2, ry + 222, rw2, "Rainbow", "Cycle through all colors.", Nelianoptions.crosshairRainbow, mouseX, cmy, A_RAINBOW);
            label(g, "PREVIEW SETTINGS", rx2, ry + 290);
            toggleCard(g, 3, rx2, ry + 306, rw2, "Follow Cursor", "Move the crosshair inside the preview.", followOn, mouseX, cmy, A_FOLLOW);
            toggleCard(g, 4, rx2, ry + 364, rw2, "Use vanilla blending", "Match vanilla crosshair blending.", Nelianoptions.crosshairVanillaBlending, mouseX, cmy, A_BLEND);
            drawSlider(g, 3, rx2, ry + 422, rw2, mouseX, cmy);
        }
        g.pose().popMatrix();
        g.disableScissor();
        g.pose().popMatrix();

        if (colorPicker != null) {
            colorPicker.setPosition(px() + PANEL_W / 2 - 150, py() + PANEL_H / 2 - 140);
            colorPicker.render(g, pickerMouseX, pickerMouseY);
        }
    }

    private void drawCustomTab(GuiGraphics g, int x, int y, int w, int mx, int my) {
        drawModeSelector(g, x, y, w, mx, my);
        label(g, "DRAW YOUR CROSSHAIR", x, y + 62);
        Draw.text(g, "Click/drag to paint; right-click to erase.", x, y + 78, DESC);
        canvasCell = 8;
        canvasX = x;
        canvasY = y + 101;
        int size = 21 * canvasCell;
        Draw.roundRect(g, canvasX - 8, canvasY - 8, size + 16, size + 16, 8, CARD);
        String bits = customBits();
        for (int row = 0; row < 21; row++) {
            for (int col = 0; col < 21; col++) {
                int px = canvasX + col * canvasCell, py = canvasY + row * canvasCell;
                int shade = ((row + col) & 1) == 0 ? 0xFF303038 : 0xFF27272E;
                g.fill(px, py, px + canvasCell - 1, py + canvasCell - 1, bits.charAt(row * 21 + col) == '1' ? Nelianoptions.getCrosshairARGB() : shade);
            }
        }
        int cx = x + size + 18, cw = w - size - 18;
        label(g, "COLOR", cx, y + 62);
        colorCard(g, cx, y + 101, cw, mx, my);
        chip(g, cx, y + 161, cw, 32, "Clear drawing", false, mx, my, 23, 0);
        Draw.text(g, "21 x 21 pixels", cx, y + 204, DESC);
        Draw.text(g, "Any pixel activates Custom.", cx, y + 219, DESC);
        toggleCard(g, 4, x, y + 290, w, "Use vanilla blending", "Match vanilla crosshair blending.", Nelianoptions.crosshairVanillaBlending, mx, my, A_BLEND);
    }

    private void drawModeSelector(GuiGraphics g, int x, int y, int w, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 52;
        Draw.roundRect(g, x, y, w, 52, 8, hover ? CARD_HOVER : CARD);
        Draw.text(g, "Crosshair Type", x + 14, y + 8, TITLE);
        Draw.text(g, "Choose Static or Custom.", x + 14, y + 29, DESC);
        int bw = Math.min(132, Math.max(110, w - 170));
        int bh = 28, bx = x + w - bw - 12, by = y + 12, half = (bw - 6) / 2;
        Draw.roundRect(g, bx, by, bw, bh, 8, 0xFF1D1D20);
        float p = anim(5, customTab);
        Draw.roundRect(g, bx + 3 + Math.round((half + 3) * p), by + 3, half, 22, 7, ON);
        Draw.text(g, "Static", bx + 10, by + 10, Draw.mix(0xFFAAAAAA, 0xFFFFFFFF, 1.0F - p));
        Draw.text(g, "Custom", bx + half + 12, by + 10, Draw.mix(0xFFAAAAAA, 0xFFFFFFFF, p));
        hits.add(new int[] {bx, by, half + 3, bh, 20, 0});
        hits.add(new int[] {bx + half + 3, by, bw - half - 3, bh, 21, 0});
    }

    private static String customBits() {
        String bits = Nelianoptions.crosshairCustomPixels;
        if (bits != null && bits.length() == 441) return bits;
        char[] empty = new char[441];
        Arrays.fill(empty, '0');
        return new String(empty);
    }

    private void setPixel(int mx, int my, boolean on) {
        int col = Math.floorDiv(mx - canvasX, canvasCell), row = Math.floorDiv(my - canvasY, canvasCell);
        if (col < 0 || col >= 21 || row < 0 || row >= 21) return;
        char[] bits = customBits().toCharArray();
        bits[row * 21 + col] = on ? '1' : '0';
        Nelianoptions.crosshairCustomPixels = new String(bits);
        if (on) Nelianoptions.crosshairCustom = true;
        else if (Nelianoptions.crosshairCustomPixels.indexOf('1') < 0) Nelianoptions.crosshairCustom = false;
    }

    private void drawPreview(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        boolean hover = followOn && mx >= x && mx < x + w && my >= y && my < y + h;
        int cx0 = x + w / 2, cy0 = y + h / 2;
        float tx = 0F, ty = 0F;
        if (hover) {
            tx = Math.max(-(w / 2 - 6), Math.min(w / 2 - 6, mx - cx0));
            ty = Math.max(-(h / 2 - 6), Math.min(h / 2 - 6, my - cy0));
        }
        float follow = 1.0F - (float) Math.exp(-frameDt * 16.0F);
        crossOffX += (tx - crossOffX) * follow;
        crossOffY += (ty - crossOffY) * follow;
        hoverAmt += ((hover ? 1.0F : 0.0F) - hoverAmt) * (1.0F - (float) Math.exp(-frameDt * 10.0F));
        int cx = Math.round(cx0 + crossOffX), cy = Math.round(cy0 + crossOffY);

        boolean world = previewBg == 0 && CrosshairPreviewView.hasWorld();
        Draw.roundRect(g, x - 4, y - 4, w + 8, h + 8, 12, 0xFF1A1A1A);
        g.fill(x, y, x + w, y + h, 0xFF000000);
        if (world) CrosshairPreviewView.drawWorld(g, x, y, w, h);
        else CrosshairPreviewView.drawPanorama(g, x, y, w, h);
        Draw.roundRing(g, x, y, w, h, 8, 1, hover ? 0xFF8A2BE2 : 0xFF3A3A3A, hover ? 0xFF8A2BE2 : 0xFF3A3A3A);

        int color = Nelianoptions.getCrosshairARGB();
        if (Nelianoptions.crosshairRainbow) {
            int rgb = Color.HSBtoRGB((System.currentTimeMillis() % 3000L) / 3000.0F, 1.0F, 1.0F) & 0xFFFFFF;
            color = (Nelianoptions.crosshairAlpha << 24) | rgb;
        }
        RenderPipeline pipe = Nelianoptions.crosshairVanillaBlending ? RenderPipelines.GUI_INVERT : RenderPipelines.GUI;
        if (Nelianoptions.crosshairCustom) {
            CrosshairRenderer.renderCustom(g, pipe, cx, cy, Nelianoptions.crosshairCustomPixels, color);
        } else {
            CrosshairRenderer.renderLines(g, pipe, cx, cy, Nelianoptions.crosshairGap, Nelianoptions.crosshairLength,
                    Nelianoptions.crosshairThickness, Nelianoptions.crosshairDot, color);
        }

        Draw.roundRect(g, x + 8, y + 8, 78, 16, 8, 0x99000000);
        Draw.text(g, "Live preview", x + 14, y + 12, 0xFFFFFFFF);
        String tag = world ? "In game" : previewBg == 0 ? "No world loaded" : "Panorama";
        int tw = Draw.width(tag) + 14;
        Draw.roundRect(g, x + w - 8 - tw, y + 8, tw, 16, 8, 0x99000000);
        Draw.text(g, tag, x + w - 8 - tw + 7, y + 12, 0xFFFFFFFF);
        String info = "Gap " + Nelianoptions.crosshairGap + "  Length " + Nelianoptions.crosshairLength + "  Thickness " + Nelianoptions.crosshairThickness;
        int iw = Draw.width(info) + 12;
        Draw.roundRect(g, x + 8, y + h - 24, iw, 16, 8, 0x99000000);
        Draw.text(g, info, x + 14, y + h - 20, 0xFFCCCCCC);
        if (followOn && hoverAmt < 0.5F) {
            String hint = "Hover to move";
            int hw = Draw.width(hint) + 12;
            if (x + 8 + iw + 4 + hw <= x + w - 8) {
                Draw.roundRect(g, x + w - 8 - hw, y + h - 24, hw, 16, 8, 0x99000000);
                Draw.text(g, hint, x + w - 8 - hw + 6, y + h - 20, 0xFFAAAAAA);
            }
        }
    }

    private static void label(GuiGraphics g, String text, int x, int y) {
        Draw.text(g, text, x, y, DESC);
    }

    private static void card(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        Draw.roundRect(g, x, y, w, h, 8, hover ? CARD_HOVER : CARD);
    }

    private float anim(int id, boolean on) {
        Animation a = anims.computeIfAbsent(id, k -> {
            Animation n = new Animation(Easing.EASE_OUT_CUBIC, 180L);
            n.setValue(on ? 1.0 : 0.0);
            return n;
        });
        a.animateTo(on ? 1.0 : 0.0);
        return (float) a.getValue();
    }

    private void toggleCard(GuiGraphics g, int id, int x, int y, int w, String title, String desc, boolean on, int mx, int my, int action) {
        card(g, x, y, w, 52, mx, my);
        Draw.text(g, title, x + 14, y + 8, TITLE);
        Draw.text(g, desc, x + 14, y + 29, DESC);
        float p = anim(id, on);
        int tx = x + w - 52, ty = y + 16;
        Draw.roundRect(g, tx, ty, 38, 20, 10, Draw.mix(OFF, ON, p));
        Draw.roundRect(g, tx + 2 + Math.round(18 * p), ty + 2, 16, 16, 8, 0xFFFFFFFF);
        hits.add(new int[] {x, y, w, 52, action, 0});
    }

    private void chip(GuiGraphics g, int x, int y, int w, int h, String text, boolean active, int mx, int my, int action, int param) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        Draw.roundRect(g, x, y, w, h, 8, active ? ON : hover ? CARD_HOVER : CARD);
        Draw.textCentered(g, text, x + w / 2.0F, y + (h - 8) / 2, active ? TITLE : 0xFFCCCCCC);
        hits.add(new int[] {x, y, w, h, action, param});
    }

    private void colorCard(GuiGraphics g, int x, int y, int w, int mx, int my) {
        card(g, x, y, w, 52, mx, my);
        int rgb = Nelianoptions.getCrosshairARGB() & 0xFFFFFF;
        Draw.text(g, "Crosshair Color", x + 14, y + 8, TITLE);
        Draw.text(g, String.format("#%06X", rgb), x + 14, y + 29, DESC);
        Draw.roundRect(g, x + w - 62, y + 10, 42, 32, 8, 0x33FFFFFF);
        Draw.roundRect(g, x + w - 60, y + 12, 38, 28, 7, 0xFF000000 | rgb);
        Draw.text(g, "▾", x + w - 16, y + 22, DESC);
        hits.add(new int[] {x, y, w, 52, A_PICK, 0});
    }

    private void drawSlider(GuiGraphics g, int id, int x, int y, int w, int mx, int my) {
        sliderX[id] = x;
        sliderY[id] = y;
        sliderW[id] = w;
        sliderOn[id] = true;
        int value = getSlider(id);
        sliders[id].draw(g, SLIDER_NAMES[id], id == 3 ? value + "%" : String.valueOf(value), value, MIN[id], MAX[id], x, y, w, 38, mx, my);
    }

    private static int getSlider(int id) {
        switch (id) {
            case 0: return Nelianoptions.crosshairGap;
            case 1: return Nelianoptions.crosshairLength;
            case 2: return Nelianoptions.crosshairThickness;
            default: return animSpeed;
        }
    }

    private static void setSlider(int id, int v) {
        switch (id) {
            case 0 -> Nelianoptions.crosshairGap = v;
            case 1 -> Nelianoptions.crosshairLength = v;
            case 2 -> Nelianoptions.crosshairThickness = (v / 2) * 2;
            default -> animSpeed = v;
        }
    }

    private void onHit(int action, int param) {
        switch (action) {
            case A_PICK -> {
                colorPicker = new ColorPicker(0, 0, Nelianoptions.getCrosshairARGB());
                colorPicker.setListener(c -> Nelianoptions.crosshairColor = c);
            }
            case A_DOT -> Nelianoptions.crosshairDot = !Nelianoptions.crosshairDot;
            case A_RAINBOW -> Nelianoptions.crosshairRainbow = !Nelianoptions.crosshairRainbow;
            case A_BG -> previewBg = param;
            case A_FOLLOW -> followOn = !followOn;
            case A_BLEND -> Nelianoptions.crosshairVanillaBlending = !Nelianoptions.crosshairVanillaBlending;
            case 20 -> customTab = false;
            case 21 -> customTab = true;
            case 23 -> {
                Nelianoptions.crosshairCustomPixels = "";
                Nelianoptions.crosshairCustom = false;
            }
            default -> { }
        }
    }

    @Override
    protected boolean mouseClickedFitted(MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x(), rawMy = (int) event.y(), button = event.button();
        if (colorPicker != null) {
            if (button == 0 && colorPicker.mouseClicked(mx, rawMy, 0)) {
                colorPicker = null;
                Nelianoptions.save();
            }
            return true;
        }
        int y0 = py();
        boolean inContent = rawMy >= y0 + 55 && rawMy <= y0 + PANEL_H - 10;
        int canvasMy = (int) (rawMy + scrollOffset);
        boolean onCanvas = inContent && customTab && mx >= canvasX && mx < canvasX + 21 * canvasCell
                && canvasMy >= canvasY && canvasMy < canvasY + 21 * canvasCell;
        if (onCanvas && (button == 0 || button == 1)) {
            if (button == 1) {
                erasing = true;
                setPixel(mx, canvasMy, false);
            } else {
                painting = true;
                setPixel(mx, canvasMy, true);
            }
            Nelianoptions.save();
            return true;
        }
        if (button != 0) return false;
        int x = px(), bs = 35, bx = x + PANEL_W - bs - 15, by = y0 + 10;
        if (mx >= bx && mx <= bx + bs && rawMy >= by && rawMy <= by + bs) {
            onClose();
            return true;
        }
        if (inContent) {
            int my = (int) (rawMy + scrollOffset);
            for (int i = 0; i < sliders.length; i++) {
                if (!sliderOn[i]) continue;
                float shown = sliders[i].getRenderedValue(getSlider(i));
                if (GuiSlider.hitTest(mx, my, sliderX[i], sliderY[i], sliderW[i], 38, shown, MIN[i], MAX[i])) {
                    dragging = i;
                    setSlider(i, GuiSlider.valueFromMouse(mx, sliderX[i], sliderW[i], MIN[i], MAX[i]));
                    return true;
                }
            }
            for (int[] h : new ArrayList<>(hits)) {
                if (mx >= h[0] && mx < h[0] + h[2] && my >= h[1] && my < h[1] + h[3]) {
                    onHit(h[4], h[5]);
                    Nelianoptions.save();
                    return true;
                }
            }
        }
        return true;
    }

    @Override
    protected boolean mouseDraggedFitted(MouseButtonEvent event, double dx, double dy) {
        int mx = (int) event.x(), my = (int) event.y();
        if (colorPicker != null) {
            colorPicker.mouseDragged(mx, my);
            return true;
        }
        int canvasMy = (int) (my + scrollOffset);
        if (painting) setPixel(mx, canvasMy, true);
        if (erasing) setPixel(mx, canvasMy, false);
        if (dragging >= 0) setSlider(dragging, GuiSlider.valueFromMouse(mx, sliderX[dragging], sliderW[dragging], MIN[dragging], MAX[dragging]));
        return true;
    }

    @Override
    protected boolean mouseReleasedFitted(MouseButtonEvent event) {
        if (colorPicker != null) colorPicker.mouseReleased();
        boolean changed = painting || erasing || dragging >= 0;
        painting = erasing = false;
        dragging = -1;
        if (changed) Nelianoptions.save();
        return true;
    }

    @Override
    protected boolean mouseScrolledFitted(double mx, double my, double h, double v) {
        if (colorPicker == null && v != 0) targetScroll = Math.max(0, Math.min(maxScroll, targetScroll - (float) Math.signum(v) * 30));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (colorPicker != null) {
                colorPicker = null;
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
        this.minecraft.setScreen(parent);
    }
}

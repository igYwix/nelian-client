package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.ModManager;
import client.Nelian.mods.core.NelianMod;
import client.Nelian.mods.core.Setting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Settings page built from a mod's {@link Setting}s (Bool, Slider, Mode, Color). Port of the 1.8.9
 * screen: header with back arrow and master switch, scrolling rows, colour picker, Reset.
 */
public class GuiModSettings extends Screen {
    private static final int W = 280;
    private static final int HEADER_H = 36;
    private static final int FOOTER_H = 30;
    private static final int MAX_H = 340;
    private static final int PAD = 12;
    private static final int ROW_PAD = 6;
    private static final int INNER = 8;
    private static final int GAP = 2;
    private static final int ROW_H = 24;
    private static final int SLIDER_H = 34;
    private static final int PICKER_EXTRA = 72;
    private static final int SW_Y = 30, HUE_Y = 52, BRI_Y = 68, ALP_Y = 84;
    private static final int BAR_H = 8, SW_SIZE = 14, SW_GAP = 6;
    private static final int BAR_HUE = 1, BAR_BRI = 2, BAR_ALPHA = 3;
    private static final int[] PRESETS = {
            0xFFFFFF, 0xFF5555, 0xFFAA33, 0xFFE14D, 0x55D68A, 0x4DD0E1, 0x5B8CFF, 0xB07CFF, 0xFF7AC6
    };

    private final Screen parent;
    private final NelianMod mod;
    private final Map<Object, Float> anims = new HashMap<>();
    private final Map<Setting.Color, Hsb> hsbCache = new HashMap<>();
    private final List<Setting<?>> expanded = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private int contentH;
    private int px, py, panelH, bodyY, bodyH;
    private float scroll, targetScroll, maxScroll;
    private float backdrop;
    private long lastFrameNanos;
    private Setting.Slider dragSlider;
    private Setting.Color dragColor;
    private int dragBar;

    private static class Row {
        Setting<?> setting;
        int y, h;
    }

    private static class Hsb {
        float h, s, b;
        int rgb = -1;
    }

    public GuiModSettings(Screen parent, NelianMod mod) {
        super(Component.literal(mod.name));
        this.parent = parent;
        this.mod = mod;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        float dt = frameDelta();
        backdrop += (1.0F - backdrop) * UiTheme.smooth(18F, dt);
        updateAnims(dt);
        layout();
        geometry();
        scroll += (targetScroll - scroll) * UiTheme.smooth(18F, dt);

        g.fill(0, 0, this.width, this.height, UiTheme.alpha(UiTheme.BACKDROP, backdrop));
        Draw.shadow(g, px, py, W, panelH, UiTheme.RADIUS, 8.0F, 1.0F);
        Draw.roundRect(g, px - 1, py - 1, W + 2, panelH + 2, UiTheme.RADIUS + 1, UiTheme.BORDER);
        Draw.roundRect(g, px, py, W, panelH, UiTheme.RADIUS, UiTheme.PANEL);

        drawHeader(g, mouseX, mouseY);
        drawBody(g, mouseX, mouseY);
        drawFooter(g, mouseX, mouseY);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (this.minecraft.level == null) {
            this.renderPanorama(g, partial);
            this.renderBlurredBackground(g);
        }
    }

    private void drawHeader(GuiGraphics g, int mouseX, int mouseY) {
        boolean backHover = inRect(mouseX, mouseY, px, py, 150, HEADER_H);
        int textY = py + (HEADER_H - 9) / 2;
        Icons.chevronLeft(g, px + PAD + 3, textY + 4, 9, backHover ? UiTheme.TEXT : UiTheme.TEXT_DIM);
        int maxTitle = W - PAD * 2 - 16 - 34;
        Draw.text(g, Draw.ellipsize(mod.name, maxTitle), px + PAD + 16, textY, UiTheme.TEXT);
        drawSwitch(g, masterSwitchX(), py + HEADER_H / 2, anim(mod, mod.isEnabled() ? 1f : 0f));
        g.fill(px + PAD, py + HEADER_H - 1, px + W - PAD, py + HEADER_H, UiTheme.DIVIDER);
    }

    private void drawBody(GuiGraphics g, int mouseX, int mouseY) {
        if (rows.isEmpty()) {
            Draw.text(g, "No settings", px + PAD, bodyY + 10, UiTheme.TEXT_FAINT);
            return;
        }
        g.enableScissor(px, bodyY, px + W, bodyY + bodyH);
        int rx = px + ROW_PAD, rw = W - ROW_PAD * 2;
        int ix = rx + INNER, iw = rw - INNER * 2;
        int base = bodyY + 4 - Math.round(scroll);
        for (Row r : rows) {
            int top = base + r.y;
            if (top + r.h < bodyY || top > bodyY + bodyH) continue;
            Setting<?> s = r.setting;
            int baseH = baseHeight(s);
            boolean over = mouseY >= bodyY && mouseY < bodyY + bodyH && inRect(mouseX, mouseY, rx, top, rw, baseH);
            if (over) Draw.roundRect(g, rx, top, rw, baseH, 5, UiTheme.ROW_HOVER);
            int labelY = top + (ROW_H - 9) / 2;
            int right = ix + iw;

            if (s instanceof Setting.Bool b) {
                Draw.text(g, s.name, ix, labelY, UiTheme.TEXT);
                drawSwitch(g, right - 26, top + ROW_H / 2, anim(s, b.isOn() ? 1f : 0f));
            } else if (s instanceof Setting.Slider sl) {
                Draw.text(g, s.name, ix, top + 5, UiTheme.TEXT);
                String v = formatSlider(sl);
                Draw.text(g, v, right - Draw.width(v), top + 5, UiTheme.TEXT_DIM);
                int ty = top + 22;
                int kx = ix + Math.round((iw - 8) * sl.progress());
                Draw.roundRect(g, ix, ty, iw, 4, 2, UiTheme.CONTROL);
                Draw.roundRect(g, ix, ty, kx - ix + 4, 4, 2, UiTheme.ACCENT);
                Draw.roundRect(g, kx, ty - 2, 8, 8, 4, UiTheme.KNOB);
            } else if (s instanceof Setting.Mode m) {
                Draw.text(g, s.name, ix, labelY, UiTheme.TEXT);
                String v = m.get();
                int pw = Math.max(54, Draw.width(v) + 16);
                Draw.roundRect(g, right - pw, top + 4, pw, 16, 5, over ? UiTheme.CONTROL_HOVER : UiTheme.CONTROL);
                Draw.text(g, v, right - pw + (pw - Draw.width(v)) / 2.0F, top + 8, UiTheme.TEXT);
            } else if (s instanceof Setting.Color c) {
                Draw.text(g, s.name, ix, labelY, UiTheme.TEXT);
                Draw.roundRect(g, right - 24, top + 5, 24, 14, 4, UiTheme.BORDER);
                Draw.roundRect(g, right - 23, top + 6, 22, 12, 3, UiTheme.PANEL);
                Draw.roundRect(g, right - 23, top + 6, 22, 12, 3, c.argb());
                if (anim(s, expanded.contains(s) ? 1f : 0f) >= 0.98F) drawPicker(g, c, ix, iw, top);
            }
        }
        g.disableScissor();
    }

    private void drawPicker(GuiGraphics g, Setting.Color c, int ix, int iw, int top) {
        Hsb hsb = hsbOf(c);
        int a = c.argb() >>> 24;
        int rgb = c.argb() & 0xFFFFFF;
        for (int i = 0; i < PRESETS.length; i++) {
            int sx = ix + i * (SW_SIZE + SW_GAP), sy = top + SW_Y;
            if (PRESETS[i] == rgb) Draw.roundRect(g, sx - 2, sy - 2, SW_SIZE + 4, SW_SIZE + 4, 6, UiTheme.ACCENT);
            Draw.roundRect(g, sx, sy, SW_SIZE, SW_SIZE, 4, 0xFF000000 | PRESETS[i]);
        }
        for (int x = 0; x < iw; x += 2) {
            float t = x / (float) iw;
            int x2 = ix + Math.min(iw, x + 2);
            g.fill(ix + x, top + HUE_Y, x2, top + HUE_Y + BAR_H, java.awt.Color.HSBtoRGB(t, 1f, 1f) | 0xFF000000);
            g.fill(ix + x, top + BRI_Y, x2, top + BRI_Y + BAR_H, java.awt.Color.HSBtoRGB(hsb.h, hsb.s, t) | 0xFF000000);
            g.fill(ix + x, top + ALP_Y, x2, top + ALP_Y + BAR_H, UiTheme.mix(UiTheme.PANEL, 0xFF000000 | rgb, t));
        }
        drawThumb(g, ix, iw, top + HUE_Y, hsb.h);
        drawThumb(g, ix, iw, top + BRI_Y, hsb.b);
        drawThumb(g, ix, iw, top + ALP_Y, a / 255f);
    }

    private static void drawThumb(GuiGraphics g, int ix, int iw, int y, float p) {
        int tx = ix + Math.round(p * (iw - 2));
        g.fill(tx - 1, y - 2, tx + 3, y + BAR_H + 2, UiTheme.PANEL);
        g.fill(tx, y - 1, tx + 2, y + BAR_H + 1, UiTheme.KNOB);
    }

    private static void drawSwitch(GuiGraphics g, int x, int cy, float t) {
        Draw.roundRect(g, x, cy - 7, 26, 14, 7, UiTheme.mix(UiTheme.CONTROL, UiTheme.ACCENT, t));
        Draw.roundRect(g, x + 2 + Math.round(12 * t), cy - 5, 10, 10, 5, UiTheme.KNOB);
    }

    private void drawFooter(GuiGraphics g, int mouseX, int mouseY) {
        int fy = py + panelH - FOOTER_H;
        g.fill(px + PAD, fy, px + W - PAD, fy + 1, UiTheme.DIVIDER);
        String label = "Reset";
        int bw = Draw.width(label) + 20;
        int bx = px + W - PAD - bw, by = fy + 6;
        boolean hover = inRect(mouseX, mouseY, bx, by, bw, 18);
        Draw.roundRect(g, bx, by, bw, 18, 5, hover ? UiTheme.CONTROL_HOVER : UiTheme.CONTROL);
        Draw.text(g, label, bx + 10, by + 5, hover ? UiTheme.TEXT : UiTheme.TEXT_DIM);
    }

    private static int baseHeight(Setting<?> s) {
        return s instanceof Setting.Slider ? SLIDER_H : ROW_H;
    }

    private void layout() {
        rows.clear();
        int y = 0;
        for (Setting<?> s : mod.getSettings()) {
            Row r = new Row();
            r.setting = s;
            r.y = y;
            r.h = baseHeight(s);
            if (s instanceof Setting.Color) r.h += Math.round(PICKER_EXTRA * anim(s, expanded.contains(s) ? 1f : 0f));
            rows.add(r);
            y += r.h + GAP;
        }
        contentH = Math.max(0, y - GAP);
    }

    private void geometry() {
        int wanted = HEADER_H + contentH + 8 + FOOTER_H;
        int limit = Math.min(MAX_H, this.height - 24);
        panelH = Math.max(HEADER_H + FOOTER_H + 40, Math.min(wanted, limit));
        px = (this.width - W) / 2;
        py = (this.height - panelH) / 2;
        bodyY = py + HEADER_H;
        bodyH = panelH - HEADER_H - FOOTER_H;
        maxScroll = Math.max(0, contentH + 8 - bodyH);
        targetScroll = Math.max(0, Math.min(targetScroll, maxScroll));
        scroll = Math.max(0, Math.min(scroll, maxScroll));
    }

    private int masterSwitchX() {
        return px + W - PAD - 26;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int button = event.button();
        int mouseX = (int) event.x(), mouseY = (int) event.y();
        if (button != 0 && button != 1) return false;
        layout();
        geometry();
        if (!inRect(mouseX, mouseY, px, py, W, panelH)) {
            back();
            return true;
        }
        if (mouseY < py + HEADER_H) {
            int sx = masterSwitchX(), cy = py + HEADER_H / 2;
            if (button == 0 && inRect(mouseX, mouseY, sx - 4, cy - 10, 34, 20)) {
                mod.toggle();
                Nelianoptions.save();
                ModManager.save();
            } else if (button == 0 && inRect(mouseX, mouseY, px, py, 150, HEADER_H)) {
                back();
            }
            return true;
        }
        int fy = py + panelH - FOOTER_H;
        if (mouseY >= fy) {
            int bw = Draw.width("Reset") + 20;
            if (button == 0 && inRect(mouseX, mouseY, px + W - PAD - bw, fy + 6, bw, 18)) {
                for (Setting<?> s : mod.getSettings()) s.reset();
                ModManager.save();
            }
            return true;
        }
        int rx = px + ROW_PAD, rw = W - ROW_PAD * 2;
        int ix = rx + INNER, iw = rw - INNER * 2;
        int base = bodyY + 4 - Math.round(scroll);
        for (Row r : rows) {
            int top = base + r.y;
            if (!inRect(mouseX, mouseY, rx, top, rw, r.h)) continue;
            Setting<?> s = r.setting;
            if (s instanceof Setting.Bool b && button == 0) {
                b.toggle();
                ModManager.save();
            } else if (s instanceof Setting.Slider sl && button == 0) {
                dragSlider = sl;
                applySlider(sl, mouseX);
            } else if (s instanceof Setting.Mode m) {
                if (button == 0) m.next(); else m.previous();
                ModManager.save();
            } else if (s instanceof Setting.Color c && button == 0) {
                if (mouseY < top + ROW_H) {
                    if (!expanded.remove(s)) expanded.add(s);
                } else if (anim(s, expanded.contains(s) ? 1f : 0f) >= 0.98F) {
                    clickPicker(c, mouseX, mouseY, ix, iw, top);
                }
            }
            return true;
        }
        return true;
    }

    private void clickPicker(Setting.Color c, int mouseX, int mouseY, int ix, int iw, int top) {
        for (int i = 0; i < PRESETS.length; i++) {
            int sx = ix + i * (SW_SIZE + SW_GAP);
            if (inRect(mouseX, mouseY, sx, top + SW_Y, SW_SIZE, SW_SIZE)) {
                c.set((c.argb() & 0xFF000000) | PRESETS[i]);
                ModManager.save();
                return;
            }
        }
        int[] ys = {HUE_Y, BRI_Y, ALP_Y};
        int[] bars = {BAR_HUE, BAR_BRI, BAR_ALPHA};
        for (int i = 0; i < ys.length; i++) {
            if (inRect(mouseX, mouseY, ix, top + ys[i] - 3, iw, BAR_H + 6)) {
                dragColor = c;
                dragBar = bars[i];
                applyBar(c, dragBar, mouseX);
                return;
            }
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragSlider != null) applySlider(dragSlider, (int) event.x());
        else if (dragColor != null) applyBar(dragColor, dragBar, (int) event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragSlider != null || dragColor != null) ModManager.save();
        dragSlider = null;
        dragColor = null;
        dragBar = 0;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (v != 0) targetScroll = Math.max(0, Math.min(maxScroll, targetScroll - (float) Math.signum(v) * 28));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            back();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        ModManager.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void back() {
        this.minecraft.setScreen(parent);
    }

    private void applySlider(Setting.Slider s, int mouseX) {
        int ix = px + ROW_PAD + INNER, iw = W - ROW_PAD * 2 - INNER * 2;
        float p = Math.max(0f, Math.min(1f, (mouseX - ix - 4) / (float) (iw - 8)));
        s.set(s.min + p * (s.max - s.min));
    }

    private void applyBar(Setting.Color c, int bar, int mouseX) {
        int ix = px + ROW_PAD + INNER, iw = W - ROW_PAD * 2 - INNER * 2;
        float p = Math.max(0f, Math.min(1f, (mouseX - ix) / (float) (iw - 1)));
        Hsb m = hsbOf(c);
        int a = c.argb() >>> 24;
        if (bar == BAR_HUE) {
            m.h = p;
            if (m.s < 0.1f) m.s = 0.85f;
            if (m.b < 0.2f) m.b = 0.9f;
        } else if (bar == BAR_BRI) {
            m.b = p;
        } else {
            a = Math.round(p * 255f);
        }
        int rgb = java.awt.Color.HSBtoRGB(m.h, m.s, m.b) & 0xFFFFFF;
        m.rgb = rgb;
        c.set((a << 24) | rgb);
    }

    private Hsb hsbOf(Setting.Color c) {
        int rgb = c.argb() & 0xFFFFFF;
        Hsb m = hsbCache.get(c);
        if (m == null || m.rgb != rgb) {
            float[] f = java.awt.Color.RGBtoHSB((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, null);
            if (m == null) {
                m = new Hsb();
                hsbCache.put(c, m);
            }
            m.h = f[0];
            m.s = f[1];
            m.b = f[2];
            m.rgb = rgb;
        }
        return m;
    }

    private static String formatSlider(Setting.Slider s) {
        String fmt = s.step >= 1f ? "%.0f" : (s.step >= 0.1f ? "%.1f" : "%.2f");
        return String.format(Locale.ROOT, fmt, s.getFloat());
    }

    private void updateAnims(float dt) {
        animate(mod, mod.isEnabled() ? 1f : 0f, dt);
        for (Setting<?> s : mod.getSettings()) {
            if (s instanceof Setting.Bool b) animate(s, b.isOn() ? 1f : 0f, dt);
            else if (s instanceof Setting.Color) animate(s, expanded.contains(s) ? 1f : 0f, dt);
        }
    }

    private float animate(Object key, float target, float dt) {
        Float cur = anims.get(key);
        float v = cur == null ? target : cur + (target - cur) * UiTheme.smooth(22F, dt);
        if (Math.abs(target - v) < 0.002F) v = target;
        anims.put(key, v);
        return v;
    }

    private float anim(Object key, float fallback) {
        Float v = anims.get(key);
        return v == null ? fallback : v;
    }

    private float frameDelta() {
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 1.0F / 60.0F : (now - lastFrameNanos) / 1.0E9F;
        lastFrameNanos = now;
        return Math.max(0.0F, Math.min(dt, 0.05F));
    }

    private static boolean inRect(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}

package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;
import client.Nelian.mods.core.ModManager;
import client.Nelian.mods.core.NelianMod;
import client.Nelian.mods.core.Setting;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class GuiModSettings extends GuiScreen {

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

    private final GuiScreen parent;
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

    public GuiModSettings(GuiScreen parent, NelianMod mod) {
        this.parent = parent;
        this.mod = mod;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = frameDelta();
        backdrop += (1.0F - backdrop) * UiTheme.smooth(18F, dt);
        updateAnims(dt);
        layout();
        geometry();
        scroll += (targetScroll - scroll) * UiTheme.smooth(18F, dt);

        Gui.drawRect(0, 0, this.width, this.height, UiTheme.alpha(UiTheme.BACKDROP, backdrop));

        RenderUtil.roundedRectangle(px - 1, py - 1, W + 2, panelH + 2, UiTheme.RADIUS + 1, UiTheme.BORDER);
        RenderUtil.roundedRectangle(px, py, W, panelH, UiTheme.RADIUS, UiTheme.PANEL);

        drawHeader(mouseX, mouseY);
        drawBody(mouseX, mouseY);
        drawFooter(mouseX, mouseY);

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawHeader(int mouseX, int mouseY) {
        boolean backHover = inRect(mouseX, mouseY, px, py, 150, HEADER_H);
        int textY = py + (HEADER_H - mc.fontRendererObj.FONT_HEIGHT) / 2;
        mc.fontRendererObj.drawString("\u2190", px + PAD, textY, backHover ? UiTheme.TEXT : UiTheme.TEXT_DIM);
        int titleX = px + PAD + 16;
        int maxTitle = W - PAD * 2 - 16 - 34;
        mc.fontRendererObj.drawString(mc.fontRendererObj.trimStringToWidth(mod.name, maxTitle), titleX, textY, UiTheme.TEXT);

        float t = anim(mod, mod.isEnabled() ? 1f : 0f);
        drawSwitch(masterSwitchX(), py + HEADER_H / 2, t);

        Gui.drawRect(px + PAD, py + HEADER_H - 1, px + W - PAD, py + HEADER_H, UiTheme.DIVIDER);
    }

    private void drawBody(int mouseX, int mouseY) {
        if (rows.isEmpty()) {
            mc.fontRendererObj.drawString("No settings", px + PAD, bodyY + 10, UiTheme.TEXT_FAINT);
            return;
        }
        enableScissor(px, bodyY, W, bodyH);

        int rx = px + ROW_PAD, rw = W - ROW_PAD * 2;
        int ix = rx + INNER, iw = rw - INNER * 2;
        int base = bodyY + 4 - Math.round(scroll);
        int fh = mc.fontRendererObj.FONT_HEIGHT;

        for (Row r : rows) {
            int top = base + r.y;
            if (top + r.h < bodyY || top > bodyY + bodyH) continue;
            Setting<?> s = r.setting;
            int baseH = baseHeight(s);
            boolean over = mouseY >= bodyY && mouseY < bodyY + bodyH
                    && inRect(mouseX, mouseY, rx, top, rw, baseH);
            if (over) RenderUtil.roundedRectangle(rx, top, rw, baseH, 5, UiTheme.ROW_HOVER);

            int labelY = top + (ROW_H - fh) / 2;
            int right = ix + iw;

            if (s instanceof Setting.Bool) {
                Setting.Bool b = (Setting.Bool) s;
                mc.fontRendererObj.drawString(s.name, ix, labelY, UiTheme.TEXT);
                drawSwitch(right - 26, top + ROW_H / 2, anim(s, b.isOn() ? 1f : 0f));

            } else if (s instanceof Setting.Slider) {
                Setting.Slider sl = (Setting.Slider) s;
                mc.fontRendererObj.drawString(s.name, ix, top + 5, UiTheme.TEXT);
                String v = formatSlider(sl);
                mc.fontRendererObj.drawString(v, right - mc.fontRendererObj.getStringWidth(v), top + 5, UiTheme.TEXT_DIM);
                int ty = top + 22;
                float p = sl.progress();
                int kx = ix + Math.round((iw - 8) * p);
                RenderUtil.roundedRectangle(ix, ty, iw, 4, 2, UiTheme.CONTROL);
                RenderUtil.roundedRectangle(ix, ty, kx - ix + 4, 4, 2, UiTheme.ACCENT);
                RenderUtil.roundedRectangle(kx, ty - 2, 8, 8, 4, UiTheme.KNOB);

            } else if (s instanceof Setting.Mode) {
                Setting.Mode m = (Setting.Mode) s;
                mc.fontRendererObj.drawString(s.name, ix, labelY, UiTheme.TEXT);
                String v = m.get();
                int pw = Math.max(54, mc.fontRendererObj.getStringWidth(v) + 16);
                RenderUtil.roundedRectangle(right - pw, top + 4, pw, 16, 5, over ? UiTheme.CONTROL_HOVER : UiTheme.CONTROL);
                mc.fontRendererObj.drawString(v, right - pw + (pw - mc.fontRendererObj.getStringWidth(v)) / 2, top + 8, UiTheme.TEXT);

            } else if (s instanceof Setting.Color) {
                Setting.Color c = (Setting.Color) s;
                mc.fontRendererObj.drawString(s.name, ix, labelY, UiTheme.TEXT);
                RenderUtil.roundedRectangle(right - 24, top + 5, 24, 14, 4, UiTheme.BORDER);
                RenderUtil.roundedRectangle(right - 23, top + 6, 22, 12, 3, UiTheme.PANEL);
                RenderUtil.roundedRectangle(right - 23, top + 6, 22, 12, 3, c.argb());
                if (anim(s, expanded.contains(s) ? 1f : 0f) >= 0.98F) drawPicker(c, ix, iw, top);
            }
        }
        disableScissor();
    }

    private void drawPicker(Setting.Color c, int ix, int iw, int top) {
        Hsb hsb = hsbOf(c);
        int a = c.argb() >>> 24;
        int rgb = c.argb() & 0xFFFFFF;

        for (int i = 0; i < PRESETS.length; i++) {
            int sx = ix + i * (SW_SIZE + SW_GAP), sy = top + SW_Y;
            if (PRESETS[i] == rgb) RenderUtil.roundedRectangle(sx - 2, sy - 2, SW_SIZE + 4, SW_SIZE + 4, 6, UiTheme.ACCENT);
            RenderUtil.roundedRectangle(sx, sy, SW_SIZE, SW_SIZE, 4, 0xFF000000 | PRESETS[i]);
        }

        for (int x = 0; x < iw; x += 2) {
            float t = x / (float) iw;
            int x2 = ix + Math.min(iw, x + 2);
            Gui.drawRect(ix + x, top + HUE_Y, x2, top + HUE_Y + BAR_H, java.awt.Color.HSBtoRGB(t, 1f, 1f) | 0xFF000000);
            Gui.drawRect(ix + x, top + BRI_Y, x2, top + BRI_Y + BAR_H, java.awt.Color.HSBtoRGB(hsb.h, hsb.s, t) | 0xFF000000);
            Gui.drawRect(ix + x, top + ALP_Y, x2, top + ALP_Y + BAR_H, UiTheme.mix(UiTheme.PANEL, 0xFF000000 | rgb, t));
        }
        drawThumb(ix, iw, top + HUE_Y, hsb.h);
        drawThumb(ix, iw, top + BRI_Y, hsb.b);
        drawThumb(ix, iw, top + ALP_Y, a / 255f);
    }

    private void drawThumb(int ix, int iw, int y, float p) {
        int tx = ix + Math.round(p * (iw - 2));
        Gui.drawRect(tx - 1, y - 2, tx + 3, y + BAR_H + 2, UiTheme.PANEL);
        Gui.drawRect(tx, y - 1, tx + 2, y + BAR_H + 1, UiTheme.KNOB);
    }

    private void drawSwitch(int x, int cy, float t) {
        RenderUtil.roundedRectangle(x, cy - 7, 26, 14, 7, UiTheme.mix(UiTheme.CONTROL, UiTheme.ACCENT, t));
        RenderUtil.roundedRectangle(x + 2 + Math.round(12 * t), cy - 5, 10, 10, 5, UiTheme.KNOB);
    }

    private void drawFooter(int mouseX, int mouseY) {
        int fy = py + panelH - FOOTER_H;
        Gui.drawRect(px + PAD, fy, px + W - PAD, fy + 1, UiTheme.DIVIDER);
        String label = "Reset";
        int bw = mc.fontRendererObj.getStringWidth(label) + 20;
        int bx = px + W - PAD - bw, by = fy + 6;
        boolean hover = inRect(mouseX, mouseY, bx, by, bw, 18);
        RenderUtil.roundedRectangle(bx, by, bw, 18, 5, hover ? UiTheme.CONTROL_HOVER : UiTheme.CONTROL);
        mc.fontRendererObj.drawString(label, bx + 10, by + 5, hover ? UiTheme.TEXT : UiTheme.TEXT_DIM);
    }


    private int baseHeight(Setting<?> s) {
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
            if (s instanceof Setting.Color) {
                r.h += Math.round(PICKER_EXTRA * anim(s, expanded.contains(s) ? 1f : 0f));
            }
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

 

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        if (button != 0 && button != 1) return;
        layout();
        geometry();

        if (!inRect(mouseX, mouseY, px, py, W, panelH)) {
            back();
            return;
        }

        // baslik
        if (mouseY < py + HEADER_H) {
            int sx = masterSwitchX(), cy = py + HEADER_H / 2;
            if (button == 0 && inRect(mouseX, mouseY, sx - 4, cy - 10, 34, 20)) {
                mod.toggle();
                Nelianoptions.save();
                ModManager.save();
            } else if (button == 0 && inRect(mouseX, mouseY, px, py, 150, HEADER_H)) {
                back();
            }
            return;
        }

        // alt bar
        int fy = py + panelH - FOOTER_H;
        if (mouseY >= fy) {
            String label = "Reset";
            int bw = mc.fontRendererObj.getStringWidth(label) + 20;
            if (button == 0 && inRect(mouseX, mouseY, px + W - PAD - bw, fy + 6, bw, 18)) {
                for (Setting<?> s : mod.getSettings()) s.reset();
                ModManager.save();
            }
            return;
        }

        int rx = px + ROW_PAD, rw = W - ROW_PAD * 2;
        int ix = rx + INNER, iw = rw - INNER * 2;
        int base = bodyY + 4 - Math.round(scroll);
        for (Row r : rows) {
            int top = base + r.y;
            if (!inRect(mouseX, mouseY, rx, top, rw, r.h)) continue;
            Setting<?> s = r.setting;

            if (s instanceof Setting.Bool && button == 0) {
                ((Setting.Bool) s).toggle();
                ModManager.save();
            } else if (s instanceof Setting.Slider && button == 0) {
                dragSlider = (Setting.Slider) s;
                applySlider(dragSlider, mouseX);
            } else if (s instanceof Setting.Mode) {
                Setting.Mode m = (Setting.Mode) s;
                if (button == 0) m.next(); else m.previous();
                ModManager.save();
            } else if (s instanceof Setting.Color && button == 0) {
                Setting.Color c = (Setting.Color) s;
                if (mouseY < top + ROW_H) {
                    if (!expanded.remove(s)) expanded.add(s);
                } else if (anim(s, expanded.contains(s) ? 1f : 0f) >= 0.98F) {
                    clickPicker(c, mouseX, mouseY, ix, iw, top);
                }
            }
            return;
        }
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
    protected void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceLastClick) {
        if (dragSlider != null) applySlider(dragSlider, mouseX);
        else if (dragColor != null) applyBar(dragColor, dragBar, mouseX);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (dragSlider != null || dragColor != null) ModManager.save();
        dragSlider = null;
        dragColor = null;
        dragBar = 0;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            targetScroll -= Math.signum(wheel) * 28;
            targetScroll = Math.max(0, Math.min(targetScroll, maxScroll));
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            back();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void onGuiClosed() {
        ModManager.save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void back() {
        mc.displayGuiScreen(parent);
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
            if (s instanceof Setting.Bool) animate(s, ((Setting.Bool) s).isOn() ? 1f : 0f, dt);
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

    private void enableScissor(int x, int y, int w, int h) {
        int scale = new ScaledResolution(this.mc).getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x * scale, this.mc.displayHeight - (y + h) * scale, w * scale, h * scale);
    }

    private void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }
}
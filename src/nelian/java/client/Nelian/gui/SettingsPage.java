package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Common frame of the 1.8.9 mod settings pages (Keystrokes, CPS, Hitbox, ...): 720x420 glass
 * window, title, round back button, a scrolling list with section labels and 34 px cards (toggle,
 * colour, slider, mode), the colour picker dialog and a short open animation. A page only
 * describes its controls in {@link #build}, at the same positions the 1.8.9 page computed, and
 * may draw extra things (previews) in {@link #drawExtra}.
 */
public abstract class SettingsPage extends FittedScreen {
    protected static final int PANEL_W = 720, PANEL_H = 420;
    protected static final int CARD_H = 34;
    protected static final int ROW_GAP = 8;
    /** Text rows: full width, field plus a hint/error line. */
    protected static final int TEXT_H = 48;
    private static final int ERROR_COLOR = 0xFFFF6B6B;
    private static final int ANIM_MS = 200;

    private final Screen parent;
    private final String pageTitle;
    private final long openTime = System.currentTimeMillis();
    private final ToggleRenderer toggles = new ToggleRenderer();
    private final List<Control> controls = new ArrayList<>();
    private final java.util.Map<String, GuiSlider> sliders = new java.util.HashMap<>();
    private float scrollOffset, targetScroll, maxScroll;
    private boolean devScroll = true;
    private ColorPicker colorPicker;
    private Control dragging;
    /** Text setting being edited and its uncommitted text (only valid text is stored). */
    private client.Nelian.mods.core.Setting.Text editing;
    private String draft = "";

    protected SettingsPage(Screen parent, String title) {
        super(Component.literal(title));
        this.parent = parent;
        this.pageTitle = title;
    }

    // ------------------------------------------------------------------ geometry shared with 1.8.9

    protected int panelX() { return (width - PANEL_W) / 2; }
    protected int panelY() { return (height - PANEL_H) / 2; }
    /** Left edge of the list. */
    protected int startX() { return panelX() + 20; }
    /** Top of the list content (before scrolling). */
    protected int top() { return panelY() + 55 + 5; }

    /** Height of the scrolling content, from {@link #top()}. */
    protected abstract float contentHeight();

    /** Adds this page's controls with {@code add*}; called every frame and before clicks. */
    protected abstract void build();

    /** Extra drawing inside the scrolled list (previews); mouseY is already in list space. */
    protected void drawExtra(GuiGraphics g, int mouseX, int mouseY) { }

    // ------------------------------------------------------------------ controls

    private abstract static class Control {
        final String label;
        final int x, y, w, h;

        Control(String label, int x, int y, int w, int h) {
            this.label = label;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        boolean contains(int mx, int my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private static final class Section extends Control {
        Section(String label, int x, int y) { super(label, x, y, 0, 0); }
        @Override boolean contains(int mx, int my) { return false; }
    }

    private static final class Toggle extends Control {
        final BooleanSupplier get;
        final Runnable flip;
        final int key;
        Toggle(String label, int x, int y, int w, BooleanSupplier get, Runnable flip, int key) {
            super(label, x, y, w, CARD_H);
            this.get = get;
            this.flip = flip;
            this.key = key;
        }
    }

    private static final class ColorRow extends Control {
        final IntSupplier get;
        final IntConsumer set;
        ColorRow(String label, int x, int y, int w, IntSupplier get, IntConsumer set) {
            super(label, x, y, w, CARD_H);
            this.get = get;
            this.set = set;
        }
    }

    private static final class Slider extends Control {
        final IntSupplier get;
        final IntConsumer set;
        final int min, max;
        final IntFunction<String> format;
        Slider(String label, int x, int y, int w, int h, IntSupplier get, IntConsumer set, int min, int max, IntFunction<String> format) {
            super(label, x, y, w, h);
            this.get = get;
            this.set = set;
            this.min = min;
            this.max = max;
            this.format = format;
        }
    }

    /** Label, short track and value on one card (1.8.9 Hitbox / Nametag pages). */
    private static final class InlineSlider extends Control {
        final IntSupplier get;
        final IntConsumer set;
        final int min, max;
        final IntFunction<String> format;
        InlineSlider(String label, int x, int y, int w, IntSupplier get, IntConsumer set, int min, int max, IntFunction<String> format) {
            super(label, x, y, w, CARD_H);
            this.get = get;
            this.set = set;
            this.min = min;
            this.max = max;
            this.format = format;
        }
        int trackX() { return x + 110; }
        int trackW() { return w - 110 - 46; }
        int valueAt(int mouseX) {
            float t = Math.max(0, Math.min(1, (mouseX - trackX()) / (float) trackW()));
            return min + Math.round((max - min) * t);
        }
    }

    /** Big card with title, description and a switch (preview pages). */
    private static final class CardToggle extends Control {
        final String desc;
        final BooleanSupplier get;
        final Runnable flip;
        final int key;
        CardToggle(String title, String desc, int x, int y, int w, int h, BooleanSupplier get, Runnable flip, int key) {
            super(title, x, y, w, h);
            this.desc = desc;
            this.get = get;
            this.flip = flip;
            this.key = key;
        }
    }

    /** Big card with title, hex value and a colour swatch. */
    private static final class CardColor extends Control {
        final IntSupplier get;
        final IntConsumer set;
        CardColor(String title, int x, int y, int w, int h, IntSupplier get, IntConsumer set) {
            super(title, x, y, w, h);
            this.get = get;
            this.set = set;
        }
    }

    /** Big card with title, description and a sliding two-option selector (1.8.9 Better Chat rows). */
    private static final class CardSegment extends Control {
        final String desc, left, right;
        final BooleanSupplier isRight;
        final Runnable setLeft, setRight;
        final int key;
        CardSegment(String title, String desc, int x, int y, int w, String left, String right, BooleanSupplier isRight, Runnable setLeft, Runnable setRight, int key) {
            super(title, x, y, w, 52);
            this.desc = desc;
            this.left = left;
            this.right = right;
            this.isRight = isRight;
            this.setLeft = setLeft;
            this.setRight = setRight;
            this.key = key;
        }
        int segX() { return x + w - 132 - 12; }
    }

    /** Selectable colour card: swatch, title, hex; click selects it (1.8.9 Time Changer sky colours). */
    private static final class SwatchCard extends Control {
        final IntSupplier color;
        final BooleanSupplier selected;
        final Runnable select;
        SwatchCard(String title, int x, int y, int w, int h, IntSupplier color, BooleanSupplier selected, Runnable select) {
            super(title, x, y, w, h);
            this.color = color;
            this.selected = selected;
            this.select = select;
        }
    }

    /** Small selectable chip (preview background, presets). */
    private static final class Chip extends Control {
        final BooleanSupplier active;
        final Runnable click;
        Chip(String label, int x, int y, int w, int h, BooleanSupplier active, Runnable click) {
            super(label, x, y, w, h);
            this.active = active;
            this.click = click;
        }
    }

    /** One-line text field ({@link client.Nelian.mods.core.Setting.Text}). */
    private static final class TextRow extends Control {
        final client.Nelian.mods.core.Setting.Text setting;
        TextRow(client.Nelian.mods.core.Setting.Text setting, int x, int y, int w) {
            super(setting.name, x, y, w, TEXT_H);
            this.setting = setting;
        }
        int fieldX() { return x + 110; }
        int fieldW() { return w - 110 - 12; }
    }

    private static final class Mode extends Control {
        final Supplier<String> get;
        final Runnable next, previous;
        Mode(String label, int x, int y, int w, Supplier<String> get, Runnable next, Runnable previous) {
            super(label, x, y, w, CARD_H);
            this.get = get;
            this.next = next;
            this.previous = previous;
        }
    }

    protected void addSection(String label, int x, int y) {
        controls.add(new Section(label, x, y));
    }

    protected void addToggle(String label, int x, int y, int w, BooleanSupplier get, Runnable flip) {
        controls.add(new Toggle(label, x, y, w, get, flip, controls.size()));
    }

    protected void addColor(String label, int x, int y, int w, IntSupplier get, IntConsumer set) {
        controls.add(new ColorRow(label, x, y, w, get, set));
    }

    protected void addSlider(String label, int x, int y, int w, IntSupplier get, IntConsumer set, int min, int max) {
        addSlider(label, x, y, w, get, set, min, max, String::valueOf);
    }

    protected void addSlider(String label, int x, int y, int w, IntSupplier get, IntConsumer set, int min, int max, IntFunction<String> format) {
        controls.add(new Slider(label, x, y, w, CARD_H, get, set, min, max, format));
    }

    /** Taller slider card (38 px) of the preview pages (Crosshair, Scoreboard, Tab List). */
    protected void addTallSlider(String label, int x, int y, int w, IntSupplier get, IntConsumer set, int min, int max, IntFunction<String> format) {
        controls.add(new Slider(label, x, y, w, 38, get, set, min, max, format));
    }

    protected void addInlineSlider(String label, int x, int y, int w, IntSupplier get, IntConsumer set, int min, int max, IntFunction<String> format) {
        controls.add(new InlineSlider(label, x, y, w, get, set, min, max, format));
    }

    protected void addCardToggle(String title, String desc, int x, int y, int w, int h, BooleanSupplier get, Runnable flip) {
        controls.add(new CardToggle(title, desc, x, y, w, h, get, flip, 1000 + controls.size()));
    }

    protected void addCardColor(String title, int x, int y, int w, int h, IntSupplier get, IntConsumer set) {
        controls.add(new CardColor(title, x, y, w, h, get, set));
    }

    protected void addCardSegment(String title, String desc, int x, int y, int w, String left, String right, BooleanSupplier isRight, Runnable setLeft, Runnable setRight) {
        controls.add(new CardSegment(title, desc, x, y, w, left, right, isRight, setLeft, setRight, 2000 + controls.size()));
    }

    protected void addSwatchCard(String title, int x, int y, int w, int h, IntSupplier color, BooleanSupplier selected, Runnable select) {
        controls.add(new SwatchCard(title, x, y, w, h, color, selected, select));
    }

    protected void addChip(String label, int x, int y, int w, int h, BooleanSupplier active, Runnable click) {
        controls.add(new Chip(label, x, y, w, h, active, click));
    }

    /** One {@link client.Nelian.mods.core.Setting} as a compact row (1.8.9 GuiSettingGrid look). */
    protected void addSetting(client.Nelian.mods.core.Setting<?> setting, int x, int y, int w) {
        if (setting instanceof client.Nelian.mods.core.Setting.Text t) {
            controls.add(new TextRow(t, x, y, w));
        } else if (setting instanceof client.Nelian.mods.core.Setting.Bool b) {
            addToggle(b.name, x, y, w, b::isOn, b::toggle);
        } else if (setting instanceof client.Nelian.mods.core.Setting.Color c) {
            addColor(c.name, x, y, w, c::argb, v -> c.set(v));
        } else if (setting instanceof client.Nelian.mods.core.Setting.Mode m) {
            addMode(m.name, x, y, w, m::get, m::next, m::previous);
        } else if (setting instanceof client.Nelian.mods.core.Setting.Slider sl) {
            float step = sl.step > 0 ? sl.step : (sl.max - sl.min) / 100f;
            int steps = Math.max(1, Math.round((sl.max - sl.min) / step));
            addInlineSlider(sl.name, x, y, w,
                    () -> Math.round((sl.getFloat() - sl.min) / step),
                    i -> sl.set(sl.min + i * step),
                    0, steps,
                    i -> {
                        String text = sl.step >= 1f ? String.valueOf(sl.getInt()) : String.format(Locale.ROOT, "%.1f", sl.getFloat());
                        if (sl.max == 100f && sl.step >= 1f) text += "%";
                        return text;
                    });
        }
    }

    protected void addMode(String label, int x, int y, int w, Supplier<String> get, Runnable next, Runnable previous) {
        controls.add(new Mode(label, x, y, w, get, next, previous));
    }

    /** Background of the two-option switches (translucent, like the cards). */
    private static final int SEGMENT_BG = 0x40000000;
    private long frameClock;
    private float frameDt;
    /** Hover/selection fades, keyed by control position (controls are rebuilt every frame). */
    private final java.util.Map<Long, float[]> fades = new java.util.HashMap<>();

    /** 0..1 fade (~150 ms) of a control's hover ({@code channel} 0) or selected (1) state. */
    private float fade(Control c, int channel, boolean on) {
        long key = ((long) c.x << 36) ^ ((long) c.y << 8) ^ channel;
        float target = on ? 1.0F : 0.0F;
        float[] f = fades.get(key);
        if (f == null) {
            fades.put(key, new float[]{target});
            return target;
        }
        f[0] += (target - f[0]) * (1.0F - (float) Math.exp(-frameDt * 18.0F));
        if (Math.abs(target - f[0]) < 0.002F) f[0] = target;
        return f[0];
    }

    private void rebuild() {
        controls.clear();
        build();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void renderFitted(GuiGraphics g, int mouseX, int mouseY, float partial) {
        int pickerMouseX = mouseX, pickerMouseY = mouseY;
        if (colorPicker != null) mouseX = mouseY = Integer.MIN_VALUE;
        float t = Math.min(1f, (System.currentTimeMillis() - openTime) / (float) ANIM_MS);
        float ease = 1f - (1f - t) * (1f - t) * (1f - t);
        float sc = 0.97f + 0.03f * ease;
        int px = panelX(), py = panelY();
        maxScroll = Math.max(0, contentHeight() - (PANEL_H - 75));
        if (devScroll && client.Nelian.Nelianinfo.devLaunchAllowed()) {
            devScroll = false;
            String ds = System.getenv("NELIAN_DEV_SCROLL"); // dev screenshots of the lower part of a page
            if (ds != null) targetScroll = Math.min(maxScroll, Float.parseFloat(ds));
        }
        long now = System.nanoTime();
        frameDt = frameClock == 0L ? 0.0F : Math.min(0.1F, (now - frameClock) / 1.0E9F);
        frameClock = now;
        // frame-rate independent: the same glide at 30 and 300 FPS
        scrollOffset += (targetScroll - scrollOffset) * (1.0F - (float) Math.exp(-frameDt * 16.0F));
        if (Math.abs(targetScroll - scrollOffset) < 0.05f) scrollOffset = targetScroll;
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        g.pose().pushMatrix();
        g.pose().translate(px + PANEL_W * 0.5f, py + PANEL_H * 0.5f);
        g.pose().scale(sc, sc);
        g.pose().translate(-(px + PANEL_W * 0.5f), -(py + PANEL_H * 0.5f));

        GuiStyle.drawBlurredPanel(g, px, py, PANEL_W, PANEL_H, 12, GuiStyle.Theme.PANEL);
        GuiStyle.drawTitle(g, pageTitle, px + 25, py + 20);
        int backSize = 35, backX = px + PANEL_W - backSize - 15, backY = py + 10;
        GuiStyle.drawBackButton(g, backX, backY, backSize,
                mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize);

        int listStartY = py + 55;
        scissor(g, px, listStartY, PANEL_W, PANEL_H - 65);
        g.pose().pushMatrix();
        g.pose().translate(0, -scrollOffset);
        int cmy = mouseY == Integer.MIN_VALUE ? mouseY : (int) (mouseY + scrollOffset);
        rebuild();
        for (Control c : controls) drawControl(g, c, mouseX, cmy);
        drawExtra(g, mouseX, cmy);
        g.pose().popMatrix();
        g.disableScissor();
        g.pose().popMatrix();

        if (colorPicker != null) {
            colorPicker.setPosition(px + PANEL_W / 2 - 150, py + PANEL_H / 2 - 140);
            colorPicker.render(g, pickerMouseX, pickerMouseY);
        }
    }

    private void drawControl(GuiGraphics g, Control c, int mouseX, int mouseY) {
        if (c instanceof Section) {
            Draw.text(g, c.label.toUpperCase(Locale.ROOT), c.x, c.y, GuiStyle.Theme.DESC);
            return;
        }
        if (c instanceof Slider s) {
            GuiSlider slider = sliders.computeIfAbsent(s.label, k -> new GuiSlider());
            int v = s.get.getAsInt();
            slider.draw(g, s.label, s.format.apply(v), v, s.min, s.max, s.x, s.y, s.w, s.h, mouseX, mouseY);
            return;
        }
        boolean hover = c.contains(mouseX, mouseY);
        if (c instanceof Chip ch) {
            boolean on = ch.active.getAsBoolean();
            float a = fade(c, 1, on);
            Draw.roundRect(g, c.x, c.y, c.w, c.h, 8, Draw.mix(Draw.mix(GuiStyle.Theme.CARD, GuiStyle.Theme.CARD_HOVER, fade(c, 0, hover)), GuiStyle.Theme.TOGGLE_ON, a));
            Draw.textCentered(g, c.label, c.x + c.w / 2.0F, c.y + (c.h - 8) / 2, Draw.mix(0xFFCCCCCC, GuiStyle.Theme.TEXT, a));
            return;
        }
        if (c instanceof SwatchCard sw) {
            Draw.roundRect(g, c.x, c.y, c.w, c.h, 8, Draw.mix(GuiStyle.Theme.CARD, GuiStyle.Theme.CARD_HOVER, fade(c, 0, hover)));
            int rgb = sw.color.getAsInt() & 0xFFFFFF;
            Draw.roundRect(g, c.x + 10, c.y + (c.h - 22) / 2.0F, 22, 22, 6, 0xFF000000 | rgb);
            Draw.text(g, Draw.ellipsize(c.label, c.w - 46), c.x + 40, c.y + c.h / 2.0F - 11, GuiStyle.Theme.TEXT);
            Draw.text(g, String.format("#%06X", rgb), c.x + 40, c.y + c.h / 2.0F + 2, GuiStyle.Theme.DESC);
            float sel = fade(c, 1, sw.selected.getAsBoolean());
            if (sel > 0.01F) {
                int ring = (Math.round(255 * sel) << 24) | (GuiStyle.Theme.TOGGLE_ON & 0xFFFFFF);
                Draw.roundRing(g, c.x, c.y, c.w, c.h, 8, 2, ring, ring);
            }
            return;
        }
        if (c instanceof CardSegment cs) {
            Draw.roundRect(g, c.x, c.y, c.w, c.h, 8, Draw.mix(GuiStyle.Theme.CARD, GuiStyle.Theme.CARD_HOVER, fade(c, 0, hover)));
            Draw.text(g, c.label, c.x + 14, c.y + 8, GuiStyle.Theme.TEXT);
            Draw.text(g, cs.desc, c.x + 14, c.y + 29, GuiStyle.Theme.DESC);
            int bx = cs.segX(), by = c.y + 12;
            Draw.roundRect(g, bx, by, 132, 28, 8, SEGMENT_BG);
            float p = cardAnim(cs.key, cs.isRight.getAsBoolean());
            Draw.roundRect(g, bx + 3 + Math.round(64.0F * p), by + 3, 62, 22, 7, GuiStyle.Theme.TOGGLE_ON);
            Draw.textCentered(g, cs.left, bx + 34, by + 10, Draw.mix(0xFFAAAAAA, 0xFFFFFFFF, 1.0F - p));
            Draw.textCentered(g, cs.right, bx + 98, by + 10, Draw.mix(0xFFAAAAAA, 0xFFFFFFFF, p));
            return;
        }
        if (c instanceof CardToggle ct) {
            Draw.roundRect(g, c.x, c.y, c.w, c.h, 8, Draw.mix(GuiStyle.Theme.CARD, GuiStyle.Theme.CARD_HOVER, fade(c, 0, hover)));
            int ty0 = c.h >= 52 ? 8 : 7;
            Draw.text(g, c.label, c.x + 14, c.y + ty0, GuiStyle.Theme.TEXT);
            Draw.text(g, ct.desc, c.x + 14, c.y + ty0 + 20 + (c.h >= 52 ? 1 : 0), GuiStyle.Theme.DESC);
            float p = cardAnim(ct.key, ct.get.getAsBoolean());
            int tx = c.x + c.w - 52, ty = c.y + (c.h - 20) / 2;
            Draw.roundRect(g, tx, ty, 38, 20, 10, Draw.mix(GuiStyle.Theme.TOGGLE_OFF, GuiStyle.Theme.TOGGLE_ON, p));
            Draw.roundRect(g, tx + 2 + Math.round(18 * p), ty + 2, 16, 16, 8, 0xFFFFFFFF);
            return;
        }
        if (c instanceof CardColor cc) {
            Draw.roundRect(g, c.x, c.y, c.w, c.h, 8, Draw.mix(GuiStyle.Theme.CARD, GuiStyle.Theme.CARD_HOVER, fade(c, 0, hover)));
            int rgb = cc.get.getAsInt() & 0xFFFFFF;
            int ty0 = c.h >= 52 ? 8 : 7;
            Draw.text(g, c.label, c.x + 14, c.y + ty0, GuiStyle.Theme.TEXT);
            Draw.text(g, String.format("#%06X", rgb), c.x + 14, c.y + ty0 + 20 + (c.h >= 52 ? 1 : 0), GuiStyle.Theme.DESC);
            int sy = c.y + (c.h - 32) / 2;
            Draw.roundRect(g, c.x + c.w - 62, sy, 42, 32, 8, 0x33FFFFFF);
            Draw.roundRect(g, c.x + c.w - 60, sy + 2, 38, 28, 7, 0xFF000000 | rgb);
            Draw.text(g, "\u25BE", c.x + c.w - 16, sy + 12, GuiStyle.Theme.DESC);
            return;
        }
        if (c instanceof TextRow tr) {
            drawTextRow(g, tr, hover, mouseX, mouseY);
            return;
        }
        card(g, c.x, c.y, c.w, CARD_H, Draw.mix(GuiStyle.Theme.CARD, GuiStyle.Theme.CARD_HOVER, fade(c, 0, hover)));
        Draw.text(g, c.label, c.x + 12, c.y + (CARD_H - 8) / 2, GuiStyle.Theme.TEXT);
        if (c instanceof Toggle tg) {
            toggles.draw(g, tg.key, c.x + c.w - ToggleRenderer.getWidth() - 10, c.y + (CARD_H - ToggleRenderer.getHeight()) / 2,
                    tg.get.getAsBoolean(), false, mouseX, mouseY);
        } else if (c instanceof ColorRow cr) {
            int box = CARD_H - 14, bx = c.x + c.w - box - 24, by = c.y + 7;
            card(g, bx - 2, by - 2, box + 4, box + 4, 0x33FFFFFF);
            card(g, bx, by, box, box, cr.get.getAsInt());
            Draw.text(g, "▾", bx + box + 8, by + 4, GuiStyle.Theme.DESC);
        } else if (c instanceof InlineSlider s) {
            int tx = s.trackX(), tw = s.trackW(), ty = c.y + CARD_H / 2 - 2;
            card(g, tx, ty, tw, 4, 0x44FFFFFF);
            int v = s.get.getAsInt();
            float t = Math.max(0, Math.min(1, (v - s.min) / (float) (s.max - s.min)));
            int filled = Math.round(tw * t);
            if (filled > 0) card(g, tx, ty, filled, 4, GuiStyle.Theme.TOGGLE_ON);
            card(g, tx + filled - 4, ty - 4, 8, 12, 0xFFFFFFFF);
            String text = s.format.apply(v);
            Draw.text(g, text, c.x + c.w - 12 - Draw.width(text), c.y + (CARD_H - 8) / 2, GuiStyle.Theme.DESC);
        } else if (c instanceof Mode m) {
            String v = m.get.get();
            int vw = Draw.width(v);
            int chipW = Math.max(70, vw + 34), chipX = c.x + c.w - chipW - 8, chipY = c.y + 7, chipH = CARD_H - 14;
            card(g, chipX, chipY, chipW, chipH, 0x22FFFFFF);
            int ty = c.y + (CARD_H - 8) / 2;
            Draw.text(g, "\u2039", chipX + 6, ty, GuiStyle.Theme.DESC);
            Draw.text(g, "\u203A", chipX + chipW - 10, ty, GuiStyle.Theme.DESC);
            Draw.text(g, v, chipX + (chipW - vw) / 2.0F, ty, GuiStyle.Theme.TEXT);
        }
    }

    private void drawTextRow(GuiGraphics g, TextRow c, boolean hover, int mouseX, int mouseY) {
        client.Nelian.mods.core.Setting.Text s = c.setting;
        card(g, c.x, c.y, c.w, c.h, Draw.mix(GuiStyle.Theme.CARD, GuiStyle.Theme.CARD_HOVER, fade(c, 0, hover)));
        Draw.text(g, c.label, c.x + 12, c.y + (CARD_H - 8) / 2, GuiStyle.Theme.TEXT);
        boolean active = editing == s;
        String text = active ? draft : s.get();
        String error = active ? s.error(draft.trim()) : null;
        int fx = c.fieldX(), fw = c.fieldW(), fy = c.y + 7, fh = 20;
        boolean fieldHover = mouseX >= fx && mouseX <= fx + fw && mouseY >= fy && mouseY <= fy + fh;
        if (active) card(g, fx - 1, fy - 1, fw + 2, fh + 2, error != null ? ERROR_COLOR : GuiStyle.Theme.TOGGLE_ON);
        card(g, fx, fy, fw, fh, active ? 0xFF1A1B21 : fieldHover ? 0x33FFFFFF : 0x22FFFFFF);
        // Show the end of the text when it is wider than the field.
        String shown = text;
        while (!shown.isEmpty() && Draw.width(shown) > fw - 14) shown = shown.substring(1);
        int tx = fx + 7, ty = fy + (fh - 8) / 2;
        Draw.text(g, shown, tx, ty, GuiStyle.Theme.TEXT);
        if (active && (System.currentTimeMillis() / 500) % 2 == 0) {
            int cx = tx + Draw.width(shown) + 1;
            g.fill(cx, ty - 1, cx + 1, ty + 9, GuiStyle.Theme.TEXT);
        }
        String hint = error != null ? error
                : active ? text.length() + "/" + s.maxLength + "  \u00B7  Enter to finish"
                : s.hint();
        Draw.text(g, hint, fx, fy + fh + 6, error != null ? ERROR_COLOR : GuiStyle.Theme.DESC);
    }

    /** Leaves the field; the last valid text was already stored while typing. */
    private void stopEditing() {
        if (editing == null) return;
        editing = null;
        draft = "";
        client.Nelian.mods.core.ModManager.save();
    }

    private void editDraft(String next) {
        if (next.length() > editing.maxLength) next = next.substring(0, editing.maxLength);
        draft = next;
        if (editing.error(draft.trim()) == null) editing.set(draft);
    }

    private final java.util.Map<Integer, client.Nelian.Render.animation.Animation> cardAnims = new java.util.HashMap<>();

    private float cardAnim(int key, boolean on) {
        client.Nelian.Render.animation.Animation a = cardAnims.computeIfAbsent(key, k -> {
            client.Nelian.Render.animation.Animation n = new client.Nelian.Render.animation.Animation(client.Nelian.Render.animation.Easing.EASE_OUT_CUBIC, 180L);
            n.setValue(on ? 1.0 : 0.0);
            return n;
        });
        a.animateTo(on ? 1.0 : 0.0);
        return (float) a.getValue();
    }

    protected static void card(GuiGraphics g, int x, int y, int w, int h, int color) {
        GuiStyle.rect(g, x, y, w, h, (float) Math.min(8.0, Math.min(w, h) / 2.0), color);
    }

    // ------------------------------------------------------------------ input

    @Override
    protected boolean mouseClickedFitted(MouseButtonEvent event, boolean doubleClick) {
        int mouseX = (int) event.x(), mouseY = (int) event.y();
        int button = event.button();
        if (colorPicker != null) {
            if (button == 0 && colorPicker.mouseClicked(mouseX, mouseY, 0)) {
                colorPicker = null;
                Nelianoptions.save();
            }
            return true;
        }
        stopEditing();
        int px = panelX(), py = panelY();
        int backSize = 35, backX = px + PANEL_W - backSize - 15, backY = py + 10;
        if (button == 0 && mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize) {
            onClose();
            return true;
        }
        if (mouseY < py + 55 || mouseY > py + PANEL_H - 10) return true;
        int adjY = mouseY + (int) scrollOffset;
        rebuild();
        for (Control c : controls) {
            if (c instanceof Slider s) {
                GuiSlider slider = sliders.computeIfAbsent(s.label, k -> new GuiSlider());
                float shown = slider.getRenderedValue(s.get.getAsInt());
                if (button == 0 && GuiSlider.hitTest(mouseX, adjY, s.x, s.y, s.w, s.h, shown, s.min, s.max)) {
                    dragging = s;
                    s.set.accept(GuiSlider.valueFromMouse(mouseX, s.x, s.w, s.min, s.max));
                    return true;
                }
                continue;
            }
            if (!c.contains(mouseX, adjY)) continue;
            if (c instanceof InlineSlider s && button == 0) {
                if (mouseX >= s.trackX() - 6 && mouseX <= s.trackX() + s.trackW() + 6) {
                    dragging = s;
                    s.set.accept(s.valueAt(mouseX));
                }
                return true;
            }
            if (c instanceof TextRow tr) {
                if (button == 0) {
                    editing = tr.setting;
                    draft = tr.setting.get();
                }
                return true;
            }
            if (c instanceof Chip ch && button == 0) {
                ch.click.run();
                Nelianoptions.save();
                return true;
            }
            if (c instanceof SwatchCard sw && button == 0) {
                sw.select.run();
                return true;
            }
            if (c instanceof CardSegment cs && button == 0) {
                if (mouseX >= cs.segX() && mouseX < cs.segX() + 66) cs.setLeft.run();
                else if (mouseX >= cs.segX() + 66 && mouseX < cs.segX() + 132) cs.setRight.run();
                else return true;
                Nelianoptions.save();
                return true;
            }
            if (c instanceof CardToggle ct && button == 0) {
                ct.flip.run();
                Nelianoptions.save();
                return true;
            }
            if (c instanceof CardColor cc && button == 0) {
                colorPicker = new ColorPicker(0, 0, 0xFF000000 | cc.get.getAsInt());
                colorPicker.setListener(cc.set::accept);
                return true;
            }
            if (c instanceof Toggle tg && button == 0) {
                tg.flip.run();
                Nelianoptions.save();
            } else if (c instanceof ColorRow cr && button == 0) {
                colorPicker = new ColorPicker(0, 0, cr.get.getAsInt());
                colorPicker.setListener(cr.set::accept);
            } else if (c instanceof Mode m) {
                if (button == 1) m.previous.run(); else m.next.run();
                Nelianoptions.save();
            }
            return true;
        }
        return true;
    }

    @Override
    protected boolean mouseDraggedFitted(MouseButtonEvent event, double dx, double dy) {
        if (colorPicker != null) {
            colorPicker.mouseDragged((int) event.x(), (int) event.y());
        } else if (dragging instanceof Slider s) {
            s.set.accept(GuiSlider.valueFromMouse((int) event.x(), s.x, s.w, s.min, s.max));
        } else if (dragging instanceof InlineSlider s) {
            s.set.accept(s.valueAt((int) event.x()));
        }
        return true;
    }

    @Override
    protected boolean mouseReleasedFitted(MouseButtonEvent event) {
        if (colorPicker != null) colorPicker.mouseReleased();
        if (dragging != null) {
            dragging = null;
            Nelianoptions.save();
        }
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
        if (editing != null) {
            int key = event.key();
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                stopEditing();
            } else if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!draft.isEmpty()) editDraft(event.hasControlDown() ? "" : draft.substring(0, draft.length() - 1));
            } else if (event.hasControlDown() && key == GLFW.GLFW_KEY_V) {
                String clip = this.minecraft.keyboardHandler.getClipboard();
                if (clip != null) editDraft(draft + clip.replaceAll("\\p{Cntrl}", " "));
            }
            return true;
        }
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
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (editing == null) return super.charTyped(event);
        int cp = event.codepoint();
        if (!Character.isISOControl(cp) && cp != '\u00A7') editDraft(draft + new String(Character.toChars(cp)));
        return true;
    }

    @Override
    public void onClose() {
        editing = null;
        Nelianoptions.save();
        client.Nelian.mods.core.ModManager.save();
        this.minecraft.setScreen(parent);
    }
}

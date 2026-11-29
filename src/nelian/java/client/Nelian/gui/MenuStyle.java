package client.Nelian.gui;

import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Shared look for every menu screen (vanilla and Nelian), same as the 1.8.9 {@code MenuStyle}: the
 * quiet translucent style of the main menu over the blurred panorama. Neutral buttons are a faint
 * white fill that brightens on hover; no borders, no shadows. Vanilla widgets call in here from
 * {@code AbstractButton.renderDefaultSprite}, {@code AbstractSliderButton.renderWidget} and
 * {@code EditBox.renderWidget} (one line each).
 */
public final class MenuStyle {
    private MenuStyle() { }

    public static final int ACCENT = 0x6F5FD0;
    public static final int DANGER = 0xFF5A6E;
    public static final int TEXT = 0xFFE8EAF0;
    public static final int TEXT_DIM = 0xFF9AA0AE;
    public static final int TEXT_OFF = 0xFF666C78;
    public static final int PANEL = 0xB80C0E13;
    public static final int FILL = 0x1AFFFFFF;
    public static final int FILL_HOVER = 0x2EFFFFFF;
    public static final int FILL_OFF = 0x0CFFFFFF;
    public static final int DIVIDER = 0x1AFFFFFF;
    public static final float RADIUS = 4.0F;
    /** Value part of "Label: Value" option buttons (1.8.9 settings screens). */
    public static final int VALUE = 0xFFB8B0F0;
    /**
     * Lists without vanilla's dark background and header/footer bands, with the soft selection and
     * thin scrollbar below (the 1.8.9 {@code GuiSlot} change).
     */
    public static final boolean FLAT_LISTS = true;

    public enum Kind { NEUTRAL, PRIMARY, DANGER }

    private static final java.util.Map<AbstractWidget, Kind> KINDS = new java.util.WeakHashMap<>();

    /** Marks a button primary (accent) or danger (red on hover), like the 1.8.9 {@code ButtonType}. */
    public static <T extends AbstractWidget> T kind(T widget, Kind kind) {
        KINDS.put(widget, kind);
        return widget;
    }

    public static int buttonFill(Kind kind, boolean enabled, float hover) {
        if (!enabled) return FILL_OFF;
        switch (kind) {
            case PRIMARY: return Draw.mix(0xB0000000 | ACCENT, 0xE0000000 | 0x7E6EDC, hover);
            case DANGER: return Draw.mix(FILL, 0x60000000 | DANGER, hover);
            default: return Draw.mix(FILL, FILL_HOVER, hover);
        }
    }

    public static int buttonText(boolean enabled, float hover) {
        return enabled ? Draw.mix(TEXT, 0xFFFFFFFF, hover) : TEXT_OFF;
    }

    /** Button face for any vanilla button. Returns true: the vanilla sprite is skipped. */
    public static boolean buttonFace(GuiGraphics g, AbstractWidget w, boolean hovered, float alpha) {
        int h = w.getHeight();
        // "Done" is the primary action of a settings screen, as in 1.8.9
        Kind kind = KINDS.getOrDefault(w, CommonComponents.GUI_DONE.equals(w.getMessage()) ? Kind.PRIMARY : Kind.NEUTRAL);
        Draw.roundRect(g, w.getX(), w.getY(), w.getWidth(), h, Math.min(RADIUS, h / 2.0F),
                Draw.alpha(buttonFill(kind, w.active, hovered ? 1.0F : 0.0F), alpha));
        return true;
    }

    /**
     * Option buttons and sliders ("FOV: 90", "Graphics: Fancy"): label on the left, value on the
     * right in the accent tint, like the 1.8.9 settings screens. Returns false to let vanilla draw
     * the text (other buttons, or when the two parts don't fit).
     */
    public static boolean splitLabel(ActiveTextCollector out, AbstractWidget w, Component message) {
        if (!(w instanceof CycleButton<?>) && !(w instanceof AbstractSliderButton)) return false;
        String s = message.getString();
        int sep = s.indexOf(": ");
        if (sep <= 0) return false;
        String label = s.substring(0, sep);
        String value = s.substring(sep + 2);
        int vw = Draw.width(value);
        int room = w.getWidth() - vw - 22;
        if (room < 24) return false;
        // like 1.8.9: the label gives way (trimmed), the value always shows in full
        label = Draw.ellipsize(label, room);
        int y = w.getY() + (w.getHeight() - 8) / 2;
        out.accept(TextAlignment.LEFT, w.getX() + 8, y, Component.literal(label));
        out.accept(TextAlignment.RIGHT, w.getX() + w.getWidth() - 8, y,
                Component.literal(value).withColor(w.active ? VALUE : TEXT_OFF));
        return true;
    }

    /** Full button with a label (Nelian screens). */
    public static void button(GuiGraphics g, int x, int y, int w, int h, String label, Kind kind, boolean enabled, float hover) {
        Draw.roundRect(g, x, y, w, h, Math.min(RADIUS, h / 2.0F), buttonFill(kind, enabled, hover));
        if (label == null || label.isEmpty()) return;
        String s = Draw.ellipsize(label, w - 8);
        Draw.text(g, s, x + (w - Draw.width(s)) / 2.0F, y + (h - 8) / 2.0F + 0.5F, buttonText(enabled, hover));
    }

    /** Slider: button face plus a thin track along the bottom, accent fill and a small knob. */
    public static void slider(GuiGraphics g, AbstractWidget w, double value, boolean hovered, float alpha) {
        buttonFace(g, w, hovered, alpha);
        float v = (float) Math.max(0.0, Math.min(1.0, value));
        float tx = w.getX() + 6.0F, tw = w.getWidth() - 12.0F, ty = w.getY() + w.getHeight() - 4.5F;
        Draw.roundRect(g, tx, ty, tw, 2.0F, 1.0F, Draw.alpha(0x2EFFFFFF, alpha));
        float fill = tw * v;
        if (fill > 0.5F) Draw.roundRect(g, tx, ty, fill, 2.0F, 1.0F, Draw.alpha(w.active ? 0xFF000000 | ACCENT : 0x40FFFFFF, alpha));
        Draw.roundRect(g, tx + fill - 2.0F, ty - 2.0F, 4.0F, 6.0F, 2.0F, Draw.alpha(w.active ? 0xFFFFFFFF : 0x80FFFFFF, alpha));
    }

    /** Text field background. */
    public static void field(GuiGraphics g, AbstractWidget w, boolean focused) {
        int x = w.getX(), y = w.getY(), wd = w.getWidth(), h = w.getHeight();
        if (focused) Draw.roundRect(g, x - 1, y - 1, wd + 2, h + 2, RADIUS + 1.0F, 0x80000000 | ACCENT);
        Draw.roundRect(g, x, y, wd, h, RADIUS, 0xC00A0B10);
    }

    /**
     * Translucent card behind each server and world row (1.8.9 Multiplayer / Select World). Headers
     * (LAN scanning, loading, "no worlds") get none.
     */
    public static void rowCard(GuiGraphics g, Object list, net.minecraft.client.gui.layouts.LayoutElement entry, boolean hovered) {
        if (!FLAT_LISTS || !isCardRow(entry)) return;
        Draw.roundRect(g, entry.getX(), entry.getY(), entry.getWidth(), cardHeight(entry), RADIUS, hovered ? 0x1CFFFFFF : 0x10FFFFFF);
    }

    /** Empty space under each server/world card, so the cards don't touch. */
    public static final int ROW_GAP = 4;

    /** Row height for the server and world lists: the vanilla height plus {@link #ROW_GAP}. */
    public static int cardRowHeight(int vanilla) {
        return FLAT_LISTS ? vanilla + ROW_GAP : vanilla;
    }

    private static boolean isCardRow(Object entry) {
        return entry instanceof net.minecraft.client.gui.screens.multiplayer.ServerSelectionList.OnlineServerEntry
                || entry instanceof net.minecraft.client.gui.screens.multiplayer.ServerSelectionList.NetworkServerEntry
                || entry instanceof net.minecraft.client.gui.screens.worldselection.WorldSelectionList.WorldListEntry;
    }

    /** Drawn height of a row's card and selection; the gap at the bottom stays empty. */
    public static int cardHeight(net.minecraft.client.gui.layouts.LayoutElement entry) {
        return FLAT_LISTS && isCardRow(entry) ? entry.getHeight() - ROW_GAP : entry.getHeight();
    }

    public static void selection(GuiGraphics g, int x, int y, int w, int h) {
        Draw.roundRect(g, x, y, w, h, RADIUS, 0x24FFFFFF);
    }

    public static void scrollbar(GuiGraphics g, int x, int top, int bottom, int thumbY, int thumbH) {
        Draw.roundRect(g, x, top, 3, bottom - top, 1.5F, 0x14FFFFFF);
        Draw.roundRect(g, x, thumbY, 3, thumbH, 1.5F, 0x66FFFFFF);
    }

    /** Screen title: plain white, slightly larger. */
    public static void title(GuiGraphics g, String text, float centerX, float y, float alpha) {
        if (alpha <= 0.02F) return;
        float scale = 1.25F;
        g.pose().pushMatrix();
        g.pose().translate(centerX - Draw.width(text) * scale / 2.0F, y);
        g.pose().scale(scale, scale);
        Draw.text(g, text, 0, 0, Draw.alpha(TEXT, alpha));
        g.pose().popMatrix();
    }

    public static void caption(GuiGraphics g, String text, float centerX, float y, float alpha) {
        if (alpha <= 0.02F) return;
        Draw.text(g, text, centerX - Draw.width(text) / 2.0F, y, Draw.alpha(TEXT_DIM, alpha));
    }
}

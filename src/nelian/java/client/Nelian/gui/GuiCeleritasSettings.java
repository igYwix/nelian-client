package client.Nelian.gui;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import org.embeddedt.embeddium.impl.Celeritas;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.embeddedt.embeddium.impl.gui.modern.SodiumGameOptionPages;
import org.embeddedt.embeddium.impl.gui.options.CommonOptionPages;
import org.taumc.celeritas.api.options.control.CyclingControl;
import org.taumc.celeritas.api.options.control.SliderControl;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionPage;
import org.taumc.celeritas.api.options.structure.OptionStorage;

/**
 * Settings of the Celeritas renderer (LGPL, separate jar) in Nelian's layout. 1.21.11 has no Celeritas
 * options screen, so this page lists the renderer's own options (Quality, Performance, Advanced; the vanilla
 * ones stay in Video Settings) with Nelian's controls. Opened from Video Settings.
 *
 * Toggles and modes apply at once; sliders apply when the page closes (or when another option changes),
 * so dragging does not reload the renderer on every step. Flags work as in Celeritas's own screen:
 * renderer reload / update, texture reload, and a "restart needed" note.
 */
public class GuiCeleritasSettings extends SettingsPage {
    private static final int CARD_W = 210, GAP = 15, LABEL_H = 16;

    private record Section(String label, List<Option<?>> options) { }

    private final List<Section> sections = new ArrayList<>();
    private final Set<Option<?>> pending = new LinkedHashSet<>();
    private boolean restartNeeded;
    private int contentBottom;

    public GuiCeleritasSettings(Screen parent) {
        super(parent, "Renderer");
        var own = Celeritas.options();
        List<OptionPage> pages = List.of(SodiumGameOptionPages.quality(), CommonOptionPages.performance(own), SodiumGameOptionPages.advanced());
        for (OptionPage page : pages) {
            List<Option<?>> options = new ArrayList<>();
            for (OptionGroup group : page.getGroups()) {
                for (Option<?> option : group.getOptions()) {
                    if (option.getStorage() == own && option.isAvailable()) {
                        options.add(option);
                    }
                }
            }
            if (!options.isEmpty()) {
                sections.add(new Section(text(page.getName()), options));
            }
        }
    }

    private int colW() {
        return (CARD_W * 3 + GAP * 2 - ROW_GAP) / 2;
    }

    @Override
    protected void build() {
        int startX = panelX() + 20;
        int y = panelY() + 55 + 5 - 10;
        for (Section s : sections) {
            addSection(s.label(), startX, y + 10);
            y += LABEL_H;
            for (int i = 0; i < s.options().size(); i++) {
                int col = i % 2;
                if (i > 0 && col == 0) y += CARD_H + ROW_GAP;
                addOption(s.options().get(i), startX + col * (colW() + ROW_GAP), y + 10, colW());
            }
            y += CARD_H + ROW_GAP + 8;
        }
        contentBottom = y + 10;
    }

    @Override
    protected float contentHeight() {
        build();
        return contentBottom - (panelY() + 55) + 40; // room for the notes under the list
    }

    @SuppressWarnings("unchecked")
    private void addOption(Option<?> option, int x, int y, int w) {
        String label = text(option.getName());
        if (option.getControl() instanceof TickBoxControl) {
            Option<Boolean> o = (Option<Boolean>) option;
            addToggle(label, x, y, w, o::getValue, () -> change(o, !o.getValue(), true));
        } else if (option.getControl() instanceof SliderControl slider) {
            Option<Integer> o = (Option<Integer>) option;
            int step = slider.getInterval();
            addSlider(label, x, y, w, o::getValue,
                    v -> change(o, slider.getMin() + Math.round((v - slider.getMin()) / (float) step) * step, false),
                    slider.getMin(), slider.getMax(), v -> text(slider.getFormatter().format(v)));
        } else if (option.getControl() instanceof CyclingControl<?> cycling) {
            addCycling((Option<Object>) option, (CyclingControl<Object>) cycling, label, x, y, w);
        }
    }

    private void addCycling(Option<Object> option, CyclingControl<Object> cycling, String label, int x, int y, int w) {
        Object[] values = cycling.getAllowedValues();
        TextComponent[] names = cycling.getNames();
        addMode(label, x, y, w,
                () -> text(names[indexOf(values, option.getValue())]),
                () -> change(option, values[(indexOf(values, option.getValue()) + 1) % values.length], true),
                () -> change(option, values[(indexOf(values, option.getValue()) + values.length - 1) % values.length], true));
    }

    private static int indexOf(Object[] values, Object value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) return i;
        }
        return 0;
    }

    // ------------------------------------------------------------------ applying

    private <T> void change(Option<T> option, T value, boolean now) {
        option.setValue(value);
        pending.add(option);
        if (now) flush();
    }

    private void flush() {
        if (pending.isEmpty()) return;
        Set<OptionFlag> flags = EnumSet.noneOf(OptionFlag.class);
        Set<OptionStorage<?>> storages = new LinkedHashSet<>();
        for (Option<?> option : pending) {
            if (!option.hasChanged()) continue;
            option.applyChanges();
            flags.addAll(option.getFlags());
            storages.add(option.getStorage());
        }
        pending.clear();
        for (OptionStorage<?> storage : storages) {
            storage.save(flags);
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            if (flags.contains(OptionFlag.REQUIRES_RENDERER_RELOAD)) {
                mc.levelRenderer.allChanged();
            } else if (flags.contains(OptionFlag.REQUIRES_RENDERER_UPDATE)) {
                mc.levelRenderer.needsUpdate();
            }
        }
        if (flags.contains(OptionFlag.REQUIRES_ASSET_RELOAD)) {
            mc.updateMaxMipLevel(mc.options.mipmapLevels().get());
            mc.delayTextureReload();
        }
        if (flags.contains(OptionFlag.REQUIRES_GAME_RESTART)) {
            restartNeeded = true;
        }
    }

    @Override
    public void removed() {
        flush();
        super.removed();
    }

    @Override
    protected void drawExtra(GuiGraphics g, int mouseX, int mouseY) {
        int y = contentBottom;
        if (restartNeeded) {
            Draw.text(g, "Some changes need a game restart.", panelX() + 20, y, 0xFFE0B040);
            y += 14;
        }
        // LGPL notice: the renderer is a separate library under its own licence
        Draw.text(g, "Renderer: Celeritas (Embeddium / Sodium 0.5 + Oculus), LGPL-3.0, shipped as celeritas.jar.", panelX() + 20, y, 0xFF8A91A2);
    }

    // ------------------------------------------------------------------ Celeritas text

    /** Celeritas's own text type to a plain string (translated with the game's language files). */
    static String text(TextComponent component) {
        if (component instanceof TextComponent.Literal literal) {
            return literal.text();
        } else if (component instanceof TextComponent.Translatable tr) {
            String key = tr.keys().get(tr.keys().size() - 1);
            for (String k : tr.keys()) {
                if (I18n.exists(k)) {
                    key = k;
                    break;
                }
            }
            Object[] args = tr.args().stream().map(a -> a instanceof TextComponent t ? text(t) : a).toArray();
            return I18n.get(key, args);
        } else if (component instanceof TextComponent.Styled styled) {
            return text(styled.inner());
        }
        return String.valueOf(component);
    }
}

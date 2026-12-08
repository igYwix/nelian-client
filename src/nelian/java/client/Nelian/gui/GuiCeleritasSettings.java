package client.Nelian.gui;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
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
 * Settings of the Celeritas renderer (LGPL, separate jar), in the same vanilla options layout as
 * Video Settings (title + search, two-column option list with section headers, Done). 1.21.11 has no
 * Celeritas options screen, so this lists the renderer's own options (Quality, Performance, Advanced;
 * the vanilla ones stay in Video Settings). Opened from Video Settings → Renderer.
 *
 * Toggles and modes apply at once; sliders apply when the screen closes (or when another option changes),
 * so dragging does not reload the renderer on every step. Flags work as in Celeritas's own screen:
 * renderer reload / update, texture reload, and a "restart needed" note.
 */
public class GuiCeleritasSettings extends OptionsSubScreen {
    private static final int NOTE_COLOR = 0x8A91A2;

    private record Section(String label, List<Option<?>> options) { }

    private final List<Section> sections = new ArrayList<>();
    private final Set<Option<?>> pending = new LinkedHashSet<>();
    private boolean restartNeeded;
    private StringWidget note;

    public GuiCeleritasSettings(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.literal("Celeritas"));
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

    @Override
    protected void addOptions() {
        for (Section s : sections) {
            this.list.addHeader(Component.literal(s.label()));
            List<AbstractWidget> widgets = new ArrayList<>();
            for (Option<?> option : s.options()) {
                AbstractWidget w = widget(option);
                if (w == null) continue;
                String tip = text(option.getTooltip());
                if (!tip.isBlank()) w.setTooltip(Tooltip.create(Component.literal(tip)));
                widgets.add(w);
            }
            this.list.addSmall(widgets);
        }
    }

    /** Done, with the licence line (or the restart note when needed) above it. */
    @Override
    protected void addFooter() {
        LinearLayout footer = this.layout.addToFooter(LinearLayout.vertical().spacing(6));
        footer.defaultCellSetting().alignHorizontallyCenter();
        note = footer.addChild(new StringWidget(noteText(), this.font));
        footer.addChild(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).width(200).build());
        this.layout.setFooterHeight(52);
    }

    private Component noteText() {
        if (restartNeeded) return Component.literal("Some changes need a game restart.").withColor(0xE0B040);
        // LGPL notice: the renderer is a separate library under its own licence
        return Component.literal("Renderer: Celeritas (Embeddium / Sodium 0.5 + Oculus), LGPL-3.0, shipped as celeritas.jar.").withColor(NOTE_COLOR);
    }

    @SuppressWarnings("unchecked")
    private AbstractWidget widget(Option<?> option) {
        Component label = Component.literal(text(option.getName()));
        if (option.getControl() instanceof TickBoxControl) {
            Option<Boolean> o = (Option<Boolean>) option;
            return CycleButton.onOffBuilder(o.getValue()).create(0, 0, 150, 20, label, (b, v) -> change(o, v, true));
        }
        if (option.getControl() instanceof SliderControl slider) {
            return new Slider((Option<Integer>) option, slider, label);
        }
        if (option.getControl() instanceof CyclingControl<?> cycling) {
            Option<Object> o = (Option<Object>) option;
            Object[] values = ((CyclingControl<Object>) cycling).getAllowedValues();
            TextComponent[] names = cycling.getNames();
            return CycleButton.<Object>builder(v -> Component.literal(text(names[indexOf(values, v)])), o.getValue())
                    .withValues(values)
                    .create(0, 0, 150, 20, label, (b, v) -> change(o, v, true));
        }
        return null;
    }

    /** Vanilla slider over a Celeritas integer option, snapped to its interval; applied on close. */
    private final class Slider extends AbstractSliderButton {
        private final Option<Integer> option;
        private final SliderControl control;
        private final Component label;

        Slider(Option<Integer> option, SliderControl control, Component label) {
            super(0, 0, 150, 20, Component.empty(), toSlider(control, option.getValue()));
            this.option = option;
            this.control = control;
            this.label = label;
            updateMessage();
        }

        private int current() {
            int min = control.getMin(), step = Math.max(1, control.getInterval());
            int v = min + (int) Math.round(this.value * (control.getMax() - min) / step) * step;
            return Math.max(min, Math.min(control.getMax(), v));
        }

        @Override
        protected void updateMessage() {
            if (control == null) return; // called from the super constructor, before the fields are set
            setMessage(CommonComponents.optionNameValue(label, Component.literal(text(control.getFormatter().format(current())))));
        }

        @Override
        protected void applyValue() {
            change(option, current(), false);
        }
    }

    private static double toSlider(SliderControl c, int v) {
        int range = c.getMax() - c.getMin();
        return range <= 0 ? 0.0 : (v - c.getMin()) / (double) range;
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
        if (flags.contains(OptionFlag.REQUIRES_GAME_RESTART) && !restartNeeded) {
            restartNeeded = true;
            if (note != null) {
                note.setMessage(noteText());
                this.repositionElements();
            }
        }
    }

    @Override
    public void removed() {
        flush();
        super.removed();
    }

    // ------------------------------------------------------------------ Celeritas text

    /** Celeritas's own text type to a plain string (translated with the game's language files). */
    static String text(TextComponent component) {
        if (component == null) return "";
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

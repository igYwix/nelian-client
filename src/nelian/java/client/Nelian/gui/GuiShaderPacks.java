package client.Nelian.gui;

import com.mojang.blaze3d.opengl.GlStateManager;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gui.option.IrisVideoSettings;
import net.irisshaders.iris.gui.screen.ShaderPackScreen;
import net.irisshaders.iris.pathways.scaling.RenderScale;
import net.irisshaders.iris.pathways.scaling.RenderScalePreset;
import net.irisshaders.iris.pathways.scaling.UpscaleMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.lwjgl.opengl.GL11;

/**
 * Shader packs (Iris, inside the LGPL celeritas.jar), laid out like the 1.8.9 client's Shaders screen
 * (OptiFine's): the packs in a list on the left ("OFF" first, clicking one loads it at once), the options
 * that apply to every pack in a column on the right, the OpenGL line and Shaders Folder | Done | Shader
 * Options... (Iris's own screen for the pack's options) below. Opened from Video Settings → Renderer.
 *
 * Options: left click = next value, right click = previous, Shift + click = default, as in 1.8.9. Those
 * the pack has to be compiled for apply when the screen closes, so clicking through them doesn't reload
 * the pack every time. Iris has no FXAA, so 1.8.9's Antialiasing is missing; Upscaling is Iris's own.
 */
public class GuiShaderPacks extends Screen {
    private static final int NOTE_COLOR = 0xFF808080;
    private static final int ERROR_COLOR = 0xFFFF6B6B;
    private static final int COLUMN_W = 120;
    private static final int TOP = 30;

    private static final List<Boolean> ON_OFF = List.of(true, false);
    private static final List<Float> QUALITY = List.of(0.5F, 0.6F, 0.6666667F, 0.75F, 0.8333333F, 0.9F, 1.0F, 1.1666666F, 1.3333334F, 1.5F, 1.6666666F, 1.8F, 2.0F);
    private static final List<Float> HAND_DEPTH = List.of(0.5F, 1.0F, 2.0F);
    /** Lowest first, like the other quality lists. */
    private static final List<RenderScalePreset> RENDER_SCALE = List.of(RenderScalePreset.PERFORMANCE, RenderScalePreset.BALANCED,
            RenderScalePreset.QUALITY, RenderScalePreset.ULTRA_QUALITY, RenderScalePreset.NATIVE);

    private final Screen parent;
    private List<String> packs;
    private String error;
    private PackList packList;
    private Button packOptions;
    private final List<OptionButton<?>> optionButtons = new ArrayList<>();
    private boolean reloadNeeded;
    private int ticks;

    public GuiShaderPacks(Screen parent) {
        super(Component.literal("Shaders"));
        this.parent = parent;
        packs = enumerate();
    }

    private List<String> enumerate() {
        try {
            return new ArrayList<>(Iris.getShaderpacksDirectoryManager().enumerate());
        } catch (IOException e) {
            error = "Could not read the shaderpacks folder: " + e.getMessage();
            return new ArrayList<>();
        }
    }

    @Override
    protected void init() {
        int listW = this.width - COLUMN_W - 20;
        double scroll = packList == null ? -1.0 : packList.scrollAmount();
        packList = this.addRenderableWidget(new PackList(this.minecraft, listW, this.height - 50 - TOP));
        if (scroll >= 0.0) packList.setScrollAmount(scroll);

        optionButtons.clear();
        option("Normal Map", ON_OFF, true, () -> IrisVideoSettings.normalMap, v -> IrisVideoSettings.normalMap = v, true,
                "Lets the pack use normal maps (3D detail on flat surfaces) from the resource pack.");
        option("Specular Map", ON_OFF, true, () -> IrisVideoSettings.specularMap, v -> IrisVideoSettings.specularMap = v, true,
                "Lets the pack use specular maps (shine and reflections) from the resource pack.");
        option("Render Quality", RENDER_SCALE, RenderScalePreset.NATIVE, () -> IrisVideoSettings.renderScale, v -> IrisVideoSettings.renderScale = v, false,
                "Resolution the world is drawn at. Lower is faster; the HUD and menus stay sharp.");
        option("Upscaling", List.of(UpscaleMode.values()), UpscaleMode.FSR, () -> IrisVideoSettings.upscaleMode, v -> {
            IrisVideoSettings.upscaleMode = v;
            RenderScale.onSettingsChanged();
        }, false, "How a Render Quality below 1x is scaled back up. FSR keeps edges sharp, Bilinear is softer.");
        option("Shadow Quality", QUALITY, 1.0F, () -> IrisVideoSettings.shadowQuality, v -> IrisVideoSettings.shadowQuality = v, true,
                "Size of the pack's shadow map. Lower is faster with coarser shadows, higher is slower and finer.");
        option("Hand Depth", HAND_DEPTH, 1.0F, () -> IrisVideoSettings.handDepth, v -> IrisVideoSettings.handDepth = v, true,
                "How far the held item is from the camera. Changes how packs with depth blur draw it.");
        option("Old Hand Light", TriState.ALL, TriState.DEFAULT, () -> TriState.of(IrisVideoSettings.oldHandLight), v -> IrisVideoSettings.oldHandLight = v.value, true,
                "Light from an off-hand item also counts for packs that only know the main hand. Default: the pack decides.");
        option("Old Lighting", TriState.ALL, TriState.DEFAULT, () -> TriState.of(IrisVideoSettings.oldLighting), v -> IrisVideoSettings.oldLighting = v.value, true,
                "Vanilla's fixed shading on block sides. Default: the pack decides.");

        int buttonW = Math.min(150, listW / 2 - 10);
        int y = this.height - 25;
        this.addRenderableWidget(Button.builder(Component.literal("Shaders Folder"), b -> Util.getPlatform().openPath(Iris.getShaderpacksDirectory()))
                .bounds(listW / 4 - buttonW / 2, y, buttonW, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
                .bounds(listW / 4 * 3 - buttonW / 2, y, buttonW, 20).build());
        packOptions = this.addRenderableWidget(Button.builder(Component.literal("Shader Options..."), b -> this.minecraft.setScreen(new ShaderPackScreen(this)))
                .bounds(this.width - COLUMN_W - 10, y, COLUMN_W, 20).build());
        updateButtons();
    }

    private <T> void option(String name, List<T> values, T byDefault, Supplier<T> get, Consumer<T> set, boolean reload, String tooltip) {
        OptionButton<T> b = new OptionButton<>(this.width - COLUMN_W - 10, TOP + optionButtons.size() * 20, name, values, byDefault, get, set, reload);
        b.setTooltip(Tooltip.create(Component.literal(tooltip)));
        optionButtons.add(this.addRenderableWidget(b));
    }

    private void updateButtons() {
        boolean on = enabled();
        packOptions.active = on;
        for (OptionButton<?> b : optionButtons) b.active = on && (!b.name.equals("Upscaling") || IrisVideoSettings.renderScale.isScaled());
    }

    /** Picks up packs added to or removed from the folder (every 2 s while open). */
    @Override
    public void tick() {
        super.tick();
        if (++ticks % 40 != 0) return;
        List<String> now = enumerate();
        if (!now.equals(packs)) {
            packs = now;
            packList.fill();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(this.font, this.title, this.width / 2, 15, 0xFFFFFFFF);
        String line;
        int color = NOTE_COLOR;
        if (error != null) {
            line = error;
            color = ERROR_COLOR;
        } else if (packs.isEmpty()) {
            line = "No shader packs yet. Put .zip packs into the shaders folder.";
        } else {
            line = "OpenGL: " + GlStateManager._getString(GL11.GL_VERSION) + ", " + GlStateManager._getString(GL11.GL_RENDERER) + "  |  Shaders: Iris (LGPL-3.0)";
        }
        g.drawCenteredString(this.font, Draw.ellipsize(line, this.width - 10), this.width / 2, this.height - 40, color);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }

    /** Also when Shader Options opens: it shows the pack as it is loaded. */
    @Override
    public void removed() {
        if (reloadNeeded && enabled()) reload();
        reloadNeeded = false;
    }

    private static boolean enabled() {
        return Iris.getIrisConfig().areShadersEnabled() && Iris.getIrisConfig().getShaderPackName().isPresent();
    }

    /** {@code null} = OFF. */
    private static boolean isActive(String pack) {
        return pack == null ? !enabled() : enabled() && pack.equals(Iris.getIrisConfig().getShaderPackName().orElse(null));
    }

    private void select(String pack) {
        if (isActive(pack)) return;
        if (pack != null) Iris.getIrisConfig().setShaderPackName(pack);
        Iris.getIrisConfig().setShadersEnabled(pack != null);
        save();
        reload();
        updateButtons();
    }

    private void save() {
        try {
            Iris.getIrisConfig().save();
        } catch (IOException e) {
            error = "Could not save the shader settings: " + e.getMessage();
        }
    }

    private void reload() {
        reloadNeeded = false;
        error = null;
        try {
            Iris.reload();
        } catch (Exception e) {
            error = "Could not load the pack: " + e.getMessage();
        }
        Iris.getStoredError().ifPresent(e -> error = "The pack failed to load (see the log): " + e.getMessage());
    }

    // ------------------------------------------------------------------ options

    /** ON, OFF, or the pack's own value. */
    private enum TriState {
        DEFAULT(null), ON(true), OFF(false);

        static final List<TriState> ALL = List.of(values());
        final Boolean value;

        TriState(Boolean value) {
            this.value = value;
        }

        static TriState of(Boolean value) {
            return value == null ? DEFAULT : value ? ON : OFF;
        }
    }

    private static String valueText(Object v) {
        if (v instanceof Boolean b) return b ? "ON" : "OFF";
        if (v instanceof Float f) return times(f);
        if (v instanceof RenderScalePreset p) return times(p.getScale());
        if (v instanceof UpscaleMode m) return m == UpscaleMode.FSR ? "FSR" : "Bilinear";
        return v == TriState.DEFAULT ? "Default" : v.toString();
    }

    /** 1x, 0.66x, 1.5x: cut to two decimals like 1.8.9's names. */
    private static String times(float v) {
        int hundredths = (int) (v * 100.0F + 0.01F);
        String s = hundredths / 100 + "." + hundredths / 10 % 10 + hundredths % 10;
        return s.replaceAll("\\.?0+$", "") + "x";
    }

    final class OptionButton<T> extends AbstractButton {
        final String name;
        private final List<T> values;
        private final T byDefault;
        private final Supplier<T> get;
        private final Consumer<T> set;
        private final boolean reload;

        OptionButton(int x, int y, String name, List<T> values, T byDefault, Supplier<T> get, Consumer<T> set, boolean reload) {
            super(x, y, COLUMN_W, 20, Component.empty());
            this.name = name;
            this.values = values;
            this.byDefault = byDefault;
            this.get = get;
            this.set = set;
            this.reload = reload;
            updateText();
        }

        private void updateText() {
            this.setMessage(Component.literal(name + ": " + valueText(get.get())));
        }

        @Override
        protected boolean isValidClickButton(MouseButtonInfo button) {
            return button.button() == 0 || button.button() == 1;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            T old = get.get();
            boolean back = input instanceof MouseButtonEvent e && e.button() == 1;
            int i = Math.max(0, values.indexOf(old));
            T next = input.hasShiftDown() ? byDefault : values.get(Math.floorMod(i + (back ? -1 : 1), values.size()));
            if (next.equals(old)) return;
            set.accept(next);
            reloadNeeded |= reload;
            save();
            updateText();
            updateButtons();
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            this.renderDefaultSprite(g);
            this.renderDefaultLabel(g.textRendererForWidget(this, GuiGraphics.HoveredTextEffects.NONE));
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            this.defaultButtonNarrationText(out);
        }
    }

    // ------------------------------------------------------------------ list

    private final class PackList extends ObjectSelectionList<PackList.Entry> {
        PackList(Minecraft mc, int width, int height) {
            super(mc, width, height, TOP, 16);
            fill();
            if (this.getSelected() != null) this.centerScrollOn(this.getSelected());
        }

        void fill() {
            List<Entry> entries = new ArrayList<>();
            entries.add(new Entry(null));
            for (String pack : packs) entries.add(new Entry(pack));
            this.replaceEntries(entries);
            for (Entry e : entries) {
                if (GuiShaderPacks.isActive(e.pack)) this.setSelected(e);
            }
            this.refreshScrollAmount();
        }

        @Override
        public int getRowWidth() {
            return this.width - 28;
        }

        final class Entry extends ObjectSelectionList.Entry<Entry> {
            final String pack;
            private final String label;

            Entry(String pack) {
                this.pack = pack;
                this.label = pack == null ? "OFF" : pack;
            }

            @Override
            public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float partialTick) {
                int color = PackList.this.getSelected() == this ? 0xFFFFFFFF : hovered ? 0xFFF0F0F0 : 0xFFE0E0E0;
                g.drawCenteredString(GuiShaderPacks.this.font, Draw.ellipsize(label, PackList.this.getRowWidth() - 8),
                        PackList.this.getRowLeft() + PackList.this.getRowWidth() / 2, this.getContentYMiddle() - 9 / 2, color);
            }

            @Override
            public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
                pick();
                return super.mouseClicked(event, doubleClick);
            }

            @Override
            public boolean keyPressed(KeyEvent event) {
                if (event.isSelection()) {
                    pick();
                    return true;
                }
                return super.keyPressed(event);
            }

            private void pick() {
                PackList.this.setSelected(this);
                select(pack);
            }

            @Override
            public Component getNarration() {
                return Component.translatable("narrator.select", label);
            }
        }
    }
}

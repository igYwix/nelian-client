package client.Nelian.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gui.screen.ShaderPackScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * Shader packs (Iris, inside the LGPL celeritas.jar), laid out like OptiFine's Shaders screen: the packs
 * one per row in a list ("OFF" first), the active one selected; clicking a row loads it at once.
 * Footer: Shaders Folder | Done | Shader Options... (Iris's own screen for the pack's options).
 * Opened from Video Settings → Renderer. The list follows the folder while the screen is open.
 */
public class GuiShaderPacks extends OptionsSubScreen {
    private static final int NOTE_COLOR = 0x8A91A2;

    private List<String> packs = new ArrayList<>();
    private String error;
    private PackList packList;
    private StringWidget note;
    private Button packOptions;
    private int ticks;

    public GuiShaderPacks(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.literal("Shaders"));
        packs = enumerate();
        this.layout.setFooterHeight(58);
    }

    private List<String> enumerate() {
        try {
            return new ArrayList<>(Iris.getShaderpacksDirectoryManager().enumerate());
        } catch (IOException e) {
            error = "Could not read the shaderpacks folder: " + e.getMessage();
            return new ArrayList<>();
        }
    }

    /** Just the title, as in OptiFine (no search field over a short list). */
    @Override
    protected void addTitle() {
        this.layout.addTitleHeader(this.title, this.font);
    }

    @Override
    protected void addContents() {
        packList = this.layout.addToContents(new PackList(this.minecraft));
    }

    @Override
    protected void addOptions() {
    }

    @Override
    protected void addFooter() {
        LinearLayout footer = this.layout.addToFooter(LinearLayout.vertical().spacing(8));
        footer.defaultCellSetting().alignHorizontallyCenter();
        note = footer.addChild(new StringWidget(noteText(), this.font));
        LinearLayout row = footer.addChild(LinearLayout.horizontal().spacing(8));
        row.addChild(Button.builder(Component.literal("Shaders Folder"), b -> Util.getPlatform().openPath(Iris.getShaderpacksDirectory())).width(150).build());
        row.addChild(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).width(150).build());
        packOptions = row.addChild(Button.builder(Component.literal("Shader Options..."), b -> this.minecraft.setScreen(new ShaderPackScreen(this))).width(150).build());
        packOptions.active = enabled();
    }

    @Override
    protected void repositionElements() {
        super.repositionElements();
        if (packList != null) packList.updateSize(this.width, this.layout);
    }

    /** Picks up packs added to or removed from the folder (every 2 s while open). */
    @Override
    public void tick() {
        super.tick();
        if (++ticks % 40 != 0 || packList == null) return;
        List<String> now = enumerate();
        if (!now.equals(packs)) {
            packs = now;
            packList.fill();
            updateNote();
        }
    }

    private Component noteText() {
        if (error != null) return Component.literal(error).withColor(0xFF6B6B);
        if (packs.isEmpty()) return Component.literal("No shader packs yet. Put .zip packs into the shaders folder.").withColor(NOTE_COLOR);
        return Component.literal("Shaders: Iris (in celeritas.jar), LGPL-3.0.").withColor(NOTE_COLOR);
    }

    private void updateNote() {
        if (note == null) return;
        note.setMessage(noteText());
        this.repositionElements();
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
        error = null;
        try {
            if (pack == null) {
                Iris.getIrisConfig().setShadersEnabled(false);
            } else {
                Iris.getIrisConfig().setShaderPackName(pack);
                Iris.getIrisConfig().setShadersEnabled(true);
            }
            Iris.getIrisConfig().save();
            Iris.reload();
        } catch (Exception e) {
            error = "Could not load the pack: " + e.getMessage();
        }
        Iris.getStoredError().ifPresent(e -> error = "The pack failed to load (see the log): " + e.getMessage());
        if (packOptions != null) packOptions.active = enabled();
        updateNote();
    }

    // ------------------------------------------------------------------ list

    private final class PackList extends ObjectSelectionList<PackList.Entry> {
        PackList(Minecraft mc) {
            super(mc, GuiShaderPacks.this.width, GuiShaderPacks.this.layout.getContentHeight(), GuiShaderPacks.this.layout.getHeaderHeight(), 20);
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
            return Math.min(GuiShaderPacks.this.width - 40, 560);
        }

        final class Entry extends ObjectSelectionList.Entry<Entry> {
            final String pack;
            private final Component label;

            Entry(String pack) {
                this.pack = pack;
                this.label = Component.literal(pack == null ? "OFF" : pack);
            }

            @Override
            public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float partialTick) {
                int color = PackList.this.getSelected() == this ? 0xFFFFFFFF : hovered ? 0xFFE0E0E0 : 0xFFB8B8C4;
                g.drawCenteredString(GuiShaderPacks.this.font, label, PackList.this.getRowLeft() + PackList.this.getRowWidth() / 2,
                        this.getContentYMiddle() - 9 / 2, color);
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

package client.Nelian.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Pause menu in the main menu's layout, port of the 1.8.9 {@code GuiIngameMenu}: blurred world,
 * a title and one centred column of slim buttons. Back to Game is the primary action,
 * Disconnect / Save and Quit sits apart at the bottom. Everything fades in together.
 * Replaces {@code PauseScreen(true)} in {@link NelianScreens#replace}; it stays a PauseScreen,
 * so the game pauses and the pause music toast work as in vanilla.
 */
public class NelianPauseScreen extends PauseScreen {
    private static final int BTN_W = 200, BTN_H = 20, GAP = 4;
    private long open;

    public NelianPauseScreen() {
        super(true);
    }

    @Override
    protected void init() {
        this.open = System.currentTimeMillis();
        boolean lan = this.minecraft.hasSingleplayerServer() && !this.minecraft.getSingleplayerServer().isPublished();
        int half = (BTN_W - GAP) / 2;
        int rows = 5;
        int columnH = rows * BTN_H + (rows - 1) * GAP + 10;
        int x = (this.width - BTN_W) / 2;
        int y = Math.max(40, (this.height - columnH) / 2 + 8);

        add(MenuStyle.kind(Button.builder(Component.translatable("menu.returnToGame"), b -> {
            this.minecraft.setScreen(null);
            this.minecraft.mouseHandler.grabMouse();
        }).bounds(x, y, BTN_W, BTN_H).build(), MenuStyle.Kind.PRIMARY));
        y += BTN_H + GAP;

        add(Button.builder(Component.translatable("gui.advancements"),
                b -> this.minecraft.setScreen(new AdvancementsScreen(this.minecraft.player.connection.getAdvancements(), this)))
                .bounds(x, y, half, BTN_H).build());
        add(Button.builder(Component.translatable("gui.stats"),
                b -> this.minecraft.setScreen(new StatsScreen(this, this.minecraft.player.getStats())))
                .bounds(x + half + GAP, y, BTN_W - half - GAP, BTN_H).build());
        y += BTN_H + GAP;

        Component options = Component.literal(Component.translatable("menu.options").getString().replaceAll("\\.+$", ""));
        Button.OnPress openOptions = b -> this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options));
        if (lan) {
            add(Button.builder(options, openOptions).bounds(x, y, half, BTN_H).build());
            add(Button.builder(Component.translatable("menu.shareToLan"), b -> this.minecraft.setScreen(new ShareToLanScreen(this)))
                    .bounds(x + half + GAP, y, BTN_W - half - GAP, BTN_H).build());
        } else {
            add(Button.builder(options, openOptions).bounds(x, y, BTN_W, BTN_H).build());
        }
        y += BTN_H + GAP;

        add(Button.builder(Component.literal("Cosmetics"), b -> this.minecraft.setScreen(new GuiCosmeticsSettings(this)))
                .bounds(x, y, BTN_W, BTN_H).build());
        y += BTN_H + GAP + 10;

        add(MenuStyle.kind(Button.builder(CommonComponents.disconnectButtonLabel(this.minecraft.isLocalServer()), b -> {
            b.active = false;
            this.minecraft.getReportingContext().draftReportHandled(this.minecraft, this,
                    () -> this.minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
        }).bounds(x, y, BTN_W, BTN_H).build(), MenuStyle.Kind.DANGER));
    }

    private void add(Button button) {
        this.addRenderableWidget(button);
    }

    private float fade() {
        float f = Math.min(1.0F, (System.currentTimeMillis() - this.open) / 220.0F);
        return 1.0F - (1.0F - f) * (1.0F - f) * (1.0F - f);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        float a = fade();
        this.renderBlurredBackground(g);
        g.fillGradient(0, 0, this.width, this.height, Draw.alpha(0x700A0C11, a), Draw.alpha(0xA00A0C11, a));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        float a = fade();
        for (GuiEventListener child : this.children()) {
            if (child instanceof AbstractWidget w) w.setAlpha(a);
        }
        int top = this.children().isEmpty() ? 40 : ((AbstractWidget) this.children().get(0)).getY();
        super.render(g, mouseX, mouseY, partial);
        MenuStyle.title(g, Component.translatable("menu.game").getString(), this.width / 2.0F, top - 26, a);
    }
}

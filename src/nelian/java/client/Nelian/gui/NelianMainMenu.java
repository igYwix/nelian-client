package client.Nelian.gui;

import client.Nelian.Nelianinfo;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Render.animation.Spring;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Nelian main menu, the 1.8.9 layout: logo and title, then one centred column of flat, borderless
 * buttons (Singleplayer, Multiplayer, Mods, then Accounts | Settings), a small quit button top
 * right, the account panel top left and one line of build info at the bottom. Everything fades in
 * once, together. Replaces vanilla's TitleScreen (see {@link NelianScreens}).
 */
public class NelianMainMenu extends Screen {
    private static final Identifier LOGO_NORMAL = Identifier.fromNamespaceAndPath("minecraft", "textures/nelian/logo.png");
    private static Identifier logo;

    /** The normal logo, or in December Cheren in a santa hat when the jar has it. */
    private static Identifier logo() {
        if (logo == null) logo = client.Nelian.Seasonal.pick(LOGO_NORMAL, NelianSplash.LOGO_XMAS);
        return logo;
    }
    private static final int LOGO_SIZE = 500;

    public static final int MENU_LOGO_H = 48;
    /** The startup splash is moving its logo into the logo slot: skip drawing ours (1.8.9 {@code splashOwnsLogo}). */
    public static boolean splashOwnsLogo;
    private static final int BTN_W = 200;
    private static final int BTN_H = 20;
    private static final float BTN_RADIUS = 6.0F;
    private static final int GAP = 4;
    private static final int FOOTER_H = 20;
    private static final int TITLE_BLOCK = 20;
    private static final int CARD_GAP = 14;
    private static final int CARD_H = BTN_H * 4 + GAP * 3;
    private static final String TITLE = "Nelian Client";

    private static final int TEXT = 0xFFE8EAF0;
    private static final int TEXT_DIM = 0xFF8A91A2;
    private static final int DANGER = 0xFF5A6E;

    private static final int ID_SINGLE = 1, ID_MULTI = 2, ID_ACCOUNTS = 3, ID_MODS = 4, ID_OPTIONS = 6, ID_QUIT = 7;

    private final List<Tile> tiles = new ArrayList<>();
    private Tile quit;
    private Tile pressed;
    private AccountPanel accountPanel;
    private long openedAt = -1L;
    private long lastFrame;
    private int cardX, cardY, cardW;

    private static final class Tile {
        final int id;
        final String label;
        int x, y, w, h;
        final Spring hover = Spring.smooth(0.0F);
        final Spring press = Spring.smooth(0.0F);

        Tile(int id, String label) {
            this.id = id;
            this.label = label;
        }

        boolean contains(double mx, double my) {
            return mx >= x && my >= y && mx < x + w && my < y + h;
        }
    }

    public NelianMainMenu() {
        super(Component.translatable("narrator.screen.title"));
    }

    public static int menuLogoY(int screenHeight) {
        int group = MENU_LOGO_H + TITLE_BLOCK + CARD_GAP + CARD_H;
        return Math.max(24, (screenHeight - FOOTER_H - group) / 2);
    }

    private int logoY() {
        return menuLogoY(this.height);
    }

    private int titleBottom() {
        return logoY() + MENU_LOGO_H + TITLE_BLOCK;
    }

    @Override
    protected void init() {
        net.irisshaders.iris.nelian.IrisHooks.titleScreenInit(); // Iris
        if (accountPanel == null) accountPanel = new AccountPanel(8, 8);
        if (tiles.isEmpty()) {
            tiles.add(new Tile(ID_SINGLE, I18n.get("menu.singleplayer")));
            tiles.add(new Tile(ID_MULTI, I18n.get("menu.multiplayer")));
            tiles.add(new Tile(ID_MODS, "Mods"));
            tiles.add(new Tile(ID_ACCOUNTS, "Accounts"));
            tiles.add(new Tile(ID_OPTIONS, I18n.get("menu.options").replace("...", "")));
            quit = new Tile(ID_QUIT, I18n.get("menu.quit"));
        }
        cardW = Math.min(BTN_W, this.width - 24);
        cardY = titleBottom() + CARD_GAP;
        cardX = (this.width - cardW) / 2;
        int y = cardY;
        for (int k = 0; k < 3; k++) {
            place(tiles.get(k), cardX, y, cardW, BTN_H);
            y += BTN_H + GAP;
        }
        if (showAccountPanel()) {
            // accounts are switched from the panel's drop-down, so Settings takes the whole row
            place(tiles.get(3), cardX, y, 0, 0);
            place(tiles.get(4), cardX, y, cardW, BTN_H);
        } else {
            int half = (cardW - GAP) / 2;
            place(tiles.get(3), cardX, y, half, BTN_H);
            place(tiles.get(4), cardX + half + GAP, y, cardW - half - GAP, BTN_H);
        }
        place(quit, this.width - 8 - 20, 8, 20, 20);
    }

    private static void place(Tile t, int x, int y, int w, int h) {
        t.x = x; t.y = y; t.w = w; t.h = h;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void removed() {
        pressed = null;
        if (accountPanel != null) accountPanel.onClosed();
    }

    // ------------------------------------------------------------------ actions

    private void perform(int id) {
        switch (id) {
            case ID_SINGLE -> this.minecraft.setScreen(new SelectWorldScreen(this));
            case ID_MULTI -> this.minecraft.setScreen(new JoinMultiplayerScreen(this));
            case ID_ACCOUNTS -> this.minecraft.setScreen(new GuiAccounts(this));
            case ID_MODS -> this.minecraft.setScreen(new NelianModMenu(this));
            case ID_OPTIONS -> this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options));
            case ID_QUIT -> this.minecraft.stop();
            default -> { }
        }
    }

    private boolean interactive() {
        return openedAt >= 0L && System.currentTimeMillis() - openedAt > 250L;
    }

    private Tile tileAt(double mx, double my) {
        if (quit != null && quit.contains(mx, my)) return quit;
        for (Tile t : tiles) if (t.contains(mx, my)) return t;
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (accountPanel != null && showAccountPanel() && accountPanel.mouseClicked(event.x(), event.y(), event.button())) {
            return true;
        }
        if (!interactive() || event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        Tile t = tileAt(event.x(), event.y());
        if (t != null) {
            pressed = t;
            t.press.target(1.0F);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (pressed == null) return false;
        Tile t = pressed;
        pressed = null;
        t.press.target(0.0F);
        if (t.contains(event.x(), event.y())) {
            AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
            perform(t.id);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (accountPanel != null && showAccountPanel() && accountPanel.keyPressed(event)) return true;
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (accountPanel != null && showAccountPanel() && accountPanel.charTyped(event)) return true;
        return super.charTyped(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (accountPanel != null && showAccountPanel() && accountPanel.mouseScrolled(mx, my, v)) return true;
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public void tick() {
        if (accountPanel != null) accountPanel.tick();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (this.minecraft.level == null) {
            this.renderPanorama(g, partial);
            this.renderBlurredBackground(g);
        } else {
            this.renderTransparentBackground(g);
        }
    }

    private float frameDelta() {
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 1.0F / 60.0F : (now - lastFrame) / 1.0E9F;
        lastFrame = now;
        return Math.max(0.0F, Math.min(dt, 0.05F));
    }

    private static float clamp01(float v) {
        return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
    }

    private boolean showAccountPanel() {
        if (accountPanel == null) return false;
        int apW = accountPanel.getWidth(), apH = accountPanel.getHeight();
        boolean fits = 8 + apW + 4 <= this.width - 40 && 8 + apH + 4 <= this.height;
        boolean overlapsCard = 8 < cardX + cardW && 8 + apW > cardX && 8 < cardY + CARD_H && 8 + apH > cardY;
        return fits && !overlapsCard;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        float dt = frameDelta();
        long now = System.currentTimeMillis();
        if (openedAt < 0L) openedAt = now;
        if (this.minecraft.getOverlay() == null) {
            Screen dev = NelianScreens.devScreen(this);
            if (dev != null) {
                this.minecraft.setScreen(dev);
                return;
            }
        }
        float a = (float) Easing.EASE_OUT_CUBIC.apply(clamp01((now - openedAt) / 300.0F));

        if (this.minecraft.level == null) MenuBackground.draw(g, this.width, this.height, 1.0F);

        boolean live = interactive();
        int mx = live ? mouseX : -10000;
        int my = live ? mouseY : -10000;

        if (titleBottom() <= cardY && MENU_LOGO_H + 8 <= this.width) drawHeader(g, a);

        g.pose().pushMatrix();
        g.pose().translate(0.0F, (1.0F - a) * 4.0F);
        for (Tile t : tiles) if (t.w > 0) drawTile(g, t, a, mx, my, dt);
        g.pose().popMatrix();
        drawQuit(g, a, mx, my, dt);

        if (showAccountPanel() && a > 0.01F) accountPanel.draw(g, mx, my, a, this.height);

        String channel = Nelianinfo.isPre ? "Pre-release " : (Nelianinfo.isBeta ? "Beta " : "");
        String left = "Nelian " + channel + Nelianinfo.VERSION_NUMBER;
        String right = "Minecraft 1.21.11  /  Not affiliated with Mojang";
        int y = this.height - 14;
        Draw.text(g, left, 10, y, Draw.alpha(TEXT_DIM, a));
        Draw.text(g, right, this.width - 10 - Draw.width(right), y, Draw.alpha(TEXT_DIM, a * 0.8F));
    }

    private void drawHeader(GuiGraphics g, float a) {
        int size = MENU_LOGO_H;
        int lx = (this.width - size) / 2;
        if (!splashOwnsLogo) {
            g.blit(RenderPipelines.GUI_TEXTURED, logo(), lx, logoY(), 0.0F, 0.0F, size, size, LOGO_SIZE, LOGO_SIZE, LOGO_SIZE, LOGO_SIZE,
                    Draw.alpha(0xFFFFFFFF, a));
        }
        float scale = 1.25F;
        float textW = Draw.width(TITLE) * scale;
        g.pose().pushMatrix();
        g.pose().translate((this.width - textW) / 2.0F, logoY() + MENU_LOGO_H + 6.0F);
        g.pose().scale(scale, scale);
        Draw.text(g, TITLE, 0, 0, Draw.alpha(TEXT, a));
        g.pose().popMatrix();
    }

    /**
     * Flat, borderless button: a faint rounded fill that brightens on hover and dims while pressed.
     * No glass rim or shadow.
     */
    private void drawTile(GuiGraphics g, Tile t, float a, int mx, int my, float dt) {
        float hv = clamp01(t.hover.target(t.contains(mx, my) ? 1.0F : 0.0F).update(dt));
        float pr = clamp01(t.press.update(dt));
        int fill = Draw.mix(Draw.mix(0x14FFFFFF, 0x26FFFFFF, hv), 0x0CFFFFFF, pr);
        Draw.roundRect(g, t.x, t.y, t.w, t.h, BTN_RADIUS, Draw.alpha(fill, a));
        int col = Draw.mix(0xFFC4C8D2, 0xFFFFFFFF, hv);
        String label = Draw.ellipsize(t.label, t.w - 10);
        Draw.text(g, label, t.x + (t.w - Draw.width(label)) / 2.0F, t.y + (t.h - 8) / 2.0F + 0.5F, Draw.alpha(col, a));
    }

    private void drawQuit(GuiGraphics g, float a, int mx, int my, float dt) {
        float hv = clamp01(quit.hover.target(quit.contains(mx, my) ? 1.0F : 0.0F).update(dt));
        quit.press.update(dt);
        // icon only at rest; a soft red fill appears on hover
        if (hv > 0.01F) Draw.roundRect(g, quit.x, quit.y, quit.w, quit.h, BTN_RADIUS, Draw.alpha(0x40000000 | (DANGER & 0xFFFFFF), a * hv));
        int col = Draw.mix(0xFF9AA0AE, 0xFFFFFFFF, hv);
        Draw.power(g, quit.x + quit.w / 2.0F, quit.y + quit.h / 2.0F, 9.0F, Draw.alpha(col, a));
    }
}

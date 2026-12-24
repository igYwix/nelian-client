package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.hud.NelianHudEditor;
import client.Nelian.mods.core.ModCategory;
import client.Nelian.mods.core.ModManager;
import client.Nelian.mods.core.NelianMod;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/**
 * Mod menu (Right Shift in game, "Mods" on the main menu), the same design as the 1.8.9 {@code GuiNelianOverlay}:
 * flat window, a plain navigation column on the left, filters and search on top, and a grid of cards with the
 * mod's state written on a bar at the bottom.
 *
 * <p>Nothing moves on hover and nothing slides: hover only brightens a colour, tabs and filters switch at
 * once. The only motion left is the short fade of the whole window and the list's scrolling.</p>
 */
public final class NelianModMenu extends Screen {
    private static final int MAX_W = 720, MAX_H = 420;
    private static final int SIDEBAR_W = 116;
    private static final int PAD = 14;
    private static final int GRID_GAP = 6;
    private static final int MIN_CARD_W = 120;
    private static final int CARD_H = 74;
    /** State bar and settings button at the bottom of a card. */
    private static final int BAR_H = 16, BAR_INSET = 4;
    private static final int ROW_H = 20;
    private static final int SEARCH_W = 130;
    private static final int HEADER_H = 44;
    private static final float RADIUS = GuiStyle.RADIUS, SMALL_RADIUS = 3.0F;
    private static final float HEADING_SCALE = 1.25F;
    private static final String[] FILTERS = {"All", "HUD", "Visuals", "World", "Misc"};
    private static final int ACCENT = 0x6F5FD0;
    private static final int DANGER = 0xE0707E;
    private static final int TEXT = 0xE8EAF0, TEXT_DIM = 0x9AA0AE, TEXT_FAINT = 0x6C7280;
    private static final int FILL = 0x0DFFFFFF, FILL_HOVER = 0x17FFFFFF, FILL_STRONG = 0x24FFFFFF;
    private static final long TOOLTIP_DELAY = 450L;
    private static final int TAB_MODS = 0, TAB_OPTIMIZATIONS = 1, TAB_CAMERA = 2, TAB_NETWORK = 3, TAB_KEYS = 4, TAB_INTERFACE = 5;
    private static final int NAV_HUD = -2, NAV_CLOSE = -3;
    /** Sidebar from top to bottom, as in 1.8.9; the last {@link #NAV_BOTTOM} entries sit at the bottom edge. */
    private static final int[] NAV = {TAB_MODS, TAB_OPTIMIZATIONS, TAB_CAMERA, TAB_NETWORK, TAB_KEYS, TAB_INTERFACE, NAV_HUD, NAV_CLOSE};
    private static final String[] NAV_LABELS = {"Mods", "Optimizations", "Camera", "Network", "Key Shortcuts", "Interface", "Edit HUD", "Close"};
    private static final int[] NAV_ICONS = {NavShapes.MODS, NavShapes.OPTIMIZATIONS, NavShapes.CAMERA, NavShapes.NETWORK, NavShapes.KEYS, NavShapes.INTERFACE, NavShapes.HUD, NavShapes.CLOSE};
    private static final int NAV_BOTTOM = 2;
    private static final int KEY_ROW_H = 38;

    /** Mods switched off by the game state (server rules, shaders ...): id -> reason. */
    private static final Map<Integer, String> FORCED_OFF = new HashMap<>();
    /** Kept across reopenings, like 1.8.9. */
    private static int tab = TAB_MODS;
    private static int selectedFilter;

    private final @Nullable Screen parent;
    private final boolean inGame;
    /** Fade of the whole window, the only open/close animation. */
    private final Animation fade = new Animation(Easing.EASE_OUT_CUBIC, 120L);
    private boolean closing;
    private boolean searchFocused;
    private String searchQuery = "";
    private long lastFrameNanos;
    private float scrollY, targetScrollY, maxScroll;
    private NelianMod hoveredMod;
    private boolean hoveredSettings;
    /** Mod under the mouse and since when: the description only shows after resting on a card. */
    private NelianMod tooltipMod;
    private long tooltipSince;

    private int panelX, panelY, panelW, panelH;
    private int contentX, contentW, listY, listH, columns, cardW;

    private final ToggleRenderer switches = new ToggleRenderer();

    public NelianModMenu(@Nullable Screen parent) {
        super(Component.literal("Nelian"));
        this.parent = parent;
        this.inGame = parent == null;
        LegacyMods.ensureRegistered();
    }

    public static void disableModCard(int id, String reason) { FORCED_OFF.put(id, reason); }
    public static void enableModCard(int id) { FORCED_OFF.remove(id); }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        layout();
        calculateMaxScroll();
    }

    // ------------------------------------------------------------------ state

    private boolean isDisabled(NelianMod mod) {
        return FORCED_OFF.containsKey(mod.getId()) || mod.getDisabledReason() != null;
    }

    private String disabledReasonOf(NelianMod mod) {
        String reason = FORCED_OFF.get(mod.getId());
        return reason != null ? reason : mod.getDisabledReason();
    }

    private float frameDelta() {
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 1.0F / 60.0F : (now - lastFrameNanos) / 1.0E9F;
        lastFrameNanos = now;
        return Math.max(0.0F, Math.min(dt, 0.05F));
    }

    private static float smooth(float speed, float dt) {
        return 1.0F - (float) Math.exp(-speed * dt);
    }

    private static float clamp01(float v) {
        return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
    }

    private static int argb(int rgb, float a) {
        return (Math.round(clamp01(a) * 255.0F) << 24) | (rgb & 0xFFFFFF);
    }

    private static boolean inBox(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static void text(GuiGraphics g, String s, float x, float y, int rgb, float a) {
        if (a > 0.02F) Draw.text(g, s, x, y, argb(rgb, a));
    }

    private static void centered(GuiGraphics g, String s, float cx, float y, int rgb, float a) {
        text(g, s, cx - Draw.width(s) / 2.0F, y, rgb, a);
    }

    /** Flat rounded rectangle; {@code a} multiplies the colour's own alpha. */
    private static void fill(GuiGraphics g, float x, float y, float w, float h, float r, int argb, float a) {
        Draw.roundRect(g, x, y, w, h, r, Draw.alpha(argb, a));
    }

    // ------------------------------------------------------------------ layout

    private void layout() {
        panelW = Math.min(MAX_W, this.width - 20);
        panelH = Math.min(MAX_H, this.height - 20);
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;
        contentX = panelX + SIDEBAR_W + PAD;
        contentW = panelX + panelW - PAD - contentX;
        listY = panelY + HEADER_H;
        listH = panelY + panelH - PAD - listY;
        columns = Math.max(1, (contentW + GRID_GAP) / (MIN_CARD_W + GRID_GAP));
        cardW = (contentW - (columns - 1) * GRID_GAP) / columns;
    }

    private void calculateMaxScroll() {
        if (!isSearching() && (tab == TAB_KEYS || tab == TAB_INTERFACE)) {
            int rows = tab == TAB_KEYS ? shortcuts().size() : IF_ROWS;
            maxScroll = Math.max(0, rows * (KEY_ROW_H + GRID_GAP) - GRID_GAP - listH);
            targetScrollY = Math.min(targetScrollY, maxScroll);
            scrollY = Math.min(scrollY, maxScroll);
            return;
        }
        int totalRows = (int) Math.ceil(getFilteredMods().size() / (double) columns);
        int total = totalRows * (CARD_H + GRID_GAP) - GRID_GAP;
        maxScroll = Math.max(0, total - listH);
        targetScrollY = Math.min(targetScrollY, maxScroll);
        scrollY = Math.min(scrollY, maxScroll);
    }

    // Asked several times per frame (layout, scroll, header, clicks); only the tab, filter, search
    // text or the mod list change the result.
    private List<NelianMod> filteredCache;
    private int filteredTab = -1, filteredFilter = -1, filteredCount = -1;
    private String filteredQuery;

    private List<NelianMod> getFilteredMods() {
        int count = ModManager.all().size();
        if (filteredCache != null && filteredTab == tab && filteredFilter == selectedFilter
                && filteredCount == count && searchQuery.equals(filteredQuery)) {
            return filteredCache;
        }
        filteredTab = tab;
        filteredFilter = selectedFilter;
        filteredCount = count;
        filteredQuery = searchQuery;
        return filteredCache = java.util.Collections.unmodifiableList(computeFilteredMods());
    }

    private List<NelianMod> computeFilteredMods() {
        List<NelianMod> out = new ArrayList<>();
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        // a search looks through every tab; the tab and the segmented filter apply only without one
        boolean searching = !q.isEmpty();
        for (NelianMod mod : ModManager.all()) {
            if (!searching && tabOf(mod) != tab) continue;
            if (!searching && tab == TAB_MODS) {
                boolean hud = mod.category == ModCategory.HUD;
                boolean visual = mod.category == ModCategory.VISUALS;
                boolean world = mod.category == ModCategory.WORLD;
                if (selectedFilter == 1 && !hud) continue;
                if (selectedFilter == 2 && !visual) continue;
                if (selectedFilter == 3 && !world) continue;
                if (selectedFilter == 4 && (hud || visual || world)) continue;
            }
            if (!q.isEmpty() && !mod.name.toLowerCase(Locale.ROOT).contains(q)
                    && !mod.description.toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(mod);
        }
        return out;
    }

    private static int tabOf(NelianMod mod) {
        if (mod.category == ModCategory.OPTIMIZATION) return TAB_OPTIMIZATIONS;
        if (mod.category == ModCategory.CAMERA) return TAB_CAMERA;
        if (mod.category == ModCategory.NETWORK) return TAB_NETWORK;
        return TAB_MODS;
    }

    private int headerY() { return panelY + 12; }

    private int segmentTotalW() {
        int w = 0;
        for (int i = 0; i < FILTERS.length; i++) w += segW(i);
        return w;
    }

    private int segW(int i) { return Draw.width(FILTERS[i]) + 14; }

    private int segItemX(int i) {
        int x = contentX;
        for (int k = 0; k < i; k++) x += segW(k);
        return x;
    }

    private int searchW() { return Math.max(70, Math.min(SEARCH_W, contentW - segmentTotalW() - 8)); }
    private int searchX() { return contentX + contentW - searchW(); }
    private boolean isMouseInsideSearch(double mx, double my) { return inBox(mx, my, searchX(), headerY(), searchW(), ROW_H); }

    private int getChipAt(double mx, double my) {
        for (int i = 0; i < FILTERS.length; i++) {
            if (inBox(mx, my, segItemX(i), headerY(), segW(i) - 1, ROW_H)) return i;
        }
        return -1;
    }

    private int navX() { return panelX + 8; }
    private int navW() { return SIDEBAR_W - 16; }
    /** Distance between entries: shrinks on small windows so the two groups never overlap. */
    private int navStep() { return Math.min(24, (panelH - 36 - 10) / NAV.length); }
    private int navItemH() { return navStep() - 2; }
    private int navItemY(int i) {
        return i < NAV.length - NAV_BOTTOM ? panelY + 36 + i * navStep() : panelY + panelH - 8 - (NAV.length - i) * navStep();
    }
    private int navAt(double mx, double my) {
        for (int i = 0; i < NAV.length; i++) if (inBox(mx, my, navX(), navItemY(i), navW(), navItemH())) return i;
        return -1;
    }
    /** The filters replace the "Mods" heading; without room for them the heading stays. */
    private boolean showFilter() { return !pageOpen() && tab == TAB_MODS && !isSearching() && contentX + segmentTotalW() + 8 <= searchX(); }
    private boolean isSearching() { return !searchQuery.trim().isEmpty(); }

    // ------------------------------------------------------------------ mod settings inside the menu (as in 1.8.9)

    private static final int PAGE_BACK = 16;
    /** Settings page shown in the content area, scaled to fit. */
    private FittedScreen page;
    private String pageTitle = "";
    /** Search text set aside while a page opened from the results is shown. */
    private String pageSearch = "";

    private boolean pageOpen() { return page != null; }
    private int pageBackX() { return contentX; }
    private int pageBackY() { return headerY() + (ROW_H - PAGE_BACK) / 2; }

    private void dropPage() {
        if (page == null) return;
        page.removed();
        page = null;
        Nelianoptions.save();
        ModManager.save();
    }

    private void openPage(FittedScreen screen, String title) {
        screen.hostAttach(this::closePage);
        dropPage();
        pageSearch = searchQuery;
        searchQuery = "";
        searchFocused = false;
        page = screen;
        pageTitle = title;
    }

    private void closePage() {
        if (!pageOpen()) return;
        dropPage();
        searchQuery = pageSearch; // back to the search results the page was opened from
        pageSearch = "";
        calculateMaxScroll();
    }

    private void selectTab(int newTab) {
        if (!pageOpen() && tab == newTab && !isSearching()) return;
        dropPage();
        pageSearch = "";
        applyTab(newTab);
    }

    private void applyTab(int newTab) {
        tab = newTab;
        capturing = -1;
        searchQuery = ""; // picking a tab ends an all-tabs search
        scrollY = targetScrollY = 0.0F;
        calculateMaxScroll();
    }

    public void startClosing() {
        if (!inGame) {
            this.minecraft.setScreen(parent);
        } else {
            closing = true;
            hoveredMod = null;
            hoveredSettings = false;
        }
    }

    @Override
    public void removed() {
        dropPage();
    }

    /** Dev screenshots: opens a mod's settings right away. */
    NelianModMenu devOpen(String name) {
        for (NelianMod mod : ModManager.all()) if (mod.name.equalsIgnoreCase(name)) openModSettings(mod);
        return this;
    }

    @Override
    public void onClose() {
        Nelianoptions.save();
        ModManager.save();
        startClosing();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (this.minecraft.level == null) this.renderPanorama(g, partial);
        this.renderBlurredBackground(g);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        float dt = frameDelta();
        fade.animateTo(closing ? 0.0 : 1.0);
        float a = clamp01((float) fade.getValue());
        if (closing && a <= 0.01F) {
            this.minecraft.setScreen(null);
            return;
        }

        layout();
        calculateMaxScroll();

        if (this.minecraft.level == null) MenuBackground.draw(g, this.width, this.height, 1.0F);
        g.fill(0, 0, this.width, this.height, argb(UiPrefs.dimTop() & 0xFFFFFF, 0.45F * a));

        int mx = closing ? -10000 : mouseX;
        int my = closing ? -10000 : mouseY;

        fill(g, panelX, panelY, panelW, panelH, 8, GuiStyle.PANEL, a);

        if (pageOpen() && isSearching()) { dropPage(); pageSearch = ""; } // typing a new search leaves the page
        drawSidebar(g, mx, my, a);
        drawHeader(g, mx, my, a);

        scrollY += (targetScrollY - scrollY) * smooth(18.0F, dt);
        if (Math.abs(targetScrollY - scrollY) < 0.3F) scrollY = targetScrollY;
        hoveredMod = null;
        hoveredSettings = false;
        g.enableScissor(contentX, listY, contentX + contentW, listY + listH);
        if (pageOpen()) {
            Draw.FADE = a;
            page.hostDraw(g, contentX, listY, contentW, listH, mx, my, partial);
            Draw.FADE = 1.0F;
        } else if (isSearching() || (tab != TAB_KEYS && tab != TAB_INTERFACE)) drawMods(g, mx, my, a);
        else if (tab == TAB_KEYS) drawShortcuts(g, mx, my, a);
        else drawInterface(g, mx, my, a);
        g.disableScissor();

        if (maxScroll > 0 && !pageOpen()) {
            float thumbH = Math.max(22f, listH * (float) listH / (listH + maxScroll));
            float thumbY = listY + (scrollY / maxScroll) * (listH - thumbH);
            fill(g, contentX + contentW + 6, thumbY, 2, thumbH, 1, 0x40FFFFFF, a);
        }
        drawTooltip(g, mouseX, mouseY);
    }

    private void drawSidebar(GuiGraphics g, int mx, int my, float a) {
        fill(g, panelX + SIDEBAR_W, panelY, 1, panelH, 0, 0x12FFFFFF, a);
        heading(g, "Nelian", navX() + 8, panelY + 15, a);

        int x = navX(), w = navW(), h = navItemH();
        int hovered = navAt(mx, my);
        for (int i = 0; i < NAV.length; i++) {
            int y = navItemY(i);
            boolean active = NAV[i] == tab;
            if (active) fill(g, x, y, w, h, RADIUS, FILL_HOVER, a);
            int rgb = active || i == hovered ? 0xFFFFFF : TEXT_DIM;
            Icons.draw(g, NavShapes.NAMES[NAV_ICONS[i]], x + 13, y + h / 2.0F, 11, argb(rgb, a));
            text(g, NAV_LABELS[i], x + 25, y + (h - 8) / 2.0F + 0.5F, rgb, a);
        }
    }

    /** Brand and page titles. */
    private static void heading(GuiGraphics g, String s, float x, float y, float a) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(HEADING_SCALE, HEADING_SCALE);
        text(g, s, 0, 0, 0xFFFFFF, a);
        g.pose().popMatrix();
    }

    private String headingText() {
        if (pageOpen()) return pageTitle;
        if (isSearching()) return "Search";
        for (int i = 0; i < NAV.length; i++) if (NAV[i] == tab) return NAV_LABELS[i];
        return "";
    }

    private void drawHeader(GuiGraphics g, int mx, int my, float a) {
        int hy = headerY();
        if (showFilter()) {
            int hovered = getChipAt(mx, my);
            for (int f = 0; f < FILTERS.length; f++) {
                boolean active = f == selectedFilter;
                int x = segItemX(f), w = segW(f);
                if (active) fill(g, x, hy, w, ROW_H, RADIUS, FILL_HOVER, a);
                centered(g, FILTERS[f], x + w / 2.0F, hy + 6.5F, active || f == hovered ? 0xFFFFFF : TEXT_DIM, a);
            }
        } else {
            int hx = contentX;
            if (pageOpen()) {
                boolean hov = inBox(mx, my, pageBackX(), pageBackY(), PAGE_BACK, PAGE_BACK);
                Icons.chevronLeft(g, pageBackX() + 5, pageBackY() + PAGE_BACK / 2.0F, 8, argb(hov ? 0xFFFFFF : TEXT_DIM, a));
                hx += PAGE_BACK;
            }
            String title = headingText();
            heading(g, title, hx, hy + 5, a);
            String note = pageOpen() ? null : isSearching() ? getFilteredMods().size() + " results"
                    : tab == TAB_KEYS ? "Click to change, Backspace to clear" : null;
            float nx = hx + Draw.width(title) * HEADING_SCALE + 8;
            if (note != null && nx + Draw.width(note) + 8 <= searchX()) text(g, note, nx, hy + 7, TEXT_FAINT, a);
        }

        int x = searchX(), w = searchW();
        fill(g, x, hy, w, ROW_H, RADIUS, searchFocused ? FILL_STRONG : isMouseInsideSearch(mx, my) ? FILL_HOVER : FILL, a);
        Icons.search(g, x + 11, hy + ROW_H / 2.0F, 9, argb(TEXT_DIM, a));
        boolean empty = searchQuery.isEmpty();
        // a long query shows its end, where the caret is
        String shown = empty ? (searchFocused ? "" : "Search") : this.font.plainSubstrByWidth(searchQuery, w - 28, true);
        text(g, shown, x + 20, hy + 6.5F, empty ? TEXT_FAINT : TEXT, a);
        if (searchFocused && (System.currentTimeMillis() / 530L) % 2L == 0L) {
            int caretX = x + 20 + Draw.width(shown);
            g.fill(caretX, hy + 5, caretX + 1, hy + 15, argb(0xFFFFFF, a));
        }
    }

    private int cardX(int i) { return contentX + (i % columns) * (cardW + GRID_GAP); }
    private int cardY(int i) { return listY + (i / columns) * (CARD_H + GRID_GAP) - Math.round(scrollY); }

    private boolean onSettingsButton(NelianMod mod, int i, double mx, double my) {
        return mod.hasSettings() && inBox(mx, my, cardX(i) + cardW - BAR_INSET - BAR_H, cardY(i) + CARD_H - BAR_INSET - BAR_H, BAR_H, BAR_H);
    }

    private void drawMods(GuiGraphics g, int mx, int my, float a) {
        List<NelianMod> mods = getFilteredMods();
        boolean mouseInList = inBox(mx, my, contentX, listY, contentW, listH);
        for (int i = 0; i < mods.size(); i++) {
            int x = cardX(i), y = cardY(i);
            if (y + CARD_H < listY || y > listY + listH) continue;
            NelianMod mod = mods.get(i);
            boolean hover = mouseInList && inBox(mx, my, x, y, cardW, CARD_H);
            boolean gear = hover && !isDisabled(mod) && onSettingsButton(mod, i, mx, my);
            if (hover) {
                hoveredMod = mod;
                hoveredSettings = gear;
            }
            drawModCard(g, mod, x, y, hover, gear, a);
        }
        if (mods.isEmpty()) {
            String message = isSearching() ? "No mods match your search." : "No mods in this category.";
            centered(g, message, contentX + contentW / 2.0F, listY + listH / 2.0F - 4, TEXT_DIM, a);
        }
    }

    private void drawModCard(GuiGraphics g, NelianMod mod, int x, int y, boolean hover, boolean gearHover, float a) {
        boolean off = isDisabled(mod);
        boolean enabled = mod.isEnabled() && !off;
        float cx = x + cardW / 2.0F;
        fill(g, x, y, cardW, CARD_H, RADIUS, hover && !off ? FILL_HOVER : FILL, a);

        int icon = 24;
        float iconAlpha = (off ? 0.35F : enabled ? 1.0F : 0.7F) * a;
        if (!ModIcons.draw(g, mod.name, Math.round(cx - icon / 2.0F), y + 9, icon, iconAlpha)) {
            String letter = mod.name.isEmpty() ? "?" : mod.name.substring(0, 1).toUpperCase(Locale.ROOT);
            g.pose().pushMatrix();
            g.pose().translate(cx, y + 9 + icon / 2.0F);
            g.pose().scale(1.8f, 1.8f);
            text(g, letter, -Draw.width(letter) / 2f, -4.0F, TEXT_DIM, iconAlpha);
            g.pose().popMatrix();
        }
        centered(g, Draw.ellipsize(mod.name, cardW - 10), cx, y + 39, off ? TEXT_FAINT : enabled ? 0xFFFFFF : TEXT, a);

        // state bar, with the settings button next to it
        boolean settings = mod.hasSettings() && !off;
        int bx = x + BAR_INSET, by = y + CARD_H - BAR_INSET - BAR_H;
        int bw = cardW - 2 * BAR_INSET - (settings ? BAR_H + 3 : 0);
        fill(g, bx, by, bw, BAR_H, SMALL_RADIUS, enabled ? 0xFF000000 | ACCENT : FILL_HOVER, a);
        centered(g, off ? "Unavailable" : enabled ? "Enabled" : "Disabled", bx + bw / 2.0F, by + 4.5F,
                off ? DANGER : enabled ? 0xFFFFFF : TEXT_DIM, a);
        if (settings) {
            int gx = bx + bw + 3;
            fill(g, gx, by, BAR_H, BAR_H, SMALL_RADIUS, gearHover ? 0x38FFFFFF : FILL_HOVER, a);
            Icons.gear(g, gx + BAR_H / 2.0F, by + BAR_H / 2.0F, 9, argb(gearHover ? 0xFFFFFF : TEXT_DIM, a));
        }
    }

    /** Description (or why the mod is unavailable), once the mouse has rested on a card. */
    private void drawTooltip(GuiGraphics g, int mx, int my) {
        NelianMod mod = hoveredSettings ? null : hoveredMod;
        long now = System.currentTimeMillis();
        if (mod != tooltipMod) {
            tooltipMod = mod;
            tooltipSince = now;
        }
        if (mod == null || now - tooltipSince < TOOLTIP_DELAY) return;
        String body = isDisabled(mod) ? disabledReasonOf(mod) : mod.description;
        if (body == null || body.isEmpty()) return;
        List<FormattedCharSequence> lines = this.font.split(Component.literal(body), 160);
        int w = 0;
        for (FormattedCharSequence l : lines) w = Math.max(w, this.font.width(l));
        w += 14;
        int h = lines.size() * 10 + 10;
        int x = mx + 10, y = my + 12;
        if (x + w > this.width) x = mx - w - 6;
        if (y + h > this.height) y = my - h - 6;
        fill(g, x, y, w, h, 4, 0xF424262C, 1.0F);
        for (int i = 0; i < lines.size(); i++) g.drawString(this.font, lines.get(i), x + 7, y + 6 + i * 10, 0xFF000000 | TEXT, false);
    }

    /** Row of the Key Shortcuts and Interface tabs; the description is dropped where the controls need the room. */
    private void drawRow(GuiGraphics g, int y, String name, String description, int descriptionRgb, int controlsX, float a) {
        fill(g, contentX, y, contentW, KEY_ROW_H, RADIUS, FILL, a);
        boolean fits = contentX + 12 + Draw.width(description) + 6 <= controlsX;
        text(g, name, contentX + 12, fits ? y + 9 : y + (KEY_ROW_H - 8) / 2.0F, TEXT, a);
        if (fits) text(g, description, contentX + 12, y + 21, descriptionRgb, a);
    }

    // ------------------------------------------------------------------ input

    private void click() {
        AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (closing) return false;
        if (capturing >= 0) {
            // left click cancels, other mouse buttons (middle, side buttons) can be bound
            if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) bindCaptured(InputConstants.Type.MOUSE.getOrCreate(event.button()));
            else capturing = -1;
            return true;
        }
        layout();
        double mx = event.x(), my = event.y();
        if (pageOpen()) {
            if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && inBox(mx, my, pageBackX(), pageBackY(), PAGE_BACK, PAGE_BACK)) {
                click();
                closePage();
                return true;
            }
            if (inBox(mx, my, contentX, listY, contentW, listH)) {
                searchFocused = false;
                page.mouseClicked(page.toPage(event), doubleClick);
                return true;
            }
        }
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        int nav = navAt(mx, my);
        if (nav >= 0) {
            int id = NAV[nav];
            if (id == NAV_CLOSE) {
                click();
                onClose();
            } else if (id == NAV_HUD) {
                click();
                Nelianoptions.save();
                this.minecraft.setScreen(new NelianHudEditor(this));
            } else {
                if (tab != id || pageOpen()) click();
                selectTab(id);
            }
            return true;
        }
        if (isMouseInsideSearch(mx, my)) { searchFocused = true; return true; }
        searchFocused = false;
        int chip = getChipAt(mx, my);
        if (chip != -1 && showFilter()) {
            if (chip != selectedFilter) {
                selectedFilter = chip;
                scrollY = targetScrollY = 0.0F;
                calculateMaxScroll();
            }
            return true;
        }
        if (pageOpen() || !inBox(mx, my, contentX, listY, contentW, listH)) return true;
        if (tab == TAB_KEYS && !isSearching()) { shortcutClick(mx, my); return true; }
        if (tab == TAB_INTERFACE && !isSearching()) { interfaceClick(mx, my); return true; }
        List<NelianMod> mods = getFilteredMods();
        for (int i = 0; i < mods.size(); i++) {
            NelianMod mod = mods.get(i);
            if (!inBox(mx, my, cardX(i), cardY(i), cardW, CARD_H)) continue;
            if (isDisabled(mod)) return true;
            click();
            if (onSettingsButton(mod, i, mx, my)) {
                openModSettings(mod);
                return true;
            }
            mod.toggle();
            Nelianoptions.save();
            ModManager.save();
            return true;
        }
        return true;
    }

    private void openModSettings(NelianMod mod) {
        Screen screen = mod.createSettingsScreen(this);
        if (screen == null && !mod.getSettings().isEmpty()) {
            screen = new GuiSettingGrid(this, mod.name).section("Settings", mod.getSettings().toArray(new client.Nelian.mods.core.Setting<?>[0]));
        }
        if (screen instanceof FittedScreen fitted) openPage(fitted, mod.name);
        else if (screen != null) this.minecraft.setScreen(screen);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (pageOpen()) {
            page.mouseScrolled(page.pageX(mx), page.pageY(my), h, v);
            return true;
        }
        if (maxScroll > 0) targetScrollY = Math.max(0, Math.min(maxScroll, targetScrollY - (float) v * 30.0F));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (capturing >= 0) {
            if (key == GLFW.GLFW_KEY_ESCAPE) capturing = -1;
            else if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) bindCaptured(InputConstants.UNKNOWN);
            else bindCaptured(InputConstants.getKey(event));
            return true;
        }
        if (pageOpen() && !searchFocused) {
            page.keyPressed(event); // Escape closes its colour picker or text field first, then the page
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (searchFocused) { searchFocused = false; return true; }
            onClose();
            return true;
        }
        if (searchFocused) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_TAB) {
                searchFocused = false;
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (event.hasControlDown()) searchQuery = "";
                else if (!searchQuery.isEmpty()) searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                searchChanged();
                return true;
            }
            if (event.hasControlDown() && key == GLFW.GLFW_KEY_V) {
                String clip = this.minecraft.keyboardHandler.getClipboard();
                if (clip != null) {
                    searchQuery = (searchQuery + clip.replaceAll("[\\r\\n\\t]", " "));
                    if (searchQuery.length() > 48) searchQuery = searchQuery.substring(0, 48);
                    searchChanged();
                }
                return true;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (pageOpen() && !searchFocused) return page.charTyped(event);
        if (!searchFocused) return false;
        int cp = event.codepoint();
        if (!Character.isISOControl(cp) && searchQuery.length() < 48) {
            searchQuery += new String(Character.toChars(cp));
            searchChanged();
        }
        return true;
    }

    // ------------------------------------------------------------------ key shortcuts (1.8.9 port)

    /** A rebindable Nelian key (KeyMapping in Options: saved in options.txt, also under Controls). */
    private static final class Shortcut {
        final String name, description;
        final KeyMapping binding;

        Shortcut(String name, String description, KeyMapping binding) {
            this.name = name;
            this.description = description;
            this.binding = binding;
        }
    }

    private static final int KEY_PILL_W = 84, KEY_RESET_W = 40;
    private List<Shortcut> shortcuts;
    /** Row waiting for a key, or -1. */
    private int capturing = -1;

    /** True while the Key Shortcuts tab waits for a key (the mod menu key must not close the menu then). */
    public static boolean isCapturingKey() {
        return net.minecraft.client.Minecraft.getInstance().screen instanceof NelianModMenu m
                && (m.capturing >= 0 || m.page != null && m.page.isTyping());
    }

    private List<Shortcut> shortcuts() {
        if (shortcuts == null) {
            shortcuts = new ArrayList<>();
            var o = this.minecraft.options;
            shortcuts.add(new Shortcut("Mod Menu", "Opens this menu in game.", o.keyNelianModMenu));
            shortcuts.add(new Shortcut("Freelook", "Hold to look around without turning.", o.keyNelianFreelook));
            shortcuts.add(new Shortcut("Zoom", "Hold to zoom in.", o.keyNelianZoom));
        }
        return shortcuts;
    }

    private int keyRowY(int i) { return listY + i * (KEY_ROW_H + GRID_GAP) - Math.round(scrollY); }
    private int keyPillX() { return contentX + contentW - 10 - KEY_PILL_W; }
    private int keyResetX() { return keyPillX() - 6 - KEY_RESET_W; }

    private void bindCaptured(InputConstants.Key key) {
        if (capturing < 0 || capturing >= shortcuts().size()) return;
        Shortcut sc = shortcuts().get(capturing);
        capturing = -1;
        setKey(sc, key);
    }

    private void setKey(Shortcut sc, InputConstants.Key key) {
        sc.binding.setKey(key);
        KeyMapping.resetMapping();
        this.minecraft.options.save();
    }

    /** Another key mapping (vanilla or Nelian) on the same key, or null. */
    private String conflictOf(Shortcut sc) {
        if (sc.binding.isUnbound()) return null;
        for (KeyMapping km : this.minecraft.options.keyMappings) {
            if (km != sc.binding && !km.isUnbound() && km.same(sc.binding)) return Component.translatable(km.getName()).getString();
        }
        return null;
    }

    private void drawShortcuts(GuiGraphics g, int mx, int my, float a) {
        List<Shortcut> list = shortcuts();
        for (int i = 0; i < list.size(); i++) {
            Shortcut sc = list.get(i);
            int y = keyRowY(i);
            boolean listening = capturing == i;
            boolean reset = !sc.binding.isDefault() && !listening;
            String conflict = conflictOf(sc);
            drawRow(g, y, sc.name, conflict != null ? "Also used by " + conflict : sc.description, conflict != null ? DANGER : TEXT_DIM,
                    reset ? keyResetX() : keyPillX(), a);

            int px = keyPillX(), py = y + (KEY_ROW_H - 20) / 2;
            boolean hover = inBox(mx, my, px, py, KEY_PILL_W, 20);
            fill(g, px, py, KEY_PILL_W, 20, 4, listening ? 0xFF000000 | ACCENT : hover ? FILL_STRONG : FILL_HOVER, a);
            boolean unbound = sc.binding.isUnbound();
            String label = listening ? "Press a key..." : unbound ? "None" : sc.binding.getTranslatedKeyMessage().getString();
            centered(g, Draw.ellipsize(label, KEY_PILL_W - 10), px + KEY_PILL_W / 2.0F, py + 6.5F,
                    listening ? 0xFFFFFF : unbound ? TEXT_FAINT : conflict != null ? DANGER : TEXT, a);

            if (reset) {
                int rx = keyResetX();
                centered(g, "Reset", rx + KEY_RESET_W / 2.0F, py + 6.5F, inBox(mx, my, rx, py, KEY_RESET_W, 20) ? 0xFFFFFF : TEXT_DIM, a);
            }
        }
    }

    private void shortcutClick(double mx, double my) {
        List<Shortcut> list = shortcuts();
        for (int i = 0; i < list.size(); i++) {
            int py = keyRowY(i) + (KEY_ROW_H - 20) / 2;
            if (inBox(mx, my, keyPillX(), py, KEY_PILL_W, 20)) {
                click();
                capturing = i;
                return;
            }
            Shortcut sc = list.get(i);
            if (!sc.binding.isDefault() && inBox(mx, my, keyResetX(), py, KEY_RESET_W, 20)) {
                click();
                setKey(sc, sc.binding.getDefaultKey());
                return;
            }
        }
    }

    // ------------------------------------------------------------------ interface (1.8.9 port)

    private static final int IF_ROWS = 5;
    private static final int IF_SEG_W = 58, IF_VALUE_W = 34;
    private static final String[] IF_NAMES = {"Theme", "Blur Level", "Transparency Level", "Draw HUD Elements with Blur", "Reduce Motion"};
    private static final String[] IF_DESC = {"Colour of menus and panels", "Background blur behind menus",
            "How see-through menu panels are", "Glass behind in-game HUD widgets", "Skip menu animations"};
    /** 1 = blur slider, 2 = transparency slider, -1 = none. */
    private int ifDrag = -1;

    private int ifRight() { return contentX + contentW - 12; }
    private int ifSegX(int i) { return ifRight() - (UiPrefs.THEMES.length - i) * IF_SEG_W; }
    private int ifSliderX() { return ifRight() - IF_VALUE_W - ifSliderW(); }
    private int ifSliderW() { return Math.max(60, Math.min(140, contentW - 24 - IF_VALUE_W - 110)); }
    private int ifSwitchX() { return ifRight() - ToggleRenderer.getWidth(); }

    private void drawInterface(GuiGraphics g, int mx, int my, float a) {
        for (int i = 0; i < IF_ROWS; i++) {
            int y = keyRowY(i), cy = y + KEY_ROW_H / 2;
            drawRow(g, y, IF_NAMES[i], IF_DESC[i], TEXT_DIM, i == 0 ? ifSegX(0) : i <= 2 ? ifSliderX() : ifSwitchX(), a);
            if (i == 0) {
                int selected = UiPrefs.theme();
                for (int t = 0; t < UiPrefs.THEMES.length; t++) {
                    boolean hover = inBox(mx, my, ifSegX(t), cy - 10, IF_SEG_W - 1, 20);
                    if (t == selected) fill(g, ifSegX(t), cy - 10, IF_SEG_W, 20, 4, FILL_HOVER, a);
                    centered(g, UiPrefs.THEMES[t], ifSegX(t) + IF_SEG_W / 2.0F, cy - 3.5F, t == selected || hover ? 0xFFFFFF : TEXT_DIM, a);
                }
            } else if (i == 1 || i == 2) {
                int value = i == 1 ? Nelianoptions.uiBlurLevel : Nelianoptions.uiTransparencyLevel;
                float p = clamp01(value / (i == 1 ? 200.0F : 100.0F));
                int tx = ifSliderX(), tw = ifSliderW();
                fill(g, tx, cy - 1.5F, tw, 3, 1.5F, 0x24FFFFFF, a);
                if (p > 0.0F) fill(g, tx, cy - 1.5F, tw * p, 3, 1.5F, 0xFF000000 | ACCENT, a);
                fill(g, tx + tw * p - 4, cy - 4, 8, 8, 4, 0xFFFFFFFF, a);
                String v = value + "%";
                text(g, v, ifRight() - Draw.width(v), cy - 3.5F, TEXT_DIM, a);
            } else {
                Draw.FADE = a;
                switches.draw(g, i, ifSwitchX(), cy - ToggleRenderer.getHeight() / 2, i == 3 ? Nelianoptions.hudGlassEnabled : Nelianoptions.uiReduceMotion, false, mx, my);
                Draw.FADE = 1.0F;
            }
        }
    }

    private void interfaceClick(double mx, double my) {
        for (int i = 0; i < IF_ROWS; i++) {
            int y = keyRowY(i);
            if (!inBox(mx, my, contentX, y, contentW, KEY_ROW_H)) continue;
            int cy = y + KEY_ROW_H / 2;
            if (i == 0) {
                for (int t = 0; t < UiPrefs.THEMES.length; t++) {
                    if (inBox(mx, my, ifSegX(t), cy - 10, IF_SEG_W - 1, 20) && UiPrefs.theme() != t) {
                        click();
                        Nelianoptions.uiTheme = UiPrefs.THEMES[t];
                        Nelianoptions.save();
                    }
                }
            } else if (i == 1 || i == 2) {
                if (inBox(mx, my, ifSliderX() - 6, cy - 8, ifSliderW() + 12, 16)) {
                    ifDrag = i;
                    ifSlide(mx);
                }
            } else {
                click();
                if (i == 3) Nelianoptions.hudGlassEnabled = !Nelianoptions.hudGlassEnabled; // the Glass HUD mod
                else Nelianoptions.uiReduceMotion = !Nelianoptions.uiReduceMotion;
                Nelianoptions.save();
            }
            return;
        }
    }

    private void ifSlide(double mx) {
        float p = clamp01((float) (mx - ifSliderX()) / ifSliderW());
        if (ifDrag == 1) Nelianoptions.uiBlurLevel = Math.round(p * 200.0F / 5.0F) * 5;
        else if (ifDrag == 2) Nelianoptions.uiTransparencyLevel = Math.round(p * 100.0F / 5.0F) * 5;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (ifDrag > 0) {
            ifSlide(event.x());
            return true;
        }
        if (pageOpen()) return page.mouseDragged(page.toPage(event), dx / page.hostScale(), dy / page.hostScale());
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (ifDrag > 0) {
            ifDrag = -1;
            Nelianoptions.save();
            return true;
        }
        if (pageOpen()) return page.mouseReleased(page.toPage(event));
        return super.mouseReleased(event);
    }

    private void searchChanged() {
        scrollY = targetScrollY = 0.0F;
        calculateMaxScroll();
    }
}

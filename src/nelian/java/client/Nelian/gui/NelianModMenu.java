package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Render.animation.Spring;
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
 * Mod menu (Right Shift in game, "Mods" on the main menu). Port of the 1.8.9 {@code GuiNelianOverlay}:
 * glass window with a sidebar (Mods, Optimizations, Key Shortcuts, Camera, Network, Edit HUD, Interface, Close), a segmented filter
 * with a sliding thumb, a search field and a grid of cards (icon, settings gear, name, category,
 * iOS switch). Logic (filter, search, toggle, forced-off mods) is the same.
 */
public final class NelianModMenu extends Screen {
    private static final int MAX_W = 720, MAX_H = 420;
    private static final int SIDEBAR_W = 112;
    private static final int GRID_GAP = 8;
    private static final int MIN_CARD_W = 112;
    private static final int CARD_H = 74;
    private static final int ITEM_H = 24;
    private static final int ROW_H = 22;
    private static final int SEARCH_W = 140;
    private static final int HEADER_H = 52;
    private static final String[] FILTERS = {"All", "HUD", "Visuals", "World", "Misc"};
    private static final int ACCENT = 0x6F5FD0;
    private static final int DANGER = 0xFF5A6E;
    private static final int TAB_MODS = 0, TAB_OPTIMIZATIONS = 1, TAB_CAMERA = 2, TAB_NETWORK = 3, TAB_KEYS = 4, TAB_INTERFACE = 5;
    private static final int NAV_HUD = -2, NAV_CLOSE = -3;
    /** Sidebar order, as in 1.8.9: Mods, Optimizations, Key Shortcuts, Camera, Network, Edit HUD, Interface, Close. */
    private static final int[] NAV = {TAB_MODS, TAB_OPTIMIZATIONS, TAB_KEYS, TAB_CAMERA, TAB_NETWORK, NAV_HUD, TAB_INTERFACE, NAV_CLOSE};
    private static final String[] NAV_LABELS = {"Mods", "Optimizations", "Key Shortcuts", "Camera", "Network", "Edit HUD", "Interface", "Close"};
    private static final int KEY_ROW_H = 40;

    /** Mods switched off by the game state (server rules, shaders ...): id -> reason. */
    private static final Map<Integer, String> FORCED_OFF = new HashMap<>();
    /** Kept across reopenings, like 1.8.9. */
    private static int tab = TAB_MODS;
    private static int selectedFilter;

    private final @Nullable Screen parent;
    private final boolean inGame;
    private final Map<NelianMod, CardState> cardStates = new HashMap<>();
    private final Animation openAnim = new Animation(Easing.EASE_OUT_CUBIC, 220L);
    private final Animation bgAnim = new Animation(Easing.EASE_OUT_CUBIC, 260L);
    private boolean closing;
    private boolean searchFocused;
    private String searchQuery = "";
    private long lastFrameNanos;
    private float scrollY, targetScrollY, maxScroll;
    private NelianMod hoveredMod;
    private int hoveredSettingsIndex = -1;

    private int panelX, panelY, panelW, panelH;
    private int contentX, contentW, listY, listH, columns, cardW;

    private final Spring segX = Spring.smooth(-1.0F);
    private final Spring segWSpring = Spring.smooth(0.0F);
    private final Spring navY = Spring.smooth(-1.0F);
    private final Spring navA = Spring.smooth(0.0F);
    private final Spring activeNavY = Spring.smooth(-1.0F);
    private final Spring searchFocus = Spring.smooth(0.0F);
    private final Spring searchHover = Spring.smooth(0.0F);
    private final Spring scrollbarA = Spring.smooth(0.0F);

    private static final class CardState {
        final Spring hover = Spring.smooth(0.0F);
        final Spring press = Spring.smooth(0.0F);
        final Spring toggle = Spring.smooth(-1.0F);
        final Spring gear = Spring.smooth(0.0F);
        float appear;
        float animatedY;
        float animationDelay;
        boolean animationStarted;
    }

    public NelianModMenu(@Nullable Screen parent) {
        super(Component.literal("Nelian"));
        this.parent = parent;
        this.inGame = parent == null;
        LegacyMods.ensureRegistered();
        restartFilteredCardAnimations();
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

    private CardState state(NelianMod mod) {
        return cardStates.computeIfAbsent(mod, m -> new CardState());
    }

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

    // ------------------------------------------------------------------ layout

    private void layout() {
        panelW = Math.min(MAX_W, this.width - 20);
        panelH = Math.min(MAX_H, this.height - 20);
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;
        contentX = panelX + SIDEBAR_W + 22;
        contentW = panelX + panelW - 18 - contentX;
        listY = panelY + HEADER_H;
        listH = panelY + panelH - 14 - listY;
        columns = Math.max(1, (contentW + GRID_GAP) / (MIN_CARD_W + GRID_GAP));
        cardW = (contentW - (columns - 1) * GRID_GAP) / columns;
    }

    private void calculateMaxScroll() {
        int totalRows = (int) Math.ceil(getFilteredMods().size() / (double) columns);
        int total = totalRows * (CARD_H + GRID_GAP) - GRID_GAP;
        maxScroll = Math.max(0, total - listH);
        targetScrollY = Math.min(targetScrollY, maxScroll);
        scrollY = Math.min(scrollY, maxScroll);
    }

    private void restartFilteredCardAnimations() {
        List<NelianMod> visible = getFilteredMods();
        for (int i = 0; i < visible.size(); i++) {
            CardState cs = state(visible.get(i));
            cs.appear = 0.0F;
            cs.animationDelay = Math.min(i, 14) * 0.022F;
            cs.animationStarted = false;
        }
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

    private static String categoryLabel(ModCategory c) {
        switch (c) {
            case HUD: return "HUD";
            case VISUALS: return "Visual";
            case WORLD: return "World";
            case OPTIMIZATION: return "Performance";
            case CAMERA: return "Camera";
            case NETWORK: return "Network";
            default: return "Misc";
        }
    }

    private int headerY() { return panelY + 16; }

    private int segmentTotalW() {
        int w = 4;
        for (int i = 0; i < FILTERS.length; i++) w += segW(i);
        return w;
    }

    private int segW(int i) { return Draw.width(FILTERS[i]) + 20; }
    private int segStartX() { return searchX() - 8 - segmentTotalW(); }

    private int segItemX(int i) {
        int x = segStartX() + 2;
        for (int k = 0; k < i; k++) x += segW(k);
        return x;
    }

    private int searchW() { return Math.max(70, Math.min(SEARCH_W, contentW - segmentTotalW() - 70)); }
    private int searchX() { return contentX + contentW - searchW(); }
    private boolean isMouseInsideSearch(double mx, double my) { return inBox(mx, my, searchX(), headerY(), searchW(), ROW_H); }

    private int getChipAt(double mx, double my) {
        for (int i = 0; i < FILTERS.length; i++) {
            if (inBox(mx, my, segItemX(i), headerY() + 2, segW(i), ROW_H - 4)) return i;
        }
        return -1;
    }

    private int navX() { return panelX + 16; }
    private int navW() { return SIDEBAR_W - 12; }
    private int navItemY(int i) { return i == NAV.length - 1 ? closeItemY() : panelY + 62 + i * (ITEM_H + 4); }
    private int closeItemY() { return panelY + panelH - 16 - ITEM_H; }
    private static int navIndexOf(int tabId) {
        for (int i = 0; i < NAV.length; i++) if (NAV[i] == tabId) return i;
        return 0;
    }
    private boolean showFilter() { return !pageOpen() && tab == TAB_MODS && !isSearching() && segStartX() > contentX + 70; }
    private boolean isSearching() { return !searchQuery.trim().isEmpty(); }

    // ------------------------------------------------------------------ mod settings inside the menu (as in 1.8.9)

    // tab or page change: the old content fades out, then the new one fades in
    private static final long FADE_OUT_MS = 110L, FADE_IN_MS = 170L;
    private static final int PAGE_BACK = 18;
    private int pendingTab = -1;
    private Runnable pendingAction;
    private long switchAt, shownAt;
    /** Settings page shown in the content area, scaled to fit. */
    private FittedScreen page;
    private String pageTitle = "";
    /** Search text set aside while a page opened from the results is shown. */
    private String pageSearch = "";

    private boolean pageOpen() { return page != null; }
    private int pageBackX() { return contentX; }
    private int pageBackY() { return headerY() + 1; }

    private void dropPage() {
        if (page == null) return;
        page.removed();
        page = null;
        Nelianoptions.save();
        ModManager.save();
    }

    /** Fades the current content out, runs {@code action}, then fades the new content in. */
    private void switchContent(Runnable action) {
        if (Nelianoptions.uiReduceMotion) {
            pendingAction = null;
            action.run();
            pendingTab = -1;
            return;
        }
        pendingAction = action;
        switchAt = System.currentTimeMillis();
    }

    private void updateSwitch() {
        if (pendingAction == null || System.currentTimeMillis() - switchAt < FADE_OUT_MS) return;
        Runnable r = pendingAction;
        pendingAction = null;
        r.run();
        pendingTab = -1;
        shownAt = System.currentTimeMillis();
    }

    /** Opacity of the content area (header + list) during a change. */
    private float contentAlpha() {
        if (Nelianoptions.uiReduceMotion) return 1.0F;
        long now = System.currentTimeMillis();
        if (pendingAction != null) return 1.0F - clamp01((now - switchAt) / (float) FADE_OUT_MS);
        float t = clamp01((now - shownAt) / (float) FADE_IN_MS);
        return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
    }

    private void openPage(FittedScreen screen, String title) {
        screen.hostAttach(this::closePage);
        switchContent(() -> {
            dropPage();
            pageSearch = searchQuery;
            searchQuery = "";
            searchFocused = false;
            page = screen;
            pageTitle = title;
        });
    }

    private void closePage() {
        if (!pageOpen() || pendingAction != null) return;
        switchContent(() -> {
            dropPage();
            searchQuery = pageSearch; // back to the search results the page was opened from
            pageSearch = "";
            scrollY = targetScrollY = 0.0F;
            calculateMaxScroll();
            restartFilteredCardAnimations();
        });
    }

    private void selectTab(int newTab) {
        if (!pageOpen() && (pendingTab >= 0 ? pendingTab : tab) == newTab && !isSearching()) return;
        pendingTab = newTab;
        switchContent(() -> { dropPage(); pageSearch = ""; applyTab(newTab); });
    }

    private void applyTab(int newTab) {
        tab = newTab;
        capturing = -1;
        searchQuery = ""; // picking a tab ends an all-tabs search
        scrollY = targetScrollY = 0.0F;
        calculateMaxScroll();
        restartFilteredCardAnimations();
    }

    public void startClosing() {
        if (!inGame) {
            this.minecraft.setScreen(parent);
        } else {
            closing = true;
            hoveredMod = null;
            hoveredSettingsIndex = -1;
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
        openAnim.setEasing(closing ? Easing.EASE_IN_QUAD : Easing.EASE_OUT_CUBIC);
        openAnim.setDuration(closing ? 140L : 220L);
        openAnim.animateTo(closing ? 0.0 : 1.0);
        float open = (float) openAnim.getValue();
        bgAnim.setDuration(closing ? 160L : 260L);
        bgAnim.animateTo(closing ? 0.0 : 1.0);
        float bg = clamp01((float) bgAnim.getValue());
        if (closing && bg <= 0.01F) {
            this.minecraft.setScreen(null);
            return;
        }

        layout();
        calculateMaxScroll();

        if (this.minecraft.level == null) MenuBackground.draw(g, this.width, this.height, 1.0F);
        g.fillGradient(0, 0, this.width, this.height, argb(0x05040A, 0.30F * bg), argb(0x05040A, 0.55F * bg));

        boolean live = !closing && open > 0.9F;
        int mx = live ? mouseX : -10000;
        int my = live ? mouseY : -10000;

        float scale = 0.98F + 0.02F * open;
        g.pose().pushMatrix();
        g.pose().translate(this.width / 2.0F, this.height / 2.0F + (1.0F - open) * 4.0F);
        g.pose().scale(scale, scale);
        g.pose().translate(-this.width / 2.0F, -this.height / 2.0F);

        Draw.glass(g, panelX, panelY, panelW, panelH, 18, 0x700A0910, 14.0F, bg);
        drawSidebar(g, mx, my, dt, bg);
        updateSwitch();
        if (pageOpen() && isSearching() && pendingAction == null) { dropPage(); pageSearch = ""; } // typing a new search leaves the page
        float ca = bg * contentAlpha();
        drawHeader(g, mx, my, dt, ca);

        scrollY += (targetScrollY - scrollY) * smooth(14.0F, dt);
        g.enableScissor(contentX - 6, listY - 2, contentX + contentW + 6, listY + listH + 2);
        hoveredMod = null;
        hoveredSettingsIndex = -1;
        boolean mouseInList = inBox(mx, my, contentX, listY, contentW, listH);
        boolean pageShown = pageOpen();
        List<NelianMod> mods = pageShown ? List.of() : getFilteredMods();
        for (int i = 0; i < mods.size(); i++) {
            NelianMod mod = mods.get(i);
            CardState cs = state(mod);
            int cx = contentX + (i % columns) * (cardW + GRID_GAP);
            int targetY = listY + (i / columns) * (CARD_H + GRID_GAP) - (int) scrollY;
            if (!cs.animationStarted) {
                cs.animatedY = targetY + 14;
                cs.animationStarted = true;
            }
            if (cs.animationDelay > 0.0F) cs.animationDelay -= dt;
            else {
                cs.appear += (1.0F - cs.appear) * smooth(14.0F, dt);
                cs.animatedY += (targetY - cs.animatedY) * smooth(18.0F, dt);
            }
            if (cs.appear > 0.995F) cs.appear = 1.0F;
            if (Math.abs(targetY - cs.animatedY) < 0.3F) cs.animatedY = targetY;
            float cy = cs.animatedY;
            boolean hov = mouseInList && inBox(mx, my, cx, Math.round(cy), cardW, CARD_H);
            cs.hover.target(hov ? 1.0F : 0.0F).update(dt);
            cs.press.update(dt);
            if (hov) hoveredMod = mod;
            if (cy + CARD_H >= listY - 12 && cy <= listY + listH + 12) drawModCard(g, mod, cs, cx, cy, mx, my, i, dt, ca);
        }
        if (pageShown) {
            Draw.FADE = ca;
            page.hostDraw(g, contentX, listY, contentW, listH, mx, my, partial);
            Draw.FADE = 1.0F;
        } else if (tab == TAB_KEYS && !isSearching()) drawShortcuts(g, mx, my, dt, ca);
        else if (tab == TAB_INTERFACE && !isSearching()) drawInterface(g, mx, my, dt, ca);
        else if (mods.isEmpty()) drawEmptyState(g, contentX, listY, contentW, listH, ca);
        g.disableScissor();

        if (scrollY > 1.0F && !pageShown) g.fillGradient(contentX - 6, listY - 2, contentX + contentW + 6, listY + 8, argb(0x0A0910, 0.35F * bg), 0);

        float sbA = scrollbarA.target(maxScroll > 0 ? (inBox(mx, my, contentX, listY, contentW + 14, listH) ? 1.0F : 0.45F) : 0.0F).update(dt);
        if (maxScroll > 0 && sbA > 0.01F && !pageShown) {
            float viewH = listH;
            float thumbH = Math.max(22f, viewH * viewH / (viewH + maxScroll));
            float thumbY = listY + (scrollY / maxScroll) * (viewH - thumbH);
            float sx = contentX + contentW + 6;
            Draw.roundRect(g, sx, listY, 3, viewH, 1.5F, argb(0xFFFFFF, 0.06F * sbA * bg));
            Draw.roundRect(g, sx, thumbY, 3, thumbH, 1.5F, argb(ACCENT, 0.85F * sbA * bg));
        }

        if (hoveredMod != null && live) {
            if (isDisabled(hoveredMod) && disabledReasonOf(hoveredMod) != null) {
                drawTooltip(g, hoveredMod.name, disabledReasonOf(hoveredMod), mouseX, mouseY, 0xFFFF8A8A);
            } else if (hoveredSettingsIndex == -1 && hoveredMod.description != null) {
                drawTooltip(g, hoveredMod.name, hoveredMod.description, mouseX, mouseY, 0xFFDCD0FF);
            }
        }
        g.pose().popMatrix();
    }

    private void drawSidebar(GuiGraphics g, int mx, int my, float dt, float a) {
        int sx = panelX + 10, sy = panelY + 10, sw = SIDEBAR_W, sh = panelH - 20;
        Draw.roundRect(g, sx, sy, sw, sh, 12, argb(0x000000, 0.22F * a));
        Draw.roundRing(g, sx, sy, sw, sh, 12, 1, argb(0xFFFFFF, 0.10F * a), argb(0xFFFFFF, 0.03F * a));

        g.pose().pushMatrix();
        g.pose().translate(sx + 12, sy + 12);
        g.pose().scale(1.5F, 1.5F);
        Draw.text(g, "Nelian", 0, 0, argb(0xFFFFFF, a));
        g.pose().popMatrix();
        text(g, "Mods & settings", sx + 12, sy + 29, 0x8A8796, a);

        int ix = navX(), iw = navW();
        int[] ys = new int[NAV.length];
        for (int i = 0; i < NAV.length; i++) ys[i] = navItemY(i);
        int active = navIndexOf(pendingTab >= 0 ? pendingTab : tab);
        int hovered = -1;
        for (int i = 0; i < ys.length; i++) if (inBox(mx, my, ix, ys[i], iw, ITEM_H)) hovered = i;

        if (activeNavY.get() < 0.0F) activeNavY.snap(ys[active]);
        float ay = activeNavY.target(ys[active]).update(dt);
        Draw.glass(g, ix, ay, iw, ITEM_H, 8, 0x2EFFFFFF, 2.0F, a);

        boolean hoverOther = hovered >= 0 && hovered != active;
        if (hoverOther) {
            if (navY.get() < 0.0F) navY.snap(ys[hovered]);
            navY.target(ys[hovered]);
        }
        navY.update(dt);
        float na = navA.target(hoverOther ? 1.0F : 0.0F).update(dt);
        if (na > 0.01F && navY.get() >= 0.0F) {
            boolean danger = Math.abs(navY.get() - ys[NAV.length - 1]) < ITEM_H;
            Draw.roundRect(g, ix, navY.get(), iw, ITEM_H, 8, argb(danger ? DANGER : 0xFFFFFF, (danger ? 0.14F : 0.07F) * na * a));
        }

        for (int i = 0; i < NAV.length; i++) {
            boolean act = i == active, hov = hovered == i;
            int col = act ? 0xFFFFFF : (hov ? (NAV[i] == NAV_CLOSE ? 0xFF8090 : 0xF0EEF5) : 0xA6A2B0);
            float cy = ys[i] + ITEM_H / 2.0F;
            int c = argb(col, a);
            switch (NAV[i]) {
                case TAB_MODS -> Icons.grid(g, ix + 13, cy, 9, c);
                case TAB_OPTIMIZATIONS -> Icons.sliders(g, ix + 13, cy, 10, c);
                case TAB_KEYS -> Icons.keyboard(g, ix + 13, cy, 10, c);
                case TAB_CAMERA -> Icons.camera(g, ix + 13, cy, 10, c);
                case TAB_NETWORK -> Icons.globe(g, ix + 13, cy, 10, c);
                case NAV_HUD -> Icons.layout(g, ix + 13, cy, 10, c);
                case TAB_INTERFACE -> Icons.gear(g, ix + 13, cy, 10, c);
                default -> Icons.close(g, ix + 13, cy, 9, c);
            }
            text(g, NAV_LABELS[i], ix + 25 + (hov && !act ? 1.5F : 0.0F), ys[i] + (ITEM_H - 8) / 2.0F + 0.5F, col, a);
        }

        int enabled = 0, total = 0;
        for (NelianMod m : ModManager.all()) {
            total++;
            if (m.isEnabled() && !isDisabled(m)) enabled++;
        }
        // Small windows: skip the count rather than draw it over "Edit HUD".
        if (closeItemY() - 16 >= ys[NAV.length - 2] + ITEM_H + 2) text(g, enabled + " / " + total + " enabled", ix + 4, closeItemY() - 16, 0x77738A, a);
    }

    private void drawHeader(GuiGraphics g, int mx, int my, float dt, float a) {
        int hy = headerY();
        int hx = contentX;
        if (pageOpen()) {
            boolean bh = inBox(mx, my, pageBackX(), pageBackY(), PAGE_BACK, PAGE_BACK);
            Draw.roundRect(g, pageBackX(), pageBackY(), PAGE_BACK, PAGE_BACK, PAGE_BACK / 2.0F, argb(0xFFFFFF, (bh ? 0.16F : 0.08F) * a));
            Icons.chevronLeft(g, pageBackX() + PAGE_BACK / 2.0F - 1.0F, pageBackY() + PAGE_BACK / 2.0F, 7.5F, argb(bh ? 0xFFFFFF : 0xC4C2CE, a));
            hx += PAGE_BACK + 8;
        }
        g.pose().pushMatrix();
        g.pose().translate(hx, hy + 1);
        g.pose().scale(1.5F, 1.5F);
        String heading = pageOpen() ? pageTitle : isSearching() ? "Search" : tab == TAB_OPTIMIZATIONS ? "Optimizations" : tab == TAB_CAMERA ? "Camera"
                : tab == TAB_NETWORK ? "Network" : tab == TAB_KEYS ? "Key Shortcuts" : tab == TAB_INTERFACE ? "Interface"
                : (selectedFilter == 0 ? "Mods" : FILTERS[selectedFilter]);
        Draw.text(g, heading, 0, 0, argb(0xFFFFFF, a));
        g.pose().popMatrix();
        text(g, pageOpen() ? "Mod settings" : isSearching() ? getFilteredMods().size() + " results in all tabs"
                : tab == TAB_OPTIMIZATIONS ? "Nelian performance options"
                : tab == TAB_CAMERA ? "View, zoom and mouse look"
                : tab == TAB_NETWORK ? "What Nelian shares with other players"
                : tab == TAB_KEYS ? "Click a key to change it, Backspace clears it"
                : tab == TAB_INTERFACE ? "How Nelian menus look and move" : getFilteredMods().size() + " results",
                hx, hy + 15, 0x8A8796, a);

        if (showFilter()) {
            int sx = segStartX(), sw = segmentTotalW();
            Draw.pill(g, sx, hy, sw, ROW_H, argb(0x000000, 0.26F * a));
            Draw.roundRing(g, sx, hy, sw, ROW_H, ROW_H / 2.0F, 1, argb(0xFFFFFF, 0.10F * a), argb(0xFFFFFF, 0.04F * a));
            float tx = segItemX(selectedFilter), tw = segW(selectedFilter);
            if (segX.get() < 0.0F) { segX.snap(tx); segWSpring.snap(tw); }
            float cx = segX.target(tx).update(dt), cw = segWSpring.target(tw).update(dt);
            Draw.glass(g, cx, hy + 2, cw, ROW_H - 4, (ROW_H - 4) / 2.0F, 0x34FFFFFF, 2.0F, a);
            for (int f = 0; f < FILTERS.length; f++) {
                int ix = segItemX(f), iw = segW(f);
                boolean hov = inBox(mx, my, ix, hy + 2, iw, ROW_H - 4);
                float center = Math.abs((cx + cw / 2.0F) - (ix + iw / 2.0F));
                float onThumb = clamp01(1.0F - center / Math.max(1.0F, iw * 0.7F));
                int col = Draw.mix(hov ? 0xFFE8E5F0 : 0xFF9C98A8, 0xFFFFFFFF, onThumb);
                Draw.text(g, FILTERS[f], ix + (iw - Draw.width(FILTERS[f])) / 2.0F, hy + 7.5F, Draw.alpha(col, a));
            }
        }

        int x = searchX(), w = searchW();
        float fh = searchHover.target(isMouseInsideSearch(mx, my) ? 1.0F : 0.0F).update(dt);
        float ff = searchFocus.target(searchFocused ? 1.0F : 0.0F).update(dt);
        Draw.glass(g, x, hy, w, ROW_H, ROW_H / 2.0F, Draw.mix(Draw.mix(0x30000000, 0x40100C20, ff), 0x38FFFFFF, fh * 0.25F), 2.0F, a);
        if (ff > 0.01F) Draw.roundRing(g, x, hy, w, ROW_H, ROW_H / 2.0F, 1, argb(0xFFFFFF, 0.14F * ff * a), argb(0xFFFFFF, 0.06F * ff * a));
        Icons.search(g, x + 11, hy + ROW_H / 2.0F, 9, argb(Draw.mix(0xFF8A8796, 0xFFC8B8FF, ff), a));
        String t = searchQuery.isEmpty() ? (searchFocused ? "Type to search..." : "Search") : searchQuery;
        String visible = Draw.ellipsize(t, w - 30);
        text(g, visible, x + 20, hy + 7.5F, searchQuery.isEmpty() ? 0x8A8796 : 0xF0EEF5, a);
        if (searchFocused && (System.currentTimeMillis() / 530L) % 2L == 0L) {
            int caretX = x + 20 + (searchQuery.isEmpty() ? 0 : Draw.width(visible));
            g.fill(caretX, hy + 6, caretX + 1, hy + 16, argb(0xC8B8FF, a));
        }
    }

    private void drawEmptyState(GuiGraphics g, int x, int y, int w, int h, float a) {
        int cx = x + w / 2, cy = y + h / 2 - 20, size = 40;
        Draw.glass(g, cx - size / 2f, cy - size / 2f, size, size, size / 2f, 0x20FFFFFF, 3.0F, a);
        Icons.search(g, cx, cy, 18, argb(0xE8E0FF, a));
        String title = "No mods found";
        text(g, title, cx - Draw.width(title) / 2f, cy + size / 2f + 12, 0xF0EEF5, a);
        String sub = searchQuery.trim().isEmpty() ? "There is nothing in this category yet."
                : "Nothing matches \"" + Draw.ellipsize(searchQuery.trim(), 120) + "\".";
        text(g, sub, cx - Draw.width(sub) / 2f, cy + size / 2f + 25, 0x8A8796, a);
    }

    private void drawModCard(GuiGraphics g, NelianMod mod, CardState cs, float x, float y, int mouseX, int mouseY,
                             int index, float dt, float parentAlpha) {
        boolean off = isDisabled(mod);
        boolean enabled = mod.isEnabled() && !off;
        float a = clamp01(cs.appear) * parentAlpha;
        if (a <= 0.01F) return;
        float hv = clamp01(cs.hover.get());
        float pr = cs.press.get();
        if (cs.toggle.get() < -0.5F) cs.toggle.snap(enabled ? 1.0F : 0.0F);
        float tg = cs.toggle.target(enabled ? 1.0F : 0.0F).update(dt);
        float tgc = clamp01(tg);
        int w = cardW;

        float lift = off ? 0.0F : -1.0F * cs.hover.get();
        float scale = 0.98F + 0.02F * cs.appear - (off ? 0.0F : 0.02F * pr);
        float ccx = x + w / 2.0F, ccy = y + CARD_H / 2.0F;
        g.pose().pushMatrix();
        g.pose().translate(ccx, ccy + lift);
        g.pose().scale(scale, scale);
        g.pose().translate(-ccx, -ccy);

        int tint = off ? 0x30000000 : Draw.mix(0x14FFFFFF, 0x26FFFFFF, hv);
        tint = Draw.mix(tint, 0x283A2A80, tgc * 0.7F);
        Draw.glass(g, x, y, w, CARD_H, 12, tint, off ? 2.0F : 3.0F + 2.0F * hv, a);
        if (!off && tgc > 0.01F) Draw.roundRing(g, x, y, w, CARD_H, 12, 1, argb(ACCENT, 0.35F * tgc * a), argb(ACCENT, 0.10F * tgc * a));

        int iconS = 28;
        float ix = x + 10, iy = y + 10;
        float iconAlpha = (off ? 0.35F : (enabled ? 1.0F : 0.7F)) * a;
        int iconBg = enabled ? argb(ACCENT, 0.45F * a) : argb(0x2A2833, 0.6F * a);
        Draw.roundRect(g, ix - 1, iy - 1, iconS + 2, iconS + 2, 9, iconBg);
        Draw.roundRing(g, ix - 1, iy - 1, iconS + 2, iconS + 2, 9, 1, argb(0xFFFFFF, 0.10F * a), argb(0xFFFFFF, 0.04F * a));
        if (!ModIcons.draw(g, mod.name, Math.round(ix + 3), Math.round(iy + 3), iconS - 6, iconAlpha)) {
            String letter = mod.name.isEmpty() ? "?" : mod.name.substring(0, 1).toUpperCase(Locale.ROOT);
            g.pose().pushMatrix();
            g.pose().translate(ix + iconS / 2f, iy + iconS / 2f);
            g.pose().scale(1.6f, 1.6f);
            if (iconAlpha > 0.02F) Draw.text(g, letter, -Draw.width(letter) / 2f, -4.0F, argb(off ? 0x666666 : 0xFFFFFF, iconAlpha));
            g.pose().popMatrix();
        }

        if (mod.hasSettings() && !off) {
            int gx = (int) (x + w - 21), gy = (int) (y + 7), gs = 14;
            boolean gh = inBox(mouseX, mouseY, gx, gy, gs, gs);
            if (gh) hoveredSettingsIndex = index;
            float gv = cs.gear.target(gh ? 1.0F : 0.0F).update(dt);
            if (gv > 0.01F) Draw.roundRect(g, gx - 2, gy - 2, gs + 4, gs + 4, 6, argb(0xFFFFFF, 0.12F * gv * a));
            Icons.gear(g, gx + gs / 2.0F, gy + gs / 2.0F, 10, Draw.alpha(Draw.mix(0xFF8E8A9A, 0xFFFFFFFF, gv), a));
        }

        text(g, Draw.ellipsize(mod.name, w - 48), x + 10, y + CARD_H - 25, off ? 0x6A6872 : (enabled ? 0xFFFFFF : 0xD0CCD8), a);
        text(g, off ? "Unavailable" : categoryLabel(mod.category), x + 10, y + CARD_H - 14, off ? 0xB05060 : 0x7E7A8C, a);

        float tw = 22, th = 12;
        float tx = x + w - tw - 9, ty = y + CARD_H - th - 12;
        int track = off ? 0xFF1E1D24 : Draw.mix(0xFF2C2A36, 0xFF000000 | ACCENT, tgc);
        Draw.pill(g, tx, ty, tw, th, Draw.alpha(track, a));
        Draw.roundRing(g, tx, ty, tw, th, th / 2, 1, argb(0xFFFFFF, 0.10F * a), argb(0xFFFFFF, 0.04F * a));
        float knob = th - 3;
        float kx = tx + 1.5F + (tw - 3 - knob) * tgc;
        Draw.roundRect(g, kx, ty + 1.5F, knob, knob, knob / 2, argb(off ? 0x55545C : 0xFFFFFF, a));
        g.pose().popMatrix();
    }

    private void drawTooltip(GuiGraphics g, String title, String body, int mx, int my, int titleColor) {
        List<FormattedCharSequence> lines = this.font.split(Component.literal(body), 150);
        int tw = Draw.width(title);
        for (FormattedCharSequence l : lines) tw = Math.max(tw, this.font.width(l));
        int w = tw + 16;
        int h = 14 + 12 + lines.size() * 10;
        int tx = mx + 12, ty = my + 12;
        if (tx + w > this.width) tx = mx - w - 12;
        if (ty + h > this.height) ty = my - h - 12;
        Draw.glass(g, tx, ty, w, h, 8, 0xE8100E18, 5.0F, 1.0F);
        Draw.text(g, title, tx + 8, ty + 7, titleColor);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(this.font, lines.get(i), tx + 8, ty + 21 + i * 10, 0xFFAAA5B5, false);
        }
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
        if (pageOpen() && pendingAction == null) {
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
        for (int i = 0; i < NAV.length; i++) {
            if (!inBox(mx, my, navX(), navItemY(i), navW(), ITEM_H)) continue;
            int id = NAV[i];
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
                restartFilteredCardAnimations();
            }
            return true;
        }
        if (pageOpen() || pendingAction != null || !inBox(mx, my, contentX, listY, contentW, listH)) return true;
        if (tab == TAB_KEYS && !isSearching()) { shortcutClick(mx, my); return true; }
        if (tab == TAB_INTERFACE && !isSearching()) { interfaceClick(mx, my); return true; }
        List<NelianMod> mods = getFilteredMods();
        for (int i = 0; i < mods.size(); i++) {
            NelianMod mod = mods.get(i);
            CardState cs = state(mod);
            int cx = contentX + (i % columns) * (cardW + GRID_GAP);
            int targetY = listY + (i / columns) * (CARD_H + GRID_GAP) - (int) scrollY;
            int cy = cs.animationStarted ? Math.round(cs.animatedY) : targetY;
            if (inBox(mx, my, cx, cy, cardW, CARD_H)) {
                if (isDisabled(mod)) return true;
                if (mod.hasSettings() && inBox(mx, my, cx + cardW - 21, cy + 7, 14, 14)) {
                    click();
                    openModSettings(mod);
                    return true;
                }
                cs.press.kick(6.0F);
                click();
                mod.toggle();
                Nelianoptions.save();
                ModManager.save();
                return true;
            }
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
            if (pendingAction == null) page.mouseScrolled(page.pageX(mx), page.pageY(my), h, v);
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
        if (pageOpen() && pendingAction == null && !searchFocused) {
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
        if (pageOpen() && pendingAction == null && !searchFocused) return page.charTyped(event);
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
        final Spring hover = Spring.smooth(0.0F);
        final Spring listen = Spring.smooth(0.0F);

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

    private int keyRowY(int i) { return listY + i * (KEY_ROW_H + GRID_GAP); }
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

    private void drawShortcuts(GuiGraphics g, int mx, int my, float dt, float a) {
        List<Shortcut> list = shortcuts();
        for (int i = 0; i < list.size(); i++) {
            Shortcut sc = list.get(i);
            int y = keyRowY(i);
            float hv = clamp01(sc.hover.target(inBox(mx, my, contentX, y, contentW, KEY_ROW_H) ? 1.0F : 0.0F).update(dt));
            float ls = clamp01(sc.listen.target(capturing == i ? 1.0F : 0.0F).update(dt));
            Draw.glass(g, contentX, y, contentW, KEY_ROW_H, 12, Draw.mix(0x14FFFFFF, 0x22FFFFFF, hv), 3.0F, a);

            String conflict = conflictOf(sc);
            text(g, sc.name, contentX + 12, y + 9, 0xFFFFFF, a);
            if (conflict != null) text(g, Draw.ellipsize("Also used by " + conflict, keyResetX() - contentX - 20), contentX + 12, y + 22, 0xE0707E, a);
            else text(g, sc.description, contentX + 12, y + 22, 0x8A8796, a);

            int px = keyPillX(), py = y + (KEY_ROW_H - 20) / 2;
            boolean pillHover = inBox(mx, my, px, py, KEY_PILL_W, 20);
            int fill = Draw.mix(pillHover ? 0x40FFFFFF : 0x2AFFFFFF, 0xC0000000 | ACCENT, ls);
            Draw.roundRect(g, px, py, KEY_PILL_W, 20, 7, Draw.alpha(fill, a));
            Draw.roundRing(g, px, py, KEY_PILL_W, 20, 7, 1, argb(0xFFFFFF, 0.12F * a), argb(0xFFFFFF, 0.06F * a));
            String label = capturing == i ? "Press a key..." : sc.binding.isUnbound() ? "None" : sc.binding.getTranslatedKeyMessage().getString();
            label = Draw.ellipsize(label, KEY_PILL_W - 10);
            int labelCol = capturing == i ? 0xFFFFFF : sc.binding.isUnbound() ? 0x8A8796 : conflict != null ? 0xFF9AA4 : 0xF0EEF5;
            text(g, label, px + (KEY_PILL_W - Draw.width(label)) / 2.0F, py + 6.5F, labelCol, a);

            if (!sc.binding.isDefault() && capturing != i) {
                int rx = keyResetX();
                boolean rh = inBox(mx, my, rx, py, KEY_RESET_W, 20);
                if (rh) Draw.roundRect(g, rx, py, KEY_RESET_W, 20, 7, argb(0xFFFFFF, 0.10F * a));
                text(g, "Reset", rx + (KEY_RESET_W - Draw.width("Reset")) / 2.0F, py + 6.5F, rh ? 0xFFFFFF : 0xA6A2B0, a);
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

    // "Enable Glassmorphism" is left out: 1.21 has no liquid glass renderer (see UiPrefs).
    private static final int IF_ROWS = 4;
    private static final int IF_SEG_W = 58, IF_SLIDER_W = 140, IF_VALUE_W = 34;
    private static final String[] IF_NAMES = {"Theme", "Blur Level", "Transparency Level", "Reduce Motion"};
    private static final String[] IF_DESC = {"Colour of menus and panels", "Background blur behind menus",
            "How see-through menu panels are", "Skip menu animations"};
    private final Spring[] ifHover = {Spring.smooth(0.0F), Spring.smooth(0.0F), Spring.smooth(0.0F), Spring.smooth(0.0F)};
    private final Spring ifThemeX = Spring.smooth(-1.0F);
    private final Spring ifMotion = Spring.smooth(-1.0F);
    /** 1 = blur slider, 2 = transparency slider, -1 = none. */
    private int ifDrag = -1;

    private int ifRight() { return contentX + contentW - 12; }
    private int ifSegX(int i) { return ifRight() - (UiPrefs.THEMES.length - i) * IF_SEG_W; }
    private int ifSliderX() { return ifRight() - IF_VALUE_W - IF_SLIDER_W; }

    private void drawInterface(GuiGraphics g, int mx, int my, float dt, float a) {
        for (int i = 0; i < IF_ROWS; i++) {
            int y = keyRowY(i);
            float hv = clamp01(ifHover[i].target(inBox(mx, my, contentX, y, contentW, KEY_ROW_H) ? 1.0F : 0.0F).update(dt));
            Draw.glass(g, contentX, y, contentW, KEY_ROW_H, 12, Draw.mix(0x14FFFFFF, 0x22FFFFFF, hv), 3.0F, a);
            text(g, IF_NAMES[i], contentX + 12, y + 9, 0xFFFFFF, a);
            text(g, IF_DESC[i], contentX + 12, y + 22, 0x8A8796, a);

            int cy = y + KEY_ROW_H / 2;
            if (i == 0) {
                int h = 20, sy = cy - h / 2, sx = ifSegX(0), sw = IF_SEG_W * UiPrefs.THEMES.length;
                Draw.pill(g, sx, sy, sw, h, argb(0x000000, 0.26F * a));
                Draw.roundRing(g, sx, sy, sw, h, h / 2.0F, 1, argb(0xFFFFFF, 0.10F * a), argb(0xFFFFFF, 0.04F * a));
                int sel = UiPrefs.theme();
                if (ifThemeX.get() < 0.0F) ifThemeX.snap(ifSegX(sel));
                float tx = ifThemeX.target(ifSegX(sel)).update(dt);
                Draw.glass(g, tx + 2, sy + 2, IF_SEG_W - 4, h - 4, (h - 4) / 2.0F, 0x34FFFFFF, 2.0F, a);
                for (int t = 0; t < UiPrefs.THEMES.length; t++) {
                    boolean hov = inBox(mx, my, ifSegX(t), sy, IF_SEG_W, h);
                    int col = t == sel ? 0xFFFFFF : hov ? 0xE8E5F0 : 0x9C98A8;
                    String n = UiPrefs.THEMES[t];
                    text(g, n, ifSegX(t) + (IF_SEG_W - Draw.width(n)) / 2.0F, sy + 6.5F, col, a);
                }
            } else if (i == 1 || i == 2) {
                int value = i == 1 ? Nelianoptions.uiBlurLevel : Nelianoptions.uiTransparencyLevel;
                float p = clamp01(value / (i == 1 ? 200.0F : 100.0F));
                int tx = ifSliderX();
                Draw.roundRect(g, tx, cy - 2, IF_SLIDER_W, 4, 2, argb(0xFFFFFF, 0.14F * a));
                if (p > 0.0F) Draw.roundRect(g, tx, cy - 2, IF_SLIDER_W * p, 4, 2, argb(ACCENT, a));
                Draw.roundRect(g, tx + IF_SLIDER_W * p - 5, cy - 5, 10, 10, 5, argb(0xFFFFFF, a));
                String v = value + "%";
                text(g, v, ifRight() - Draw.width(v), cy - 4, 0xD8D4E2, a);
            } else {
                boolean on = Nelianoptions.uiReduceMotion;
                if (ifMotion.get() < -0.5F) ifMotion.snap(on ? 1.0F : 0.0F);
                float tg = clamp01(ifMotion.target(on ? 1.0F : 0.0F).update(dt));
                float tw = 28, th = 16, tx = ifRight() - tw, ty = cy - th / 2;
                Draw.pill(g, tx, ty, tw, th, Draw.alpha(Draw.mix(0xFF2C2A36, 0xFF000000 | ACCENT, tg), a));
                Draw.roundRing(g, tx, ty, tw, th, th / 2, 1, argb(0xFFFFFF, 0.10F * a), argb(0xFFFFFF, 0.04F * a));
                float knob = th - 4;
                Draw.roundRect(g, tx + 2 + (tw - 4 - knob) * tg, ty + 2, knob, knob, knob / 2, argb(0xFFFFFF, a));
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
                    if (inBox(mx, my, ifSegX(t), cy - 10, IF_SEG_W, 20) && UiPrefs.theme() != t) {
                        click();
                        Nelianoptions.uiTheme = UiPrefs.THEMES[t];
                        Nelianoptions.save();
                    }
                }
            } else if (i == 1 || i == 2) {
                if (inBox(mx, my, ifSliderX() - 6, cy - 8, IF_SLIDER_W + 12, 16)) {
                    ifDrag = i;
                    ifSlide(mx);
                }
            } else {
                click();
                Nelianoptions.uiReduceMotion = !Nelianoptions.uiReduceMotion;
                Nelianoptions.save();
            }
            return;
        }
    }

    private void ifSlide(double mx) {
        float p = clamp01((float) (mx - ifSliderX()) / IF_SLIDER_W);
        if (ifDrag == 1) Nelianoptions.uiBlurLevel = Math.round(p * 200.0F / 5.0F) * 5;
        else if (ifDrag == 2) Nelianoptions.uiTransparencyLevel = Math.round(p * 100.0F / 5.0F) * 5;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (ifDrag > 0) {
            ifSlide(event.x());
            return true;
        }
        if (pageOpen() && pendingAction == null) return page.mouseDragged(page.toPage(event), dx / page.hostScale(), dy / page.hostScale());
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
        restartFilteredCardAnimations();
    }
}

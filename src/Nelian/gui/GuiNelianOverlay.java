package client.Nelian.gui;

import net.minecraft.client.Minecraft;
import client.Nelian.Nelianoptions;
import client.Nelian.Render.ShaderRect;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Render.animation.Spring;
import client.Nelian.Render.glass.GlassStyle;
import client.Nelian.Render.glass.Glyphs;
import client.Nelian.Render.glass.LiquidGlass;
import client.Nelian.mods.Fullbright;
import client.Nelian.mods.core.ModCategory;
import client.Nelian.mods.core.ModManager;
import client.Nelian.mods.core.NelianMod;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mod menu (right shift in game, "Mods" on the main menu). Liquid glass window with a sidebar,
 * a sliding segmented filter, search and a responsive grid of mod cards with iOS-style toggles.
 */
public class GuiNelianOverlay extends GuiScreen {

	public static boolean hitboxesEnabled = false;
	public static boolean crosshairEnabled = false;
	public static boolean nametagsEnabled = true;
	public static boolean fpsEnabled = true;
	public static boolean cpsEnabled = false;
	public static boolean freelookEnabled = false;
	public static boolean cameraModsEnabled = false;
	public static boolean keystrokesEnabled = false;
	public static boolean BetterZoomEnabled = true;
	public static boolean nelianFontEnabled = true;
	public static boolean autoGGEnabled = false;
	public static boolean capeFizikEnabled = true;
	public static boolean chatBackgroundWhenClosed = true;
	public static boolean betterChatEnabled = true;
	public static boolean betterHandEnabled = false;
	public static boolean fullbrightEnabled = false;

	private static final int MAX_W = NelianInterface.screenwidth;
	private static final int MAX_H = NelianInterface.screenheight;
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
	private static final int ACCENT_2 = 0x4FB8FF;
	private static final int DANGER = 0xFF5A6E;
	private static final ResourceLocation CLICK = new ResourceLocation("gui.button.press");

	private static final Map<Integer, String> disabledModCards = new HashMap<>();

	private static class CardState {
		float animatedY;
		float appear = 1.0F;
		float animationDelay;
		boolean animationStarted;
		final Spring hover = Spring.smooth(0.0F);
		final Spring press = Spring.smooth(0.0F);
		final Spring toggle = Spring.smooth(-1.0F);
		final Spring gear = Spring.smooth(0.0F);
	}

	private final Map<NelianMod, CardState> cardStates = new HashMap<>();
	private float scrollY = 0f;
	private float targetScrollY = 0f;
	private float maxScroll = 0f;
	private boolean closing = false;
	private final Animation openCloseAnimation = new Animation(Easing.EASE_OUT_CUBIC, 200L);
	private final Animation backgroundAnimation = new Animation(Easing.EASE_OUT_CUBIC, 200L);

	private NelianMod hoveredMod = null;
	private int hoveredSettingsIndex = -1;
	private static final int allfilter = 0, hudfilter = 1, visualfilter = 2, worldfilter = 3, miscfilter = 4;
	private int selectedFilter = allfilter;
	/** Tab ids are also the sidebar positions. */
	private static final int TAB_MODS = 0, TAB_OPTIMIZATIONS = 1, TAB_KEYS = 2, TAB_CAMERA = 3, TAB_NETWORK = 4, TAB_INTERFACE = 6;
	private static final int NAV_HUD = 5, NAV_INTERFACE = 6, NAV_CLOSE = 7;
	private static final int KEY_ROW_H = 40;

	/** Key Shortcuts tab: rebindable Nelian keys (KeyBindings in GameSettings, saved in options.txt). */
	private static final class Shortcut {
		final String name, description;
		final net.minecraft.client.settings.KeyBinding binding;
		final Spring hover = Spring.smooth(0.0F);
		final Spring listen = Spring.smooth(0.0F);
		Shortcut(String name, String description, net.minecraft.client.settings.KeyBinding binding) {
			this.name = name;
			this.description = description;
			this.binding = binding;
		}
	}
	private final List<Shortcut> shortcuts = new ArrayList<>();
	/** Row waiting for a key, or -1. */
	private int capturing = -1;
	/** The key just bound stays held for a moment: the in-game toggle must not see it as a press. */
	private static net.minecraft.client.settings.KeyBinding heldAfterBind;
	/** Sidebar tab, kept across reopenings. */
	private static int tab = TAB_MODS;
	private boolean searchFocused;
	private String searchQuery = "";
	public final boolean inGame;
	private long lastFrameNanos = 0L;
	private long openedAt = -1L;

	// layout (recomputed every frame and before clicks)
	private int panelX, panelY, panelW, panelH;
	private int contentX, contentW, listY, listH, columns, cardW;

	// animated chrome
	private final Spring segX = Spring.smooth(-1.0F);
	private final Spring segW = Spring.smooth(0.0F);
	private final Spring navY = Spring.smooth(-1.0F);
	private final Spring navA = Spring.smooth(0.0F);
	private final Spring activeNavY = Spring.smooth(-1.0F);
	private final Spring searchFocus = Spring.smooth(0.0F);
	private final Spring searchHover = Spring.smooth(0.0F);
	private final Spring scrollbarA = Spring.smooth(0.0F);

	private final GlassStyle windowStyle = GlassStyle.panel().tint(0x700A0910).shadow(22.0F).refraction(8.0F).edge(14.0F);
	private final GlassStyle sideStyle = GlassStyle.panel().tint(0x38000000).shadow(0.0F).refraction(4.0F).edge(8.0F).rim(0.6F);
	private final GlassStyle cardStyle = GlassStyle.control();
	private final GlassStyle chipStyle = GlassStyle.control();
	private final GlassStyle tipStyle = GlassStyle.panel().tint(0xB0100E18).shadow(10.0F).refraction(3.0F).edge(6.0F);

	public float bgProgress = (float) this.backgroundAnimation.getValue();

	public GuiNelianOverlay() {
		this(false);
	}

	public GuiNelianOverlay(boolean inGame) {
		this.inGame = inGame;
		syncFromOptions();
		updateforcedisabledmods();
		LegacyMods.ensureRegistered();
		betterChatEnabled = Nelianoptions.betterChatEnabled;
		chatBackgroundWhenClosed = Nelianoptions.chatBackgroundWhenClosed;
		restartFilteredCardAnimations();
		net.minecraft.client.settings.GameSettings gs = Minecraft.getMinecraft().gameSettings;
		shortcuts.add(new Shortcut("Mod Menu", "Opens this menu in game.", gs.keyBindModMenu));
		shortcuts.add(new Shortcut("Freelook", "Hold to look around without turning.", gs.keyBindFreelook));
	}

	/** Mod menu key just bound and still held: closing would be a surprise. Cleared on release. */
	private static boolean heldAfterBindActive() {
		if (heldAfterBind == null) return false;
		if (net.minecraft.client.settings.GameSettings.isKeyDown(heldAfterBind)) return true;
		heldAfterBind = null;
		return false;
	}

	/** True while the menu waits for a new key (the mod menu key must not close it then). */
	public static boolean isCapturingKey() {
		GuiScreen screen = Minecraft.getMinecraft().currentScreen;
		boolean held = heldAfterBindActive();
		return held || (screen instanceof GuiNelianOverlay && ((GuiNelianOverlay) screen).capturing >= 0);
	}

	public static void disableModCard(int modIndex, String reason) { disabledModCards.put(modIndex, reason); }
	public static void enableModCard(int modIndex) { disabledModCards.remove(modIndex); }
	public static boolean isModCardDisabled(int modIndex) { return disabledModCards.containsKey(modIndex); }
	public static String getDisabledReason(int modIndex) { return disabledModCards.get(modIndex); }

	private CardState state(NelianMod mod) {
		CardState s = cardStates.get(mod);
		if (s == null) {
			s = new CardState();
			cardStates.put(mod, s);
		}
		return s;
	}

	private boolean isDisabled(NelianMod mod) {
		return disabledModCards.containsKey(mod.getId()) || mod.getDisabledReason() != null;
	}

	private String disabledReasonOf(NelianMod mod) {
		String reason = disabledModCards.get(mod.getId());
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

	private static boolean inBox(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}

	private void text(String s, float x, float y, int rgb, float a) {
		if (a <= 0.02F) return;
		mc.fontRendererObj.drawString(s, x, y, argb(rgb, a), false);
	}

	// ---------------------------------------------------------------------------- layout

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
		if (tab == TAB_INTERFACE && !isSearching()) {
			maxScroll = Math.max(0, IF_ROWS * (KEY_ROW_H + GRID_GAP) - GRID_GAP - listH);
			targetScrollY = Math.min(targetScrollY, maxScroll);
			scrollY = Math.min(scrollY, maxScroll);
			return;
		}
		if (tab == TAB_KEYS && !isSearching()) {
			maxScroll = Math.max(0, shortcuts.size() * (KEY_ROW_H + GRID_GAP) - GRID_GAP - listH);
			targetScrollY = Math.min(targetScrollY, maxScroll);
			scrollY = Math.min(scrollY, maxScroll);
			return;
		}
		int totalRows = (int) Math.ceil(getFilteredMods().size() / (double) columns);
		int totalContentHeight = totalRows * (CARD_H + GRID_GAP) - GRID_GAP;
		maxScroll = Math.max(0, totalContentHeight - listH);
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

	// getFilteredMods() is asked several times per frame (layout, scroll, header text, clicks);
	// the result only changes with the tab, the filter, the search text or the mod list.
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
		List<NelianMod> filtered = new ArrayList<>();
		String query = searchQuery.trim().toLowerCase(java.util.Locale.ROOT);
		// a search looks through every tab; the tab and the segmented filter apply only without one
		boolean searching = !query.isEmpty();
		for (NelianMod mod : ModManager.all()) {
			if (!searching && tabOf(mod) != tab) continue;
			if (!searching && tab == TAB_MODS) {
				boolean hud = mod.category == ModCategory.HUD;
				boolean visual = mod.category == ModCategory.VISUALS;
				boolean world = mod.category == ModCategory.WORLD;
				if (selectedFilter == hudfilter && !hud) continue;
				if (selectedFilter == visualfilter && !visual) continue;
				if (selectedFilter == worldfilter && !world) continue;
				if (selectedFilter == miscfilter && (hud || visual || world)) continue;
			}
			if (!query.isEmpty() && !mod.name.toLowerCase(java.util.Locale.ROOT).contains(query)
					&& !mod.description.toLowerCase(java.util.Locale.ROOT).contains(query)) continue;
			filtered.add(mod);
		}
		return filtered;
	}

	private static int tabOf(NelianMod mod) {
		if (mod.category == ModCategory.OPTIMIZATION) return TAB_OPTIMIZATIONS;
		if (mod.category == ModCategory.CAMERA) return TAB_CAMERA;
		if (mod.category == ModCategory.NETWORK) return TAB_NETWORK;
		return TAB_MODS;
	}

	private static String categoryLabel(ModCategory category) {
		switch (category) {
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

	private int segW(int i) { return mc.fontRendererObj.getStringWidth(FILTERS[i]) + 20; }

	private int segStartX() { return searchX() - 8 - segmentTotalW(); }

	private int segItemX(int i) {
		int x = segStartX() + 2;
		for (int k = 0; k < i; k++) x += segW(k);
		return x;
	}

	private int searchW() { return Math.max(70, Math.min(SEARCH_W, contentW - segmentTotalW() - 70)); }
	private int searchX() { return contentX + contentW - searchW(); }

	private boolean isMouseInsideSearch(int mouseX, int mouseY) {
		return inBox(mouseX, mouseY, searchX(), headerY(), searchW(), ROW_H);
	}

	private int getChipAt(int mouseX, int mouseY) {
		for (int i = allfilter; i <= miscfilter; i++) {
			if (inBox(mouseX, mouseY, segItemX(i), headerY() + 2, segW(i), ROW_H - 4)) return i;
		}
		return -1;
	}

	private int navX() { return panelX + 16; }
	private int navW() { return SIDEBAR_W - 12; }
	private int modsItemY() { return panelY + 46; }
	private int optimizationsItemY() { return modsItemY() + ITEM_H + 4; }
	private int keysItemY() { return optimizationsItemY() + ITEM_H + 4; }
	private int cameraItemY() { return keysItemY() + ITEM_H + 4; }
	private int networkItemY() { return cameraItemY() + ITEM_H + 4; }
	private int hudItemY() { return networkItemY() + ITEM_H + 4; }
	private int interfaceItemY() { return hudItemY() + ITEM_H + 4; }
	/** The segmented filter only applies to the Mods tab and needs room next to the search field. */
	private boolean showFilter() { return !pageOpen() && tab == TAB_MODS && !isSearching() && segStartX() > contentX + 70; }
	private boolean isSearching() { return !searchQuery.trim().isEmpty(); }

	// tab change: the old content fades out, then the new one fades in
	private static final long TAB_FADE_OUT = 110L, TAB_FADE_IN = 170L;
	private int pendingTab = -1;
	private Runnable pendingAction;
	private long tabSwitchAt, tabShownAt;
	/** Mod settings page shown in the content area instead of a separate screen. */
	private GuiSettingGrid page;
	/** Hand-written settings page (own preview) shown in the content area, scaled to fit. */
	private FittedScreen custom;
	private String customTitle = "";

	private boolean pageOpen() { return page != null || custom != null; }

	private String pageTitle() { return page != null ? page.getTitle() : customTitle; }

	private void dropCustom() {
		if (custom != null) {
			custom.onGuiClosed(); // saves its options
			custom = null;
		}
	}

	private void selectTab(int newTab) {
		if (!pageOpen() && (pendingTab >= 0 ? pendingTab : tab) == newTab && !isSearching()) return;
		pendingTab = newTab;
		switchContent(() -> { page = null; dropCustom(); pageSearch = ""; applyTab(newTab); });
	}

	/** Fades the current content out, runs {@code action}, then fades the new content in. */
	private void switchContent(Runnable action) {
		if (UiPrefs.reduceMotion()) {
			pendingAction = null;
			action.run();
			pendingTab = -1;
			return;
		}
		pendingAction = action;
		tabSwitchAt = System.currentTimeMillis();
	}

	/** Runs a pending content change once the old content has faded out. */
	private void updateTabSwitch() {
		if (pendingAction != null && System.currentTimeMillis() - tabSwitchAt >= TAB_FADE_OUT) {
			Runnable r = pendingAction;
			pendingAction = null;
			r.run();
			pendingTab = -1;
			tabShownAt = System.currentTimeMillis();
		}
	}

	/** Search text set aside while a settings page opened from the results is shown. */
	private String pageSearch = "";

	private void openPage(GuiSettingGrid grid) {
		grid.setWorldAndResolution(mc, this.width, this.height);
		switchContent(() -> {
			pageSearch = searchQuery;
			searchQuery = "";
			searchFocused = false;
			page = grid;
		});
	}

	private void openCustom(FittedScreen screen, String title) {
		screen.hostAttach(mc, this::closePage);
		switchContent(() -> {
			pageSearch = searchQuery;
			searchQuery = "";
			searchFocused = false;
			page = null;
			dropCustom();
			custom = screen;
			customTitle = title;
		});
	}

	private void closePage() {
		if (!pageOpen() || pendingAction != null) return;
		switchContent(() -> {
			page = null;
			dropCustom();
			// back to the search results the page was opened from
			searchQuery = pageSearch;
			pageSearch = "";
			scrollY = targetScrollY = 0.0F;
			calculateMaxScroll();
			restartFilteredCardAnimations();
		});
	}

	private int pageBackX() { return contentX; }
	private int pageBackY() { return headerY() + 1; }
	private static final int PAGE_BACK = 18;

	/** Opacity of the content area (header + list) during a tab change. */
	private float contentAlpha() {
		if (UiPrefs.reduceMotion()) return 1.0F;
		long now = System.currentTimeMillis();
		if (pendingAction != null) return 1.0F - clamp01((now - tabSwitchAt) / (float) TAB_FADE_OUT);
		float t = clamp01((now - tabShownAt) / (float) TAB_FADE_IN);
		return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
	}

	private void applyTab(int newTab) {
		tab = newTab;
		capturing = -1;
		searchQuery = ""; // picking a tab ends an all-tabs search
		scrollY = targetScrollY = 0.0F;
		calculateMaxScroll();
		restartFilteredCardAnimations();
	}
	private int closeItemY() { return panelY + panelH - 16 - ITEM_H; }

	public void startClosing() {
		if (!inGame) {
			this.mc.displayGuiScreen(new GuiMainMenu());
		} else {
			this.closing = true;
			this.hoveredMod = null;
			this.hoveredSettingsIndex = -1;
		}
	}

	@Override
	public void initGui() {
		super.initGui();
		Keyboard.enableRepeatEvents(true);
		layout();
		calculateMaxScroll();
	}

	@Override
	public void onGuiClosed() {
		dropCustom();
		Keyboard.enableRepeatEvents(false);
		super.onGuiClosed();
	}

	// --------------------------------------------------------------------------- drawing

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		float dt = frameDelta();
		if (openedAt < 0L) openedAt = System.currentTimeMillis();
		Fullbright.tick();
		if (Fullbright.isShaderActive() && Fullbright.enabled) {
			Fullbright.setEnabled(false);
			fullbrightEnabled = false;
			Nelianoptions.fullbrightEnabled = false;
			Nelianoptions.save();
		}
		this.openCloseAnimation.setEasing(this.closing ? Easing.EASE_IN_QUAD : Easing.EASE_OUT_CUBIC);
		this.openCloseAnimation.setDuration(this.closing ? 140L : 220L);
		this.openCloseAnimation.animateTo(this.closing ? 0.0F : 1.0F);
		float open = (float) this.openCloseAnimation.getValue();
		this.backgroundAnimation.setEasing(Easing.EASE_OUT_CUBIC);
		this.backgroundAnimation.setDuration(this.closing ? 160L : 260L);
		this.backgroundAnimation.animateTo(this.closing ? 0.0F : 1.0F);
		float bg = clamp01((float) this.backgroundAnimation.getValue());
		this.bgProgress = bg;
		if (this.closing && bg <= 0.01F) {
			this.mc.displayGuiScreen(null);
			return;
		}

		layout();
		calculateMaxScroll();

		// backdrop
		if (this.mc.theWorld == null) {
			GlobalMenuBackground.get().render(this, this.width, this.height);
		} else if (BlurManager.isEnabled() && bg > 0.01F) {
			BlurManager.drawblur(BlurManager.radious * bg);
		}
		this.drawGradientRect(0, 0, this.width, this.height, argb(0x05040A, 0.30F * bg), argb(0x05040A, 0.55F * bg));
		LiquidGlass.captureBackdrop();

		boolean live = !closing && open > 0.9F;
		int mx = live ? mouseX : -10000;
		int my = live ? mouseY : -10000;

		float scale = 0.98F + 0.02F * open;
		GlStateManager.pushMatrix();
		GlStateManager.translate(this.width / 2.0F, this.height / 2.0F + (1.0F - open) * 4.0F, 0.0F);
		GlStateManager.scale(scale, scale, 1.0F);
		GlStateManager.translate(-this.width / 2.0F, -this.height / 2.0F, 0.0F);

		windowStyle.alpha(bg).glow(0).noHover();
		LiquidGlass.draw(panelX, panelY, panelW, panelH, 18, windowStyle);
		LiquidGlass.captureBackdrop();

		updateTabSwitch();
		if (pageOpen() && isSearching() && pendingAction == null) { page = null; dropCustom(); pageSearch = ""; } // typing a new search leaves the page
		drawSidebar(mx, my, dt, bg);
		float ca = bg * contentAlpha();
		drawHeader(mx, my, dt, ca);

		scrollY += (targetScrollY - scrollY) * smooth(14.0F, dt);
		enableScissor(contentX - 6, listY - 2, contentW + 12, listH + 4);
		hoveredMod = null;
		hoveredSettingsIndex = -1;
		boolean mouseInList = inBox(mx, my, contentX, listY, contentW, listH);
		boolean pageShown = pageOpen();
		boolean keysTab = !pageShown && tab == TAB_KEYS && !isSearching();
		boolean interfaceTab = !pageShown && tab == TAB_INTERFACE && !isSearching();
		List<NelianMod> visibleMods = keysTab || interfaceTab || pageShown ? new ArrayList<NelianMod>() : getFilteredMods();
		if (keysTab) drawShortcuts(mx, my, dt, ca);
		if (interfaceTab) drawInterface(mx, my, dt, ca);
		if (page != null) {
			page.embed(contentX, listY, contentW, listH, this::closePage);
			page.drawEmbedded(live ? mouseX : -10000, live ? mouseY : -10000, ca);
		} else if (custom != null) {
			// the page draws with its own colours: fade it as one layer
			GL11.glDisable(GL11.GL_SCISSOR_TEST);
			boolean layer = ca < 0.999F && HudFade.beginLayer(ca);
			if (layer || ca > 0.5F) {
				custom.hostDraw(contentX, listY, contentW, listH, live ? mouseX : -10000, live ? mouseY : -10000, partialTicks);
			}
			if (layer) HudFade.endLayer();
		}
		for (int i = 0; i < visibleMods.size(); i++) {
			NelianMod mod = visibleMods.get(i);
			CardState cs = state(mod);
			int col = i % columns;
			int row = i / columns;
			int cardX = contentX + col * (cardW + GRID_GAP);
			int targetCardY = listY + row * (CARD_H + GRID_GAP) - (int) scrollY;
			if (!cs.animationStarted) {
				cs.animatedY = targetCardY + 14;
				cs.animationStarted = true;
			}
			if (cs.animationDelay > 0.0F) cs.animationDelay -= dt;
			else {
				cs.appear += (1.0F - cs.appear) * smooth(14.0F, dt);
				cs.animatedY += (targetCardY - cs.animatedY) * smooth(18.0F, dt);
			}
			if (cs.appear > 0.995F) cs.appear = 1.0F;
			if (Math.abs(targetCardY - cs.animatedY) < 0.3F) cs.animatedY = targetCardY;
			float cardY = cs.animatedY;

			boolean hovNow = mouseInList && inBox(mx, my, cardX, Math.round(cardY), cardW, CARD_H);
			cs.hover.target(hovNow ? 1.0F : 0.0F).update(dt);
			cs.press.update(dt);
			if (hovNow) hoveredMod = mod;

			if (cardY + CARD_H >= listY - 12 && cardY <= listY + listH + 12) {
				drawModCard(mod, cs, cardX, cardY, mx, my, i, dt, ca);
			}
		}
		if (visibleMods.isEmpty() && !keysTab && !interfaceTab && !pageShown) drawEmptyState(contentX, listY, contentW, listH, ca);
		disableScissor();

		// edge fades so cards melt into the glass while scrolling
		if (scrollY > 1.0F && !pageShown) this.drawGradientRect(contentX - 6, listY - 2, contentX + contentW + 6, listY + 8, argb(0x0A0910, 0.35F * bg), 0);

		float sbA = scrollbarA.target(maxScroll > 0 ? (inBox(mx, my, contentX, listY, contentW + 14, listH) ? 1.0F : 0.45F) : 0.0F).update(dt);
		if (maxScroll > 0 && sbA > 0.01F && !pageShown) {
			float viewH = listH;
			float thumbH = Math.max(22f, viewH * viewH / (viewH + maxScroll));
			float thumbY = listY + (scrollY / maxScroll) * (viewH - thumbH);
			float sx = contentX + contentW + 6;
			ShaderRect.draw(sx, listY, 3, viewH, 1.5f, 1.5f, argb(0xFFFFFF, 0.06F * sbA * bg), argb(0xFFFFFF, 0.06F * sbA * bg), 0, 0, 0f);
			ShaderRect.draw(sx, thumbY, 3, thumbH, 1.5f, 1.5f, argb(0xC8B8FF, 0.85F * sbA * bg), argb(ACCENT, 0.85F * sbA * bg), 0, 0, 0f);
		}

		if (hoveredMod != null && live) {
			if (isDisabled(hoveredMod) && disabledReasonOf(hoveredMod) != null) {
				drawTooltip("§c" + hoveredMod.name, disabledReasonOf(hoveredMod), mouseX, mouseY);
			} else if (hoveredSettingsIndex == -1 && hoveredMod.description != null) {
				drawTooltip(hoveredMod.name, hoveredMod.description, mouseX, mouseY);
			}
		}

		super.drawScreen(mouseX, mouseY, partialTicks);
		GlStateManager.popMatrix();
	}

	private void drawSidebar(int mx, int my, float dt, float a) {
		int sx = panelX + 10, sy = panelY + 10, sw = SIDEBAR_W, sh = panelH - 20;
		// no separate sidebar panel: a thin divider between the navigation and the content
		ShaderRect.draw(sx + sw + 4, sy + 6, 1, sh - 12, 0.5F, 0.5F, argb(0xFFFFFF, 0.07F * a), argb(0xFFFFFF, 0.07F * a), 0, 0, 0F);

		// brand
		GlStateManager.pushMatrix();
		GlStateManager.translate(sx + 12, sy + 12, 0.0F);
		GlStateManager.scale(1.5F, 1.5F, 1.0F);
		mc.fontRendererObj.drawString("Nelian", 0, 0, argb(0xFFFFFF, a), false);
		GlStateManager.popMatrix();

		int ix = navX(), iw = navW();
		int[] ys = { modsItemY(), optimizationsItemY(), keysItemY(), cameraItemY(), networkItemY(), hudItemY(), interfaceItemY(), closeItemY() };
		int active = pendingTab >= 0 ? pendingTab : tab;
		int hovered = -1;
		for (int i = 0; i < ys.length; i++) if (inBox(mx, my, ix, ys[i], iw, ITEM_H)) hovered = i;

		// active item: accent glass pill, sliding between the two tabs
		if (activeNavY.get() < 0.0F) activeNavY.snap(ys[active]);
		float ay = activeNavY.target(ys[active]).update(dt);
		LiquidGlass.draw(ix, ay, iw, ITEM_H, 8,
				chipStyle.alpha(a).tint(0x2EFFFFFF).glow(0).shadow(3.0F).hover(hovered == active ? 0.5F : 0.0F, mx, my));

		// hover pill slides between items (CSS "magic line")
		boolean hoverOther = hovered >= 0 && hovered != active;
		if (hoverOther) {
			if (navY.get() < 0.0F) navY.snap(ys[hovered]);
			navY.target(ys[hovered]);
		}
		navY.update(dt);
		float na = navA.target(hoverOther ? 1.0F : 0.0F).update(dt);
		if (na > 0.01F && navY.get() >= 0.0F) {
			boolean danger = Math.abs(navY.get() - ys[NAV_CLOSE]) < ITEM_H;
			ShaderRect.draw(ix, navY.get(), iw, ITEM_H, 8, 8, argb(danger ? DANGER : 0xFFFFFF, (danger ? 0.16F : 0.08F) * na * a),
					argb(danger ? DANGER : 0xFFFFFF, (danger ? 0.12F : 0.05F) * na * a), argb(0xFFFFFF, 0.12F * na * a), 1.0F, 0.0F);
		}

		String[] labels = { "Mods", "Optimizations", "Key Shortcuts", "Camera", "Network", "Edit HUD", "Interface", "Close" };
		for (int i = 0; i < labels.length; i++) {
			boolean act = i == active, hov = hovered == i;
			int col = act ? 0xFFFFFF : (hov ? (i == NAV_CLOSE ? 0xFF8090 : 0xF0EEF5) : 0xA6A2B0);
			float cy = ys[i] + ITEM_H / 2.0F;
			if (i == TAB_MODS) Glyphs.grid(ix + 13, cy, 9, argb(col, a));
			else if (i == TAB_OPTIMIZATIONS) Glyphs.sliders(ix + 13, cy, 10, argb(col, a));
			else if (i == TAB_KEYS) Glyphs.keyboard(ix + 13, cy, 10, argb(col, a));
			else if (i == TAB_CAMERA) Glyphs.camera(ix + 13, cy, 10, argb(col, a));
			else if (i == TAB_NETWORK) Glyphs.globe(ix + 13, cy, 10, argb(col, a));
			else if (i == NAV_HUD) Glyphs.layout(ix + 13, cy, 10, argb(col, a));
			else if (i == NAV_INTERFACE) Glyphs.gear(ix + 13, cy, 10, argb(col, a));
			else Glyphs.close(ix + 13, cy, 9, argb(col, a));
			GlStateManager.enableBlend();
			text(labels[i], ix + 25 + (hov && !act ? 1.5F : 0.0F), ys[i] + (ITEM_H - 8) / 2.0F + 0.5F, col, a);
		}

		// enabled counter
		int enabled = 0, total = 0;
		for (NelianMod m : ModManager.all()) { total++; if (m.isEnabled() && !isDisabled(m)) enabled++; }
		String c = enabled + " / " + total + " enabled";
		// small windows: skip the count rather than draw it over "Edit HUD"
		if (closeItemY() - 16 >= interfaceItemY() + ITEM_H + 2) text(c, ix + 4, closeItemY() - 16, 0x77738A, a);
	}

	private void drawHeader(int mx, int my, float dt, float a) {
		int hy = headerY();
		FontRenderer fr = mc.fontRendererObj;
		int hx = contentX;
		if (pageOpen()) {
			boolean bh = inBox(mx, my, pageBackX(), pageBackY(), PAGE_BACK, PAGE_BACK);
			ShaderRect.draw(pageBackX(), pageBackY(), PAGE_BACK, PAGE_BACK, PAGE_BACK / 2.0F, PAGE_BACK / 2.0F,
					argb(0xFFFFFF, (bh ? 0.16F : 0.08F) * a), argb(0xFFFFFF, (bh ? 0.12F : 0.06F) * a), 0, 0, 0F);
			Glyphs.chevronLeft(pageBackX() + PAGE_BACK / 2.0F - 1.0F, pageBackY() + PAGE_BACK / 2.0F, 7.5F, argb(bh ? 0xFFFFFF : 0xC4C2CE, a));
			GlStateManager.enableBlend();
			GlStateManager.enableTexture2D();
			hx += PAGE_BACK + 8;
		}
		GlStateManager.pushMatrix();
		GlStateManager.translate(hx, hy + 1, 0.0F);
		GlStateManager.scale(1.5F, 1.5F, 1.0F);
		String heading = pageOpen() ? pageTitle() : isSearching() ? "Search" : tab == TAB_OPTIMIZATIONS ? "Optimizations" : tab == TAB_KEYS ? "Key Shortcuts" : tab == TAB_CAMERA ? "Camera"
				: tab == TAB_NETWORK ? "Network" : tab == TAB_INTERFACE ? "Interface"
				: (FILTERS[selectedFilter].equals("All") ? "Mods" : FILTERS[selectedFilter]);
		fr.drawString(heading, 0, 0, argb(0xFFFFFF, a), false);
		GlStateManager.popMatrix();
		text(pageOpen() ? "Mod settings" : isSearching() ? getFilteredMods().size() + " results in all tabs"
				: tab == TAB_OPTIMIZATIONS ? "Nelian performance options"
				: tab == TAB_KEYS ? "Click a key to change it, Backspace clears it"
				: tab == TAB_CAMERA ? "View, zoom and mouse look"
				: tab == TAB_NETWORK ? "What Nelian shares with other players"
				: tab == TAB_INTERFACE ? "How Nelian menus look and move" : getFilteredMods().size() + " results",
				hx, hy + 15, 0x8A8796, a);

		// segmented control with a sliding liquid thumb
		int sx = segStartX(), sw = segmentTotalW();
		if (showFilter()) {
			ShaderRect.draw(sx, hy, sw, ROW_H, ROW_H / 2.0F, ROW_H / 2.0F, argb(0x000000, 0.28F * a), argb(0x000000, 0.22F * a), argb(0xFFFFFF, 0.10F * a), 1.0F, 0.0F);
			float tx = segItemX(selectedFilter), tw = segW(selectedFilter);
			if (segX.get() < 0.0F) { segX.snap(tx); segW.snap(tw); }
			float cx = segX.target(tx).update(dt), cw = segW.target(tw).update(dt);
			LiquidGlass.draw(cx, hy + 2, cw, ROW_H - 4, (ROW_H - 4) / 2.0F,
					chipStyle.alpha(a).tint(0x34FFFFFF).glow(0).shadow(3.0F).noHover());
			for (int f = 0; f < FILTERS.length; f++) {
				int ix = segItemX(f), iw = segW(f);
				boolean hov = inBox(mx, my, ix, hy + 2, iw, ROW_H - 4);
				float center = Math.abs((cx + cw / 2.0F) - (ix + iw / 2.0F));
				float onThumb = clamp01(1.0F - center / Math.max(1.0F, iw * 0.7F));
				int col = UiTheme.mix(hov ? 0xFFE8E5F0 : 0xFF9C98A8, 0xFFFFFFFF, onThumb);
				text(FILTERS[f], ix + (iw - fr.getStringWidth(FILTERS[f])) / 2.0F, hy + 7.5F, col, a);
			}
		}

		// search field
		int x = searchX(), w = searchW();
		boolean hov = isMouseInsideSearch(mx, my);
		float fh = searchHover.target(hov ? 1.0F : 0.0F).update(dt);
		float ff = searchFocus.target(searchFocused ? 1.0F : 0.0F).update(dt);
		LiquidGlass.draw(x, hy, w, ROW_H, ROW_H / 2.0F,
				chipStyle.alpha(a).tint(UiTheme.mix(0x30000000, 0x40100C20, ff)).glow(argb(0xFFFFFF, 0.12F * ff)).shadow(3.0F).hover(fh * 0.6F, mx, my));
		int iconCol = UiTheme.mix(0xFF8A8796, 0xFFC8B8FF, ff);
		Glyphs.search(x + 11, hy + ROW_H / 2.0F, 9, argb(iconCol, a));
		GlStateManager.enableBlend();
		String text = searchQuery.isEmpty() ? (searchFocused ? "Type to search..." : "Search") : searchQuery;
		String visible = fr.trimStringToWidth(text, w - 30);
		text(visible, x + 20, hy + 7.5F, searchQuery.isEmpty() ? 0x8A8796 : 0xF0EEF5, a);
		if (searchFocused && (System.currentTimeMillis() / 530L) % 2L == 0L) {
			int caretX = x + 20 + fr.getStringWidth(searchQuery.isEmpty() ? "" : visible);
			ShaderRect.draw(caretX, hy + 6, 1, 10, 0.5f, 0.5f, argb(0xC8B8FF, a), argb(0xC8B8FF, a), 0, 0, 0f);
		}
	}

	private void drawEmptyState(int x, int y, int w, int h, float a) {
		int cx = x + w / 2;
		int cy = y + h / 2 - 20;
		int size = 40;
		float bob = 0.0F;
		LiquidGlass.draw(cx - size / 2f, cy - size / 2f + bob, size, size, size / 2f,
				chipStyle.alpha(a).tint(0x20FFFFFF).glow(0).shadow(4.0F).noHover());
		Glyphs.search(cx, cy + bob, 18, argb(0xE8E0FF, a));
		GlStateManager.enableBlend();

		String title = "No mods found";
		text(title, cx - mc.fontRendererObj.getStringWidth(title) / 2f, cy + size / 2 + 12, 0xF0EEF5, a);
		String sub = searchQuery.trim().isEmpty()
				? "There is nothing in this category yet."
				: "Nothing matches \"" + mc.fontRendererObj.trimStringToWidth(searchQuery.trim(), 120) + "\".";
		text(sub, cx - mc.fontRendererObj.getStringWidth(sub) / 2f, cy + size / 2 + 25, 0x8A8796, a);
	}

	private void drawModCard(NelianMod mod, CardState cs, float x, float y, int mouseX, int mouseY,
							 int index, float dt, float parentAlpha) {
		boolean off = isDisabled(mod);
		boolean enabled = mod.isEnabled() && !off;
		float a = clamp01(cs.appear) * parentAlpha;
		if (a <= 0.01F) return;
		float hvRaw = cs.hover.get();
		float hv = clamp01(hvRaw);
		float pr = cs.press.get();
		if (cs.toggle.get() < -0.5F) cs.toggle.snap(enabled ? 1.0F : 0.0F);
		float tg = cs.toggle.target(enabled ? 1.0F : 0.0F).update(dt);
		float tgc = clamp01(tg);
		int w = cardW;

		float lift = off ? 0.0F : -1.0F * hvRaw;
		float scale = 0.98F + 0.02F * cs.appear - (off ? 0.0F : 0.02F * pr);
		float cx = x + w / 2.0F, cy = y + CARD_H / 2.0F;
		GlStateManager.pushMatrix();
		GlStateManager.translate(cx, cy + lift, 0.0F);
		GlStateManager.scale(scale, scale, 1.0F);
		GlStateManager.translate(-cx, -cy, 0.0F);

		int tint = off ? 0x30000000 : UiTheme.mix(0x14FFFFFF, 0x26FFFFFF, hv);
		tint = UiTheme.mix(tint, 0x283A2A80, tgc * 0.7F);
		cardStyle.alpha(a).tint(tint)
				.glow(off ? 0 : argb(ACCENT, 0.10F * tgc))
				.shadow(off ? 2.0F : 3.0F + 2.0F * hv)
				.hover(off ? 0.0F : hv, mouseX, mouseY - lift);
		LiquidGlass.draw(x, y, w, CARD_H, 12, cardStyle);

		// icon
		int iconS = 28;
		float ix = x + 10, iy = y + 10;
		float iconAlpha = (off ? 0.35F : (enabled ? 1.0F : 0.7F)) * a;
		ShaderRect.draw(ix - 1, iy - 1, iconS + 2, iconS + 2, 9, 9,
				argb(enabled ? ACCENT : 0x2A2833, (enabled ? 0.45F : 0.6F) * a), argb(enabled ? 0x5A3FC0 : 0x1E1C26, (enabled ? 0.45F : 0.6F) * a),
				argb(0xFFFFFF, 0.10F * a), 1.0F, 0.0F);
		if (!ModIcons.draw(mod.name, ix + 3, iy + 3, iconS - 6, iconAlpha)) {
			String letter = mod.name.isEmpty() ? "?" : mod.name.substring(0, 1).toUpperCase();
			GlStateManager.pushMatrix();
			GlStateManager.translate(ix + iconS / 2f, iy + iconS / 2f, 0f);
			GlStateManager.scale(1.6f, 1.6f, 1f);
			if (iconAlpha > 0.02F)
				mc.fontRendererObj.drawString(letter, -mc.fontRendererObj.getStringWidth(letter) / 2f,
						-mc.fontRendererObj.FONT_HEIGHT / 2f + 0.5f, argb(off ? 0x666666 : 0xFFFFFF, iconAlpha), false);
			GlStateManager.popMatrix();
		}

		// settings gear (rotates on hover)
		if (mod.hasSettings() && !off) {
			int gx = (int) (x + w - 21), gy = (int) (y + 7), gs = 14;
			boolean gh = inBox(mouseX, mouseY, gx, gy, gs, gs);
			if (gh) hoveredSettingsIndex = index;
			float g = cs.gear.target(gh ? 1.0F : 0.0F).update(dt);
			if (g > 0.01F) ShaderRect.draw(gx - 2, gy - 2, gs + 4, gs + 4, 6, 6, argb(0xFFFFFF, 0.14F * g * a), argb(0xFFFFFF, 0.10F * g * a), 0, 0, 0f);
			GlStateManager.pushMatrix();
			GlStateManager.translate(gx + gs / 2.0F, gy + gs / 2.0F, 0.0F);
			Glyphs.gear(0, 0, 10, argb(UiTheme.mix(0xFF8E8A9A, 0xFFFFFFFF, g), a));
			GlStateManager.popMatrix();
			GlStateManager.enableBlend();
		}

		// name + category
		String title = mc.fontRendererObj.trimStringToWidth(mod.name, w - 48);
		text(title, x + 10, y + CARD_H - 25, off ? 0x6A6872 : (enabled ? 0xFFFFFF : 0xD0CCD8), a);
		String cat = off ? "Unavailable" : categoryLabel(mod.category);
		text(cat, x + 10, y + CARD_H - 14, off ? 0xB05060 : 0x7E7A8C, a);

		// iOS toggle
		float tw = 22, th = 12;
		float tx = x + w - tw - 9, ty = y + CARD_H - th - 12;
		int trackA = UiTheme.mix(0xFF2C2A36, 0xFF000000 | ACCENT, tgc);
		int trackB = UiTheme.mix(0xFF23212C, 0xFF6A4FE0, tgc);
		if (off) { trackA = 0xFF1E1D24; trackB = 0xFF1A1920; }
		ShaderRect.draw(tx, ty, tw, th, th / 2, th / 2, argb(trackA, a), argb(trackB, a), argb(0xFFFFFF, 0.10F * a), 1.0F, 0.0F);
		float knob = th - 3;
		float kw = knob;
		float kx = tx + 1.5F + (tw - 3 - kw) * clamp01(tg);
		ShaderRect.draw(kx, ty + 1.5F, kw, knob, knob / 2, knob / 2, argb(off ? 0x55545C : 0xFFFFFF, a), argb(off ? 0x45444C : 0xE6E4EE, a), 0, 0, 1.0F * a);
		GlStateManager.popMatrix();
	}

	private void drawTooltip(String title, String body, int mx, int my) {
		List<String> lines = mc.fontRendererObj.listFormattedStringToWidth(body, 150);
		int tw = mc.fontRendererObj.getStringWidth(title);
		for (String l : lines) tw = Math.max(tw, mc.fontRendererObj.getStringWidth(l));
		int w = tw + 16;
		int h = 14 + 12 + lines.size() * 10;
		int tx = mx + 12, ty = my + 12;
		if (tx + w > this.width) tx = mx - w - 12;
		if (ty + h > this.height) ty = my - h - 12;
		LiquidGlass.draw(tx, ty, w, h, 8, tipStyle.glow(0).noHover());
		mc.fontRendererObj.drawString(title, tx + 8, ty + 7, 0xFFDCD0FF);
		for (int i = 0; i < lines.size(); i++) {
			mc.fontRendererObj.drawString(lines.get(i), tx + 8, ty + 21 + i * 10, 0xFFAAA5B5);
		}
	}

	// ----------------------------------------------------------------------- key shortcuts

	private static final int KEY_PILL_W = 84, KEY_RESET_W = 40;

	private int keyRowY(int i) { return listY + i * (KEY_ROW_H + GRID_GAP) - (int) scrollY; }
	private int keyPillX() { return contentX + contentW - 10 - KEY_PILL_W; }
	private int keyResetX() { return keyPillX() - 6 - KEY_RESET_W; }

	private static boolean isDefault(Shortcut sc) {
		return sc.binding.getKeyCode() == sc.binding.getKeyCodeDefault();
	}

	private void bindCaptured(int keyCode) {
		if (capturing < 0 || capturing >= shortcuts.size()) return;
		Shortcut sc = shortcuts.get(capturing);
		capturing = -1;
		setKey(sc, keyCode);
		heldAfterBind = keyCode != 0 ? sc.binding : null;
	}

	private void setKey(Shortcut sc, int keyCode) {
		mc.gameSettings.setOptionKeyBinding(sc.binding, keyCode);
		net.minecraft.client.settings.KeyBinding.resetKeyBindingArrayAndHash();
	}

	private static String keyName(int code) {
		return code == 0 ? "None" : net.minecraft.client.settings.GameSettings.getKeyDisplayString(code);
	}

	/** Another binding (vanilla or Nelian) on the same key, or null. */
	private String conflictOf(Shortcut sc) {
		int code = sc.binding.getKeyCode();
		if (code == 0) return null;
		for (net.minecraft.client.settings.KeyBinding kb : mc.gameSettings.keyBindings) {
			if (kb != sc.binding && kb.getKeyCode() == code) {
				return net.minecraft.client.resources.I18n.format(kb.getKeyDescription());
			}
		}
		return null;
	}

	private void drawShortcuts(int mx, int my, float dt, float a) {
		FontRenderer fr = mc.fontRendererObj;
		for (int i = 0; i < shortcuts.size(); i++) {
			Shortcut sc = shortcuts.get(i);
			int y = keyRowY(i);
			boolean rowHover = inBox(mx, my, contentX, y, contentW, KEY_ROW_H);
			float hv = clamp01(sc.hover.target(rowHover ? 1.0F : 0.0F).update(dt));
			float ls = clamp01(sc.listen.target(capturing == i ? 1.0F : 0.0F).update(dt));
			LiquidGlass.draw(contentX, y, contentW, KEY_ROW_H, 12,
					cardStyle.alpha(a).tint(UiTheme.mix(0x14FFFFFF, 0x22FFFFFF, hv)).glow(0).shadow(3.0F).hover(hv, mx, my));

			String conflict = conflictOf(sc);
			text(sc.name, contentX + 12, y + 9, 0xFFFFFF, a);
			if (conflict != null) text("Also used by " + conflict, contentX + 12, y + 22, 0xE0707E, a);
			else text(sc.description, contentX + 12, y + 22, 0x8A8796, a);

			// key pill
			int px = keyPillX(), py = y + (KEY_ROW_H - 20) / 2;
			boolean pillHover = inBox(mx, my, px, py, KEY_PILL_W, 20);
			int fillA = UiTheme.mix(pillHover ? 0x40FFFFFF : 0x2AFFFFFF, 0xC0000000 | ACCENT, ls);
			ShaderRect.draw(px, py, KEY_PILL_W, 20, 7, 7, argbMul(fillA, a), argbMul(fillA, a), argb(0xFFFFFF, 0.12F * a), 1.0F, 0.0F);
			String label = capturing == i ? "Press a key..." : keyName(sc.binding.getKeyCode());
			label = fr.trimStringToWidth(label, KEY_PILL_W - 10);
			int labelCol = capturing == i ? 0xFFFFFF : (sc.binding.getKeyCode() == 0 ? 0x8A8796 : (conflict != null ? 0xFF9AA4 : 0xF0EEF5));
			text(label, px + (KEY_PILL_W - fr.getStringWidth(label)) / 2.0F, py + 6.5F, labelCol, a);

			// reset to default
			if (!isDefault(sc) && capturing != i) {
				int rx = keyResetX();
				boolean rh = inBox(mx, my, rx, py, KEY_RESET_W, 20);
				if (rh) ShaderRect.draw(rx, py, KEY_RESET_W, 20, 7, 7, argb(0xFFFFFF, 0.10F * a), argb(0xFFFFFF, 0.08F * a), 0, 0, 0f);
				String r = "Reset";
				text(r, rx + (KEY_RESET_W - fr.getStringWidth(r)) / 2.0F, py + 6.5F, rh ? 0xFFFFFF : 0xA6A2B0, a);
			}
		}
	}

	// ------------------------------------------------------------------- interface tab

	private static final int IF_ROWS = 5;
	private static final int IF_SEG_W = 58, IF_SLIDER_W = 140, IF_VALUE_W = 34;
	private static final String[] IF_NAMES = { "Theme", "Blur Level", "Transparency Level", "Enable Glassmorphism", "Reduce Motion" };
	private static final String[] IF_DESC = { "Colour of menus and panels", "Background blur behind menus",
			"How see-through menu panels are", "Liquid glass panels with refraction", "Skip menu animations" };
	private final Spring[] ifHover = { Spring.smooth(0.0F), Spring.smooth(0.0F), Spring.smooth(0.0F), Spring.smooth(0.0F), Spring.smooth(0.0F) };
	private final Spring ifThemeX = Spring.smooth(-1.0F);
	private final Spring ifGlass = Spring.smooth(-1.0F);
	private final Spring ifMotion = Spring.smooth(-1.0F);
	private int ifDrag = -1; // 1 = blur, 2 = transparency

	private int ifRight() { return contentX + contentW - 12; }
	private int ifSegX(int i) { return ifRight() - (UiPrefs.THEMES.length - i) * IF_SEG_W; }
	private int ifSliderX() { return ifRight() - IF_VALUE_W - IF_SLIDER_W; }

	private void drawInterface(int mx, int my, float dt, float a) {
		FontRenderer fr = mc.fontRendererObj;
		for (int i = 0; i < IF_ROWS; i++) {
			int y = keyRowY(i);
			boolean rowHover = inBox(mx, my, contentX, y, contentW, KEY_ROW_H);
			float hv = clamp01(ifHover[i].target(rowHover ? 1.0F : 0.0F).update(dt));
			LiquidGlass.draw(contentX, y, contentW, KEY_ROW_H, 12,
					cardStyle.alpha(a).tint(UiTheme.mix(0x14FFFFFF, 0x22FFFFFF, hv)).glow(0).shadow(3.0F).hover(hv, mx, my));
			text(IF_NAMES[i], contentX + 12, y + 9, 0xFFFFFF, a);
			text(IF_DESC[i], contentX + 12, y + 22, 0x8A8796, a);

			int cy = y + KEY_ROW_H / 2;
			if (i == 0) {
				int h = 20, sy = cy - h / 2, sx = ifSegX(0), sw = IF_SEG_W * UiPrefs.THEMES.length;
				ShaderRect.draw(sx, sy, sw, h, h / 2.0F, h / 2.0F, argb(0x000000, 0.28F * a), argb(0x000000, 0.22F * a), argb(0xFFFFFF, 0.10F * a), 1.0F, 0.0F);
				int sel = UiPrefs.theme();
				if (ifThemeX.get() < 0.0F) ifThemeX.snap(ifSegX(sel));
				float tx = ifThemeX.target(ifSegX(sel)).update(dt);
				ShaderRect.draw(tx + 2, sy + 2, IF_SEG_W - 4, h - 4, (h - 4) / 2.0F, (h - 4) / 2.0F, argb(0xFFFFFF, 0.20F * a), argb(0xFFFFFF, 0.16F * a), 0, 0, 0F);
				for (int t = 0; t < UiPrefs.THEMES.length; t++) {
					boolean hov = inBox(mx, my, ifSegX(t), sy, IF_SEG_W, h);
					int col = t == sel ? 0xFFFFFF : (hov ? 0xE8E5F0 : 0x9C98A8);
					String n = UiPrefs.THEMES[t];
					text(n, ifSegX(t) + (IF_SEG_W - fr.getStringWidth(n)) / 2.0F, sy + 6.5F, col, a);
				}
			} else if (i == 1 || i == 2) {
				int value = i == 1 ? Nelianoptions.uiBlurLevel : Nelianoptions.uiTransparencyLevel;
				float max = i == 1 ? 200.0F : 100.0F;
				float p = clamp01(value / max);
				int tx = ifSliderX();
				ShaderRect.draw(tx, cy - 2, IF_SLIDER_W, 4, 2, 2, argb(0xFFFFFF, 0.14F * a), argb(0xFFFFFF, 0.14F * a), 0, 0, 0F);
				if (p > 0.0F) ShaderRect.draw(tx, cy - 2, IF_SLIDER_W * p, 4, 2, 2, argb(ACCENT, a), argb(ACCENT, a), 0, 0, 0F);
				float kx = tx + IF_SLIDER_W * p - 5;
				ShaderRect.draw(kx, cy - 5, 10, 10, 5, 5, argb(0xFFFFFF, a), argb(0xE6E4EE, a), 0, 0, 1.0F * a);
				String v = value + "%";
				text(v, ifRight() - fr.getStringWidth(v), cy - 4, 0xD8D4E2, a);
			} else {
				boolean on = i == 3 ? Nelianoptions.uiGlass : Nelianoptions.uiReduceMotion;
				Spring sp = i == 3 ? ifGlass : ifMotion;
				if (sp.get() < -0.5F) sp.snap(on ? 1.0F : 0.0F);
				float tg = clamp01(sp.target(on ? 1.0F : 0.0F).update(dt));
				float tw = 28, th = 16;
				float tx = ifRight() - tw, ty = cy - th / 2;
				int trackA = UiTheme.mix(0xFF2C2A36, 0xFF000000 | ACCENT, tg);
				int trackB = UiTheme.mix(0xFF23212C, 0xFF6A4FE0, tg);
				ShaderRect.draw(tx, ty, tw, th, th / 2, th / 2, argb(trackA, a), argb(trackB, a), argb(0xFFFFFF, 0.10F * a), 1.0F, 0.0F);
				float knob = th - 4;
				float kx = tx + 2 + (tw - 4 - knob) * tg;
				ShaderRect.draw(kx, ty + 2, knob, knob, knob / 2, knob / 2, argb(0xFFFFFF, a), argb(0xE6E4EE, a), 0, 0, 1.0F * a);
			}
		}
		GlStateManager.enableBlend();
		GlStateManager.enableTexture2D();
	}

	private boolean interfaceClick(int mx, int my) {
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
				if (i == 3) Nelianoptions.uiGlass = !Nelianoptions.uiGlass;
				else Nelianoptions.uiReduceMotion = !Nelianoptions.uiReduceMotion;
				Nelianoptions.save();
			}
			return true;
		}
		return false;
	}

	private void ifSlide(int mx) {
		float p = clamp01((mx - ifSliderX()) / (float) IF_SLIDER_W);
		if (ifDrag == 1) Nelianoptions.uiBlurLevel = Math.round(p * 200.0F / 5.0F) * 5;
		else if (ifDrag == 2) Nelianoptions.uiTransparencyLevel = Math.round(p * 100.0F / 5.0F) * 5;
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
		if (ifDrag > 0) ifSlide(mouseX);
		if (page != null) page.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
		if (custom != null && pendingAction == null) custom.hostDrag(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		super.mouseReleased(mouseX, mouseY, state);
		if (page != null) page.mouseReleased(mouseX, mouseY, state);
		if (custom != null) custom.hostRelease(mouseX, mouseY, state);
		if (ifDrag > 0) {
			ifDrag = -1;
			Nelianoptions.save();
		}
	}

	private static int argbMul(int argb, float a) {
		return (Math.round((argb >>> 24) * clamp01(a)) << 24) | (argb & 0xFFFFFF);
	}

	// ---------------------------------------------------------------------------- logic

	public static void updateforcedisabledmods() {
		boolean hypixel = isHypixelServer();
		boolean free = isFreelyMCServer();

		if (Fullbright.isShaderActive()) {
			disableModCard(15, "Full Bright is disabled while shaders are active.");
		} else {
			enableModCard(15);
		}
		if (net.minecraft.src.Config.isFastRender()) {
			disableModCard(17, "Motion Blur is disabled while Fast Render is on.");
		} else {
			enableModCard(17);
		}
		if (hypixel) {
			disableModCard(5, "Freelook is disabled on Hypixel.");

			if (Nelianoptions.freelookEnabled) {
				Nelianoptions.freelookEnabled = false;
				Nelianoptions.freelookForcedOffByHypixel = true;
				Nelianoptions.save();
			}
		} else {
			enableModCard(5);

			if (Nelianoptions.freelookForcedOffByHypixel) {
				Nelianoptions.freelookEnabled = true;
				Nelianoptions.freelookForcedOffByHypixel = false;
				Nelianoptions.save();
			}
		}

		freelookEnabled = Nelianoptions.freelookEnabled;
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (this.closing) return;
		layout();
		if (capturing >= 0) {
			// left click cancels, other mouse buttons (middle, side buttons) can be bound
			if (mouseButton != 0) bindCaptured(mouseButton - 100);
			else capturing = -1;
			return;
		}
		if (page != null && pendingAction == null) {
			if (page.isColorPickerOpen()) {
				page.mouseClicked(mouseX, mouseY, mouseButton);
				return;
			}
			if (mouseButton == 0 && inBox(mouseX, mouseY, pageBackX(), pageBackY(), PAGE_BACK, PAGE_BACK)) {
				click();
				closePage();
				return;
			}
			page.mouseClicked(mouseX, mouseY, mouseButton);
			if (inBox(mouseX, mouseY, contentX, listY, contentW, listH)) return;
		}
		if (custom != null && pendingAction == null) {
			if (mouseButton == 0 && inBox(mouseX, mouseY, pageBackX(), pageBackY(), PAGE_BACK, PAGE_BACK)) {
				click();
				closePage();
				return;
			}
			if (inBox(mouseX, mouseY, contentX, listY, contentW, listH)) {
				custom.hostClick(mouseX, mouseY, mouseButton);
				return;
			}
		}
		if (mouseButton != 0) return;

		if (inBox(mouseX, mouseY, navX(), closeItemY(), navW(), ITEM_H)) {
			click();
			startClosing();
			return;
		}
		if (inBox(mouseX, mouseY, navX(), interfaceItemY(), navW(), ITEM_H)) {
			if (tab != TAB_INTERFACE) click();
			selectTab(TAB_INTERFACE);
			return;
		}
		if (inBox(mouseX, mouseY, navX(), hudItemY(), navW(), ITEM_H)) {
			click();
			Minecraft.getMinecraft().displayGuiScreen(new NelianHudEditor(this));
			return;
		}
		if (inBox(mouseX, mouseY, navX(), modsItemY(), navW(), ITEM_H)) {
			if (tab != TAB_MODS) click();
			selectTab(TAB_MODS);
			return;
		}
		if (inBox(mouseX, mouseY, navX(), optimizationsItemY(), navW(), ITEM_H)) {
			if (tab != TAB_OPTIMIZATIONS) click();
			selectTab(TAB_OPTIMIZATIONS);
			return;
		}
		if (inBox(mouseX, mouseY, navX(), keysItemY(), navW(), ITEM_H)) {
			if (tab != TAB_KEYS) click();
			selectTab(TAB_KEYS);
			return;
		}
		if (inBox(mouseX, mouseY, navX(), cameraItemY(), navW(), ITEM_H)) {
			if (tab != TAB_CAMERA) click();
			selectTab(TAB_CAMERA);
			return;
		}
		if (inBox(mouseX, mouseY, navX(), networkItemY(), navW(), ITEM_H)) {
			if (tab != TAB_NETWORK) click();
			selectTab(TAB_NETWORK);
			return;
		}

		if (isMouseInsideSearch(mouseX, mouseY)) {
			searchFocused = true;
			return;
		}
		searchFocused = false;

		int clickedFilter = getChipAt(mouseX, mouseY);
		if (clickedFilter != -1 && showFilter()) {
			if (clickedFilter != selectedFilter) {
				selectedFilter = clickedFilter;
				scrollY = targetScrollY = 0.0F;
				calculateMaxScroll();
				restartFilteredCardAnimations();
			}
			return;
		}

		if (!inBox(mouseX, mouseY, contentX, listY, contentW, listH)) {
			super.mouseClicked(mouseX, mouseY, mouseButton);
			return;
		}
		if (tab == TAB_INTERFACE && !isSearching() && pendingAction == null) {
			if (interfaceClick(mouseX, mouseY)) return;
		}
		if (tab == TAB_KEYS && !isSearching()) {
			for (int i = 0; i < shortcuts.size(); i++) {
				int ry = keyRowY(i);
				if (inBox(mouseX, mouseY, keyPillX(), ry + (KEY_ROW_H - 20) / 2, KEY_PILL_W, 20)) {
					click();
					capturing = i;
					return;
				}
				Shortcut sc = shortcuts.get(i);
				if (!isDefault(sc) && inBox(mouseX, mouseY, keyResetX(), ry + (KEY_ROW_H - 20) / 2, KEY_RESET_W, 20)) {
					click();
					setKey(sc, sc.binding.getKeyCodeDefault());
					return;
				}
			}
			return;
		}

		List<NelianMod> visibleMods = getFilteredMods();
		for (int i = 0; i < visibleMods.size(); i++) {
			NelianMod mod = visibleMods.get(i);
			CardState cs = state(mod);
			int col = i % columns;
			int row = i / columns;

			int cardX = contentX + col * (cardW + GRID_GAP);
			int targetCardY = listY + row * (CARD_H + GRID_GAP) - (int) scrollY;
			int cardY = cs.animationStarted ? Math.round(cs.animatedY) : targetCardY;

			if (inBox(mouseX, mouseY, cardX, cardY, cardW, CARD_H)) {
				if (isDisabled(mod)) return;

				if (mod.hasSettings() && inBox(mouseX, mouseY, cardX + cardW - 21, cardY + 7, 14, 14)) {
					click();
					openModSettings(mod);
					return;
				}
				cs.press.kick(6.0F);
				click();
				toggleMod(mod);
				return;
			}
		}

		super.mouseClicked(mouseX, mouseY, mouseButton);
	}

	private void click() {
		mc.getSoundHandler().playSound(PositionedSoundRecord.create(CLICK, 1.0F));
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (capturing >= 0) {
			if (keyCode == Keyboard.KEY_ESCAPE) capturing = -1;
			else if (keyCode == Keyboard.KEY_BACK || keyCode == Keyboard.KEY_DELETE) bindCaptured(Keyboard.KEY_NONE);
			else if (keyCode != Keyboard.KEY_NONE) bindCaptured(keyCode);
			else if (typedChar > 0) bindCaptured(typedChar + 256);
			return;
		}
		if (custom != null && pendingAction == null && !searchFocused && keyCode == Keyboard.KEY_ESCAPE) {
			custom.hostKey(typedChar, keyCode); // closes its colour picker or leaves the page
			return;
		}
		if (page != null && pendingAction == null && !searchFocused) {
			if (page.isCapturingInput()) {
				page.keyTyped(typedChar, keyCode);
				return;
			}
			if (keyCode == Keyboard.KEY_ESCAPE) {
				closePage();
				return;
			}
		}
		if (keyCode == Keyboard.KEY_ESCAPE) {
			if (searchFocused) {
				searchFocused = false;
				return;
			}
			startClosing();
			return;
		}
		// typing a letter/digit anywhere in the menu starts a search
		if (!searchFocused && Character.isLetterOrDigit(typedChar) && !isCtrlKeyDown()
				&& keyCode != mc.gameSettings.keyBindModMenu.getKeyCode()) {
			searchFocused = true;
		}
		if (searchFocused) {
			if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER || keyCode == Keyboard.KEY_TAB) {
				searchFocused = false;
				return;
			}
			if (keyCode == Keyboard.KEY_BACK) {
				if (isCtrlKeyDown()) {
					searchQuery = "";
				} else if (!searchQuery.isEmpty()) {
					searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
				}
			} else if (isCtrlKeyDown() && keyCode == Keyboard.KEY_V) {
				String clip = GuiScreen.getClipboardString();
				if (clip != null) {
					clip = clip.replaceAll("[\\r\\n\\t]", " ");
					searchQuery = (searchQuery + clip);
					if (searchQuery.length() > 48) searchQuery = searchQuery.substring(0, 48);
				}
			} else if (!Character.isISOControl(typedChar) && searchQuery.length() < 48) {
				searchQuery += typedChar;
			}
			scrollY = targetScrollY = 0.0F;
			calculateMaxScroll();
			restartFilteredCardAnimations();
			return;
		}
		super.keyTyped(typedChar, keyCode);
	}

	private void openModSettings(NelianMod mod) {
		GuiScreen screen = mod.createSettingsScreen(this);
		if (screen instanceof GuiSettingGrid) {
			openPage((GuiSettingGrid) screen);
			return;
		}
		if (screen == null && !mod.getSettings().isEmpty()) {
			openPage(new GuiSettingGrid(this, mod.name).section("Settings",
					mod.getSettings().toArray(new client.Nelian.mods.core.Setting<?>[0])));
			return;
		}
		if (screen instanceof FittedScreen) {
			openCustom((FittedScreen) screen, mod.name);
			return;
		}
		if (screen != null) {
			mc.displayGuiScreen(screen);
		}
	}

	private void toggleMod(NelianMod mod) {
		if (isDisabled(mod)) return;

		mod.toggle();
		Nelianoptions.hitboxesEnabled = hitboxesEnabled;
		Nelianoptions.crosshairEnabled = crosshairEnabled;
		Nelianoptions.nametagsEnabled = nametagsEnabled;
		Nelianoptions.fpsEnabled = fpsEnabled;
		Nelianoptions.cpsEnabled = cpsEnabled;
		Nelianoptions.freelookEnabled = freelookEnabled;
		Nelianoptions.cameraModsEnabled = cameraModsEnabled;
		Nelianoptions.keystrokesEnabled = keystrokesEnabled;
		Nelianoptions.nelianFontEnabled = nelianFontEnabled;
		Nelianoptions.betterZoomEnabled = BetterZoomEnabled;
		Nelianoptions.autoGGEnabled = autoGGEnabled;
		Nelianoptions.CapeFizik = capeFizikEnabled;
		Nelianoptions.chatBackgroundWhenClosed = chatBackgroundWhenClosed;
		Nelianoptions.betterChatEnabled = betterChatEnabled;
		Nelianoptions.betterHandEnabled = betterHandEnabled;
		Nelianoptions.save();
		ModManager.save();

		System.out.println("Toggled: " + mod.name + " = " + mod.isEnabled());
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int scroll = Mouse.getEventDWheel();
		if (scroll != 0 && page != null) {
			page.embeddedWheel(scroll);
		} else if (scroll != 0 && custom != null) {
			if (Mouse.getEventButton() == -1) custom.hostWheel();
		} else if (scroll != 0) {
			targetScrollY -= Math.signum(scroll) * 36;
			targetScrollY = Math.max(0, Math.min(targetScrollY, maxScroll));
		}
	}

	public static void resetforcedisabledmod() {
		if (isHypixelServer() && Nelianoptions.freelookForcedOffByHypixel) {
			Nelianoptions.freelookEnabled = true;
			Nelianoptions.freelookForcedOffByHypixel = false;
			Nelianoptions.save();
		}
		freelookEnabled = Nelianoptions.freelookEnabled;
	}

	public static void syncFromOptions() {
		hitboxesEnabled = Nelianoptions.hitboxesEnabled;
		crosshairEnabled = Nelianoptions.crosshairEnabled;
		nametagsEnabled = Nelianoptions.nametagsEnabled;
		fpsEnabled = Nelianoptions.fpsEnabled;
		cpsEnabled = Nelianoptions.cpsEnabled;
		freelookEnabled = Nelianoptions.freelookEnabled;
		cameraModsEnabled = Nelianoptions.cameraModsEnabled;
		keystrokesEnabled = Nelianoptions.keystrokesEnabled;
		nelianFontEnabled = Nelianoptions.nelianFontEnabled;
		BetterZoomEnabled = Nelianoptions.betterZoomEnabled;
		autoGGEnabled = Nelianoptions.autoGGEnabled;
		capeFizikEnabled = Nelianoptions.CapeFizik;
		chatBackgroundWhenClosed = Nelianoptions.chatBackgroundWhenClosed;
		betterChatEnabled = Nelianoptions.betterChatEnabled;
		betterHandEnabled = Nelianoptions.betterHandEnabled;
		fullbrightEnabled = Nelianoptions.fullbrightEnabled;
	}

	public static boolean isHypixelServer() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.isSingleplayer() || mc.getCurrentServerData() == null) return false;
		String serverIP = mc.getCurrentServerData().serverIP;
		if (serverIP == null) return false;
		return serverIP.toLowerCase(java.util.Locale.ROOT).contains("hypixel");
	}

	public static boolean isFreelyMCServer() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.isSingleplayer() || mc.getCurrentServerData() == null) return false;
		String serverIP = mc.getCurrentServerData().serverIP;
		if (serverIP == null) return false;
		return serverIP.toLowerCase(java.util.Locale.ROOT).contains("freelymc.com.tr");
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	private void enableScissor(int x, int y, int w, int h) {
		ScaledResolution sr = new ScaledResolution(this.mc);
		int scale = sr.getScaleFactor();
		GL11.glEnable(GL11.GL_SCISSOR_TEST);
		GL11.glScissor(x * scale, this.mc.displayHeight - (y + h) * scale, Math.max(0, w * scale), Math.max(0, h * scale));
	}

	private void disableScissor() {
		GL11.glDisable(GL11.GL_SCISSOR_TEST);
	}
}

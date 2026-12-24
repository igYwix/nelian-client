package client.Nelian.gui;

import net.minecraft.client.Minecraft;
import client.Nelian.Nelianoptions;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Render.glass.Glyphs;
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
 * Mod menu (right shift in game, "Mods" on the main menu). Flat window: a plain navigation column on the
 * left, filters and search on top, and a grid of cards with the mod's state written on a bar at the bottom.
 *
 * <p>Nothing moves on hover and nothing slides: hover only brightens a colour, tabs and filters switch at
 * once. The only motion left is the short fade of the whole window and the list's scrolling.</p>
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
	private static final float RADIUS = 5.0F, SMALL_RADIUS = 3.0F;
	private static final String[] FILTERS = {"All", "HUD", "Visuals", "World", "Misc"};
	private static final int ACCENT = MenuStyle.ACCENT;
	private static final int DANGER = 0xE0707E;
	private static final int TEXT = 0xE8EAF0, TEXT_DIM = 0x9AA0AE, TEXT_FAINT = 0x6C7280;
	private static final int FILL = 0x0DFFFFFF, FILL_HOVER = 0x17FFFFFF, FILL_STRONG = 0x24FFFFFF;
	private static final long TOOLTIP_DELAY = 450L;
	private static final ResourceLocation CLICK = new ResourceLocation("gui.button.press");

	private static final Map<Integer, String> disabledModCards = new HashMap<>();

	private float scrollY = 0f;
	private float targetScrollY = 0f;
	private float maxScroll = 0f;
	private boolean closing = false;
	/** Fade of the whole window, the only open/close animation. */
	private final Animation fade = new Animation(Easing.EASE_OUT_CUBIC, 120L);

	private NelianMod hoveredMod = null;
	private boolean hoveredSettings;
	/** Mod under the mouse and since when: the description only shows after resting on a card. */
	private NelianMod tooltipMod;
	private long tooltipSince;
	private static final int allfilter = 0, hudfilter = 1, visualfilter = 2, worldfilter = 3, miscfilter = 4;
	private int selectedFilter = allfilter;
	private static final int TAB_MODS = 0, TAB_OPTIMIZATIONS = 1, TAB_KEYS = 2, TAB_CAMERA = 3, TAB_NETWORK = 4, TAB_INTERFACE = 6;
	private static final int NAV_HUD = -2, NAV_CLOSE = -3;
	/** Sidebar from top to bottom; the last {@link #NAV_BOTTOM} entries sit at the bottom edge. */
	private static final int[] NAV = { TAB_MODS, TAB_OPTIMIZATIONS, TAB_CAMERA, TAB_NETWORK, TAB_KEYS, TAB_INTERFACE, NAV_HUD, NAV_CLOSE };
	private static final String[] NAV_LABELS = { "Mods", "Optimizations", "Camera", "Network", "Key Shortcuts", "Interface", "Edit HUD", "Close" };
	private static final int[] NAV_ICONS = { NavShapes.MODS, NavShapes.OPTIMIZATIONS, NavShapes.CAMERA, NavShapes.NETWORK, NavShapes.KEYS, NavShapes.INTERFACE, NavShapes.HUD, NavShapes.CLOSE };
	private static final int NAV_BOTTOM = 2;
	private static final int KEY_ROW_H = 38;

	/** Key Shortcuts tab: rebindable Nelian keys (KeyBindings in GameSettings, saved in options.txt). */
	private static final class Shortcut {
		final String name, description;
		final net.minecraft.client.settings.KeyBinding binding;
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

	// layout (recomputed every frame and before clicks)
	private int panelX, panelY, panelW, panelH;
	private int contentX, contentW, listY, listH, columns, cardW;

	private final ToggleRenderer switches = new ToggleRenderer();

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

	private void centered(String s, float cx, float y, int rgb, float a) {
		text(s, cx - mc.fontRendererObj.getStringWidth(s) / 2.0F, y, rgb, a);
	}

	/** Flat rounded rectangle; {@code a} multiplies the colour's own alpha. */
	private static void fill(float x, float y, float w, float h, float r, int argb, float a) {
		GuiStyle.rect(x, y, w, h, r, MenuStyle.alpha(argb, a));
	}

	// ---------------------------------------------------------------------------- layout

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

	private int headerY() { return panelY + 12; }

	private int segmentTotalW() {
		int w = 0;
		for (int i = 0; i < FILTERS.length; i++) w += segW(i);
		return w;
	}

	private int segW(int i) { return mc.fontRendererObj.getStringWidth(FILTERS[i]) + 14; }

	private int segItemX(int i) {
		int x = contentX;
		for (int k = 0; k < i; k++) x += segW(k);
		return x;
	}

	private int searchW() { return Math.max(70, Math.min(SEARCH_W, contentW - segmentTotalW() - 8)); }
	private int searchX() { return contentX + contentW - searchW(); }

	private boolean isMouseInsideSearch(int mouseX, int mouseY) {
		return inBox(mouseX, mouseY, searchX(), headerY(), searchW(), ROW_H);
	}

	private int getChipAt(int mouseX, int mouseY) {
		for (int i = allfilter; i <= miscfilter; i++) {
			if (inBox(mouseX, mouseY, segItemX(i), headerY(), segW(i) - 1, ROW_H)) return i;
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
	private int navAt(int mx, int my) {
		for (int i = 0; i < NAV.length; i++) if (inBox(mx, my, navX(), navItemY(i), navW(), navItemH())) return i;
		return -1;
	}
	/** The filters replace the "Mods" heading; without room for them the heading stays. */
	private boolean showFilter() { return !pageOpen() && tab == TAB_MODS && !isSearching() && contentX + segmentTotalW() + 8 <= searchX(); }
	private boolean isSearching() { return !searchQuery.trim().isEmpty(); }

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
		if (!pageOpen() && tab == newTab && !isSearching()) return;
		page = null;
		dropCustom();
		pageSearch = "";
		applyTab(newTab);
	}

	/** Search text set aside while a settings page opened from the results is shown. */
	private String pageSearch = "";

	private void openPage(GuiSettingGrid grid) {
		grid.setWorldAndResolution(mc, this.width, this.height);
		leaveList();
		page = grid;
	}

	private void openCustom(FittedScreen screen, String title) {
		screen.hostAttach(mc, this::closePage);
		leaveList();
		custom = screen;
		customTitle = title;
	}

	private void leaveList() {
		pageSearch = searchQuery;
		searchQuery = "";
		searchFocused = false;
		page = null;
		dropCustom();
	}

	private void closePage() {
		if (!pageOpen()) return;
		page = null;
		dropCustom();
		// back to the search results the page was opened from
		searchQuery = pageSearch;
		pageSearch = "";
		calculateMaxScroll();
	}

	private int pageBackX() { return contentX; }
	private int pageBackY() { return headerY() + (ROW_H - PAGE_BACK) / 2; }
	private static final int PAGE_BACK = 16;

	private void applyTab(int newTab) {
		tab = newTab;
		capturing = -1;
		searchQuery = ""; // picking a tab ends an all-tabs search
		scrollY = targetScrollY = 0.0F;
		calculateMaxScroll();
	}

	public void startClosing() {
		if (!inGame) {
			this.mc.displayGuiScreen(new GuiMainMenu());
		} else {
			this.closing = true;
			this.hoveredMod = null;
			this.hoveredSettings = false;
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
		Fullbright.tick();
		if (Fullbright.isShaderActive() && Fullbright.enabled) {
			Fullbright.setEnabled(false);
			fullbrightEnabled = false;
			Nelianoptions.fullbrightEnabled = false;
			Nelianoptions.save();
		}
		this.fade.animateTo(this.closing ? 0.0F : 1.0F);
		float a = clamp01((float) this.fade.getValue());
		if (this.closing && a <= 0.01F) {
			this.mc.displayGuiScreen(null);
			return;
		}

		layout();
		calculateMaxScroll();

		// backdrop
		if (this.mc.theWorld == null) {
			GlobalMenuBackground.get().render(this, this.width, this.height);
		} else if (BlurManager.isEnabled() && a > 0.01F) {
			BlurManager.drawblur(BlurManager.radious * a);
		}
		drawRect(0, 0, this.width, this.height, argb(UiPrefs.dimRgb(), 0.45F * a));

		int mx = closing ? -10000 : mouseX;
		int my = closing ? -10000 : mouseY;

		fill(panelX, panelY, panelW, panelH, 8, GuiStyle.PANEL, a);

		if (pageOpen() && isSearching()) { page = null; dropCustom(); pageSearch = ""; } // typing a new search leaves the page
		drawSidebar(mx, my, a);
		drawHeader(mx, my, a);

		scrollY += (targetScrollY - scrollY) * smooth(18.0F, dt);
		if (Math.abs(targetScrollY - scrollY) < 0.3F) scrollY = targetScrollY;
		hoveredMod = null;
		hoveredSettings = false;
		if (page != null) {
			page.embed(contentX, listY, contentW, listH, this::closePage);
			page.drawEmbedded(mx, my, a);
		} else if (custom != null) {
			// the page draws with its own colours: fade it as one layer
			boolean layer = a < 0.999F && HudFade.beginLayer(a);
			if (layer || a > 0.5F) custom.hostDraw(contentX, listY, contentW, listH, mx, my, partialTicks);
			if (layer) HudFade.endLayer();
		} else {
			enableScissor(contentX, listY, contentW, listH);
			if (isSearching() || (tab != TAB_KEYS && tab != TAB_INTERFACE)) drawMods(mx, my, a);
			else if (tab == TAB_KEYS) drawShortcuts(mx, my, a);
			else drawInterface(mx, my, a);
			disableScissor();

			if (maxScroll > 0) {
				float thumbH = Math.max(22f, listH * (float) listH / (listH + maxScroll));
				float thumbY = listY + (scrollY / maxScroll) * (listH - thumbH);
				fill(contentX + contentW + 6, thumbY, 2, thumbH, 1, 0x40FFFFFF, a);
			}
		}

		drawTooltip(mouseX, mouseY);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	private void drawSidebar(int mx, int my, float a) {
		fill(panelX + SIDEBAR_W, panelY, 1, panelH, 0, 0x12FFFFFF, a);
		heading("Nelian", navX() + 8, panelY + 15, a);

		int x = navX(), w = navW(), h = navItemH();
		int hovered = navAt(mx, my);
		for (int i = 0; i < NAV.length; i++) {
			int y = navItemY(i);
			boolean active = NAV[i] == tab;
			if (active) fill(x, y, w, h, RADIUS, FILL_HOVER, a);
			int rgb = active || i == hovered ? 0xFFFFFF : TEXT_DIM;
			Glyphs.nav(NAV_ICONS[i], x + 13, y + h / 2.0F, 11, argb(rgb, a));
			text(NAV_LABELS[i], x + 25, y + (h - 8) / 2.0F + 0.5F, rgb, a);
		}
	}

	/** Brand and page titles. */
	private void heading(String s, float x, float y, float a) {
		if (a <= 0.02F) return;
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0.0F);
		GlStateManager.scale(HEADING_SCALE, HEADING_SCALE, 1.0F);
		mc.fontRendererObj.drawString(s, 0, 0, argb(0xFFFFFF, a), false);
		GlStateManager.popMatrix();
	}

	private static final float HEADING_SCALE = 1.25F;

	private String headingText() {
		if (pageOpen()) return pageTitle();
		if (isSearching()) return "Search";
		for (int i = 0; i < NAV.length; i++) if (NAV[i] == tab) return NAV_LABELS[i];
		return "";
	}

	private void drawHeader(int mx, int my, float a) {
		int hy = headerY();
		FontRenderer fr = mc.fontRendererObj;
		if (showFilter()) {
			int hovered = getChipAt(mx, my);
			for (int f = 0; f < FILTERS.length; f++) {
				boolean active = f == selectedFilter;
				int x = segItemX(f), w = segW(f);
				if (active) fill(x, hy, w, ROW_H, RADIUS, FILL_HOVER, a);
				centered(FILTERS[f], x + w / 2.0F, hy + 6.5F, active || f == hovered ? 0xFFFFFF : TEXT_DIM, a);
			}
		} else {
			int hx = contentX;
			if (pageOpen()) {
				boolean hov = inBox(mx, my, pageBackX(), pageBackY(), PAGE_BACK, PAGE_BACK);
				Glyphs.chevronLeft(pageBackX() + 5, pageBackY() + PAGE_BACK / 2.0F, 8, argb(hov ? 0xFFFFFF : TEXT_DIM, a));
				GlStateManager.enableBlend();
				GlStateManager.enableTexture2D();
				hx += PAGE_BACK;
			}
			String title = headingText();
			heading(title, hx, hy + 5, a);
			String note = pageOpen() ? null : isSearching() ? getFilteredMods().size() + " results"
					: tab == TAB_KEYS ? "Click to change, Backspace to clear" : null;
			float nx = hx + fr.getStringWidth(title) * HEADING_SCALE + 8;
			if (note != null && nx + fr.getStringWidth(note) + 8 <= searchX()) text(note, nx, hy + 7, TEXT_FAINT, a);
		}

		// search field
		int x = searchX(), w = searchW();
		fill(x, hy, w, ROW_H, RADIUS, searchFocused ? FILL_STRONG : isMouseInsideSearch(mx, my) ? FILL_HOVER : FILL, a);
		Glyphs.search(x + 11, hy + ROW_H / 2.0F, 9, argb(TEXT_DIM, a));
		GlStateManager.enableBlend();
		boolean empty = searchQuery.isEmpty();
		// a long query shows its end, where the caret is
		String shown = empty ? (searchFocused ? "" : "Search") : fr.trimStringToWidth(searchQuery, w - 28, true);
		text(shown, x + 20, hy + 6.5F, empty ? TEXT_FAINT : TEXT, a);
		if (searchFocused && (System.currentTimeMillis() / 530L) % 2L == 0L) {
			fill(x + 20 + fr.getStringWidth(shown), hy + 5, 1, 10, 0, 0xFFFFFFFF, a);
		}
	}

	private int cardX(int i) { return contentX + (i % columns) * (cardW + GRID_GAP); }
	private int cardY(int i) { return listY + (i / columns) * (CARD_H + GRID_GAP) - Math.round(scrollY); }

	private boolean onSettingsButton(NelianMod mod, int i, int mx, int my) {
		return mod.hasSettings() && inBox(mx, my, cardX(i) + cardW - BAR_INSET - BAR_H, cardY(i) + CARD_H - BAR_INSET - BAR_H, BAR_H, BAR_H);
	}

	private void drawMods(int mx, int my, float a) {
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
			drawModCard(mod, x, y, hover, gear, a);
		}
		if (mods.isEmpty()) {
			String message = isSearching() ? "No mods match your search." : "No mods in this category.";
			centered(message, contentX + contentW / 2.0F, listY + listH / 2.0F - 4, TEXT_DIM, a);
		}
	}

	private void drawModCard(NelianMod mod, int x, int y, boolean hover, boolean gearHover, float a) {
		boolean off = isDisabled(mod);
		boolean enabled = mod.isEnabled() && !off;
		float cx = x + cardW / 2.0F;
		fill(x, y, cardW, CARD_H, RADIUS, hover && !off ? FILL_HOVER : FILL, a);

		int icon = 24;
		float iconAlpha = (off ? 0.35F : enabled ? 1.0F : 0.7F) * a;
		if (!ModIcons.draw(mod.name, cx - icon / 2.0F, y + 9, icon, iconAlpha) && iconAlpha > 0.02F) {
			String letter = mod.name.isEmpty() ? "?" : mod.name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
			GlStateManager.pushMatrix();
			GlStateManager.translate(cx, y + 9 + icon / 2.0F, 0f);
			GlStateManager.scale(1.8f, 1.8f, 1f);
			mc.fontRendererObj.drawString(letter, -mc.fontRendererObj.getStringWidth(letter) / 2f, -3.5f, argb(TEXT_DIM, iconAlpha), false);
			GlStateManager.popMatrix();
		}
		centered(ellipsize(mod.name, cardW - 10), cx, y + 39, off ? TEXT_FAINT : enabled ? 0xFFFFFF : TEXT, a);

		// state bar, with the settings button next to it
		boolean settings = mod.hasSettings() && !off;
		int bx = x + BAR_INSET, by = y + CARD_H - BAR_INSET - BAR_H;
		int bw = cardW - 2 * BAR_INSET - (settings ? BAR_H + 3 : 0);
		fill(bx, by, bw, BAR_H, SMALL_RADIUS, enabled ? 0xFF000000 | ACCENT : FILL_HOVER, a);
		centered(off ? "Unavailable" : enabled ? "Enabled" : "Disabled", bx + bw / 2.0F, by + 4.5F,
				off ? DANGER : enabled ? 0xFFFFFF : TEXT_DIM, a);
		if (settings) {
			int gx = bx + bw + 3;
			fill(gx, by, BAR_H, BAR_H, SMALL_RADIUS, gearHover ? 0x38FFFFFF : FILL_HOVER, a);
			Glyphs.gear(gx + BAR_H / 2.0F, by + BAR_H / 2.0F, 9, argb(gearHover ? 0xFFFFFF : TEXT_DIM, a));
			GlStateManager.enableBlend();
			GlStateManager.enableTexture2D();
		}
	}

	private String ellipsize(String s, int maxWidth) {
		FontRenderer fr = mc.fontRendererObj;
		return fr.getStringWidth(s) <= maxWidth ? s : fr.trimStringToWidth(s, maxWidth - fr.getStringWidth("...")) + "...";
	}

	/** Description (or why the mod is unavailable), once the mouse has rested on a card. */
	private void drawTooltip(int mx, int my) {
		NelianMod mod = hoveredSettings ? null : hoveredMod;
		long now = System.currentTimeMillis();
		if (mod != tooltipMod) {
			tooltipMod = mod;
			tooltipSince = now;
		}
		if (mod == null || now - tooltipSince < TOOLTIP_DELAY) return;
		String body = isDisabled(mod) ? disabledReasonOf(mod) : mod.description;
		if (body == null || body.isEmpty()) return;
		List<String> lines = mc.fontRendererObj.listFormattedStringToWidth(body, 160);
		int w = 0;
		for (String l : lines) w = Math.max(w, mc.fontRendererObj.getStringWidth(l));
		w += 14;
		int h = lines.size() * 10 + 10;
		int x = mx + 10, y = my + 12;
		if (x + w > this.width) x = mx - w - 6;
		if (y + h > this.height) y = my - h - 6;
		fill(x, y, w, h, 4, 0xF424262C, 1.0F);
		for (int i = 0; i < lines.size(); i++) text(lines.get(i), x + 7, y + 6 + i * 10, TEXT, 1.0F);
	}

	/** Row of the Key Shortcuts and Interface tabs; the description is dropped where the controls need the room. */
	private void drawRow(int y, String name, String description, int descriptionRgb, int controlsX, float a) {
		fill(contentX, y, contentW, KEY_ROW_H, RADIUS, FILL, a);
		boolean fits = contentX + 12 + mc.fontRendererObj.getStringWidth(description) + 6 <= controlsX;
		text(name, contentX + 12, fits ? y + 9 : y + (KEY_ROW_H - 8) / 2.0F, TEXT, a);
		if (fits) text(description, contentX + 12, y + 21, descriptionRgb, a);
	}

	// ----------------------------------------------------------------------- key shortcuts

	private static final int KEY_PILL_W = 84, KEY_RESET_W = 40;

	private int keyRowY(int i) { return listY + i * (KEY_ROW_H + GRID_GAP) - Math.round(scrollY); }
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

	private void drawShortcuts(int mx, int my, float a) {
		FontRenderer fr = mc.fontRendererObj;
		for (int i = 0; i < shortcuts.size(); i++) {
			Shortcut sc = shortcuts.get(i);
			int y = keyRowY(i);
			boolean listening = capturing == i;
			boolean reset = !isDefault(sc) && !listening;
			String conflict = conflictOf(sc);
			drawRow(y, sc.name, conflict != null ? "Also used by " + conflict : sc.description, conflict != null ? DANGER : TEXT_DIM,
					reset ? keyResetX() : keyPillX(), a);

			// key button
			int px = keyPillX(), py = y + (KEY_ROW_H - 20) / 2;
			boolean hover = inBox(mx, my, px, py, KEY_PILL_W, 20);
			fill(px, py, KEY_PILL_W, 20, 4, listening ? 0xFF000000 | ACCENT : hover ? FILL_STRONG : FILL_HOVER, a);
			boolean unbound = sc.binding.getKeyCode() == 0;
			String label = fr.trimStringToWidth(listening ? "Press a key..." : keyName(sc.binding.getKeyCode()), KEY_PILL_W - 10);
			centered(label, px + KEY_PILL_W / 2.0F, py + 6.5F, listening ? 0xFFFFFF : unbound ? TEXT_FAINT : conflict != null ? DANGER : TEXT, a);

			if (reset) {
				int rx = keyResetX();
				centered("Reset", rx + KEY_RESET_W / 2.0F, py + 6.5F, inBox(mx, my, rx, py, KEY_RESET_W, 20) ? 0xFFFFFF : TEXT_DIM, a);
			}
		}
	}

	// ------------------------------------------------------------------- interface tab

	private static final int IF_ROWS = 5;
	private static final int IF_SEG_W = 58, IF_VALUE_W = 34;
	private static final String[] IF_NAMES = { "Theme", "Blur Level", "Transparency Level", "Draw HUD Elements with Blur", "Reduce Motion" };
	private static final String[] IF_DESC = { "Colour of menus and panels", "Background blur behind menus",
			"How see-through menu panels are", "Glass behind in-game HUD widgets", "Skip menu animations" };
	private int ifDrag = -1; // 1 = blur, 2 = transparency

	private int ifRight() { return contentX + contentW - 12; }
	private int ifSegX(int i) { return ifRight() - (UiPrefs.THEMES.length - i) * IF_SEG_W; }
	private int ifSliderX() { return ifRight() - IF_VALUE_W - ifSliderW(); }
	private int ifSliderW() { return Math.max(60, Math.min(140, contentW - 24 - IF_VALUE_W - 110)); }
	private int ifSwitchX() { return ifRight() - ToggleRenderer.getWidth(); }

	private void drawInterface(int mx, int my, float a) {
		for (int i = 0; i < IF_ROWS; i++) {
			int y = keyRowY(i), cy = y + KEY_ROW_H / 2;
			drawRow(y, IF_NAMES[i], IF_DESC[i], TEXT_DIM, i == 0 ? ifSegX(0) : i <= 2 ? ifSliderX() : ifSwitchX(), a);
			if (i == 0) {
				int selected = UiPrefs.theme();
				for (int t = 0; t < UiPrefs.THEMES.length; t++) {
					boolean hover = inBox(mx, my, ifSegX(t), cy - 10, IF_SEG_W - 1, 20);
					if (t == selected) fill(ifSegX(t), cy - 10, IF_SEG_W, 20, 4, FILL_HOVER, a);
					centered(UiPrefs.THEMES[t], ifSegX(t) + IF_SEG_W / 2.0F, cy - 3.5F, t == selected || hover ? 0xFFFFFF : TEXT_DIM, a);
				}
			} else if (i == 1 || i == 2) {
				int value = i == 1 ? Nelianoptions.uiBlurLevel : Nelianoptions.uiTransparencyLevel;
				float p = clamp01(value / (i == 1 ? 200.0F : 100.0F));
				int tx = ifSliderX(), tw = ifSliderW();
				fill(tx, cy - 1.5F, tw, 3, 1.5F, 0x24FFFFFF, a);
				if (p > 0.0F) fill(tx, cy - 1.5F, tw * p, 3, 1.5F, 0xFF000000 | ACCENT, a);
				fill(tx + tw * p - 4, cy - 4, 8, 8, 4, 0xFFFFFFFF, a);
				String v = value + "%";
				text(v, ifRight() - mc.fontRendererObj.getStringWidth(v), cy - 3.5F, TEXT_DIM, a);
			} else {
				switches.alpha = a;
				switches.draw(i, ifSwitchX(), cy - ToggleRenderer.getHeight() / 2, i == 3 ? Nelianoptions.hudGlassEnabled : Nelianoptions.uiReduceMotion, false, mx, my);
			}
		}
	}

	private void interfaceClick(int mx, int my) {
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

	private void ifSlide(int mx) {
		float p = clamp01((mx - ifSliderX()) / (float) ifSliderW());
		if (ifDrag == 1) Nelianoptions.uiBlurLevel = Math.round(p * 200.0F / 5.0F) * 5;
		else if (ifDrag == 2) Nelianoptions.uiTransparencyLevel = Math.round(p * 100.0F / 5.0F) * 5;
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
		if (ifDrag > 0) ifSlide(mouseX);
		if (page != null) page.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
		if (custom != null) custom.hostDrag(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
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
		if (page != null) {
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
		if (custom != null) {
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

		int nav = navAt(mouseX, mouseY);
		if (nav >= 0) {
			int id = NAV[nav];
			if (id == NAV_CLOSE) {
				click();
				startClosing();
			} else if (id == NAV_HUD) {
				click();
				mc.displayGuiScreen(new NelianHudEditor(this));
			} else {
				if (tab != id || pageOpen()) click();
				selectTab(id);
			}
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
			}
			return;
		}

		if (!inBox(mouseX, mouseY, contentX, listY, contentW, listH)) {
			super.mouseClicked(mouseX, mouseY, mouseButton);
			return;
		}
		if (tab == TAB_INTERFACE && !isSearching()) {
			interfaceClick(mouseX, mouseY);
			return;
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
			if (!inBox(mouseX, mouseY, cardX(i), cardY(i), cardW, CARD_H)) continue;
			if (isDisabled(mod)) return;
			click();
			if (onSettingsButton(mod, i, mouseX, mouseY)) openModSettings(mod);
			else toggleMod(mod);
			return;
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
		if (custom != null && !searchFocused && keyCode == Keyboard.KEY_ESCAPE) {
			custom.hostKey(typedChar, keyCode); // closes its colour picker or leaves the page
			return;
		}
		if (page != null && !searchFocused) {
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

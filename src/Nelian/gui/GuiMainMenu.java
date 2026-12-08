package client.Nelian.gui;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

import client.Nelian.Nelianinfo;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Render.animation.Spring;
import client.Nelian.Render.glass.GlassStyle;
import client.Nelian.Render.glass.Glyphs;
import client.Nelian.Render.glass.LiquidGlass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiConfirmOpenLink;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.gui.GuiYesNoCallback;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLContext;

/**
 * Nelian main menu.
 *
 * Desktop layout: logo and title, then one centred column of flat, borderless buttons (Singleplayer,
 * Multiplayer, Mods, then Accounts | Settings), no surrounding card. A round quit button sits
 * top-right, the account panel top-left, one line of build info at the bottom. Everything fades
 * in once, together.
 */
public class GuiMainMenu extends GuiScreen implements GuiYesNoCallback {
	private static final Logger logger = LogManager.getLogger();
	public static final String field_96138_a = "Please click " + EnumChatFormatting.UNDERLINE + "here" + EnumChatFormatting.RESET + " for more information.";

	private static final ResourceLocation LOGO_NORMAL = new ResourceLocation("textures/gui/logo.png");
	/** Cheren in a santa hat, used in December when the jar has it ({@link client.Nelian.Seasonal}). */
	private static final ResourceLocation LOGO_XMAS = new ResourceLocation("textures/gui/logo_xmas.png");
	private static ResourceLocation logo;

	private static ResourceLocation logo() {
		if (logo == null) logo = client.Nelian.Seasonal.pick(LOGO_NORMAL, LOGO_XMAS);
		return logo;
	}
	private static final ResourceLocation CLICK = new ResourceLocation("gui.button.press");
	public static final int MENU_LOGO_H = 48;
	public static boolean splashOwnsLogo = false;
	private static float logoAspect = -1.0F;

	private static final int EDGE_MARGIN = 4;
	private static final int BTN_W = 200;
	private static final int BTN_H = 20;
	private static final int GAP = 4;
	private static final float BTN_RADIUS = 6.0F;
	private static final int FOOTER_H = 20;
	private static final int TITLE_BLOCK = 20;
	private static final int CARD_GAP = 14;
	/** Height of the button column (kept as CARD_H: the splash aligns its logo through menuLogoY). */
	private static final int CARD_H = BTN_H * 4 + GAP * 3;
	private static final String TITLE = "Nelian Client";

	private static final int TEXT = 0xE8EAF0;
	private static final int TEXT_DIM = 0x8A91A2;
	private static final int DANGER = 0xFF5A6E;

	private static final int ID_SINGLE = 1, ID_MULTI = 2, ID_ACCOUNTS = 3, ID_MODS = 4, ID_OPTIONS = 6, ID_QUIT = 7;

	private String openGLWarning1 = "";
	private String openGLWarning2 = field_96138_a;
	private String openGLWarningLink;

	private AccountPanel accountPanel;
	private final Animation menuIntro = new Animation(Easing.EASE_OUT_CUBIC, 260L);
	private boolean introPlayed;
	private long openedAt = -1L;
	private long lastFrame;

	private final List<Tile> tiles = new ArrayList<Tile>();
	private Tile quit;
	private Tile pressed;
	private final GlassStyle tileStyle = GlassStyle.control();

	private int cardX, cardY, cardW, cardH;

	/** One clickable glass element. */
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

		boolean contains(int mx, int my) {
			return mx >= x && my >= y && mx < x + w && my < y + h;
		}
	}

	public GuiMainMenu() {
		if (!GLContext.getCapabilities().OpenGL20 && !OpenGlHelper.areShadersSupported()) {
			this.openGLWarning1 = I18n.format("title.oldgl1");
			this.openGLWarning2 = I18n.format("title.oldgl2");
			this.openGLWarningLink = "https://help.mojang.com/customer/portal/articles/325948?ref=game";
		}
	}

	// ------------------------------------------------------------- logo (used by the splash)

	public static float getLogoAspect() {
		if (logoAspect > 0.0F) return logoAspect;
		try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(logo()).getInputStream()) {
			BufferedImage img = ImageIO.read(in);
			logoAspect = img.getWidth() / (float) img.getHeight();
		} catch (Exception e) {
			logger.error("logo.png okunamadi", e);
			logoAspect = 1.0F;
		}
		return logoAspect;
	}

	public static void drawLogo(Minecraft mc, float x, float y, float w, float h, float alpha) {
		if (alpha <= 0.0F) return;
		mc.getTextureManager().bindTexture(logo());
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(1.0F, 1.0F, 1.0F, Math.min(1.0F, alpha));
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer wr = tess.getWorldRenderer();
		wr.begin(7, DefaultVertexFormats.POSITION_TEX);
		wr.pos(x, y + h, 0).tex(0, 1).endVertex();
		wr.pos(x + w, y + h, 0).tex(1, 1).endVertex();
		wr.pos(x + w, y, 0).tex(1, 0).endVertex();
		wr.pos(x, y, 0).tex(0, 0).endVertex();
		tess.draw();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	public void completeSplashLogoHandoff() {
		this.menuIntro.setValue(1.0D);
	}

	// ------------------------------------------------------------------------- lifecycle

	@Override
	public void initGui() {
		if (accountPanel == null) accountPanel = new AccountPanel(8, 8);
		if (!introPlayed) {
			menuIntro.setValue(0.0);
			menuIntro.animateTo(0.0);
			openedAt = -1L;
			introPlayed = true;
		}
		this.buttonList.clear();
		if (tiles.isEmpty()) {
			tiles.add(new Tile(ID_SINGLE, I18n.format("menu.singleplayer")));
			tiles.add(new Tile(ID_MULTI, I18n.format("menu.multiplayer")));
			tiles.add(new Tile(ID_MODS, "Mods"));
			tiles.add(new Tile(ID_ACCOUNTS, "Accounts"));
			tiles.add(new Tile(ID_OPTIONS, I18n.format("menu.options").replace("...", "")));
			quit = new Tile(ID_QUIT, I18n.format("menu.quit"));
		}
		layout();
		this.mc.setConnectedToRealms(false);
	}

	/**
	 * Logo top for a screen of the given scaled height. Logo, title and card are centred as one
	 * group; the splash screen calls this too so its logo lands exactly where the menu draws it.
	 */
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

	private void layout() {
		cardW = Math.min(BTN_W, this.width - 24);
		cardH = CARD_H;
		cardY = titleBottom() + CARD_GAP;
		cardX = (this.width - cardW) / 2;

		int y = cardY;
		for (int k = 0; k < 3; k++) {
			place(tiles.get(k), cardX, y, cardW, BTN_H);
			y += BTN_H + GAP;
		}
		if (shouldShowAccountPanel()) {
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
	public void updateScreen() {
		if (accountPanel != null) accountPanel.update();
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = org.lwjgl.input.Mouse.getEventDWheel();
		if (wheel != 0 && accountPanel != null && shouldShowAccountPanel()) {
			int mx = org.lwjgl.input.Mouse.getEventX() * this.width / this.mc.displayWidth;
			int my = this.height - org.lwjgl.input.Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
			accountPanel.mouseWheel(mx, my, wheel);
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (accountPanel != null && shouldShowAccountPanel()) accountPanel.keyTyped(typedChar, keyCode);
	}

	@Override
	public void onGuiClosed() {
		this.introPlayed = false;
		this.pressed = null;
		if (accountPanel != null) accountPanel.onClosed();
	}

	// --------------------------------------------------------------------------- actions

	private void perform(int id) {
		switch (id) {
			case ID_SINGLE: this.mc.displayGuiScreen(new GuiSelectWorld(this)); break;
			case ID_MULTI: this.mc.displayGuiScreen(new GuiMultiplayer(this)); break;
			case ID_ACCOUNTS: this.mc.displayGuiScreen(new GuiAccounts(this)); break;
			case ID_MODS: this.mc.displayGuiScreen(new GuiNelianOverlay()); break;
			case ID_OPTIONS: this.mc.displayGuiScreen(new GuiOptions(this, this.mc.gameSettings)); break;
			case ID_QUIT: this.mc.shutdown(); break;
			default: break;
		}
	}

	@Override
	public void confirmClicked(boolean result, int id) {
		if (id == 13 && result) {
			try {
				Class<?> oclass = Class.forName("java.awt.Desktop");
				Object desktop = oclass.getMethod("getDesktop").invoke(null);
				oclass.getMethod("browse", URI.class).invoke(desktop, new URI(this.openGLWarningLink));
			} catch (Throwable t) {
				logger.error("Couldn't open link", t);
			}
		}
		this.mc.displayGuiScreen(this);
	}

	private boolean interactive() {
		return openedAt >= 0L && System.currentTimeMillis() - openedAt > 250L;
	}

	private Tile tileAt(int mx, int my) {
		if (quit != null && quit.contains(mx, my)) return quit;
		for (Tile t : tiles) if (t.contains(mx, my)) return t;
		return null;
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (accountPanel != null && shouldShowAccountPanel()
				&& accountPanel.mouseClicked(mouseX, mouseY, mouseButton, mc)) {
			return;
		}
		if (!interactive() || mouseButton != 0) return;
		Tile t = tileAt(mouseX, mouseY);
		if (t != null) {
			pressed = t;
			t.press.target(1.0F);
			return;
		}
		if (this.openGLWarning1.length() > 0 && mouseY < 30 && Math.abs(mouseX - this.width / 2) < 140) {
			GuiConfirmOpenLink gui = new GuiConfirmOpenLink(this, this.openGLWarningLink, 13, true);
			gui.disableSecurityWarning();
			this.mc.displayGuiScreen(gui);
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		if (pressed == null) return;
		Tile t = pressed;
		pressed = null;
		t.press.target(0.0F);
		if (t.contains(mouseX, mouseY)) {
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.create(CLICK, 1.0F));
			perform(t.id);
		}
	}

	// ----------------------------------------------------------------------------- drawing

	private float frameDelta() {
		long now = System.nanoTime();
		float dt = lastFrame == 0L ? 1.0F / 60.0F : (now - lastFrame) / 1.0E9F;
		lastFrame = now;
		return Math.max(0.0F, Math.min(dt, 0.05F));
	}

	private static float clamp01(float v) {
		return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
	}

	private static int argb(int rgb, float alpha) {
		return (Math.round(clamp01(alpha) * 255.0F) << 24) | (rgb & 0xFFFFFF);
	}

	private void text(String s, float x, float y, int rgb, float alpha) {
		if (alpha <= 0.02F) return;
		this.fontRendererObj.drawString(s, x, y, argb(rgb, alpha), false);
	}

	private boolean shouldShowAccountPanel() {
		if (accountPanel == null) return false;
		int apW = accountPanel.getWidth(), apH = accountPanel.getHeight();
		boolean fits = 8 + apW + EDGE_MARGIN <= this.width - 40 && 8 + apH + EDGE_MARGIN <= this.height;
		boolean overlapsCard = 8 < cardX + cardW && 8 + apW > cardX && 8 < cardY + cardH && 8 + apH > cardY;
		return fits && !overlapsCard;
	}

	private boolean shouldShowLogo() {
		float w = MENU_LOGO_H * getLogoAspect();
		return w + EDGE_MARGIN * 2 <= this.width && titleBottom() <= cardY;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		float dt = frameDelta();
		long now = System.currentTimeMillis();
		Nelianinfo.CheckBeta();
		if (!splashOwnsLogo) {
			menuIntro.animateTo(1.0);
			if (openedAt < 0L) openedAt = now;
		}
		// one shared fade for everything except the logo (which the splash may hand over)
		float a = openedAt < 0L ? 0.0F
				: (float) Easing.EASE_OUT_CUBIC.apply(clamp01((now - openedAt) / 300.0F));

		if (this.mc.theWorld != null) {
			this.drawGradientRect(0, 0, this.width, this.height, 0xC0101010, 0xD0101010);
		} else {
			GlobalMenuBackground.get().render(this, this.width, this.height);
		}
		LiquidGlass.captureBackdrop();

		boolean live = interactive();
		int mx = live ? mouseX : -10000;
		int my = live ? mouseY : -10000;

		if (shouldShowLogo()) drawHeader(a);
		drawCard(a, mx, my, dt);
		drawQuit(a, mx, my, dt);

		if (shouldShowAccountPanel() && a > 0.01F) {
			accountPanel.draw(mc, mx, my, this.height);
		}

		drawFooter(a);

		if (this.openGLWarning1 != null && !this.openGLWarning1.isEmpty()) {
			int w = Math.max(this.fontRendererObj.getStringWidth(openGLWarning1), this.fontRendererObj.getStringWidth(openGLWarning2)) + 16;
			LiquidGlass.draw((this.width - w) / 2.0F, 4, w, 26, 8, tileStyle.copy().tint(0x55401018).noHover());
			this.drawCenteredString(this.fontRendererObj, this.openGLWarning1, this.width / 2, 7, 0xFFFFFF);
			this.drawCenteredString(this.fontRendererObj, this.openGLWarning2, this.width / 2, 18, 0xFFFFFF);
		}
	}

	private void drawHeader(float a) {
		if (!splashOwnsLogo) {
			float h = MENU_LOGO_H;
			float w = h * getLogoAspect();
			drawLogo(this.mc, (this.width - w) / 2.0F, logoY(), w, h, (float) menuIntro.getValue());
		}
		float scale = 1.25F;
		float textW = this.fontRendererObj.getStringWidth(TITLE) * scale;
		GlStateManager.pushMatrix();
		GlStateManager.translate((this.width - textW) / 2.0F, logoY() + MENU_LOGO_H + 6.0F, 0.0F);
		GlStateManager.scale(scale, scale, 1.0F);
		text(TITLE, 0, 0, TEXT, a);
		GlStateManager.popMatrix();
	}

	private void drawCard(float a, int mx, int my, float dt) {
		if (a <= 0.01F) return;
		GlStateManager.pushMatrix();
		GlStateManager.translate(0.0F, (1.0F - a) * 4.0F, 0.0F);
		for (Tile t : tiles) if (t.w > 0) drawTile(t, a, mx, my, dt);
		GlStateManager.popMatrix();
	}

	/**
	 * Flat, borderless button: a faint rounded fill that brightens on hover and dims while pressed.
	 * No glass, shadow or rim light.
	 */
	private void drawTile(Tile t, float a, int mx, int my, float dt) {
		float hv = clamp01(t.hover.target(t.contains(mx, my) ? 1.0F : 0.0F).update(dt));
		float pr = clamp01(t.press.update(dt));
		int fill = UiTheme.mix(UiTheme.mix(0x14FFFFFF, 0x26FFFFFF, hv), 0x0CFFFFFF, pr);
		GuiStyle.rect(t.x, t.y, t.w, t.h, BTN_RADIUS, MenuStyle.alpha(fill, a));

		int col = UiTheme.mix(0xFFC4C8D2, 0xFFFFFFFF, hv);
		String label = this.fontRendererObj.trimStringToWidth(t.label, t.w - 10);
		float lx = t.x + (t.w - this.fontRendererObj.getStringWidth(label)) / 2.0F;
		text(label, lx, t.y + (t.h - 8) / 2.0F + 0.5F, col, a);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** Icon only at rest; a soft red fill appears on hover. */
	private void drawQuit(float a, int mx, int my, float dt) {
		if (a <= 0.01F) return;
		float hv = clamp01(quit.hover.target(quit.contains(mx, my) ? 1.0F : 0.0F).update(dt));
		quit.press.update(dt);
		if (hv > 0.01F) {
			GuiStyle.rect(quit.x, quit.y, quit.w, quit.h, BTN_RADIUS,
					MenuStyle.alpha(0x40000000 | (DANGER & 0xFFFFFF), a * hv));
		}
		int col = UiTheme.mix(0xFF9AA0AE, 0xFFFFFFFF, hv);
		Glyphs.power(quit.x + quit.w / 2.0F, quit.y + quit.h / 2.0F, 9.0F, argb(col, a));
		GlStateManager.enableBlend();
		GlStateManager.enableTexture2D();
	}

	private void drawFooter(float a) {
		if (a <= 0.01F) return;
		FontRenderer fr = this.fontRendererObj;
		String channel = Nelianinfo.isPre ? "Pre-release " : (Nelianinfo.isBeta ? "Beta " : "");
		String left = "Nelian " + channel + Nelianinfo.VERSION_NUMBER;
		String right = "Minecraft 1.8.9  /  Not affiliated with Mojang";
		int y = this.height - 14;
		text(left, 10, y, TEXT_DIM, a);
		text(right, this.width - 10 - fr.getStringWidth(right), y, TEXT_DIM, a * 0.8F);
	}
}

package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.NametagRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ColorPicker;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.Locale;

/** Settings for the Nametags mod (id 2): own nametag, text, background style and a live preview. */
public class GuiNametagSettings extends FittedScreen {

	private static final int screenwidth = NelianInterface.screenwidth;
	private static final int screenheight = NelianInterface.screenheight;
	private static final int cardwidth = NelianInterface.cardwidth;
	private static final int gap = NelianInterface.gap;
	private static final int cardheight = 34;
	private static final int ROW_GAP = 8;
	private static final int ANIM_MS = 200;

	// Layout, relative to the top of the scrolled content.
	private static final int PREVIEW_Y = 14, PREVIEW_H = 48;
	private static final int LABEL_DISPLAY = PREVIEW_Y + PREVIEW_H + 14;
	private static final int ROW_A = LABEL_DISPLAY + 16;
	private static final int ROW_B = ROW_A + cardheight + ROW_GAP;
	private static final int ROW_B2 = ROW_B + cardheight + ROW_GAP;
	private static final int LABEL_BG = ROW_B2 + cardheight + 16;
	private static final int ROW_C = LABEL_BG + 16;
	private static final int ROW_D = ROW_C + cardheight + ROW_GAP;
	private static final int ROW_E = ROW_D + cardheight + ROW_GAP;
	private static final int CONTENT_H = ROW_E + cardheight + 20;

	private static final int DRAG_NONE = 0, DRAG_SCALE = 1, DRAG_OPACITY = 2, DRAG_RADIUS = 3, DRAG_DISTANCE = 4;

	private final GuiScreen parent;
	private final ToggleRenderer toggleRenderer = new ToggleRenderer();
	private final long openTime = System.currentTimeMillis();

	private float scrollOffset, targetScroll, maxScroll;
	private final long[] scrollClock = new long[1];
	private int dragging = DRAG_NONE;

	private boolean colorPickerOpen;
	private ColorPicker colorPicker;

	public GuiNametagSettings(GuiScreen parent) {
		this.parent = parent;
	}

	private int panelX() { return (width - screenwidth) / 2; }
	private int panelY() { return (height - screenheight) / 2; }
	private int startX() { return panelX() + 20; }
	private int contentTop() { return panelY() + 60; }
	private int contentW() { return cardwidth * 3 + gap * 2; }
	private int colW() { return (contentW() - ROW_GAP) / 2; }
	private int colX(int col) { return startX() + col * (colW() + ROW_GAP); }
	private static int sliderX(int x) { return x + 110; }
	private static int sliderW(int w) { return w - 110 - 46; }

	private static boolean hudStyle() { return Nelianoptions.nametagBackground == NametagRenderer.STYLE_HUD; }
	private static boolean hasBackground() { return Nelianoptions.nametagBackground != NametagRenderer.STYLE_NONE; }

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		int pickerMouseX = mouseX, pickerMouseY = mouseY;
		if (colorPickerOpen) {
			mouseX = Integer.MIN_VALUE;
			mouseY = Integer.MIN_VALUE;
		}
		float t = Math.min(1f, (System.currentTimeMillis() - openTime) / (float) ANIM_MS);
		float ease = 1f - (1f - t) * (1f - t) * (1f - t);
		float sc = 0.97f + 0.03f * ease;

		int px = panelX(), py = panelY();
		maxScroll = Math.max(0, CONTENT_H - (screenheight - 75));
		scrollOffset = SmoothScroll.follow(scrollOffset, targetScroll, scrollClock);
		if (Math.abs(targetScroll - scrollOffset) < 0.1f) scrollOffset = targetScroll;
		scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

		rect(0, 0, width, height, GuiStyle.Theme.OVERLAY);

		GlStateManager.pushMatrix();
		GlStateManager.translate(px + screenwidth * 0.5f, py + screenheight * 0.5f, 0);
		GlStateManager.scale(sc, sc, 1);
		GlStateManager.translate(-(px + screenwidth * 0.5f), -(py + screenheight * 0.5f), 0);

		GuiStyle.drawBlurredPanel(px, py, screenwidth, screenheight, 12, GuiStyle.Theme.PANEL);
		GuiStyle.drawTitle("Nametags", px + 25, py + 20);

		int backSize = 35, backX = px + screenwidth - backSize - 15, backY = py + 10;
		boolean backHovered = mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize;
		GuiStyle.drawBackButton(mc.fontRendererObj, backX, backY, backSize, backHovered);

		int listY = py + 55;
		enableScissor(px, listY, screenwidth, screenheight - 65);
		GlStateManager.pushMatrix();
		GlStateManager.translate(0, -scrollOffset, 0);

		int top = contentTop();
		int my = (int) (mouseY + scrollOffset);

		sectionLabel("Preview", startX(), top);
		drawPreview(startX(), top + PREVIEW_Y, contentW(), PREVIEW_H);

		sectionLabel("Display", startX(), top + LABEL_DISPLAY);
		if (!Nelianoptions.nametagsEnabled) {
			String note = "Turn the mod on to use these settings in game.";
			mc.fontRendererObj.drawString(note, startX() + contentW() - mc.fontRendererObj.getStringWidth(note),
					top + LABEL_DISPLAY, GuiStyle.Theme.DESC);
		}
		toggleRow("Show Own Nametag", Nelianoptions.nametagShowOwn, colX(0), top + ROW_A, mouseX, my, 1, true);
		toggleRow("Text Shadow", Nelianoptions.nametagTextShadow, colX(1), top + ROW_A, mouseX, my, 2, true);
		toggleRow("Through Walls", Nelianoptions.nametagThroughWalls, colX(0), top + ROW_B, mouseX, my, 3, true);
		sliderRow("Scale", Nelianoptions.nametagScale, 0.5f, 1.5f,
				String.format(Locale.ROOT, "%.2fx", Nelianoptions.nametagScale), colX(1), top + ROW_B, mouseX, my, true);
		sliderRow("Max Distance", Nelianoptions.nametagMaxDistance, 8, 64,
				Nelianoptions.nametagMaxDistance + "m", colX(0), top + ROW_B2, mouseX, my, true);

		sectionLabel("Background", startX(), top + LABEL_BG);
		modeRow("Style", NametagRenderer.STYLE_NAMES[Nelianoptions.nametagBackground], colX(0), top + ROW_C, mouseX, my);
		sliderRow("Opacity", Nelianoptions.nametagBgOpacity, 0, 100,
				Nelianoptions.nametagBgOpacity + "%", colX(1), top + ROW_C, mouseX, my, hasBackground());
		colorRow("Color", 0xFF000000 | Nelianoptions.nametagBgColor, colX(0), top + ROW_D, mouseX, my, hasBackground());
		sliderRow("Corner Radius", Nelianoptions.nametagRadius, 0f, 5f,
				String.format(Locale.ROOT, "%.1f", Nelianoptions.nametagRadius), colX(1), top + ROW_D, mouseX, my, hudStyle());
		toggleRow("Border", Nelianoptions.nametagBorder, colX(0), top + ROW_E, mouseX, my, 4, hudStyle());

		GlStateManager.popMatrix();
		GL11.glDisable(GL11.GL_SCISSOR_TEST);
		GlStateManager.popMatrix();
		GlStateManager.color(1f, 1f, 1f, 1f);

		if (colorPickerOpen && colorPicker != null) {
			colorPicker.setPosition(panelX() + screenwidth / 2 - 150, panelY() + screenheight / 2 - 140);
			colorPicker.render(pickerMouseX, pickerMouseY);
		}
		GlStateManager.color(1f, 1f, 1f, 1f);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	// ------------------------------------------------------------------ rows

	private void drawPreview(int x, int y, int w, int h) {
		// Neutral mid-tone stands in for the world so both dark and light backgrounds read.
		rect(x, y, x + w, y + h, 0xFF5C616C);
		String name;
		boolean badge = false;
		if (mc.thePlayer != null) {
			name = mc.thePlayer.getDisplayName().getFormattedText();
			badge = NametagRenderer.hasBadge(mc.thePlayer, name);
		} else {
			name = mc.getSession().getUsername();
		}
		float s = 2.0f * Nelianoptions.nametagScale;
		GlStateManager.pushMatrix();
		GlStateManager.translate(x + w / 2.0f, y + h / 2.0f, 0);
		GlStateManager.scale(s, s, 1);
		GlStateManager.translate(0, -3.5f, 0);
		NametagRenderer.drawFlat(mc.fontRendererObj, name, badge);
		GlStateManager.popMatrix();
		GlStateManager.color(1f, 1f, 1f, 1f);
	}

	private void sectionLabel(String text, int x, int y) {
		mc.fontRendererObj.drawString(text.toUpperCase(Locale.ROOT), x, y, GuiStyle.Theme.DESC);
	}

	private void card(String label, int x, int y, int mouseX, int mouseY, boolean enabled) {
		boolean hover = enabled && inside(mouseX, mouseY, x, y);
		rect(x, y, x + colW(), y + cardheight, hover ? GuiStyle.Theme.CARD_HOVER : GuiStyle.Theme.CARD);
		mc.fontRendererObj.drawString(label, x + 12, y + (cardheight - 8) / 2, enabled ? GuiStyle.Theme.TEXT : GuiStyle.Theme.DESC);
	}

	private void toggleRow(String label, boolean value, int x, int y, int mouseX, int mouseY, int id, boolean enabled) {
		card(label, x, y, mouseX, mouseY, enabled);
		int tgX = x + colW() - ToggleRenderer.getWidth() - 10;
		int tgY = y + (cardheight - ToggleRenderer.getHeight()) / 2;
		toggleRenderer.draw(id, tgX, tgY, value, !enabled, mouseX, mouseY);
	}

	private void sliderRow(String label, float value, float min, float max, String text,
						   int x, int y, int mouseX, int mouseY, boolean enabled) {
		card(label, x, y, mouseX, mouseY, enabled);
		int sx = sliderX(x), sw = sliderW(colW());
		int trackY = y + cardheight / 2 - 2, trackH = 4;
		rect(sx, trackY, sx + sw, trackY + trackH, 0x44FFFFFF);
		float t = Math.max(0, Math.min(1, (value - min) / (max - min)));
		int filled = Math.round(sw * t);
		if (filled > 0) rect(sx, trackY, sx + filled, trackY + trackH, enabled ? GuiStyle.Theme.TOGGLE_ON : 0x66FFFFFF);
		int knobX = sx + filled - 4;
		rect(knobX, trackY - 4, knobX + 8, trackY + trackH + 4, enabled ? 0xFFFFFFFF : 0xFF9A9CA5);
		mc.fontRendererObj.drawString(text, x + colW() - 12 - mc.fontRendererObj.getStringWidth(text),
				y + (cardheight - 8) / 2, GuiStyle.Theme.DESC);
	}

	private void modeRow(String label, String value, int x, int y, int mouseX, int mouseY) {
		card(label, x, y, mouseX, mouseY, true);
		String text = "< " + value + " >";
		mc.fontRendererObj.drawString(text, x + colW() - 12 - mc.fontRendererObj.getStringWidth(text),
				y + (cardheight - 8) / 2, GuiStyle.Theme.TEXT);
	}

	private void colorRow(String label, int color, int x, int y, int mouseX, int mouseY, boolean enabled) {
		card(label, x, y, mouseX, mouseY, enabled);
		int box = cardheight - 14;
		int bx = x + colW() - box - 24, by = y + 7;
		rect(bx - 2, by - 2, bx + box + 2, by + box + 2, 0x33FFFFFF);
		rect(bx, by, bx + box, by + box, enabled ? color : (color & 0x00FFFFFF) | 0x66000000);
		mc.fontRendererObj.drawString("▾", bx + box + 8, by + 4, GuiStyle.Theme.DESC);
	}

	private boolean inside(int mx, int my, int x, int y) {
		return mx >= x && mx <= x + colW() && my >= y && my <= y + cardheight;
	}

	// ------------------------------------------------------------------ input

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (colorPickerOpen && colorPicker != null) {
			if (mouseButton == 0 && colorPicker.mouseClicked(mouseX, mouseY, mouseButton)) {
				colorPickerOpen = false;
				colorPicker = null;
				Nelianoptions.save();
			}
			return;
		}

		int px = panelX(), py = panelY();
		int backSize = 35, backX = px + screenwidth - backSize - 15, backY = py + 10;
		if (mouseButton == 0 && mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize) {
			close();
			return;
		}

		int top = contentTop();
		int my = mouseY + (int) scrollOffset;
		boolean inList = mouseY >= py + 55 && mouseY <= py + screenheight - 10;
		if (!inList) {
			super.mouseClicked(mouseX, mouseY, mouseButton);
			return;
		}

		// Style cycles both ways: left click forward, right click back.
		if (inside(mouseX, my, colX(0), top + ROW_C) && (mouseButton == 0 || mouseButton == 1)) {
			int n = NametagRenderer.STYLE_NAMES.length;
			Nelianoptions.nametagBackground = (Nelianoptions.nametagBackground + (mouseButton == 0 ? 1 : n - 1)) % n;
			Nelianoptions.save();
			return;
		}
		if (mouseButton != 0) {
			super.mouseClicked(mouseX, mouseY, mouseButton);
			return;
		}

		if (inside(mouseX, my, colX(0), top + ROW_A)) {
			Nelianoptions.nametagShowOwn = !Nelianoptions.nametagShowOwn;
		} else if (inside(mouseX, my, colX(1), top + ROW_A)) {
			Nelianoptions.nametagTextShadow = !Nelianoptions.nametagTextShadow;
		} else if (inside(mouseX, my, colX(0), top + ROW_B)) {
			Nelianoptions.nametagThroughWalls = !Nelianoptions.nametagThroughWalls;
		} else if (inside(mouseX, my, colX(1), top + ROW_B)) {
			startDrag(DRAG_SCALE, mouseX);
			return;
		} else if (inside(mouseX, my, colX(0), top + ROW_B2)) {
			startDrag(DRAG_DISTANCE, mouseX);
			return;
		} else if (hasBackground() && inside(mouseX, my, colX(1), top + ROW_C)) {
			startDrag(DRAG_OPACITY, mouseX);
			return;
		} else if (hasBackground() && inside(mouseX, my, colX(0), top + ROW_D)) {
			openColorPicker();
			return;
		} else if (hudStyle() && inside(mouseX, my, colX(1), top + ROW_D)) {
			startDrag(DRAG_RADIUS, mouseX);
			return;
		} else if (hudStyle() && inside(mouseX, my, colX(0), top + ROW_E)) {
			Nelianoptions.nametagBorder = !Nelianoptions.nametagBorder;
		} else {
			super.mouseClicked(mouseX, mouseY, mouseButton);
			return;
		}
		Nelianoptions.save();
	}

	private void openColorPicker() {
		colorPicker = new ColorPicker(panelX() + screenwidth / 2 - 150, panelY() + screenheight / 2 - 140,
				0xFF000000 | Nelianoptions.nametagBgColor);
		colorPicker.setListener(new ColorPicker.ColorChangeListener() {
			@Override
			public void onColorChanged(int newColor) {
				Nelianoptions.nametagBgColor = newColor & 0xFFFFFF;
			}
		});
		colorPickerOpen = true;
	}

	private void startDrag(int which, int mouseX) {
		dragging = which;
		applyDrag(mouseX);
	}

	private void applyDrag(int mouseX) {
		int col = dragging == DRAG_DISTANCE ? 0 : 1;
		float t = (mouseX - sliderX(colX(col))) / (float) sliderW(colW());
		t = Math.max(0, Math.min(1, t));
		switch (dragging) {
			case DRAG_SCALE:
				Nelianoptions.nametagScale = Math.round((0.5f + t) * 20f) / 20f;
				break;
			case DRAG_OPACITY:
				Nelianoptions.nametagBgOpacity = Math.round(t * 100f);
				break;
			case DRAG_RADIUS:
				Nelianoptions.nametagRadius = Math.round(t * 50f) / 10f;
				break;
			case DRAG_DISTANCE:
				Nelianoptions.nametagMaxDistance = 8 + Math.round(t * 56f);
				break;
			default:
				break;
		}
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (dragging != DRAG_NONE) applyDrag(mouseX);
		super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		if (dragging != DRAG_NONE) {
			dragging = DRAG_NONE;
			Nelianoptions.save();
		}
		super.mouseReleased(mouseX, mouseY, state);
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0 && !colorPickerOpen) {
			targetScroll = Math.max(0, Math.min(maxScroll, targetScroll - Math.signum(wheel) * 30));
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == Keyboard.KEY_ESCAPE) {
			if (colorPickerOpen) {
				colorPickerOpen = false;
				colorPicker = null;
				Nelianoptions.save();
				return;
			}
			close();
			return;
		}
		super.keyTyped(typedChar, keyCode);
	}

	private void close() {
		Nelianoptions.save();
		goBack(parent);
	}

	@Override
	public void onGuiClosed() {
		Nelianoptions.save();
		super.onGuiClosed();
	}

	@Override
	public boolean doesGuiPauseGame() { return false; }

	// ------------------------------------------------------------------ drawing helpers

	private void enableScissor(int x, int y, int w, int h) {
		int scale = new ScaledResolution(mc).getScaleFactor();
		GL11.glEnable(GL11.GL_SCISSOR_TEST);
		GuiStyle.scissor(this, x * scale, mc.displayHeight - (y + h) * scale, w * scale, h * scale);
	}

	private void rect(int x1, int y1, int x2, int y2, int color) {
		if (x1 == 0 && y1 == 0 && x2 == width && y2 == height) {
			client.Nelian.gui.BlurManager.backdrop();
			return;
		}
		int w = Math.abs(x2 - x1), h = Math.abs(y2 - y1);
		if (w == 0 || h == 0) return;
		GuiStyle.rect(Math.min(x1, x2), Math.min(y1, y2), w, h, (float) Math.min(8.0, Math.min(w, h) / 2.0), color);
	}
}

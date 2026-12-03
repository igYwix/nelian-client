package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ColorPicker;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import java.io.IOException;

public class GuiHitboxSettings extends FittedScreen {

	private static final int coloroverlay = GuiStyle.Theme.OVERLAY;
	private static final int backgroundcolor = GuiStyle.Theme.PANEL;
	private static final int cardbackground = GuiStyle.Theme.CARD;
	private static final int cardhover = GuiStyle.Theme.CARD_HOVER;
	private static final int toggleoncolor = GuiStyle.Theme.TOGGLE_ON;
	private static final int colortext = GuiStyle.Theme.TEXT;
	private static final int colordesc = GuiStyle.Theme.DESC;
	private static final int screenwidth = NelianInterface.screenwidth;
	private static final int screenheight = NelianInterface.screenheight;
	private static final int cardwidth = NelianInterface.cardwidth;
	private static final int cardheight = 34;
	private static final int gap = NelianInterface.gap;
	private static final int infoh = 14;

	private static final int THICKNESS_MIN = 1;
	private static final int THICKNESS_MAX = 5;

	private float scrollOffset = 0f;
	private final long[] scrollClock = new long[1];
	private float targetScroll = 0f;
	private float maxScroll = 0f;

	private long openTime;
	private static final int ANIM_MS = 200;

	private final GuiScreen parent;
	private final ToggleRenderer toggleRenderer = new ToggleRenderer();

	private boolean colorPickerOpen = false;
	private ColorPicker colorPicker;
	private int colorPickerX = 0;
	private int colorPickerY = 0;

	private boolean thicknessDragging = false;

	public GuiHitboxSettings(GuiScreen parent) {
		this.parent = parent;
		this.openTime = System.currentTimeMillis();
	}

	private int panelX() { return (width - screenwidth) / 2; }
	private int panelY() { return (height - screenheight) / 2; }

	private static final int ROW_GAP = 8;
	private static final int ROW_A = 26, LABEL_B = ROW_A + 34 + 16, ROW_B = LABEL_B + 16, ROW_C = ROW_B + 34 + ROW_GAP;

	private int contentW() { return cardwidth * 3 + gap * 2; }
	private int colW() { return (contentW() - ROW_GAP) / 2; }
	private int colX(int startX, int col) { return startX + col * (colW() + ROW_GAP); }
	private static int sliderX(int x) { return x + 110; }
	private static int sliderW(int w) { return w - 110 - 46; }

	private float computeContentHeight() {
		return ROW_C + cardheight + 20;
	}


	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		int pickerMouseX = mouseX;
		int pickerMouseY = mouseY;
		if (colorPickerOpen) {
			mouseX = Integer.MIN_VALUE;
			mouseY = Integer.MIN_VALUE;
		}
		float t = Math.min(1f, (System.currentTimeMillis() - openTime) / (float) ANIM_MS);
		float ease = 1f - (1f - t) * (1f - t) * (1f - t);
		float sc = 0.97f + 0.03f * ease;

		int px = panelX(), py = panelY();
		int contentHeight = screenheight - 75;
		float totalH = computeContentHeight();
		maxScroll = Math.max(0, totalH - contentHeight);

		scrollOffset = SmoothScroll.follow(scrollOffset, targetScroll, scrollClock);
		if (Math.abs(targetScroll - scrollOffset) < 0.1f) scrollOffset = targetScroll;
		scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

		drawSettingsRect(0, 0, width, height, coloroverlay);

		GlStateManager.pushMatrix();
		GlStateManager.translate(px + screenwidth * 0.5f, py + screenheight * 0.5f, 0);
		GlStateManager.scale(sc, sc, 1);
		GlStateManager.translate(-(px + screenwidth * 0.5f), -(py + screenheight * 0.5f), 0);

		GuiStyle.drawBlurredPanel(px, py, screenwidth, screenheight, 12, backgroundcolor);

		GuiStyle.drawTitle("Hitbox", px + 25, py + 20);

		int backSize = 35;
		int backX = px + screenwidth - backSize - 15;
		int backY = py + 10;
		boolean backHovered = mouseX >= backX && mouseX <= backX + backSize &&
				mouseY >= backY && mouseY <= backY + backSize;

		GuiStyle.drawBackButton(mc.fontRendererObj, backX, backY, backSize, backHovered);

		int listStartY = py + 55;
		int startX = px + 20;
		int contentW = cardwidth * 3 + gap * 2;

		enableScissor(px, listStartY, screenwidth, screenheight - 65);
		GlStateManager.pushMatrix();
		GlStateManager.translate(0, -scrollOffset, 0);

		int top = listStartY + 5;
		int cmy = (int) (mouseY + scrollOffset);

		drawSectionLabel("Appearance", startX, top);
		if (!Nelianoptions.hitboxUseCustomColor) {
			String note = "Turn on Solid Color to use a custom colour.";
			mc.fontRendererObj.drawString(note, startX + contentW() - mc.fontRendererObj.getStringWidth(note), top, colordesc);
		}
		int hitboxColor = componentsToColor(Nelianoptions.hitboxRed, Nelianoptions.hitboxGreen,
				Nelianoptions.hitboxBlue, Nelianoptions.hitboxAlpha);
		drawColorPickerRow("Color", hitboxColor, colX(startX, 0), top + ROW_A - 10, colW(), mouseX, cmy);
		drawSliderRow("Line Thickness", Nelianoptions.hitboxLineThickness, THICKNESS_MIN, THICKNESS_MAX,
				colX(startX, 1), top + ROW_A - 10, colW(), mouseX, cmy);

		drawSectionLabel("Display", startX, top + LABEL_B - 10);
		drawToggleRow("Solid Color", Nelianoptions.hitboxUseCustomColor, colX(startX, 0), top + ROW_B - 10, colW(), mouseX, cmy, 2);
		drawToggleRow("Eye Level", Nelianoptions.hitboxShowEyeHeight, colX(startX, 1), top + ROW_B - 10, colW(), mouseX, cmy, 3);
		drawToggleRow("Look Direction", Nelianoptions.hitboxShowLookVector, colX(startX, 0), top + ROW_C - 10, colW(), mouseX, cmy, 4);

		GlStateManager.popMatrix();
		disableScissor();

		GlStateManager.popMatrix();

		GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

		if (colorPickerOpen && colorPicker != null) {
			colorPicker.setPosition(colorPickerX, colorPickerY);
			colorPicker.render(pickerMouseX, pickerMouseY);
		}

		GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	private void enableScissor(int x, int y, int w, int h) {
		ScaledResolution sr = new ScaledResolution(this.mc);
		int scale = sr.getScaleFactor();
		GL11.glEnable(GL11.GL_SCISSOR_TEST);
		GuiStyle.scissor(this, x * scale, this.mc.displayHeight - (y + h) * scale, w * scale, h * scale);
	}

	private void disableScissor() {
		GL11.glDisable(GL11.GL_SCISSOR_TEST);
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0 && !colorPickerOpen) {
			targetScroll -= Math.signum(wheel) * 30;
			targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
		}
	}

	private void drawSectionLabel(String text, int x, int y) {
		mc.fontRendererObj.drawString(text.toUpperCase(), x, y, colordesc);
	}

	private int drawColorPickerRow(String label, int color, int x, int y, int w, int mouseX, int mouseY) {
		boolean hRow = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + cardheight;
		drawSettingsRect(x, y, x + w, y + cardheight, hRow ? cardhover : cardbackground);

		mc.fontRendererObj.drawString(label, x + 12, y + (cardheight - 8) / 2, colortext);

		int colorBoxSize = cardheight - 14;
		int colorBoxX = x + w - colorBoxSize - 24;
		int colorBoxY = y + 7;

		drawSettingsRect(colorBoxX - 2, colorBoxY - 2, colorBoxX + colorBoxSize + 2, colorBoxY + colorBoxSize + 2, 0x33FFFFFF);
		drawSettingsRect(colorBoxX, colorBoxY, colorBoxX + colorBoxSize, colorBoxY + colorBoxSize, color);

		mc.fontRendererObj.drawString("▾", colorBoxX + colorBoxSize + 8, colorBoxY + 4, colordesc);

		return y;
	}

	private int drawSliderRow(String label, float value, float min, float max, int x, int y, int w, int mouseX, int mouseY) {
		boolean hRow = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + cardheight;
		drawSettingsRect(x, y, x + w, y + cardheight, hRow ? cardhover : cardbackground);

		mc.fontRendererObj.drawString(label, x + 12, y + (cardheight - 8) / 2, colortext);

		int sliderX = sliderX(x);
		int sliderW = sliderW(w);
		int trackY = y + cardheight / 2 - 2;
		int trackH = 4;

		drawSettingsRect(sliderX, trackY, sliderX + sliderW, trackY + trackH, 0x44FFFFFF);

		float t = Math.max(0, Math.min(1, (value - min) / (max - min)));
		int filledW = Math.round(sliderW * t);
		if (filledW > 0) {
			drawSettingsRect(sliderX, trackY, sliderX + filledW, trackY + trackH, toggleoncolor);
		}

		int knobX = sliderX + filledW - 4;
		drawSettingsRect(knobX, trackY - 4, knobX + 8, trackY + trackH + 4, 0xFFFFFFFF);

		String text = String.format(java.util.Locale.ROOT, "%.1f", value);
		mc.fontRendererObj.drawString(text, x + w - 12 - mc.fontRendererObj.getStringWidth(text), y + (cardheight - 8) / 2, colordesc);

		return y;
	}

	private int drawToggleRow(String label, boolean value, int x, int y, int w, int mouseX, int mouseY, int id) {
		boolean hRow = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + cardheight;
		drawSettingsRect(x, y, x + w, y + cardheight, hRow ? cardhover : cardbackground);


		mc.fontRendererObj.drawString(label, x + 12, y + (cardheight - 8) / 2, colortext);

		int tgW = ToggleRenderer.getWidth();
		int tgH = ToggleRenderer.getHeight();
		int tgX = x + w - tgW - 10;
		int tgY = y + (cardheight - tgH) / 2;

		toggleRenderer.draw(id, tgX, tgY, value, false, mouseX, mouseY);

		return y;
	}

	private boolean inside(int mx, int my, int x, int y, int w) {
		return mx >= x && mx <= x + w && my >= y && my <= y + cardheight;
	}

	private void setThicknessFromMouse(int mouseX) {
		int x = colX(panelX() + 20, 1);
		float t = (mouseX - sliderX(x)) / (float) sliderW(colW());
		t = Math.max(0, Math.min(1, t));
		Nelianoptions.hitboxLineThickness = Math.round(THICKNESS_MIN + t * (THICKNESS_MAX - THICKNESS_MIN));
	}

	private int componentsToColor(float red, float green, float blue, float alpha) {
		int a = (int) (alpha * 255);
		int r = (int) (red * 255);
		int g = (int) (green * 255);
		int b = (int) (blue * 255);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (mouseButton != 0) {
			super.mouseClicked(mouseX, mouseY, mouseButton);
			return;
		}

		if (colorPickerOpen && colorPicker != null) {
			boolean closed = colorPicker.mouseClicked(mouseX, mouseY, mouseButton);
			if (closed) {
				colorPickerOpen = false;
				colorPicker = null;
				Nelianoptions.save();
			}
			return;
		}

		int px = panelX(), py = panelY();

		int backSize = 35;
		int backX = px + screenwidth - backSize - 15;
		int backY = py + 10;
		if (mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize) {
			Nelianoptions.save();
			Minecraft.getMinecraft().displayGuiScreen(parent);
			return;
		}

		int startX = px + 20;
		int adjustedMouseY = mouseY + (int) scrollOffset;
		int top = py + 55 + 5;
		int w = colW();
		int rowA = top + ROW_A - 10, rowB = top + ROW_B - 10, rowC = top + ROW_C - 10;

		if (inside(mouseX, adjustedMouseY, colX(startX, 0), rowA, w)) {
			int color = componentsToColor(Nelianoptions.hitboxRed, Nelianoptions.hitboxGreen,
					Nelianoptions.hitboxBlue, Nelianoptions.hitboxAlpha);
			colorPicker = new ColorPicker(colorPickerX, colorPickerY, color);
			colorPicker.setListener(new ColorPicker.ColorChangeListener() {
				@Override
				public void onColorChanged(int newColor) {
					Nelianoptions.hitboxRed = ((newColor >> 16) & 0xFF) / 255.0f;
					Nelianoptions.hitboxGreen = ((newColor >> 8) & 0xFF) / 255.0f;
					Nelianoptions.hitboxBlue = (newColor & 0xFF) / 255.0f;
					Nelianoptions.hitboxAlpha = ((newColor >> 24) & 0xFF) / 255.0f;
				}
			});
			colorPickerX = panelX() + screenwidth / 2 - 150;
			colorPickerY = panelY() + screenheight / 2 - 140;
			colorPickerOpen = true;
			return;
		}
		if (inside(mouseX, adjustedMouseY, colX(startX, 1), rowA, w)) {
			setThicknessFromMouse(mouseX);
			thicknessDragging = true;
			Nelianoptions.save();
			return;
		}
		if (inside(mouseX, adjustedMouseY, colX(startX, 0), rowB, w)) {
			Nelianoptions.hitboxUseCustomColor = !Nelianoptions.hitboxUseCustomColor;
			Nelianoptions.save();
			return;
		}
		if (inside(mouseX, adjustedMouseY, colX(startX, 1), rowB, w)) {
			Nelianoptions.hitboxShowEyeHeight = !Nelianoptions.hitboxShowEyeHeight;
			Nelianoptions.save();
			return;
		}
		if (inside(mouseX, adjustedMouseY, colX(startX, 0), rowC, w)) {
			Nelianoptions.hitboxShowLookVector = !Nelianoptions.hitboxShowLookVector;
			Nelianoptions.save();
			return;
		}

		super.mouseClicked(mouseX, mouseY, mouseButton);
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (thicknessDragging) setThicknessFromMouse(mouseX);
		super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		if (thicknessDragging) {
			thicknessDragging = false;
			Nelianoptions.save();
		}
		super.mouseReleased(mouseX, mouseY, state);
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == Keyboard.KEY_ESCAPE) {
			if (colorPickerOpen) {
				colorPickerOpen = false;
				colorPicker = null;
				return;
			}
			Nelianoptions.save();
			Minecraft.getMinecraft().displayGuiScreen(parent);
			return;
		}
		super.keyTyped(typedChar, keyCode);
	}

	@Override
	public void onGuiClosed() {
		if (!colorPickerOpen) {
			Nelianoptions.save();
		}
		super.onGuiClosed();
	}

	@Override
	public boolean doesGuiPauseGame() { return false; }

	private void drawSettingsRect(int x1, int y1, int x2, int y2, int color) {
		if (x1 == 0 && y1 == 0 && x2 == this.width && y2 == this.height) {
			net.minecraft.client.gui.Gui.drawRect(x1, y1, x2, y2, color);
			BlurManager.drawblur(BlurManager.radious);
			return;
		}
		int left = Math.min(x1, x2);
		int top = Math.min(y1, y2);
		int rectWidth = Math.abs(x2 - x1);
		int rectHeight = Math.abs(y2 - y1);
		if (rectWidth == 0 || rectHeight == 0) return;
		double radius = Math.min(8.0, Math.min(rectWidth, rectHeight) / 2.0);
		GuiStyle.rect(left, top, rectWidth, rectHeight, (float) radius, color);
	}
}
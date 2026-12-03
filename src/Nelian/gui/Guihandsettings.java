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

public class Guihandsettings extends FittedScreen {

	private static final int coloroverlay = GuiStyle.Theme.OVERLAY;
	private static final int colorbackground = GuiStyle.Theme.PANEL;
	private static final int colorcardbck = GuiStyle.Theme.CARD;
	private static final int colorcardhover = GuiStyle.Theme.CARD_HOVER;
	private static final int colortoggleon = GuiStyle.Theme.TOGGLE_ON;
	private static final int colortitle = GuiStyle.Theme.TEXT;
	private static final int colordesc = GuiStyle.Theme.DESC;

	private static final int panelwidth = NelianInterface.screenwidth;
	private static final int panelheight = NelianInterface.screenheight;
	private static final int cardwidth = NelianInterface.cardwidth;
	private static final int cardheight = 38;
	private static final int gap = NelianInterface.gap;

	private static final String[] texts = { "Item Scale", "Arm Scale", "Height", "Distance" };
	private static final int[] min = { 10, 10, -50, -50 };
	private static final int[] max = { 300, 300, 50, 50 };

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

	private String draggingSlider = null;
	private final GuiSlider[] sliders = { new GuiSlider(), new GuiSlider(), new GuiSlider(), new GuiSlider(),
			new GuiSlider(), new GuiSlider() };

	public Guihandsettings(GuiScreen parent) {
		this.parent = parent;
		this.openTime = System.currentTimeMillis();
	}

	@Override
	public void initGui() {
		this.openTime = System.currentTimeMillis();
	}

	private int panelX() {
		return (width - panelwidth) / 2;
	}

	private int panelY() {
		return (height - panelheight) / 2;
	}

	private int contentW() {
		return cardwidth * 3 + gap * 2;
	}

	private static final int ROW_GAP = 8;

	/** Slots: 0-3 size/position sliders, 4-6 toggles, 7 colour, 8-9 wave sliders. Two per row. */
	private int colW() {
		return (contentW() - ROW_GAP) / 2;
	}

	private int slotX(int slot) {
		return panelX() + 20 + (slot % 2) * (colW() + ROW_GAP);
	}

	private int slotY(int slot) {
		int row = slot / 2;
		int y = panelY() + 55 + 5 + 14 + row * (cardheight + ROW_GAP);
		if (row >= 1) y += 16;
		if (row >= 2) y += 16;
		return y;
	}

	private boolean inSlot(int mx, int my, int slot) {
		int x = slotX(slot), y = slotY(slot);
		return mx >= x && mx <= x + colW() && my >= y && my <= y + cardheight;
	}

	private float computeContentHeight() {
		return slotY(9) + cardheight + 20 - (panelY() + 55);
	}

	private int getValue(int i) {
		switch (i) {
		case 0: return Nelianoptions.handItemScale;
		case 1: return Nelianoptions.handArmScale;
		case 2: return Nelianoptions.handHeight;
		default: return Nelianoptions.handDistance;
		}
	}

	private void setValue(int i, int v) {
		switch (i) {
		case 0: Nelianoptions.handItemScale = v; break;
		case 1: Nelianoptions.handArmScale = v; break;
		case 2: Nelianoptions.handHeight = v; break;
		default: Nelianoptions.handDistance = v; break;
		}
	}

	private String valueText(int i) {
		int v = getValue(i);
		if (i < 2) return v + "%";
		return v > 0 ? "+" + v : String.valueOf(v);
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
		int viewH = panelheight - 75;

		maxScroll = Math.max(0, computeContentHeight() - viewH);
		scrollOffset = SmoothScroll.follow(scrollOffset, targetScroll, scrollClock);
		if (Math.abs(targetScroll - scrollOffset) < 0.1f) scrollOffset = targetScroll;
		scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

		drawRect(0, 0, width, height, coloroverlay);
		BlurManager.drawblur(BlurManager.radious);

		GlStateManager.pushMatrix();
		GlStateManager.translate(px + panelwidth * 0.5f, py + panelheight * 0.5f, 0);
		GlStateManager.scale(sc, sc, 1);
		GlStateManager.translate(-(px + panelwidth * 0.5f), -(py + panelheight * 0.5f), 0);

		GuiStyle.drawBlurredPanel(px, py, panelwidth, panelheight, 12, colorbackground);

		GuiStyle.drawTitle("Better First Person", px + 25, py + 20);

		int backSize = 35;
		int backX = px + panelwidth - backSize - 15;
		int backY = py + 10;
		boolean backHovered = mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY
				&& mouseY <= backY + backSize;

		GuiStyle.drawBackButton(mc.fontRendererObj, backX, backY, backSize, backHovered);

		int listStartY = py + 55;
		int startX = px + 20;
		int contentW = contentW();

		enableScissor(px, listStartY, panelwidth, panelheight - 65);
		GlStateManager.pushMatrix();
		GlStateManager.translate(0, -scrollOffset, 0);

		int cmy = (int) (mouseY + scrollOffset);
		int w = colW();

		drawSectionLabel("Size", startX, slotY(0) - 14);
		drawSectionLabel("Position", startX, slotY(2) - 14);
		drawSectionLabel("Options", startX, slotY(4) - 14);
		for (int i = 0; i < 4; i++) {
			sliders[i].draw(mc.fontRendererObj, texts[i], valueText(i), getValue(i), min[i], max[i],
					slotX(i), slotY(i), w, cardheight, mouseX, cmy);
		}
		drawToggleRow("Better Hand", "Custom first person renderer.",
				Nelianoptions.betterHandEnabled, slotX(4), slotY(4), w, mouseX, cmy, 0);
		drawToggleRow("Wave Overlay", "Animated wave on the hand.",
				Nelianoptions.overlayEnabled, slotX(5), slotY(5), w, mouseX, cmy, 1);
		drawToggleRow("Movement Reaction", "Wave reacts to movement.",
				Nelianoptions.overlayMovementReaction, slotX(6), slotY(6), w, mouseX, cmy, 2);
		drawColorPickerRow("Wave Color", slotX(7), slotY(7), w, mouseX, cmy);
		int speed = Math.round(Nelianoptions.overlaySpeed);
		int intensity = Math.round(Nelianoptions.overlayIntensity);
		sliders[4].draw(mc.fontRendererObj, "Wave Speed", String.valueOf(speed), speed, 10, 500,
				slotX(8), slotY(8), w, cardheight, mouseX, cmy);
		sliders[5].draw(mc.fontRendererObj, "Wave Intensity", String.valueOf(intensity), intensity, 0, 100,
				slotX(9), slotY(9), w, cardheight, mouseX, cmy);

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

	private int drawToggleRow(String label, String desc, boolean value, int x, int y, int w,
			int mouseX, int mouseY, int id) {
		boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + cardheight;
		drawSettingsRect(x, y, x + w, y + cardheight, hover ? colorcardhover : colorcardbck);

		mc.fontRendererObj.drawString(label, x + 12, y + 9, colortitle);
		mc.fontRendererObj.drawString(mc.fontRendererObj.trimStringToWidth(desc, w - 64), x + 12, y + 22, colordesc);

		int tgW = ToggleRenderer.getWidth();
		int tgH = ToggleRenderer.getHeight();
		int tgX = x + w - tgW - 12;
		int tgY = y + (cardheight - tgH) / 2;

		toggleRenderer.draw(id, tgX, tgY, value, false, mouseX, mouseY);

		return y;
	}

	private int drawColorPickerRow(String label, int x, int y, int w, int mouseX, int mouseY) {
		boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + cardheight;
		drawSettingsRect(x, y, x + w, y + cardheight, hover ? colorcardhover : colorcardbck);

		mc.fontRendererObj.drawString(label, x + 12, y + (cardheight - 8) / 2, colortitle);

		int colorBoxSize = cardheight - 16;
		int colorBoxX = x + w - colorBoxSize - 24;
		int colorBoxY = y + 8;
		int color = 0xFF000000 | (Nelianoptions.overlayRed << 16) | (Nelianoptions.overlayGreen << 8) | Nelianoptions.overlayBlue;

		drawSettingsRect(colorBoxX - 2, colorBoxY - 2, colorBoxX + colorBoxSize + 2, colorBoxY + colorBoxSize + 2, 0x33FFFFFF);
		drawSettingsRect(colorBoxX, colorBoxY, colorBoxX + colorBoxSize, colorBoxY + colorBoxSize, color);
		mc.fontRendererObj.drawString("▾", colorBoxX + colorBoxSize + 6, colorBoxY + 4, colordesc);

		return y;
	}

	private void handleSliderDrag(int mouseX, int i) {
		setValue(i, GuiSlider.valueFromMouse(mouseX, slotX(i), colW(), min[i], max[i]));
	}

	private void handleMiniSliderDrag(int mouseX, int id) {
		int slot = id == 100 ? 8 : 9;
		if (id == 100) Nelianoptions.overlaySpeed = GuiSlider.valueFromMouse(mouseX, slotX(slot), colW(), 10, 500);
		else Nelianoptions.overlayIntensity = GuiSlider.valueFromMouse(mouseX, slotX(slot), colW(), 0, 100);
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
		int backX = px + panelwidth - backSize - 15;
		int backY = py + 10;
		if (mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize) {
			Nelianoptions.save();
			Minecraft.getMinecraft().displayGuiScreen(parent);
			return;
		}

		int cmy = (int) (mouseY + scrollOffset);
		int startX = px + 20;
		int contentW = contentW();
		int listStartY = py + 55;

		for (int i = 0; i < 4; i++) {
			if (GuiSlider.hitTest(mouseX, cmy, slotX(i), slotY(i), colW(), cardheight,
					sliders[i].getRenderedValue(getValue(i)), min[i], max[i])) {
				draggingSlider = String.valueOf(i);
				handleSliderDrag(mouseX, i);
				return;
			}
		}

		for (int i = 0; i < 3; i++) {
			if (inSlot(mouseX, cmy, 4 + i)) {
				if (i == 0) Nelianoptions.betterHandEnabled = !Nelianoptions.betterHandEnabled;
				else if (i == 1) Nelianoptions.overlayEnabled = !Nelianoptions.overlayEnabled;
				else Nelianoptions.overlayMovementReaction = !Nelianoptions.overlayMovementReaction;
				Nelianoptions.save();
				return;
			}
		}

		if (inSlot(mouseX, cmy, 7)) {
			int initColor = 0xFF000000 | (Nelianoptions.overlayRed << 16)
					| (Nelianoptions.overlayGreen << 8) | Nelianoptions.overlayBlue;
			colorPicker = new ColorPicker(colorPickerX, colorPickerY, initColor);
			colorPicker.setListener(new ColorPicker.ColorChangeListener() {
				@Override
				public void onColorChanged(int newColor) {
					Nelianoptions.overlayRed = (newColor >> 16) & 0xFF;
					Nelianoptions.overlayGreen = (newColor >> 8) & 0xFF;
					Nelianoptions.overlayBlue = newColor & 0xFF;
				}
			});
			colorPickerX = panelX() + panelwidth / 2 - 150;
			colorPickerY = panelY() + panelheight / 2 - 140;
			colorPickerOpen = true;
			return;
		}

		for (int i = 0; i < 2; i++) {
			if (inSlot(mouseX, cmy, 8 + i)) {
				draggingSlider = String.valueOf(100 + i);
				handleMiniSliderDrag(mouseX, 100 + i);
				return;
			}
		}

		super.mouseClicked(mouseX, mouseY, mouseButton);
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (clickedMouseButton == 0 && draggingSlider != null) {
			try {
				int id = Integer.parseInt(draggingSlider);
				if (id < 100) handleSliderDrag(mouseX, id);
				else handleMiniSliderDrag(mouseX, id);
			} catch (NumberFormatException ignored) {}
		}
		super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		if (state == 0 && draggingSlider != null) {
			draggingSlider = null;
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
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void onGuiClosed() {
		if (!colorPickerOpen) {
			Nelianoptions.save();
		}
		super.onGuiClosed();
	}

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
		if (rectWidth == 0 || rectHeight == 0)
			return;
		double radius = Math.min(8.0, Math.min(rectWidth, rectHeight) / 2.0);
		GuiStyle.rect(left, top, rectWidth, rectHeight, (float) radius, color);
	}
}
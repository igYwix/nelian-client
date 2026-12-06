package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.ModManager;
import client.Nelian.mods.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ColorPicker;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Settings page for mods whose options are {@link Setting}s, drawn exactly like the hand-written
 * pages (Hitbox, CPS): glass window, title, back button, section labels and a two-column grid of
 * compact rows (colour box, slider, toggle, option switcher). Changes are saved through ModManager.
 *
 * <pre>
 * new GuiSettingGrid(parent, "Block Overlay")
 *         .section("Outline", OUTLINE_COLOR, OUTLINE_WIDTH)
 *         .section("Fill", FILL, FILL_COLOR);
 * </pre>
 */
public class GuiSettingGrid extends FittedScreen {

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
	private static final int gap = NelianInterface.gap;
	private static final int cardheight = 34;
	private static final int ROW_GAP = 8;
	private static final int LABEL_H = 16;
	private static final int ANIM_MS = 200;
	/** Text rows: full width, field plus a hint/error line. */
	private static final int TEXT_H = 48;
	private static final int ERROR_COLOR = 0xFFFF6B6B;

	private static final class Section {
		final String label;
		final Setting<?>[] settings;
		Section(String label, Setting<?>[] settings) { this.label = label; this.settings = settings; }
	}

	/** One laid-out row (content coordinates, before scrolling). */
	private static final class Row {
		final Setting<?> setting;
		final int index, x, y, w, h;
		Row(Setting<?> setting, int index, int x, int y, int w, int h) {
			this.setting = setting; this.index = index; this.x = x; this.y = y; this.w = w; this.h = h;
		}
	}

	private static final class Label {
		final String text; final int y;
		Label(String text, int y) { this.text = text; this.y = y; }
	}

	private final GuiScreen parent;
	private final String title;
	private final List<Section> sections = new ArrayList<>();
	private final ToggleRenderer toggleRenderer = new ToggleRenderer();

	private final List<Row> rows = new ArrayList<>();
	private final List<Label> labels = new ArrayList<>();
	private int contentBottom;

	private float scrollOffset = 0f, targetScroll = 0f, maxScroll = 0f;
	private final long[] scrollClock = new long[1];
	private long openTime;

	private Setting.Slider dragging;
	private int draggingX, draggingW;
	private boolean colorPickerOpen = false;
	private ColorPicker colorPicker;
	private int colorPickerX = 0, colorPickerY = 0;
	/** Text setting being edited and its uncommitted text (only valid text is stored). */
	private Setting.Text editing;
	private String draft = "";

	// Embedded in the mod menu (GuiNelianOverlay): drawn into a content rect, no window/title/back.
	private boolean embedded;
	private int ex, ey, ew, eh;
	private float fade = 1.0F;
	private Runnable onClose;

	/** Draw inside the given rect of another screen instead of as a full screen. */
	GuiSettingGrid embed(int x, int y, int w, int h, Runnable onClose) {
		this.embedded = true;
		this.ex = x; this.ey = y; this.ew = w; this.eh = h;
		this.onClose = onClose;
		return this;
	}

	String getTitle() { return title; }

	/** True while a text field or the colour picker wants the keyboard / all clicks. */
	boolean isCapturingInput() { return editing != null || colorPickerOpen; }

	boolean isColorPickerOpen() { return colorPickerOpen; }

	private int c(int argb) {
		if (fade >= 1.0F) return argb;
		return (Math.round((argb >>> 24) * Math.max(0.0F, fade)) << 24) | (argb & 0xFFFFFF);
	}

	private void str(String text, float x, float y, int color) {
		int col = c(color | (color >>> 24 == 0 ? 0xFF000000 : 0));
		if ((col >>> 24) < 5) return; // the font renderer draws alpha < 4 as opaque
		mc.fontRendererObj.drawString(text, x, y, col, false);
	}

	public GuiSettingGrid(GuiScreen parent, String title) {
		this.parent = parent;
		this.title = title;
		this.openTime = System.currentTimeMillis();
	}

	public GuiSettingGrid section(String label, Setting<?>... settings) {
		sections.add(new Section(label, settings));
		return this;
	}

	@Override
	public void initGui() {
		this.openTime = System.currentTimeMillis();
		Keyboard.enableRepeatEvents(true);
	}

	private int panelX() { return (width - screenwidth) / 2; }
	private int panelY() { return (height - screenheight) / 2; }
	private int contentW() { return embedded ? ew - 10 : cardwidth * 3 + gap * 2; }
	private int colW() { return (contentW() - ROW_GAP) / 2; }
	private static int sliderX(int x) { return x + 110; }
	private static int sliderW(int w) { return w - 110 - 46; }

	/** Same positions for drawing and clicking. */
	private void layout() {
		rows.clear();
		labels.clear();
		int startX = embedded ? ex : panelX() + 20;
		int y = embedded ? ey - 10 : panelY() + 55 + 5 - 10;
		int index = 0;
		for (Section s : sections) {
			labels.add(new Label(s.label, y + 10));
			y += LABEL_H;
			int col = 0, rowH = cardheight;
			for (int i = 0; i < s.settings.length; i++) {
				boolean wide = s.settings[i] instanceof Setting.Text;
				if (i > 0 && (col == 0 || wide)) {
					y += rowH + ROW_GAP;
					col = 0;
					rowH = cardheight;
				}
				int h = wide ? TEXT_H : cardheight;
				rows.add(new Row(s.settings[i], index++, startX + col * (colW() + ROW_GAP), y + 10, wide ? contentW() : colW(), h));
				rowH = Math.max(rowH, h);
				col = wide ? 0 : (col + 1) % 2;
			}
			y += rowH + ROW_GAP + 8;
		}
		contentBottom = y + 10;
	}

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

		layout();
		int px = panelX(), py = panelY();
		maxScroll = Math.max(0, (contentBottom - (py + 55)) + 10 - (screenheight - 75));
		scrollOffset = SmoothScroll.follow(scrollOffset, targetScroll, scrollClock);
		scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

		if (dragging != null) setSlider(dragging, mouseX == Integer.MIN_VALUE ? pickerMouseX : mouseX, draggingX, draggingW);

		drawSettingsRect(0, 0, width, height, coloroverlay);

		GlStateManager.pushMatrix();
		GlStateManager.translate(px + screenwidth * 0.5f, py + screenheight * 0.5f, 0);
		GlStateManager.scale(sc, sc, 1);
		GlStateManager.translate(-(px + screenwidth * 0.5f), -(py + screenheight * 0.5f), 0);

		GuiStyle.drawBlurredPanel(px, py, screenwidth, screenheight, 12, backgroundcolor);
		GuiStyle.drawTitle(title, px + 25, py + 20);

		int backSize = 35, backX = px + screenwidth - backSize - 15, backY = py + 10;
		GuiStyle.drawBackButton(mc.fontRendererObj, backX, backY, backSize,
				mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize);

		enableScissor(px, py + 55, screenwidth, screenheight - 65);
		GlStateManager.pushMatrix();
		GlStateManager.translate(0, -scrollOffset, 0);
		int cmy = (int) (mouseY + scrollOffset);

		int startX = px + 20;
		for (Label l : labels) mc.fontRendererObj.drawString(l.text.toUpperCase(Locale.ROOT), startX, l.y, colordesc);
		for (Row r : rows) drawRow(r, mouseX, cmy);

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

	/** Draws the rows into the embed rect; {@code alpha} fades everything (tab transitions). */
	void drawEmbedded(int mouseX, int mouseY, float alpha) {
		this.fade = alpha;
		toggleRenderer.alpha = alpha;
		int pickerMouseX = mouseX, pickerMouseY = mouseY;
		if (colorPickerOpen) {
			mouseX = Integer.MIN_VALUE;
			mouseY = Integer.MIN_VALUE;
		}
		layout();
		maxScroll = Math.max(0, contentBottom - (ey + eh) + 4);
		scrollOffset = SmoothScroll.follow(scrollOffset, targetScroll, scrollClock);
		scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
		if (dragging != null) setSlider(dragging, mouseX == Integer.MIN_VALUE ? pickerMouseX : mouseX, draggingX, draggingW);

		int scale = new ScaledResolution(this.mc).getScaleFactor();
		GL11.glEnable(GL11.GL_SCISSOR_TEST);
		GL11.glScissor(ex * scale, this.mc.displayHeight - (ey + eh) * scale, ew * scale, eh * scale);
		GlStateManager.pushMatrix();
		GlStateManager.translate(0, -scrollOffset, 0);
		int cmy = mouseY == Integer.MIN_VALUE ? mouseY : (int) (mouseY + scrollOffset);
		for (Label l : labels) str(l.text.toUpperCase(Locale.ROOT), ex, l.y, colordesc);
		for (Row r : rows) drawRow(r, mouseX, cmy);
		GlStateManager.popMatrix();
		GL11.glDisable(GL11.GL_SCISSOR_TEST);
		GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

		if (colorPickerOpen && colorPicker != null) {
			colorPicker.setPosition(colorPickerX, colorPickerY);
			colorPicker.render(pickerMouseX, pickerMouseY);
		}
		GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
		toggleRenderer.alpha = 1.0F;
		this.fade = 1.0F;
	}

	void embeddedWheel(int wheel) {
		if (wheel == 0 || colorPickerOpen) return;
		targetScroll -= Math.signum(wheel) * 30;
		targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
	}

	// ------------------------------------------------------------------ rows

	private void drawRow(Row r, int mouseX, int mouseY) {
		int x = r.x, y = r.y, w = r.w;
		boolean hover = inside(mouseX, mouseY, r);
		drawSettingsRect(x, y, x + w, y + r.h, c(hover ? cardhover : cardbackground));
		str(r.setting.name, x + 12, y + (cardheight - 8) / 2, colortext);

		if (r.setting instanceof Setting.Text) {
			drawTextRow(r, (Setting.Text) r.setting, mouseX, mouseY);
		} else if (r.setting instanceof Setting.Bool) {
			int tgX = x + w - ToggleRenderer.getWidth() - 10;
			int tgY = y + (cardheight - ToggleRenderer.getHeight()) / 2;
			toggleRenderer.draw(r.index, tgX, tgY, ((Setting.Bool) r.setting).isOn(), false, mouseX, mouseY);
		} else if (r.setting instanceof Setting.Slider) {
			Setting.Slider s = (Setting.Slider) r.setting;
			int sx = sliderX(x), sw = sliderW(w), trackY = y + cardheight / 2 - 2, trackH = 4;
			drawSettingsRect(sx, trackY, sx + sw, trackY + trackH, c(0x44FFFFFF));
			int filled = Math.round(sw * s.progress());
			if (filled > 0) drawSettingsRect(sx, trackY, sx + filled, trackY + trackH, c(toggleoncolor));
			int knobX = sx + filled - 4;
			drawSettingsRect(knobX, trackY - 4, knobX + 8, trackY + trackH + 4, c(0xFFFFFFFF));
			String text = s.step >= 1f ? String.valueOf(s.getInt()) : String.format(Locale.ROOT, "%.1f", s.getFloat());
			if (s.max == 100f && s.step >= 1f) text += "%";
			str(text, x + w - 12 - mc.fontRendererObj.getStringWidth(text), y + (cardheight - 8) / 2, colordesc);
		} else if (r.setting instanceof Setting.Color) {
			int c = ((Setting.Color) r.setting).argb();
			int box = cardheight - 14, bx = x + w - box - 24, by = y + 7;
			drawSettingsRect(bx - 2, by - 2, bx + box + 2, by + box + 2, c(0x33FFFFFF));
			drawSettingsRect(bx, by, bx + box, by + box, c(c | ((c >>> 24) < 0x40 ? 0x40000000 : 0)));
			str("▾", bx + box + 8, by + 4, colordesc);
		} else if (r.setting instanceof Setting.Mode) {
			Setting.Mode m = (Setting.Mode) r.setting;
			String value = m.get();
			int vw = mc.fontRendererObj.getStringWidth(value);
			int chipW = Math.max(70, vw + 34), chipX = x + w - chipW - 8, chipY = y + 7, chipH = cardheight - 14;
			drawSettingsRect(chipX, chipY, chipX + chipW, chipY + chipH, c(0x22FFFFFF));
			int ty = y + (cardheight - 8) / 2;
			str("‹", chipX + 6, ty, colordesc);
			str("›", chipX + chipW - 10, ty, colordesc);
			str(value, chipX + (chipW - vw) / 2, ty, colortext);
		}
	}

	private static int fieldX(Row r) { return r.x + 110; }
	private static int fieldW(Row r) { return r.w - 110 - 12; }

	private void drawTextRow(Row r, Setting.Text s, int mouseX, int mouseY) {
		boolean active = editing == s;
		String text = active ? draft : s.get();
		String error = active ? s.error(draft.trim()) : null;
		int fx = fieldX(r), fw = fieldW(r), fy = r.y + 7, fh = 20;
		boolean hover = mouseX >= fx && mouseX <= fx + fw && mouseY >= fy && mouseY <= fy + fh;
		if (active) drawSettingsRect(fx - 1, fy - 1, fx + fw + 1, fy + fh + 1, c(error != null ? ERROR_COLOR : toggleoncolor));
		drawSettingsRect(fx, fy, fx + fw, fy + fh, c(active ? 0xFF1A1B21 : hover ? 0x33FFFFFF : 0x22FFFFFF));
		String shown = mc.fontRendererObj.trimStringToWidth(text, fw - 14, true);
		int tx = fx + 7, ty = fy + (fh - 8) / 2;
		str(shown, tx, ty, colortext);
		if (active && (System.currentTimeMillis() / 500) % 2 == 0) {
			int cx = tx + mc.fontRendererObj.getStringWidth(shown) + 1;
			drawSettingsRect(cx, ty - 1, cx + 1, ty + 9, c(colortext));
		}
		String hint = error != null ? error
				: active ? text.length() + "/" + s.maxLength + "  ·  Enter to finish"
				: s.hint();
		str(hint, fx, fy + fh + 6, error != null ? ERROR_COLOR : colordesc);
	}

	private void startEditing(Setting.Text s) {
		editing = s;
		draft = s.get();
	}

	/** Leaves the field; the last valid text was already stored while typing. */
	private void stopEditing() {
		if (editing == null) return;
		editing = null;
		draft = "";
		ModManager.save();
	}

	private void editDraft(String next) {
		if (next.length() > editing.maxLength) next = next.substring(0, editing.maxLength);
		draft = next;
		if (editing.error(draft.trim()) == null) editing.set(draft);
	}

	private static boolean inside(int mx, int my, Row r) {
		return mx >= r.x && mx <= r.x + r.w && my >= r.y && my <= r.y + r.h;
	}

	private static void setSlider(Setting.Slider s, int mouseX, int rowX, int rowW) {
		float t = (mouseX - sliderX(rowX)) / (float) sliderW(rowW);
		t = Math.max(0, Math.min(1, t));
		s.set(s.min + t * (s.max - s.min));
	}

	// ------------------------------------------------------------------ input

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0 && !colorPickerOpen) {
			targetScroll -= Math.signum(wheel) * 30;
			targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
		}
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (colorPickerOpen && colorPicker != null) {
			if (mouseButton == 0 && colorPicker.mouseClicked(mouseX, mouseY, mouseButton)) {
				colorPickerOpen = false;
				colorPicker = null;
				ModManager.save();
			}
			return;
		}
		stopEditing();
		if (mouseButton != 0 && mouseButton != 1) {
			if (!embedded) super.mouseClicked(mouseX, mouseY, mouseButton);
			return;
		}

		int px = panelX(), py = panelY();
		int backSize = 35, backX = px + screenwidth - backSize - 15, backY = py + 10;
		if (!embedded && mouseButton == 0 && mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize) {
			close();
			return;
		}
		if (embedded ? (mouseX < ex || mouseX > ex + ew || mouseY < ey || mouseY > ey + eh)
				: (mouseY < py + 55 || mouseY > py + screenheight - 10)) {
			if (!embedded) super.mouseClicked(mouseX, mouseY, mouseButton);
			return;
		}

		layout();
		int my = (int) (mouseY + scrollOffset);
		for (Row r : rows) {
			if (!inside(mouseX, my, r)) continue;
			Setting<?> s = r.setting;
			if (s instanceof Setting.Mode) {
				Setting.Mode m = (Setting.Mode) s;
				if (mouseButton == 1) m.previous(); else m.next();
			} else if (mouseButton != 0) {
				return;
			} else if (s instanceof Setting.Text) {
				startEditing((Setting.Text) s);
				return;
			} else if (s instanceof Setting.Bool) {
				((Setting.Bool) s).toggle();
			} else if (s instanceof Setting.Slider) {
				dragging = (Setting.Slider) s;
				draggingX = r.x;
				draggingW = r.w;
				setSlider(dragging, mouseX, r.x, r.w);
				return;
			} else if (s instanceof Setting.Color) {
				final Setting.Color c = (Setting.Color) s;
				colorPickerX = embedded ? ex + ew / 2 - 150 : px + screenwidth / 2 - 150;
				colorPickerY = embedded ? Math.max(4, ey + eh / 2 - 140) : py + screenheight / 2 - 140;
				colorPicker = new ColorPicker(colorPickerX, colorPickerY, c.argb());
				colorPicker.setListener(new ColorPicker.ColorChangeListener() {
					@Override
					public void onColorChanged(int newColor) {
						c.set(newColor);
					}
				});
				colorPickerOpen = true;
				return;
			}
			ModManager.save();
			return;
		}
		if (!embedded) super.mouseClicked(mouseX, mouseY, mouseButton);
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (dragging != null) setSlider(dragging, mouseX, draggingX, draggingW);
		if (!embedded) super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		if (dragging != null) {
			dragging = null;
			ModManager.save();
		}
		if (!embedded) super.mouseReleased(mouseX, mouseY, state);
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (editing != null) {
			if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
				stopEditing();
			} else if (keyCode == Keyboard.KEY_BACK) {
				if (!draft.isEmpty()) editDraft(isCtrlKeyDown() ? "" : draft.substring(0, draft.length() - 1));
			} else if (isKeyComboCtrlV(keyCode)) {
				editDraft(draft + net.minecraft.util.ChatAllowedCharacters.filterAllowedCharacters(getClipboardString()));
			} else if (net.minecraft.util.ChatAllowedCharacters.isAllowedCharacter(typedChar)) {
				editDraft(draft + typedChar);
			}
			return;
		}
		if (keyCode == Keyboard.KEY_ESCAPE) {
			if (colorPickerOpen) {
				colorPickerOpen = false;
				colorPicker = null;
				ModManager.save();
				return;
			}
			close();
			return;
		}
		if (!embedded) super.keyTyped(typedChar, keyCode);
	}

	private void close() {
		ModManager.save();
		Nelianoptions.save();
		if (embedded) {
			editing = null;
			if (onClose != null) onClose.run();
			return;
		}
		Minecraft.getMinecraft().displayGuiScreen(parent);
	}

	@Override
	public void onGuiClosed() {
		editing = null;
		Keyboard.enableRepeatEvents(false);
		ModManager.save();
		super.onGuiClosed();
	}

	@Override
	public boolean doesGuiPauseGame() { return false; }

	// ------------------------------------------------------------------ drawing helpers

	private void enableScissor(int x, int y, int w, int h) {
		int scale = new ScaledResolution(this.mc).getScaleFactor();
		GL11.glEnable(GL11.GL_SCISSOR_TEST);
		GuiStyle.scissor(this, x * scale, this.mc.displayHeight - (y + h) * scale, w * scale, h * scale);
	}

	private void disableScissor() {
		GL11.glDisable(GL11.GL_SCISSOR_TEST);
	}

	private void drawSettingsRect(int x1, int y1, int x2, int y2, int color) {
		if (x1 == 0 && y1 == 0 && x2 == this.width && y2 == this.height) {
			client.Nelian.gui.BlurManager.backdrop();
			return;
		}
		int left = Math.min(x1, x2), top = Math.min(y1, y2);
		int w = Math.abs(x2 - x1), h = Math.abs(y2 - y1);
		if (w == 0 || h == 0) return;
		GuiStyle.rect(left, top, w, h, (float) Math.min(8.0, Math.min(w, h) / 2.0), color);
	}
}

package client.Nelian.gui;

import client.Nelian.Render.ShaderRect;
import net.minecraft.client.renderer.GlStateManager;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;

import java.util.HashMap;
import java.util.Map;

/** Small flat switch of the settings pages, at the right edge of its 36x20 hit box. */
public class ToggleRenderer {
	private static final int switchwidth = 28, switchheight = 14;
	private static final int C_TOGGLE_ON = GuiStyle.Theme.TOGGLE_ON;
	private static final int C_TOGGLE_OFF = GuiStyle.Theme.TOGGLE_OFF;
	private static final int disabledtoggle = 0xFF2A2A30;
	private static final int onthumb = 0xFFFFFFFF;
	private static final int disabledthumb = 0xFF666666;

	private static final int renderwidth = 36;
	private static final int renderheight = 20;
	private static final long animMS = 100L;

	private final Map<Integer, Animation> animations = new HashMap<>();
	/** Opacity multiplier for fading pages in and out. */
	public float alpha = 1.0F;
	public boolean draw(int key, int x, int y, boolean enabled, boolean disabled, int mouseX, int mouseY) {
		return draw(key, x, y, enabled, disabled, mouseX, mouseY, C_TOGGLE_OFF, C_TOGGLE_ON);
	}
	public boolean draw(int key, int x, int y, boolean enabled, boolean disabled, int mouseX, int mouseY,
			int offColor, int onColor) {

		Animation animation = animations.computeIfAbsent(key, k -> {
			Animation a = new Animation(Easing.EASE_OUT_CUBIC, animMS);
			a.setValue(enabled ? 1.0 : 0.0);
			return a;
		});
		animation.animateTo(enabled ? 1.0 : 0.0);
		float progress = (float) animation.getValue();

		boolean hovered = mouseX >= x && mouseX <= x + renderwidth && mouseY >= y && mouseY <= y + renderheight;
		int track = disabled ? disabledtoggle : interpolateColor(offColor, onColor, progress);
		if (hovered && !disabled) track = interpolateColor(track, 0xFFFFFFFF, 0.08F);
		track = mul(track);
		float sx = x + renderwidth - switchwidth, sy = y + (renderheight - switchheight) / 2.0F;
		ShaderRect.draw(sx, sy, switchwidth, switchheight, switchheight / 2.0F, switchheight / 2.0F, track, track, 0, 0.0F, 0.0F);
		float knob = switchheight - 4.0F;
		float kx = sx + 2.0F + (switchwidth - knob - 4.0F) * (disabled ? 0.0F : progress);
		int kc = mul(disabled ? disabledthumb : onthumb);
		ShaderRect.draw(kx, sy + 2.0F, knob, knob, knob / 2.0F, knob / 2.0F, kc, kc, 0, 0.0F, 0.0F);
		GlStateManager.enableBlend();
		GlStateManager.enableTexture2D();

		return hovered;
	}
	private int mul(int argb) {
		if (alpha >= 1.0F) return argb;
		return (Math.round((argb >>> 24) * Math.max(0.0F, alpha)) << 24) | (argb & 0xFFFFFF);
	}

	public static int getWidth() {
		return renderwidth;
	}
	public static int getHeight() {
		return renderheight;
	}
	public void clear(int key) {
		animations.remove(key);
	}
	public void clearAll() {
		animations.clear();
	}

	private static int interpolateColor(int from, int to, float progress) {
		float amount = Math.max(0.0F, Math.min(1.0F, progress));
		int a = Math.round(((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * amount);
		int r = Math.round(((from >>> 16) & 255) + (((to >>> 16) & 255) - ((from >>> 16) & 255)) * amount);
		int g = Math.round(((from >>> 8) & 255) + (((to >>> 8) & 255) - ((from >>> 8) & 255)) * amount);
		int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * amount);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}
}
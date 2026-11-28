package client.Nelian.gui;

import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;

/** iOS style switch of the settings pages (36x20). Port of the 1.8.9 class. */
public class ToggleRenderer {
    private static final int DISABLED_TRACK = 0xFF2A2A30;
    private static final int THUMB = 0xFFFFFFFF;
    private static final int DISABLED_THUMB = 0xFF666666;
    private static final int W = 36, H = 20;
    private static final long ANIM_MS = 180L;

    private final Map<Integer, Animation> animations = new HashMap<>();

    public boolean draw(GuiGraphics g, int key, int x, int y, boolean enabled, boolean disabled, int mouseX, int mouseY) {
        return draw(g, key, x, y, enabled, disabled, mouseX, mouseY, GuiStyle.Theme.TOGGLE_OFF, GuiStyle.Theme.TOGGLE_ON);
    }

    public boolean draw(GuiGraphics g, int key, int x, int y, boolean enabled, boolean disabled, int mouseX, int mouseY,
                        int offColor, int onColor) {
        Animation animation = animations.computeIfAbsent(key, k -> {
            Animation a = new Animation(Easing.EASE_OUT_CUBIC, ANIM_MS);
            a.setValue(enabled ? 1.0 : 0.0);
            return a;
        });
        animation.animateTo(enabled ? 1.0 : 0.0);
        float progress = (float) animation.getValue();
        boolean hovered = mouseX >= x && mouseX <= x + W && mouseY >= y && mouseY <= y + H;
        int track = disabled ? DISABLED_TRACK : Draw.mix(offColor, onColor, progress);
        if (hovered && !disabled) track = Draw.mix(track, 0xFFFFFFFF, 0.08F);
        Draw.pill(g, x, y, W, H, track);
        Draw.roundRing(g, x, y, W, H, H / 2.0F, 1, 0x14FFFFFF, 0x14FFFFFF);
        float knob = H - 6.0F;
        float kx = x + 3.0F + (W - knob - 6.0F) * (disabled ? 0.0F : progress);
        Draw.roundRect(g, kx, y + 3.0F, knob, knob, knob / 2.0F, disabled ? DISABLED_THUMB : THUMB);
        return hovered;
    }

    public static int getWidth() { return W; }

    public static int getHeight() { return H; }

    public void clear(int key) { animations.remove(key); }

    public void clearAll() { animations.clear(); }
}

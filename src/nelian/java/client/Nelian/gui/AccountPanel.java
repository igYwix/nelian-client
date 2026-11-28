package client.Nelian.gui;

import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Account card in the main menu's top left corner: face, name, shortened UUID, "Click to copy".
 * Same behaviour as 1.8.9: name and UUID type in with a short scramble, clicking copies the UUID.
 */
public class AccountPanel {
    private final int x, y;
    private final int width = 148, height = 44;
    private float hover;
    private float clickPulse;
    private boolean copied;
    private long copiedAt = -1L;
    private static final long COPIED_HOLD_MS = 1400L;
    private final Animation copyMorph = new Animation(Easing.EASE_OUT_CUBIC, 220L);
    private long introStart = -1L;

    private static final long TEXT_DELAY_MS = 500L;
    private static final int CHAR_STAGGER_MS = 55;
    private static final int SCRAMBLE_MS = 300;
    private static final int SCRAMBLE_STEP_MS = 40;
    private static final int STAGE_GAP_MS = 150;
    private static final int HINT_FADE_MS = 350;
    private static final String NAME_SET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_";
    private static final String UUID_SET = "0123456789abcdef";
    private static final int UUID_VISIBLE = 13;

    private static final int C_ACCENT = 0xFF4F8EFF;
    private static final int C_NAME = 0xFFF1F5F9;
    private static final int C_HINT = 0xFF7FA8FF;
    private static final int C_COPIED = 0xFF3DD68C;
    private static final int C_UUID = 0xFF5B6B85;
    private static final int C_ONLINE = 0xFF3DD68C;
    private static final int C_AVATAR_BG = 0xFF0C1120;
    private static final int AVATAR = 26, PAD = 9;

    private int lastSoundKey = -1;

    public AccountPanel(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public int getWidth() { return width; }

    public int getHeight() { return height; }

    public void draw(GuiGraphics g, int mouseX, int mouseY, float alpha) {
        Minecraft mc = Minecraft.getInstance();
        User user = mc.getUser();
        if (introStart < 0L) {
            introStart = System.currentTimeMillis();
            lastSoundKey = -1;
        }
        hover = clamp01(hover + ((isHovered(mouseX, mouseY) ? 1f : 0f) - hover) * 0.12f);
        if (clickPulse > 0f) clickPulse = Math.max(0f, clickPulse - 0.06f);
        if (copied && System.currentTimeMillis() - copiedAt > COPIED_HOLD_MS) copied = false;
        copyMorph.animateTo(copied ? 1.0 : 0.0);

        int tint = Draw.mix(0x480B0E18, 0x40121A2C, hover);
        Draw.glass(g, x, y, width, height, 10, tint, 6.0F, alpha);
        if (hover > 0.01f) Draw.roundRing(g, x, y, width, height, 10, 1, Draw.alpha((int) (0x30 * hover) << 24 | (C_ACCENT & 0xFFFFFF), alpha), 0);
        if (clickPulse > 0f) Draw.roundRect(g, x, y, width, height, 10, Draw.alpha(0x10FFFFFF, clickPulse * alpha));

        int ax = x + PAD, ay = y + (height - AVATAR) / 2;
        int textX = ax + AVATAR + 8;
        Draw.roundRect(g, ax - 1, ay - 1, AVATAR + 2, AVATAR + 2, 4, Draw.alpha(C_AVATAR_BG, alpha));
        boolean offline = user.getAccessToken() == null || user.getAccessToken().isEmpty() || "0".equals(user.getAccessToken());
        HeadCache.draw(g, offline ? null : user.getProfileId().toString(), user.getName(), ax, ay, AVATAR, alpha);

        int dot = 6;
        float dcx = ax + AVATAR - dot + 2 + dot / 2.0f, dcy = ay + AVATAR - dot + 2 + dot / 2.0f;
        Draw.roundRect(g, dcx - 4, dcy - 4, 8, 8, 4, Draw.alpha(0xFF0C1120, alpha));
        Draw.roundRect(g, dcx - 2, dcy - 2, 4, 4, 2, Draw.alpha(C_ONLINE, alpha));

        long nameEnd = scramble(g, mc, user.getName(), textX, y + 8, C_NAME, TEXT_DELAY_MS, NAME_SET, 0, alpha);
        String raw = user.getProfileId().toString().replace("-", "");
        uuid(g, mc, raw, textX, y + 29, nameEnd + STAGE_GAP_MS, alpha);

        float hintAlpha = hintAlpha(TEXT_DELAY_MS) * alpha;
        float morph = (float) copyMorph.getValue();
        float hintFade = clamp01(1f - morph) * hintAlpha;
        if (hintFade > 0.01f) {
            int ha = (int) ((0x99 + (int) (0x66 * hover)) * hintFade);
            Draw.text(g, "Click to copy", textX, y + 19 + Math.round(morph * -5f), (ha << 24) | (C_HINT & 0xFFFFFF));
        }
        float copiedFade = clamp01(morph) * hintAlpha;
        if (copiedFade > 0.01f) {
            Draw.text(g, "Copied!", textX, y + 19 + Math.round((1f - morph) * 5f), Draw.alpha(C_COPIED, copiedFade));
        }
    }

    private void tick(Minecraft mc, long elapsed, int index, int keyOffset) {
        long local = elapsed - (long) index * CHAR_STAGGER_MS;
        if (local >= 0 && local < 50 && lastSoundKey != index + keyOffset) {
            lastSoundKey = index + keyOffset;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.3F));
        }
    }

    private long scramble(GuiGraphics g, Minecraft mc, String text, int dx, int dy, int color, long start, String set, int keyOffset, float alpha) {
        long elapsed = System.currentTimeMillis() - introStart - start;
        float cx = dx;
        for (int i = 0; i < text.length(); i++) {
            char real = text.charAt(i);
            long local = elapsed - (long) i * CHAR_STAGGER_MS;
            char shown = real;
            float a;
            if (local < 0L) {
                a = 0f;
            } else if (local < SCRAMBLE_MS) {
                shown = set.charAt(Math.floorMod((int) (local / SCRAMBLE_STEP_MS) + i * 5, set.length()));
                a = clamp01(local / 90f);
                tick(mc, elapsed, i, keyOffset);
            } else {
                a = 1f;
            }
            String s = String.valueOf(shown);
            if (a > 0f) Draw.text(g, s, cx, dy, Draw.alpha(color, a * alpha));
            cx += Draw.width(s);
        }
        return start + (long) Math.max(text.length() - 1, 0) * CHAR_STAGGER_MS + SCRAMBLE_MS;
    }

    private void uuid(GuiGraphics g, Minecraft mc, String raw, int dx, int dy, long start, float alpha) {
        int len = Math.min(UUID_VISIBLE, raw.length());
        boolean masked = raw.length() > len;
        String full = raw.substring(0, len) + (masked ? "***" : "");
        long elapsed = System.currentTimeMillis() - introStart - start;
        float cx = dx;
        for (int i = 0; i < full.length(); i++) {
            char real = full.charAt(i);
            long local = elapsed - (long) i * CHAR_STAGGER_MS;
            char shown = real;
            float a;
            if (local < 0L) {
                a = 0f;
            } else if (masked && i >= len) {
                a = clamp01(local / 150f);
            } else if (local < SCRAMBLE_MS) {
                shown = UUID_SET.charAt(Math.floorMod((int) (local / SCRAMBLE_STEP_MS) + i * 5, UUID_SET.length()));
                a = clamp01(local / 90f);
                tick(mc, elapsed, i, 1000);
            } else {
                a = 1f;
            }
            String s = String.valueOf(shown);
            if (a > 0f) Draw.text(g, s, cx, dy, Draw.alpha(C_UUID, a * alpha));
            cx += Draw.width(s);
        }
    }

    /** Returns true when the click was on the panel. */
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !isHovered(mouseX, mouseY)) return false;
        Minecraft mc = Minecraft.getInstance();
        mc.keyboardHandler.setClipboard(mc.getUser().getProfileId().toString().replace("-", ""));
        clickPulse = 1f;
        copied = true;
        copiedAt = System.currentTimeMillis();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.7F));
        return true;
    }

    private boolean isHovered(double mx, double my) {
        return mx >= x && mx <= x + width && my >= y && my <= y + height;
    }

    private float hintAlpha(long start) {
        long elapsed = System.currentTimeMillis() - introStart - start;
        if (elapsed <= 0L) return 0f;
        float t = clamp01(elapsed / (float) HINT_FADE_MS);
        float f = t - 1f;
        return f * f * f + 1f;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }
}

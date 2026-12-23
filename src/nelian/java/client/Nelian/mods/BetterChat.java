package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.gui.Draw;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;

/**
 * Better Chat (mod 13), port of the 1.8.9 {@code GuiNewChat}/{@code GuiChat} changes: one rounded
 * panel behind the visible lines (its height follows the lines, it fades with them when chat is
 * closed), an open fade, own width/height, a rounded scrollbar and a matching input bar.
 *
 * 1.21's {@code ChatComponent.render} also does the click/hover hit-testing, so its layout is kept
 * and only the drawing changes; the hooks there and in {@code ChatScreen} call this class.
 * Smooth scrolling: {@link #smoothScroll} (drawn between two lines, clipped to the panel).
 * Not ported yet: centred input.
 */
public final class BetterChat {
    private static final Animation OPEN = new Animation(Easing.LINEAR, 350L);
    private static final Animation PANEL_HEIGHT = new Animation(Easing.EASE_OUT_EXPO, 220L);
    private static final Animation INPUT_OPEN = new Animation(Easing.LINEAR, 350L);
    public static final int INPUT_H = 18;

    private BetterChat() { }

    public static boolean on() {
        return Nelianoptions.betterChatEnabled;
    }

    private static boolean drawingChat;

    /** Set around {@code ChatComponent.render} (the drawing pass, not hit-testing). */
    public static void drawingChat(boolean on) {
        drawingChat = on;
    }

    /** Light theme: chat text without a colour of its own is dark and has no shadow (1.8.9). */
    public static boolean lightText() {
        return drawingChat && Nelianoptions.betterChatEnabled && Nelianoptions.betterChatLightTheme;
    }

    private static double scrollShown;
    private static long scrollClock;

    /**
     * Shown scroll position (in lines) gliding towards vanilla's {@code chatScrollbarPos}; frame-rate
     * independent. Closed chat (or Better Chat off) follows immediately.
     */
    public static double smoothScroll(int target, boolean focused) {
        long now = System.nanoTime();
        float dt = scrollClock == 0L ? 0.0F : Math.min(0.1F, (now - scrollClock) / 1.0E9F);
        scrollClock = now;
        if (!focused || !on()) {
            scrollShown = target;
            return target;
        }
        scrollShown += (target - scrollShown) * (1.0 - Math.exp(-dt * 18.0F));
        if (Math.abs(target - scrollShown) < 0.01) scrollShown = target;
        return scrollShown;
    }

    /** Called once per chat render: advances the open fade. */
    public static float openProgress(boolean focused) {
        OPEN.setDuration(Nelianoptions.betterChatFadeDuration);
        OPEN.animateTo(focused ? 1.0F : 0.0F);
        return Nelianoptions.betterChatAnimation ? (float) OPEN.getValue() : (focused ? 1.0F : 0.0F);
    }

    /** Line opacity multiplier: while open, lines fade in with the panel; closed lines keep vanilla's age fade. */
    public static float lineAlpha(boolean focused) {
        return focused ? (Nelianoptions.betterChatAnimation ? (float) OPEN.getValue() : 1.0F) : 1.0F;
    }

    private static int panelColor(float progress) {
        int a = Math.round(Nelianoptions.betterChatBackgroundOpacity * progress);
        return (a << 24) | (Nelianoptions.betterChatLightTheme ? 0xF5F7FA : 0x000000);
    }

    /**
     * Panel behind the lines, in the chat's pose (after vanilla's scale and translate(4, 0)).
     * {@code bottom} is the bottom of the newest line, {@code rows} the lines shown, {@code fade} the
     * strongest line alpha (closed chat), {@code lineH} the line height.
     */
    public static void panel(GuiGraphics g, boolean focused, float open, int left, int right, int bottom, int rows, float fade, int lineH) {
        float target = rows == 0 ? 0.0F : rows * lineH + 7.0F;
        if (focused && rows > 0) PANEL_HEIGHT.setValue(target);
        PANEL_HEIGHT.animateTo(target);
        float h = (float) PANEL_HEIGHT.getValue();
        if (g == null || h < 0.5F || rows == 0) return;
        float progress = focused ? open : (Nelianoptions.chatBackgroundWhenClosed ? fade : 0.0F);
        if (progress <= 0.01F || Nelianoptions.betterChatBackgroundOpacity <= 0) return;
        float top = bottom + 4 - h;
        float r = Math.min(Nelianoptions.betterChatCornerRadius, Math.min((right - left) / 2.0F, h / 2.0F));
        Draw.roundRect(g, left, top, right - left, h, r, panelColor(progress));
    }

    /** Rounded scrollbar thumb on the panel's left edge (1.8.9 position), accent while scrolled up. */
    public static void scrollbar(GuiGraphics g, int left, int bottom, int panelH, int shown, int total, int scrollPos, boolean scrolled, boolean newMessages) {
        if (g == null || total <= shown || panelH <= 0) return;
        float thumbH = Math.max(5.0F, panelH * Math.min(1.0F, shown / (float) total));
        float travel = panelH - thumbH;
        float progress = Math.max(0.0F, Math.min(1.0F, scrollPos / (float) Math.max(1, total - shown)));
        float top = bottom + 4 - panelH + travel * (1.0F - progress);
        int color = newMessages ? 0xCCE05050 : scrolled ? 0xCC6F5FD0 : 0xAAFFFFFF;
        Draw.roundRect(g, left + 1, top, 2, thumbH, 1, color);
    }

    // ------------------------------------------------------------------ chat input (ChatScreen)

    public static int inputWidth(int screenWidth) {
        return Math.min(screenWidth - 10, Nelianoptions.betterChatWidth);
    }

    /** Places vanilla's unbordered input inside the 1.8.9 bar (x 5, height 18, 3 px from the bottom). */
    public static void layoutInput(EditBox input, int screenWidth, int screenHeight) {
        int w = inputWidth(screenWidth);
        input.setX(5 + 4);
        input.setY(screenHeight - 21 + (INPUT_H - 8) / 2);
        input.setWidth(w - 8);
        if (Nelianoptions.betterChatLightTheme) input.setTextColor(0xFF26272B);
    }

    public static void inputPanel(GuiGraphics g, int screenWidth, int screenHeight) {
        INPUT_OPEN.setDuration(Nelianoptions.betterChatFadeDuration);
        INPUT_OPEN.animateTo(1.0F);
        float p = Nelianoptions.betterChatAnimation ? (float) INPUT_OPEN.getValue() : 1.0F;
        if (Nelianoptions.betterChatBackgroundOpacity <= 0) return;
        int w = inputWidth(screenWidth);
        float r = Math.min(Nelianoptions.betterChatCornerRadius, INPUT_H / 2.0F);
        Draw.roundRect(g, 5, screenHeight - 21, w, INPUT_H, r, panelColor(p));
    }

    // ------------------------------------------------------------------ command suggestions (CommandSuggestions)

    /** Chat panel colour, but solid enough to read over the chat lines behind it. */
    private static int popupColor() {
        int a = Math.max(215, Nelianoptions.betterChatBackgroundOpacity);
        return (a << 24) | (Nelianoptions.betterChatLightTheme ? 0xF5F7FA : 0x101014);
    }

    private static float popupRadius(float h) {
        return Math.min(Math.min(Nelianoptions.betterChatCornerRadius, 8), h / 2.0F);
    }

    /** Panel, selected row and scroll thumb behind the suggestion list; (x, y, w, h) is vanilla's list box. */
    public static void suggestions(GuiGraphics g, int x, int y, int w, int h, int selectedRow, int offset, int shown, int total) {
        boolean scrolls = total > shown;
        int pw = w + 6 + (scrolls ? 5 : 0);
        Draw.roundRect(g, x - 3, y - 2, pw, h + 4, popupRadius(h + 4), popupColor());
        if (selectedRow >= 0 && selectedRow < shown) {
            Draw.roundRect(g, x - 1, y + 12 * selectedRow, w + 2, 12, Math.min(3.0F, popupRadius(12)), 0xFF6F5FD0);
        }
        if (scrolls) {
            float thumb = Math.max(8.0F, h * shown / (float) total);
            float top = y + (h - thumb) * offset / (float) (total - shown);
            Draw.roundRect(g, x - 3 + pw - 4, top, 2, thumb, 1, Nelianoptions.betterChatLightTheme ? 0x66000000 : 0x88FFFFFF);
        }
    }

    public static void suggestionText(GuiGraphics g, net.minecraft.client.gui.Font font, String text, int x, int y, boolean selected) {
        boolean light = Nelianoptions.betterChatLightTheme;
        g.drawString(font, text, x, y, selected ? 0xFFFFFFFF : light ? 0xFF26272B : 0xFFB9B9C2, !light);
    }

    /** Argument hint or error above the input bar (first line at the bottom, like vanilla). */
    public static void usage(GuiGraphics g, net.minecraft.client.gui.Font font, java.util.List<net.minecraft.util.FormattedCharSequence> lines, int x, int screenWidth, int screenHeight) {
        if (lines.isEmpty()) return;
        int w = 0;
        for (net.minecraft.util.FormattedCharSequence line : lines) w = Math.max(w, font.width(line));
        int left = Math.max(5 + 4, Math.min(x, screenWidth - w - 6));
        int h = 12 * lines.size(), top = screenHeight - 21 - 5 - h;
        Draw.roundRect(g, left - 4, top - 2, w + 8, h + 4, popupRadius(h + 4), popupColor());
        boolean light = Nelianoptions.betterChatLightTheme;
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), left, top + h - 12 * (i + 1) + 2, light ? 0xFF26272B : 0xFFFFFFFF, !light);
        }
    }

    /** ChatScreen closed: the next open fades in again. */
    public static void inputClosed() {
        INPUT_OPEN.setValue(0.0);
        INPUT_OPEN.animateTo(0.0);
    }

    // ------------------------------------------------------------------ player heads

    private static final java.util.Map<net.minecraft.client.GuiMessage.Line, String[]> HEAD_CANDIDATES = new java.util.WeakHashMap<>();

    /** First line of a new message: remember the names it may start with (1.8.9 {@code extractNameCandidates}). */
    public static void lineAdded(net.minecraft.client.GuiMessage.Line line, net.minecraft.network.chat.Component message) {
        String text = net.minecraft.ChatFormatting.stripFormatting(message.getString());
        if (text == null) return;
        java.util.Set<String> result = new java.util.LinkedHashSet<>();
        int colon = text.indexOf(':');
        if (colon > 0) {
            String[] before = text.substring(0, colon).trim().split("\\s+");
            for (int i = 0; i < before.length && i < 8; i++) addName(result, before[i]);
        }
        String[] words = text.trim().split("\\s+");
        for (int i = 0; i < words.length && i < 3; i++) addName(result, words[i]);
        HEAD_CANDIDATES.put(line, result.toArray(new String[0]));
    }

    private static void addName(java.util.Set<String> set, String word) {
        String name = word.replaceAll("[^A-Za-z0-9_]", "");
        if (name.length() >= 3 && name.length() <= 16) set.add(name);
    }

    public static net.minecraft.client.multiplayer.PlayerInfo headFor(net.minecraft.client.GuiMessage.Line line) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (!Nelianoptions.betterChatPlayerHeads || mc.getConnection() == null) return null;
        String[] names = HEAD_CANDIDATES.get(line);
        if (names == null) return null;
        for (String name : names) {
            net.minecraft.client.multiplayer.PlayerInfo info = mc.getConnection().getPlayerInfo(name);
            if (info != null) return info;
        }
        return null;
    }

    /** 8x8 face at the start of the line (drawing pass only). */
    public static void drawHead(GuiGraphics g, net.minecraft.client.multiplayer.PlayerInfo info, int y, float alpha) {
        if (g == null || alpha <= 0.02F) return;
        net.minecraft.client.gui.components.PlayerFaceRenderer.draw(g, info.getSkin(), 0, y, 8, Draw.alpha(0xFFFFFFFF, alpha));
    }
}

package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

public class AutoGG {
    // "won the game" only without a ":" or "<name>" before it, so a player typing it in chat does not trigger a GG
    private static final Pattern WIN_PATTERN = Pattern.compile("^(1st killer[\s:-]+|1st place[\s:-]+|winner[\s:-]+).+|[^:<>»]+ won the game[!.]?$");

    /** Same limit as 1.8.9 (shared settings file, and older servers cut at 100). */
    public static final int MAX_LENGTH = 100;

    /** Message sent at the end of a game. Only values accepted by {@link #validate} are stored. */
    public static final Setting.Text MESSAGE = new Setting.Text("Message", "GG", MAX_LENGTH, AutoGG::validate)
            .hint("Must contain \"gg\" as its own word. Click to edit.");

    private long lastSent;

    /**
     * Error text for an unusable message, or null. The message must contain "gg" as a word of its
     * own: a letter, digit or underscore right before or after any "gg" makes it invalid ("xgg",
     * "ggx", "ggg"), so the setting can't be used to spell slurs. Punctuation and spaces are fine
     * ("gg!", "(gg)", "gg, wp").
     */
    public static String validate(String message) {
        String s = message == null ? "" : message.trim();
        if (s.isEmpty()) return "Message can't be empty";
        if (s.length() > MAX_LENGTH) return "Max " + MAX_LENGTH + " characters";
        if (s.charAt(0) == '/') return "Can't start with /";
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '§' || Character.isISOControl(c)) return "Invalid character";
        }
        String lower = s.toLowerCase(Locale.ROOT);
        boolean found = false;
        for (int i = lower.indexOf("gg"); i >= 0; i = lower.indexOf("gg", i + 1)) {
            if (glued(lower, i - 1) || glued(lower, i + 2)) return "\"gg\" can't be part of another word";
            found = true;
        }
        return found ? null : "Must contain \"gg\"";
    }

    private static boolean glued(String s, int i) {
        if (i < 0 || i >= s.length()) return false;
        char c = s.charAt(i);
        return Character.isLetterOrDigit(c) || c == '_' || Character.getType(c) == Character.NON_SPACING_MARK;
    }

    /** The stored message, re-checked so a hand-edited settings file can't bypass the rule. */
    public static String message() {
        String m = MESSAGE.get();
        return validate(m) == null ? m.trim() : "GG";
    }

    public void onChat(String message) {
        Minecraft mc = Minecraft.getInstance();
        if (!Nelianoptions.autoGGEnabled || mc.player == null || mc.getConnection() == null) return;
        String text = message.replaceAll("§[0-9a-fk-or]", "").toLowerCase(Locale.ROOT).trim();
        long now = System.currentTimeMillis();
        // Several lines of one game summary match; send once.
        if (now - lastSent > 5000L && WIN_PATTERN.matcher(text).matches()) {
            lastSent = now;
            String msg = message();
            mc.execute(() -> {
                if (mc.player != null) mc.player.connection.sendChat(msg);
            });
        }
    }

    public boolean isEnabled() {
        return Nelianoptions.autoGGEnabled;
    }

    public void setEnabled(boolean enabled) {
        Nelianoptions.autoGGEnabled = enabled;
    }
}

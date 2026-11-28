package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Nick Hider (mod id 51). Replaces player names in every string the game draws, and can render
 * hidden players with the default Steve skin.
 *
 * Names are swapped inside {@code FontRenderer.renderString} and {@code getStringWidth}, so chat,
 * tab list, nametags, scoreboard and HUDs all follow (and centred text keeps the right width).
 * A name only matches as a whole word: a run of {@code [A-Za-z0-9_]} with no name character
 * directly before or after it ("§a" colour codes count as a boundary). Case-insensitive.
 *
 * Replacement: your own name becomes Custom Nick; other players become "Player" plus a number
 * that stays the same for the same name, so they can still be told apart. With Obfuscate the
 * replacement is drawn with §k and the colour/style that was active before it is restored after.
 *
 * Skins: {@code NetworkPlayerInfo.getLocationSkin/getSkinType} (player model and tab heads).
 */
public final class NickHider {

    public static final String YOURSELF = "Yourself", OTHERS = "Others", EVERYONE = "Everyone";

    public static final Setting.Mode TARGET = new Setting.Mode("Hide", YOURSELF, YOURSELF, OTHERS, EVERYONE);
    public static final Setting.Bool OBFUSCATE = new Setting.Bool("Obfuscate Names", false);
    public static final Setting.Bool HIDE_SKINS = new Setting.Bool("Hide Skins", false);
    public static final Setting.Text NICK = new Setting.Text("Custom Nick", "Player", 16, NickHider::validate)
            .hint("Shown instead of your name. Letters, digits and _, up to 16. Click to edit.");

    private static final long REFRESH_MS = 500L;
    private static final int CACHE_LIMIT = 4096;

    /** lower-case name -> replacement (already wrapped in \u00a7k when obfuscating). */
    private static Map<String, String> names = new HashMap<String, String>();
    private static final Map<String, String> cache = new HashMap<String, String>();
    private static long lastRefresh;
    private static int lastPlayerCount = -1;
    private static boolean dirty = true;

    static {
        Runnable r = NickHider::invalidate;
        TARGET.onChange(r);
        OBFUSCATE.onChange(r);
        NICK.onChange(r);
    }

    private NickHider() {}

    /** Custom Nick: 1-16 letters, digits or _ (a Minecraft name). */
    public static String validate(String nick) {
        if (nick == null || nick.trim().isEmpty()) return "Can't be empty";
        String n = nick.trim();
        for (int i = 0; i < n.length(); i++) {
            if (!isNameChar(n.charAt(i))) return "Only letters, digits and _";
        }
        return null;
    }

    public static void invalidate() {
        synchronized (NickHider.class) {
            dirty = true;
        }
    }

    private static boolean hideSelf() {
        return !TARGET.is(OTHERS);
    }

    private static boolean hideOthers() {
        return !TARGET.is(YOURSELF);
    }

    private static boolean isNameChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_';
    }

    private static String selfName() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc == null || mc.getSession() == null ? null : mc.getSession().getUsername();
    }

    private static boolean isSelf(GameProfile profile) {
        String self = selfName();
        return profile != null && self != null && self.equalsIgnoreCase(profile.getName());
    }

    // ------------------------------------------------------------------ skins

    /** True when this player should be drawn with the default Steve skin. */
    public static boolean hidesSkin(GameProfile profile) {
        if (!Nelianoptions.nickHiderEnabled || !HIDE_SKINS.isOn() || profile == null) return false;
        return isSelf(profile) ? hideSelf() : hideOthers();
    }

    // ------------------------------------------------------------------ names

    /** The text to draw instead of {@code text}. Returns {@code text} itself when nothing changes. */
    public static String apply(String text) {
        if (!Nelianoptions.nickHiderEnabled || text == null || text.isEmpty()) return text;
        synchronized (NickHider.class) {
            refresh();
            if (names.isEmpty()) return text;
            String out = cache.get(text);
            if (out == null) {
                out = replace(text, names);
                if (cache.size() >= CACHE_LIMIT) cache.clear();
                cache.put(text, out);
            }
            return out;
        }
    }

    private static void refresh() {
        long now = System.currentTimeMillis();
        Minecraft mc = Minecraft.getMinecraft();
        NetHandlerPlayClient nh = mc == null ? null : mc.getNetHandler();
        int count = nh == null ? 0 : nh.getPlayerInfoMap().size();
        if (!dirty && count == lastPlayerCount && now - lastRefresh < REFRESH_MS) return;
        lastRefresh = now;
        lastPlayerCount = count;

        Map<String, String> next = new HashMap<String, String>();
        String self = selfName();
        boolean obf = OBFUSCATE.isOn();

        if (hideOthers() && nh != null) {
            for (NetworkPlayerInfo info : nh.getPlayerInfoMap()) {
                GameProfile p = info.getGameProfile();
                String name = p == null ? null : p.getName();
                if (name == null || name.isEmpty() || (self != null && self.equalsIgnoreCase(name))) continue;
                if (validate(name) != null) continue; // NPC/fake entries with odd characters
                next.put(name.toLowerCase(Locale.ROOT), obf ? name : alias(name));
            }
        }
        if (hideSelf() && self != null && !self.isEmpty()) {
            next.put(self.toLowerCase(Locale.ROOT), NICK.get());
        }

        if (dirty || !next.equals(names)) {
            names = next;
            cache.clear();
        }
        dirty = false;
    }

    /** Stable stand-in for another player's name. */
    private static String alias(String name) {
        int h = name.toLowerCase(Locale.ROOT).hashCode() & 0x7FFFFFFF;
        return "Player" + (1000 + h % 9000);
    }

    private static String replace(String text, Map<String, String> names) {
        boolean obf = OBFUSCATE.isOn();
        StringBuilder out = null;
        String color = "";
        StringBuilder styles = new StringBuilder();
        int n = text.length();
        int i = 0;
        int copied = 0;

        while (i < n) {
            char c = text.charAt(i);
            if (c == '\u00a7' && i + 1 < n) {
                char code = Character.toLowerCase(text.charAt(i + 1));
                if ("0123456789abcdef".indexOf(code) >= 0) {
                    color = "\u00a7" + code;
                    styles.setLength(0);
                } else if (code == 'r') {
                    color = "";
                    styles.setLength(0);
                } else if ("klmno".indexOf(code) >= 0) {
                    styles.append('\u00a7').append(code);
                }
                i += 2;
                continue;
            }
            if (!isNameChar(c)) {
                i++;
                continue;
            }
            int end = i;
            while (end < n && isNameChar(text.charAt(end))) end++;
            String repl = names.get(text.substring(i, end).toLowerCase(Locale.ROOT));
            if (repl != null) {
                if (out == null) out = new StringBuilder(n + 16);
                out.append(text, copied, i);
                if (obf) {
                    out.append("\u00a7k").append(repl).append("\u00a7r").append(color).append(styles);
                } else {
                    out.append(repl);
                }
                copied = end;
            }
            i = end;
        }

        if (out == null) return text;
        out.append(text, copied, n);
        return out.toString();
    }
}

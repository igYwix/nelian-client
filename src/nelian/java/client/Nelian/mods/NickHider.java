package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import net.minecraft.locale.Language;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Nick Hider (mod id 51), 1.21 port of the 1.8.9 mod (same settings, so nelian_mods.properties carries over).
 *
 * 1.21 draws chat, tab list and nametags as components, so names are swapped on the character stream:
 * {@code Font.prepareText} and {@code Font.width} pass their text through {@link #wrap}. Colour codes are
 * already decoded there (every character carries its Style), a name keeps the style of its first
 * character, and Obfuscate is {@code Style.withObfuscated(true)}.
 *
 * A name only matches as a whole word: a run of {@code [A-Za-z0-9_]}, case-insensitive. Your own name
 * becomes Custom Nick; other players become "Player" plus a number that stays the same for the same name.
 *
 * Skins: {@code PlayerInfo.getSkin} returns the classic Steve skin (player model and tab heads).
 */
public final class NickHider {

    public static final String YOURSELF = "Yourself", OTHERS = "Others", EVERYONE = "Everyone";

    public static final Setting.Mode TARGET = new Setting.Mode("Hide", YOURSELF, YOURSELF, OTHERS, EVERYONE);
    public static final Setting.Bool OBFUSCATE = new Setting.Bool("Obfuscate Names", false);
    public static final Setting.Bool HIDE_SKINS = new Setting.Bool("Hide Skins", false);
    public static final Setting.Text NICK = new Setting.Text("Custom Nick", "Player", 16, NickHider::validate)
            .hint("Shown instead of your name. Letters, digits and _, up to 16. Click to edit.");

    private static final long REFRESH_MS = 500L;

    /** lower-case name -> replacement. Replaced as a whole map, so readers never see a half-built one. */
    private static volatile Map<String, String> names = new HashMap<>();
    private static long lastRefresh;
    private static int lastPlayerCount = -1;
    private static volatile boolean dirty = true;
    private static PlayerSkin steve;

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
        dirty = true;
    }

    private static boolean hideSelf() {
        return !TARGET.is(OTHERS);
    }

    private static boolean hideOthers() {
        return !TARGET.is(YOURSELF);
    }

    private static boolean isNameChar(int c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_';
    }

    private static String selfName() {
        Minecraft mc = Minecraft.getInstance();
        return mc == null || mc.getUser() == null ? null : mc.getUser().getName();
    }

    // ------------------------------------------------------------------ skins

    /** The classic (wide) Steve skin when this player's skin is hidden, else null. */
    public static PlayerSkin skinFor(GameProfile profile) {
        if (!Nelianoptions.nickHiderEnabled || !HIDE_SKINS.isOn() || profile == null) return null;
        String self = selfName();
        boolean isSelf = self != null && self.equalsIgnoreCase(profile.name());
        if (!(isSelf ? hideSelf() : hideOthers())) return null;
        if (steve == null) {
            PlayerSkin found = DefaultPlayerSkin.getDefaultSkin();
            for (long k = 0; k < 256; k++) {
                PlayerSkin s = DefaultPlayerSkin.get(new UUID(0L, k));
                if (s.body().texturePath().getPath().contains("wide/steve")) {
                    found = s;
                    break;
                }
            }
            steve = found;
        }
        return steve;
    }

    // ------------------------------------------------------------------ names

    private static boolean active() {
        return Nelianoptions.nickHiderEnabled;
    }

    /** {@code Font.prepareText(String)}: decodes the legacy colour codes like vanilla, then swaps names. */
    public static void iterateFormatted(String text, FormattedCharSink sink) {
        if (!active()) {
            StringDecomposer.iterateFormatted(text, Style.EMPTY, sink);
            return;
        }
        wrap(s -> StringDecomposer.iterateFormatted(text, Style.EMPTY, s)).accept(sink);
    }

    /** {@code Font.width(String)}: the text as it will be drawn, or null when nothing changes. */
    public static FormattedCharSequence forWidth(String text) {
        if (!active() || text == null || text.isEmpty()) return null;
        return wrap(s -> StringDecomposer.iterateFormatted(text, Style.EMPTY, s));
    }

    /** {@code Font.width(FormattedText)}: the text as it will be drawn, or null when nothing changes. */
    public static FormattedCharSequence forWidth(FormattedText text) {
        if (!active() || text == null) return null;
        return wrap(Language.getInstance().getVisualOrder(text));
    }

    /** The sequence with hidden names swapped; the same object when the mod is off or nobody is hidden. */
    public static FormattedCharSequence wrap(FormattedCharSequence seq) {
        if (!active() || seq == null) return seq;
        refresh();
        final Map<String, String> map = names;
        if (map.isEmpty()) return seq;
        final boolean obf = OBFUSCATE.isOn();
        return sink -> {
            int[] cps = new int[32];
            Style[] styles = new Style[32];
            int[] n = {0};
            final int[][] cpRef = {cps};
            final Style[][] stRef = {styles};
            seq.accept((index, style, cp) -> {
                if (n[0] == cpRef[0].length) {
                    cpRef[0] = java.util.Arrays.copyOf(cpRef[0], n[0] * 2);
                    stRef[0] = java.util.Arrays.copyOf(stRef[0], n[0] * 2);
                }
                cpRef[0][n[0]] = cp;
                stRef[0][n[0]] = style;
                n[0]++;
                return true;
            });
            return emit(cpRef[0], stRef[0], n[0], map, obf, sink);
        };
    }

    private static boolean emit(int[] cps, Style[] styles, int n, Map<String, String> map, boolean obf, FormattedCharSink sink) {
        int out = 0;
        int i = 0;
        StringBuilder token = new StringBuilder(16);
        while (i < n) {
            if (!isNameChar(cps[i])) {
                if (!sink.accept(out++, styles[i], cps[i])) return false;
                i++;
                continue;
            }
            int end = i;
            token.setLength(0);
            while (end < n && isNameChar(cps[end])) token.append((char) cps[end++]);
            String repl = map.get(token.toString().toLowerCase(Locale.ROOT));
            if (repl == null) {
                for (int k = i; k < end; k++) {
                    if (!sink.accept(out++, styles[k], cps[k])) return false;
                }
            } else {
                Style st = obf ? styles[i].withObfuscated(true) : styles[i];
                for (int k = 0; k < repl.length(); k++) {
                    if (!sink.accept(out++, st, repl.charAt(k))) return false;
                }
            }
            i = end;
        }
        return true;
    }

    private static synchronized void refresh() {
        long now = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener nh = mc == null ? null : mc.getConnection();
        int count = nh == null ? 0 : nh.getOnlinePlayers().size();
        if (!dirty && count == lastPlayerCount && now - lastRefresh < REFRESH_MS) return;
        lastRefresh = now;
        lastPlayerCount = count;
        dirty = false;

        Map<String, String> next = new HashMap<>();
        String self = selfName();
        boolean obf = OBFUSCATE.isOn();

        if (hideOthers() && nh != null) {
            for (PlayerInfo info : nh.getOnlinePlayers()) {
                GameProfile p = info.getProfile();
                String name = p == null ? null : p.name();
                if (name == null || name.isEmpty() || (self != null && self.equalsIgnoreCase(name))) continue;
                if (validate(name) != null) continue; // NPC/fake entries with odd characters
                next.put(name.toLowerCase(Locale.ROOT), obf ? name : alias(name));
            }
        }
        if (hideSelf() && self != null && !self.isEmpty()) {
            next.put(self.toLowerCase(Locale.ROOT), NICK.get());
        }
        if (!next.equals(names)) names = next;
    }

    /** Stable stand-in for another player's name. */
    private static String alias(String name) {
        int h = name.toLowerCase(Locale.ROOT).hashCode() & 0x7FFFFFFF;
        return "Player" + (1000 + h % 9000);
    }
}

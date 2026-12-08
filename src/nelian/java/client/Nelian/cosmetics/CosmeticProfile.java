package client.Nelian.cosmetics;

import client.Nelian.Nelianoptions;

/**
 * What one player wears. The local player's profile comes from {@link Nelianoptions}; other
 * players' profiles arrive from Firebase as the short string written by {@link #encode()}.
 */
public final class CosmeticProfile {
    /** Hat ids: 0 none, 1 top hat, 2 fez, 3 brick hat, 4 crown, 5 witch hat, 6 beanie. */
    public static final int HAT_NONE = 0, HAT_TOP = 1, HAT_FEZ = 2, HAT_BRICK = 3, HAT_CROWN = 4, HAT_WITCH = 5, HAT_BEANIE = 6;
    public static final int HAT_COUNT = 7;
    public static final String[] HAT_NAMES = {"None", "Top Hat", "Fez", "Brick Hat", "Crown", "Witch Hat", "Beanie"};

    private static final String VERSION = "1";
    private static final int MAX_LENGTH = 160;
    private static final CosmeticProfile LOCAL = new CosmeticProfile();

    public int hat;
    public int hatColor;
    public boolean wings;
    public int wingLeft, wingRight;
    public boolean halo;
    public int haloColor;
    public boolean ears;
    public int earColor;
    public boolean scarf;
    public int scarfColor;
    /** 0 off, 1 upside down, 2 spin. */
    public int flip;

    /** The local player's current choice. Shared instance, main thread only. */
    public static CosmeticProfile local() {
        CosmeticProfile p = LOCAL;
        p.hat = clamp(Nelianoptions.cosmeticHat, 0, HAT_COUNT - 1);
        p.hatColor = Nelianoptions.cosmeticHatColor;
        p.wings = Nelianoptions.cosmeticWings;
        p.wingLeft = Nelianoptions.cosmeticWingLeftColor;
        p.wingRight = Nelianoptions.cosmeticWingRightColor;
        p.halo = Nelianoptions.cosmeticHalo;
        p.haloColor = Nelianoptions.cosmeticHaloColor;
        p.ears = Nelianoptions.cosmeticEars;
        p.earColor = Nelianoptions.cosmeticEarColor;
        p.scarf = Nelianoptions.cosmeticScarf;
        p.scarfColor = Nelianoptions.cosmeticScarfColor;
        p.flip = clamp(Nelianoptions.cosmeticFlip, 0, 2);
        return p;
    }

    public boolean isEmpty() {
        return hat == HAT_NONE && !wings && !halo && !ears && !scarf && flip == 0;
    }

    /**
     * Compact form, e.g. {@code 1|4|3f51b5|1|8a2be2|35c9ff|0|ffc94a|1|242424|0|1|e53935}. The scarf fields
     * (12th and 13th) came later: older clients read the first 11 and ignore the rest.
     */
    public String encode() {
        return VERSION + '|' + hat + '|' + hex(hatColor) + '|' + (wings ? 1 : 0) + '|' + hex(wingLeft) + '|' + hex(wingRight)
                + '|' + (halo ? 1 : 0) + '|' + hex(haloColor) + '|' + (ears ? 1 : 0) + '|' + hex(earColor) + '|' + flip
                + '|' + (scarf ? 1 : 0) + '|' + hex(scarfColor);
    }

    /** Parses a string from the network. Anything malformed gives {@code null}. */
    public static CosmeticProfile decode(String s) {
        if (s == null || s.isEmpty() || s.length() > MAX_LENGTH) return null;
        String[] f = s.split("\\|", -1);
        if (f.length < 11 || !VERSION.equals(f[0])) return null;
        try {
            CosmeticProfile p = new CosmeticProfile();
            p.hat = clamp(Integer.parseInt(f[1]), 0, HAT_COUNT - 1);
            p.hatColor = color(f[2]);
            p.wings = "1".equals(f[3]);
            p.wingLeft = color(f[4]);
            p.wingRight = color(f[5]);
            p.halo = "1".equals(f[6]);
            p.haloColor = color(f[7]);
            p.ears = "1".equals(f[8]);
            p.earColor = color(f[9]);
            p.flip = clamp(Integer.parseInt(f[10]), 0, 2);
            if (f.length >= 13) {
                p.scarf = "1".equals(f[11]);
                p.scarfColor = color(f[12]);
            }
            return p;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String hex(int rgb) {
        String h = Integer.toHexString(rgb & 0xFFFFFF);
        return "000000".substring(h.length()) + h;
    }

    private static int color(String hex) {
        if (hex.length() != 6) throw new NumberFormatException(hex);
        return 0xFF000000 | Integer.parseInt(hex, 16);
    }

    private static int clamp(int v, int min, int max) {
        return v < min ? min : v > max ? max : v;
    }
}

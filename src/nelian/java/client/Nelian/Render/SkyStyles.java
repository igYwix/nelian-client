package client.Nelian.Render;

import client.Nelian.Nelianoptions;

/**
 * Time Changer "Advanced" sky styles: names, default colours and sliders, and the per-style saves
 * ({@code Nelianoptions.skySaved}). Copied from the 1.8.9 {@code Render/SkyRenderer} (the GL part is
 * {@link NelianSky} here); keep both in step.
 */
public final class SkyStyles
{
    public static final String[] STYLE_NAMES = {
            "Vaporwave", "Nebula", "Aurora", "Dusk", "Storm", "Galaxy", "Clouds", "Eclipse", "Planet" };

    /** What the four colour slots mean in each sky (same order as Zenith, Horizon, Sun, Accent). */
    public static final String[][] COLOR_NAMES = {
            { "Sky", "Horizon", "Sun", "Neon Line" },
            { "Space", "Horizon", "Sun / Moon", "Nebula" },
            { "Sky", "Horizon", "Sun / Moon", "Aurora" },
            { "Sky", "Horizon", "Sun", "Clouds" },
            { "Sky", "Horizon", "Lightning", "Clouds" },
            { "Space", "Horizon", "Sun / Moon", "Galaxy" },
            { "Sky", "Horizon", "Sun", "Clouds" },
            { "Sky", "Horizon", "Corona", "Horizon Glow" },
            { "Sky", "Horizon", "Sun", "Planet" } };

    /** The three sliders each sky has (all 0-100). */
    public static final String[][] PARAM_NAMES = {
            { "Neon Glow", "Sun Stripes", "Star Density" },
            { "Nebula Density", "Swirl", "Star Density" },
            { "Aurora Intensity", "Curtain Height", "Star Density" },
            { "Cloud Bands", "Sun Glow", "Star Density" },
            { "Cloud Cover", "Lightning", "Wind Speed" },
            { "Band Brightness", "Band Tilt", "Star Density" },
            { "Cloud Cover", "Softness", "Wind Speed" },
            { "Corona Size", "Darkness", "Star Density" },
            { "Planet Size", "Ring Tilt", "Star Density" } };

    private static final int[][] COLORS = {
            { 0x2B0F54, 0xFF6EC7, 0xFFE066, 0x00E5FF },
            { 0x070B2A, 0x3A1C71, 0xFFF3C4, 0xB05CFF },
            { 0x04101F, 0x1B4D5C, 0xFFF3C4, 0x50FFBE },
            { 0x2D1B4E, 0xFF9A5A, 0xFFD9A0, 0xC86B8A },
            { 0x1E2630, 0x46505C, 0xDCE6FF, 0x2A3038 },
            { 0x03040C, 0x141A33, 0xFFF3C4, 0xFFD6A8 },
            { 0x3C7FD9, 0xB8D8F5, 0xFFF4D6, 0xFFFFFF },
            { 0x05060C, 0x2A1A3A, 0xFFF0D0, 0xFF7A3C },
            { 0x0E1530, 0x3E5A8C, 0xFFF0D8, 0xD9A26B } };

    private static final int[][] PARAMS = {
            { 70, 50, 55 }, { 65, 45, 90 }, { 80, 50, 70 }, { 50, 60, 35 }, { 75, 45, 50 },
            { 70, 35, 85 }, { 55, 50, 40 }, { 50, 75, 70 }, { 55, 40, 60 } };

    private SkyStyles() { }

    /** Switches to another sky, keeping each sky's own colours and sliders. */
    public static void selectStyle(int style)
    {
        style = Math.max(0, Math.min(STYLE_NAMES.length - 1, style));
        if (style == Nelianoptions.skyStyle) return;
        java.util.Map<Integer, int[]> saved = readSaved();
        saved.put(Nelianoptions.skyStyle, current());
        int[] next = saved.get(style);
        load(style, next != null ? next : defaults(style));
        writeSaved(saved);
    }

    /** Puts the selected sky back to its designed look. */
    public static void resetStyle()
    {
        load(Nelianoptions.skyStyle, defaults(Nelianoptions.skyStyle));
    }

    /** Kept for old callers: selects the sky with its default look. */
    public static void applyPreset(int style)
    {
        style = Math.max(0, Math.min(STYLE_NAMES.length - 1, style));
        load(style, defaults(style));
    }

    private static int[] defaults(int style)
    {
        return new int[] { COLORS[style][0], COLORS[style][1], COLORS[style][2], COLORS[style][3],
                PARAMS[style][0], PARAMS[style][1], PARAMS[style][2] };
    }

    private static int[] current()
    {
        return new int[] { Nelianoptions.skyZenith, Nelianoptions.skyHorizon, Nelianoptions.skySun, Nelianoptions.skyAurora,
                Nelianoptions.skyParamA, Nelianoptions.skyParamB, Nelianoptions.skyParamC };
    }

    private static void load(int style, int[] v)
    {
        Nelianoptions.skyStyle = style;
        Nelianoptions.skyZenith = v[0] & 0xFFFFFF;
        Nelianoptions.skyHorizon = v[1] & 0xFFFFFF;
        Nelianoptions.skySun = v[2] & 0xFFFFFF;
        Nelianoptions.skyAurora = v[3] & 0xFFFFFF;
        Nelianoptions.skyParamA = Math.max(0, Math.min(100, v[4]));
        Nelianoptions.skyParamB = Math.max(0, Math.min(100, v[5]));
        Nelianoptions.skyParamC = Math.max(0, Math.min(100, v[6]));
    }

    private static java.util.Map<Integer, int[]> readSaved()
    {
        java.util.Map<Integer, int[]> map = new java.util.TreeMap<Integer, int[]>();
        String raw = Nelianoptions.skySaved;
        if (raw == null || raw.isEmpty()) return map;
        for (String entry : raw.split(";"))
        {
            try
            {
                int eq = entry.indexOf('=');
                if (eq < 0) continue;
                int style = Integer.parseInt(entry.substring(0, eq).trim());
                String[] parts = entry.substring(eq + 1).split(",");
                if (style < 0 || style >= STYLE_NAMES.length || parts.length != 7) continue;
                int[] v = new int[7];
                for (int i = 0; i < 7; i++) v[i] = Integer.parseInt(parts[i].trim());
                map.put(style, v);
            }
            catch (NumberFormatException ignored) { }
        }
        return map;
    }

    private static void writeSaved(java.util.Map<Integer, int[]> map)
    {
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<Integer, int[]> e : map.entrySet())
        {
            if (e.getKey() == Nelianoptions.skyStyle) continue;
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append('=');
            int[] v = e.getValue();
            for (int i = 0; i < v.length; i++) { if (i > 0) sb.append(','); sb.append(v[i]); }
        }
        Nelianoptions.skySaved = sb.toString();
    }

}

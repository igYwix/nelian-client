package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;

/**
 * Atmosphere (mod 34), same settings as 1.8.9: client side weather (Server/Clear/Rain/Thunder/Snow,
 * changing smoothly), fog distance (Default/Light/Off) and a colour tint for fog and sky. Hooks:
 * {@code Level.getRainLevel/getThunderLevel} (client only), {@code WeatherEffectRenderer},
 * {@code FogRenderer.setupFog}, {@code SkyRenderer}.
 */
public final class Atmosphere {
    public static final Setting.Mode AT_WEATHER = new Setting.Mode("Weather", "Server", "Server", "Clear", "Rain", "Thunder", "Snow");
    public static final Setting.Mode AT_FOG = new Setting.Mode("Fog", "Default", "Default", "Light", "Off");
    public static final Setting.Bool AT_TINT = new Setting.Bool("Color Tint", false);
    public static final Setting.Color AT_TINT_COLOR = new Setting.Color("Tint Color", 0x55FF9A5A);

    private static float rainLevel = -1.0F, thunderLevel = -1.0F;
    private static long weatherNanos;

    private Atmosphere() { }

    private static boolean weatherForced() {
        if (!Nelianoptions.atmosphereEnabled || AT_WEATHER.is("Server")) return false;
        // no forced rain in the Nether and the End
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return level == null || level.canHaveWeather();
    }

    private static void step(float vanillaRain, float vanillaThunder) {
        long now = System.nanoTime();
        float dt = weatherNanos == 0L ? 0.0F : Math.min(0.25F, (now - weatherNanos) / 1.0E9F);
        weatherNanos = now;
        float rainTarget = AT_WEATHER.is("Clear") ? 0.0F : 1.0F;
        float thunderTarget = AT_WEATHER.is("Thunder") ? 1.0F : 0.0F;
        if (rainLevel < 0.0F) {
            rainLevel = vanillaRain;
            thunderLevel = vanillaThunder;
        }
        float k = 1.0F - (float) Math.exp(-dt * 1.5F);
        rainLevel += (rainTarget - rainLevel) * k;
        thunderLevel += (thunderTarget - thunderLevel) * k;
    }

    public static float rainLevel(float vanilla) {
        if (!weatherForced()) {
            rainLevel = -1.0F;
            return vanilla;
        }
        step(vanilla, 0.0F);
        return rainLevel;
    }

    public static float thunderLevel(float vanilla) {
        if (!weatherForced()) return vanilla;
        return thunderLevel < 0.0F ? vanilla : thunderLevel;
    }

    /** Rain or snow in this column (forced weather also falls in dry biomes). */
    public static Biome.Precipitation precipitation(Biome.Precipitation vanilla) {
        if (!weatherForced()) return vanilla;
        return AT_WEATHER.is("Snow") ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
    }

    /** Fog distance for the open air (render distance fog). */
    public static void fog(FogData fog, FogType type, float farPlane) {
        if (!Nelianoptions.atmosphereEnabled || AT_FOG.is("Default") || type != FogType.ATMOSPHERIC) return;
        if (AT_FOG.is("Light")) {
            fog.renderDistanceStart = farPlane * 0.9F;
            fog.renderDistanceEnd = farPlane * 1.3F;
            fog.environmentalStart = Math.max(fog.environmentalStart, farPlane * 0.9F);
            fog.environmentalEnd = Math.max(fog.environmentalEnd, farPlane * 1.3F);
        } else {
            fog.renderDistanceStart = farPlane * 6.0F;
            fog.renderDistanceEnd = farPlane * 8.0F;
            fog.environmentalStart = farPlane * 6.0F;
            fog.environmentalEnd = farPlane * 8.0F;
        }
    }

    private static boolean tintActive(Entity camera) {
        if (!Nelianoptions.atmosphereEnabled || !AT_TINT.isOn()) return false;
        return camera == null || (!camera.isInWater() && !camera.isInLava());
    }

    /** Tints the fog/clear colour in place. */
    public static void tintFog(Vector4f color, Entity camera) {
        if (!tintActive(camera)) return;
        float[] t = tint(color.x, color.y, color.z);
        color.set(t[0], t[1], t[2], color.w);
    }

    /** Sky colour (RGB int) with the tint. */
    public static int tintSky(int rgb) {
        if (!tintActive(null)) return rgb;
        float[] t = tint(((rgb >> 16) & 255) / 255.0F, ((rgb >> 8) & 255) / 255.0F, (rgb & 255) / 255.0F);
        return (rgb & 0xFF000000) | Math.round(clamp(t[0]) * 255) << 16 | Math.round(clamp(t[1]) * 255) << 8 | Math.round(clamp(t[2]) * 255);
    }

    private static float clamp(float v) {
        return Math.max(0.0F, Math.min(1.0F, v));
    }

    private static float[] tint(float r, float g, float b) {
        int c = AT_TINT_COLOR.argb();
        float k = ((c >>> 24) & 255) / 255.0F;
        float br = Math.min(1.0F, Math.max(r, Math.max(g, b)));
        return new float[] {
                r + (((c >> 16) & 255) / 255.0F * br * 1.4F - r) * k,
                g + (((c >> 8) & 255) / 255.0F * br * 1.4F - g) * k,
                b + ((c & 255) / 255.0F * br * 1.4F - b) * k};
    }
}

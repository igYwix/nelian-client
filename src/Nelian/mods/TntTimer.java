package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.NametagRenderer;
import client.Nelian.mods.core.Setting;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.item.EntityTNTPrimed;

import java.util.Locale;

/**
 * TNT Timer: a label above lit TNT with the seconds left until it explodes.
 * Drawn with {@link NametagRenderer}, so it follows the Nametags settings
 * (style, scale, background colour and opacity, text shadow, through walls).
 * The fuse is the client's own count (vanilla 80 ticks); servers that change the fuse are not visible.
 */
public final class TntTimer {
    private TntTimer() { }

    public static final Setting.Mode FORMAT = new Setting.Mode("Format", "2.35s", "2.35s", "2.35", "2s");
    public static final Setting.Bool COLOR_BY_TIME = new Setting.Bool("Color By Time", true);
    public static final Setting.Slider MAX_DISTANCE = new Setting.Slider("Max Distance", 48.0F, 8.0F, 64.0F, 4.0F);

    /** Called at the end of RenderTNTPrimed.doRender. */
    public static void render(RenderManager rm, FontRenderer fr, EntityTNTPrimed tnt, double x, double y, double z, float partialTicks) {
        if (!Nelianoptions.tntTimerEnabled || rm.livingPlayer == null) return;
        double max = MAX_DISTANCE.getFloat();
        if (tnt.getDistanceSqToEntity(rm.livingPlayer) > max * max) return;

        float seconds = Math.max(0.0F, (tnt.fuse - partialTicks) / 20.0F);
        NametagRenderer.renderWorld(rm, fr, tnt, label(seconds), x, y, z, false);
    }

    /** Label text, e.g. "§a2.35s". */
    public static String label(float seconds) {
        String text;
        if (FORMAT.is("2s")) text = (int) Math.ceil(seconds) + "s";
        else if (FORMAT.is("2.35")) text = String.format(Locale.ROOT, "%.2f", seconds);
        else text = String.format(Locale.ROOT, "%.2fs", seconds);
        return COLOR_BY_TIME.isOn() ? color(seconds) + text : text;
    }

    /** Green with time to spare, yellow, then red in the last second. */
    private static String color(float seconds) {
        if (seconds > 2.5F) return "§a";
        if (seconds > 1.0F) return "§e";
        return "§c";
    }
}

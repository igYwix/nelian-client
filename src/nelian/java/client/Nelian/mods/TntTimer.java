package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.NametagRenderer;
import client.Nelian.mods.core.Setting;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.TntRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * TNT Timer (mod 47): a label above lit TNT with the seconds left until it explodes. Drawn as a
 * Nelian nametag ({@link NametagRenderer}), so it follows the Nametags settings (style, scale,
 * background, text shadow, through walls), even with the Nametags mod off. 1.21 syncs the real fuse
 * to the client, so servers with a longer fuse show the right time too.
 * Called at the end of {@code TntRenderer.submit}.
 */
public final class TntTimer {
    private TntTimer() { }

    public static final Setting.Mode FORMAT = new Setting.Mode("Format", "2.35s", "2.35s", "2.35", "2s");
    public static final Setting.Bool COLOR_BY_TIME = new Setting.Bool("Color By Time", true);
    public static final Setting.Slider MAX_DISTANCE = new Setting.Slider("Max Distance", 48.0F, 8.0F, 64.0F, 4.0F);

    public static void submit(TntRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!Nelianoptions.tntTimerEnabled) return;
        double max = MAX_DISTANCE.getFloat();
        if (state.distanceToCameraSq > max * max) return;
        float seconds = Math.max(0.0F, (state.fuseRemainingInTicks - 1.0F) / 20.0F);
        NametagRenderer.forceStyle = true;
        NametagRenderer.nextBadge = false;
        collector.submitNameTag(pose, new Vec3(0.0, state.boundingBoxHeight, 0.0), 0, label(seconds), true, state.lightCoords, state.distanceToCameraSq, camera);
        NametagRenderer.forceStyle = false;
    }

    public static Component label(float seconds) {
        String text;
        if (FORMAT.is("2s")) text = (int) Math.ceil(seconds) + "s";
        else if (FORMAT.is("2.35")) text = String.format(Locale.ROOT, "%.2f", seconds);
        else text = String.format(Locale.ROOT, "%.2fs", seconds);
        Component c = Component.literal(text);
        return COLOR_BY_TIME.isOn() ? c.copy().withStyle(color(seconds)) : c;
    }

    /** Green with time to spare, yellow, then red in the last second. */
    private static ChatFormatting color(float seconds) {
        if (seconds > 2.5F) return ChatFormatting.GREEN;
        if (seconds > 1.0F) return ChatFormatting.YELLOW;
        return ChatFormatting.RED;
    }
}

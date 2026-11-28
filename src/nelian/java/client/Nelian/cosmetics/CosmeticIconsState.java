package client.Nelian.cosmetics;

import java.util.List;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * All 3D item icons of the cosmetics page in one picture-in-picture pass (1.21 keeps one texture
 * per renderer class, so the icons cannot be separate states). Positions are real GUI pixels
 * relative to (x0, y0).
 */
public record CosmeticIconsState(
        List<Icon> icons,
        CosmeticProfile colors,
        Identifier skin,
        float time,
        int x0,
        int y0,
        int x1,
        int y1,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds
) implements PictureInPictureRenderState {
    /** {@code kind}: hat id 0..6 or {@link CosmeticPreview#WINGS}/{@code HALO}/{@code EARS}; (cx, cy) top of the head; k = GUI px per model px. */
    public record Icon(int kind, float cx, float cy, float k, float yaw) { }

    public CosmeticIconsState(List<Icon> icons, CosmeticProfile colors, Identifier skin, float time, int x0, int y0, int x1, int y1, @Nullable ScreenRectangle scissor) {
        this(icons, colors, skin, time, x0, y0, x1, y1, scissor, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissor));
    }

    @Override
    public float scale() {
        return 1.0F;
    }
}

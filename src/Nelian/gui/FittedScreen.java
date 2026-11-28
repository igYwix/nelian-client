package client.Nelian.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

/**
 * A screen laid out for a fixed design size (the 720x420 settings window plus a margin).
 * When the scaled screen is smaller than that, the screen is given a larger virtual size and
 * drawn shrunk by {@link #fit()} (EntityRenderer applies the scale and converts the mouse), so
 * the fixed-size layouts fit without being rewritten. Mouse events already use the virtual size
 * because GuiScreen maps them through {@code width}/{@code height}.
 */
public abstract class FittedScreen extends GuiScreen {
    private static final float DESIGN_W = 744.0F;
    private static final float DESIGN_H = 444.0F;
    private float fit = 1.0F;

    public float fit() {
        return fit;
    }

    @Override
    public void setWorldAndResolution(Minecraft mc, int width, int height) {
        fit = Math.max(0.35F, Math.min(1.0F, Math.min(width / DESIGN_W, height / DESIGN_H)));
        super.setWorldAndResolution(mc, Math.round(width / fit), Math.round(height / fit));
    }
}

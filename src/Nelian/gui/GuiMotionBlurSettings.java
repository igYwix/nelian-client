package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.MotionBlur;
import client.Nelian.Render.RenderUtil;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;

import java.io.IOException;

public class GuiMotionBlurSettings extends FittedScreen {
    private static final int panelwidth = NelianInterface.screenwidth, panelheight = NelianInterface.screenheight;
    private static final int MIN = 10, MAX = 95;

    private final GuiScreen parent;
    private boolean dragging = false;
    private final GuiSlider slider = new GuiSlider();
    private final Animation toggleAnim = new Animation(Easing.EASE_OUT_CUBIC, 100L);
    private boolean animInit = false;

    public GuiMotionBlurSettings(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
    }

    private int px() { return (width - panelwidth) / 2; }
    private int py() { return (height - panelheight) / 2; }

    @Override
    public void drawScreen(int mx, int my, float partialTicks) {
        int x = px(), y = py();

        client.Nelian.gui.BlurManager.backdrop();

        GlStateManager.pushMatrix();

        GuiStyle.drawBlurredPanel(x, y, panelwidth, panelheight, 12, 0xFF1A1A1A);
        GuiStyle.drawTitle("Motion Blur", x + 25, y + 20);

        int back = 35, bx = x + panelwidth - back - 15, by = y + 10;
        GuiStyle.drawBackButton(fontRendererObj, bx, by, back,
                mx >= bx && mx <= bx + back && my >= by && my <= by + back);

        int rx = x + 20, ry = y + 58, rw = panelwidth - 40;
        toggleRow(rx, ry, rw, "Enabled", "Turn motion blur on or off.", Nelianoptions.motionBlurEnabled, mx, my);
        int sy = ry + 64;
        if (dragging) {
            Nelianoptions.motionBlurStrength = GuiSlider.valueFromMouse(mx, rx, rw, MIN, MAX);
        }
        int value = Nelianoptions.motionBlurStrength;
        slider.draw(this.fontRendererObj, "Blur Strength", value + "%", value, MIN, MAX, rx, sy, rw, 38, mx, my);

        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        super.drawScreen(mx, my, partialTicks);
    }

    private void toggleRow(int x, int y, int w, String title, String desc, boolean on, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 52;
        GuiStyle.rect(x, y, w, 52, GuiStyle.RADIUS, hover ? GuiStyle.Theme.CARD_HOVER : GuiStyle.Theme.CARD);
        fontRendererObj.drawString(title, x + 14, y + 8, 0xFFFFFFFF);
        fontRendererObj.drawString(desc, x + 14, y + 29, 0xFFAAAAAA);
        int tx = x + w - 52, ty = y + 16;

        if (!animInit) {
            toggleAnim.setValue(on ? 1.0 : 0.0);
            animInit = true;
        }
        toggleAnim.animateTo(on ? 1.0 : 0.0);
        float progress = (float) toggleAnim.getValue();

        int trackColor = interpolateColor(GuiStyle.Theme.TOGGLE_OFF, GuiStyle.Theme.TOGGLE_ON, progress);
        RenderUtil.roundedRectangle(tx + 10, ty + 3, 28, 14, 7, trackColor);
        int thumbX = tx + 12 + Math.round(14 * progress);
        RenderUtil.roundedRectangle(thumbX, ty + 5, 10, 10, 5, 0xFFFFFFFF);
    }

    private static int interpolateColor(int from, int to, float progress) {
        float amount = Math.max(0.0F, Math.min(1.0F, progress));
        int a = Math.round(((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * amount);
        int r = Math.round(((from >>> 16) & 255) + (((to >>> 16) & 255) - ((from >>> 16) & 255)) * amount);
        int g = Math.round(((from >>> 8) & 255) + (((to >>> 8) & 255) - ((from >>> 8) & 255)) * amount);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) throws IOException {
        if (button == 0) {
            int x = px(), y = py(), bs = 35, bx = x + panelwidth - bs - 15, by = y + 10;
            if (mx >= bx && mx <= bx + bs && my >= by && my <= by + bs) {
                Nelianoptions.save();
                goBack(parent);
                return;
            }

            int rx = x + 20, ry = y + 58, rw = panelwidth - 40;

            if (mx >= rx && mx < rx + rw && my >= ry && my < ry + 52) {
                Nelianoptions.motionBlurEnabled = !Nelianoptions.motionBlurEnabled;
                if (!Nelianoptions.motionBlurEnabled) MotionBlur.reset();
                Nelianoptions.save();
                return;
            }

            int sy = ry + 64;
            float shown = slider.getRenderedValue(Nelianoptions.motionBlurStrength);
            if (GuiSlider.hitTest(mx, my, rx, sy, rw, 38, shown, MIN, MAX)) {
                dragging = true;
                Nelianoptions.motionBlurStrength = GuiSlider.valueFromMouse(mx, rx, rw, MIN, MAX);
                return;
            }
        }
        super.mouseClicked(mx, my, button);
    }

    @Override
    protected void mouseReleased(int mx, int my, int state) {
        if (dragging) {
            dragging = false;
            Nelianoptions.save();
        }
        super.mouseReleased(mx, my, state);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
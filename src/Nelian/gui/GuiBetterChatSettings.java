package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import java.io.IOException;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;

import java.util.HashMap;
import java.util.Map;
public class GuiBetterChatSettings extends FittedScreen {
    private static final int panelwidth = NelianInterface.screenwidth, panelheight = NelianInterface.screenheight;
    private static final float contentheight = 414F;
    private final GuiScreen parent;
    private long openTime;
    private int dragging = -1;
    private final SmoothScroll scroll = new SmoothScroll();
    private final GuiSlider[] sliders = {new GuiSlider(), new GuiSlider(), new GuiSlider(), new GuiSlider(), new GuiSlider()};
    private static final int[] min = {160, 45, 0, 0, 100};
    private static final int[] max = {500, 250, 220, 16, 1000};
    private static final String[] texts = {"Chat Width", "Chat Height", "Background Opacity", "Corner Radius", "Animation Duration"};
    public GuiBetterChatSettings(GuiScreen parent) { this.parent = parent; this.openTime = System.currentTimeMillis(); }
    @Override public void initGui() { this.openTime = System.currentTimeMillis(); }
    private int px() { return (width - panelwidth) / 2; }
    private int py() { return (height - panelheight) / 2; }
    private final Map<Integer, Animation> toggleAnimations = new HashMap<>();

    private void enableScissor(int x, int y, int w, int h) {
        ScaledResolution sr = new ScaledResolution(this.mc);
        int s = sr.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GuiStyle.scissor(this, x * s, this.mc.displayHeight - (y + h) * s, w * s, h * s);
    }

    private void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        scroll.wheel(Mouse.getEventDWheel(), 30);
    }

    @Override public void drawScreen(int mx, int my, float partialTicks) {
        float t = Math.min(1, (System.currentTimeMillis() - openTime) / 200.0F);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t), scale = 0.97F + 0.03F * ease;
        int x = px(), y = py();

        scroll.setMax(contentheight - (panelheight - 65));
        float scrollOffset = scroll.update();
        int cmy = (int)(my + scrollOffset);
	    BlurManager.drawblur(BlurManager.radious);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + panelwidth / 2F, y + panelheight / 2F, 0);
        GlStateManager.scale(scale, scale, 1);
        GlStateManager.translate(-(x + panelwidth / 2F), -(y + panelheight / 2F), 0);
        GuiStyle.drawBlurredPanel(x, y, panelwidth, panelheight, 12, 0xFF1A1A1A);
        GuiStyle.drawTitle("Better Chat", x + 25, y + 20);
        int back = 35, bx = x + panelwidth - back - 15, by = y + 10;
        GuiStyle.drawBackButton(fontRendererObj, bx, by, back, mx >= bx && mx <= bx + back && my >= by && my <= by + back);

        enableScissor(x, y + 55, panelwidth, panelheight - 65);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, -scrollOffset, 0);
        int rx = x + 20, ry = y + 58, rw = panelwidth - 40;
        toggleRow(rx, ry, rw, "Show Background", "Keep the panel visible while chat is closed.", Nelianoptions.chatBackgroundWhenClosed, mx, cmy, 0);
        int optionCardWidth = (rw - 12) / 2;
        toggleRow(rx, ry + 60, optionCardWidth, "Open Animation", "Fade and scale on open.", Nelianoptions.betterChatAnimation, mx, cmy, 1);
        toggleRow(rx + optionCardWidth + 12, ry + 60, rw - optionCardWidth - 12, "Player Heads", "Show skin heads in chat.", Nelianoptions.betterChatPlayerHeads, mx, cmy, 4);
        alignmentRow(rx, ry + 120, optionCardWidth, mx, cmy);
        themeRow(rx + optionCardWidth + 12, ry + 120, rw - optionCardWidth - 12, mx, cmy);
        for (int i = 0; i < texts.length; i++) drawSlider(rx, ry + 180 + i * 44, rw, i, mx, cmy);
        GlStateManager.popMatrix();
        disableScissor();

        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        super.drawScreen(mx, my, partialTicks);
    }

    private void toggleRow(int x, int y, int w, String title, String desc, boolean on, int mx, int my, int id) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 52;
        GuiStyle.card(x, y, w, 52, anim(100 + id, hover));
        fontRendererObj.drawString(title, x + 14, y + 8, GuiStyle.Theme.TEXT);
        fontRendererObj.drawString(desc, x + 14, y + 29, GuiStyle.Theme.DESC);
        int tx = x + w - 52, ty = y + 16;

        Animation anim = toggleAnimations.get(id);
        if (anim == null) {
            anim = new Animation(Easing.EASE_OUT_CUBIC, 180L);
            anim.setValue(on ? 1.0 : 0.0);
            toggleAnimations.put(id, anim);
        }
        anim.animateTo(on ? 1.0 : 0.0);
        float progress = (float) anim.getValue();

        GuiStyle.rect(tx, ty, 38, 20, 10, interpolateColor(GuiStyle.Theme.TOGGLE_OFF, GuiStyle.Theme.TOGGLE_ON, progress));
        GuiStyle.rect(tx + 2 + 18 * progress, ty + 2, 16, 16, 8, 0xFFFFFFFF);
    }

    private void alignmentRow(int x, int y, int w, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 52;
        GuiStyle.card(x, y, w, 52, anim(110, hover));
        fontRendererObj.drawString("Textbox Alignment", x + 14, y + 8, GuiStyle.Theme.TEXT);
        fontRendererObj.drawString("Align chat input text.", x + 14, y + 29, GuiStyle.Theme.DESC);

        int buttonWidth = 132, buttonHeight = 28;
        int buttonX = x + w - buttonWidth - 12, buttonY = y + 12;
        GuiStyle.rect(buttonX, buttonY, buttonWidth, buttonHeight, 8, GuiStyle.SEGMENT_BG);
        Animation alignment = toggleAnimations.get(2);
        if (alignment == null) {
            alignment = new Animation(Easing.EASE_OUT_CUBIC, 180L);
            alignment.setValue(Nelianoptions.betterChatInputCentered ? 1.0 : 0.0);
            toggleAnimations.put(2, alignment);
        }
        alignment.animateTo(Nelianoptions.betterChatInputCentered ? 1.0 : 0.0);
        float progress = (float)alignment.getValue();
        GuiStyle.rect(buttonX + 3 + 64.0F * progress, buttonY + 3, 62, 22, 7, GuiStyle.Theme.TOGGLE_ON);
        fontRendererObj.drawString("Left", buttonX + 17, buttonY + 10, interpolateColor(0xFFAAAAAA, 0xFFFFFFFF, 1.0F - progress));
        fontRendererObj.drawString("Center", buttonX + 75, buttonY + 10, interpolateColor(0xFFAAAAAA, 0xFFFFFFFF, progress));
    }

    private void themeRow(int x, int y, int w, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 52;
        GuiStyle.card(x, y, w, 52, anim(111, hover));
        fontRendererObj.drawString("Chat Theme", x + 14, y + 8, GuiStyle.Theme.TEXT);
        fontRendererObj.drawString("Light or dark background.", x + 14, y + 29, GuiStyle.Theme.DESC);

        int buttonWidth = 132, buttonHeight = 28;
        int buttonX = x + w - buttonWidth - 12, buttonY = y + 12;
        GuiStyle.rect(buttonX, buttonY, buttonWidth, buttonHeight, 8, GuiStyle.SEGMENT_BG);
        Animation theme = toggleAnimations.get(3);
        if (theme == null) {
            theme = new Animation(Easing.EASE_OUT_CUBIC, 180L);
            theme.setValue(Nelianoptions.betterChatLightTheme ? 1.0 : 0.0);
            toggleAnimations.put(3, theme);
        }
        theme.animateTo(Nelianoptions.betterChatLightTheme ? 1.0 : 0.0);
        float progress = (float)theme.getValue();
        GuiStyle.rect(buttonX + 3 + 64.0F * progress, buttonY + 3, 62, 22, 7, GuiStyle.Theme.TOGGLE_ON);
        fontRendererObj.drawString("Dark", buttonX + 17, buttonY + 10, interpolateColor(0xFFAAAAAA, 0xFFFFFFFF, 1.0F - progress));
        fontRendererObj.drawString("Light", buttonX + 78, buttonY + 10, interpolateColor(0xFFAAAAAA, 0xFFFFFFFF, progress));
    }
    /** 0..1 fade for a hover/selection state, eased over 150 ms. */
    private float anim(int id, boolean on) {
        Animation a = toggleAnimations.get(id);
        if (a == null) {
            a = new Animation(Easing.EASE_OUT_CUBIC, 150L);
            a.setValue(on ? 1.0 : 0.0);
            toggleAnimations.put(id, a);
        }
        a.animateTo(on ? 1.0 : 0.0);
        return (float) a.getValue();
    }

    private static int interpolateColor(int from, int to, float progress) {
        float amount = Math.max(0.0F, Math.min(1.0F, progress));
        int a = Math.round(((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * amount);
        int r = Math.round(((from >>> 16) & 255) + (((to >>> 16) & 255) - ((from >>> 16) & 255)) * amount);
        int g = Math.round(((from >>> 8) & 255) + (((to >>> 8) & 255) - ((from >>> 8) & 255)) * amount);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
    private int value(int index) {
        switch (index) {
            case 0: return Nelianoptions.betterChatWidth;
            case 1: return Nelianoptions.betterChatHeight;
            case 2: return Nelianoptions.betterChatBackgroundOpacity;
            case 3: return Nelianoptions.betterChatCornerRadius;
            default: return Nelianoptions.betterChatFadeDuration;
        }
    }
    private void setValue(int index, int value) {
        switch (index) {
            case 0: Nelianoptions.betterChatWidth = value; break;
            case 1: Nelianoptions.betterChatHeight = value; break;
            case 2: Nelianoptions.betterChatBackgroundOpacity = value; break;
            case 3: Nelianoptions.betterChatCornerRadius = value; break;
            default: Nelianoptions.betterChatFadeDuration = value;
        }
    }
    private void drawSlider(int x, int y, int w, int index, int mx, int my) {
        if (dragging == index) setValue(index, GuiSlider.valueFromMouse(mx, x, w, min[index], max[index]));
        int value = value(index);
        String valueLabel = value + (index == 4 ? " ms" : index == 2 ? "" : " px");
        this.sliders[index].draw(this.fontRendererObj, texts[index], valueLabel, value,
                min[index], max[index], x, y, w, 38, mx, my);
    }
    @Override protected void mouseClicked(int mx, int rawMy, int button) throws IOException {
        if (button == 0) {
            int x = px(), y = py(), bs = 35, bx = x + panelwidth - bs - 15, by = y + 10;
            if (mx >= bx && mx <= bx + bs && rawMy >= by && rawMy <= by + bs) { Nelianoptions.save(); mc.displayGuiScreen(parent); return; }
            int my = (int)(rawMy + scroll.offset());
            int rx = x + 20, ry = y + 58, rw = panelwidth - 40;
            if (mx >= rx && mx < rx + rw && my >= ry && my < ry + 52) {
                Nelianoptions.chatBackgroundWhenClosed = !Nelianoptions.chatBackgroundWhenClosed;
                GuiNelianOverlay.chatBackgroundWhenClosed = Nelianoptions.chatBackgroundWhenClosed;
                Nelianoptions.save(); return;
            }
            int optionCardWidth = (rw - 12) / 2;
            int optionsRowY = ry + 60;
            if (mx >= rx && mx < rx + optionCardWidth && my >= optionsRowY && my < optionsRowY + 52) {
                Nelianoptions.betterChatAnimation = !Nelianoptions.betterChatAnimation;
                Nelianoptions.save();
                return;
            }
            int playerHeadsX = rx + optionCardWidth + 12;
            int playerHeadsWidth = rw - optionCardWidth - 12;
            if (mx >= playerHeadsX && mx < playerHeadsX + playerHeadsWidth && my >= optionsRowY && my < optionsRowY + 52) {
                Nelianoptions.betterChatPlayerHeads = !Nelianoptions.betterChatPlayerHeads;
                Nelianoptions.save();
                return;
            }
            int alignmentY = ry + 120;
            int alignmentButtonX = rx + optionCardWidth - 132 - 12;
            int alignmentButtonY = alignmentY + 12;
            if (mx >= alignmentButtonX && mx < alignmentButtonX + 132
                    && my >= alignmentButtonY && my < alignmentButtonY + 28) {
                Nelianoptions.betterChatInputCentered = mx >= alignmentButtonX + 66;
                Nelianoptions.save();
                return;
            }
            int themeY = ry + 120;
            int themeX = rx + optionCardWidth + 12;
            int themeWidth = rw - optionCardWidth - 12;
            int themeButtonX = themeX + themeWidth - 132 - 12;
            int themeButtonY = themeY + 12;
            if (mx >= themeButtonX && mx < themeButtonX + 132
                    && my >= themeButtonY && my < themeButtonY + 28) {
                Nelianoptions.betterChatLightTheme = mx >= themeButtonX + 66;
                Nelianoptions.save();
                return;
            }
            for (int i = 0; i < texts.length; i++) {
                int sy = ry + 180 + i * 44;
                int current = value(i);
                float shown = this.sliders[i].getRenderedValue(current);
                if (GuiSlider.hitTest(mx, my, rx, sy, rw, 38, shown, min[i], max[i])) {
                    dragging = i;
                    setValue(i, GuiSlider.valueFromMouse(mx, rx, rw, min[i], max[i]));
                    return;
                }
            }
        }
        super.mouseClicked(mx, rawMy, button);
    }
    @Override protected void mouseReleased(int mx, int my, int state) {
        if (dragging >= 0) { dragging = -1; Nelianoptions.save(); }
        super.mouseReleased(mx, my, state);
    }
    @Override public boolean doesGuiPauseGame() { return false; }
}
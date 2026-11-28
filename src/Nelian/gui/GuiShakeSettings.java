package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import java.io.IOException;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;

import java.util.HashMap;
import java.util.Map;
public class GuiShakeSettings extends FittedScreen {

    private static final int coloroverlay = GuiStyle.Theme.OVERLAY;
    private static final int panelbackground = GuiStyle.Theme.PANEL;
    private static final int cardbackground = GuiStyle.Theme.CARD;
    private static final int cardhover = GuiStyle.Theme.CARD_HOVER;
    private static final int coloron = GuiStyle.Theme.TOGGLE_ON;
    private static final int coloroff = GuiStyle.Theme.TOGGLE_OFF;
    private static final int colortext = GuiStyle.Theme.TEXT;
    private static final int colordesc = GuiStyle.Theme.DESC;
    private final Map<Integer, Animation> toggleAnimations = new HashMap<>();
    private static final int panelwidth = NelianInterface.screenwidth;
    private static final int panelheight = NelianInterface.screenheight;
    private static final int cardw = NelianInterface.cardwidth;
    private static final int cardh = 46;
    private static final int gap = NelianInterface.gap;
    private float scrollOffset = 0f;
    private float targetScroll = 0f;
    private float maxScroll = 0f;
    private long openTime;
    private static final int ANIM_MS = 200;
    private final GuiScreen parent;
    private final ToggleRenderer toggles = new ToggleRenderer();

    public GuiShakeSettings(GuiScreen parent) {
        this.parent = parent;
        this.openTime = System.currentTimeMillis();
        Animation hurtCamAnim = new Animation(Easing.EASE_OUT_CUBIC, 180L);
        hurtCamAnim.setValue(Nelianoptions.shakeDisableHurtCam ? 1.0 : 0.0);
        toggleAnimations.put(0, hurtCamAnim);

        Animation bobbingAnim = new Animation(Easing.EASE_OUT_CUBIC, 180L);
        bobbingAnim.setValue(Nelianoptions.shakeMinimalizeBobbing ? 1.0 : 0.0);
        toggleAnimations.put(1, bobbingAnim);
    }

    private int panelX() { return (width - panelwidth) / 2; }
    private int panelY() { return (height - panelheight) / 2; }

    private float computeContentHeight() {
        float h = 22f + (cardh + gap) * 2;
        h += 20;
        return h;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float t = Math.min(1f, (System.currentTimeMillis() - openTime) / (float) ANIM_MS);
        float ease = 1f - (1f - t) * (1f - t) * (1f - t);
        float sc = 0.97f + 0.03f * ease;

        int px = panelX(), py = panelY();
        int contentTop = py + 55;
        int contentHeight = panelheight - 75;
        float totalH = computeContentHeight();
        maxScroll = Math.max(0, totalH - contentHeight);

        scrollOffset += (targetScroll - scrollOffset) * 0.2f;
        if (Math.abs(targetScroll - scrollOffset) < 0.1f) scrollOffset = targetScroll;
       scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
        drawSettingsRect(0, 0, width, height, coloroverlay);
        GlStateManager.pushMatrix();
        GlStateManager.translate(px + panelwidth * 0.5f, py + panelheight * 0.5f, 0);
        GlStateManager.scale(sc, sc, 1);
        GlStateManager.translate(-(px + panelwidth * 0.5f), -(py + panelheight * 0.5f), 0);
        GuiStyle.drawBlurredPanel(px, py, panelwidth, panelheight, 12, panelbackground);
        GuiStyle.drawTitle("Camera", px + 25, py + 20);
        int backSize = 35;
        int backX = px + panelwidth - backSize - 15;
        int backY = py + 10;
        boolean backHovered = mouseX >= backX && mouseX <= backX + backSize && 
                             mouseY >= backY && mouseY <= backY + backSize;

        GuiStyle.drawBackButton(mc.fontRendererObj, backX, backY, backSize, backHovered);
        int listStartY = py + 55;
        int startX = px + 20;
        enableScissor(px, listStartY, panelwidth, panelheight - 65);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, -scrollOffset, 0);
        int top = listStartY + 5;
        int w = (cardw * 3 + gap * 2 - 8) / 2;
        int cmy = (int) (mouseY + scrollOffset);
        drawSectionLabel("Camera", startX, top);
        drawToggleRow("Disable Hurt Cam", Nelianoptions.shakeDisableHurtCam,
                "No camera shake when you take damage.", startX, top + 16, w, mouseX, cmy, 0);
        drawToggleRow("Reduce Bobbing", Nelianoptions.shakeMinimalizeBobbing,
                "Less view bobbing while walking.", startX + w + 8, top + 16, w, mouseX, cmy, 1);

        GlStateManager.popMatrix();
        disableScissor();

        GlStateManager.popMatrix();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void enableScissor(int x, int y, int w, int h) {
        ScaledResolution sr = new ScaledResolution(this.mc);
        int scale = sr.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GuiStyle.scissor(this, x * scale, this.mc.displayHeight - (y + h) * scale, w * scale, h * scale);
    }

    private void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            targetScroll -= Math.signum(wheel) * 30;
            targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        }
    }

    private void drawSectionLabel(String text, int x, int y) {
        mc.fontRendererObj.drawString(text.toUpperCase(), x, y, colordesc);
    }

    private int drawToggleRow(String label, boolean value, String description,
            int x, int y, int w, int mouseX, int mouseY, int animIndex) {
boolean hRow = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + cardh;
drawSettingsRect(x, y, x + w, y + cardh, hRow ? cardhover : cardbackground);


mc.fontRendererObj.drawString(label, x + 14, y + 10, colortext);
mc.fontRendererObj.drawString(mc.fontRendererObj.trimStringToWidth(description, w - 70), x + 14, y + 25, colordesc);

int tgX = x + w - ToggleRenderer.getWidth() - 10;
int tgY = y + (cardh - ToggleRenderer.getHeight()) / 2;
toggles.draw(animIndex, tgX, tgY, value, false, mouseX, mouseY);

return y;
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
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) { 
            super.mouseClicked(mouseX, mouseY, mouseButton); 
            return; 
        }

        int px = panelX(), py = panelY();

        int backSize = 35;
        int backX = px + panelwidth - backSize - 15;
        int backY = py + 10;
        if (mouseX >= backX && mouseX <= backX + backSize && mouseY >= backY && mouseY <= backY + backSize) {
            Nelianoptions.save();
            Minecraft.getMinecraft().displayGuiScreen(parent);
            return;
        }

        int mouseYAdj = (int)(mouseY + scrollOffset);
        int startX = px + 20;
        int w = (cardw * 3 + gap * 2 - 8) / 2;
        int firstToggleY = py + 55 + 5 + 16;
        int secondToggleY = firstToggleY;
        int secondX = startX + w + 8;

        if (mouseX >= startX && mouseX <= startX + w &&
            mouseYAdj >= firstToggleY && mouseYAdj <= firstToggleY + cardh) {
            Nelianoptions.shakeDisableHurtCam = !Nelianoptions.shakeDisableHurtCam;
            Nelianoptions.save();
            return;
        }

        if (mouseX >= secondX && mouseX <= secondX + w &&
            mouseYAdj >= secondToggleY && mouseYAdj <= secondToggleY + cardh) {
            Nelianoptions.shakeMinimalizeBobbing = !Nelianoptions.shakeMinimalizeBobbing;
            Nelianoptions.save();
            return;
        }

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            Nelianoptions.save();
            Minecraft.getMinecraft().displayGuiScreen(parent);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
    private void drawSettingsRect(int x1, int y1, int x2, int y2, int color) {
        if (x1 == 0 && y1 == 0 && x2 == this.width && y2 == this.height) {
            net.minecraft.client.gui.Gui.drawRect(x1, y1, x2, y2, color);
            BlurManager.drawblur(BlurManager.radious);
            return;
        }
        int left = Math.min(x1, x2);
        int top = Math.min(y1, y2);
        int rectWidth = Math.abs(x2 - x1);
        int rectHeight = Math.abs(y2 - y1);
        if (rectWidth == 0 || rectHeight == 0) return;
        double radius = Math.min(8.0, Math.min(rectWidth, rectHeight) / 2.0);
        GuiStyle.rect(left, top, rectWidth, rectHeight, (float) radius, color);
    }
}
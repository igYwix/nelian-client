package client.Nelian.gui;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import client.Nelian.Nelianoptions;
import client.Nelian.gui.HudLayout.Element;
import client.Nelian.mods.CpsCounter;
import client.Nelian.mods.HudWidgets;
import client.Nelian.mods.ScoreboardHud;
public class NelianHudEditor extends GuiScreen {
    private static final int background = 0x80000000;
    private static final int colorselected = 0xCC8A2BE2;
    private static final int colorhover = 0x66FFFFFF;
    private static final int secondtext = 0xFFAAAAAA;
    private static final int scalecolor = 0xFFFFFFFF;
    private static final float MIN_SCALE = 0.5F, MAX_SCALE = 4.0F, SCALE_STEP = 0.05F;
    private static final int HANDLE_HIT = 7, SNAP = 30;
    private static final long holddelay = 500, repeat = 50;
    public static final CpsCounter INSTANCE = new CpsCounter();   
    private final List<Element> elements = HudLayout.ELEMENTS;
    private Element selected, dragging, scaling;
    private int scaleHandle, scaleAnchorX, scaleAnchorY, scaleBaseW, scaleBaseH;
    private int dragOffsetX, dragOffsetY, dragWidth, dragHeight;
    private float targetX, targetY;
    private long keyPressTime, lastKeyRepeatTime;
    private int keyDirectionX, keyDirectionY;
    private final GuiScreen parent;
    public NelianHudEditor(GuiScreen parent) {
        this.parent = parent;
        HudLayout.update();
    }
    private int textWidth(String s) {
        return mc.fontRendererObj.getStringWidth(s);
    }
    @Override
    public void initGui() {
        super.initGui();
        HudLayout.update();
    }
    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawRect(0, 0, width, height, background);
        HudGlass.newFrame();
        updateSmoothPosition();
        renderFPS();
        renderCPS();
        renderKeystrokes();
        ScoreboardHud.renderEditor();
        if (Nelianoptions.customHotbarEnabled) client.Nelian.mods.CustomHotbar.render(partialTicks);
        HudWidgets.render();
        if (dragging == null && scaling == null) {
            Element hovered = elementAt(mouseX, mouseY);
            if (hovered != null && hovered != selected) {
                drawOutline(hovered.getX(), hovered.getY(), hovered.width(), hovered.height(), 1, colorhover);
            }
        }
        if (selected != null && selected.enabled()) {
            int x = selected.getX(), y = selected.getY(), w = selected.width(), h = selected.height();
            drawOutline(x, y, w, h, 2, colorselected);
            drawScaleHandle(x, y);
            drawScaleHandle(x + w, y);
            drawScaleHandle(x, y + h);
            drawScaleHandle(x + w, y + h);
            drawInfo(selected);
        }
        mc.fontRendererObj.drawString("Drag to move  |  Corners to resize (Ctrl = free)  |  Wheel = scale  |  R = reset  |  Shift+Arrows = 10px", 10, height - 12, secondtext);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
    private void drawInfo(Element e) {
        float s = Math.round(e.getScale() * 100.0F) / 100.0F;
        String text = s + "x  " + e.width() + " x " + e.height();
        int tw = textWidth(text) + 8;
        int x = Math.max(0, Math.min(width - tw, e.getX()));
        int y = e.getY() >= 16 ? e.getY() - 16 : e.getY() + e.height() + 6;
        drawRect(x, y, x + tw, y + 12, 0xCC000000);
        mc.fontRendererObj.drawString(text, x + 4, y + 2, 0xFFFFFFFF);
    }
    @Override
    public void updateScreen() {
        super.updateScreen();
        if ((keyDirectionX != 0 || keyDirectionY != 0) && keyPressTime != 0) {
            long now = System.currentTimeMillis();
            if (now - keyPressTime >= holddelay && now - lastKeyRepeatTime >= repeat) {
                moveElement(keyDirectionX, keyDirectionY);
                lastKeyRepeatTime = now;
            }
        }
    }
    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            Nelianoptions.save();
            Minecraft.getMinecraft().displayGuiScreen(parent);
            return;
        }
        if (keyCode == Keyboard.KEY_R && selected != null) {
            rescale(selected, 1.0F);
            if (selected == HudLayout.HOTBAR) {
                Nelianoptions.customHotbarX = -1;
                Nelianoptions.customHotbarY = -1;
            }
            Nelianoptions.save();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }
    private void updateSmoothPosition() {
        if (dragging == null || scaling != null) return;
        float currentX = dragging.getX();
        float currentY = dragging.getY();
        float newX = currentX + (targetX - currentX) * 0.45F;
        float newY = currentY + (targetY - currentY) * 0.45F;
        if (Math.abs(targetX - newX) < 0.5F) newX = targetX;
        if (Math.abs(targetY - newY) < 0.5F) newY = targetY;
        dragging.setPos(Math.round(newX), Math.round(newY));
    }
    private void renderFPS() {
        if (!Nelianoptions.fpsEnabled) return;
        HudGlass.drawFps(Nelianoptions.fpsX, Nelianoptions.fpsY, Nelianoptions.fpsScale);
    }
    private void renderCPS() {
        if (!Nelianoptions.cpsEnabled) return;
        int l = INSTANCE.getLeftCPS(), r = INSTANCE.getRightCPS();
        HudGlass.drawCps(Nelianoptions.cpsX, Nelianoptions.cpsY, Nelianoptions.cpsScale, l, r,
                client.Nelian.mods.CpsRenderer.getCpsColor(l), client.Nelian.mods.CpsRenderer.getCpsColor(r));
    }
    private void renderKeystrokes() {
        if (Nelianoptions.keystrokesEnabled) client.Nelian.Render.KeystrokeRenderer.render();
    }
    private void drawOutline(int x, int y, int w, int h, int t, int color) {
        drawRect(x - t, y - t, x + w + t, y, color);
        drawRect(x - t, y + h, x + w + t, y + h + t, color);
        drawRect(x - t, y, x, y + h, color);
        drawRect(x + w, y, x + w + t, y + h, color);
    }
    private void drawScaleHandle(int x, int y) {
        drawRect(x - 5, y - 5, x + 5, y + 5, scalecolor);
        drawRect(x - 3, y - 3, x + 3, y + 3, colorselected);
    }
    private boolean isInside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
    private Element elementAt(int mx, int my) {
        for (int i = elements.size() - 1; i >= 0; i--) {
            Element e = elements.get(i);
            if (e.enabled() && isInside(mx, my, e.getX(), e.getY(), e.width(), e.height())) return e;
        }
        return null;
    }
    private int handleAt(Element e, int mx, int my) {
        int x = e.getX(), y = e.getY(), w = e.width(), h = e.height();
        int[][] corners = {{x, y}, {x + w, y}, {x, y + h}, {x + w, y + h}};
        for (int i = 0; i < 4; i++) {
            if (Math.abs(mx - corners[i][0]) <= HANDLE_HIT && Math.abs(my - corners[i][1]) <= HANDLE_HIT) return i;
        }
        return -1;
    }
    private void startScaling(Element e, int handle) {
        boolean left = handle == 0 || handle == 2;
        boolean top = handle == 0 || handle == 1;
        scaling = e;
        scaleHandle = handle;
        scaleAnchorX = left ? e.getX() + e.width() : e.getX();
        scaleAnchorY = top ? e.getY() + e.height() : e.getY();
        scaleBaseW = Math.max(1, e.baseW());
        scaleBaseH = Math.max(1, e.baseH());
    }
    private void applyScaleDrag(int mx, int my) {
        boolean left = scaleHandle == 0 || scaleHandle == 2;
        boolean top = scaleHandle == 0 || scaleHandle == 1;
        float dx = left ? scaleAnchorX - mx : mx - scaleAnchorX;
        float dy = top ? scaleAnchorY - my : my - scaleAnchorY;
        float s = (dx * scaleBaseW + dy * scaleBaseH) / (float) (scaleBaseW * scaleBaseW + scaleBaseH * scaleBaseH);
        if (!isCtrlKeyDown()) s = Math.round(s / SCALE_STEP) * SCALE_STEP;
        float maxW = left ? scaleAnchorX : width - scaleAnchorX;
        float maxH = top ? scaleAnchorY : height - scaleAnchorY;
        float maxS = Math.min(maxW / scaleBaseW, maxH / scaleBaseH);
        s = Math.max(MIN_SCALE, Math.min(MAX_SCALE, Math.min(s, maxS)));
        scaling.setScale(s);
        int w = scaling.width(), h = scaling.height();
        scaling.setPos(left ? scaleAnchorX - w : scaleAnchorX, top ? scaleAnchorY - h : scaleAnchorY);
    }
    private void rescale(Element e, float s) {
        float bw = Math.max(1, e.baseW()), bh = Math.max(1, e.baseH());
        float maxS = Math.min((width - e.getX()) / bw, (height - e.getY()) / bh);
        e.setScale(Math.max(MIN_SCALE, Math.min(MAX_SCALE, Math.min(s, maxS))));
    }
    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) {
            super.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }
        if (selected != null && selected.enabled()) {
            int handle = handleAt(selected, mouseX, mouseY);
            if (handle >= 0) {
                startScaling(selected, handle);
                return;
            }
        }
        Element e = elementAt(mouseX, mouseY);
        if (e != null) {
            dragging = e;
            selected = e;
            dragOffsetX = mouseX - e.getX();
            dragOffsetY = mouseY - e.getY();
            targetX = e.getX();
            targetY = e.getY();
            dragWidth = e.width();
            dragHeight = e.height();
            return;
        }
        selected = null;
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }
    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (scaling != null && clickedMouseButton == 0) {
            applyScaleDrag(mouseX, mouseY);
            return;
        }
        if (dragging != null && clickedMouseButton == 0) {
            targetX = Math.max(0, Math.min(Math.max(0, width - dragWidth), mouseX - dragOffsetX));
            targetY = Math.max(0, Math.min(Math.max(0, height - dragHeight), mouseY - dragOffsetY));
            if (Math.abs(Math.round(targetX) + dragWidth / 2 - width / 2) <= SNAP) targetX = (width - dragWidth) / 2;
            if (Math.abs(Math.round(targetY) + dragHeight / 2 - height / 2) <= SNAP) targetY = (height - dragHeight) / 2;
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }
    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (state == 0) {
            if (scaling != null) {
                scaling = null;
                Nelianoptions.save();
                return;
            }
            if (dragging != null) {
                int x = Math.round(Math.max(0, Math.min(width - dragWidth, targetX)));
                int y = Math.round(Math.max(0, Math.min(height - dragHeight, targetY)));
                dragging.setPos(x, y);
                dragging = null;
                Nelianoptions.save();
            }
        }
        super.mouseReleased(mouseX, mouseY, state);
    }
    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || scaling != null || dragging != null) return;
        int mx = Mouse.getEventX() * width / mc.displayWidth;
        int my = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        Element e = elementAt(mx, my);
        if (e == null) e = selected;
        if (e == null) return;
        selected = e;
        float stepped = (Math.round(e.getScale() / SCALE_STEP) + (wheel > 0 ? 1 : -1)) * SCALE_STEP;
        rescale(e, stepped);
    }
    @Override
    public void handleKeyboardInput() throws IOException {
        int keyCode = Keyboard.getEventKey();
        boolean keyDown = Keyboard.getEventKeyState();
        if (keyCode == Keyboard.KEY_ESCAPE && keyDown) {
            Nelianoptions.save();
            Minecraft.getMinecraft().displayGuiScreen(parent);
            return;
        }
        if (selected != null) {
            boolean arrow = keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN
                    || keyCode == Keyboard.KEY_LEFT || keyCode == Keyboard.KEY_RIGHT;
            if (arrow && keyDown) {
                int step = isShiftKeyDown() ? 10 : 1;
                int dx = keyCode == Keyboard.KEY_LEFT ? -step : keyCode == Keyboard.KEY_RIGHT ? step : 0;
                int dy = keyCode == Keyboard.KEY_UP ? -step : keyCode == Keyboard.KEY_DOWN ? step : 0;
                keyDirectionX = dx;
                keyDirectionY = dy;
                keyPressTime = System.currentTimeMillis();
                lastKeyRepeatTime = 0;
                moveElement(dx, dy);
            } else if (arrow) {
                keyDirectionX = 0;
                keyDirectionY = 0;
                keyPressTime = 0;
                lastKeyRepeatTime = 0;
            }
        }
        super.handleKeyboardInput();
    }
    private void moveElement(int dx, int dy) {
        if (selected == null) return;
        int newX = Math.max(0, Math.min(width - selected.width(), selected.getX() + dx));
        int newY = Math.max(0, Math.min(height - selected.height(), selected.getY() + dy));
        selected.setPos(newX, newY);
    }
    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
    @Override
    public void onGuiClosed() {
        Nelianoptions.save();
        super.onGuiClosed();
    }
}
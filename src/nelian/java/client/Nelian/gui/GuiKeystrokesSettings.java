package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.hud.HudGlass;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** Keystrokes settings (mod 7), same layout as the 1.8.9 page. */
public class GuiKeystrokesSettings extends SettingsPage {
    private static final int CARD_W = 210, GAP = 15;
    /** Row y of each section (keys, size, colours, display) relative to the list top. */
    private static final int[] SECTION_Y = {16, 126, 186, 296};
    private static final int PREVIEW_Y = 344;
    private static final String[] SECTION_NAMES = {"Keys", "Size", "Colors", "Display"};

    public GuiKeystrokesSettings(Screen parent) {
        super(parent, "Keystrokes");
    }

    private int contentW() { return CARD_W * 3 + GAP * 2; }
    private int colW() { return (contentW() - ROW_GAP) / 2; }
    private int cellX(int i) { return startX() + (i % 2) * (colW() + ROW_GAP); }
    private int cellY(int section, int i) { return top() + SECTION_Y[section] + (i / 2) * (CARD_H + ROW_GAP); }

    @Override
    protected float contentHeight() {
        return PREVIEW_Y + 110;
    }

    @Override
    protected void build() {
        for (int s = 0; s < SECTION_NAMES.length; s++) addSection(SECTION_NAMES[s], startX(), top() + SECTION_Y[s] - 14);
        addToggle("WASD", cellX(0), cellY(0, 0), colW(), () -> Nelianoptions.keystrokesShowWASD, () -> Nelianoptions.keystrokesShowWASD ^= true);
        addToggle("Space Bar", cellX(1), cellY(0, 1), colW(), () -> Nelianoptions.keystrokesShowSpace, () -> Nelianoptions.keystrokesShowSpace ^= true);
        addToggle("Left Mouse", cellX(2), cellY(0, 2), colW(), () -> Nelianoptions.keystrokesShowLMB, () -> Nelianoptions.keystrokesShowLMB ^= true);
        addToggle("Right Mouse", cellX(3), cellY(0, 3), colW(), () -> Nelianoptions.keystrokesShowRMB, () -> Nelianoptions.keystrokesShowRMB ^= true);

        addSlider("Key Size", cellX(0), cellY(1, 0), colW(), () -> Nelianoptions.keystrokesKeySize, v -> Nelianoptions.keystrokesKeySize = v, 15, 60);
        addSlider("Gap", cellX(1), cellY(1, 1), colW(), () -> Nelianoptions.keystrokesGap, v -> Nelianoptions.keystrokesGap = v, 0, 15);

        addColor("Key Color", cellX(0), cellY(2, 0), colW(), () -> Nelianoptions.keystrokesColorNormal, c -> Nelianoptions.keystrokesColorNormal = c);
        addColor("Pressed Color", cellX(1), cellY(2, 1), colW(), () -> Nelianoptions.keystrokesColorPressed, c -> Nelianoptions.keystrokesColorPressed = c);
        addColor("Text Color", cellX(2), cellY(2, 2), colW(), () -> Nelianoptions.keystrokesColorText, c -> Nelianoptions.keystrokesColorText = c);
        addToggle("Rounded Corners", cellX(3), cellY(2, 3), colW(), () -> Nelianoptions.keystrokesRoundedCorners, () -> Nelianoptions.keystrokesRoundedCorners ^= true);

        addToggle("Show CPS", cellX(0), cellY(3, 0), colW(), () -> Nelianoptions.keystrokesShowCPS, () -> Nelianoptions.keystrokesShowCPS ^= true);
        addToggle("Background", cellX(1), cellY(3, 1), colW(), () -> Nelianoptions.keystrokesBackground, () -> Nelianoptions.keystrokesBackground ^= true);
        addSection("Preview", startX(), top() + PREVIEW_Y);
    }

    @Override
    protected void drawExtra(GuiGraphics g, int mouseX, int mouseY) {
        int cx = startX() + contentW() / 2, cy = top() + PREVIEW_Y + 56;
        int size = Math.min(Nelianoptions.keystrokesKeySize, 20);
        int gap = Math.min(Nelianoptions.keystrokesGap, 5);
        int sx = cx - (size * 3 + gap * 2) / 2;
        int sy = cy - size / 2;
        key(g, sx + size + gap, sy, size, size, "W", down(GLFW.GLFW_KEY_W));
        key(g, sx, sy + size + gap, size, size, "A", down(GLFW.GLFW_KEY_A));
        key(g, sx + size + gap, sy + size + gap, size, size, "S", down(GLFW.GLFW_KEY_S));
        key(g, sx + (size + gap) * 2, sy + size + gap, size, size, "D", down(GLFW.GLFW_KEY_D));
        if (Nelianoptions.keystrokesShowLMB) key(g, sx - size - 5, sy, size, size, "LMB", mouse(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        if (Nelianoptions.keystrokesShowRMB) key(g, sx + (size + gap) * 3 + 5, sy, size, size, "RMB", mouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT));
        if (Nelianoptions.keystrokesShowSpace) key(g, sx, sy + (size + gap) * 2, size * 3 + gap * 2, size, "SPACE", down(GLFW.GLFW_KEY_SPACE));
    }

    private static boolean down(int key) {
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key);
    }

    private static boolean mouse(int button) {
        return GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().handle(), button) == GLFW.GLFW_PRESS;
    }

    private static void key(GuiGraphics g, int x, int y, int w, int h, String text, boolean pressed) {
        int color = pressed ? Nelianoptions.keystrokesColorPressed : Nelianoptions.keystrokesColorNormal;
        if (Nelianoptions.keystrokesBackground) {
            HudGlass.surface(g, x, y, w, h, Nelianoptions.keystrokesRoundedCorners ? Nelianoptions.keystrokesCornerRadius : 0, color);
        }
        Draw.text(g, text, x + (w - Draw.width(text)) / 2, y + (h - 9) / 2, Nelianoptions.keystrokesColorText);
    }
}

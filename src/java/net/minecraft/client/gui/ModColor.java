package net.minecraft.client.gui;

import java.awt.Color;

public class ModColor {
    private int color;
    private boolean enabled = true;
    private DynamicColorMode mode = DynamicColorMode.STATIC;

    public enum DynamicColorMode {
        STATIC,
        RAINBOW,
        BREATHING
    }

    public ModColor(int color) {
        this.color = color;
    }

    public int getColorInt() {
        return color;
    }

    public void setColor(int color) {
        this.color = color;
    }

    public Color getColor() {
        return new Color(color, true);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public DynamicColorMode getMode() {
        return mode;
    }

    public void setMode(DynamicColorMode mode) {
        this.mode = mode;
    }
}
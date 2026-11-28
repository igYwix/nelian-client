package client.Nelian.hud;

import client.Nelian.Nelianoptions;
import client.Nelian.gui.Draw;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Drag HUD widgets around. Scroll over a widget to scale it, R resets the hovered widget's scale.
 * Positions snap to the screen edges and centre lines (hold Shift to move freely).
 */
public final class NelianHudEditor extends Screen {
    private static final int SNAP = 4;

    private final @Nullable Screen parent;
    private @Nullable HudElement dragging;
    private double grabX, grabY;
    private int guideX = Integer.MIN_VALUE, guideY = Integer.MIN_VALUE;

    public NelianHudEditor(@Nullable Screen parent) {
        super(Component.literal("HUD Editor"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // Keep the world visible: only a light shade, no blur.
        g.fill(0, 0, this.width, this.height, 0x40000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        if (guideX != Integer.MIN_VALUE) g.fill(guideX, 0, guideX + 1, this.height, 0x806F5FD0);
        if (guideY != Integer.MIN_VALUE) g.fill(0, guideY, this.width, guideY + 1, 0x806F5FD0);

        HudElement hover = dragging != null ? dragging : at(mouseX, mouseY);
        for (HudElement e : NelianHud.ELEMENTS) {
            if (!e.enabled()) continue;
            float s = e.scale();
            float w = e.width(true) * s, h = e.height(true) * s;
            int border = e == hover ? 0xCC6F5FD0 : 0x40FFFFFF;
            Draw.roundOutline(g, e.x() - 1, e.y() - 1, w + 2, h + 2, 3, border);
            Draw.roundRect(g, e.x() - 1, e.y() - 1, w + 2, h + 2, 3, 0x18FFFFFF);
        }
        NelianHud.renderAll(g, true);

        String hint = hover != null
                ? hover.name + "  ·  " + Math.round(hover.scale() * 100) + "%  ·  scroll to scale, R to reset"
                : "Drag widgets to move them  ·  Esc to finish";
        int w = Draw.width(hint) + 16;
        Draw.pill(g, (this.width - w) / 2.0F, this.height - 26, w, 16, 0xC8121318);
        Draw.textCentered(g, hint, this.width / 2.0F, this.height - 22, Draw.TEXT_DIM);
    }

    private @Nullable HudElement at(double mx, double my) {
        for (int i = NelianHud.ELEMENTS.size() - 1; i >= 0; i--) {
            HudElement e = NelianHud.ELEMENTS.get(i);
            if (!e.enabled()) continue;
            float s = e.scale();
            if (Draw.inside(mx, my, e.x(), e.y(), e.width(true) * s, e.height(true) * s)) return e;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            HudElement e = at(event.x(), event.y());
            if (e != null) {
                dragging = e;
                grabX = event.x() - e.x();
                grabY = event.y() - e.y();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        float s = dragging.scale();
        int w = Math.round(dragging.width(true) * s), h = Math.round(dragging.height(true) * s);
        int x = (int) Math.round(event.x() - grabX);
        int y = (int) Math.round(event.y() - grabY);
        guideX = guideY = Integer.MIN_VALUE;
        if (!event.hasShiftDown()) {
            int cx = this.width / 2, cy = this.height / 2;
            if (Math.abs(x) < SNAP) x = 0;
            if (Math.abs(x + w - this.width) < SNAP) x = this.width - w;
            if (Math.abs(x + w / 2 - cx) < SNAP) { x = cx - w / 2; guideX = cx; }
            if (Math.abs(y) < SNAP) y = 0;
            if (Math.abs(y + h - this.height) < SNAP) y = this.height - h;
            if (Math.abs(y + h / 2 - cy) < SNAP) { y = cy - h / 2; guideY = cy; }
        }
        x = Math.max(0, Math.min(this.width - w, x));
        y = Math.max(0, Math.min(this.height - h, y));
        dragging.setPosition(x, y);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != null) {
            dragging = null;
            guideX = guideY = Integer.MIN_VALUE;
            Nelianoptions.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        HudElement e = at(mx, my);
        if (e == null || v == 0) return super.mouseScrolled(mx, my, h, v);
        float s = Math.max(0.5F, Math.min(2.0F, Math.round((e.scale() + (v > 0 ? 0.1F : -0.1F)) * 10) / 10.0F));
        e.setScale(s);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_R) {
            HudElement e = at(this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow()),
                    this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow()));
            if (e != null) {
                e.setScale(1.0F);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Nelianoptions.save();
        this.minecraft.setScreen(parent);
    }
}

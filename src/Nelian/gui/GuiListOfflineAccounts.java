package client.Nelian.gui;

import client.Nelian.Render.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import java.util.List;

public class GuiListOfflineAccounts extends GuiSlot {
    private static final int cardbg = 0xFF2A2A2A;
    private static final int cardhover = 0xFF3A3A3A;
    private static final int selectedclr = 0xFF35283F;
    private static final int accent = 0xFF8A2BE2;
    private static final int title = 0xFFFFFFFF;
    private static final int desc = 0xFFAAAAAA;
    private static final int rowh = 40;
    private static final int gaprow = 8;
    private static final int side = 20;
    private final GuiOfflineManager parent;
    private final List<String> accounts;
    private int selectedIndex = -1;
    private float scrollOffset = 0f;
    private float targetScroll = 0f;
    private float maxScroll = 0f;
    private boolean wasMouseDown = false;

    public GuiListOfflineAccounts(GuiOfflineManager parent, Minecraft mc, List<String> accounts) {
        super(mc, parent.width, parent.height, 35, parent.height - 65, rowh + gaprow);
        this.parent = parent;
        this.accounts = accounts;
    }

    @Override
    protected int getSize() {
        return accounts.size();
    }

    @Override
    protected void elementClicked(int slotIndex, boolean isDoubleClick, int mouseX, int mouseY) {
        selectedIndex = slotIndex;
        parent.accountSelected();
    }

    @Override
    protected boolean isSelected(int slotIndex) {
        return selectedIndex == slotIndex;
    }

    @Override
    protected void drawBackground() {
    }

    @Override
    protected void drawSlot(int slotIndex, int x, int y, int rowHeight, int mouseX, int mouseY) {
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int rowWidth = this.width - side * 2;
        int visibleHeight = this.bottom - this.top;
        int totalHeight = accounts.isEmpty() ? 0 : accounts.size() * (rowh + gaprow) - gaprow;
        maxScroll = Math.max(0, totalHeight - visibleHeight);
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            targetScroll -= Math.signum(wheel) * 30;
            targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        }
        scrollOffset += (targetScroll - scrollOffset) * client.Nelian.Render.animation.FrameTime.ease(0.2F);
        if (Math.abs(targetScroll - scrollOffset) < 0.1f) {
            scrollOffset = targetScroll;
        }
        boolean mouseDown = Mouse.isButtonDown(0);
        boolean justClicked = mouseDown && !wasMouseDown;
        wasMouseDown = mouseDown;
        enableScissor(this.left, this.top, this.width, visibleHeight);
        if (accounts.isEmpty()) {
            String empty = "No accounts added yet";
            int textX = this.left + (this.width - mc.fontRendererObj.getStringWidth(empty)) / 2;
            int textY = this.top + (visibleHeight - mc.fontRendererObj.FONT_HEIGHT) / 2;
            mc.fontRendererObj.drawString(empty, textX, textY, desc);
        }
        int rowX = this.left + side;
        for (int i = 0; i < accounts.size(); i++) {
            int rowY = this.top + i * (rowh + gaprow) - (int) scrollOffset;
            if (rowY + rowh < this.top || rowY > this.bottom) {
                continue;
            }
            boolean hovered = mouseX >= rowX && mouseX <= rowX + rowWidth && mouseY >= rowY && mouseY <= rowY + rowh && mouseY >= this.top && mouseY <= this.bottom;
            if (hovered && justClicked) {
                elementClicked(i, false, mouseX, mouseY);
            }
            boolean selected = isSelected(i);
            int cardColor = selected ? selectedclr : (hovered ? cardhover : cardbg);
            RenderUtil.roundedRectangle(rowX, rowY, rowWidth, rowh, 8, cardColor);
            if (selected) {
                RenderUtil.roundedRectangle(rowX, rowY + 8, 3, rowh - 16, 1.5, accent);
            }
            String username = accounts.get(i);
            mc.fontRendererObj.drawString(username, rowX + 16, rowY + (rowh - mc.fontRendererObj.FONT_HEIGHT) / 2, title);
            if (selected) {
                String tag = "Selected";
                int tagWidth = mc.fontRendererObj.getStringWidth(tag);
                mc.fontRendererObj.drawString(tag, rowX + rowWidth - tagWidth - 14, rowY + (rowh - mc.fontRendererObj.FONT_HEIGHT) / 2, accent);
            }
        }
        disableScissor();
    }

    private void enableScissor(int x, int y, int w, int h) {
        ScaledResolution sr = new ScaledResolution(this.mc);
        int scale = sr.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x * scale, this.mc.displayHeight - (y + h) * scale, w * scale, h * scale);
    }

    private void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }
}
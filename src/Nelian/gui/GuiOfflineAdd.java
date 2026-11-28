package client.Nelian.gui;

import org.lwjgl.input.Keyboard;

import client.Nelian.OfflineAccountManager;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

import java.io.IOException;

public class GuiOfflineAdd extends GuiScreen {

    private final GuiScreen parentScreen;

    private GuiTextField usernameField;
    private GuiButton addButton;
    private GuiButton cancelButton;

    public GuiOfflineAdd(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);

        usernameField = new GuiTextField(
                0,
                fontRendererObj,
                width / 2 - 100,
                height / 2 - 10,
                200,
                20
        );

        usernameField.setMaxStringLength(16);
        usernameField.setFocused(true);

        addButton = new GuiButton(
                1,
                width / 2 - 105,
                height / 2 + 25,
                100,
                20,
                "Add"
        );

        cancelButton = new GuiButton(
                2,
                width / 2 + 5,
                height / 2 + 25,
                100,
                20,
                "Cancel"
        );

        buttonList.add(addButton);
        buttonList.add(cancelButton);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 1) {
            String username = usernameField.getText().trim();

            if (!username.isEmpty()) {
                OfflineAccountManager.addAccount(username);
                mc.displayGuiScreen(parentScreen);
            }

            return;
        }

        if (button.id == 2) {
            mc.displayGuiScreen(parentScreen);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (usernameField.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }

        if (keyCode == Keyboard.KEY_RETURN) {
            actionPerformed(addButton);
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parentScreen);
            return;
        }

        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        usernameField.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        usernameField.updateCursorCounter();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        drawCenteredString(
                fontRendererObj,
                "Add Offline Account",
                width / 2,
                height / 2 - 40,
                0xFFFFFF
        );

        usernameField.drawTextBox();

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }
}
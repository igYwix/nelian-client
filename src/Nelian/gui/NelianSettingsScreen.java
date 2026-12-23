package client.Nelian.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import client.Nelian.Render.RenderUtil;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiOptionButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.optifine.gui.GuiOptionButtonOF;
import net.optifine.gui.GuiScreenOF;
import net.optifine.gui.TooltipManager;
import net.optifine.gui.TooltipProviderOptions;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public abstract class NelianSettingsScreen extends GuiScreenOF
{
    protected static final int pw = 410;
    protected static final int PH = 344;
    protected static final int bw = 180;
    protected static final int gap = 12;
    protected static final int step = 24;
    private static final int searchwidth = 170;
    private static final int searchheight = 18;
    private static final int accent = 0xFF6F5FD0;
    private static final int Ahover = 0xFF7E6EDC;
    private static final int vclr = 0xFFB8B0F0;
    private static final int panelcolor = NelianInterface.colorpanelbackground;
    private static final int cardcolor = NelianInterface.colorcardbackground;
    private static final int cardhover = NelianInterface.colorcardhover;
    private static final int titlecolor = NelianInterface.colortitle;
    private static final int desccolor = NelianInterface.colordesc;
    protected final GuiScreen parent;
    protected final GameSettings settings;
    protected String title = "";
    protected String subtitle = "";
    public final List<Item> allItems = new ArrayList<Item>();
    private final List<Item> items = new ArrayList<Item>();
    private final Animation openAnim = new Animation(Easing.EASE_OUT_CUBIC, 200L);
    private final TooltipManager tooltipManager = new TooltipManager(this, new TooltipProviderOptions());
    private boolean closing;
    private int px;
    private int py;
    private int ph;
    private int viewTop;
    private int viewBottom;
    private int cursorY;
    private int col;
    private float scroll;
    private float targetScroll;
    private float maxScroll;
    private GuiButton focusButton;
    private String curSection = "";
    private GuiTextField searchField;
    private String searchText = "";
    private boolean animateLayout;
    private int layoutOrder;

    private static class Item
    {
        GuiButton button;
        GuiButton anchor;
        String section;
        String sectionName = "";
        int relY;
        float curY;
        float appear = 1.0F;
        /** In frames of 60 FPS. */
        float delay;
        boolean shown;
        boolean wasShown;
        Item follow;
    }
    protected void refreshOptions()
    {
        for (Item it : this.allItems)
        {
            if (it.button instanceof GuiOptionButton)
            {
                GameSettings.Options opt = ((GuiOptionButton)it.button).returnEnumOptions();
                it.button.displayString = this.settings.getKeyBinding(opt);
            }
        }
    }
    protected NelianSettingsScreen(GuiScreen parent, GameSettings settings)
    {
        this.parent = parent;
        this.settings = settings;
    }

    protected abstract void build();

    protected void onButtonClicked(GuiButton button)
    {
    }

    protected boolean searchEnabled()
    {
        return true;
    }

    protected void addSection(String text)
    {
        Item it = new Item();
        it.section = text;
        this.allItems.add(it);
        this.curSection = text;
    }

    protected void addOption(GameSettings.Options option)
    {
        GuiButton b;

        if (option.getEnumFloat())
        {
            b = new NSlider(option.returnEnumOrdinal(), option, this.settings);
        }
        else
        {
            b = new NOptionButton(option.returnEnumOrdinal(), option, this.settings.getKeyBinding(option));
        }

        this.place(b);
    }

    protected GuiButton addButton(int id, String text)
    {
        GuiButton b = new NButton(id, 0, 0, bw, 20, text);
        this.place(b);
        return b;
    }

    public void place(GuiButton b)
    {
        Item it = new Item();
        it.button = b;
        it.sectionName = this.curSection;
        this.allItems.add(it);
    }

    protected void attach(GuiButton b, GuiButton to)
    {
        Item it = new Item();
        it.button = b;
        it.anchor = to;
        it.sectionName = this.curSection;
        this.allItems.add(it);
    }

    protected void setFocus(GuiButton b)
    {
        this.focusButton = b;
    }

    protected boolean isBusy()
    {
        return false;
    }

    protected void drawOverlay(int x, int y, int w, int h)
    {
    }

    protected void afterDraw()
    {
    }

    protected GuiScreen getCloseTarget()
    {
        return this.parent;
    }

    protected void drawBackdrop()
    {
        if (this.mc.theWorld != null)
        {
            client.Nelian.gui.BlurManager.backdrop();
        }
        else
        {
            GlobalMenuBackground.get().render(this, this.width, this.height);
        }
    }

    protected void playClickSound(GuiButton b)
    {
        b.playPressSound(this.mc.getSoundHandler());
    }

    protected void openChild(GuiScreen screen)
    {
        this.mc.gameSettings.saveOptions();
        this.mc.displayGuiScreen(screen);
    }

    private boolean matches(Item it, String q)
    {
        String s = it.button.displayString;
        int sep = s.indexOf(": ");
        String label = (sep >= 0 ? s.substring(0, sep) : s).toLowerCase(Locale.ROOT);
        return label.contains(q) || it.sectionName.toLowerCase(Locale.ROOT).contains(q);
    }

    private void settle(Item it)
    {
        it.shown = true;

        if (!this.animateLayout)
        {
            it.curY = it.relY;
            it.appear = 1.0F;
            it.delay = 0;
        }
        else if (!it.wasShown)
        {
            it.curY = it.relY + 10;
            it.appear = 0.0F;
            it.delay = Math.min(this.layoutOrder, 14);
        }

        this.layoutOrder++;
    }

    private void addSectionRow(Item s)
    {
        if (this.col == 1)
        {
            this.col = 0;
            this.cursorY += step;
        }

        if (!this.items.isEmpty())
        {
            this.cursorY += 4;
        }

        s.relY = this.cursorY;
        this.items.add(s);
        this.settle(s);
        this.cursorY += 16;
    }

    private void relayout(boolean animate)
    {
        this.items.clear();
        this.animateLayout = animate;
        this.layoutOrder = 0;

        for (Item w : this.allItems)
        {
            w.wasShown = w.shown;
            w.shown = false;
        }

        this.cursorY = 2;
        this.col = 0;

        String q = this.searchText.trim().toLowerCase(Locale.ROOT);
        boolean filtering = !q.isEmpty();
        Item pendingSection = null;
        Map<GuiButton, Item> placed = new HashMap<GuiButton, Item>();
        int left = this.px + (pw - (2 * bw + gap)) / 2;

        for (Item it : this.allItems)
        {
            if (it.section != null)
            {
                if (filtering)
                {
                    pendingSection = it;
                }
                else
                {
                    this.addSectionRow(it);
                }

                continue;
            }

            if (it.anchor != null)
            {
                Item a = placed.get(it.anchor);

                if (a != null)
                {
                    it.relY = a.relY;
                    it.button.xPosition = it.anchor.xPosition + it.anchor.getButtonWidth();
                    it.follow = a;
                    it.shown = true;
                    it.curY = a.curY;
                    it.appear = a.appear;
                    this.items.add(it);
                    placed.put(it.button, it);
                }

                continue;
            }

            if (filtering && !this.matches(it, q))
            {
                continue;
            }

            if (pendingSection != null)
            {
                this.addSectionRow(pendingSection);
                pendingSection = null;
            }

            it.relY = this.cursorY;
            it.button.xPosition = left + this.col * (bw + gap);
            it.follow = null;
            this.items.add(it);
            this.settle(it);
            placed.put(it.button, it);
            this.col++;

            if (this.col == 2)
            {
                this.col = 0;
                this.cursorY += step;
            }
        }

        if (this.col == 1)
        {
            this.col = 0;
            this.cursorY += step;
        }

        int contentH = Math.max(0, this.cursorY - 4);
        this.maxScroll = Math.max(0, contentH - (this.viewBottom - this.viewTop));
        this.targetScroll = Math.max(0.0F, Math.min(this.targetScroll, this.maxScroll));
        this.scroll = Math.max(0.0F, Math.min(this.scroll, this.maxScroll));
    }

    private void onSearchChanged()
    {
        this.searchText = this.searchField.getText();
        this.targetScroll = 0.0F;
        this.scroll = 0.0F;
        this.relayout(true);
    }

    private int searchX()
    {
        return (this.width - searchwidth) / 2;
    }

    private int searchY()
    {
        return 32;
    }

    public void initGui()
    {
        this.buttonList.clear();
        this.allItems.clear();
        this.items.clear();

        if (this.searchField != null)
        {
            this.searchText = this.searchField.getText();
        }

        this.ph = this.height;
        this.px = (this.width - pw) / 2;
        this.py = 0;
        this.viewTop = this.searchEnabled() ? 58 : 36;
        this.viewBottom = this.height - 42;
        this.curSection = "";
        this.focusButton = null;

        this.build();

        if (this.searchEnabled())
        {
            this.searchField = new GuiTextField(0, this.fontRendererObj, this.searchX() + 8, this.searchY() + 5, searchwidth - 16, 10);
            this.searchField.setEnableBackgroundDrawing(false);
            this.searchField.setMaxStringLength(32);
            this.searchField.setFocused(true);
            this.searchField.setText(this.searchText);
        }
        else
        {
            this.searchField = null;
            this.searchText = "";
        }

        this.relayout(false);

        if (this.focusButton != null && this.searchText.trim().isEmpty())
        {
            for (Item it : this.items)
            {
                if (it.button == this.focusButton)
                {
                    float t = it.relY - (this.viewBottom - this.viewTop) / 2.0F + 10.0F;
                    this.targetScroll = Math.max(0.0F, Math.min(t, this.maxScroll));
                    this.scroll = this.targetScroll;
                }
            }
        }

        NButton done = new NButton(200, this.px + (pw - (2 * bw + gap)) / 2, this.py + this.ph - 34, 2 * bw + gap, 20, I18n.format("gui.done", new Object[0]));
        done.setPrimaryMode(true);
        this.buttonList.add(done);
    }

    public void updateScreen()
    {
        super.updateScreen();

        if (this.searchField != null)
        {
            this.searchField.updateCursorCounter();
        }
    }

    private void startClosing()
    {
        this.closing = true;
        this.mc.gameSettings.saveOptions();
    }

    protected void keyTyped(char typedChar, int keyCode) throws IOException
    {
        if (this.closing || this.isBusy())
        {
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE)
        {
            if (this.searchField != null && !this.searchField.getText().isEmpty())
            {
                this.searchField.setText("");
                this.onSearchChanged();
                return;
            }

            this.startClosing();
            return;
        }

        if (this.searchField != null && this.searchField.textboxKeyTyped(typedChar, keyCode))
        {
            this.onSearchChanged();
            return;
        }

        super.keyTyped(typedChar, keyCode);
    }

    public void handleMouseInput() throws IOException
    {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();

        if (wheel != 0 && this.maxScroll > 0 && !this.closing && !this.isBusy())
        {
            this.targetScroll -= Math.signum(wheel) * 24.0F;
            this.targetScroll = Math.max(0.0F, Math.min(this.targetScroll, this.maxScroll));
        }
    }

    private boolean inViewport(int mx, int my)
    {
        return mx >= this.px && mx < this.px + pw && my >= this.viewTop && my < this.viewBottom;
    }

    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException
    {
        if (this.closing || this.isBusy())
        {
            return;
        }

        if (this.searchField != null && mouseX >= this.searchX() && mouseX < this.searchX() + searchwidth && mouseY >= this.searchY() && mouseY < this.searchY() + searchheight)
        {
            int fx = this.searchX() + 8;
            int cx = Math.max(fx, Math.min(fx + searchwidth - 17, mouseX));
            this.searchField.mouseClicked(cx, this.searchY() + 6, mouseButton);
            return;
        }

        if (this.inViewport(mouseX, mouseY))
        {
            for (Item it : this.items)
            {
                GuiButton b = it.button;

                if (b != null && b.mousePressed(this.mc, mouseX, mouseY))
                {
                    if (mouseButton == 0)
                    {
                        this.selectedButton = b;
                        this.playClickSound(b);
                        this.actionPerformed(b);
                    }
                    else if (mouseButton == 1)
                    {
                        this.playClickSound(b);
                        this.actionPerformedRightClick(b);
                    }

                    return;
                }
            }

            return;
        }

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    protected void actionPerformed(GuiButton button)
    {
        this.handle(button, 1);
    }

    protected void actionPerformedRightClick(GuiButton button)
    {
        if (button instanceof GuiOptionButton && ((GuiOptionButton)button).returnEnumOptions() == GameSettings.Options.GUI_SCALE)
        {
            this.handle(button, -1);
        }
    }

    private void handle(GuiButton button, int dir)
    {
        if (!button.enabled || this.closing)
        {
            return;
        }

        if (button.id == 200)
        {
            this.startClosing();
            return;
        }

        int oldScale = this.settings.guiScale;

        if (button.id < 200 && button instanceof GuiOptionButton)
        {
            this.settings.setOptionValue(((GuiOptionButton)button).returnEnumOptions(), dir);
            button.displayString = this.settings.getKeyBinding(GameSettings.Options.getEnumOptions(button.id));
        }

        if (this.settings.guiScale != oldScale)
        {
            ScaledResolution sr = new ScaledResolution(this.mc);
            this.setWorldAndResolution(this.mc, sr.getScaledWidth(), sr.getScaledHeight());
            return;
        }

        this.onButtonClicked(button);
    }

    private static int mixColor(int c1, int c2, float t)
    {
        int a = (int)((c1 >>> 24) + ((c2 >>> 24) - (c1 >>> 24)) * t);
        int r = (int)(((c1 >> 16) & 255) + (((c2 >> 16) & 255) - ((c1 >> 16) & 255)) * t);
        int g = (int)(((c1 >> 8) & 255) + (((c2 >> 8) & 255) - ((c1 >> 8) & 255)) * t);
        int b = (int)((c1 & 255) + ((c2 & 255) - (c1 & 255)) * t);
        return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
    }

    public static float stepHover(float current, boolean over)
    {
        current += over ? 0.15F : -0.15F;
        return Math.max(0.0F, Math.min(1.0F, current));
    }

    public void drawFace(Minecraft mc, GuiButton b, int w, int h, float hover, boolean primary, int textOffset)
    {
        client.Nelian.gui.GuiStyle.rect(b.xPosition, b.yPosition, w, h, client.Nelian.gui.MenuStyle.RADIUS, client.Nelian.gui.MenuStyle.buttonFill(primary ? client.Nelian.gui.MenuStyle.Kind.PRIMARY : client.Nelian.gui.MenuStyle.Kind.NEUTRAL, b.enabled, hover));

        FontRenderer fr = mc.fontRendererObj;
        String s = b.displayString;
        int sep = s.indexOf(": ");
        int ty = b.yPosition + textOffset;
        int tc = client.Nelian.gui.MenuStyle.buttonText(b.enabled, hover);

        if (primary || sep < 0)
        {
            fr.drawString(s, b.xPosition + (w - fr.getStringWidth(s)) / 2, ty, tc);
        }
        else
        {
            String label = s.substring(0, sep);
            String value = s.substring(sep + 2);
            int vw = fr.getStringWidth(value);
            label = fr.trimStringToWidth(label, w - vw - 22);
            fr.drawString(label, b.xPosition + 8, ty, tc);
            fr.drawString(value, b.xPosition + w - 8 - vw, ty, b.enabled ? vclr : 0xFF666C78);
        }
    }

    private void scissor(int x, int y, int w, int h, float scale)
    {
        float cx = this.width / 2.0F;
        float cy = this.height / 2.0F;
        float x1 = cx + (x - cx) * scale;
        float y1 = cy + (y - cy) * scale;
        float x2 = cx + (x + w - cx) * scale;
        float y2 = cy + (y + h - cy) * scale;
        int f = new ScaledResolution(this.mc).getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor((int)(x1 * f), (int)(this.mc.displayHeight - y2 * f), Math.max(0, (int)((x2 - x1) * f)), Math.max(0, (int)((y2 - y1) * f)));
    }

    public void drawScreen(int mouseX, int mouseY, float partialTicks)
    {
        this.openAnim.setEasing(Easing.EASE_OUT_CUBIC);
        this.openAnim.setDuration(200L);
        this.openAnim.animateTo(this.closing ? 0.0F : 1.0F);
        float open = (float)this.openAnim.getValue();

        if (this.closing && open <= 0.01F)
        {
            this.mc.displayGuiScreen(this.getCloseTarget());
            return;
        }

        this.drawBackdrop();


        this.scroll += (this.targetScroll - this.scroll) * client.Nelian.Render.animation.FrameTime.ease(0.25F);
        float scale = 1.0F;

        GlStateManager.pushMatrix();
        GlStateManager.translate(this.width / 2.0F, this.height / 2.0F, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        GlStateManager.translate(-this.width / 2.0F, -this.height / 2.0F, 0.0F);

        int alpha = Math.round(255.0F * open);

        client.Nelian.gui.MenuStyle.title(this.title, this.width / 2.0F, 12.0F, open);


        if (this.searchField != null)
        {
            int sx = this.searchX();
            int sy = this.searchY();

            client.Nelian.gui.MenuStyle.field(sx, sy, searchwidth, searchheight, this.searchField.isFocused());
            this.searchField.drawTextBox();

            if (this.searchField.getText().isEmpty())
            {
                this.fontRendererObj.drawString("Search...", sx + 8, sy + 5, 0xFF666672);
            }
        }


        boolean inView = this.inViewport(mouseX, mouseY);
        int mx = inView ? mouseX : -1000;
        int my = inView ? mouseY : -1000;
        int sc = (int)this.scroll;

        this.scissor(this.px, this.viewTop, pw, this.viewBottom - this.viewTop, scale);

        for (Item it : this.items)
        {
            if (it.follow != null)
            {
                it.curY = it.follow.curY;
                it.appear = it.follow.appear;
            }
            else
            {
                if (it.delay > 0)
                {
                    it.delay -= client.Nelian.Render.animation.FrameTime.frames();
                }
                else
                {
                    it.appear += (1.0F - it.appear) * client.Nelian.Render.animation.FrameTime.ease(0.25F);

                    if (it.appear > 0.99F)
                    {
                        it.appear = 1.0F;
                    }
                }

                it.curY += (it.relY - it.curY) * client.Nelian.Render.animation.FrameTime.ease(0.3F);

                if (Math.abs(it.relY - it.curY) < 0.5F)
                {
                    it.curY = it.relY;
                }
            }

            int y = this.viewTop + Math.round(it.curY) - sc;

            if (it.section != null)
            {
                if (y + 10 > this.viewTop && y < this.viewBottom)
                {
                    int a = Math.max(8, (int)(255.0F * it.appear));
                    this.fontRendererObj.drawString(it.section, this.px + (pw - (2 * bw + gap)) / 2 + 2, y + 1, (a << 24) | (desccolor & 0x00FFFFFF));
                }
            }
            else
            {
                it.button.yPosition = y;

                if (y + 20 > this.viewTop && y < this.viewBottom)
                {
                    it.button.drawButton(this.mc, mx, my);

                }
            }
        }

        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        if (this.items.isEmpty())
        {
            this.drawCenteredString(this.fontRendererObj, "No results", this.px + pw / 2, (this.viewTop + this.viewBottom) / 2 - 4, 0xFF777788);
        }

        if (this.maxScroll > 0)
        {
            int viewH = this.viewBottom - this.viewTop;
            int contentH = (int)(viewH + this.maxScroll);
            int thumb = Math.max(16, viewH * viewH / contentH);
            int ty = this.viewTop + (int)((viewH - thumb) * (this.scroll / this.maxScroll));
            client.Nelian.gui.MenuStyle.scrollbar(this.px + pw - 10, this.viewTop, this.viewBottom, ty, thumb, open);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
        this.drawOverlay(this.px, this.py, pw, this.ph);

        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);


        if (!this.closing && open > 0.95F)
        {
            List<GuiButton> tips = new ArrayList<GuiButton>(this.buttonList);

            if (inView)
            {
                for (Item it : this.items)
                {
                    if (it.button != null)
                    {
                        tips.add(it.button);
                    }
                }
            }

            this.tooltipManager.drawTooltips(mouseX, mouseY, tips);
        }

        this.afterDraw();
    }

    class NButton extends GuiButton
    {
        private float hover = 0.0F;
        private boolean primary = false;

        public NButton(int buttonId, int x, int y, int widthIn, int heightIn, String buttonText)
        {
            super(buttonId, x, y, widthIn, heightIn, buttonText);
        }

        public void setPrimaryMode(boolean primary)
        {
            this.primary = primary;
        }

        public void drawButton(Minecraft mc, int mouseX, int mouseY)
        {
            if (!this.visible)
            {
                return;
            }

            boolean over = this.enabled && mouseX >= this.xPosition && mouseY >= this.yPosition && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;
            this.hover = stepHover(this.hover, over);
            NelianSettingsScreen.this.drawFace(mc, this, this.width, this.height, this.hover, this.primary, (this.height - 8) / 2);
        }
    }

    class NOptionButton extends GuiOptionButtonOF
    {
        private float hover = 0.0F;

        public NOptionButton(int buttonId, GameSettings.Options option, String text)
        {
            super(buttonId, 0, 0, option, text);
            this.width = bw;
        }

        public void drawButton(Minecraft mc, int mouseX, int mouseY)
        {
            if (!this.visible)
            {
                return;
            }

            boolean over = this.enabled && mouseX >= this.xPosition && mouseY >= this.yPosition && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;
            this.hover = stepHover(this.hover, over);
            NelianSettingsScreen.this.drawFace(mc, this, this.width, this.height, this.hover, false, (this.height - 8) / 2);
        }
    }

    class NSlider extends GuiButton
    {
        private float sliderValue;
        private boolean isDragging = false;
        private float hover = 0.0F;
        private float lastApplied = Float.NaN;
        private final GameSettings.Options option;
        private final GameSettings gameSettings;

        public NSlider(int id, GameSettings.Options option, GameSettings gameSettings)
        {
            super(id, 0, 0, bw, 20, "");
            this.option = option;
            this.gameSettings = gameSettings;
            this.sliderValue = option.normalizeValue(gameSettings.getOptionFloatValue(option));
            this.displayString = gameSettings.getKeyBinding(option);
        }

        private float rawFromMouse(int mouseX)
        {
            float raw = (float)(mouseX - (this.xPosition + 6)) / (float)(this.width - 12);
            return Math.max(0.0F, Math.min(1.0F, raw));
        }

        private void applyRaw(float raw)
        {
            float v = this.option.denormalizeValue(raw);

            if (v != this.lastApplied)
            {
                this.lastApplied = v;
                this.gameSettings.setOptionFloatValue(this.option, v);
                this.displayString = this.gameSettings.getKeyBinding(this.option);
            }

            this.sliderValue = this.option.normalizeValue(this.gameSettings.getOptionFloatValue(this.option));
        }

        public boolean mousePressed(Minecraft mc, int mouseX, int mouseY)
        {
            if (super.mousePressed(mc, mouseX, mouseY))
            {
                this.applyRaw(this.rawFromMouse(mouseX));
                this.isDragging = true;
                return true;
            }

            return false;
        }

        public void mouseReleased(int mouseX, int mouseY)
        {
            this.isDragging = false;
        }

        public void drawButton(Minecraft mc, int mouseX, int mouseY)
        {
            if (!this.visible)
            {
                return;
            }

            if (this.isDragging)
            {
                this.applyRaw(this.rawFromMouse(Mouse.getX() * NelianSettingsScreen.this.width / mc.displayWidth));
            }

            boolean over = this.enabled && mouseX >= this.xPosition && mouseY >= this.yPosition && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;
            this.hover = stepHover(this.hover, over || this.isDragging);
            NelianSettingsScreen.this.drawFace(mc, this, this.width, this.height, this.hover, false, 4);

            client.Nelian.gui.MenuStyle.sliderTrack(this.xPosition, this.yPosition, this.width, this.height, this.sliderValue, this.enabled);
        }
    }
}

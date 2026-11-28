package client.Nelian.gui;

import client.Nelian.OfflineAccountManager;
import client.Nelian.PremiumAccounts;
import client.Nelian.Render.ShaderRect;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Render.animation.Spring;
import client.Nelian.Render.glass.GlassStyle;
import client.Nelian.Render.glass.Glyphs;
import client.Nelian.Render.glass.LiquidGlass;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/**
 * Account switcher: Microsoft accounts signed in through the launcher plus offline accounts
 * (both stores are shared with the launcher). Same glass window language as the mod menu.
 */
public class GuiAccounts extends GuiScreen {
    private static final ResourceLocation CLICK = new ResourceLocation("gui.button.press");
    private static final int ACCENT = 0x6F5FD0;
    private static final int GOOD = 0x3DD68C;
    private static final int BAD = 0xF07A7A;
    private static final int ROW_H = 30, ROW_GAP = 4, HEADER_GAP = 18;

    private final GuiScreen parent;
    private final Animation open = new Animation(Easing.EASE_OUT_CUBIC, 220L);
    private final GlassStyle windowStyle = GlassStyle.panel().tint(0x700A0910).shadow(22.0F).refraction(8.0F).edge(14.0F);
    private final GlassStyle controlStyle = GlassStyle.control().shadow(3.0F);
    private final Map<String, Spring> hover = new HashMap<String, Spring>();

    private final List<Row> rows = new ArrayList<Row>();
    private boolean launcherFound;
    private GuiTextField field;
    private String status = "";
    private int statusColor = 0x9C9AA8;
    private String busyKey;
    /** Microsoft sign-in in progress: 0 none, 1 waiting for the launcher's window, 2 showing a device code. */
    private int signMode;
    private String deviceCode = "";
    private String deviceLink = "";
    private boolean signingIn;
    private float scroll, targetScroll, maxScroll;
    private long lastFrame;

    // layout
    private int wx, wy, ww, wh, listTop, listBottom;

    /** One list entry. Exactly one of {@code premium} / {@code offline} is set; null both = section label. */
    private static final class Row {
        final PremiumAccounts.Account premium;
        final String offline;
        final String label;
        int y, h;

        Row(PremiumAccounts.Account premium, String offline, String label) {
            this.premium = premium;
            this.offline = offline;
            this.label = label;
        }

        String key() { return premium != null ? "p:" + premium.uuid : (offline != null ? "o:" + offline : "l:" + label); }
        String name() { return premium != null ? premium.name : offline; }
    }

    public GuiAccounts(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        reload();
        layout();
        String typed = field == null ? "" : field.getText();
        boolean focused = field != null && field.isFocused();
        field = new GuiTextField(0, fontRendererObj, fieldX() + 12, barY() + 8, fieldW() - 24, 12);
        field.setMaxStringLength(16);
        field.setEnableBackgroundDrawing(false);
        field.setText(typed);
        field.setFocused(focused);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    private void reload() {
        rows.clear();
        List<PremiumAccounts.Account> premium = PremiumAccounts.list();
        launcherFound = client.Nelian.NelianPlatform.launcherAccountsFile() != null;
        rows.add(new Row(null, null, "Microsoft"));
        for (PremiumAccounts.Account a : premium) rows.add(new Row(a, null, null));
        rows.add(new Row(null, null, "Offline"));
        for (String name : OfflineAccountManager.getAccounts()) rows.add(new Row(null, name, null));
    }

    // ------------------------------------------------------------------ layout

    private void layout() {
        ww = Math.min(460, width - 24);
        wh = Math.min(340, height - 24);
        wx = (width - ww) / 2;
        wy = (height - wh) / 2;
        listTop = wy + 108;
        listBottom = wy + wh - 50;
        int y = 0;
        for (Row r : rows) {
            r.y = y;
            r.h = r.label != null ? HEADER_GAP : ROW_H;
            y += r.h + (r.label != null ? 0 : ROW_GAP);
            if (r.label != null && "Microsoft".equals(r.label) && countPremium() == 0) y += 14;
        }
        maxScroll = Math.max(0, y - (listBottom - listTop));
        targetScroll = Math.max(0, Math.min(targetScroll, maxScroll));
    }

    private int countPremium() {
        int n = 0;
        for (Row r : rows) if (r.premium != null) n++;
        return n;
    }

    private int rowScreenY(Row r) { return listTop + r.y - Math.round(scroll); }
    private int rowX() { return wx + 16; }
    private int rowW() { return ww - 32; }
    private int useX() { return rowX() + rowW() - 52; }
    private int removeX() { return useX() - 24; }
    private int fieldX() { return wx + 16; }
    private int fieldW() { return ww - 32 - 8 - 58; }
    private int barY() { return wy + wh - 38; }
    private int closeX() { return wx + ww - 16 - 22; }
    private int msAddW() { return fontRendererObj.getStringWidth("+ Add") + 16; }
    private int msAddX() { return rowX() + rowW() - msAddW(); }
    private int actionW() { return 58; }
    private int cancelW() { return fontRendererObj.getStringWidth("Cancel") + 4; }

    private static boolean in(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** The current session belongs to one of the launcher's Microsoft accounts. */
    private boolean currentIsPremium() {
        for (Row r : rows) if (r.premium != null && PremiumAccounts.isActive(r.premium)) return true;
        return false;
    }

    private boolean isActive(Row r) {
        Session s = mc.getSession();
        if (r.premium != null) return PremiumAccounts.isActive(r.premium);
        return r.offline != null && s != null && r.offline.equals(s.getUsername()) && !currentIsPremium();
    }

    private Spring spring(String key) {
        Spring s = hover.get(key);
        if (s == null) hover.put(key, s = Spring.smooth(0.0F));
        return s;
    }

    // ------------------------------------------------------------------ drawing

    private static int argb(int rgb, float a) {
        return (Math.round(Math.max(0, Math.min(1, a)) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    private void text(String s, float x, float y, int rgb, float a) {
        if (a > 0.02F) fontRendererObj.drawString(s, x, y, argb(rgb, a), false);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 1 / 60F : Math.min(0.05F, (now - lastFrame) / 1e9F);
        lastFrame = now;
        open.animateTo(1.0);
        float a = (float) open.getValue();
        layout();
        scroll += (targetScroll - scroll) * (1 - (float) Math.exp(-14 * dt));

        if (mc.theWorld == null) GlobalMenuBackground.get().render(this, width, height);
        else if (BlurManager.isEnabled()) BlurManager.drawblur(BlurManager.radious * a);
        drawGradientRect(0, 0, width, height, argb(0x05040A, 0.30F * a), argb(0x05040A, 0.55F * a));
        LiquidGlass.captureBackdrop();

        float s = 0.98F + 0.02F * a;
        GlStateManager.pushMatrix();
        GlStateManager.translate(width / 2F, height / 2F + (1 - a) * 4, 0);
        GlStateManager.scale(s, s, 1);
        GlStateManager.translate(-width / 2F, -height / 2F, 0);

        LiquidGlass.draw(wx, wy, ww, wh, 18, windowStyle.alpha(a).noHover());
        LiquidGlass.captureBackdrop();

        FontRenderer fr = fontRendererObj;
        Session session = mc.getSession();
        GlStateManager.pushMatrix();
        GlStateManager.translate(wx + 16, wy + 16, 0);
        GlStateManager.scale(1.5F, 1.5F, 1);
        fr.drawString("Accounts", 0, 0, argb(0xFFFFFF, a), false);
        GlStateManager.popMatrix();
        text("Switch between your Microsoft and offline accounts.", wx + 16, wy + 33, 0x8A8796, a);

        // close
        boolean closeHover = in(mouseX, mouseY, closeX(), wy + 14, 22, 22);
        LiquidGlass.draw(closeX(), wy + 14, 22, 22, 11, controlStyle.alpha(a).tint(closeHover ? 0x34FFFFFF : 0x1CFFFFFF).noHover());
        Glyphs.close(closeX() + 11, wy + 25, 8, argb(closeHover ? 0xFFFFFF : 0xC4C2CE, a));
        restore();

        // current account
        int cy = wy + 50;
        LiquidGlass.draw(wx + 16, cy, ww - 32, 46, 12, controlStyle.alpha(a).tint(0x22FFFFFF).noHover());
        boolean currentPremium = currentIsPremium();
        HeadCache.draw(currentPremium ? session.getPlayerID() : null, wx + 26, cy + 9, 28, a);
        text(session == null ? "?" : session.getUsername(), wx + 64, cy + 12, 0xFFFFFF, a);
        text(currentPremium ? "Microsoft account" : "Offline account", wx + 64, cy + 25, 0x9C9AA8, a);
        String act = "Playing";
        int aw = fr.getStringWidth(act);
        float ax = wx + ww - 16 - 14 - aw;
        dot(ax - 7, cy + 23, 2.5F, argb(GOOD, a));
        text(act, ax, cy + 19, 0xC9F3DA, a);

        // list
        scissor(wx + 8, listTop - 2, ww - 16, listBottom - listTop + 4);
        boolean mouseInList = mouseY >= listTop && mouseY < listBottom;
        for (Row r : rows) {
            int ry = rowScreenY(r);
            if (ry + r.h < listTop - 4 || ry > listBottom + 4) continue;
            if (r.label != null) {
                boolean ms = "Microsoft".equals(r.label);
                text(ms ? "MICROSOFT" : "OFFLINE", rowX(), ry + 6, 0x8A8796, a);
                if (ms) {
                    boolean addHov = in(mouseInList ? mouseX : -1000, mouseInList ? mouseY : -1000, msAddX(), ry + 1, msAddW(), 16);
                    boolean disabled = signingIn;
                    int c = disabled ? 0x2A2933 : (addHov ? 0x7E6EE0 : 0x6F5FD0);
                    ShaderRect.draw(msAddX(), ry + 1, msAddW(), 16, 8, 8, argb(c, a), argb(c, a), 0, 0, 0);
                    restore();
                    text("+ Add", msAddX() + 8, ry + 5, disabled ? 0x6E6A7A : 0xFFFFFF, a);
                    if (countPremium() == 0) {
                        text("No Microsoft accounts yet. Use Add to sign in.", rowX(), ry + 20, 0x6E6A7A, a);
                    }
                }
                continue;
            }
            drawRow(r, ry, mouseInList ? mouseX : -1000, mouseInList ? mouseY : -1000, a, dt);
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        if (maxScroll > 0) {
            float viewH = listBottom - listTop;
            float thumbH = Math.max(18, viewH * viewH / (viewH + maxScroll));
            float thumbY = listTop + scroll / maxScroll * (viewH - thumbH);
            ShaderRect.draw(wx + ww - 10, thumbY, 3, thumbH, 1.5F, 1.5F, argb(0xFFFFFF, 0.35F * a), argb(0xFFFFFF, 0.35F * a), 0, 0, 0);
            restore();
        }

        // bottom bar: add offline, or the Microsoft sign-in in progress
        int by = barY();
        if (signMode != 0) {
            drawSignIn(by, mouseX, mouseY, a);
        } else {
            int bx = fieldX() + fieldW() + 8;
            boolean actionHover = in(mouseX, mouseY, bx, by, actionW(), 24);
            LiquidGlass.draw(fieldX(), by, fieldW(), 24, 12, controlStyle.alpha(a)
                    .tint(field.isFocused() ? 0x30FFFFFF : 0x1CFFFFFF).noHover());
            field.xPosition = fieldX() + 12;
            field.yPosition = by + 8;
            if (field.getText().isEmpty() && !field.isFocused()) text("Add an offline account", fieldX() + 12, by + 8, 0x8A8796, a);
            field.drawTextBox();
            boolean canAct = OfflineAccountManager.isValidUsername(field.getText().trim());
            int actBg = canAct ? (actionHover ? 0xFF7E6EE0 : 0xFF6F5FD0) : 0xFF3A3944;
            ShaderRect.draw(bx, by, actionW(), 24, 12, 12, argb(actBg, a), argb(actBg, a), 0, 0, 0);
            restore();
            text("Add", bx + (actionW() - fr.getStringWidth("Add")) / 2F, by + 8, canAct ? 0xFFFFFF : 0x8A8796, a);
            if (!status.isEmpty()) text(fr.trimStringToWidth(status, ww - 32), wx + 16, by - 12, statusColor, a);
        }

        GlStateManager.popMatrix();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private int copyX() { return wx + ww - 16 - 58 - 6 - 74; }
    private int openX() { return wx + ww - 16 - 74; }
    private int cancelX() { return wx + ww - 16 - cancelW(); }

    private void drawSignIn(int by, int mx, int my, float a) {
        FontRenderer fr = fontRendererObj;
        boolean cancelHover = in(mx, my, cancelX(), by - 14, cancelW(), 12);
        if (signMode == 1) {
            LiquidGlass.draw(fieldX(), by, ww - 32, 24, 12, controlStyle.alpha(a).tint(0x22FFFFFF).noHover());
            text("Finish signing in in the Microsoft window the launcher opened.", fieldX() + 12, by + 8, 0xE6E4EE, a);
            text("Waiting for Microsoft...", wx + 16, by - 12, 0x9C9AA8, a);
        } else {
            LiquidGlass.draw(fieldX(), by, copyX() - 8 - fieldX(), 24, 12, controlStyle.alpha(a).tint(0x22FFFFFF).noHover());
            GlStateManager.pushMatrix();
            GlStateManager.translate(fieldX() + 12, by + 5, 0);
            GlStateManager.scale(1.6F, 1.6F, 1);
            fr.drawString(deviceCode, 0, 0, argb(0xFFFFFF, a), false);
            GlStateManager.popMatrix();
            pill(copyX(), by, 58, "Copy", in(mx, my, copyX(), by, 58, 24), false, a);
            pill(openX(), by, 74, "Open page", in(mx, my, openX(), by, 74, 24), true, a);
            text(fr.trimStringToWidth("Enter this code at " + deviceLink.replace("https://", "") + " (copied).",
                    cancelX() - 10 - (wx + 16)), wx + 16, by - 12, 0xC4C2CE, a);
        }
        text("Cancel", cancelX() + 2, by - 12, cancelHover ? 0xFFFFFF : 0x9C9AA8, a);
    }

    private void pill(int x, int y, int w, String label, boolean hover, boolean primary, float a) {
        int c = primary ? (hover ? 0xFF7E6EE0 : 0xFF6F5FD0) : (hover ? 0xFF46445A : 0xFF34323F);
        ShaderRect.draw(x, y, w, 24, 12, 12, argb(c, a), argb(c, a), 0, 0, 0);
        restore();
        text(label, x + (w - fontRendererObj.getStringWidth(label)) / 2F, y + 8, 0xFFFFFF, a);
    }

    private void drawRow(Row r, int ry, int mx, int my, float a, float dt) {
        int x = rowX(), w = rowW();
        boolean hov = in(mx, my, x, ry, w, ROW_H);
        float h = spring(r.key()).target(hov ? 1 : 0).update(dt);
        boolean active = isActive(r);
        int bg = argb(0xFFFFFF, 0.06F + 0.06F * h + (active ? 0.05F : 0));
        ShaderRect.draw(x, ry, w, ROW_H, 9, 9, bg, bg, 0, 0, 0);
        restore();

        HeadCache.draw(r.premium != null ? r.premium.uuid : null, x + 7, ry + 5, 20, a);
        text(r.name(), x + 34, ry + 6, 0xFFFFFF, a);
        String sub;
        int subCol = 0x8A8796;
        if (r.premium != null) {
            if (r.premium.tokenValid()) sub = "Ready";
            else if (r.premium.canRefresh()) sub = "Sign-in refreshes when you switch";
            else { sub = "Sign in again in the launcher"; subCol = BAD; }
        } else {
            sub = "Offline";
        }
        text(sub, x + 34, ry + 17, subCol, a * 0.9F);

        if (active) {
            String t = "Active";
            float tx = x + w - 12 - fontRendererObj.getStringWidth(t);
            dot(tx - 7, ry + 15, 2.5F, argb(GOOD, a));
            text(t, tx, ry + 11, 0xC9F3DA, a);
        } else if (r.key().equals(busyKey)) {
            String t = "Signing in...";
            text(t, x + w - 12 - fontRendererObj.getStringWidth(t), ry + 11, 0xC4C2CE, a);
        } else if (h > 0.02F) {
            boolean useHover = in(mx, my, useX(), ry + 5, 44, 20);
            int c = useHover ? 0xFF7E6EE0 : 0xFF6F5FD0;
            ShaderRect.draw(useX(), ry + 5, 44, 20, 10, 10, argb(c, a * h), argb(c, a * h), 0, 0, 0);
            restore();
            String t = "Use";
            text(t, useX() + (44 - fontRendererObj.getStringWidth(t)) / 2F, ry + 11, 0xFFFFFF, a * h);
            {
                boolean rmHover = in(mx, my, removeX(), ry + 5, 20, 20);
                if (rmHover) {
                    ShaderRect.draw(removeX(), ry + 5, 20, 20, 10, 10, argb(BAD, 0.25F * a), argb(BAD, 0.25F * a), 0, 0, 0);
                    restore();
                }
                Glyphs.close(removeX() + 10, ry + 15, 7, argb(rmHover ? 0xFFB0B0 : 0xA6A2B0, a * h));
                restore();
            }
        }
    }

    private static void dot(float cx, float cy, float r, int c) {
        ShaderRect.draw(cx - r, cy - r, r * 2, r * 2, r, r, c, c, 0, 0, 0);
        restore();
    }

    private static void restore() {
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1, 1, 1, 1);
    }

    private void scissor(int x, int y, int w, int h) {
        int f = new ScaledResolution(mc).getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x * f, mc.displayHeight - (y + h) * f, Math.max(0, w * f), Math.max(0, h * f));
    }

    // ------------------------------------------------------------------ input

    private void click() {
        mc.getSoundHandler().playSound(PositionedSoundRecord.create(CLICK, 1.0F));
    }

    private void setStatus(String s, int color) {
        status = s == null ? "" : s;
        statusColor = color;
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) throws IOException {
        layout();
        field.mouseClicked(mx, my, button);
        if (button != 0) return;
        if (in(mx, my, closeX(), wy + 14, 22, 22)) {
            click();
            mc.displayGuiScreen(parent);
            return;
        }
        if (signMode != 0) {
            int by = barY();
            if (in(mx, my, cancelX(), by - 14, cancelW(), 12)) {
                cancelMicrosoft();
            } else if (signMode == 2 && in(mx, my, copyX(), by, 58, 24)) {
                click();
                setClipboardString(deviceCode);
            } else if (signMode == 2 && in(mx, my, openX(), by, 74, 24)) {
                click();
                try {
                    org.lwjgl.Sys.openURL(deviceLink + "?otc=" + java.net.URLEncoder.encode(deviceCode, "UTF-8"));
                } catch (Throwable ignored) { }
            }
        } else if (in(mx, my, fieldX() + fieldW() + 8, barY(), actionW(), 24)) {
            addOffline();
            return;
        }
        if (my < listTop || my >= listBottom || busyKey != null || signingIn) return;
        for (Row r : rows) {
            int ry = rowScreenY(r);
            if (r.label != null) {
                if ("Microsoft".equals(r.label) && in(mx, my, msAddX(), ry + 1, msAddW(), 16)) {
                    startMicrosoft();
                    return;
                }
                continue;
            }
            if (!in(mx, my, rowX(), ry, rowW(), ROW_H)) continue;
            if (!isActive(r) && in(mx, my, removeX(), ry + 5, 20, 20)) {
                click();
                remove(r);
                return;
            }
            pendingRemove = null;
            if (isActive(r)) return;
            click();
            use(r);
            return;
        }
    }

    private String pendingRemove;

    private void remove(Row r) {
        if (r.offline != null) {
            OfflineAccountManager.removeAccount(r.offline);
            setStatus("Removed " + r.offline + ".", 0x9C9AA8);
            reload();
            return;
        }
        // a Microsoft account needs a fresh sign-in to come back, so ask once more
        if (!r.key().equals(pendingRemove)) {
            pendingRemove = r.key();
            setStatus("Click the X again to remove " + r.premium.name + " (also from the launcher).", 0xF0C46A);
            return;
        }
        pendingRemove = null;
        busyKey = r.key();
        PremiumAccounts.remove(r.premium, new PremiumAccounts.Callback() {
            public void done(String error) {
                busyKey = null;
                if (error == null) setStatus("Removed " + r.premium.name + ".", 0x9C9AA8);
                else setStatus(error, BAD);
                reload();
            }
        });
    }

    private void startMicrosoft() {
        click();
        signingIn = true;
        signMode = 1;
        setStatus("", 0);
        field.setFocused(false);
        PremiumAccounts.signIn(new PremiumAccounts.SignInListener() {
            public void launcherWindow() {
                signMode = 1;
            }

            public void deviceCode(String code, String link) {
                signMode = 2;
                deviceCode = code;
                deviceLink = link;
            }

            public void done(String error) {
                signingIn = false;
                signMode = 0;
                if (error == null) setStatus("Signed in as " + mc.getSession().getUsername() + ".", GOOD);
                else if (!error.isEmpty()) setStatus(error, BAD);
                reload();
            }
        });
    }

    private void cancelMicrosoft() {
        click();
        PremiumAccounts.cancelSignIn();
        signingIn = false;
        signMode = 0;
        setStatus("", 0);
    }

    private void use(final Row r) {
        if (r.offline != null) {
            if (OfflineAccountManager.login(r.offline)) setStatus("Playing as " + r.offline + " (offline).", GOOD);
            else setStatus("Couldn't switch to " + r.offline + ".", BAD);
            return;
        }
        busyKey = r.key();
        setStatus("", 0);
        PremiumAccounts.login(r.premium, new PremiumAccounts.Callback() {
            public void done(String error) {
                busyKey = null;
                if (error == null) setStatus("Playing as " + r.premium.name + ".", GOOD);
                else setStatus(error, BAD);
                reload();
            }
        });
    }

    private void addOffline() {
        String name = field.getText().trim();
        if (!OfflineAccountManager.isValidUsername(name)) {
            setStatus("Names are 3-16 characters: letters, numbers and _.", BAD);
            return;
        }
        click();
        if (OfflineAccountManager.addAccount(name)) {
            setStatus("Added " + name + ".", GOOD);
            field.setText("");
            reload();
        } else {
            setStatus(name + " is already in the list.", 0x9C9AA8);
        }
    }

    @Override
    protected void keyTyped(char c, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) {
            if (signMode != 0) {
                cancelMicrosoft();
                return;
            }
            if (field.isFocused()) {
                field.setFocused(false);
                return;
            }
            mc.displayGuiScreen(parent);
            return;
        }
        if (field.isFocused() && !signingIn) {
            if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
                addOffline();
                return;
            }
            field.textboxKeyTyped(c, key);
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) targetScroll = Math.max(0, Math.min(maxScroll, targetScroll - Math.signum(wheel) * 30));
    }

    @Override
    public void updateScreen() {
        if (field != null) field.updateCursorCounter();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}

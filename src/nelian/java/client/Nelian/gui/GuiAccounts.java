package client.Nelian.gui;

import client.Nelian.OfflineAccountManager;
import client.Nelian.PremiumAccounts;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Render.animation.Spring;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.User;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/**
 * Account switcher: Microsoft accounts signed in through the launcher plus offline accounts (both
 * stores are shared with the launcher). Port of the 1.8.9 screen; same layout and behaviour.
 */
public class GuiAccounts extends Screen {
    private static final int GOOD = 0x3DD68C;
    private static final int BAD = 0xF07A7A;
    private static final int ROW_H = 30, ROW_GAP = 4, HEADER_GAP = 18;

    private final Screen parent;
    private final Animation open = new Animation(Easing.EASE_OUT_CUBIC, 220L);
    private final Map<String, Spring> hover = new HashMap<>();
    private final List<Row> rows = new ArrayList<>();
    private EditBox field;
    private String status = "";
    private int statusColor = 0x9C9AA8;
    private String busyKey;
    /** Microsoft sign-in: 0 none, 1 waiting for the launcher's window, 2 showing a device code. */
    private int signMode;
    private String deviceCode = "";
    private String deviceLink = "";
    private boolean signingIn;
    private String pendingRemove;
    private float scroll, targetScroll, maxScroll;
    private long lastFrame;
    private int wx, wy, ww, wh, listTop, listBottom;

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

    public GuiAccounts(Screen parent) {
        super(Component.literal("Accounts"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        reload();
        layout();
        String typed = field == null ? "" : field.getValue();
        field = new EditBox(this.font, fieldX() + 12, barY() + 8, fieldW() - 24, 12, Component.literal("Offline name"));
        field.setMaxLength(16);
        field.setBordered(false);
        field.setTextColor(0xFFFFFFFF);
        field.setValue(typed);
        addWidget(field);
    }

    private void reload() {
        rows.clear();
        rows.add(new Row(null, null, "Microsoft"));
        for (PremiumAccounts.Account a : PremiumAccounts.list()) rows.add(new Row(a, null, null));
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
    private int msAddW() { return Draw.width("+ Add") + 16; }
    private int msAddX() { return rowX() + rowW() - msAddW(); }
    private int actionW() { return 58; }
    private int cancelW() { return Draw.width("Cancel") + 4; }
    private int copyX() { return wx + ww - 16 - 58 - 6 - 74; }
    private int openX() { return wx + ww - 16 - 74; }
    private int cancelX() { return wx + ww - 16 - cancelW(); }

    private static boolean in(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private boolean currentIsPremium() {
        for (Row r : rows) if (r.premium != null && PremiumAccounts.isActive(r.premium)) return true;
        return false;
    }

    private boolean isActive(Row r) {
        User s = this.minecraft.getUser();
        if (r.premium != null) return PremiumAccounts.isActive(r.premium);
        return r.offline != null && s != null && r.offline.equals(s.getName()) && !currentIsPremium();
    }

    private Spring spring(String key) {
        return hover.computeIfAbsent(key, k -> Spring.smooth(0.0F));
    }

    // ------------------------------------------------------------------ drawing

    private static int argb(int rgb, float a) {
        return (Math.round(Math.max(0, Math.min(1, a)) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static void text(GuiGraphics g, String s, float x, float y, int rgb, float a) {
        if (a > 0.02F) Draw.text(g, s, x, y, argb(rgb, a));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (this.minecraft.level == null) this.renderPanorama(g, partial);
        this.renderBlurredBackground(g);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 1 / 60F : Math.min(0.05F, (now - lastFrame) / 1e9F);
        lastFrame = now;
        open.animateTo(1.0);
        float a = (float) open.getValue();
        layout();
        scroll += (targetScroll - scroll) * (1 - (float) Math.exp(-14 * dt));

        if (this.minecraft.level == null) MenuBackground.draw(g, width, height, 1.0F);
        g.fillGradient(0, 0, width, height, argb(0x05040A, 0.30F * a), argb(0x05040A, 0.55F * a));

        float s = 0.98F + 0.02F * a;
        g.pose().pushMatrix();
        g.pose().translate(width / 2F, height / 2F + (1 - a) * 4);
        g.pose().scale(s, s);
        g.pose().translate(-width / 2F, -height / 2F);

        Draw.glass(g, wx, wy, ww, wh, 18, 0x700A0910, 14.0F, a);

        User user = this.minecraft.getUser();
        g.pose().pushMatrix();
        g.pose().translate(wx + 16, wy + 16);
        g.pose().scale(1.5F, 1.5F);
        Draw.text(g, "Accounts", 0, 0, argb(0xFFFFFF, a));
        g.pose().popMatrix();
        text(g, "Switch between your Microsoft and offline accounts.", wx + 16, wy + 33, 0x8A8796, a);

        boolean closeHover = in(mouseX, mouseY, closeX(), wy + 14, 22, 22);
        Draw.glass(g, closeX(), wy + 14, 22, 22, 11, closeHover ? 0x34FFFFFF : 0x1CFFFFFF, 2.0F, a);
        Draw.cross(g, closeX() + 11, wy + 25, 8, argb(closeHover ? 0xFFFFFF : 0xC4C2CE, a));

        // current account
        int cy = wy + 50;
        Draw.glass(g, wx + 16, cy, ww - 32, 46, 12, 0x22FFFFFF, 2.0F, a);
        boolean currentPremium = currentIsPremium();
        HeadCache.draw(g, currentPremium ? user.getProfileId().toString() : null, user.getName(), wx + 26, cy + 9, 28, a);
        text(g, user.getName(), wx + 64, cy + 12, 0xFFFFFF, a);
        text(g, currentPremium ? "Microsoft account" : "Offline account", wx + 64, cy + 25, 0x9C9AA8, a);
        String act = "Playing";
        float ax = wx + ww - 16 - 14 - Draw.width(act);
        Draw.dot(g, ax - 7, cy + 23, 2.5F, argb(GOOD, a));
        text(g, act, ax, cy + 19, 0xC9F3DA, a);

        // list
        g.enableScissor(wx + 8, listTop - 2, wx + ww - 8, listBottom + 2);
        boolean mouseInList = mouseY >= listTop && mouseY < listBottom;
        int lmx = mouseInList ? mouseX : -1000, lmy = mouseInList ? mouseY : -1000;
        for (Row r : rows) {
            int ry = rowScreenY(r);
            if (ry + r.h < listTop - 4 || ry > listBottom + 4) continue;
            if (r.label != null) {
                boolean ms = "Microsoft".equals(r.label);
                text(g, ms ? "MICROSOFT" : "OFFLINE", rowX(), ry + 6, 0x8A8796, a);
                if (ms) {
                    boolean addHov = in(lmx, lmy, msAddX(), ry + 1, msAddW(), 16);
                    int c = signingIn ? 0x2A2933 : (addHov ? 0x7E6EE0 : 0x6F5FD0);
                    Draw.pill(g, msAddX(), ry + 1, msAddW(), 16, argb(c, a));
                    text(g, "+ Add", msAddX() + 8, ry + 5, signingIn ? 0x6E6A7A : 0xFFFFFF, a);
                    if (countPremium() == 0) text(g, "No Microsoft accounts yet. Use Add to sign in.", rowX(), ry + 20, 0x6E6A7A, a);
                }
                continue;
            }
            drawRow(g, r, ry, lmx, lmy, a, dt);
        }
        g.disableScissor();

        if (maxScroll > 0) {
            float viewH = listBottom - listTop;
            float thumbH = Math.max(18, viewH * viewH / (viewH + maxScroll));
            float thumbY = listTop + scroll / maxScroll * (viewH - thumbH);
            Draw.roundRect(g, wx + ww - 10, thumbY, 3, thumbH, 1.5F, argb(0xFFFFFF, 0.35F * a));
        }

        int by = barY();
        if (signMode != 0) {
            drawSignIn(g, by, mouseX, mouseY, a);
        } else {
            int bx = fieldX() + fieldW() + 8;
            boolean actionHover = in(mouseX, mouseY, bx, by, actionW(), 24);
            Draw.glass(g, fieldX(), by, fieldW(), 24, 12, field.isFocused() ? 0x30FFFFFF : 0x1CFFFFFF, 2.0F, a);
            field.setX(fieldX() + 12);
            field.setY(by + 8);
            if (field.getValue().isEmpty() && !field.isFocused()) text(g, "Add an offline account", fieldX() + 12, by + 8, 0x8A8796, a);
            field.render(g, mouseX, mouseY, partial);
            boolean canAct = OfflineAccountManager.isValidUsername(field.getValue().trim());
            int actBg = canAct ? (actionHover ? 0xFF7E6EE0 : 0xFF6F5FD0) : 0xFF3A3944;
            Draw.pill(g, bx, by, actionW(), 24, argb(actBg, a));
            text(g, "Add", bx + (actionW() - Draw.width("Add")) / 2F, by + 8, canAct ? 0xFFFFFF : 0x8A8796, a);
            if (!status.isEmpty()) text(g, Draw.ellipsize(status, ww - 32), wx + 16, by - 12, statusColor, a);
        }
        g.pose().popMatrix();
    }

    private void drawSignIn(GuiGraphics g, int by, int mx, int my, float a) {
        boolean cancelHover = in(mx, my, cancelX(), by - 14, cancelW(), 12);
        if (signMode == 1) {
            Draw.glass(g, fieldX(), by, ww - 32, 24, 12, 0x22FFFFFF, 2.0F, a);
            text(g, "Finish signing in in the Microsoft window the launcher opened.", fieldX() + 12, by + 8, 0xE6E4EE, a);
            text(g, "Waiting for Microsoft...", wx + 16, by - 12, 0x9C9AA8, a);
        } else {
            Draw.glass(g, fieldX(), by, copyX() - 8 - fieldX(), 24, 12, 0x22FFFFFF, 2.0F, a);
            g.pose().pushMatrix();
            g.pose().translate(fieldX() + 12, by + 5);
            g.pose().scale(1.6F, 1.6F);
            Draw.text(g, deviceCode, 0, 0, argb(0xFFFFFF, a));
            g.pose().popMatrix();
            pill(g, copyX(), by, 58, "Copy", in(mx, my, copyX(), by, 58, 24), false, a);
            pill(g, openX(), by, 74, "Open page", in(mx, my, openX(), by, 74, 24), true, a);
            text(g, Draw.ellipsize("Enter this code at " + deviceLink.replace("https://", "") + " (copied).",
                    cancelX() - 10 - (wx + 16)), wx + 16, by - 12, 0xC4C2CE, a);
        }
        text(g, "Cancel", cancelX() + 2, by - 12, cancelHover ? 0xFFFFFF : 0x9C9AA8, a);
    }

    private static void pill(GuiGraphics g, int x, int y, int w, String label, boolean hover, boolean primary, float a) {
        int c = primary ? (hover ? 0xFF7E6EE0 : 0xFF6F5FD0) : (hover ? 0xFF46445A : 0xFF34323F);
        Draw.pill(g, x, y, w, 24, argb(c, a));
        text(g, label, x + (w - Draw.width(label)) / 2F, y + 8, 0xFFFFFF, a);
    }

    private void drawRow(GuiGraphics g, Row r, int ry, int mx, int my, float a, float dt) {
        int x = rowX(), w = rowW();
        boolean hov = in(mx, my, x, ry, w, ROW_H);
        float h = spring(r.key()).target(hov ? 1 : 0).update(dt);
        boolean active = isActive(r);
        Draw.roundRect(g, x, ry, w, ROW_H, 9, argb(0xFFFFFF, 0.06F + 0.06F * h + (active ? 0.05F : 0)));

        HeadCache.draw(g, r.premium != null ? r.premium.uuid : null, r.name(), x + 7, ry + 5, 20, a);
        text(g, r.name(), x + 34, ry + 6, 0xFFFFFF, a);
        String sub;
        int subCol = 0x8A8796;
        if (r.premium != null) {
            if (r.premium.tokenValid()) sub = "Ready";
            else if (r.premium.canRefresh()) sub = "Sign-in refreshes when you switch";
            else { sub = "Sign in again in the launcher"; subCol = BAD; }
        } else {
            sub = "Offline";
        }
        text(g, sub, x + 34, ry + 17, subCol, a * 0.9F);

        if (active) {
            String t = "Active";
            float tx = x + w - 12 - Draw.width(t);
            Draw.dot(g, tx - 7, ry + 15, 2.5F, argb(GOOD, a));
            text(g, t, tx, ry + 11, 0xC9F3DA, a);
        } else if (r.key().equals(busyKey)) {
            String t = "Signing in...";
            text(g, t, x + w - 12 - Draw.width(t), ry + 11, 0xC4C2CE, a);
        } else if (h > 0.02F) {
            boolean useHover = in(mx, my, useX(), ry + 5, 44, 20);
            Draw.pill(g, useX(), ry + 5, 44, 20, argb(useHover ? 0x7E6EE0 : 0x6F5FD0, a * h));
            text(g, "Use", useX() + (44 - Draw.width("Use")) / 2F, ry + 11, 0xFFFFFF, a * h);
            boolean rmHover = in(mx, my, removeX(), ry + 5, 20, 20);
            if (rmHover) Draw.dot(g, removeX() + 10, ry + 15, 10, argb(BAD, 0.25F * a));
            Draw.cross(g, removeX() + 10, ry + 15, 7, argb(rmHover ? 0xFFB0B0 : 0xA6A2B0, a * h));
        }
    }

    // ------------------------------------------------------------------ input

    private void click() {
        AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
    }

    private void setStatus(String s, int color) {
        status = s == null ? "" : s;
        statusColor = color;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        layout();
        double mx = event.x(), my = event.y();
        boolean onField = in(mx, my, fieldX(), barY(), fieldW(), 24) && signMode == 0;
        field.setFocused(onField);
        if (onField) {
            super.mouseClicked(event, doubleClick);
            return true;
        }
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        if (in(mx, my, closeX(), wy + 14, 22, 22)) {
            click();
            onClose();
            return true;
        }
        if (signMode != 0) {
            int by = barY();
            if (in(mx, my, cancelX(), by - 14, cancelW(), 12)) {
                cancelMicrosoft();
            } else if (signMode == 2 && in(mx, my, copyX(), by, 58, 24)) {
                click();
                this.minecraft.keyboardHandler.setClipboard(deviceCode);
            } else if (signMode == 2 && in(mx, my, openX(), by, 74, 24)) {
                click();
                try {
                    Util.getPlatform().openUri(deviceLink + "?otc=" + java.net.URLEncoder.encode(deviceCode, "UTF-8"));
                } catch (Throwable ignored) { }
            }
        } else if (in(mx, my, fieldX() + fieldW() + 8, barY(), actionW(), 24)) {
            addOffline();
            return true;
        }
        if (my < listTop || my >= listBottom || busyKey != null || signingIn) return true;
        for (Row r : rows) {
            int ry = rowScreenY(r);
            if (r.label != null) {
                if ("Microsoft".equals(r.label) && in(mx, my, msAddX(), ry + 1, msAddW(), 16)) {
                    startMicrosoft();
                    return true;
                }
                continue;
            }
            if (!in(mx, my, rowX(), ry, rowW(), ROW_H)) continue;
            if (!isActive(r) && in(mx, my, removeX(), ry + 5, 20, 20)) {
                click();
                remove(r);
                return true;
            }
            pendingRemove = null;
            if (isActive(r)) return true;
            click();
            use(r);
            return true;
        }
        return true;
    }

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
        PremiumAccounts.remove(r.premium, error -> {
            busyKey = null;
            if (error == null) setStatus("Removed " + r.premium.name + ".", 0x9C9AA8);
            else setStatus(error, BAD);
            reload();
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
                if (error == null) setStatus("Signed in as " + minecraft.getUser().getName() + ".", GOOD);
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

    private void use(Row r) {
        if (r.offline != null) {
            if (OfflineAccountManager.login(r.offline)) setStatus("Playing as " + r.offline + " (offline).", GOOD);
            else setStatus("Couldn't switch to " + r.offline + ".", BAD);
            return;
        }
        busyKey = r.key();
        setStatus("", 0);
        PremiumAccounts.login(r.premium, error -> {
            busyKey = null;
            if (error == null) setStatus("Playing as " + r.premium.name + ".", GOOD);
            else setStatus(error, BAD);
            reload();
        });
    }

    private void addOffline() {
        String name = field.getValue().trim();
        if (!OfflineAccountManager.isValidUsername(name)) {
            setStatus("Names are 3-16 characters: letters, numbers and _.", BAD);
            return;
        }
        click();
        if (OfflineAccountManager.addAccount(name)) {
            setStatus("Added " + name + ".", GOOD);
            field.setValue("");
            reload();
        } else {
            setStatus(name + " is already in the list.", 0x9C9AA8);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (signMode != 0) {
                cancelMicrosoft();
                return true;
            }
            if (field.isFocused()) {
                field.setFocused(false);
                return true;
            }
            onClose();
            return true;
        }
        if (field.isFocused() && !signingIn) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                addOffline();
                return true;
            }
            return field.keyPressed(event);
        }
        return false;
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (field.isFocused() && !signingIn) return field.charTyped(event);
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (v != 0) targetScroll = Math.max(0, Math.min(maxScroll, targetScroll - (float) Math.signum(v) * 30));
        return true;
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

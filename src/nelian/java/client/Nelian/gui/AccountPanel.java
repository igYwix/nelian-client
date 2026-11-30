package client.Nelian.gui;

import client.Nelian.OfflineAccountManager;
import client.Nelian.PremiumAccounts;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Render.animation.Spring;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/**
 * Current account, top-left of the main menu, in the same flat style as the menu buttons (same as
 * 1.8.9's AccountPanel).
 *
 * Collapsed: face, name and a dim shortened UUID (click copies the UUID) plus a chevron. The
 * chevron expands the panel downwards into an account switcher: Microsoft and offline accounts
 * (click to switch, x to remove; Microsoft asks twice), "+" to sign in with Microsoft and a field
 * to add an offline name. Same logic as {@link GuiAccounts}.
 */
public class AccountPanel {
    private static final long COPIED_MS = 1400L;
    private static final long FADE_MS = 300L;

    private static final int WIDTH = 160;
    private static final int HEADER_H = 36;
    private static final int PAD = 7;
    private static final int AVATAR = 24;
    private static final int LABEL_H = 16;
    private static final int ROW_H = 20;
    private static final int FIELD_H = 18;
    private static final float RADIUS = 6.0F;

    private static final int FILL = 0x14FFFFFF;
    private static final int FILL_HOVER = 0x26FFFFFF;
    private static final int FILL_OPEN = 0xB40C0E13;
    private static final int ROW_HOVER = 0x12FFFFFF;
    private static final int NAME = 0xFFE8EAF0;
    private static final int DIM = 0xFF8A91A2;
    private static final int FAINT = 0xFF5E6472;
    private static final int GOOD = 0xFF3DD68C;
    private static final int BAD = 0xFFFF6B7A;
    private static final int WARN = 0xFFF0C46A;

    private final int x, y;
    private int screenH = 240;

    private final Spring hover = Spring.smooth(0.0F);
    private final Spring copiedMorph = Spring.smooth(0.0F);
    private final Spring expand = Spring.smooth(0.0F);
    private boolean expanded;
    private long copiedAt = -1L;
    private long openedAt = -1L;
    private long lastFrame;

    // ---- switcher state
    private final List<Item> items = new ArrayList<>();
    private EditBox field;
    private float scroll;
    private int contentH, listH;
    private String status = "";
    private int statusColor = DIM;
    private String busyKey;
    private String pendingRemove;
    private boolean signingIn;
    private String deviceCode;

    /** One line of the expanded list. */
    private static final class Item {
        static final int LABEL = 0, PREMIUM = 1, OFFLINE = 2, SIGNIN = 3, FIELD = 4;
        final int type;
        final String text;
        final PremiumAccounts.Account premium;
        int ry, h;
        final Spring hover = Spring.smooth(0.0F);

        Item(int type, String text, PremiumAccounts.Account premium) {
            this.type = type;
            this.text = text;
            this.premium = premium;
        }

        String key() { return premium != null ? "p:" + premium.uuid : "o:" + text; }
    }

    public AccountPanel(int x, int y) {
        this.x = x;
        this.y = y;
    }

    /** Collapsed size (the menu uses it to decide whether the panel fits). */
    public int getWidth() { return WIDTH; }

    public int getHeight() { return HEADER_H; }

    public boolean isExpanded() { return expanded; }

    // ------------------------------------------------------------------ geometry

    private int chevronX() { return x + WIDTH - PAD - 16; }
    private int chevronY() { return y + (HEADER_H - 16) / 2; }
    private int listTop() { return y + HEADER_H + 1; }
    private int rowX() { return x + 4; }
    private int rowW() { return WIDTH - 8; }

    private static boolean in(double mx, double my, float rx, float ry, float rw, float rh) {
        return mx >= rx && my >= ry && mx < rx + rw && my < ry + rh;
    }

    private float panelH() {
        float e = clamp01(expand.get());
        return HEADER_H + (listH + 6) * (float) Easing.EASE_OUT_CUBIC.apply(e);
    }

    private boolean inPanel(double mx, double my) {
        return in(mx, my, x, y, WIDTH, panelH());
    }

    // ------------------------------------------------------------------ list

    private void reload() {
        items.clear();
        items.add(new Item(Item.LABEL, "Microsoft", null));
        for (PremiumAccounts.Account a : PremiumAccounts.list()) items.add(new Item(Item.PREMIUM, a.name, a));
        if (signingIn) items.add(new Item(Item.SIGNIN, null, null));
        items.add(new Item(Item.LABEL, "Offline", null));
        for (String n : OfflineAccountManager.getAccounts()) items.add(new Item(Item.OFFLINE, n, null));
        items.add(new Item(Item.FIELD, null, null));
        int ry = 2;
        for (Item it : items) {
            it.ry = ry;
            it.h = it.type == Item.LABEL ? LABEL_H : (it.type == Item.FIELD ? FIELD_H + 4 : ROW_H);
            ry += it.h;
        }
        contentH = ry + (status.isEmpty() ? 2 : 14);
        listH = Math.max(40, Math.min(contentH, screenH - listTop() - 30));
        scroll = Math.max(0, Math.min(scroll, contentH - listH));
    }

    private boolean currentIsPremium() {
        for (Item it : items) if (it.premium != null && PremiumAccounts.isActive(it.premium)) return true;
        return false;
    }

    private boolean isActive(Item it) {
        if (it.premium != null) return PremiumAccounts.isActive(it.premium);
        User u = Minecraft.getInstance().getUser();
        return it.type == Item.OFFLINE && u != null && it.text.equals(u.getName()) && !currentIsPremium();
    }

    private void setExpanded(boolean open) {
        if (open == expanded) return;
        expanded = open;
        expand.target(open ? 1.0F : 0.0F);
        if (open) {
            status = "";
            pendingRemove = null;
            reload();
        } else if (field != null) {
            field.setFocused(false);
        }
    }

    private void setStatus(String s, int color) {
        status = s == null ? "" : s;
        statusColor = color;
        reload();
    }

    // ------------------------------------------------------------------ drawing

    public void draw(GuiGraphics g, int mouseX, int mouseY, float alpha, int screenHeight) {
        if (screenHeight != screenH) {
            screenH = screenHeight;
            if (expanded) reload();
        }
        long now = System.currentTimeMillis();
        if (openedAt < 0L) {
            openedAt = now;
            if (System.getenv("NELIAN_DEV_ACCOUNTS") != null) setExpanded(true); // dev only: start expanded
        }
        float a = alpha * (float) Easing.EASE_OUT_CUBIC.apply(clamp01((now - openedAt) / (float) FADE_MS));
        if (a <= 0.02F) return;
        float dt = frameDelta();
        Minecraft mc = Minecraft.getInstance();

        float e = clamp01(expand.update(dt));
        boolean copied = copiedAt >= 0L && now - copiedAt < COPIED_MS;
        boolean headHover = in(mouseX, mouseY, x, y, WIDTH, HEADER_H);
        float hv = clamp01(hover.target(headHover ? 1.0F : 0.0F).update(dt));
        float cm = clamp01(copiedMorph.target(copied ? 1.0F : 0.0F).update(dt));

        // background: faint fill when collapsed, more solid when open (it sits over the panorama)
        int fill = Draw.mix(Draw.mix(FILL, FILL_HOVER, hv * (1.0F - e)), FILL_OPEN, e);
        Draw.roundRect(g, x, y, WIDTH, panelH(), RADIUS, Draw.alpha(fill, a));

        // header
        User user = mc.getUser();
        boolean offline = user.getAccessToken() == null || user.getAccessToken().isEmpty() || "0".equals(user.getAccessToken());
        int ax = x + PAD, ay = y + (HEADER_H - AVATAR) / 2;
        HeadCache.draw(g, offline ? null : user.getProfileId().toString(), user.getName(), ax, ay, AVATAR, a);
        int tx = ax + AVATAR + 7;
        int maxW = chevronX() - 4 - tx;
        Draw.text(g, Draw.ellipsize(user.getName(), maxW), tx, y + 8, Draw.alpha(NAME, a));
        int ly = y + 19;
        boolean chevHover = in(mouseX, mouseY, chevronX(), chevronY(), 16, 16);
        if (cm < 0.99F) {
            String line = headHover && !chevHover ? "Click to copy UUID" : shortUuid(user);
            Draw.text(g, Draw.ellipsize(line, maxW), tx, ly, Draw.alpha(DIM, a * (1.0F - cm)));
        }
        if (cm > 0.01F) Draw.text(g, "Copied", tx, ly, Draw.alpha(GOOD, a * cm));

        if (chevHover) Draw.roundRect(g, chevronX(), chevronY(), 16, 16, 5.0F, Draw.alpha(0x1CFFFFFF, a));
        float ccx = chevronX() + 8, ccy = chevronY() + 8.5F;
        g.pose().pushMatrix();
        g.pose().translate(ccx, ccy);
        g.pose().rotate((float) Math.PI * (float) Easing.EASE_OUT_CUBIC.apply(e));
        g.pose().translate(-ccx, -ccy);
        Icons.chevronDown(g, ccx, ccy, 9.0F, Draw.alpha(chevHover ? 0xFFFFFFFF : 0xFFB4B9C4, a));
        g.pose().popMatrix();

        if (e > 0.01F) drawList(g, mouseX, mouseY, a * e, dt);
    }

    private void drawList(GuiGraphics g, int mx, int my, float a, float dt) {
        int top = listTop();
        int visH = Math.round(panelH()) - HEADER_H - 1;
        if (visH <= 0) return;
        Draw.roundRect(g, x + 8, top - 1, WIDTH - 16, 1, 0, Draw.alpha(0x14FFFFFF, a));

        boolean live = expanded && expand.get() > 0.9F && my >= top && my < top + listH;
        g.enableScissor(x, top, x + WIDTH, top + visH);
        int s = Math.round(scroll);
        boolean anyPremium = false;
        for (Item it : items) if (it.type == Item.PREMIUM) anyPremium = true;

        for (Item it : items) {
            int ry = top + it.ry - s;
            if (ry > top + visH || ry + it.h < top) continue;
            boolean hov = live && in(mx, my, rowX(), ry, rowW(), it.h);
            float h = clamp01(it.hover.target(hov ? 1.0F : 0.0F).update(dt));
            switch (it.type) {
                case Item.LABEL -> {
                    Draw.text(g, it.text, rowX() + 4, ry + 6, Draw.alpha(DIM, a * 0.85F));
                    if ("Microsoft".equals(it.text)) {
                        if (!anyPremium && !signingIn) {
                            Draw.text(g, "None", rowX() + 4 + Draw.width(it.text) + 6, ry + 6, Draw.alpha(FAINT, a));
                        }
                        float px = rowX() + rowW() - 16, py = ry + 2;
                        boolean ph = live && in(mx, my, px, py, 14, 14) && !signingIn;
                        if (ph) Draw.roundRect(g, px, py, 14, 14, 4.0F, Draw.alpha(0x1CFFFFFF, a));
                        Icons.plus(g, px + 7, py + 7, 9.0F, Draw.alpha(signingIn ? FAINT : (ph ? 0xFFFFFFFF : 0xFFB4B9C4), a));
                    }
                }
                case Item.PREMIUM, Item.OFFLINE -> {
                    boolean active = isActive(it);
                    if (h > 0.01F || active) {
                        Draw.roundRect(g, rowX(), ry, rowW(), it.h, 5.0F,
                                Draw.alpha(active ? 0x10FFFFFF : ROW_HOVER, a * (active ? 1.0F : h)));
                    }
                    HeadCache.draw(g, it.premium != null ? it.premium.uuid : null, it.text, rowX() + 4, ry + 3, 14, a);
                    int right = rowX() + rowW() - 4;
                    int nameW = right - 18 - (rowX() + 24);
                    int nameCol = it.premium != null && !it.premium.tokenValid() && !it.premium.canRefresh() ? BAD : NAME;
                    Draw.text(g, Draw.ellipsize(it.text, nameW), rowX() + 24, ry + 6, Draw.alpha(nameCol, a));
                    if (active) {
                        Icons.check(g, right - 7, ry + it.h / 2.0F, 9.0F, Draw.alpha(GOOD, a));
                    } else if (it.key().equals(busyKey)) {
                        Draw.text(g, "...", right - Draw.width("..."), ry + 5, Draw.alpha(DIM, a));
                    } else if (h > 0.01F) {
                        float bx = right - 14, by = ry + 3;
                        boolean xh = live && in(mx, my, bx, by, 14, 14);
                        boolean armed = it.key().equals(pendingRemove);
                        if (xh || armed) Draw.roundRect(g, bx, by, 14, 14, 4.0F, Draw.alpha(0x40000000 | (BAD & 0xFFFFFF), a * h));
                        Icons.close(g, bx + 7, by + 7, 8.0F, Draw.alpha(xh || armed ? 0xFFFFFFFF : 0xFF9AA0AE, a * h));
                    }
                }
                case Item.SIGNIN -> {
                    String line = deviceCode != null ? deviceCode : "Finish in the launcher";
                    Draw.text(g, Draw.ellipsize(line, rowW() - 48), rowX() + 6, ry + 6, Draw.alpha(deviceCode != null ? NAME : DIM, a));
                    String c = "Cancel";
                    float cx = rowX() + rowW() - 4 - Draw.width(c);
                    boolean ch = live && in(mx, my, cx, ry, Draw.width(c), it.h);
                    Draw.text(g, c, cx, ry + 6, Draw.alpha(ch ? 0xFFFFFFFF : DIM, a));
                }
                case Item.FIELD -> {
                    ensureField();
                    int fx = rowX() + 2, fy = ry + 2, fw = rowW() - 4 - 20;
                    Draw.roundRect(g, fx, fy, fw, FIELD_H, 5.0F, Draw.alpha(field.isFocused() ? 0x22FFFFFF : 0x10FFFFFF, a));
                    field.setX(fx + 6);
                    field.setY(fy + 5);
                    if (field.getValue().isEmpty() && !field.isFocused()) {
                        Draw.text(g, "Add offline name", fx + 6, fy + 5, Draw.alpha(FAINT, a));
                    } else if (a > 0.5F) {
                        field.render(g, mx, my, 0.0F);
                    }
                    float bx = fx + fw + 2, by = fy;
                    boolean ah = live && in(mx, my, bx, by, 18, FIELD_H);
                    Draw.roundRect(g, bx, by, 18, FIELD_H, 5.0F, Draw.alpha(ah ? 0x26FFFFFF : 0x10FFFFFF, a));
                    Icons.plus(g, bx + 9, by + FIELD_H / 2.0F, 9.0F, Draw.alpha(ah ? 0xFFFFFFFF : 0xFFB4B9C4, a));
                }
                default -> { }
            }
        }
        if (!status.isEmpty()) {
            int sy = top + contentH - 12 - s;
            Draw.text(g, Draw.ellipsize(status, rowW() - 8), rowX() + 4, sy, Draw.alpha(statusColor, a));
        }
        g.disableScissor();

        if (contentH > listH) {
            float track = visH - 4;
            float th = Math.max(12, track * listH / contentH);
            float ty = top + 2 + (track - th) * (scroll / (contentH - listH));
            Draw.roundRect(g, x + WIDTH - 4, ty, 2, th, 1.0F, Draw.alpha(0x40FFFFFF, a));
        }
    }

    private void ensureField() {
        if (field != null) return;
        field = new EditBox(Minecraft.getInstance().font, 0, 0, rowW() - 4 - 20 - 12, 10, Component.literal("Offline name"));
        field.setMaxLength(16);
        field.setBordered(false);
        field.setTextColor(0xFFE8EAF0);
    }

    private static String shortUuid(User user) {
        String raw = user.getProfileId() != null ? user.getProfileId().toString().replace("-", "") : "unknown";
        return raw.length() > 13 ? raw.substring(0, 13) + "..." : raw;
    }

    // ------------------------------------------------------------------ input

    /** Returns true when the click was for the panel (the menu then ignores it). */
    public boolean mouseClicked(double mx, double my, int button) {
        Minecraft mc = Minecraft.getInstance();
        if (!inPanel(mx, my)) {
            if (expanded) setExpanded(false);
            return false;
        }
        if (button != 0) return true;

        if (in(mx, my, chevronX(), chevronY(), 16, 16)) {
            click();
            setExpanded(!expanded);
            return true;
        }
        if (in(mx, my, x, y, WIDTH, HEADER_H)) {
            mc.keyboardHandler.setClipboard(mc.getUser().getProfileId().toString().replace("-", ""));
            copiedAt = System.currentTimeMillis();
            click();
            return true;
        }
        if (!expanded || expand.get() < 0.9F) return true;

        int top = listTop(), s = Math.round(scroll);
        if (my < top || my >= top + listH) return true;
        if (field != null) field.setFocused(false);
        for (Item it : items) {
            int ry = top + it.ry - s;
            if (!in(mx, my, rowX(), ry, rowW(), it.h)) continue;
            switch (it.type) {
                case Item.LABEL -> {
                    if ("Microsoft".equals(it.text) && !signingIn && in(mx, my, rowX() + rowW() - 16, ry + 2, 14, 14)) {
                        startMicrosoft();
                    }
                }
                case Item.SIGNIN -> cancelMicrosoft();
                case Item.FIELD -> {
                    if (mx >= rowX() + rowW() - 20) addOffline();
                    else if (field != null) field.setFocused(true);
                }
                default -> {
                    if (busyKey != null || signingIn) return true;
                    boolean active = isActive(it);
                    if (!active && in(mx, my, rowX() + rowW() - 18, ry + 3, 14, 14)) {
                        click();
                        remove(it);
                        return true;
                    }
                    pendingRemove = null;
                    if (active) return true;
                    click();
                    use(it);
                }
            }
            return true;
        }
        return true;
    }

    /** Returns true when the key was used by the panel. */
    public boolean keyPressed(KeyEvent event) {
        if (!expanded) return false;
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (field != null && field.isFocused()) field.setFocused(false);
            else setExpanded(false);
            return true;
        }
        if (field != null && field.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) addOffline();
            else field.keyPressed(event);
            return true;
        }
        return false;
    }

    public boolean charTyped(CharacterEvent event) {
        if (!expanded || field == null || !field.isFocused()) return false;
        field.charTyped(event);
        return true;
    }

    public boolean mouseScrolled(double mx, double my, double v) {
        if (!expanded || v == 0 || !inPanel(mx, my)) return false;
        scroll = Math.max(0, Math.min(contentH - listH, scroll - (float) Math.signum(v) * 20));
        return true;
    }

    public void tick() { }

    /** Called when the menu closes: fold up again for next time. */
    public void onClosed() {
        if (expanded) {
            expanded = false;
            expand.target(0.0F);
        }
        if (field != null) field.setFocused(false);
    }

    // ------------------------------------------------------------------ actions (as in GuiAccounts)

    private void use(Item it) {
        if (it.type == Item.OFFLINE) {
            if (OfflineAccountManager.login(it.text)) setStatus("Playing as " + it.text + ".", GOOD);
            else setStatus("Couldn't switch to " + it.text + ".", BAD);
            return;
        }
        busyKey = it.key();
        setStatus("", DIM);
        PremiumAccounts.login(it.premium, error -> {
            busyKey = null;
            if (error == null) setStatus("Playing as " + it.premium.name + ".", GOOD);
            else setStatus(error, BAD);
        });
    }

    private void remove(Item it) {
        if (it.type == Item.OFFLINE) {
            OfflineAccountManager.removeAccount(it.text);
            setStatus("Removed " + it.text + ".", DIM);
            return;
        }
        // a Microsoft account needs a fresh sign-in to come back, so ask once more
        if (!it.key().equals(pendingRemove)) {
            pendingRemove = it.key();
            setStatus("Click x again to remove " + it.premium.name + ".", WARN);
            return;
        }
        pendingRemove = null;
        busyKey = it.key();
        PremiumAccounts.remove(it.premium, error -> {
            busyKey = null;
            if (error == null) setStatus("Removed " + it.premium.name + ".", DIM);
            else setStatus(error, BAD);
        });
    }

    private void startMicrosoft() {
        click();
        signingIn = true;
        deviceCode = null;
        if (field != null) field.setFocused(false);
        setStatus("", DIM);
        PremiumAccounts.signIn(new PremiumAccounts.SignInListener() {
            public void launcherWindow() {
                deviceCode = null;
            }

            public void deviceCode(String code, String link) {
                deviceCode = code;
                setStatus("Code copied, enter it in the browser.", DIM);
            }

            public void done(String error) {
                signingIn = false;
                deviceCode = null;
                if (error == null) setStatus("Signed in as " + Minecraft.getInstance().getUser().getName() + ".", GOOD);
                else if (!error.isEmpty()) setStatus(error, BAD);
                else setStatus("", DIM);
            }
        });
    }

    private void cancelMicrosoft() {
        click();
        PremiumAccounts.cancelSignIn();
        signingIn = false;
        deviceCode = null;
        setStatus("", DIM);
    }

    private void addOffline() {
        if (field == null) return;
        String name = field.getValue().trim();
        if (!OfflineAccountManager.isValidUsername(name)) {
            setStatus("3-16 characters: letters, numbers, _", BAD);
            return;
        }
        click();
        if (OfflineAccountManager.addAccount(name)) {
            field.setValue("");
            setStatus("Added " + name + ".", GOOD);
        } else {
            setStatus(name + " is already in the list.", DIM);
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
    }

    private float frameDelta() {
        long t = System.nanoTime();
        float dt = lastFrame == 0L ? 1.0F / 60.0F : (t - lastFrame) / 1.0E9F;
        lastFrame = t;
        return Math.max(0.0F, Math.min(dt, 0.05F));
    }

    private static float clamp01(float v) {
        return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
    }
}

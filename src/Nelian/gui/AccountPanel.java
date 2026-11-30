package client.Nelian.gui;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.ArrayList;
import java.util.List;

import client.Nelian.OfflineAccountManager;
import client.Nelian.PremiumAccounts;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Render.animation.Spring;
import client.Nelian.Render.glass.Glyphs;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/**
 * Current account, top-left of the main menu, in the same flat style as the menu buttons.
 *
 * Collapsed: avatar, name and a dim shortened UUID (click copies the UUID) plus a chevron.
 * The chevron expands the panel downwards into an account switcher: Microsoft and offline
 * accounts (click to switch, x to remove; Microsoft asks twice), "+" to sign in with Microsoft
 * and a field to add an offline name. Same logic as {@link GuiAccounts}.
 */
public class AccountPanel {

    private static final ResourceLocation CLICK = new ResourceLocation("gui.button.press");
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
    private final List<Item> items = new ArrayList<Item>();
    private GuiTextField field;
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
    public int getWidth() {
        return WIDTH;
    }

    public int getHeight() {
        return HEADER_H;
    }

    public boolean isExpanded() {
        return expanded;
    }

    // ------------------------------------------------------------------ geometry

    private int chevronX() { return x + WIDTH - PAD - 16; }
    private int chevronY() { return y + (HEADER_H - 16) / 2; }
    private int listTop() { return y + HEADER_H + 1; }
    private int rowX() { return x + 4; }
    private int rowW() { return WIDTH - 8; }

    private static boolean in(int mx, int my, float rx, float ry, float rw, float rh) {
        return mx >= rx && my >= ry && mx < rx + rw && my < ry + rh;
    }

    private float panelH() {
        float e = clamp01(expand.get());
        return HEADER_H + (listH + 6) * (float) Easing.EASE_OUT_CUBIC.apply(e);
    }

    private boolean inPanel(int mx, int my) {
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

    private boolean isActive(Minecraft mc, Item it) {
        if (it.premium != null) return PremiumAccounts.isActive(it.premium);
        Session s = mc.getSession();
        return it.type == Item.OFFLINE && s != null && it.text.equals(s.getUsername()) && !currentIsPremium();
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

    public void draw(Minecraft mc, int mouseX, int mouseY, int screenHeight) {
        if (screenHeight != screenH) {
            screenH = screenHeight;
            if (expanded) reload();
        }
        long now = System.currentTimeMillis();
        if (openedAt < 0L) openedAt = now;
        float a = (float) Easing.EASE_OUT_CUBIC.apply(clamp01((now - openedAt) / (float) FADE_MS));
        if (a <= 0.02F) return;
        float dt = frameDelta();
        FontRenderer fr = mc.fontRendererObj;

        float e = clamp01(expand.update(dt));
        boolean copied = copiedAt >= 0L && now - copiedAt < COPIED_MS;
        boolean headHover = in(mouseX, mouseY, x, y, WIDTH, HEADER_H);
        float hv = clamp01(hover.target(headHover ? 1.0F : 0.0F).update(dt));
        float cm = clamp01(copiedMorph.target(copied ? 1.0F : 0.0F).update(dt));

        // background: faint fill when collapsed, more solid when open (it sits over the panorama)
        int fill = MenuStyle.mix(MenuStyle.mix(FILL, FILL_HOVER, hv * (1.0F - e)), FILL_OPEN, e);
        GuiStyle.rect(x, y, WIDTH, panelH(), RADIUS, MenuStyle.alpha(fill, a));

        // header
        Session session = mc.getSession();
        int ax = x + PAD, ay = y + (HEADER_H - AVATAR) / 2;
        HeadCache.draw(session.getPlayerID(), ax, ay, AVATAR, 4.0F, a);
        int tx = ax + AVATAR + 7;
        int maxW = chevronX() - 4 - tx;
        text(fr, fr.trimStringToWidth(session.getUsername(), maxW), tx, y + 8, NAME, a);
        int ly = y + 19;
        boolean chevHover = in(mouseX, mouseY, chevronX(), chevronY(), 16, 16);
        if (cm < 0.99F) {
            String line = headHover && !chevHover ? "Click to copy UUID" : shortUuid(session);
            text(fr, fr.trimStringToWidth(line, maxW), tx, ly, DIM, a * (1.0F - cm));
        }
        if (cm > 0.01F) text(fr, "Copied", tx, ly, GOOD, a * cm);

        if (chevHover) GuiStyle.rect(chevronX(), chevronY(), 16, 16, 5.0F, MenuStyle.alpha(0x1CFFFFFF, a));
        Glyphs.chevronDown(chevronX() + 8, chevronY() + 8.5F, 9.0F, 180.0F * (float) Easing.EASE_OUT_CUBIC.apply(e),
                MenuStyle.alpha(chevHover ? 0xFFFFFFFF : 0xFFB4B9C4, a));

        if (e > 0.01F) drawList(mc, mouseX, mouseY, a * e, dt);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void drawList(Minecraft mc, int mx, int my, float a, float dt) {
        FontRenderer fr = mc.fontRendererObj;
        int top = listTop();
        int visH = Math.round(panelH()) - HEADER_H - 1;
        if (visH <= 0) return;
        GuiStyle.rect(x + 8, top - 1, WIDTH - 16, 1, 0, MenuStyle.alpha(0x14FFFFFF, a));

        boolean live = expanded && expand.get() > 0.9F && my >= top && my < top + listH;
        scissor(mc, x, top, WIDTH, visH);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        int s = Math.round(scroll);
        boolean anyPremium = false;
        for (Item it : items) if (it.type == Item.PREMIUM) anyPremium = true;

        for (Item it : items) {
            int ry = top + it.ry - s;
            if (ry > top + visH || ry + it.h < top) continue;
            boolean hov = live && in(mx, my, rowX(), ry, rowW(), it.h);
            float h = clamp01(it.hover.target(hov ? 1.0F : 0.0F).update(dt));
            switch (it.type) {
                case Item.LABEL: {
                    text(fr, it.text, rowX() + 4, ry + 6, DIM, a * 0.85F);
                    if ("Microsoft".equals(it.text)) {
                        if (!anyPremium && !signingIn) {
                            text(fr, "None", rowX() + 4 + fr.getStringWidth(it.text) + 6, ry + 6, 0xFF5E6472, a);
                        }
                        float px = rowX() + rowW() - 16, py = ry + 2;
                        boolean ph = live && in(mx, my, px, py, 14, 14) && !signingIn;
                        if (ph) GuiStyle.rect(px, py, 14, 14, 4.0F, MenuStyle.alpha(0x1CFFFFFF, a));
                        Glyphs.plusSmooth(px + 7, py + 7, 9.0F, MenuStyle.alpha(signingIn ? 0xFF5E6472 : (ph ? 0xFFFFFFFF : 0xFFB4B9C4), a));
                    }
                    break;
                }
                case Item.PREMIUM:
                case Item.OFFLINE: {
                    boolean active = isActive(mc, it);
                    if (h > 0.01F || active) {
                        GuiStyle.rect(rowX(), ry, rowW(), it.h, 5.0F,
                                MenuStyle.alpha(active ? 0x10FFFFFF : ROW_HOVER, a * (active ? 1.0F : h)));
                    }
                    HeadCache.draw(it.premium != null ? it.premium.uuid : null, rowX() + 4, ry + 3, 14, 3.0F, a);
                    int right = rowX() + rowW() - 4;
                    int nameW = right - 18 - (rowX() + 24);
                    int nameCol = it.premium != null && !it.premium.tokenValid() && !it.premium.canRefresh() ? BAD : NAME;
                    text(fr, fr.trimStringToWidth(it.text, nameW), rowX() + 24, ry + 6, nameCol, a);
                    if (active) {
                        Glyphs.checkSmooth(right - 7, ry + it.h / 2.0F, 9.0F, MenuStyle.alpha(GOOD, a));
                    } else if (it.key().equals(busyKey)) {
                        text(fr, "...", right - fr.getStringWidth("..."), ry + 5, DIM, a);
                    } else if (h > 0.01F) {
                        float bx = right - 14, by = ry + 3;
                        boolean xh = live && in(mx, my, bx, by, 14, 14);
                        boolean armed = it.key().equals(pendingRemove);
                        if (xh || armed) GuiStyle.rect(bx, by, 14, 14, 4.0F, MenuStyle.alpha(0x40000000 | (BAD & 0xFFFFFF), a * h));
                        Glyphs.crossSmooth(bx + 7, by + 7, 8.0F, MenuStyle.alpha(xh || armed ? 0xFFFFFFFF : 0xFF9AA0AE, a * h));
                    }
                    break;
                }
                case Item.SIGNIN: {
                    String line = deviceCode != null ? deviceCode : "Finish in the launcher";
                    text(fr, fr.trimStringToWidth(line, rowW() - 48), rowX() + 6, ry + 6, deviceCode != null ? NAME : DIM, a);
                    String c = "Cancel";
                    boolean ch = live && in(mx, my, rowX() + rowW() - 4 - fr.getStringWidth(c), ry, fr.getStringWidth(c), it.h);
                    text(fr, c, rowX() + rowW() - 4 - fr.getStringWidth(c), ry + 6, ch ? 0xFFFFFFFF : DIM, a);
                    break;
                }
                case Item.FIELD: {
                    ensureField(mc);
                    int fx = rowX() + 2, fy = ry + 2, fw = rowW() - 4 - 20;
                    GuiStyle.rect(fx, fy, fw, FIELD_H, 5.0F, MenuStyle.alpha(field.isFocused() ? 0x22FFFFFF : 0x10FFFFFF, a));
                    field.xPosition = fx + 6;
                    field.yPosition = fy + 5;
                    if (field.getText().isEmpty() && !field.isFocused()) {
                        text(fr, "Add offline name", fx + 6, fy + 5, 0xFF5E6472, a);
                    } else if (a > 0.5F) {
                        field.drawTextBox();
                    }
                    float bx = fx + fw + 2, by = fy;
                    boolean ah = live && in(mx, my, bx, by, 18, FIELD_H);
                    GuiStyle.rect(bx, by, 18, FIELD_H, 5.0F, MenuStyle.alpha(ah ? 0x26FFFFFF : 0x10FFFFFF, a));
                    Glyphs.plusSmooth(bx + 9, by + FIELD_H / 2.0F, 9.0F, MenuStyle.alpha(ah ? 0xFFFFFFFF : 0xFFB4B9C4, a));
                    break;
                }
                default: break;
            }
        }
        if (!status.isEmpty()) {
            int sy = top + contentH - 12 - s;
            text(fr, fr.trimStringToWidth(status, rowW() - 8), rowX() + 4, sy, statusColor, a);
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        if (contentH > listH) {
            float track = visH - 4;
            float th = Math.max(12, track * listH / contentH);
            float ty = top + 2 + (track - th) * (scroll / (contentH - listH));
            GuiStyle.rect(x + WIDTH - 4, ty, 2, th, 1.0F, MenuStyle.alpha(0x40FFFFFF, a));
        }
    }

    private void ensureField(Minecraft mc) {
        if (field != null) return;
        field = new GuiTextField(0, mc.fontRendererObj, 0, 0, rowW() - 4 - 20 - 12, 10);
        field.setMaxStringLength(16);
        field.setEnableBackgroundDrawing(false);
        field.setTextColor(0xE8EAF0);
    }

    private static void scissor(Minecraft mc, int sx, int sy, int sw, int sh) {
        int f = new ScaledResolution(mc).getScaleFactor();
        GL11.glScissor(sx * f, mc.displayHeight - (sy + sh) * f, Math.max(0, sw * f), Math.max(0, sh * f));
    }

    private static String shortUuid(Session session) {
        GameProfile profile = session.getProfile();
        String raw = profile.getId() != null ? profile.getId().toString().replace("-", "") : "unknown";
        return raw.length() > 13 ? raw.substring(0, 13) + "..." : raw;
    }

    // ------------------------------------------------------------------ input

    /** Returns true when the click was for the panel (the menu then ignores it). */
    public boolean mouseClicked(int mx, int my, int button, Minecraft mc) {
        boolean inside = inPanel(mx, my);
        if (!inside) {
            if (expanded) setExpanded(false);
            return false;
        }
        if (button != 0) return true;

        if (in(mx, my, chevronX(), chevronY(), 16, 16)) {
            click(mc);
            setExpanded(!expanded);
            return true;
        }
        if (in(mx, my, x, y, WIDTH, HEADER_H)) {
            String uuid = mc.getSession().getPlayerID();
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(uuid), null);
            copiedAt = System.currentTimeMillis();
            click(mc);
            return true;
        }
        if (!expanded || expand.get() < 0.9F) return true;

        int top = listTop(), s = Math.round(scroll);
        if (my < top || my >= top + listH) return true;
        if (field != null) field.mouseClicked(mx, my, button);
        for (Item it : items) {
            int ry = top + it.ry - s;
            if (!in(mx, my, rowX(), ry, rowW(), it.h)) continue;
            switch (it.type) {
                case Item.LABEL:
                    if ("Microsoft".equals(it.text) && !signingIn && in(mx, my, rowX() + rowW() - 16, ry + 2, 14, 14)) {
                        startMicrosoft(mc);
                    }
                    return true;
                case Item.SIGNIN:
                    cancelMicrosoft(mc);
                    return true;
                case Item.FIELD:
                    if (mx >= rowX() + rowW() - 20) addOffline(mc);
                    return true;
                default: {
                    if (busyKey != null || signingIn) return true;
                    boolean active = isActive(mc, it);
                    if (!active && in(mx, my, rowX() + rowW() - 18, ry + 3, 14, 14)) {
                        click(mc);
                        remove(it);
                        return true;
                    }
                    pendingRemove = null;
                    if (active) return true;
                    click(mc);
                    use(it);
                    return true;
                }
            }
        }
        return true;
    }

    /** Returns true when the key was used by the panel. */
    public boolean keyTyped(char c, int key) {
        if (!expanded) return false;
        if (key == Keyboard.KEY_ESCAPE) {
            if (field != null && field.isFocused()) field.setFocused(false);
            else setExpanded(false);
            return true;
        }
        if (field != null && field.isFocused()) {
            if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) addOffline(Minecraft.getMinecraft());
            else field.textboxKeyTyped(c, key);
            return true;
        }
        return false;
    }

    public boolean mouseWheel(int mx, int my, int wheel) {
        if (!expanded || wheel == 0 || !inPanel(mx, my)) return false;
        scroll = Math.max(0, Math.min(contentH - listH, scroll - Math.signum(wheel) * 20));
        return true;
    }

    public void update() {
        if (field != null) field.updateCursorCounter();
    }

    /** Called when the menu closes: fold up again for next time. */
    public void onClosed() {
        if (expanded) {
            expanded = false;
            expand.target(0.0F);
        }
        if (field != null) field.setFocused(false);
    }

    // ------------------------------------------------------------------ actions (as in GuiAccounts)

    private void use(final Item it) {
        if (it.type == Item.OFFLINE) {
            if (OfflineAccountManager.login(it.text)) setStatus("Playing as " + it.text + ".", GOOD);
            else setStatus("Couldn't switch to " + it.text + ".", BAD);
            return;
        }
        busyKey = it.key();
        setStatus("", DIM);
        PremiumAccounts.login(it.premium, new PremiumAccounts.Callback() {
            public void done(String error) {
                busyKey = null;
                if (error == null) setStatus("Playing as " + it.premium.name + ".", GOOD);
                else setStatus(error, BAD);
            }
        });
    }

    private void remove(final Item it) {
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
        PremiumAccounts.remove(it.premium, new PremiumAccounts.Callback() {
            public void done(String error) {
                busyKey = null;
                if (error == null) setStatus("Removed " + it.premium.name + ".", DIM);
                else setStatus(error, BAD);
            }
        });
    }

    private void startMicrosoft(Minecraft mc) {
        click(mc);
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
                if (error == null) setStatus("Signed in as " + Minecraft.getMinecraft().getSession().getUsername() + ".", GOOD);
                else if (!error.isEmpty()) setStatus(error, BAD);
                else setStatus("", DIM);
            }
        });
    }

    private void cancelMicrosoft(Minecraft mc) {
        click(mc);
        PremiumAccounts.cancelSignIn();
        signingIn = false;
        deviceCode = null;
        setStatus("", DIM);
    }

    private void addOffline(Minecraft mc) {
        if (field == null) return;
        String name = field.getText().trim();
        if (!OfflineAccountManager.isValidUsername(name)) {
            setStatus("3-16 characters: letters, numbers, _", BAD);
            return;
        }
        click(mc);
        if (OfflineAccountManager.addAccount(name)) {
            field.setText("");
            setStatus("Added " + name + ".", GOOD);
        } else {
            setStatus(name + " is already in the list.", DIM);
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void click(Minecraft mc) {
        if (mc.getSoundHandler() != null) mc.getSoundHandler().playSound(PositionedSoundRecord.create(CLICK, 1.0F));
    }

    private float frameDelta() {
        long t = System.nanoTime();
        float dt = lastFrame == 0L ? 1.0F / 60.0F : (t - lastFrame) / 1.0E9F;
        lastFrame = t;
        return Math.max(0.0F, Math.min(dt, 0.05F));
    }

    private static void text(FontRenderer fr, String s, float x, float y, int argb, float alpha) {
        if (alpha <= 0.02F) return;
        fr.drawString(s, x, y, MenuStyle.alpha(argb, alpha), false);
    }

    private static float clamp01(float v) {
        return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
    }
}

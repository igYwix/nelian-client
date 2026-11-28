package client.Nelian.mods;

import client.Nelian.BadgeManager;
import client.Nelian.Nelianoptions;
import client.Nelian.gui.Draw;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;

/**
 * Tab List mod (id 25), port of the 1.8.9 class: the player list with columns, heads, Nelian badges,
 * scores, ping bars or numbers, header/footer, own-row highlight, row backgrounds, rounded corners,
 * opacity, scale and text shadow. Drawn instead of vanilla's list from {@code PlayerTabOverlay.render}.
 */
public final class TabListHud {
    private static final int PAD = 4, GAP = 4, IN = 2;
    private static final Identifier BADGE = Identifier.fromNamespaceAndPath("minecraft", "textures/nelian/logo.png");
    private static final Identifier[] PING = {
            Identifier.withDefaultNamespace("icon/ping_5"), Identifier.withDefaultNamespace("icon/ping_4"),
            Identifier.withDefaultNamespace("icon/ping_3"), Identifier.withDefaultNamespace("icon/ping_2"),
            Identifier.withDefaultNamespace("icon/ping_1"), Identifier.withDefaultNamespace("icon/ping_unknown")};

    private TabListHud() { }

    public static final class Row {
        public Component name;
        public String score;
        public int ping;
        public Identifier skin;
        public boolean hat, spectator, self, badge;
    }

    public static final class Model {
        public final List<Row> rows = new ArrayList<>();
        public Component headerText, footerText;
    }

    public static final class Layout {
        public int cols, perCol, rowH, colW, nameW, scoreW, pingW, headW;
        public int bodyW, bodyH, innerW, fullW, fullH, headerH, footerH;
        public List<FormattedCharSequence> header, footer;
    }

    /** Returns true when the mod drew the list (vanilla is skipped). */
    public static boolean renderInGame(PlayerTabOverlay overlay, GuiGraphics g, int width, Scoreboard sb, Objective obj,
                                       List<PlayerInfo> list, Component header, Component footer) {
        if (!Nelianoptions.tabHudEnabled) return false;
        Minecraft mc = Minecraft.getInstance();
        Model m = new Model();
        for (PlayerInfo info : list) {
            UUID id = info.getProfile().id();
            Row r = new Row();
            r.name = overlay.getNameForDisplay(info);
            r.ping = info.getLatency();
            r.skin = info.getSkin().body().texturePath();
            Player p = mc.level == null ? null : mc.level.getPlayerByUUID(id);
            r.hat = p != null && p.isModelPartShown(PlayerModelPart.HAT);
            r.spectator = info.getGameMode() == GameType.SPECTATOR;
            r.self = mc.player != null && id.equals(mc.player.getUUID());
            r.badge = BadgeManager.hasBadge(id);
            if (obj != null && !r.spectator) {
                ReadOnlyScoreInfo score = sb.getPlayerScoreInfo(ScoreHolder.fromGameProfile(info.getProfile()), obj);
                r.score = String.valueOf(score == null ? 0 : score.value());
            }
            m.rows.add(r);
        }
        m.headerText = header;
        m.footerText = footer;
        float s = Nelianoptions.tabHudScale;
        Layout l = layout(m, Math.round(width / s) - 40);
        g.pose().pushMatrix();
        g.pose().scale(s, s);
        draw(g, m, l, width / s / 2.0F, 10.0F);
        g.pose().popMatrix();
        client.Nelian.hud.HudFade.tabBounds((width / s / 2.0F - l.fullW / 2.0F) * s, 10.0F * s, (width / s / 2.0F + l.fullW / 2.0F) * s, (10.0F + l.fullH) * s);
        return true;
    }

    private static Model previewModel() {
        Model m = new Model();
        String[] names = {"§aSteve", "§bAlex", "§cNotch", "§7Herobrine", "§eJeb_"};
        int[] pings = {12, 48, 130, 280, 700};
        Identifier skin = DefaultPlayerSkin.getDefaultSkin().body().texturePath();
        for (int i = 0; i < names.length; i++) {
            Row r = new Row();
            r.name = Component.literal(names[i]);
            r.ping = pings[i];
            r.skin = skin;
            r.self = i == 0;
            r.hat = i % 2 == 1;
            r.badge = i == 1;
            m.rows.add(r);
        }
        m.headerText = Component.literal("§6§lMY SERVER");
        m.footerText = Component.literal("§7play.example.com");
        return m;
    }

    private static int clamp(int v, int mn, int mx) { return Math.max(mn, Math.min(mx, v)); }

    private static String pingText(int ping) { return ping < 0 ? "?" : ping + "ms"; }

    public static Layout layout(Model m, int availW) {
        Font fr = Minecraft.getInstance().font;
        Layout l = new Layout();
        l.rowH = clamp(Nelianoptions.tabHudRowHeight, 9, 16);
        int maxPer = clamp(Nelianoptions.tabHudColumnRows, 10, 30);
        int n = m.rows.size();
        boolean ping = Nelianoptions.tabHudPing, pingNum = Nelianoptions.tabHudPingNumber;
        for (Row r : m.rows) {
            l.nameW = Math.max(l.nameW, fr.width(r.name) + (r.badge ? 10 : 0));
            if (r.score != null) l.scoreW = Math.max(l.scoreW, fr.width(r.score));
            if (ping && pingNum) l.pingW = Math.max(l.pingW, fr.width(pingText(r.ping)));
        }
        if (ping && !pingNum) l.pingW = 10;
        l.headW = Nelianoptions.tabHudHeads ? 9 : 0;
        l.cols = 1;
        l.perCol = Math.max(1, n);
        while (l.perCol > maxPer) {
            l.cols++;
            l.perCol = (n + l.cols - 1) / l.cols;
        }
        int fixed = IN + l.headW + (l.scoreW > 0 ? 6 + l.scoreW : 0) + (l.pingW > 0 ? 6 + l.pingW : 0) + IN;
        int wanted = fixed + l.nameW;
        int maxColW = (availW - (l.cols - 1) * GAP - PAD * 2) / l.cols;
        l.colW = Math.min(wanted, Math.max(60, maxColW));
        l.nameW = Math.max(10, Math.min(l.nameW, l.colW - fixed));
        int hfMax = 0;
        if (Nelianoptions.tabHudHeaderFooter) {
            int wrap = Math.max(60, availW - PAD * 2);
            if (m.headerText != null) {
                l.header = fr.split(m.headerText, wrap);
                for (FormattedCharSequence s : l.header) hfMax = Math.max(hfMax, fr.width(s));
            }
            if (m.footerText != null) {
                l.footer = fr.split(m.footerText, wrap);
                for (FormattedCharSequence s : l.footer) hfMax = Math.max(hfMax, fr.width(s));
            }
        }
        l.bodyW = l.cols * l.colW + (l.cols - 1) * GAP;
        l.innerW = Math.max(l.bodyW, hfMax);
        l.fullW = l.innerW + PAD * 2;
        l.headerH = l.header != null ? l.header.size() * 9 + 3 : 0;
        l.footerH = l.footer != null ? l.footer.size() * 9 + 3 : 0;
        l.bodyH = l.perCol * l.rowH;
        l.fullH = PAD + l.headerH + l.bodyH + l.footerH + PAD;
        return l;
    }

    public static void draw(GuiGraphics g, Model m, Layout l, float cx, float top) {
        Font fr = Minecraft.getInstance().font;
        boolean shadow = Nelianoptions.tabHudShadow;
        boolean rounded = Nelianoptions.tabHudRounded;
        int radius = Nelianoptions.tabHudRadius;
        int left = Math.round(cx - l.fullW / 2.0F);
        int t = Math.round(top);
        int bg = Math.round(Nelianoptions.tabHudOpacity * 2.55F) << 24;
        if (rounded && radius > 0) Draw.roundRect(g, left, t, l.fullW, l.fullH, radius, bg);
        else g.fill(left, t, left + l.fullW, t + l.fullH, bg);

        int y = t + PAD;
        if (l.header != null) {
            for (FormattedCharSequence s : l.header) {
                g.drawString(fr, s, left + (l.fullW - fr.width(s)) / 2, y, 0xFFFFFFFF, shadow);
                y += 9;
            }
            y += 3;
        }
        int bodyLeft = left + PAD + (l.innerW - l.bodyW) / 2;
        int rowHeight = l.rowH - 1;
        int textOff = (rowHeight - 8) / 2;
        for (int i = 0; i < m.rows.size(); i++) {
            Row r = m.rows.get(i);
            int col = i / l.perCol, row = i % l.perCol;
            int rx = bodyLeft + col * (l.colW + GAP);
            int ry = y + row * l.rowH;
            int rowBg = 0;
            if (Nelianoptions.tabHudHighlightSelf && r.self) rowBg = 0x558A2BE2;
            else if (Nelianoptions.tabHudRowBackground) rowBg = 0x20FFFFFF;
            if (rowBg != 0) {
                if (rounded) Draw.roundRect(g, rx, ry, l.colW, rowHeight, Math.min(3, radius), rowBg);
                else g.fill(rx, ry, rx + l.colW, ry + rowHeight, rowBg);
            }
            int tx = rx + IN;
            if (r.badge) {
                g.blit(RenderPipelines.GUI_TEXTURED, BADGE, tx, ry + textOff, 0.0F, 0.0F, 8, 8, 500, 500, 500, 500);
                tx += 10;
            }
            if (l.headW > 0) {
                PlayerFaceRenderer.draw(g, r.skin, tx, ry + textOff, 8, r.hat, false, -1);
                tx += l.headW;
            }
            int nameColor = r.spectator ? 0x90FFFFFF : 0xFFFFFFFF;
            Component name = r.spectator ? r.name.copy().withStyle(net.minecraft.ChatFormatting.ITALIC) : r.name;
            FormattedCharSequence nm = Draw.font().split(name, Math.max(1, l.nameW - (r.badge ? 10 : 0))).stream().findFirst().orElse(FormattedCharSequence.EMPTY);
            g.drawString(fr, nm, tx, ry + textOff, nameColor, shadow);
            if (l.scoreW > 0 && r.score != null) {
                g.drawString(fr, r.score, rx + IN + l.headW + l.nameW + 6, ry + textOff, 0xFFFFFF55, shadow);
            }
            if (l.pingW > 0) {
                int px = rx + l.colW - IN - l.pingW;
                if (Nelianoptions.tabHudPingNumber) {
                    String pt = pingText(r.ping);
                    g.drawString(fr, pt, px + l.pingW - fr.width(pt), ry + textOff, pingColor(r.ping), shadow);
                } else {
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, PING[pingIndex(r.ping)], px, ry + textOff, 10, 8);
                }
            }
        }
        y += l.bodyH;
        if (l.footer != null) {
            y += 3;
            for (FormattedCharSequence s : l.footer) {
                g.drawString(fr, s, left + (l.fullW - fr.width(s)) / 2, y, 0xFFFFFFFF, shadow);
                y += 9;
            }
        }
    }

    private static int pingIndex(int ping) {
        if (ping < 0) return 5;
        if (ping < 150) return 0;
        if (ping < 300) return 1;
        if (ping < 600) return 2;
        if (ping < 1000) return 3;
        return 4;
    }

    private static int pingColor(int ping) {
        if (ping < 0) return 0xFFAAAAAA;
        if (ping < 150) return 0xFF55FF55;
        if (ping < 300) return 0xFFFFFF55;
        if (ping < 600) return 0xFFFFAA00;
        return 0xFFFF5555;
    }

    /** Settings page preview (sample players). */
    public static void drawPreview(GuiGraphics g, int x, int y, int w, int h) {
        Model m = previewModel();
        Layout l = layout(m, 600);
        float s = Math.min(Nelianoptions.tabHudScale, Math.min((w - 16.0F) / l.fullW, (h - 36.0F) / l.fullH));
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2.0F, y + 28.0F);
        g.pose().scale(s, s);
        draw(g, m, l, 0.0F, 0.0F);
        g.pose().popMatrix();
    }
}

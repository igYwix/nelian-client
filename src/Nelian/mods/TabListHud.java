package client.Nelian.mods;

import java.util.ArrayList;
import java.util.List;

import com.mojang.authlib.GameProfile;

import client.Nelian.BadgeManager;
import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldSettings;

public class TabListHud extends Gui {
    private static final TabListHud G = new TabListHud();
    private static final int PAD = 4, GAP = 4, IN = 2;

    public static class Row {
        public String name;
        public String score;
        public int ping;
        public ResourceLocation skin;
        public boolean hat, spectator, self, badge;
    }

    public static class Model {
        public List<Row> rows = new ArrayList<Row>();
        public String headerText, footerText;
    }

    public static class Layout {
        public int cols, perCol, rowH, colW, nameW, scoreW, pingW, headW;
        public int bodyW, bodyH, innerW, fullW, fullH, headerH, footerH;
        public List<String> header, footer;
    }

    public static void renderInGame(GuiPlayerTabOverlay overlay, int width, Scoreboard sb, ScoreObjective obj,
                                    List<NetworkPlayerInfo> list, IChatComponent header, IChatComponent footer) {
        Minecraft mc = Minecraft.getMinecraft();
        Model m = new Model();
        int count = Math.min(list.size(), 80);
        for (int i = 0; i < count; i++) {
            NetworkPlayerInfo info = list.get(i);
            GameProfile gp = info.getGameProfile();
            Row r = new Row();
            r.name = overlay.getPlayerName(info);
            r.ping = info.getResponseTime();
            r.skin = info.getLocationSkin();
            EntityPlayer ep = mc.theWorld.getPlayerEntityByUUID(gp.getId());
            r.hat = ep != null && ep.isWearing(EnumPlayerModelParts.HAT);
            r.spectator = info.getGameType() == WorldSettings.GameType.SPECTATOR;
            r.self = gp.getId() != null && gp.getId().equals(mc.thePlayer.getUniqueID());
            r.badge = BadgeManager.hasBadge(gp.getId());
            if (obj != null && !r.spectator) {
                r.score = String.valueOf(sb.getValueFromObjective(gp.getName(), obj).getScorePoints());
            }
            m.rows.add(r);
        }
        m.headerText = header != null ? header.getFormattedText() : null;
        m.footerText = footer != null ? footer.getFormattedText() : null;

        float s = Nelianoptions.tabHudScale;
        Layout l = layout(m, Math.round(width / s) - 40);
        GlStateManager.pushMatrix();
        GlStateManager.scale(s, s, 1.0F);
        draw(m, l, width / s / 2.0F, 10.0F);
        GlStateManager.popMatrix();
        float left = Math.round(width / s / 2.0F - l.fullW / 2.0F);
        client.Nelian.gui.HudFade.tabBounds(left * s, 10.0F * s, (left + l.fullW) * s, (10.0F + l.fullH) * s);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static Model previewModel() {
        Model m = new Model();
        String[] names = {"\u00A7aSteve", "\u00A7bAlex", "\u00A7cNotch", "\u00A77Herobrine", "\u00A7eJeb_"};
        int[] pings = {12, 48, 130, 280, 700};
        ResourceLocation skin = DefaultPlayerSkin.getDefaultSkinLegacy();
        for (int i = 0; i < names.length; i++) {
            Row r = new Row();
            r.name = names[i];
            r.ping = pings[i];
            r.skin = skin;
            r.self = i == 0;
            r.hat = i % 2 == 1;
            r.badge = i == 1;
            m.rows.add(r);
        }
        m.headerText = "\u00A76\u00A7lMY SERVER";
        m.footerText = "\u00A77play.example.com";
        return m;
    }

    private static int clamp(int v, int mn, int mx) { return Math.max(mn, Math.min(mx, v)); }

    private static String pingText(int ping) { return ping < 0 ? "?" : ping + "ms"; }

    public static Layout layout(Model m, int availW) {
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        Layout l = new Layout();
        l.rowH = clamp(Nelianoptions.tabHudRowHeight, 9, 16);
        int maxPer = clamp(Nelianoptions.tabHudColumnRows, 10, 30);
        int n = m.rows.size();

        boolean ping = Nelianoptions.tabHudPing, pingNum = Nelianoptions.tabHudPingNumber;
        for (Row r : m.rows) {
            l.nameW = Math.max(l.nameW, fr.getStringWidth(r.name) + (r.badge ? 10 : 0));
            if (r.score != null) l.scoreW = Math.max(l.scoreW, fr.getStringWidth(r.score));
            if (ping && pingNum) l.pingW = Math.max(l.pingW, fr.getStringWidth(pingText(r.ping)));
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
                l.header = fr.listFormattedStringToWidth(m.headerText, wrap);
                for (String s : l.header) hfMax = Math.max(hfMax, fr.getStringWidth(s));
            }
            if (m.footerText != null) {
                l.footer = fr.listFormattedStringToWidth(m.footerText, wrap);
                for (String s : l.footer) hfMax = Math.max(hfMax, fr.getStringWidth(s));
            }
        }

        l.bodyW = l.cols * l.colW + (l.cols - 1) * GAP;
        l.innerW = Math.max(l.bodyW, hfMax);
        l.fullW = l.innerW + PAD * 2;
        l.headerH = l.header != null ? l.header.size() * fr.FONT_HEIGHT + 3 : 0;
        l.footerH = l.footer != null ? l.footer.size() * fr.FONT_HEIGHT + 3 : 0;
        l.bodyH = l.perCol * l.rowH;
        l.fullH = PAD + l.headerH + l.bodyH + l.footerH + PAD;
        return l;
    }

    public static void draw(Model m, Layout l, float cx, float top) {
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer fr = mc.fontRendererObj;
        boolean shadow = Nelianoptions.tabHudShadow;
        boolean rounded = Nelianoptions.tabHudRounded;
        int radius = Nelianoptions.tabHudRadius;

        int left = Math.round(cx - l.fullW / 2.0F);
        int t = Math.round(top);
        int bg = Math.round(Nelianoptions.tabHudOpacity * 2.55F) << 24;

        if (rounded && radius > 0) RenderUtil.roundedRectangle(left, t, l.fullW, l.fullH, radius, bg);
        else Gui.drawRect(left, t, left + l.fullW, t + l.fullH, bg);

        int y = t + PAD;
        if (l.header != null) {
            for (String s : l.header) {
                fr.drawString(s, left + (l.fullW - fr.getStringWidth(s)) / 2, y, 0xFFFFFFFF, shadow);
                y += fr.FONT_HEIGHT;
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
                if (rounded) RenderUtil.roundedRectangle(rx, ry, l.colW, rowHeight, Math.min(3, radius), rowBg);
                else Gui.drawRect(rx, ry, rx + l.colW, ry + rowHeight, rowBg);
            }

            int tx = rx + IN;

            if (r.badge) {
                GlStateManager.enableAlpha();
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                mc.getTextureManager().bindTexture(GuiPlayerTabOverlay.BADGE_TEX);
                Gui.drawModalRectWithCustomSizedTexture(tx, ry + textOff, 0.0F, 0.0F, 8, 8, 8.0F, 8.0F);
                tx += 10;
            }

            if (l.headW > 0) {
                GlStateManager.enableAlpha();
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                mc.getTextureManager().bindTexture(r.skin);
                Gui.drawScaledCustomSizeModalRect(tx, ry + textOff, 8.0F, 8.0F, 8, 8, 8, 8, 64.0F, 64.0F);
                if (r.hat) {
                    Gui.drawScaledCustomSizeModalRect(tx, ry + textOff, 40.0F, 8.0F, 8, 8, 8, 8, 64.0F, 64.0F);
                }
                tx += l.headW;
            }

            // getStringWidth rounds, trimStringToWidth doesn't: trimming a name that fits could drop its
            // last letter. Trim only when it really doesn't fit, and trim what is drawn (Nick Hider applied).
            String nm = r.spectator ? "\u00A7o" + r.name : r.name;
            int room = l.nameW - (r.badge ? 10 : 0);
            if (fr.getStringWidth(nm) > room) {
                nm = fr.trimStringToWidth(NickHider.apply(nm), room);
            }
            fr.drawString(nm, tx, ry + textOff, r.spectator ? 0x90FFFFFF : 0xFFFFFFFF, shadow);

            if (l.scoreW > 0 && r.score != null) {
                fr.drawString(r.score, rx + IN + l.headW + l.nameW + 6, ry + textOff, 0xFFFFFF55, shadow);
            }

            if (l.pingW > 0) {
                int px = rx + l.colW - IN - l.pingW;
                if (Nelianoptions.tabHudPingNumber) {
                    String pt = pingText(r.ping);
                    fr.drawString(pt, px + l.pingW - fr.getStringWidth(pt), ry + textOff, pingColor(r.ping), shadow);
                } else {
                    drawPingBars(px, ry + textOff, r.ping);
                }
            }
        }

        y += l.bodyH;
        if (l.footer != null) {
            y += 3;
            for (String s : l.footer) {
                fr.drawString(s, left + (l.fullW - fr.getStringWidth(s)) / 2, y, 0xFFFFFFFF, shadow);
                y += fr.FONT_HEIGHT;
            }
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static int pingColor(int ping) {
        if (ping < 0) return 0xFFAAAAAA;
        if (ping < 150) return 0xFF55FF55;
        if (ping < 300) return 0xFFFFFF55;
        if (ping < 600) return 0xFFFFAA00;
        return 0xFFFF5555;
    }

    private static void drawPingBars(int x, int y, int ping) {
        int j;
        if (ping < 0) j = 5;
        else if (ping < 150) j = 0;
        else if (ping < 300) j = 1;
        else if (ping < 600) j = 2;
        else if (ping < 1000) j = 3;
        else j = 4;
        Minecraft.getMinecraft().getTextureManager().bindTexture(Gui.icons);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        G.zLevel += 100.0F;
        G.drawTexturedModalRect(x, y, 0, 176 + j * 8, 10, 8);
        G.zLevel -= 100.0F;
    }

    public static void drawPreview(int x, int y, int w, int h) {
        Model m = previewModel();
        Layout l = layout(m, 600);
        float s = Math.min(Nelianoptions.tabHudScale, Math.min((w - 16.0F) / l.fullW, (h - 36.0F) / l.fullH));
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + w / 2.0F, y + 28.0F, 0.0F);
        GlStateManager.scale(s, s, 1.0F);
        draw(m, l, 0.0F, 0.0F);
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
package client.Nelian.mods;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;

public class ScoreboardHud {
    private static final int PAD = 3;

    public static class Layout {
        public String title;
        public List<String> names = new ArrayList<String>();
        public List<String> scores = new ArrayList<String>();
        public int width, height, titleH;
    }

    public static ScoreObjective getObjective() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) return null;
        Scoreboard sb = mc.theWorld.getScoreboard();
        ScoreObjective obj = null;
        ScorePlayerTeam team = sb.getPlayersTeam(mc.thePlayer.getName());
        if (team != null) {
            int i = team.getChatFormat().getColorIndex();
            if (i >= 0) obj = sb.getObjectiveInDisplaySlot(3 + i);
        }
        return obj != null ? obj : sb.getObjectiveInDisplaySlot(1);
    }

    public static Layout buildLayout(ScoreObjective obj, boolean allowPreview) {
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer fr = mc.fontRendererObj;
        Layout l = new Layout();

        if (obj == null) {
            if (!allowPreview) return null;
            l.title = "\u00A7e\u00A7lSCOREBOARD";
            String[] n = {"\u00A77Kills", "\u00A77Coins", "\u00A77Rank", "\u00A7bplay.example.com"};
            String[] s = {"12", "340", "3", "0"};
            for (int i = 0; i < n.length; i++) { l.names.add(n[i]); l.scores.add(s[i]); }
        } else {
            Scoreboard sb = obj.getScoreboard();
            List<Score> list = new ArrayList<Score>();
            for (Score sc : sb.getSortedScores(obj)) {
                if (sc.getPlayerName() != null && !sc.getPlayerName().startsWith("#")) list.add(sc);
            }
            if (list.size() > 15) list = new ArrayList<Score>(list.subList(list.size() - 15, list.size()));
            Collections.reverse(list);
            l.title = obj.getDisplayName();
            for (Score sc : list) {
                ScorePlayerTeam t = sb.getPlayersTeam(sc.getPlayerName());
                l.names.add(ScorePlayerTeam.formatPlayerName(t, sc.getPlayerName()));
                l.scores.add(String.valueOf(sc.getScorePoints()));
            }
        }

        boolean showTitle = Nelianoptions.scoreboardHudShowTitle;
        int max = showTitle ? fr.getStringWidth(l.title) : 0;
        for (int i = 0; i < l.names.size(); i++) {
            int w = fr.getStringWidth(l.names.get(i));
            if (Nelianoptions.scoreboardHudNumbers) w += 8 + fr.getStringWidth(l.scores.get(i));
            max = Math.max(max, w);
        }
        l.width = max + PAD * 2;
        l.titleH = showTitle ? fr.FONT_HEIGHT + PAD * 2 : 0;
        l.height = l.titleH + l.names.size() * fr.FONT_HEIGHT + PAD * 2;
        return l;
    }

    private static Layout editorLayout() { return buildLayout(getObjective(), true); }
    public static int baseWidth()  { return editorLayout().width; }
    public static int baseHeight() { return editorLayout().height; }

    public static int getX() {
        if (Nelianoptions.scoreboardHudX >= 0) return Nelianoptions.scoreboardHudX;
        ScaledResolution sr = new ScaledResolution(Minecraft.getMinecraft());
        return sr.getScaledWidth() - Math.round(baseWidth() * Nelianoptions.scoreboardHudScale) - 5;
    }

    public static int getY() {
        if (Nelianoptions.scoreboardHudY >= 0) return Nelianoptions.scoreboardHudY;
        ScaledResolution sr = new ScaledResolution(Minecraft.getMinecraft());
        return sr.getScaledHeight() / 2 - Math.round(baseHeight() * Nelianoptions.scoreboardHudScale) / 2;
    }

    public static void renderInGame() {
        if (!Nelianoptions.scoreboardHudEnabled) return;
        Layout l = buildLayout(getObjective(), false);
        if (l == null) return;
        draw(l, getX(), getY(), Nelianoptions.scoreboardHudScale);
    }

    public static void renderEditor() {
        if (!Nelianoptions.scoreboardHudEnabled) return;
        draw(editorLayout(), getX(), getY(), Nelianoptions.scoreboardHudScale);
    }

    public static void draw(Layout l, int x, int y, float scale) {
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        int fh = fr.FONT_HEIGHT;
        boolean shadow = Nelianoptions.scoreboardHudShadow;

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);

        if (Nelianoptions.scoreboardHudBackground) {
            int alpha = Math.round(Nelianoptions.scoreboardHudOpacity * 2.55F);
            int bg = alpha << 24;
            int radius = Nelianoptions.scoreboardHudRadius;
            float r = Nelianoptions.scoreboardHudRounded ? radius : 0.0F;
            int tint = client.Nelian.gui.HudGlass.glassEnabled() ? Math.round(alpha * 0.6F) << 24 | 0x101016 : bg;
            client.Nelian.gui.HudGlass.surface(0, 0, l.width, l.height, r, tint);
            if (Nelianoptions.scoreboardHudShowTitle) {
                client.Nelian.gui.HudGlass.divider(PAD, l.titleH - 1, l.width - PAD * 2);
            }
        }

        if (Nelianoptions.scoreboardHudShowTitle) {
            fr.drawString(l.title, (l.width - fr.getStringWidth(l.title)) / 2, PAD, 0xFFFFFFFF, shadow);
        }

        int numColor = 0xFF000000 | Nelianoptions.scoreboardHudNumberColor;
        for (int i = 0; i < l.names.size(); i++) {
            int ly = l.titleH + PAD + i * fh;
            fr.drawString(l.names.get(i), PAD, ly, 0xFFFFFFFF, shadow);
            if (Nelianoptions.scoreboardHudNumbers) {
                String sc = l.scores.get(i);
                fr.drawString(sc, l.width - PAD - fr.getStringWidth(sc), ly, numColor, shadow);
            }
        }

        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
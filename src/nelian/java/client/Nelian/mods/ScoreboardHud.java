package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.hud.HudGlass;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * Scoreboard HUD (mod 24), port of the 1.8.9 class: the sidebar moved, scaled and restyled
 * (title, numbers and their colour, background, rounded corners, opacity, text shadow). Drawn
 * instead of vanilla's sidebar from {@code Gui.displayScoreboardSidebar}.
 */
public final class ScoreboardHud {
    private static final int PAD = 3;

    private ScoreboardHud() { }

    public static final class Layout {
        public Component title;
        public final List<Component> names = new ArrayList<>();
        public final List<String> scores = new ArrayList<>();
        public int width, height, titleH;
    }

    public static Objective getObjective() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return null;
        Scoreboard sb = mc.level.getScoreboard();
        Objective obj = null;
        PlayerTeam team = sb.getPlayersTeam(mc.player.getScoreboardName());
        if (team != null) {
            DisplaySlot slot = DisplaySlot.teamColorToSlot(team.getColor());
            if (slot != null) obj = sb.getDisplayObjective(slot);
        }
        return obj != null ? obj : sb.getDisplayObjective(DisplaySlot.SIDEBAR);
    }

    public static Layout buildLayout(Objective obj, boolean allowPreview) {
        Font fr = Minecraft.getInstance().font;
        Layout l = new Layout();
        if (obj == null) {
            if (!allowPreview) return null;
            l.title = Component.literal("§e§lSCOREBOARD");
            String[] n = {"§7Kills", "§7Coins", "§7Rank", "§bplay.example.com"};
            String[] s = {"12", "340", "3", "0"};
            for (int i = 0; i < n.length; i++) {
                l.names.add(Component.literal(n[i]));
                l.scores.add(s[i]);
            }
        } else {
            Scoreboard sb = obj.getScoreboard();
            NumberFormat format = obj.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
            List<PlayerScoreEntry> list = new ArrayList<>();
            for (PlayerScoreEntry e : sb.listPlayerScores(obj)) if (!e.isHidden()) list.add(e);
            list.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed()
                    .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER));
            if (list.size() > 15) list = new ArrayList<>(list.subList(0, 15));
            l.title = obj.getDisplayName();
            for (PlayerScoreEntry e : list) {
                PlayerTeam t = sb.getPlayersTeam(e.owner());
                l.names.add(PlayerTeam.formatNameForTeam(t, e.ownerName()));
                l.scores.add(e.formatValue(format).getString());
            }
        }
        boolean showTitle = Nelianoptions.scoreboardHudShowTitle;
        int max = showTitle ? fr.width(l.title) : 0;
        for (int i = 0; i < l.names.size(); i++) {
            int w = fr.width(l.names.get(i));
            if (Nelianoptions.scoreboardHudNumbers && !l.scores.get(i).isEmpty()) w += 8 + fr.width(l.scores.get(i));
            max = Math.max(max, w);
        }
        l.width = max + PAD * 2;
        l.titleH = showTitle ? 9 + PAD * 2 : 0;
        l.height = l.titleH + l.names.size() * 9 + PAD * 2;
        return l;
    }

    private static Layout editorLayout() {
        return buildLayout(getObjective(), true);
    }

    public static int baseWidth() { return editorLayout().width; }
    public static int baseHeight() { return editorLayout().height; }

    /** Places the scoreboard (top-left) and remembers its current size. */
    public static void setPos(int x, int y) {
        Nelianoptions.scoreboardHudX = x;
        Nelianoptions.scoreboardHudY = y;
        Layout l = editorLayout();
        Nelianoptions.scoreboardHudBoxW = l.width;
        Nelianoptions.scoreboardHudBoxH = l.height;
    }

    /**
     * The scoreboard's size changes with the server (lines, title, names). The saved position is
     * the top-left of the box at the size it had when placed; the box keeps the edge it was
     * nearest to (right / centre / left third of the screen, same vertically) and stays on screen.
     * Same as 1.8.9's ScoreboardHud.
     */
    private static int anchored(int saved, int savedSize, int size, int screen) {
        if (savedSize <= 0) savedSize = size;
        int pos;
        int centre = saved + savedSize / 2;
        if (centre > screen * 2 / 3) pos = saved + savedSize - size;
        else if (centre > screen / 3) pos = saved + (savedSize - size) / 2;
        else pos = saved;
        return Math.max(0, Math.min(pos, screen - size));
    }

    public static int getX() { return getX(baseWidth()); }

    private static int getX(int width) {
        int screen = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        float s = Nelianoptions.scoreboardHudScale;
        int w = Math.round(width * s);
        if (Nelianoptions.scoreboardHudX < 0) return screen - w - 5;
        // older saves have no size: take the first one seen as the size it was placed at
        if (Nelianoptions.scoreboardHudBoxW <= 0) Nelianoptions.scoreboardHudBoxW = width;
        return anchored(Nelianoptions.scoreboardHudX, Math.round(Nelianoptions.scoreboardHudBoxW * s), w, screen);
    }

    public static int getY() { return getY(baseHeight()); }

    private static int getY(int height) {
        int screen = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        float s = Nelianoptions.scoreboardHudScale;
        int h = Math.round(height * s);
        if (Nelianoptions.scoreboardHudY < 0) return screen / 2 - h / 2;
        if (Nelianoptions.scoreboardHudBoxH <= 0) Nelianoptions.scoreboardHudBoxH = height;
        return anchored(Nelianoptions.scoreboardHudY, Math.round(Nelianoptions.scoreboardHudBoxH * s), h, screen);
    }

    /** From {@code Gui.displayScoreboardSidebar}. Returns true when the mod drew the sidebar. */
    public static boolean renderInGame(GuiGraphics g, Objective objective) {
        if (!Nelianoptions.scoreboardHudEnabled) return false;
        Layout l = buildLayout(objective, false);
        if (l != null) draw(g, l, getX(l.width), getY(l.height), Nelianoptions.scoreboardHudScale);
        return true;
    }

    /** HUD editor preview (sample content when there is no sidebar). */
    public static void renderEditor(GuiGraphics g) {
        draw(g, editorLayout(), getX(), getY(), Nelianoptions.scoreboardHudScale);
    }

    public static void draw(GuiGraphics g, Layout l, int x, int y, float scale) {
        Font fr = Minecraft.getInstance().font;
        boolean shadow = Nelianoptions.scoreboardHudShadow;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        if (Nelianoptions.scoreboardHudBackground) {
            int alpha = Math.round(Nelianoptions.scoreboardHudOpacity * 2.55F);
            float r = Nelianoptions.scoreboardHudRounded ? Nelianoptions.scoreboardHudRadius : 0.0F;
            int tint = HudGlass.glassEnabled() ? Math.round(alpha * 0.6F) << 24 | 0x101016 : alpha << 24;
            HudGlass.surface(g, 0, 0, l.width, l.height, r, tint);
            if (Nelianoptions.scoreboardHudShowTitle) g.fill(PAD, l.titleH - 1, l.width - PAD, l.titleH, 0x1AFFFFFF);
        }
        if (Nelianoptions.scoreboardHudShowTitle) {
            g.drawString(fr, l.title, (l.width - fr.width(l.title)) / 2, PAD, 0xFFFFFFFF, shadow);
        }
        int numColor = 0xFF000000 | Nelianoptions.scoreboardHudNumberColor;
        for (int i = 0; i < l.names.size(); i++) {
            int ly = l.titleH + PAD + i * 9;
            g.drawString(fr, l.names.get(i), PAD, ly, 0xFFFFFFFF, shadow);
            if (Nelianoptions.scoreboardHudNumbers) {
                String sc = l.scores.get(i);
                g.drawString(fr, sc, l.width - PAD - fr.width(sc), ly, numColor, shadow);
            }
        }
        g.pose().popMatrix();
    }
}

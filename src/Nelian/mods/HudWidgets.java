package client.Nelian.mods;

import java.util.Collection;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import javax.imageio.ImageIO;
import net.minecraft.client.multiplayer.ServerData;
import java.util.List;

import client.Nelian.Nelianoptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumChatFormatting;
import client.Nelian.gui.HudGlass;
import client.Nelian.gui.HudFade;
import client.Nelian.gui.NelianHudEditor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
public final class HudWidgets {
    private static final Minecraft MC = Minecraft.getMinecraft();
    private static ResourceLocation defaultPackIcon;
    private HudWidgets() {}
    private static ResourceLocation thumbLoc;
    private static int thumbVersion = Integer.MIN_VALUE;
    private static String lastTrackTitle = "", lastTrackArtist = "";
    private static long marqueeStart = 0L;
    private static long basePosMs = -1L, basePosAt = 0L, lastReportedPos = -1L;
    private static boolean wasPaused = false;
    private static final ResourceLocation UNKNOWN_SERVER = new ResourceLocation("textures/misc/unknown_server.png");
    private static ResourceLocation serverIconLoc;
    private static String serverIconKey = "";
    private static String serverIconRaw, serverIconIp;
    private static boolean serverIconChecked;
    private static final Item[] RES_ITEMS = {Items.diamond, Items.emerald, Items.gold_ingot, Items.iron_ingot};
    private static final String[] RES_LABELS = {"Dia", "Em", "Gold", "Iron"};
    private static final ItemStack[] RES_STACKS = new ItemStack[RES_ITEMS.length];
    private static final int[] RES_COUNTS = new int[RES_ITEMS.length];
    private static final String[] POTION_LEVELS = new String[11];
    private static String potionLevelLang;

    /** m:ss without String.format (the HUD draws this every frame). */
    static String clock(int seconds) {
        int s = seconds % 60;
        return (seconds / 60) + (s < 10 ? ":0" : ":") + s;
    }

    private static ItemStack resStack(int i) {
        ItemStack st = RES_STACKS[i];
        if (st == null) RES_STACKS[i] = st = new ItemStack(RES_ITEMS[i]);
        return st;
    }

    /** "II", "III"...: I18n.format runs String.format, so the names are cached per language. */
    private static String potionLevel(int level) {
        String lang = MC.gameSettings.language;
        if (lang == null ? potionLevelLang != null : !lang.equals(potionLevelLang)) {
            potionLevelLang = lang;
            java.util.Arrays.fill(POTION_LEVELS, null);
        }
        if (level < 0 || level >= POTION_LEVELS.length) {
            return net.minecraft.client.resources.I18n.format("enchantment.level." + level);
        }
        String s = POTION_LEVELS[level];
        if (s == null) POTION_LEVELS[level] = s = net.minecraft.client.resources.I18n.format("enchantment.level." + level);
        return s;
    }

    private static boolean containsIgnoreCase(String s, String part) {
        int n = part.length();
        for (int i = 0, end = s.length() - n; i <= end; i++) {
            if (s.regionMatches(true, i, part, 0, n)) return true;
        }
        return false;
    }
    public static final int POTION_W = 90, ARMOR_W = 92, ARMOR_H = 38, RES_W = 116, RES_H = 58;
    public static final int MEDIA_W = 190, MEDIA_H = 50, SERVER_W = 170, SERVER_H = 36, PACK_W = 170, PACK_H = 36;
    public static final int FRAME_W = FrameStats.GRAPH + 10, FRAME_H = 58;

    private static final int POTION_ROW = 20;
    private static final net.minecraft.util.ResourceLocation POTION_ICONS = new net.minecraft.util.ResourceLocation("textures/gui/container/inventory.png");

    public static int potionHeight() {
        int n = MC.thePlayer == null ? 0 : MC.thePlayer.getActivePotionEffects().size();
        return n == 0 ? 26 : 16 + n * POTION_ROW;
    }
    public static void render() {
        if (MC.thePlayer == null || MC.gameSettings.showDebugInfo) return;
        // HudFade hides a widget (with a short fade) while the tab list covers it.
        if (Nelianoptions.potionHudEnabled && HudFade.begin(HudFade.POTIONS)) { renderPotions(); HudFade.end(); }
        if (Nelianoptions.armorHudEnabled && HudFade.begin(HudFade.ARMOR)) { renderArmor(); HudFade.end(); }
        if (Nelianoptions.resourcesHudEnabled && HudFade.begin(HudFade.RESOURCES)) { renderResources(); HudFade.end(); }
        if (Nelianoptions.mediaHudEnabled) {
            MediaSessionBridge.startIfNeeded();
            if (HudFade.begin(HudFade.MEDIA)) { renderMedia(); HudFade.end(); }
        }
        if (Nelianoptions.serverIpHudEnabled && HudFade.begin(HudFade.SERVER)) { renderServer(); HudFade.end(); }
        if (Nelianoptions.texturePackHudEnabled && HudFade.begin(HudFade.PACK)) { renderPack(); HudFade.end(); }
        if (Nelianoptions.frameGraphEnabled && HudFade.begin(HudFade.FRAMES)) { renderFrameGraph(); HudFade.end(); }
        // The HUD editor draws its own CPS preview with the editor's counter.
        if (Nelianoptions.cpsEnabled && !(MC.currentScreen instanceof NelianHudEditor)
                && HudFade.begin(HudFade.CPS)) { CpsRenderer.renderCPS(); HudFade.end(); }
    }

    private static void panel(int x, int y, int w, int h, String title) {
        HudGlass.surface(x, y, w, h);
        HudGlass.title(title, x + 5, y + 4);
    }

    private static void t(String text, float x, float y, int color) {
        MC.fontRendererObj.drawString(text, x, y, color, false);
    }

    private static void begin(int x, int y, float scale) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
    }

    private static void end() { GlStateManager.popMatrix(); }

    private static void renderPotions() {
        Collection effects = MC.thePlayer.getActivePotionEffects();
        if (effects.isEmpty() && !(MC.currentScreen instanceof NelianHudEditor)) return;
        int x = Nelianoptions.potionHudX, y = Nelianoptions.potionHudY;
        int width = POTION_W;
        begin(x, y, Nelianoptions.potionHudScale);
        panel(0, 0, width, potionHeight(), "Effects");
        if (effects.isEmpty()) {
            t("No active effects", 5, 15, HudGlass.TEXT_FAINT);
            end();
            return;
        }
        int i = 0;
        for (Object object : effects) {
            PotionEffect effect = (PotionEffect)object;
            Potion potion = Potion.potionTypes[effect.getPotionID()];
            if (potion == null) continue;
            int ry = 15 + i * POTION_ROW;
            // vanilla status icon (18x18) instead of the effect's name
            if (potion.hasStatusIcon()) {
                int idx = potion.getStatusIconIndex();
                GlStateManager.enableBlend();
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                MC.getTextureManager().bindTexture(POTION_ICONS);
                net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(4, ry, idx % 8 * 18, 198 + idx / 8 * 18, 18, 18, 256.0F, 256.0F);
            } else {
                HudGlass.dot(13.0F, ry + 9.0F, 3.0F, potion.isBadEffect() ? HudGlass.BAD : HudGlass.GOOD);
            }
            int seconds = effect.getDuration() / 20;
            String time = effect.getIsPotionDurationMax() ? "**:**" : clock(seconds);
            t(time, 26, ry + 5, HudGlass.TEXT);
            if (effect.getAmplifier() > 0) {
                String level = potionLevel(effect.getAmplifier() + 1);
                t(level, width - MC.fontRendererObj.getStringWidth(level) - 5, ry + 5, potion.isBadEffect() ? HudGlass.BAD : HudGlass.TEXT_DIM);
            }
            i++;
        }
        end();
    }

    private static void renderArmor() {
        int x = Nelianoptions.armorHudX, y = Nelianoptions.armorHudY;
        begin(x, y, Nelianoptions.armorHudScale);
        panel(0, 0, ARMOR_W, ARMOR_H, "Armor");
        RenderHelper.enableGUIStandardItemLighting();
        for (int slot = 3; slot >= 0; slot--) {
            ItemStack stack = MC.thePlayer.inventory.armorItemInSlot(slot);
            int ix = 4 + (3 - slot) * 21;
            if (stack != null) {
                MC.getRenderItem().renderItemAndEffectIntoGUI(stack, ix, 15);
                if (stack.isItemStackDamageable()) {
                    int left = stack.getMaxDamage() - stack.getItemDamage();
                    int pct = Math.max(0, left * 100 / stack.getMaxDamage());
                    t(pct + "%", ix, 29, HudGlass.levelColor(pct / 100.0F));
                }
            }
        }
        RenderHelper.disableStandardItemLighting();
        end();
    }

    private static void renderResources() {
        int x = Nelianoptions.resourcesHudX, y = Nelianoptions.resourcesHudY;
        begin(x, y, Nelianoptions.resourcesHudScale);
        panel(0, 0, RES_W, RES_H, "Resources");
        int[] counts = RES_COUNTS;
        java.util.Arrays.fill(counts, 0);
        for (ItemStack stack : MC.thePlayer.inventory.mainInventory) {
            if (stack == null) continue;
            Item item = stack.getItem();
            for (int i = 0; i < RES_ITEMS.length; i++) {
                if (item == RES_ITEMS[i]) { counts[i] += stack.stackSize; break; }
            }
        }
        for (int i = 0; i < RES_ITEMS.length; i++) {
            int count = counts[i];
            int col = i % 2, row = i / 2;
            int px = 5 + col * 56, py = 17 + row * 20;
            MC.getRenderItem().renderItemAndEffectIntoGUI(resStack(i), px, py);
            String num = String.valueOf(count);
            t(num, px + 19, py + 4, count > 0 ? HudGlass.TEXT : HudGlass.TEXT_FAINT);
            t(RES_LABELS[i], px + 19 + MC.fontRendererObj.getStringWidth(num) + 3, py + 4, HudGlass.TEXT_FAINT);
        }
        end();
    }

    private static void renderMedia() {
        String title = MediaSessionBridge.getTitle();
        String artist = MediaSessionBridge.getArtist();
        String app = MediaSessionBridge.getApplication();
        String status = MediaSessionBridge.getPlayback();
        boolean fromBridge = title != null && title.length() > 0;
        if (!fromBridge) {
            title = GuiIngame.getNelianMediaTrack();
            artist = "Minecraft record";
            app = title == null || title.length() == 0 ? "Media" : "Minecraft";
        }
        if (title == null || title.length() == 0) title = "No track detected";
        if (artist == null) artist = "";
        boolean spotify = app != null && containsIgnoreCase(app, "spotify");
        String heading = spotify ? "Spotify" : (app == null || app.length() == 0 ? "Media Player" : "Windows Media");
        boolean paused = "Paused".equalsIgnoreCase(status);
        if (paused) heading += " (Paused)";

        long duration = fromBridge ? MediaSessionBridge.getDurationMs() : 0L;
        boolean hasTime = duration > 0L;
        long position = hasTime ? currentPosition(paused, duration) : 0L;

        if (!title.equals(lastTrackTitle) || !artist.equals(lastTrackArtist)) {
            lastTrackTitle = title;
            lastTrackArtist = artist;
            marqueeStart = System.currentTimeMillis();
            basePosMs = -1L;
        }

        int x = Nelianoptions.mediaHudX, y = Nelianoptions.mediaHudY;
        float sc = Nelianoptions.mediaHudScale;
        begin(x, y, sc);
        panel(0, 0, MEDIA_W, MEDIA_H, heading);
        if (hasTime) {
            String timeText = formatTime(position) + " / " + formatTime(duration);
            t(timeText, 190 - MC.fontRendererObj.getStringWidth(timeText) - 5, 4, HudGlass.TEXT_FAINT);
        }
        drawCover(fromBridge ? getThumb() : null);
        marquee(title, 36, 17, 149, HudGlass.TEXT, x, y, sc);
        if (artist.length() > 0) marquee(artist, 36, 29, 149, HudGlass.TEXT_DIM, x, y, sc);
        if (hasTime) HudGlass.bar(5, 44, 180, 2, position / (float) duration, HudGlass.ACCENT);
        end();
    }

    private static long currentPosition(boolean paused, long duration) {
        long now = System.currentTimeMillis();
        long reported = MediaSessionBridge.getPositionMs();
        if (basePosMs < 0L || reported != lastReportedPos) {
            lastReportedPos = reported;
            basePosMs = reported;
            basePosAt = now;
        }
        if (paused != wasPaused) {
            if (paused) basePosMs += now - basePosAt;
            basePosAt = now;
            wasPaused = paused;
        }
        long pos = paused ? basePosMs : basePosMs + (now - basePosAt);
        return Math.max(0L, Math.min(duration, pos));
    }

    private static String formatTime(long ms) {
        return clock((int) Math.min(Integer.MAX_VALUE, Math.max(0L, ms / 1000L)));
    }

    private static ResourceLocation getThumb() {
        int v = MediaSessionBridge.getThumbnailVersion();
        if (v != thumbVersion) {
            thumbVersion = v;
            if (thumbLoc != null) {
                MC.getTextureManager().deleteTexture(thumbLoc);
                thumbLoc = null;
            }
            BufferedImage img = MediaSessionBridge.getThumbnail();
            if (img != null) {
                try {
                    BufferedImage scaled = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = scaled.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(img, 0, 0, 64, 64, null);
                    g.dispose();
                    thumbLoc = MC.getTextureManager().getDynamicTextureLocation("nelian_media_thumb", new DynamicTexture(scaled));
                } catch (Exception ignored) {
                    thumbLoc = null;
                }
            }
        }
        return thumbLoc;
    }

    private static void drawCover(ResourceLocation thumb) {
        if (thumb != null) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            MC.getTextureManager().bindTexture(thumb);
            Gui.drawModalRectWithCustomSizedTexture(5, 15, 0, 0, 26, 26, 26, 26);
        } else {
            client.Nelian.Render.ShaderRect.draw(5, 15, 26, 26, 4, 4, 0x33FFFFFF, 0x22FFFFFF, 0, 0.0F, 0.0F);
            GlStateManager.enableTexture2D();
            t("\u266A", 15, 24, HudGlass.TEXT_DIM);
        }
    }

    private static void marquee(String text, int lx, int ly, int w, int color, int hx, int hy, float hs) {
        FontRenderer fr = MC.fontRendererObj;
        int tw = fr.getStringWidth(text);
        if (tw <= w) {
            t(text, lx, ly, color);
            return;
        }
        int cycle = tw + 30;
        float speed = 28.0F;
        long pause = 1500L;
        long scrollMs = (long) (cycle / speed * 1000.0F);
        long m = (System.currentTimeMillis() - marqueeStart) % (pause + scrollMs);
        float off = m < pause ? 0.0F : (m - pause) / 1000.0F * speed;
        int sf = new ScaledResolution(MC).getScaleFactor();
        int sx = Math.round((hx + lx * hs) * sf);
        int sy = MC.displayHeight - Math.round((hy + (ly + fr.FONT_HEIGHT + 1) * hs) * sf);
        int sw = Math.round(w * hs * sf);
        int sh = Math.round((fr.FONT_HEIGHT + 2) * hs * sf);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(sx, sy, sw, sh);
        t(text, lx - off, ly, color);
        t(text, lx - off + cycle, ly, color);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    private static void renderFrameGraph() {
        FrameStats.refresh();
        begin(Nelianoptions.frameGraphX, Nelianoptions.frameGraphY, Nelianoptions.frameGraphScale);
        panel(0, 0, FRAME_W, FRAME_H, "Frame Time");
        FontRenderer fr = MC.fontRendererObj;
        String avg = FrameStats.averageText();
        t(avg, FRAME_W - 5 - fr.getStringWidth(avg), 4, HudGlass.TEXT);
        t(FrameStats.lowText(), 5, 16, HudGlass.TEXT_DIM);
        String max = FrameStats.maxText();
        t(max, FRAME_W - 5 - fr.getStringWidth(max), 16, HudGlass.TEXT_DIM);

        // bars, newest on the right; one batch for the whole graph
        int gx = 5, gy = 28, gh = FRAME_H - gy - 5;
        float scale = FrameStats.scaleMs();
        int n = Math.min(FrameStats.GRAPH, FrameStats.count());
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
        quad(wr, gx, gy + gh, gx + FrameStats.GRAPH, gy + gh - 1, 0x30FFFFFF);       // baseline
        float avgY = gy + gh - Math.min(1.0F, FrameStats.averageMs() / scale) * gh;
        quad(wr, gx, avgY, gx + FrameStats.GRAPH, avgY + 0.5F, 0x40FFFFFF);          // average
        for (int i = 0; i < n; i++) {
            float ms = FrameStats.frame(i);
            float bh = Math.max(1.0F, Math.min(1.0F, ms / scale) * gh);
            float x = gx + FrameStats.GRAPH - 1 - i;
            quad(wr, x, gy + gh - bh, x + 1, gy + gh, FrameStats.isSpike(ms) ? HudGlass.BAD : 0xA0B4B6C0);
        }
        tess.draw();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        end();
    }

    private static void quad(WorldRenderer wr, float x0, float y0, float x1, float y1, int argb) {
        int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        wr.pos(x0, y1, 0.0D).color(r, g, b, a).endVertex();
        wr.pos(x1, y1, 0.0D).color(r, g, b, a).endVertex();
        wr.pos(x1, y0, 0.0D).color(r, g, b, a).endVertex();
        wr.pos(x0, y0, 0.0D).color(r, g, b, a).endVertex();
    }

    private static void renderServer() {
        ServerData data = MC.isSingleplayer() ? null : MC.getCurrentServerData();
        String server = MC.isSingleplayer() ? "Singleplayer" : data == null ? "Unknown" : data.serverIP;
        server = MC.fontRendererObj.trimStringToWidth(server, 140);
        ResourceLocation icon = getServerIcon(data);
        int x = Nelianoptions.serverIpHudX, y = Nelianoptions.serverIpHudY;
        begin(x, y, Nelianoptions.serverIpHudScale);
        panel(0, 0, SERVER_W, SERVER_H, "Server");
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        MC.getTextureManager().bindTexture(icon != null ? icon : UNKNOWN_SERVER);
        Gui.drawModalRectWithCustomSizedTexture(5, 16, 0, 0, 16, 16, 16, 16);
        t(server, 25, 20, HudGlass.TEXT);
        end();
    }

    private static ResourceLocation getServerIcon(ServerData data) {
        String icon = data == null ? null : data.getBase64EncodedIconData();
        // Same icon string and address as last frame: nothing to do (no key string built per frame).
        String ip = data == null ? null : data.serverIP;
        if (icon == serverIconRaw && ip == serverIconIp && serverIconChecked) return serverIconLoc;
        serverIconRaw = icon;
        serverIconIp = ip;
        serverIconChecked = true;
        String key = icon == null || icon.length() == 0 ? "" : data.serverIP + "|" + icon.hashCode();
        if (!key.equals(serverIconKey)) {
            serverIconKey = key;
            if (serverIconLoc != null) {
                MC.getTextureManager().deleteTexture(serverIconLoc);
                serverIconLoc = null;
            }
            if (key.length() > 0) {
                try {
                    BufferedImage img = ImageIO.read(new ByteArrayInputStream(Base64.getMimeDecoder().decode(icon)));
                    if (img != null) {
                        BufferedImage scaled = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
                        Graphics2D g = scaled.createGraphics();
                        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                        g.drawImage(img, 0, 0, 32, 32, null);
                        g.dispose();
                        serverIconLoc = MC.getTextureManager().getDynamicTextureLocation("nelian_server_icon", new DynamicTexture(scaled));
                    }
                } catch (Exception ignored) {
                    serverIconLoc = null;
                }
            }
        }
        return serverIconLoc;
    }
    private static void renderPack() {
        String name = "Default";
        List<net.minecraft.client.resources.ResourcePackRepository.Entry> activePacks = MC.getResourcePackRepository().getRepositoryEntries();
        net.minecraft.client.resources.ResourcePackRepository.Entry active = activePacks == null || activePacks.isEmpty() ? null : activePacks.get(0);
        if (active != null) name = active.getResourcePackName();
        name = MC.fontRendererObj.trimStringToWidth(name, 135);
        int x = Nelianoptions.texturePackHudX, y = Nelianoptions.texturePackHudY;
        begin(x, y, Nelianoptions.texturePackHudScale);
        panel(0, 0, PACK_W, PACK_H, "Texture Pack");
        ResourceLocation icon = null;
        if (active != null) {
            active.bindTexturePackIcon(MC.getTextureManager());
            
            Gui.drawModalRectWithCustomSizedTexture(5, 16, 0, 0, 16, 16, 16, 16);
        } else {
            try {
                if (defaultPackIcon == null) defaultPackIcon = MC.getTextureManager().getDynamicTextureLocation("nelian_default_pack_icon", new DynamicTexture(MC.getResourcePackRepository().rprDefaultResourcePack.getPackImage()));
                icon = defaultPackIcon;
            } catch (Exception ignored) { }
            if (icon != null) {
                MC.getTextureManager().bindTexture(icon);
                Gui.drawModalRectWithCustomSizedTexture(5, 16, 0, 0, 16, 16, 16, 16);
            }
        }
        t(name, 25, 20, HudGlass.TEXT);
        end();
    }
}

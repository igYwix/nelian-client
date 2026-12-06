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
public final class HudWidgets {
    private static final Minecraft MC = Minecraft.getMinecraft();
    private static ResourceLocation defaultPackIcon;
    private HudWidgets() {}
    private static ResourceLocation thumbLoc;
    private static int thumbVersion = Integer.MIN_VALUE;
    private static String lastTrackKey = "";
    private static long marqueeStart = 0L;
    private static long basePosMs = -1L, basePosAt = 0L, lastReportedPos = -1L;
    private static boolean wasPaused = false;
    private static final ResourceLocation UNKNOWN_SERVER = new ResourceLocation("textures/misc/unknown_server.png");
    private static ResourceLocation serverIconLoc;
    private static String serverIconKey = "";
    public static final int POTION_W = 90, ARMOR_W = 92, ARMOR_H = 38, RES_W = 116, RES_H = 58;
    public static final int MEDIA_W = 190, MEDIA_H = 50, SERVER_W = 170, SERVER_H = 36, PACK_W = 170, PACK_H = 36;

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
            String time = effect.getIsPotionDurationMax() ? "**:**" : seconds / 60 + ":" + String.format("%02d", seconds % 60);
            t(time, 26, ry + 5, HudGlass.TEXT);
            if (effect.getAmplifier() > 0) {
                String level = net.minecraft.client.resources.I18n.format("enchantment.level." + (effect.getAmplifier() + 1));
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
        Item[] items = {Items.diamond, Items.emerald, Items.gold_ingot, Items.iron_ingot};
        String[] labels = {"Dia", "Em", "Gold", "Iron"};
        for (int i = 0; i < items.length; i++) {
            int count = 0;
            for (ItemStack stack : MC.thePlayer.inventory.mainInventory) {
                if (stack != null && stack.getItem() == items[i]) count += stack.stackSize;
            }
            int col = i % 2, row = i / 2;
            int px = 5 + col * 56, py = 17 + row * 20;
            MC.getRenderItem().renderItemAndEffectIntoGUI(new ItemStack(items[i]), px, py);
            String num = String.valueOf(count);
            t(num, px + 19, py + 4, count > 0 ? HudGlass.TEXT : HudGlass.TEXT_FAINT);
            t(labels[i], px + 19 + MC.fontRendererObj.getStringWidth(num) + 3, py + 4, HudGlass.TEXT_FAINT);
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
        boolean spotify = app != null && app.toLowerCase().contains("spotify");
        String heading = spotify ? "Spotify" : (app == null || app.length() == 0 ? "Media Player" : "Windows Media");
        boolean paused = "Paused".equalsIgnoreCase(status);
        if (paused) heading += " (Paused)";

        long duration = fromBridge ? MediaSessionBridge.getDurationMs() : 0L;
        boolean hasTime = duration > 0L;
        long position = hasTime ? currentPosition(paused, duration) : 0L;

        String key = title + "|" + artist;
        if (!key.equals(lastTrackKey)) {
            lastTrackKey = key;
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
        long s = Math.max(0L, ms / 1000L);
        return (s / 60L) + ":" + String.format("%02d", s % 60L);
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

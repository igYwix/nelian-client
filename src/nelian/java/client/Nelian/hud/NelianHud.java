package client.Nelian.hud;

import client.Nelian.NelianClient;
import client.Nelian.Nelianoptions;
import client.Nelian.gui.Draw;
import client.Nelian.gui.LegacyMods;
import client.Nelian.mods.MediaSessionBridge;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Nelian's HUD widgets for 1.21, drawn exactly like the 1.8.9 {@code HudWidgets} / {@code HudGlass}
 * (same sizes, titles and colours, same option fields for position and scale). Called at the end of
 * {@code Gui.render}; hidden by F1 and the F3 screen.
 */
public final class NelianHud {
    public static final int POTION_W = 125, ARMOR_W = 92, ARMOR_H = 38, RES_W = 116, RES_H = 58;
    public static final int MEDIA_W = 190, MEDIA_H = 50, SERVER_W = 170, SERVER_H = 36, PACK_W = 170, PACK_H = 36;
    public static final int FRAME_W = client.Nelian.mods.FrameStats.GRAPH + 10, FRAME_H = 58;
    private static final Identifier UNKNOWN_SERVER = Identifier.withDefaultNamespace("textures/misc/unknown_server.png");

    /** Same order as the 1.8.9 HudLayout / HudFade indexes. */
    public static final List<HudElement> ELEMENTS = new ArrayList<>();

    private static float wA, aA, sA, dA, spaceA, lmbA, rmbA;
    private static boolean hitboxesApplied;
    private static String recordTrack = "";
    private static long recordAt;

    private NelianHud() { }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.debugEntries.isOverlayVisible()) return;
        if (mc.screen instanceof NelianHudEditor) return; // the editor draws its own copy
        if (Nelianoptions.mediaHudEnabled) MediaSessionBridge.startIfNeeded();
        renderAll(g, false);
    }

    /** Draws every enabled widget. preview: HUD editor (empty widgets show their empty state). */
    public static void renderAll(GuiGraphics g, boolean preview) {
        for (HudElement e : ELEMENTS) {
            if (!e.enabled() || (!preview && !e.hasContent())) continue;
            float s = e.scale();
            // fade out under the open tab list (1.8.9 HudFade); not in the editor
            if (!preview && HudFade.begin(e, e.x(), e.y(), e.width(false) * s, e.height(false) * s) <= 0.001F) {
                HudFade.end();
                continue;
            }
            g.pose().pushMatrix();
            g.pose().translate(e.x(), e.y());
            if (s != 1.0F) g.pose().scale(s, s);
            e.draw(g, preview);
            g.pose().popMatrix();
            HudFade.end();
        }
    }

    /** From {@code Gui.setNowPlaying}: a music disc started. */
    public static void recordPlaying(String track) {
        recordTrack = track == null ? "" : track;
        recordAt = System.currentTimeMillis();
    }

    public static void tick(Minecraft mc) {
        if (!hitboxesApplied && mc.level != null) {
            hitboxesApplied = true;
            if (Nelianoptions.hitboxesEnabled) LegacyMods.applyHitboxes(true);
            if (mc.options.rawMouseInput().get() != Nelianoptions.rawInputEnabled) LegacyMods.applyRawInput(Nelianoptions.rawInputEnabled);
        }
        float speed = Math.max(0.05F, Math.min(1.0F, Nelianoptions.keystrokesAnimationSpeed * 2.5F));
        // the keystrokes settings page previews the widget: key mappings do not see input there
        boolean raw = mc.screen instanceof client.Nelian.gui.GuiKeystrokesSettings;
        wA = anim(wA, raw ? rawKey(mc, GLFW.GLFW_KEY_W) : mc.options.keyUp.isDown(), speed);
        aA = anim(aA, raw ? rawKey(mc, GLFW.GLFW_KEY_A) : mc.options.keyLeft.isDown(), speed);
        sA = anim(sA, raw ? rawKey(mc, GLFW.GLFW_KEY_S) : mc.options.keyDown.isDown(), speed);
        dA = anim(dA, raw ? rawKey(mc, GLFW.GLFW_KEY_D) : mc.options.keyRight.isDown(), speed);
        spaceA = anim(spaceA, raw ? rawKey(mc, GLFW.GLFW_KEY_SPACE) : mc.options.keyJump.isDown(), speed);
        lmbA = anim(lmbA, raw ? rawMouse(mc, GLFW.GLFW_MOUSE_BUTTON_LEFT) : mc.options.keyAttack.isDown(), speed);
        rmbA = anim(rmbA, raw ? rawMouse(mc, GLFW.GLFW_MOUSE_BUTTON_RIGHT) : mc.options.keyUse.isDown(), speed);
    }

    private static boolean rawKey(Minecraft mc, int key) {
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow(), key);
    }

    private static boolean rawMouse(Minecraft mc, int button) {
        return GLFW.glfwGetMouseButton(mc.getWindow().handle(), button) == GLFW.GLFW_PRESS;
    }

    private static float anim(float v, boolean on, float speed) {
        float t = on ? 1.0F : 0.0F;
        v += (t - v) * speed;
        return Math.abs(t - v) < 0.01F ? t : v;
    }

    private static void panel(GuiGraphics g, int w, int h, String title) {
        HudGlass.surface(g, 0, 0, w, h);
        HudGlass.title(g, title, 5, 4);
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    /** m:ss without String.format (drawn every frame). */
    static String clock(int seconds) {
        int s = seconds % 60;
        return (seconds / 60) + (s < 10 ? ":0" : ":") + s;
    }

    /** Frame Time Graph: frame times (newest on the right), average FPS, 1% low and the slowest frame. */
    private static void frameGraph(GuiGraphics g) {
        client.Nelian.mods.FrameStats.refresh();
        panel(g, FRAME_W, FRAME_H, "Frame Time");
        String avg = client.Nelian.mods.FrameStats.averageText();
        HudGlass.text(g, avg, FRAME_W - 5 - Draw.width(avg), 4, HudGlass.TEXT);
        HudGlass.text(g, client.Nelian.mods.FrameStats.lowText(), 5, 16, HudGlass.TEXT_DIM);
        String max = client.Nelian.mods.FrameStats.maxText();
        HudGlass.text(g, max, FRAME_W - 5 - Draw.width(max), 16, HudGlass.TEXT_DIM);
        int gx = 5, gy = 28, gh = FRAME_H - gy - 5, gw = client.Nelian.mods.FrameStats.GRAPH;
        float scale = client.Nelian.mods.FrameStats.scaleMs();
        g.fill(gx, gy + gh - 1, gx + gw, gy + gh, Draw.fade(0x30FFFFFF));
        int avgY = gy + gh - Math.round(Math.min(1.0F, client.Nelian.mods.FrameStats.averageMs() / scale) * gh);
        g.fill(gx, avgY, gx + gw, avgY + 1, Draw.fade(0x28FFFFFF));
        int n = Math.min(gw, client.Nelian.mods.FrameStats.count());
        int bar = Draw.fade(0xA0B4B6C0), spike = Draw.fade(HudGlass.BAD);
        for (int i = 0; i < n; i++) {
            float ms = client.Nelian.mods.FrameStats.frame(i);
            int bh = Math.max(1, Math.round(Math.min(1.0F, ms / scale) * gh));
            int x = gx + gw - 1 - i;
            g.fill(x, gy + gh - bh, x + 1, gy + gh, client.Nelian.mods.FrameStats.isSpike(ms) ? spike : bar);
        }
    }

    // ------------------------------------------------------------------ widgets

    static {
        ELEMENTS.add(new HudElement("FPS") {
            public boolean enabled() { return Nelianoptions.fpsEnabled; }
            public int x() { return Nelianoptions.fpsX; }
            public int y() { return Nelianoptions.fpsY; }
            public void setPosition(int x, int y) { Nelianoptions.fpsX = x; Nelianoptions.fpsY = y; }
            public float scale() { return Nelianoptions.fpsScale; }
            public void setScale(float s) { Nelianoptions.fpsScale = s; }
            public int width(boolean p) { return HudGlass.pillWidth(mc().getFps() + " FPS"); }
            public int height(boolean p) { return HudGlass.PILL_H; }
            public void draw(GuiGraphics g, boolean p) {
                String num = String.valueOf(mc().getFps());
                HudGlass.surface(g, 0, 0, width(p), HudGlass.PILL_H);
                int tx = HudGlass.PILL_PAD_X;
                tx += HudGlass.text(g, num, tx, 4, HudGlass.TEXT);
                HudGlass.text(g, " FPS", tx, 4, HudGlass.TEXT_DIM);
            }
        });

        ELEMENTS.add(new HudElement("CPS") {
            public boolean enabled() { return Nelianoptions.cpsEnabled; }
            public int x() { return Nelianoptions.cpsX; }
            public int y() { return Nelianoptions.cpsY; }
            public void setPosition(int x, int y) { Nelianoptions.cpsX = x; Nelianoptions.cpsY = y; }
            public float scale() { return Nelianoptions.cpsScale; }
            public void setScale(float s) { Nelianoptions.cpsScale = s; }
            public int width(boolean p) {
                return HudGlass.pillWidth(NelianClient.CPS.getLeftCPS() + " | " + NelianClient.CPS.getRightCPS() + " CPS");
            }
            public int height(boolean p) { return HudGlass.PILL_H; }
            public void draw(GuiGraphics g, boolean p) {
                int l = NelianClient.CPS.getLeftCPS(), r = NelianClient.CPS.getRightCPS();
                HudGlass.surface(g, 0, 0, width(p), HudGlass.PILL_H);
                int tx = HudGlass.PILL_PAD_X;
                tx += HudGlass.text(g, String.valueOf(l), tx, 4, cpsColor(l));
                tx += HudGlass.text(g, " | ", tx, 4, HudGlass.TEXT_FAINT);
                tx += HudGlass.text(g, String.valueOf(r), tx, 4, cpsColor(r));
                HudGlass.text(g, " CPS", tx, 4, HudGlass.TEXT_DIM);
            }
        });

        ELEMENTS.add(new HudElement("Keystrokes") {
            int keySize() { return Nelianoptions.keystrokesKeySize; }
            int keyGap() { return Nelianoptions.keystrokesGap; }
            public boolean enabled() { return Nelianoptions.keystrokesEnabled; }
            public int x() { return Nelianoptions.keystrokesX; }
            public int y() { return Nelianoptions.keystrokesY; }
            public void setPosition(int x, int y) { Nelianoptions.keystrokesX = x; Nelianoptions.keystrokesY = y; }
            public int width(boolean p) { return keySize() * 3 + keyGap() * 2; }
            public int height(boolean p) {
                return Nelianoptions.keystrokesShowSpace ? keySize() * 3 + keyGap() * 2 : keySize() * 2 + keyGap();
            }
            public void draw(GuiGraphics g, boolean p) {
                int k = keySize(), gp = keyGap();
                int normal = Nelianoptions.keystrokesColorNormal, pressed = Nelianoptions.keystrokesColorPressed;
                int text = Nelianoptions.keystrokesColorText;
                if (Nelianoptions.keystrokesShowLMB) mouseKey(g, 0, 0, "LMB", NelianClient.CPS.getLeftCPS(), lmbA, k, normal, pressed, text);
                if (Nelianoptions.keystrokesShowWASD) key(g, k + gp, 0, "W", wA, k, normal, pressed, text);
                if (Nelianoptions.keystrokesShowRMB) mouseKey(g, (k + gp) * 2, 0, "RMB", NelianClient.CPS.getRightCPS(), rmbA, k, normal, pressed, text);
                if (Nelianoptions.keystrokesShowWASD) {
                    key(g, 0, k + gp, "A", aA, k, normal, pressed, text);
                    key(g, k + gp, k + gp, "S", sA, k, normal, pressed, text);
                    key(g, (k + gp) * 2, k + gp, "D", dA, k, normal, pressed, text);
                }
                if (Nelianoptions.keystrokesShowSpace) spaceKey(g, 0, (k + gp) * 2, k * 3 + gp * 2, spaceA, k, normal, pressed, text);
            }
        });

        ELEMENTS.add(new HudElement("Potion Effects") {
            Collection<MobEffectInstance> effects() {
                return mc().player == null ? java.util.Collections.emptyList() : mc().player.getActiveEffects();
            }
            public boolean enabled() { return Nelianoptions.potionHudEnabled; }
            public boolean hasContent() { return !effects().isEmpty(); }
            public int x() { return Nelianoptions.potionHudX; }
            public int y() { return Nelianoptions.potionHudY; }
            public void setPosition(int x, int y) { Nelianoptions.potionHudX = x; Nelianoptions.potionHudY = y; }
            public float scale() { return Nelianoptions.potionHudScale; }
            public void setScale(float s) { Nelianoptions.potionHudScale = s; }
            public int width(boolean p) { return POTION_W; }
            public int height(boolean p) { return 15 + Math.max(1, effects().size()) * 11; }
            public void draw(GuiGraphics g, boolean p) {
                Collection<MobEffectInstance> list = effects();
                panel(g, POTION_W, height(p), "Effects");
                if (list.isEmpty()) {
                    HudGlass.text(g, "No active effects", 5, 17, HudGlass.TEXT_FAINT);
                    return;
                }
                int i = 0;
                for (MobEffectInstance e : list) {
                    String name = Draw.ellipsize(e.getEffect().value().getDisplayName().getString(), 70);
                    String time;
                    if (e.isInfiniteDuration()) {
                        time = "--:--";
                    } else {
                        int seconds = e.getDuration() / 20;
                        time = clock(seconds);
                    }
                    String level = e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "";
                    int ry = 17 + i * 11;
                    boolean bad = e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL;
                    HudGlass.dot(g, 7.0F, ry + 3.5F, 2.0F, bad ? HudGlass.BAD : HudGlass.GOOD);
                    HudGlass.text(g, name + level, 12, ry, HudGlass.TEXT);
                    HudGlass.text(g, time, POTION_W - Draw.width(time) - 5, ry, HudGlass.TEXT_DIM);
                    i++;
                }
            }
        });

        ELEMENTS.add(new HudElement("Armor") {
            final EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            public boolean enabled() { return Nelianoptions.armorHudEnabled; }
            public int x() { return Nelianoptions.armorHudX; }
            public int y() { return Nelianoptions.armorHudY; }
            public void setPosition(int x, int y) { Nelianoptions.armorHudX = x; Nelianoptions.armorHudY = y; }
            public float scale() { return Nelianoptions.armorHudScale; }
            public void setScale(float s) { Nelianoptions.armorHudScale = s; }
            public int width(boolean p) { return ARMOR_W; }
            public int height(boolean p) { return ARMOR_H; }
            public void draw(GuiGraphics g, boolean p) {
                panel(g, ARMOR_W, ARMOR_H, "Armor");
                if (mc().player == null) return;
                for (int i = 0; i < slots.length; i++) {
                    ItemStack stack = mc().player.getItemBySlot(slots[i]);
                    if (stack.isEmpty()) continue;
                    int ix = 4 + i * 21;
                    if (HudFade.itemsVisible()) g.renderItem(stack, ix, 15);
                    if (stack.isDamageableItem()) {
                        int left = stack.getMaxDamage() - stack.getDamageValue();
                        int pct = Math.max(0, left * 100 / stack.getMaxDamage());
                        HudGlass.text(g, pct + "%", ix, 29, HudGlass.levelColor(pct / 100.0F));
                    }
                }
            }
        });

        ELEMENTS.add(new HudElement("Resources") {
            final Item[] items = {Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.IRON_INGOT};
            final String[] labels = {"Dia", "Em", "Gold", "Iron"};
            final ItemStack[] stacks = new ItemStack[4];
            final int[] counts = new int[4];
            public boolean enabled() { return Nelianoptions.resourcesHudEnabled; }
            public int x() { return Nelianoptions.resourcesHudX; }
            public int y() { return Nelianoptions.resourcesHudY; }
            public void setPosition(int x, int y) { Nelianoptions.resourcesHudX = x; Nelianoptions.resourcesHudY = y; }
            public float scale() { return Nelianoptions.resourcesHudScale; }
            public void setScale(float s) { Nelianoptions.resourcesHudScale = s; }
            public int width(boolean p) { return RES_W; }
            public int height(boolean p) { return RES_H; }
            public void draw(GuiGraphics g, boolean p) {
                panel(g, RES_W, RES_H, "Resources");
                if (mc().player == null) return;
                Inventory inv = mc().player.getInventory();
                // one pass over the inventory instead of one per item; icon stacks made once
                java.util.Arrays.fill(counts, 0);
                for (int slot = 0; slot < 36; slot++) {
                    ItemStack st = inv.getItem(slot);
                    if (st.isEmpty()) continue;
                    Item it = st.getItem();
                    for (int i = 0; i < items.length; i++) {
                        if (it == items[i]) { counts[i] += st.getCount(); break; }
                    }
                }
                for (int i = 0; i < items.length; i++) {
                    int count = counts[i];
                    int px = 5 + (i % 2) * 56, py = 17 + (i / 2) * 20;
                    if (stacks[i] == null) stacks[i] = new ItemStack(items[i]);
                    if (HudFade.itemsVisible()) g.renderItem(stacks[i], px, py);
                    String num = String.valueOf(count);
                    HudGlass.text(g, num, px + 19, py + 4, count > 0 ? HudGlass.TEXT : HudGlass.TEXT_FAINT);
                    HudGlass.text(g, labels[i], px + 19 + Draw.width(num) + 3, py + 4, HudGlass.TEXT_FAINT);
                }
            }
        });

        ELEMENTS.add(new HudElement("Media Player") {
            public boolean enabled() { return Nelianoptions.mediaHudEnabled; }
            public int x() { return Nelianoptions.mediaHudX; }
            public int y() { return Nelianoptions.mediaHudY; }
            public void setPosition(int x, int y) { Nelianoptions.mediaHudX = x; Nelianoptions.mediaHudY = y; }
            public float scale() { return Nelianoptions.mediaHudScale; }
            public void setScale(float s) { Nelianoptions.mediaHudScale = s; }
            public int width(boolean p) { return MEDIA_W; }
            public int height(boolean p) { return MEDIA_H; }
            public void draw(GuiGraphics g, boolean p) { Media.draw(g); }
        });

        ELEMENTS.add(new HudElement("Server IP") {
            public boolean enabled() { return Nelianoptions.serverIpHudEnabled; }
            public int x() { return Nelianoptions.serverIpHudX; }
            public int y() { return Nelianoptions.serverIpHudY; }
            public void setPosition(int x, int y) { Nelianoptions.serverIpHudX = x; Nelianoptions.serverIpHudY = y; }
            public float scale() { return Nelianoptions.serverIpHudScale; }
            public void setScale(float s) { Nelianoptions.serverIpHudScale = s; }
            public int width(boolean p) { return SERVER_W; }
            public int height(boolean p) { return SERVER_H; }
            public void draw(GuiGraphics g, boolean p) {
                Minecraft mc = mc();
                boolean local = mc.hasSingleplayerServer();
                ServerData data = local ? null : mc.getCurrentServer();
                String server = local ? "Singleplayer" : data == null ? "Unknown" : data.ip;
                server = Draw.ellipsize(server, 140);
                panel(g, SERVER_W, SERVER_H, "Server");
                Identifier icon = Icons.server(data);
                g.blit(RenderPipelines.GUI_TEXTURED, icon != null ? icon : UNKNOWN_SERVER, 5, 16, 0, 0, 16, 16, 16, 16, Draw.fade(-1));
                HudGlass.text(g, server, 25, 20, HudGlass.TEXT);
            }
        });

        ELEMENTS.add(new HudElement("Texture Pack") {
            public boolean enabled() { return Nelianoptions.texturePackHudEnabled; }
            public int x() { return Nelianoptions.texturePackHudX; }
            public int y() { return Nelianoptions.texturePackHudY; }
            public void setPosition(int x, int y) { Nelianoptions.texturePackHudX = x; Nelianoptions.texturePackHudY = y; }
            public float scale() { return Nelianoptions.texturePackHudScale; }
            public void setScale(float s) { Nelianoptions.texturePackHudScale = s; }
            public int width(boolean p) { return PACK_W; }
            public int height(boolean p) { return PACK_H; }
            public void draw(GuiGraphics g, boolean p) {
                Pack active = null;
                for (Pack pack : mc().getResourcePackRepository().getSelectedPacks()) {
                    if (!pack.isRequired() || active == null) active = pack; // last selected = on top
                }
                String name = active == null || "vanilla".equals(active.getId()) ? "Default" : active.getTitle().getString();
                name = Draw.ellipsize(name, 135);
                panel(g, PACK_W, PACK_H, "Texture Pack");
                Identifier icon = Icons.pack(active);
                if (icon != null) g.blit(RenderPipelines.GUI_TEXTURED, icon, 5, 16, 0, 0, 16, 16, 16, 16, Draw.fade(-1));
                HudGlass.text(g, name, 25, 20, HudGlass.TEXT);
            }
        });
    }

    static {
        // Drawn in game by Gui.renderHotbarAndDecorations; here only for the editor.
        ELEMENTS.add(new HudElement("Hotbar") {
            public boolean enabled() { return Nelianoptions.customHotbarEnabled; }
            public boolean hasContent() { return false; }
            public int x() { return client.Nelian.mods.CustomHotbar.getX(); }
            public int y() { return client.Nelian.mods.CustomHotbar.getY(); }
            public void setPosition(int x, int y) { Nelianoptions.customHotbarX = x; Nelianoptions.customHotbarY = y; }
            public float scale() { return Nelianoptions.customHotbarScale; }
            public void setScale(float s) { Nelianoptions.customHotbarScale = s; }
            public int width(boolean p) { return client.Nelian.mods.CustomHotbar.W; }
            public int height(boolean p) { return client.Nelian.mods.CustomHotbar.H; }
            public void draw(GuiGraphics g, boolean p) { client.Nelian.mods.CustomHotbar.draw(g, 0.0F); }
        });
        ELEMENTS.add(new HudElement("Frame Time") {
            public boolean enabled() { return Nelianoptions.frameGraphEnabled; }
            public int x() { return Nelianoptions.frameGraphX; }
            public int y() { return Nelianoptions.frameGraphY; }
            public void setPosition(int x, int y) { Nelianoptions.frameGraphX = x; Nelianoptions.frameGraphY = y; }
            public float scale() { return Nelianoptions.frameGraphScale; }
            public void setScale(float s) { Nelianoptions.frameGraphScale = s; }
            public int width(boolean p) { return FRAME_W; }
            public int height(boolean p) { return FRAME_H; }
            public void draw(GuiGraphics g, boolean p) { frameGraph(g); }
        });

        // Drawn in game by Gui.displayScoreboardSidebar (ScoreboardHud); here only for the editor.
        ELEMENTS.add(new HudElement("Scoreboard") {
            public boolean enabled() { return Nelianoptions.scoreboardHudEnabled; }
            public boolean hasContent() { return false; }
            public int x() { return client.Nelian.mods.ScoreboardHud.getX(); }
            public int y() { return client.Nelian.mods.ScoreboardHud.getY(); }
            public void setPosition(int x, int y) { client.Nelian.mods.ScoreboardHud.setPos(x, y); }
            public float scale() { return Nelianoptions.scoreboardHudScale; }
            public void setScale(float s) { Nelianoptions.scoreboardHudScale = s; }
            public int width(boolean p) { return client.Nelian.mods.ScoreboardHud.baseWidth(); }
            public int height(boolean p) { return client.Nelian.mods.ScoreboardHud.baseHeight(); }
            public void draw(GuiGraphics g, boolean p) {
                client.Nelian.mods.ScoreboardHud.draw(g, client.Nelian.mods.ScoreboardHud.buildLayout(
                        client.Nelian.mods.ScoreboardHud.getObjective(), true), 0, 0, 1.0F);
            }
        });
    }

    // ------------------------------------------------------------------ keystroke pieces (1.8.9 KeystrokeRenderer)

    private static void box(GuiGraphics g, float x, float y, float w, float h, float anim, int normal, int pressed) {
        if (!Nelianoptions.keystrokesBackground) return;
        int color = Draw.mix(normal, pressed, anim);
        if (HudGlass.glassEnabled()) {
            int a = Math.round(((color >>> 24) & 255) * 0.6F);
            color = (a << 24) | (color & 0xFFFFFF);
        }
        float radius = Nelianoptions.keystrokesRoundedCorners ? Nelianoptions.keystrokesCornerRadius : 0.0F;
        float inset = anim * Math.min(w, h) * 0.03F;
        HudGlass.surface(g, x + inset, y + inset, w - inset * 2, h - inset * 2, radius, color);
    }

    private static void label(GuiGraphics g, String text, float x, float y, float w, float h, int color) {
        Draw.text(g, text, x + (w - Draw.width(text)) / 2.0F, y + (h - 9) / 2.0F + 0.5F, color);
    }

    private static void key(GuiGraphics g, int x, int y, String text, float anim, int k, int normal, int pressed, int color) {
        box(g, x, y, k, k, anim, normal, pressed);
        label(g, text, x, y, k, k, color);
    }

    private static void spaceKey(GuiGraphics g, int x, int y, int width, float anim, int k, int normal, int pressed, int color) {
        box(g, x, y, width, k, anim, normal, pressed);
        float bw = Math.min(width * 0.3F, 26.0F);
        float bh = Math.max(1.5F, k * 0.07F);
        Draw.roundRect(g, x + (width - bw) / 2.0F, y + (k - bh) / 2.0F, bw, bh, bh / 2.0F, color);
    }

    private static void mouseKey(GuiGraphics g, int x, int y, String button, int cps, float anim, int k, int normal, int pressed, int color) {
        box(g, x, y, k, k, anim, normal, pressed);
        int fh = 9;
        if (Nelianoptions.keystrokesShowCPS && k >= fh * 2 + 4) {
            int top = y + (k - (fh * 2 + 1)) / 2;
            String c = String.valueOf(cps);
            Draw.text(g, button, x + (k - Draw.width(button)) / 2.0F, top, color);
            int dim = (Math.round(((color >>> 24) & 255) * 0.6F) << 24) | (color & 0xFFFFFF);
            Draw.text(g, c, x + (k - Draw.width(c)) / 2.0F, top + fh + 1, dim);
        } else {
            label(g, Nelianoptions.keystrokesShowCPS ? String.valueOf(cps) : button, x, y, k, k, color);
        }
    }

    static int cpsColor(int cps) {
        int c;
        if (cps >= Nelianoptions.cpsVeryHighCPS) c = Nelianoptions.cpsColorVeryHigh;
        else if (cps >= Nelianoptions.cpsHighCPS) c = Nelianoptions.cpsColorHigh;
        else if (cps >= Nelianoptions.cpsMidCPS) c = Nelianoptions.cpsColorMedium;
        else c = Nelianoptions.cpsColorLow;
        return 0xFF000000 | c;
    }

    // ------------------------------------------------------------------ media player

    private static final class Media {
        private static String lastTrackKey = "";
        private static long marqueeStart;
        private static long basePosMs = -1L, basePosAt, lastReportedPos = -1L;
        private static boolean wasPaused;

        static void draw(GuiGraphics g) {
            String title = MediaSessionBridge.getTitle();
            String artist = MediaSessionBridge.getArtist();
            String app = MediaSessionBridge.getApplication();
            String status = MediaSessionBridge.getPlayback();
            boolean fromBridge = title != null && !title.isEmpty();
            if (!fromBridge) {
                boolean recent = System.currentTimeMillis() - recordAt < 10 * 60_000L;
                title = recent ? recordTrack : "";
                artist = "Minecraft record";
                app = title.isEmpty() ? "Media" : "Minecraft";
            }
            if (title == null || title.isEmpty()) title = "No track detected";
            if (artist == null) artist = "";
            boolean spotify = app != null && app.toLowerCase(java.util.Locale.ROOT).contains("spotify");
            String heading = spotify ? "Spotify" : (app == null || app.isEmpty() ? "Media Player" : "Windows Media");
            boolean paused = "Paused".equalsIgnoreCase(status);
            if (paused) heading += " (Paused)";
            long duration = fromBridge ? MediaSessionBridge.getDurationMs() : 0L;
            boolean hasTime = duration > 0L;
            long position = hasTime ? position(paused, duration) : 0L;

            String key = title + "|" + artist;
            if (!key.equals(lastTrackKey)) {
                lastTrackKey = key;
                marqueeStart = System.currentTimeMillis();
                basePosMs = -1L;
            }
            panel(g, MEDIA_W, MEDIA_H, heading);
            if (hasTime) {
                String t = format(position) + " / " + format(duration);
                HudGlass.text(g, t, MEDIA_W - Draw.width(t) - 5, 4, HudGlass.TEXT_FAINT);
            }
            Identifier thumb = fromBridge ? Icons.thumb() : null;
            if (thumb != null) {
                g.blit(RenderPipelines.GUI_TEXTURED, thumb, 5, 15, 0, 0, 26, 26, 64, 64, 64, 64, Draw.fade(-1));
            } else {
                Draw.roundRect(g, 5, 15, 26, 26, 4, 0x2AFFFFFF);
                Draw.textCentered(g, "♪", 18, 24, HudGlass.TEXT_DIM);
            }
            marquee(g, title, 36, 17, 149, HudGlass.TEXT);
            if (!artist.isEmpty()) marquee(g, artist, 36, 29, 149, HudGlass.TEXT_DIM);
            if (hasTime) HudGlass.bar(g, 5, 44, 180, 2, position / (float) duration, HudGlass.ACCENT);
        }

        private static long position(boolean paused, long duration) {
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

        private static String format(long ms) {
            long s = Math.max(0L, ms / 1000L);
            return clock((int) Math.min(Integer.MAX_VALUE, s));
        }

        private static void marquee(GuiGraphics g, String text, int lx, int ly, int w, int color) {
            int tw = Draw.width(text);
            if (tw <= w) {
                HudGlass.text(g, text, lx, ly, color);
                return;
            }
            int cycle = tw + 30;
            float speed = 28.0F;
            long pause = 1500L;
            long scrollMs = (long) (cycle / speed * 1000.0F);
            long m = (System.currentTimeMillis() - marqueeStart) % (pause + scrollMs);
            float off = m < pause ? 0.0F : (m - pause) / 1000.0F * speed;
            g.enableScissor(lx, ly - 1, lx + w, ly + 10);
            HudGlass.text(g, text, lx - off, ly, color);
            HudGlass.text(g, text, lx - off + cycle, ly, color);
            g.disableScissor();
        }
    }

    // ------------------------------------------------------------------ dynamic textures

    private static final class Icons {
        private static final Identifier THUMB = Identifier.fromNamespaceAndPath("minecraft", "nelian/media_thumb");
        private static final Identifier SERVER = Identifier.fromNamespaceAndPath("minecraft", "nelian/server_icon");
        private static final Identifier PACK = Identifier.fromNamespaceAndPath("minecraft", "nelian/pack_icon");
        private static int thumbVersion = Integer.MIN_VALUE;
        private static boolean thumbReady;
        private static String serverKey = "";
        private static boolean serverReady;
        private static String packKey = null;
        private static boolean packReady;

        static Identifier thumb() {
            int v = MediaSessionBridge.getThumbnailVersion();
            if (v != thumbVersion) {
                thumbVersion = v;
                thumbReady = upload(THUMB, MediaSessionBridge.getThumbnail(), 64);
            }
            return thumbReady ? THUMB : null;
        }

        static Identifier server(ServerData data) {
            byte[] bytes = data == null ? null : data.getIconBytes();
            String key = bytes == null ? "" : data.ip + "|" + java.util.Arrays.hashCode(bytes);
            if (!key.equals(serverKey)) {
                serverKey = key;
                serverReady = false;
                if (bytes != null) {
                    try {
                        register(SERVER, NativeImage.read(bytes));
                        serverReady = true;
                    } catch (Exception ignored) { }
                }
            }
            return serverReady ? SERVER : null;
        }

        static Identifier pack(Pack pack) {
            String key = pack == null ? "" : pack.getId();
            if (!key.equals(packKey)) {
                packKey = key;
                packReady = false;
                if (pack != null) {
                    try (PackResources res = pack.open()) {
                        IoSupplier<InputStream> icon = res.getRootResource("pack.png");
                        if (icon != null) {
                            try (InputStream in = icon.get()) {
                                register(PACK, NativeImage.read(in));
                                packReady = true;
                            }
                        }
                    } catch (Exception ignored) { }
                }
            }
            return packReady ? PACK : null;
        }

        private static boolean upload(Identifier id, BufferedImage img, int size) {
            if (img == null) return false;
            try {
                BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = scaled.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(img, 0, 0, size, size, null);
                g.dispose();
                NativeImage out = new NativeImage(size, size, false);
                for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) out.setPixel(x, y, scaled.getRGB(x, y));
                register(id, out);
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        private static void register(Identifier id, NativeImage img) {
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, img));
        }
    }
}

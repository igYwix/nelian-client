package client.Nelian.gui;
import java.util.ArrayList;
import java.util.List;
import client.Nelian.Nelianoptions;
import client.Nelian.mods.CustomHotbar;
import client.Nelian.mods.HudWidgets;
import client.Nelian.mods.ScoreboardHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
public final class HudLayout {
    public abstract static class Element {
        abstract boolean enabled();
        abstract int getX();
        abstract int getY();
        abstract void setPos(int x, int y);
        abstract float getScale();
        abstract void setScale(float s);
        abstract int baseW();
        abstract int baseH();
        boolean isAuto() { return false; }
        int width() { return Math.round(baseW() * getScale()); }
        int height() { return Math.round(baseH() * getScale()); }
        // what the screen-size remap works on: the saved position and the size it was saved at
        int savedX() { return getX(); }
        int savedY() { return getY(); }
        int savedW() { return width(); }
        int savedH() { return height(); }
        void remapTo(int x, int y) { setPos(x, y); }
    }
    public static final List<Element> ELEMENTS = new ArrayList<Element>();
    public static final Element HOTBAR = new Element() {
        boolean enabled() { return Nelianoptions.customHotbarEnabled; }
        boolean isAuto() { return CustomHotbar.isAuto(); }
        int getX() { return CustomHotbar.getX(); }
        int getY() { return CustomHotbar.getY(); }
        void setPos(int x, int y) { Nelianoptions.customHotbarX = x; Nelianoptions.customHotbarY = y; }
        float getScale() { return Nelianoptions.customHotbarScale; }
        void setScale(float s) { Nelianoptions.customHotbarScale = s; }
        int baseW() { return CustomHotbar.W; }
        int baseH() { return CustomHotbar.H; }
    };
    private static int lastW = -1, lastH = -1, lastGui = -1;
    private HudLayout() {}
    private static FontRenderer fr() {
        return Minecraft.getMinecraft().fontRendererObj;
    }
    static {
        ELEMENTS.add(new Element() {
            boolean enabled() { return Nelianoptions.fpsEnabled; }
            int getX() { return Nelianoptions.fpsX; }
            int getY() { return Nelianoptions.fpsY; }
            void setPos(int x, int y) { Nelianoptions.fpsX = x; Nelianoptions.fpsY = y; }
            float getScale() { return Nelianoptions.fpsScale; }
            void setScale(float s) { Nelianoptions.fpsScale = s; }
            int baseW() { return HudGlass.fpsWidth(); }
            int baseH() { return HudGlass.PILL_H; }
        });
        ELEMENTS.add(new Element() {
            boolean enabled() { return Nelianoptions.cpsEnabled; }
            int getX() { return Nelianoptions.cpsX; }
            int getY() { return Nelianoptions.cpsY; }
            void setPos(int x, int y) { Nelianoptions.cpsX = x; Nelianoptions.cpsY = y; }
            float getScale() { return Nelianoptions.cpsScale; }
            void setScale(float s) { Nelianoptions.cpsScale = s; }
            int baseW() { return HudGlass.cpsWidth(NelianHudEditor.INSTANCE.getLeftCPS(), NelianHudEditor.INSTANCE.getRightCPS()); }
            int baseH() { return HudGlass.PILL_H; }
        });
        ELEMENTS.add(new Element() {
            boolean enabled() { return Nelianoptions.keystrokesEnabled; }
            int getX() { return Nelianoptions.keystrokesX; }
            int getY() { return Nelianoptions.keystrokesY; }
            void setPos(int x, int y) { Nelianoptions.keystrokesX = x; Nelianoptions.keystrokesY = y; }
            int baseW() { return 90 + Nelianoptions.keystrokesGap * 2; }
            int baseH() { return baseW(); }
            float getScale() { return width() / (float) baseW(); }
            void setScale(float s) {
                int size = Math.round((s * baseW() - Nelianoptions.keystrokesGap * 2) / 3.0F);
                Nelianoptions.keystrokesKeySize = Math.max(10, Math.min(100, size));
            }
            int width() { return Nelianoptions.keystrokesKeySize * 3 + Nelianoptions.keystrokesGap * 2; }
            int height() { return width(); }
        });
        ELEMENTS.add(new Element() {
            boolean enabled() { return Nelianoptions.potionHudEnabled; }
            int getX() { return Nelianoptions.potionHudX; }
            int getY() { return Nelianoptions.potionHudY; }
            void setPos(int x, int y) { Nelianoptions.potionHudX = x; Nelianoptions.potionHudY = y; }
            float getScale() { return Nelianoptions.potionHudScale; }
            void setScale(float s) { Nelianoptions.potionHudScale = s; }
            int baseW() { return HudWidgets.POTION_W; }
            int baseH() { return HudWidgets.potionHeight(); }
        });
        ELEMENTS.add(new Element() {
            boolean enabled() { return Nelianoptions.armorHudEnabled; }
            int getX() { return Nelianoptions.armorHudX; }
            int getY() { return Nelianoptions.armorHudY; }
            void setPos(int x, int y) { Nelianoptions.armorHudX = x; Nelianoptions.armorHudY = y; }
            float getScale() { return Nelianoptions.armorHudScale; }
            void setScale(float s) { Nelianoptions.armorHudScale = s; }
            int baseW() { return HudWidgets.ARMOR_W; }
            int baseH() { return HudWidgets.ARMOR_H; }
        });
        ELEMENTS.add(new Element() {
            boolean enabled() { return Nelianoptions.resourcesHudEnabled; }
            int getX() { return Nelianoptions.resourcesHudX; }
            int getY() { return Nelianoptions.resourcesHudY; }
            void setPos(int x, int y) { Nelianoptions.resourcesHudX = x; Nelianoptions.resourcesHudY = y; }
            float getScale() { return Nelianoptions.resourcesHudScale; }
            void setScale(float s) { Nelianoptions.resourcesHudScale = s; }
            int baseW() { return HudWidgets.RES_W; }
            int baseH() { return HudWidgets.RES_H; }
        });
        ELEMENTS.add(new Element() {
            boolean enabled() { return Nelianoptions.mediaHudEnabled; }
            int getX() { return Nelianoptions.mediaHudX; }
            int getY() { return Nelianoptions.mediaHudY; }
            void setPos(int x, int y) { Nelianoptions.mediaHudX = x; Nelianoptions.mediaHudY = y; }
            float getScale() { return Nelianoptions.mediaHudScale; }
            void setScale(float s) { Nelianoptions.mediaHudScale = s; }
            int baseW() { return HudWidgets.MEDIA_W; }
            int baseH() { return HudWidgets.MEDIA_H; }
        });
        ELEMENTS.add(new Element() {
            boolean enabled() { return Nelianoptions.serverIpHudEnabled; }
            int getX() { return Nelianoptions.serverIpHudX; }
            int getY() { return Nelianoptions.serverIpHudY; }
            void setPos(int x, int y) { Nelianoptions.serverIpHudX = x; Nelianoptions.serverIpHudY = y; }
            float getScale() { return Nelianoptions.serverIpHudScale; }
            void setScale(float s) { Nelianoptions.serverIpHudScale = s; }
            int baseW() { return HudWidgets.SERVER_W; }
            int baseH() { return HudWidgets.SERVER_H; }
        });
        ELEMENTS.add(new Element() {
            boolean enabled() { return Nelianoptions.texturePackHudEnabled; }
            int getX() { return Nelianoptions.texturePackHudX; }
            int getY() { return Nelianoptions.texturePackHudY; }
            void setPos(int x, int y) { Nelianoptions.texturePackHudX = x; Nelianoptions.texturePackHudY = y; }
            float getScale() { return Nelianoptions.texturePackHudScale; }
            void setScale(float s) { Nelianoptions.texturePackHudScale = s; }
            int baseW() { return HudWidgets.PACK_W; }
            int baseH() { return HudWidgets.PACK_H; }
        });
        ELEMENTS.add(new Element() {
            boolean enabled() { return Nelianoptions.scoreboardHudEnabled; }
            boolean isAuto() { return Nelianoptions.scoreboardHudX < 0 || Nelianoptions.scoreboardHudY < 0; }
            int getX() { return ScoreboardHud.getX(); }
            int getY() { return ScoreboardHud.getY(); }
            void setPos(int x, int y) { ScoreboardHud.setPos(x, y); }
            float getScale() { return Nelianoptions.scoreboardHudScale; }
            void setScale(float s) { Nelianoptions.scoreboardHudScale = s; }
            int baseW() { return ScoreboardHud.baseWidth(); }
            int baseH() { return ScoreboardHud.baseHeight(); }
            // getX/getY are anchored and clamped to the current screen; remapping those would
            // pull a right-aligned box inward on every resize (e.g. the small window at startup)
            int savedX() { return Nelianoptions.scoreboardHudX; }
            int savedY() { return Nelianoptions.scoreboardHudY; }
            int savedW() { return Math.round((Nelianoptions.scoreboardHudBoxW > 0 ? Nelianoptions.scoreboardHudBoxW : baseW()) * getScale()); }
            int savedH() { return Math.round((Nelianoptions.scoreboardHudBoxH > 0 ? Nelianoptions.scoreboardHudBoxH : baseH()) * getScale()); }
            void remapTo(int x, int y) { Nelianoptions.scoreboardHudX = x; Nelianoptions.scoreboardHudY = y; }
        });
        ELEMENTS.add(HOTBAR);
        // index 11 = HudFade.FRAMES
        ELEMENTS.add(new Element() {
            boolean enabled() { return Nelianoptions.frameGraphEnabled; }
            int getX() { return Nelianoptions.frameGraphX; }
            int getY() { return Nelianoptions.frameGraphY; }
            void setPos(int x, int y) { Nelianoptions.frameGraphX = x; Nelianoptions.frameGraphY = y; }
            float getScale() { return Nelianoptions.frameGraphScale; }
            void setScale(float s) { Nelianoptions.frameGraphScale = s; }
            int baseW() { return HudWidgets.FRAME_W; }
            int baseH() { return HudWidgets.FRAME_H; }
        });
    }
    public static void update() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.fontRendererObj == null || mc.displayWidth <= 0 || mc.displayHeight <= 0) return;
        int gui = mc.gameSettings.guiScale;
        if (mc.displayWidth == lastW && mc.displayHeight == lastH && gui == lastGui) return;
        lastW = mc.displayWidth;
        lastH = mc.displayHeight;
        lastGui = gui;
        ScaledResolution sr = new ScaledResolution(mc);
        int w = sr.getScaledWidth();
        int h = sr.getScaledHeight();
        if (Nelianoptions.hudRefW <= 0 || Nelianoptions.hudRefH <= 0) {
            Nelianoptions.hudRefW = w;
            Nelianoptions.hudRefH = h;
            Nelianoptions.save();
            return;
        }
        if (w == Nelianoptions.hudRefW && h == Nelianoptions.hudRefH) return;
        int oldW = Nelianoptions.hudRefW;
        int oldH = Nelianoptions.hudRefH;
        for (Element e : ELEMENTS) {
            if (e.isAuto()) continue;
            e.remapTo(mapAxis(e.savedX(), e.savedW(), oldW, w), mapAxis(e.savedY(), e.savedH(), oldH, h));
        }
        Nelianoptions.hudRefW = w;
        Nelianoptions.hudRefH = h;
        Nelianoptions.save();
    }
    private static int mapAxis(int value, int size, int oldTotal, int newTotal) {
        int oldFree = oldTotal - size;
        int newFree = Math.max(0, newTotal - size);
        if (oldFree <= 0) return Math.max(0, Math.min(newFree, value));
        float fraction = Math.max(0.0F, Math.min(1.0F, value / (float) oldFree));
        return Math.round(fraction * newFree);
    }
}
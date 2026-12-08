package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.ShaderRect;
import client.Nelian.Render.animation.Spring;
import client.Nelian.cosmetics.CosmeticPreview;
import client.Nelian.cosmetics.CosmeticProfile;
import client.Nelian.cosmetics.CosmeticSync;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.io.IOException;

/**
 * Cosmetics wardrobe: turntable preview of the player on the left; on the right a Hats / Extras
 * switch, item tiles with 3D icons, and a colour row for the focused item.
 */
public class GuiCosmeticsSettings extends FittedScreen {
    private static final int W = NelianInterface.screenwidth, H = NelianInterface.screenheight;
    private static final int ACCENT = GuiStyle.Theme.TOGGLE_ON;
    private static final int[] COLORS = {0xFFFFFFFF, 0xFF2A2A2E, 0xFFE53935, 0xFFFF8F00, 0xFFFFC94A, 0xFF43A047,
            0xFF00BCD4, 0xFF2196F3, 0xFF3F51B5, 0xFF6F5FD0, 0xFFE91E63, 0xFF795548};
    private static final String[] TABS = {"Hats", "Extras"};
    private static final String[] EXTRAS = {"Dragon Wings", "Halo", "Cat Ears", "Scarf"};
    private static final int[] EXTRA_KINDS = {CosmeticPreview.WINGS, CosmeticPreview.HALO, CosmeticPreview.EARS, CosmeticPreview.SCARF};
    private static final String[] POSES = {"Normal", "Upside Down", "Spin"};

    // layout, relative to the panel
    private static final int PREV_X = 16, PREV_Y = 16, PREV_W = 236, PREV_H = H - 32;
    private static final int RX = 272, RW = W - RX - 20;
    private static final int TABS_Y = 56, TABS_W = 200, TABS_H = 24;
    private static final int GRID_Y = 96, GAP = 10, TILE_H = 100;
    private static final int HAT_W = (RW - 3 * GAP) / 4, EXTRA_W = (RW - 3 * GAP) / 4;
    private static final int POSE_Y = GRID_Y + TILE_H + GAP, POSE_H = 34, POSE_SEG_W = 246;
    private static final int COLOR_Y = H - 96, SWATCH = 20, SWATCH_GAP = 10, ROW_LABEL_W = 44;
    private static final long OPEN_MS = 200L;
    private static final float REST_YAW = 30.0F;

    private final GuiScreen parent;
    private final ToggleRenderer toggles = new ToggleRenderer();
    private final Spring tabSpring = Spring.smooth(0.0F);
    /** The pose pill slides between Normal / Upside Down / Spin like the Hats / Extras switch. */
    private final Spring poseSpring = Spring.smooth(Nelianoptions.cosmeticFlip);
    private final Spring yawSpring = Spring.smooth(-25.0F);
    private final float[] hatYaw = new float[CosmeticProfile.HAT_COUNT], extraYaw = new float[EXTRAS.length];
    private final long openTime = System.currentTimeMillis();
    private long lastFrame = System.nanoTime();
    private int tab;
    private int focusedExtra;
    private boolean dragging;
    private int dragX;
    private float yawTarget = -25.0F;

    public GuiCosmeticsSettings(GuiScreen parent) {
        this.parent = parent;
        java.util.Arrays.fill(hatYaw, REST_YAW);
        java.util.Arrays.fill(extraYaw, REST_YAW);
        for (int i = 0; i < EXTRAS.length; i++) if (extraOn(i)) { focusedExtra = i; break; }
    }

    private int px() { return (width - W) / 2; }
    private int py() { return (height - H) / 2; }
    private int hatX(int i) { return px() + RX + (i % 4) * (HAT_W + GAP); }
    private int hatY(int i) { return py() + GRID_Y + (i / 4) * (TILE_H + GAP); }
    private int extraX(int i) { return px() + RX + i * (EXTRA_W + GAP); }
    private int extraY() { return py() + GRID_Y; }
    private int toggleX(int i) { return extraX(i) + EXTRA_W - ToggleRenderer.getWidth() - 8; }
    private int toggleY() { return extraY() + 8; }
    private int poseSegX() { return px() + RX + RW - POSE_SEG_W - 6; }
    private int poseSegY() { return py() + POSE_Y + (POSE_H - 22) / 2; }
    private int swatchX(int i, boolean labelled) { return px() + RX + (labelled ? ROW_LABEL_W : 0) + i * (SWATCH + SWATCH_GAP); }
    private int swatchRowY(int row) { return py() + COLOR_Y + 18 + row * (SWATCH + 10); }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---- drawing ---------------------------------------------------------------------------

    @Override
    public void drawScreen(int mx, int my, float partialTicks) {
        long nowNs = System.nanoTime();
        float dt = Math.min(0.05F, (nowNs - lastFrame) / 1.0E9F);
        lastFrame = nowNs;
        tabSpring.target(tab).update(dt);
        yawSpring.target(yawTarget).update(dt);

        client.Nelian.gui.BlurManager.backdrop();
        float t = Math.min(1.0F, (System.currentTimeMillis() - openTime) / (float) OPEN_MS);
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        float sc = 0.97F + 0.03F * ease;
        int x = px(), y = py();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + W / 2.0F, y + H / 2.0F, 0.0F);
        GlStateManager.scale(sc, sc, 1.0F);
        GlStateManager.translate(-(x + W / 2.0F), -(y + H / 2.0F), 0.0F);

        GuiStyle.drawBlurredPanel(x, y, W, H, 14, GuiStyle.Theme.PANEL);
        GuiStyle.drawTitle("Cosmetics", x + RX, y + 22);
        int backX = x + W - 50, backY = y + 10;
        GuiStyle.drawBackButton(fontRendererObj, backX, backY, 35, in(mx, my, backX, backY, 35, 35));

        drawTabs(x + RX, y + TABS_Y, mx, my);
        if (tab == 0) drawHats(mx, my, dt, partialTicks);
        else drawExtras(mx, my, dt, partialTicks);
        drawColors(mx, my);
        drawPreview(x + PREV_X, y + PREV_Y, mx, my, partialTicks);

        GlStateManager.popMatrix();
        super.drawScreen(mx, my, partialTicks);
    }

    private void drawTabs(int x, int y, int mx, int my) {
        FontRenderer fr = fontRendererObj;
        rect(x, y, TABS_W, TABS_H, TABS_H / 2.0F, 0x14FFFFFF, 0x14FFFFFF, 0x0CFFFFFF);
        float half = TABS_W / 2.0F;
        rect(x + 2 + tabSpring.get() * half, y + 2, half - 4, TABS_H - 4, (TABS_H - 4) / 2.0F, ACCENT, ACCENT, 0);
        for (int i = 0; i < TABS.length; i++) {
            boolean active = tab == i;
            boolean hover = in(mx, my, x + (int) (i * half), y, (int) half, TABS_H);
            int tx = x + (int) (i * half + (half - fr.getStringWidth(TABS[i])) / 2);
            fr.drawString(TABS[i], tx, y + (TABS_H - 8) / 2, active ? 0xFFFFFFFF : hover ? 0xFFE2E0EA : GuiStyle.Theme.DESC);
        }
    }

    private void drawHats(int mx, int my, float dt, float partialTicks) {
        for (int i = 0; i < CosmeticProfile.HAT_COUNT; i++) {
            int tx = hatX(i), ty = hatY(i);
            boolean hover = in(mx, my, tx, ty, HAT_W, TILE_H);
            hatYaw[i] = turn(hatYaw[i], hover, dt);
            tile(tx, ty, HAT_W, Nelianoptions.cosmeticHat == i, hover);
            label(CosmeticProfile.HAT_NAMES[i], tx, ty, HAT_W, Nelianoptions.cosmeticHat == i);
        }
        CosmeticProfile colors = CosmeticProfile.local();
        float time = ticks(partialTicks);
        for (int i = 0; i < CosmeticProfile.HAT_COUNT; i++) {
            CosmeticPreview.item(i, hatX(i) + HAT_W / 2.0F, hatY(i) + 36, 2.8F, hatYaw[i], time, colors, skin());
        }
    }

    private void drawExtras(int mx, int my, float dt, float partialTicks) {
        FontRenderer fr = fontRendererObj;
        for (int i = 0; i < EXTRAS.length; i++) {
            int tx = extraX(i), ty = extraY();
            boolean hover = in(mx, my, tx, ty, EXTRA_W, TILE_H);
            extraYaw[i] = turn(extraYaw[i], hover, dt);
            tile(tx, ty, EXTRA_W, focusedExtra == i, hover);
            label(EXTRAS[i], tx, ty, EXTRA_W, focusedExtra == i);
            toggles.draw(i, toggleX(i), toggleY(), extraOn(i), false, mx, my);
        }

        int rx = px() + RX, ry = py() + POSE_Y;
        rect(rx, ry, RW, POSE_H, 8, GuiStyle.Theme.CARD, GuiStyle.Theme.CARD, 0x0AFFFFFF);
        fr.drawString("Pose", rx + 12, ry + (POSE_H - 8) / 2, GuiStyle.Theme.TEXT);
        int sx = poseSegX(), sy = poseSegY(), segW = POSE_SEG_W / POSES.length;
        rect(sx, sy, POSE_SEG_W, 22, 11, 0x14FFFFFF, 0x14FFFFFF, 0);
        poseSpring.target(Nelianoptions.cosmeticFlip).update(dt);
        rect(sx + 2 + poseSpring.get() * segW, sy + 2, segW - 4, 18, 9, ACCENT, ACCENT, 0);
        for (int i = 0; i < POSES.length; i++) {
            boolean active = Nelianoptions.cosmeticFlip == i;
            int bx = sx + i * segW;
            boolean hover = in(mx, my, bx, sy, segW, 22);
            fr.drawString(POSES[i], bx + (segW - fr.getStringWidth(POSES[i])) / 2, sy + 7,
                    active ? 0xFFFFFFFF : hover ? 0xFFE2E0EA : GuiStyle.Theme.DESC);
        }

        CosmeticProfile colors = CosmeticProfile.local();
        float time = ticks(partialTicks);
        for (int i = 0; i < EXTRAS.length; i++) {
            int kind = EXTRA_KINDS[i];
            // wings are wider, the scarf needs the shoulders below the head
            float k = kind == CosmeticPreview.WINGS ? 2.0F : kind == CosmeticPreview.SCARF ? 2.1F : 2.8F;
            int top = kind == CosmeticPreview.WINGS ? 40 : kind == CosmeticPreview.SCARF ? 32 : 38;
            CosmeticPreview.item(kind, extraX(i) + EXTRA_W / 2.0F, extraY() + top, k, extraYaw[i], time, colors, skin());
        }
    }

    private void drawColors(int mx, int my) {
        FontRenderer fr = fontRendererObj;
        int x = px() + RX, y = py() + COLOR_Y;
        int target = colorTarget();
        String name = target < 0 ? null : target == 4 ? CosmeticProfile.HAT_NAMES[Nelianoptions.cosmeticHat] : target <= 1 ? "Dragon Wings" : target == 2 ? "Halo" : target == 3 ? "Cat Ears" : "Scarf";
        caption(name == null ? "Color" : "Color: " + name, x, y);
        if (target < 0) {
            fr.drawString(tab == 0 && Nelianoptions.cosmeticHat == 0 ? "Pick a hat to see its options."
                    : "This item has its own colors.", x, y + 22, GuiStyle.Theme.DESC);
            return;
        }
        if (target <= 1) {
            for (int row = 0; row < 2; row++) {
                fr.drawString(row == 0 ? "Left" : "Right", x, swatchRowY(row) + 6, GuiStyle.Theme.DESC);
                swatches(row == 0 ? 0 : 1, row, true, mx, my);
            }
        } else {
            swatches(target, 0, false, mx, my);
        }
    }

    private void swatches(int target, int row, boolean labelled, int mx, int my) {
        int current = colorOf(target) & 0xFFFFFF, y = swatchRowY(row);
        for (int i = 0; i < COLORS.length; i++) {
            int sx = swatchX(i, labelled);
            boolean selected = (COLORS[i] & 0xFFFFFF) == current;
            boolean hover = in(mx, my, sx - 3, y - 3, SWATCH + 6, SWATCH + 6);
            if (selected) {
                // white ring with a dark gap (ShaderRect borders cannot be more opaque than the fill)
                rect(sx - 4, y - 4, SWATCH + 8, SWATCH + 8, (SWATCH + 8) / 2.0F, 0xFFFFFFFF, 0xFFFFFFFF, 0);
                rect(sx - 2, y - 2, SWATCH + 4, SWATCH + 4, (SWATCH + 4) / 2.0F, 0xFF1C1B22, 0xFF1C1B22, 0);
            } else if (hover) {
                rect(sx - 4, y - 4, SWATCH + 8, SWATCH + 8, (SWATCH + 8) / 2.0F, 0x40FFFFFF, 0x40FFFFFF, 0);
            }
            rect(sx, y, SWATCH, SWATCH, SWATCH / 2.0F, COLORS[i], COLORS[i], 0x22000000);
        }
    }

    private void drawPreview(int x, int y, int mx, int my, float partialTicks) {
        FontRenderer fr = fontRendererObj;
        rect(x, y, PREV_W, PREV_H, 12, 0x16FFFFFF, 0x06FFFFFF, 0x10FFFFFF);
        int cx = x + PREV_W / 2;
        String name = mc.thePlayer != null ? mc.thePlayer.getName() : mc.getSession().getUsername();
        fr.drawString(name, cx - fr.getStringWidth(name) / 2, y + 16, GuiStyle.Theme.TEXT);
        drawStatusPill(cx, y + 32);

        int feet = y + PREV_H - 44;
        rect(cx - 46, feet - 5, 92, 12, 6, 0x34000000, 0x34000000, 0);
        if (mc.thePlayer != null) {
            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.enableAlpha();
            CosmeticPreview.player(cx, feet, 86, yawSpring.get(), mc.thePlayer);
            GL11.glPopAttrib();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.enableBlend();
            GlStateManager.enableTexture2D();
        }
        String hint = "Drag to rotate";
        fr.drawString(hint, cx - fr.getStringWidth(hint) / 2, y + PREV_H - 22,
                in(mx, my, x, y, PREV_W, PREV_H) || dragging ? 0xFFB4B2BE : 0xFF6E6C78);
    }

    private void drawStatusPill(int cx, int y) {
        int dot;
        String text;
        switch (CosmeticSync.status()) {
            case SYNCED: dot = 0xFF4CAF50; text = "Visible to other players"; break;
            case SYNCING: dot = 0xFFFFB300; text = "Syncing"; break;
            case PRIVATE: dot = 0xFF7A7886; text = "Only visible to you"; break;
            case FAILED: dot = 0xFFE53935; text = "Not synced"; break;
            default: dot = 0xFF7A7886; text = "Shared when you join a server"; break;
        }
        int w = fontRendererObj.getStringWidth(text) + 24, x = cx - w / 2;
        rect(x, y, w, 16, 8, 0x14FFFFFF, 0x14FFFFFF, 0);
        rect(x + 8, y + 5, 6, 6, 3, dot, dot, 0);
        fontRendererObj.drawString(text, x + 18, y + 4, 0xFFC8C6D2);
    }

    /** Item icons turn while hovered and settle back to the resting three-quarter angle. */
    private static float turn(float yaw, boolean hover, float dt) {
        if (hover) return yaw + dt * 70.0F;
        float rest = REST_YAW + 360.0F * Math.round((yaw - REST_YAW) / 360.0F);
        return yaw + (rest - yaw) * Math.min(1.0F, dt * 6.0F);
    }

    private void tile(int x, int y, int w, boolean selected, boolean hover) {
        if (selected) rect(x, y, w, TILE_H, 10, 0x5A6F5FD0, 0x306F5FD0, 0);
        else rect(x, y, w, TILE_H, 10, hover ? GuiStyle.Theme.CARD_HOVER : GuiStyle.Theme.CARD,
                hover ? GuiStyle.Theme.CARD_HOVER : GuiStyle.Theme.CARD, 0x0AFFFFFF);
    }

    private void label(String text, int x, int y, int w, boolean selected) {
        fontRendererObj.drawString(text, x + (w - fontRendererObj.getStringWidth(text)) / 2, y + TILE_H - 18,
                selected ? 0xFFFFFFFF : 0xFFBDBBC7);
    }

    private void caption(String text, int x, int y) {
        fontRendererObj.drawString(text.toUpperCase(), x, y, GuiStyle.Theme.DESC);
    }

    /** Rounded rect with a top/bottom gradient and a 1px border (0 = none). */
    private static void rect(float x, float y, float w, float h, float r, int top, int bottom, int border) {
        ShaderRect.draw(x, y, w, h, r, r, top, bottom, border, border == 0 ? 0.0F : 1.0F, 0.0F);
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private ResourceLocation skin() {
        return mc.thePlayer != null ? mc.thePlayer.getLocationSkin() : DefaultPlayerSkin.getDefaultSkinLegacy();
    }

    private float ticks(float partialTicks) {
        return mc.thePlayer != null ? mc.thePlayer.ticksExisted + partialTicks : (System.currentTimeMillis() % 100000L) / 50.0F;
    }

    // ---- state -----------------------------------------------------------------------------

    private static boolean extraOn(int i) {
        switch (i) {
            case 0: return Nelianoptions.cosmeticWings;
            case 1: return Nelianoptions.cosmeticHalo;
            case 2: return Nelianoptions.cosmeticEars;
            default: return Nelianoptions.cosmeticScarf;
        }
    }

    private static void setExtra(int i, boolean on) {
        switch (i) {
            case 0: Nelianoptions.cosmeticWings = on; break;
            case 1: Nelianoptions.cosmeticHalo = on; break;
            case 2: Nelianoptions.cosmeticEars = on; break;
            default: Nelianoptions.cosmeticScarf = on; break;
        }
    }

    /** Colour slot shown in the colour row: 0/1 wings, 2 halo, 3 ears, 4 beanie, 5 scarf, -1 none. */
    private int colorTarget() {
        if (tab == 0) return Nelianoptions.cosmeticHat == CosmeticProfile.HAT_BEANIE ? 4 : -1;
        return focusedExtra == 0 ? 0 : focusedExtra == 1 ? 2 : focusedExtra == 2 ? 3 : 5;
    }

    private static int colorOf(int t) {
        switch (t) {
            case 0: return Nelianoptions.cosmeticWingLeftColor;
            case 1: return Nelianoptions.cosmeticWingRightColor;
            case 2: return Nelianoptions.cosmeticHaloColor;
            case 3: return Nelianoptions.cosmeticEarColor;
            case 5: return Nelianoptions.cosmeticScarfColor;
            default: return Nelianoptions.cosmeticHatColor;
        }
    }

    private static void setColor(int t, int c) {
        switch (t) {
            case 0: Nelianoptions.cosmeticWingLeftColor = c; break;
            case 1: Nelianoptions.cosmeticWingRightColor = c; break;
            case 2: Nelianoptions.cosmeticHaloColor = c; break;
            case 3: Nelianoptions.cosmeticEarColor = c; break;
            case 5: Nelianoptions.cosmeticScarfColor = c; break;
            default: Nelianoptions.cosmeticHatColor = c; break;
        }
    }

    // ---- input -----------------------------------------------------------------------------

    @Override
    protected void mouseClicked(int mx, int my, int button) throws IOException {
        if (button == 0 && click(mx, my)) return;
        super.mouseClicked(mx, my, button);
    }

    private boolean click(int mx, int my) {
        int x = px(), y = py();
        if (in(mx, my, x + W - 50, y + 10, 35, 35)) { close(); return true; }
        if (in(mx, my, x + PREV_X, y + PREV_Y, PREV_W, PREV_H)) { dragging = true; dragX = mx; return true; }
        for (int i = 0; i < TABS.length; i++) {
            if (in(mx, my, x + RX + i * TABS_W / 2, y + TABS_Y, TABS_W / 2, TABS_H)) { tab = i; return true; }
        }
        if (tab == 0) {
            for (int i = 0; i < CosmeticProfile.HAT_COUNT; i++) {
                if (in(mx, my, hatX(i), hatY(i), HAT_W, TILE_H)) {
                    Nelianoptions.cosmeticHat = i;
                    Nelianoptions.save();
                    return true;
                }
            }
        } else {
            for (int i = 0; i < EXTRAS.length; i++) {
                if (in(mx, my, toggleX(i), toggleY(), ToggleRenderer.getWidth(), ToggleRenderer.getHeight())) {
                    setExtra(i, !extraOn(i));
                    focusedExtra = i;
                    Nelianoptions.save();
                    return true;
                }
                if (in(mx, my, extraX(i), extraY(), EXTRA_W, TILE_H)) {
                    focusedExtra = i;
                    if (!extraOn(i)) { setExtra(i, true); Nelianoptions.save(); }
                    return true;
                }
            }
            int segW = POSE_SEG_W / POSES.length;
            for (int i = 0; i < POSES.length; i++) {
                if (in(mx, my, poseSegX() + i * segW, poseSegY(), segW, 22)) { Nelianoptions.cosmeticFlip = i; Nelianoptions.save(); return true; }
            }
        }
        int target = colorTarget();
        if (target >= 0) {
            boolean wings = target <= 1;
            for (int row = 0; row < (wings ? 2 : 1); row++) {
                for (int i = 0; i < COLORS.length; i++) {
                    if (in(mx, my, swatchX(i, wings) - 3, swatchRowY(row) - 3, SWATCH + 6, SWATCH + 6)) {
                        setColor(wings ? row : target, COLORS[i]);
                        Nelianoptions.save();
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    protected void mouseClickMove(int mx, int my, int button, long time) {
        if (dragging) {
            yawTarget -= (mx - dragX) * 1.3F;
            dragX = mx;
            return;
        }
        super.mouseClickMove(mx, my, button, time);
    }

    @Override
    protected void mouseReleased(int mx, int my, int state) {
        dragging = false;
        super.mouseReleased(mx, my, state);
    }

    private void close() {
        Nelianoptions.save();
        mc.displayGuiScreen(parent);
    }

    @Override
    protected void keyTyped(char ch, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) { close(); return; }
        super.keyTyped(ch, keyCode);
    }

    @Override public boolean doesGuiPauseGame() { return false; }
}

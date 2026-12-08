package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.animation.Spring;
import client.Nelian.cosmetics.CosmeticIconsState;
import client.Nelian.cosmetics.CosmeticPreview;
import client.Nelian.cosmetics.CosmeticProfile;
import client.Nelian.cosmetics.CosmeticSync;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * Cosmetics wardrobe, port of the 1.8.9 page: turntable preview of the player on the left; on the
 * right a Hats / Extras switch, item tiles with 3D icons, the pose row and a colour row for the
 * focused item. The player is a vanilla entity picture-in-picture (the cosmetics come from the
 * player layer); the icons are one {@link CosmeticIconsState}.
 */
public class GuiCosmeticsSettings extends FittedScreen {
    private static final int W = 720, H = 420;
    private static final int ACCENT = GuiStyle.Theme.TOGGLE_ON;
    private static final int[] COLORS = {0xFFFFFFFF, 0xFF2A2A2E, 0xFFE53935, 0xFFFF8F00, 0xFFFFC94A, 0xFF43A047,
            0xFF00BCD4, 0xFF2196F3, 0xFF3F51B5, 0xFF6F5FD0, 0xFFE91E63, 0xFF795548};
    private static final String[] TABS = {"Hats", "Extras"};
    private static final String[] EXTRAS = {"Dragon Wings", "Halo", "Cat Ears", "Scarf"};
    private static final int[] EXTRA_KINDS = {CosmeticPreview.WINGS, CosmeticPreview.HALO, CosmeticPreview.EARS, CosmeticPreview.SCARF};
    private static final String[] POSES = {"Normal", "Upside Down", "Spin"};

    // layout, relative to the panel (same numbers as 1.8.9)
    private static final int PREV_X = 16, PREV_Y = 16, PREV_W = 236, PREV_H = H - 32;
    private static final int RX = 272, RW = W - RX - 20;
    private static final int TABS_Y = 56, TABS_W = 200, TABS_H = 24;
    private static final int GRID_Y = 96, GAP = 10, TILE_H = 100;
    private static final int HAT_W = (RW - 3 * GAP) / 4, EXTRA_W = (RW - 3 * GAP) / 4;
    private static final int POSE_Y = GRID_Y + TILE_H + GAP, POSE_H = 34, POSE_SEG_W = 246;
    private static final int COLOR_Y = H - 96, SWATCH = 20, SWATCH_GAP = 10, ROW_LABEL_W = 44;
    private static final long OPEN_MS = 200L;
    private static final float REST_YAW = 30.0F;

    private final Screen parent;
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
    private double dragX;
    private float yawTarget = -25.0F;

    public GuiCosmeticsSettings(Screen parent) {
        super(Component.literal("Cosmetics"));
        this.parent = parent;
        Arrays.fill(hatYaw, REST_YAW);
        Arrays.fill(extraYaw, REST_YAW);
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

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---- drawing ---------------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (this.minecraft.level != null) this.renderBlurredBackground(g);
        else MenuBackground.draw(g, this.width, this.height, 1.0F);
    }

    @Override
    protected void renderFitted(GuiGraphics g, int mx, int my, float partialTicks) {
        long nowNs = System.nanoTime();
        float dt = Math.min(0.05F, (nowNs - lastFrame) / 1.0E9F);
        lastFrame = nowNs;
        tabSpring.target(tab).update(dt);
        yawSpring.target(yawTarget).update(dt);

        float t = Math.min(1.0F, (System.currentTimeMillis() - openTime) / (float) OPEN_MS);
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        float sc = 0.97F + 0.03F * ease;
        int x = px(), y = py();
        g.pose().pushMatrix();
        g.pose().translate(x + W / 2.0F, y + H / 2.0F);
        g.pose().scale(sc, sc);
        g.pose().translate(-(x + W / 2.0F), -(y + H / 2.0F));

        GuiStyle.drawBlurredPanel(g, x, y, W, H, 14, GuiStyle.Theme.PANEL);
        GuiStyle.drawTitle(g, "Cosmetics", x + RX, y + 22);
        int backX = x + W - 50, backY = y + 10;
        GuiStyle.drawBackButton(g, backX, backY, 35, in(mx, my, backX, backY, 35, 35));

        drawTabs(g, x + RX, y + TABS_Y, mx, my);
        if (tab == 0) drawHats(g, mx, my, dt, partialTicks);
        else drawExtras(g, mx, my, dt, partialTicks);
        drawColors(g, mx, my);
        drawPreview(g, x + PREV_X, y + PREV_Y, mx, my);

        g.pose().popMatrix();
    }

    private void drawTabs(GuiGraphics g, int x, int y, int mx, int my) {
        rect(g, x, y, TABS_W, TABS_H, TABS_H / 2.0F, 0x14FFFFFF, 0x0CFFFFFF);
        float half = TABS_W / 2.0F;
        rect(g, x + 2 + tabSpring.get() * half, y + 2, half - 4, TABS_H - 4, (TABS_H - 4) / 2.0F, ACCENT, 0);
        for (int i = 0; i < TABS.length; i++) {
            boolean active = tab == i;
            boolean hover = in(mx, my, x + (int) (i * half), y, (int) half, TABS_H);
            float tx = x + i * half + (half - Draw.width(TABS[i])) / 2.0F;
            Draw.text(g, TABS[i], tx, y + (TABS_H - 8) / 2.0F, active ? 0xFFFFFFFF : hover ? 0xFFE2E0EA : GuiStyle.Theme.DESC);
        }
    }

    private void drawHats(GuiGraphics g, int mx, int my, float dt, float partialTicks) {
        List<CosmeticIconsState.Icon> icons = new ArrayList<>();
        int ax = px() + RX, ay = py() + GRID_Y;
        for (int i = 0; i < CosmeticProfile.HAT_COUNT; i++) {
            int tx = hatX(i), ty = hatY(i);
            boolean hover = in(mx, my, tx, ty, HAT_W, TILE_H);
            hatYaw[i] = turn(hatYaw[i], hover, dt);
            tile(g, tx, ty, HAT_W, Nelianoptions.cosmeticHat == i, hover);
            label(g, CosmeticProfile.HAT_NAMES[i], tx, ty, HAT_W, Nelianoptions.cosmeticHat == i);
            icons.add(new CosmeticIconsState.Icon(i, tx + HAT_W / 2.0F - ax, ty + 36 - ay, 2.8F, hatYaw[i]));
        }
        submitIcons(g, icons, ax, ay, RW, 2 * TILE_H + GAP, partialTicks);
    }

    private void drawExtras(GuiGraphics g, int mx, int my, float dt, float partialTicks) {
        List<CosmeticIconsState.Icon> icons = new ArrayList<>();
        int ax = px() + RX, ay = py() + GRID_Y;
        for (int i = 0; i < EXTRAS.length; i++) {
            int tx = extraX(i), ty = extraY();
            boolean hover = in(mx, my, tx, ty, EXTRA_W, TILE_H);
            extraYaw[i] = turn(extraYaw[i], hover, dt);
            tile(g, tx, ty, EXTRA_W, focusedExtra == i, hover);
            label(g, EXTRAS[i], tx, ty, EXTRA_W, focusedExtra == i);
            toggles.draw(g, i, toggleX(i), toggleY(), extraOn(i), false, mx, my);
            int kind = EXTRA_KINDS[i];
            // wings are wider, the scarf needs the shoulders below the head
            float k = kind == CosmeticPreview.WINGS ? 2.0F : kind == CosmeticPreview.SCARF ? 2.1F : 2.8F;
            int top = kind == CosmeticPreview.WINGS ? 40 : kind == CosmeticPreview.SCARF ? 32 : 38;
            icons.add(new CosmeticIconsState.Icon(kind, tx + EXTRA_W / 2.0F - ax, ty + top - ay, k, extraYaw[i]));
        }

        int rx = px() + RX, ry = py() + POSE_Y;
        rect(g, rx, ry, RW, POSE_H, 8, GuiStyle.Theme.CARD, 0x0AFFFFFF);
        Draw.text(g, "Pose", rx + 12, ry + (POSE_H - 8) / 2.0F, GuiStyle.Theme.TEXT);
        int sx = poseSegX(), sy = poseSegY(), segW = POSE_SEG_W / POSES.length;
        rect(g, sx, sy, POSE_SEG_W, 22, 11, 0x14FFFFFF, 0);
        poseSpring.target(Nelianoptions.cosmeticFlip).update(dt);
        rect(g, sx + 2 + poseSpring.get() * segW, sy + 2, segW - 4, 18, 9, ACCENT, 0);
        for (int i = 0; i < POSES.length; i++) {
            boolean active = Nelianoptions.cosmeticFlip == i;
            int bx = sx + i * segW;
            boolean hover = in(mx, my, bx, sy, segW, 22);
            Draw.text(g, POSES[i], bx + (segW - Draw.width(POSES[i])) / 2.0F, sy + 7, active ? 0xFFFFFFFF : hover ? 0xFFE2E0EA : GuiStyle.Theme.DESC);
        }
        submitIcons(g, icons, ax, ay, RW, TILE_H, partialTicks);
    }

    /** One picture-in-picture pass for every icon of the tab (real pixels, so FittedScreen's scale is applied by hand). */
    private void submitIcons(GuiGraphics g, List<CosmeticIconsState.Icon> icons, int ax, int ay, int aw, int ah, float partialTicks) {
        float f = fit();
        List<CosmeticIconsState.Icon> real = new ArrayList<>();
        for (CosmeticIconsState.Icon i : icons) real.add(new CosmeticIconsState.Icon(i.kind(), i.cx() * f, i.cy() * f, i.k() * f, i.yaw()));
        int x0 = Math.round(ax * f), y0 = Math.round(ay * f);
        CosmeticProfile colors = CosmeticProfile.local();
        Identifier skin = skin();
        float time = ticks(partialTicks);
        int x1 = x0 + Math.round(aw * f), y1 = y0 + Math.round(ah * f);
        g.nelianSubmitPictureInPicture(scissor -> new CosmeticIconsState(real, colors, skin, time, x0, y0, x1, y1, scissor));
    }

    private void drawColors(GuiGraphics g, int mx, int my) {
        int x = px() + RX, y = py() + COLOR_Y;
        int target = colorTarget();
        String name = target < 0 ? null : target == 4 ? CosmeticProfile.HAT_NAMES[Nelianoptions.cosmeticHat] : target <= 1 ? "Dragon Wings" : target == 2 ? "Halo" : target == 3 ? "Cat Ears" : "Scarf";
        Draw.text(g, (name == null ? "Color" : "Color: " + name).toUpperCase(Locale.ROOT), x, y, GuiStyle.Theme.DESC);
        if (target < 0) {
            Draw.text(g, tab == 0 && Nelianoptions.cosmeticHat == 0 ? "Pick a hat to see its options." : "This item has its own colors.",
                    x, y + 22, GuiStyle.Theme.DESC);
            return;
        }
        if (target <= 1) {
            for (int row = 0; row < 2; row++) {
                Draw.text(g, row == 0 ? "Left" : "Right", x, swatchRowY(row) + 6, GuiStyle.Theme.DESC);
                swatches(g, row == 0 ? 0 : 1, row, true, mx, my);
            }
        } else {
            swatches(g, target, 0, false, mx, my);
        }
    }

    private void swatches(GuiGraphics g, int target, int row, boolean labelled, int mx, int my) {
        int current = colorOf(target) & 0xFFFFFF, y = swatchRowY(row);
        for (int i = 0; i < COLORS.length; i++) {
            int sx = swatchX(i, labelled);
            boolean selected = (COLORS[i] & 0xFFFFFF) == current;
            boolean hover = in(mx, my, sx - 3, y - 3, SWATCH + 6, SWATCH + 6);
            if (selected) {
                Draw.roundRect(g, sx - 4, y - 4, SWATCH + 8, SWATCH + 8, (SWATCH + 8) / 2.0F, 0xFFFFFFFF);
                Draw.roundRect(g, sx - 2, y - 2, SWATCH + 4, SWATCH + 4, (SWATCH + 4) / 2.0F, 0xFF1C1B22);
            } else if (hover) {
                Draw.roundRect(g, sx - 4, y - 4, SWATCH + 8, SWATCH + 8, (SWATCH + 8) / 2.0F, 0x40FFFFFF);
            }
            Draw.roundRect(g, sx, y, SWATCH, SWATCH, SWATCH / 2.0F, COLORS[i]);
        }
    }

    private void drawPreview(GuiGraphics g, int x, int y, int mx, int my) {
        rect(g, x, y, PREV_W, PREV_H, 12, 0x12FFFFFF, 0x10FFFFFF);
        int cx = x + PREV_W / 2;
        String name = this.minecraft.player != null ? this.minecraft.player.getName().getString() : this.minecraft.getUser().getName();
        Draw.text(g, name, cx - Draw.width(name) / 2.0F, y + 16, GuiStyle.Theme.TEXT);
        drawStatusPill(g, cx, y + 32);

        int feet = y + PREV_H - 44;
        Draw.roundRect(g, cx - 46, feet - 5, 92, 12, 6, 0x34000000);
        if (this.minecraft.player != null) drawPlayer(g, cx, feet, 86, yawSpring.get(), this.minecraft.player);
        String hint = "Drag to rotate";
        Draw.text(g, hint, cx - Draw.width(hint) / 2.0F, y + PREV_H - 22, in(mx, my, x, y, PREV_W, PREV_H) || dragging ? 0xFFB4B2BE : 0xFF6E6C78);
    }

    /** Player standing at (cx, feet), facing the viewer turned by {@code yaw} degrees. */
    private void drawPlayer(GuiGraphics g, int cx, int feet, float scale, float yaw, Entity player) {
        EntityRenderer<? super Entity, ?> renderer = this.minecraft.getEntityRenderDispatcher().getRenderer(player);
        EntityRenderState state = renderer.createRenderState(player, 1.0F);
        state.lightCoords = LightTexture.FULL_BRIGHT;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.nameTag = null;
        if (state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatar) {
            // the preview turns the body: let the cape hang straight like 1.8.9's LayerCape.flat
            avatar.nelianCape = null;
            avatar.capeFlap = avatar.capeLean = avatar.capeLean2 = 0.0F;
        }
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180.0F + yaw;
            living.yRot = 0.0F;
            living.xRot = 0.0F;
        }
        float f = fit();
        float h = state.boundingBoxHeight;
        float centerY = feet - h / 2.0F * scale;
        int half = 140;
        int x0 = Math.round((cx - PREV_W / 2.0F) * f), x1 = Math.round((cx + PREV_W / 2.0F) * f);
        int y0 = Math.round((centerY - half) * f), y1 = Math.round((centerY + half) * f);
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf camera = new Quaternionf().rotateX((float) Math.toRadians(-8.0));
        rotation.mul(camera);
        g.submitEntityRenderState(state, scale * f, new Vector3f(0.0F, h / 2.0F, 0.0F), rotation, camera, x0, y0, x1, y1);
    }

    private void drawStatusPill(GuiGraphics g, int cx, int y) {
        int dot;
        String text;
        switch (CosmeticSync.status()) {
            case SYNCED -> { dot = 0xFF4CAF50; text = "Visible to other players"; }
            case SYNCING -> { dot = 0xFFFFB300; text = "Syncing"; }
            case PRIVATE -> { dot = 0xFF7A7886; text = "Only visible to you"; }
            case FAILED -> { dot = 0xFFE53935; text = "Not synced"; }
            default -> { dot = 0xFF7A7886; text = "Shared when you join a server"; }
        }
        int w = Draw.width(text) + 24, x = cx - w / 2;
        Draw.roundRect(g, x, y, w, 16, 8, 0x14FFFFFF);
        Draw.roundRect(g, x + 8, y + 5, 6, 6, 3, dot);
        Draw.text(g, text, x + 18, y + 4, 0xFFC8C6D2);
    }

    /** Item icons turn while hovered and settle back to the resting three-quarter angle. */
    private static float turn(float yaw, boolean hover, float dt) {
        if (hover) return yaw + dt * 70.0F;
        float rest = REST_YAW + 360.0F * Math.round((yaw - REST_YAW) / 360.0F);
        return yaw + (rest - yaw) * Math.min(1.0F, dt * 6.0F);
    }

    private void tile(GuiGraphics g, int x, int y, int w, boolean selected, boolean hover) {
        if (selected) rect(g, x, y, w, TILE_H, 10, 0x5A6F5FD0, 0);
        else rect(g, x, y, w, TILE_H, 10, hover ? GuiStyle.Theme.CARD_HOVER : GuiStyle.Theme.CARD, 0x0AFFFFFF);
    }

    private void label(GuiGraphics g, String text, int x, int y, int w, boolean selected) {
        Draw.text(g, text, x + (w - Draw.width(text)) / 2.0F, y + TILE_H - 18, selected ? 0xFFFFFFFF : 0xFFBDBBC7);
    }

    /** Rounded rect with an optional 1px border (0 = none). */
    private static void rect(GuiGraphics g, float x, float y, float w, float h, float r, int fill, int border) {
        Draw.roundRect(g, x, y, w, h, r, fill);
        if (border != 0) Draw.roundRing(g, x, y, w, h, r, 1, border, border);
    }

    private Identifier skin() {
        return this.minecraft.player != null ? this.minecraft.player.getSkin().body().texturePath()
                : DefaultPlayerSkin.getDefaultSkin().body().texturePath();
    }

    private float ticks(float partialTicks) {
        return this.minecraft.player != null ? this.minecraft.player.tickCount + partialTicks : (System.currentTimeMillis() % 100000L) / 50.0F;
    }

    // ---- state -----------------------------------------------------------------------------

    /** Opens on the Extras tab (dev screen {@code cosmeticextras}). */
    GuiCosmeticsSettings extrasTab() {
        tab = 1;
        tabSpring.snap(1.0F);
        return this;
    }

    private static boolean extraOn(int i) {
        return switch (i) {
            case 0 -> Nelianoptions.cosmeticWings;
            case 1 -> Nelianoptions.cosmeticHalo;
            case 2 -> Nelianoptions.cosmeticEars;
            default -> Nelianoptions.cosmeticScarf;
        };
    }

    private static void setExtra(int i, boolean on) {
        switch (i) {
            case 0 -> Nelianoptions.cosmeticWings = on;
            case 1 -> Nelianoptions.cosmeticHalo = on;
            case 2 -> Nelianoptions.cosmeticEars = on;
            default -> Nelianoptions.cosmeticScarf = on;
        }
    }

    /** Colour slot shown in the colour row: 0/1 wings, 2 halo, 3 ears, 4 beanie, 5 scarf, -1 none. */
    private int colorTarget() {
        if (tab == 0) return Nelianoptions.cosmeticHat == CosmeticProfile.HAT_BEANIE ? 4 : -1;
        return focusedExtra == 0 ? 0 : focusedExtra == 1 ? 2 : focusedExtra == 2 ? 3 : 5;
    }

    private static int colorOf(int t) {
        return switch (t) {
            case 0 -> Nelianoptions.cosmeticWingLeftColor;
            case 1 -> Nelianoptions.cosmeticWingRightColor;
            case 2 -> Nelianoptions.cosmeticHaloColor;
            case 3 -> Nelianoptions.cosmeticEarColor;
            case 5 -> Nelianoptions.cosmeticScarfColor;
            default -> Nelianoptions.cosmeticHatColor;
        };
    }

    private static void setColor(int t, int c) {
        switch (t) {
            case 0 -> Nelianoptions.cosmeticWingLeftColor = c;
            case 1 -> Nelianoptions.cosmeticWingRightColor = c;
            case 2 -> Nelianoptions.cosmeticHaloColor = c;
            case 3 -> Nelianoptions.cosmeticEarColor = c;
            case 5 -> Nelianoptions.cosmeticScarfColor = c;
            default -> Nelianoptions.cosmeticHatColor = c;
        }
    }

    // ---- input -----------------------------------------------------------------------------

    @Override
    protected boolean mouseClickedFitted(MouseButtonEvent event, boolean doubleClick) {
        return event.button() == 0 && click(event.x(), event.y());
    }

    private boolean click(double mx, double my) {
        int x = px(), y = py();
        if (in(mx, my, x + W - 50, y + 10, 35, 35)) { onClose(); return true; }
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
    protected boolean mouseDraggedFitted(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return false;
        yawTarget -= (float) (event.x() - dragX) * 1.3F;
        dragX = event.x();
        return true;
    }

    @Override
    protected boolean mouseReleasedFitted(MouseButtonEvent event) {
        dragging = false;
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Nelianoptions.save();
        this.minecraft.setScreen(parent);
    }
}

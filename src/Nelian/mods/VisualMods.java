package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

/**
 * Settings and render hooks of the visual mods added in November 2026:
 * Block Overlay, Left Hand, Atmosphere, Hit Color, Item Physics, Particles and Overlay Tweaks.
 * On/off state lives in {@link Nelianoptions}; the sliders/colours below are saved by ModManager.
 */
public final class VisualMods {
    private VisualMods() { }

    private static Minecraft mc() { return Minecraft.getMinecraft(); }

    private static int rainbow(float speed, int alpha) {
        float hue = (System.currentTimeMillis() % 100000L) / 1000.0F * speed * 0.25F;
        return (alpha << 24) | (java.awt.Color.HSBtoRGB(hue % 1.0F, 0.75F, 1.0F) & 0xFFFFFF);
    }

    // ================================================================== Block Overlay

    public static final Setting.Color BO_OUTLINE = new Setting.Color("Outline Color", 0xCCFFFFFF);
    public static final Setting.Slider BO_WIDTH = new Setting.Slider("Outline Width", 2.5F, 1.0F, 6.0F, 0.5F);
    public static final Setting.Bool BO_FILL = new Setting.Bool("Fill Block", true);
    public static final Setting.Color BO_FILL_COLOR = new Setting.Color("Fill Color", 0x22FFFFFF);
    public static final Setting.Bool BO_RAINBOW = new Setting.Bool("Rainbow", false);
    public static final Setting.Slider BO_RAINBOW_SPEED = new Setting.Slider("Rainbow Speed", 1.0F, 0.2F, 4.0F, 0.1F);

    public static boolean blockOverlay() {
        return Nelianoptions.blockOverlayEnabled;
    }

    /** Draws the selection box of the looked-at block (box already offset to the camera). */
    public static void drawBlockOverlay(AxisAlignedBB box) {
        int outline = BO_OUTLINE.argb();
        int fill = BO_FILL_COLOR.argb();
        if (BO_RAINBOW.isOn()) {
            outline = rainbow(BO_RAINBOW_SPEED.getFloat(), (outline >>> 24) & 255);
            fill = (fill & 0xFF000000) | (rainbow(BO_RAINBOW_SPEED.getFloat(), 255) & 0xFFFFFF);
        }
        if (BO_FILL.isOn() && (fill >>> 24) != 0) {
            color(fill);
            fillBox(box);
        }
        if ((outline >>> 24) != 0) {
            color(outline);
            GL11.glLineWidth(BO_WIDTH.getFloat());
            client.Nelian.Render.venom.RenderGlobal.drawSelectionBoundingBox(box);
        }
        GL11.glLineWidth(2.0F);
        GlStateManager.color(0.0F, 0.0F, 0.0F, 0.4F);
    }

    private static void color(int argb) {
        GlStateManager.color(((argb >> 16) & 255) / 255.0F, ((argb >> 8) & 255) / 255.0F,
                (argb & 255) / 255.0F, ((argb >>> 24) & 255) / 255.0F);
    }

    private static void fillBox(AxisAlignedBB b) {
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        // bottom, top
        wr.pos(b.minX, b.minY, b.minZ).endVertex(); wr.pos(b.maxX, b.minY, b.minZ).endVertex();
        wr.pos(b.maxX, b.minY, b.maxZ).endVertex(); wr.pos(b.minX, b.minY, b.maxZ).endVertex();
        wr.pos(b.minX, b.maxY, b.minZ).endVertex(); wr.pos(b.minX, b.maxY, b.maxZ).endVertex();
        wr.pos(b.maxX, b.maxY, b.maxZ).endVertex(); wr.pos(b.maxX, b.maxY, b.minZ).endVertex();
        // north, south
        wr.pos(b.minX, b.minY, b.minZ).endVertex(); wr.pos(b.minX, b.maxY, b.minZ).endVertex();
        wr.pos(b.maxX, b.maxY, b.minZ).endVertex(); wr.pos(b.maxX, b.minY, b.minZ).endVertex();
        wr.pos(b.minX, b.minY, b.maxZ).endVertex(); wr.pos(b.maxX, b.minY, b.maxZ).endVertex();
        wr.pos(b.maxX, b.maxY, b.maxZ).endVertex(); wr.pos(b.minX, b.maxY, b.maxZ).endVertex();
        // west, east
        wr.pos(b.minX, b.minY, b.minZ).endVertex(); wr.pos(b.minX, b.minY, b.maxZ).endVertex();
        wr.pos(b.minX, b.maxY, b.maxZ).endVertex(); wr.pos(b.minX, b.maxY, b.minZ).endVertex();
        wr.pos(b.maxX, b.minY, b.minZ).endVertex(); wr.pos(b.maxX, b.maxY, b.minZ).endVertex();
        wr.pos(b.maxX, b.maxY, b.maxZ).endVertex(); wr.pos(b.maxX, b.minY, b.maxZ).endVertex();
        boolean cull = GlStateManager.isCullEnabled();
        GlStateManager.disableCull();
        t.draw();
        if (cull) GlStateManager.enableCull();
    }

    // ================================================================== Left Hand

    public static boolean leftHand() {
        return Nelianoptions.leftHandEnabled;
    }

    /** Mirrors the first person hand/item. Call right after the hand's pushMatrix. */
    public static boolean beginLeftHand(boolean isMap) {
        if (!leftHand() || isMap) return false;
        GlStateManager.scale(-1.0F, 1.0F, 1.0F);
        GlStateManager.cullFace(GL11.GL_FRONT);
        return true;
    }

    public static void endLeftHand(boolean mirrored) {
        if (mirrored) GlStateManager.cullFace(GL11.GL_BACK);
    }

    // ================================================================== Atmosphere

    public static final Setting.Mode AT_WEATHER = new Setting.Mode("Weather", "Server", "Server", "Clear", "Rain", "Thunder", "Snow");
    public static final Setting.Mode AT_FOG = new Setting.Mode("Fog", "Default", "Default", "Light", "Off");
    public static final Setting.Bool AT_TINT = new Setting.Bool("Color Tint", false);
    public static final Setting.Color AT_TINT_COLOR = new Setting.Color("Tint Color", 0x55FF9A5A);

    private static float rainLevel = -1.0F, thunderLevel = -1.0F;
    private static long weatherNanos;

    private static boolean weatherForced() {
        if (!Nelianoptions.atmosphereEnabled || AT_WEATHER.is("Server")) return false;
        // no forced rain in the Nether and the End
        World world = mc().theWorld;
        return world == null || world.provider.isSurfaceWorld();
    }

    /** Smoothly approaches the forced weather instead of jumping. */
    private static void stepWeather(float vanillaRain, float vanillaThunder) {
        long now = System.nanoTime();
        float dt = weatherNanos == 0L ? 0.0F : Math.min(0.25F, (now - weatherNanos) / 1.0E9F);
        weatherNanos = now;
        float rainTarget = AT_WEATHER.is("Clear") ? 0.0F : 1.0F;
        float thunderTarget = AT_WEATHER.is("Thunder") ? 1.0F : 0.0F;
        if (rainLevel < 0.0F) { rainLevel = vanillaRain; thunderLevel = vanillaThunder; }
        float k = 1.0F - (float) Math.exp(-dt * 1.5F);
        rainLevel += (rainTarget - rainLevel) * k;
        thunderLevel += (thunderTarget - thunderLevel) * k;
    }

    /** Client world rain strength (World.getRainStrength). */
    public static float rainStrength(World world, float vanilla) {
        if (!world.isRemote) return vanilla;
        if (!weatherForced()) { rainLevel = -1.0F; return vanilla; }
        stepWeather(vanilla, 0.0F);
        return rainLevel;
    }

    /** Client world thunder strength before the rain multiplier. */
    public static float thunderStrength(World world, float vanilla) {
        if (!world.isRemote || !weatherForced()) return vanilla;
        return thunderLevel < 0.0F ? vanilla : thunderLevel;
    }

    /** Whether a column may show weather at all (vanilla: the biome can rain or snow). */
    public static boolean biomeHasWeather(boolean vanilla) {
        return vanilla || weatherForced();
    }

    /** true = rain, false = snow at this spot. */
    public static boolean isRain(boolean vanilla) {
        if (!weatherForced()) return vanilla;
        if (AT_WEATHER.is("Snow")) return false;
        return true;
    }

    /** Called at the end of standard (air) fog setup. */
    public static void applyFog(float farPlane) {
        if (!Nelianoptions.atmosphereEnabled || AT_FOG.is("Default")) return;
        if (AT_FOG.is("Light")) {
            GlStateManager.setFogStart(farPlane * 0.9F);
            GlStateManager.setFogEnd(farPlane * 1.3F);
        } else {
            GlStateManager.setFogStart(farPlane * 6.0F);
            GlStateManager.setFogEnd(farPlane * 8.0F);
        }
    }

    private static boolean tintActive() {
        if (!Nelianoptions.atmosphereEnabled || !AT_TINT.isOn()) return false;
        EntityPlayerSP p = mc().thePlayer;
        return p == null || (!p.isInWater() && !p.isInLava());
    }

    /** Tints fog/clear colour; returns {r, g, b}. */
    public static float[] tintFog(float r, float g, float b) {
        if (!tintActive()) return null;
        int c = AT_TINT_COLOR.argb();
        float k = ((c >>> 24) & 255) / 255.0F;
        return new float[] {
                r + (((c >> 16) & 255) / 255.0F * brightness(r, g, b) * 1.4F - r) * k,
                g + (((c >> 8) & 255) / 255.0F * brightness(r, g, b) * 1.4F - g) * k,
                b + ((c & 255) / 255.0F * brightness(r, g, b) * 1.4F - b) * k };
    }

    private static float brightness(float r, float g, float b) {
        return Math.min(1.0F, Math.max(r, Math.max(g, b)));
    }

    /** World.getSkyColor on the client. */
    public static Vec3 tintSky(World world, float r, float g, float b) {
        if (world.isRemote) {
            float[] t = tintFog(r, g, b);
            if (t != null) return new Vec3(t[0], t[1], t[2]);
        }
        return new Vec3(r, g, b);
    }

    // ================================================================== Hit Color

    public static final Setting.Color HC_COLOR = new Setting.Color("Hit Color", 0x4DFF0000);
    public static final Setting.Bool HC_RAINBOW = new Setting.Bool("Rainbow", false);

    /** Colour of the damage flash as {r, g, b, a}, or null for vanilla. */
    public static float[] hitColor() {
        if (!Nelianoptions.hitColorEnabled) return null;
        int c = HC_COLOR.argb();
        if (HC_RAINBOW.isOn()) c = rainbow(1.0F, (c >>> 24) & 255);
        return new float[] { ((c >> 16) & 255) / 255.0F, ((c >> 8) & 255) / 255.0F, (c & 255) / 255.0F, ((c >>> 24) & 255) / 255.0F };
    }

    // ================================================================== Item Physics

    public static final Setting.Slider IP_SPIN = new Setting.Slider("Spin Speed", 1.0F, 0.0F, 3.0F, 0.1F);

    public static boolean itemPhysics() {
        return Nelianoptions.itemPhysicsEnabled;
    }

    /**
     * Replaces the floating/spinning ground item transform: items lie flat on the ground,
     * blocks sit on it, and both tumble while in the air.
     */
    public static void itemPhysicsTransform(EntityItem item, double x, double y, double z, float partialTicks,
                                            boolean block, float groundScaleY) {
        float yaw = item.hoverStart * (180.0F / (float) Math.PI);
        float spin = item.onGround || item.isInWater() ? 0.0F : ((float) item.getAge() + partialTicks) * 12.0F * IP_SPIN.getFloat();
        if (block) {
            GlStateManager.translate((float) x, (float) y + 0.25F * groundScaleY - 0.06F, (float) z);
            GlStateManager.rotate(yaw + spin, 0.0F, 1.0F, 0.0F);
        } else {
            GlStateManager.translate((float) x, (float) y + 0.03F, (float) z);
            GlStateManager.rotate(yaw, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(90.0F + spin, 1.0F, 0.0F, 0.0F);
            GlStateManager.translate(0.0F, -0.06F, 0.0F);
        }
    }

    // ================================================================== Particles

    public static final Setting.Slider PT_MULTIPLIER = new Setting.Slider("Multiplier", 2.0F, 1.0F, 10.0F, 1.0F);
    public static final Setting.Bool PT_ALWAYS_CRIT = new Setting.Bool("Always Crits", false);
    public static final Setting.Bool PT_ALWAYS_SHARP = new Setting.Bool("Always Sharpness", false);

    /** After the local player attacks an entity: more (or always) crit/sharpness particles. */
    public static void onAttack(Entity target) {
        if (!Nelianoptions.particlesEnabled || target == null || !(target instanceof EntityLivingBase)) return;
        Minecraft mc = mc();
        EntityPlayerSP p = mc.thePlayer;
        if (p == null) return;
        boolean naturalCrit = p.fallDistance > 0.0F && !p.onGround && !p.isOnLadder() && !p.isInWater()
                && !p.isPotionActive(Potion.blindness) && p.ridingEntity == null;
        boolean naturalSharp = EnchantmentHelper.getModifierForCreature(p.getHeldItem(),
                ((EntityLivingBase) target).getCreatureAttribute()) > 0.0F;
        int m = PT_MULTIPLIER.getInt();
        int crits = naturalCrit ? m - 1 : (PT_ALWAYS_CRIT.isOn() ? m : 0);
        int sharp = naturalSharp ? m - 1 : (PT_ALWAYS_SHARP.isOn() ? m : 0);
        for (int i = 0; i < crits; i++) mc.effectRenderer.emitParticleAtEntity(target, EnumParticleTypes.CRIT);
        for (int i = 0; i < sharp; i++) mc.effectRenderer.emitParticleAtEntity(target, EnumParticleTypes.CRIT_MAGIC);
    }

    // ================================================================== Overlay Tweaks

    public static final Setting.Slider OT_FIRE_HEIGHT = new Setting.Slider("Fire Height", 50.0F, 0.0F, 100.0F, 5.0F);
    public static final Setting.Slider OT_FIRE_OPACITY = new Setting.Slider("Fire Opacity", 90.0F, 10.0F, 100.0F, 5.0F);
    public static final Setting.Bool OT_HIDE_PUMPKIN = new Setting.Bool("Hide Pumpkin Overlay", true);
    public static final Setting.Bool OT_HIDE_WATER = new Setting.Bool("Hide Water Overlay", false);

    /** Vertical offset of the first person fire (0 = vanilla). */
    public static float fireOffset() {
        if (!Nelianoptions.overlayTweaksEnabled) return 0.0F;
        return -(1.0F - OT_FIRE_HEIGHT.getFloat() / 100.0F) * 0.45F;
    }

    public static float fireAlpha() {
        return Nelianoptions.overlayTweaksEnabled ? OT_FIRE_OPACITY.getFloat() / 100.0F : 0.9F;
    }

    public static boolean hidePumpkin() {
        return Nelianoptions.overlayTweaksEnabled && OT_HIDE_PUMPKIN.isOn();
    }

    public static boolean hideWater() {
        return Nelianoptions.overlayTweaksEnabled && OT_HIDE_WATER.isOn();
    }

    // ================================================================== 1.7 Animations

    public static final Setting.Bool OA_BLOCKHIT = new Setting.Bool("Block Hitting", true);
    public static final Setting.Bool OA_USE_SWING = new Setting.Bool("Swing While Eating & Bow", true);
    public static final Setting.Bool OA_ROD = new Setting.Bool("1.7 Rod Position", true);
    public static final Setting.Bool OA_ARMOR = new Setting.Bool("Red Armor On Hit", true);
    public static final Setting.Bool OA_THIRD_PERSON = new Setting.Bool("1.7 Third Person Block", true);

    private static boolean old(Setting.Bool option) {
        return Nelianoptions.oldAnimationsEnabled && option.isOn();
    }

    public static boolean blockHit() { return old(OA_BLOCKHIT); }
    public static boolean useSwing() { return old(OA_USE_SWING); }
    public static boolean oldRod() { return old(OA_ROD); }
    public static boolean redArmor() { return old(OA_ARMOR); }
    public static boolean thirdPersonBlock() { return old(OA_THIRD_PERSON); }

    /**
     * Left click while blocking/eating/drawing: swing the arm on this client only, like 1.7.
     * No packet is sent, so the server sees exactly what vanilla 1.8 sends.
     */
    public static void localSwing() {
        if (!blockHit() && !useSwing()) return;
        EntityPlayerSP p = mc().thePlayer;
        if (p == null || p.getItemInUse() == null) return;
        boolean blocking = p.getItemInUse().getItemUseAction() == net.minecraft.item.EnumAction.BLOCK;
        if (blocking ? !blockHit() : !useSwing()) return;
        if (!p.isSwingInProgress || p.swingProgressInt >= p.getArmSwingAnimationEnd() / 2 || p.swingProgressInt < 0) {
            p.swingProgressInt = -1;
            p.isSwingInProgress = true;
        }
    }

    /**
     * Called every tick while attack is held and an item is in use: keeps swinging (each swing
     * restarts once the previous one is half done, like holding left click on a block) and, when
     * looking at a block, shows its hit particles. Client side only; nothing is sent.
     */
    public static void holdPunch(net.minecraft.util.MovingObjectPosition target) {
        EntityPlayerSP p = mc().thePlayer;
        if (p == null || p.getItemInUse() == null) return;
        boolean blocking = p.getItemInUse().getItemUseAction() == net.minecraft.item.EnumAction.BLOCK;
        if (blocking ? !blockHit() : !useSwing()) return;
        localSwing();
        if (target != null && target.typeOfHit == net.minecraft.util.MovingObjectPosition.MovingObjectType.BLOCK
                && mc().theWorld.getBlockState(target.getBlockPos()).getBlock().getMaterial() != net.minecraft.block.material.Material.air) {
            mc().effectRenderer.addBlockHitEffects(target.getBlockPos(), target.sideHit);
        }
    }

    /** First person: 1.7 fishing rod placement (applied before the item model is drawn). */
    public static void rodTransform(net.minecraft.item.ItemStack stack) {
        if (oldRod() && stack != null && stack.getItem() instanceof net.minecraft.item.ItemFishingRod) {
            GlStateManager.translate(0.08F, -0.027F, -0.33F);
            GlStateManager.scale(0.93F, 1.0F, 1.0F);
        }
    }

    // ================================================================== FOV Mod

    public static final Setting.Slider FOV_MOVEMENT = new Setting.Slider("Speed & Sprint FOV", 0.0F, 0.0F, 100.0F, 5.0F);
    public static final Setting.Bool FOV_FLYING = new Setting.Bool("Flying FOV", false);
    public static final Setting.Bool FOV_BOW = new Setting.Bool("Bow Zoom", true);

    /** Scales the FOV change from speed, sprint and slowness (1 = no change). */
    public static float fovMovement(float modifier, boolean flying) {
        if (!Nelianoptions.fovModEnabled) return modifier;
        if (flying && !FOV_FLYING.isOn()) modifier /= 1.1F;
        return 1.0F + (modifier - 1.0F) * FOV_MOVEMENT.getFloat() / 100.0F;
    }

    public static float fovBow(float factor) {
        return Nelianoptions.fovModEnabled && !FOV_BOW.isOn() ? 1.0F : factor;
    }

    // ================================================================== 2D Items

    public static boolean flatItems() {
        return Nelianoptions.flatItemsEnabled;
    }

    /** Dropped flat items face the camera instead of spinning. */
    public static void faceCamera() {
        GlStateManager.rotate(180.0F - mc().getRenderManager().playerViewY, 0.0F, 1.0F, 0.0F);
    }

    // ================================================================== Shiny Pots

    public static final Setting.Slider SP_STRENGTH = new Setting.Slider("Glint Strength", 100.0F, 30.0F, 100.0F, 5.0F);
    public static final Setting.Bool SP_POTION_COLOR = new Setting.Bool("Potion Color Glint", true);

    /** Item whose glint RenderItem is drawing right now (set around renderEffect). */
    public static net.minecraft.item.ItemStack glintStack;

    /** Glint colour for the current item (vanilla: -8372020, a purple). */
    public static int glintColor(int vanilla) {
        net.minecraft.item.ItemStack s = glintStack;
        if (!Nelianoptions.shinyPotsEnabled || s == null || !(s.getItem() instanceof net.minecraft.item.ItemPotion)) return vanilla;
        int rgb = SP_POTION_COLOR.isOn() ? s.getItem().getColorFromItemStack(s, 0) & 0xFFFFFF : vanilla & 0xFFFFFF;
        float k = SP_STRENGTH.getFloat() / 100.0F;
        int r = Math.min(255, Math.round(((rgb >> 16) & 255) * 1.3F * k));
        int g = Math.min(255, Math.round(((rgb >> 8) & 255) * 1.3F * k));
        int b = Math.min(255, Math.round((rgb & 255) * 1.3F * k));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}

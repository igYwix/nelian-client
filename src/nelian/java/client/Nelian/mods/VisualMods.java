package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Visual mods of the 1.21 port, same settings (names, defaults, ranges) as the 1.8.9 class so the
 * saved values carry over: Left Hand, Hit Color, Particles, Overlay Tweaks, FOV Mod. The others
 * (Block Overlay, Atmosphere, Item Physics, 1.7 Animations, Shiny Pots, 2D Items) are listed in
 * PORTING.md.
 */
public final class VisualMods {
    private VisualMods() { }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static int rainbow(float speed, int alpha) {
        float hue = (System.currentTimeMillis() % 100000L) / 1000.0F * speed * 0.25F;
        return (alpha << 24) | (java.awt.Color.HSBtoRGB(hue % 1.0F, 0.75F, 1.0F) & 0xFFFFFF);
    }

    /** Every client tick. */
    public static void tick(Minecraft mc) {
        int color = 0xB3FF0000;
        if (Nelianoptions.hitColorEnabled) {
            // 1.8.9 alpha = strength of the flash; the 1.21 overlay alpha = weight of the entity's own colour
            int c = hitColorArgb();
            color = ((255 - ((c >>> 24) & 255)) << 24) | (c & 0xFFFFFF);
        }
        mc.gameRenderer.overlayTexture().nelianSetHitColor(color);
    }

    // ================================================================== Block Overlay (32)

    public static final Setting.Color BO_OUTLINE = new Setting.Color("Outline Color", 0xCCFFFFFF);
    public static final Setting.Slider BO_WIDTH = new Setting.Slider("Outline Width", 2.5F, 1.0F, 6.0F, 0.5F);
    public static final Setting.Bool BO_FILL = new Setting.Bool("Fill Block", true);
    public static final Setting.Color BO_FILL_COLOR = new Setting.Color("Fill Color", 0x22FFFFFF);
    public static final Setting.Bool BO_RAINBOW = new Setting.Bool("Rainbow", false);
    public static final Setting.Slider BO_RAINBOW_SPEED = new Setting.Slider("Rainbow Speed", 1.0F, 0.2F, 4.0F, 0.1F);

    static int rainbowColor(float speed, int alpha) {
        return rainbow(speed, alpha);
    }

    // ================================================================== Hit Color (35)

    public static final Setting.Color HC_COLOR = new Setting.Color("Hit Color", 0x4DFF0000);
    public static final Setting.Bool HC_RAINBOW = new Setting.Bool("Rainbow", false);

    private static int hitColorArgb() {
        int c = HC_COLOR.argb();
        if (HC_RAINBOW.isOn()) c = rainbow(1.0F, (c >>> 24) & 255);
        return c;
    }

    // ================================================================== Particles (37)

    public static final Setting.Slider PT_MULTIPLIER = new Setting.Slider("Multiplier", 2.0F, 1.0F, 10.0F, 1.0F);
    public static final Setting.Bool PT_ALWAYS_CRIT = new Setting.Bool("Always Crits", false);
    public static final Setting.Bool PT_ALWAYS_SHARP = new Setting.Bool("Always Sharpness", false);

    /** Right before the local player attacks an entity (the attack resets the strength read here): more (or always) crit and sharpness particles. */
    public static void onAttack(Entity target) {
        if (!Nelianoptions.particlesEnabled || !(target instanceof LivingEntity)) return;
        Minecraft mc = mc();
        LocalPlayer p = mc.player;
        if (p == null) return;
        boolean naturalCrit = p.fallDistance > 0.0F && !p.onGround() && !p.onClimbable() && !p.isInWater()
                && !p.hasEffect(MobEffects.BLINDNESS) && !p.isPassenger()
                && !p.isSprinting() && p.getAttackStrengthScale(0.5F) > 0.9F; // 1.9+ crit rules
        boolean naturalSharp = hasDamageEnchant(p.getMainHandItem(), target);
        int m = PT_MULTIPLIER.getInt();
        int crits = naturalCrit ? m - 1 : (PT_ALWAYS_CRIT.isOn() ? m : 0);
        int sharp = naturalSharp ? m - 1 : (PT_ALWAYS_SHARP.isOn() ? m : 0);
        for (int i = 0; i < crits; i++) mc.particleEngine.createTrackingEmitter(target, ParticleTypes.CRIT);
        for (int i = 0; i < sharp; i++) mc.particleEngine.createTrackingEmitter(target, ParticleTypes.ENCHANTED_HIT);
    }

    private static boolean hasDamageEnchant(ItemStack stack, Entity target) {
        ItemEnchantments ench = stack.getEnchantments();
        for (var holder : ench.keySet()) {
            if (holder.is(Enchantments.SHARPNESS)) return true;
            if (holder.is(Enchantments.SMITE) && target.getType().is(EntityTypeTags.SENSITIVE_TO_SMITE)) return true;
            if (holder.is(Enchantments.BANE_OF_ARTHROPODS) && target.getType().is(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS)) return true;
        }
        return false;
    }

    // ================================================================== Overlay Tweaks (38)

    public static final Setting.Slider OT_FIRE_HEIGHT = new Setting.Slider("Fire Height", 50.0F, 0.0F, 100.0F, 5.0F);
    public static final Setting.Slider OT_FIRE_OPACITY = new Setting.Slider("Fire Opacity", 90.0F, 10.0F, 100.0F, 5.0F);
    public static final Setting.Bool OT_HIDE_PUMPKIN = new Setting.Bool("Hide Pumpkin Overlay", true);
    public static final Setting.Bool OT_HIDE_WATER = new Setting.Bool("Hide Water Overlay", false);
    public static final Setting.Bool OT_LOWER_SHIELD = new Setting.Bool("Lower Shield", false);
    public static final Setting.Slider OT_SHIELD_HEIGHT = new Setting.Slider("Shield Height", 60.0F, 0.0F, 100.0F, 5.0F);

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

    /**
     * First person: moves a held shield down so it covers less of the view, also while blocking
     * (100% = vanilla height). Called right before the item is drawn in {@code ItemInHandRenderer.renderArmWithItem}.
     */
    public static void lowerShield(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.world.item.ItemStack stack) {
        if (!Nelianoptions.overlayTweaksEnabled || !OT_LOWER_SHIELD.isOn() || !(stack.getItem() instanceof net.minecraft.world.item.ShieldItem)) return;
        pose.translate(0.0F, -(1.0F - OT_SHIELD_HEIGHT.getFloat() / 100.0F) * 0.4F, 0.0F);
    }

    // ================================================================== FOV Mod (45)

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
}

package client.Nelian.mods;

import client.Nelian.Nelianoptions;
import client.Nelian.mods.core.Setting;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Shield Status (mod 48): colours shields by their state, like the Fabric "Shield Status" mods.
 * Green = ready (or blocking), yellow = raised but not blocking yet (the shield's block delay),
 * red = disabled by an axe; with "Fade To Green" the red turns green over the cooldown, so you can
 * see when it comes back. Your own shield in first and third person; other players' shields in
 * third person ("Other Players"). The hotbar keeps vanilla's cooldown sweep.
 *
 * Your own cooldown is the real one (the server sends it). Other players' cooldowns are never
 * sent, so, like those mods, an axe hit is detected from the shield-break sound the server plays
 * at the defender's position ({@code ClientPacketListener.handleSoundEvent} → {@link #sound}): the
 * nearest other player there counts as disabled for the vanilla axe time, 5 seconds.
 *
 * Hooks: {@code SpecialModelWrapper.update} passes the item's holder ({@link #owner});
 * {@code ShieldSpecialRenderer.extractArgument} → {@link #argument} wraps the component map with
 * the colour; {@code ShieldSpecialRenderer.submit} then draws the shield from a greyscale copy of
 * its texture times that colour ({@link #color}, {@link #greyTexture}), as Walksy's mod does. The colour travels in the argument because
 * {@code submit} only sees the display context, not the holder.
 */
public final class ShieldStatus {
    public static final Setting.Color READY = new Setting.Color("Ready Color", 0xFF3CDC5A);
    public static final Setting.Color RAISING = new Setting.Color("Raising Color", 0xFFF0C83C);
    public static final Setting.Color DISABLED = new Setting.Color("Disabled Color", 0xFFE04040);
    public static final Setting.Bool FADE = new Setting.Bool("Fade To Green", true);
    public static final Setting.Bool SHOW_READY = new Setting.Bool("Show When Ready", true);
    public static final Setting.Bool THIRD_PERSON = new Setting.Bool("Third Person", true);
    public static final Setting.Bool OTHERS = new Setting.Bool("Other Players", true);

    /** Vanilla axe: disable_blocking_for_seconds 5 × shield disable_cooldown_scale 1. */
    private static final int AXE_TICKS = 100;
    private static final double SOUND_MATCH_SQ = 1.5 * 1.5;
    private static final Map<UUID, Long> DISABLED_UNTIL = new HashMap<>();

    private static @Nullable ItemOwner owner;

    private ShieldStatus() { }

    /** {@code SpecialModelWrapper.update}: the entity holding the item being extracted (null outside). */
    public static void owner(@Nullable ItemOwner itemOwner) {
        owner = itemOwner;
    }

    /** {@code ClientPacketListener.handleSoundEvent}: a shield-break sound marks the player it was played at. */
    public static void sound(Holder<SoundEvent> sound, double x, double y, double z) {
        if (!Nelianoptions.shieldStatusEnabled || !sound.is(SoundEvents.SHIELD_BREAK.key())) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        AbstractClientPlayer best = null;
        double bestDist = SOUND_MATCH_SQ;
        for (AbstractClientPlayer p : level.players()) {
            if (p == mc.player) continue;
            double d = p.distanceToSqr(x, y, z);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        if (best != null) {
            DISABLED_UNTIL.values().removeIf(t -> t < level.getGameTime());
            DISABLED_UNTIL.put(best.getUUID(), level.getGameTime() + AXE_TICKS);
        }
    }

    /** {@code ShieldSpecialRenderer.extractArgument}. */
    public static DataComponentMap argument(ItemStack stack) {
        DataComponentMap map = stack.immutableComponents();
        if (!Nelianoptions.shieldStatusEnabled || owner == null) return map;
        Minecraft mc = Minecraft.getInstance();
        LivingEntity holder = owner.asLivingEntity();
        if (!(holder instanceof Player player) || mc.player == null) return map;
        boolean self = player == mc.player;
        if (!self && !OTHERS.isOn()) return map;
        if (!ItemStack.isSameItem(stack, player.getMainHandItem()) && !ItemStack.isSameItem(stack, player.getOffhandItem())) return map;
        int rgb = self ? ownColor(mc.player, stack) : otherColor(player, stack);
        if (rgb == 0) return map;
        return new Tinted(map, 0xFF000000 | rgb, self);
    }

    private static float partialTick() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
    }

    private static int ownColor(LocalPlayer player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(stack)) {
            return disabledColor(player.getCooldowns().getCooldownPercent(stack, partialTick()));
        }
        return usingColor(player, stack);
    }

    private static int otherColor(Player player, ItemStack stack) {
        Long until = DISABLED_UNTIL.get(player.getUUID());
        if (until != null) {
            float left = (until - (player.level().getGameTime() + partialTick())) / (float) AXE_TICKS;
            if (left > 0.0F) return disabledColor(Math.min(1.0F, left));
        }
        return usingColor(player, stack);
    }

    private static int disabledColor(float left) {
        return FADE.isOn() ? mix(READY.argb(), DISABLED.argb(), left) : DISABLED.argb();
    }

    private static int usingColor(Player player, ItemStack stack) {
        boolean raised = player.isUsingItem() && ItemStack.isSameItem(player.getUseItem(), stack);
        if (raised && !player.isBlocking()) return RAISING.argb();
        return SHOW_READY.isOn() ? READY.argb() : 0;
    }

    /** {@code ShieldSpecialRenderer.submit}: ARGB of the overlay, or 0 for none. */
    public static int color(@Nullable DataComponentMap argument, ItemDisplayContext context) {
        if (!(argument instanceof Tinted t) || !Nelianoptions.shieldStatusEnabled) return 0;
        if (context.firstPerson()) return t.color;
        boolean thirdPerson = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (thirdPerson && (!t.self || THIRD_PERSON.isOn())) return t.color;
        return 0;
    }

    private static final Map<net.minecraft.resources.Identifier, net.minecraft.resources.Identifier> GREY = new HashMap<>();

    /**
     * Greyscale copy of a shield texture ({@code entity/shield_base_nopattern} → its png), so the
     * status colour multiplies into a clean tint. Falls back to the original texture.
     */
    public static net.minecraft.resources.Identifier greyTexture(net.minecraft.resources.Identifier sprite) {
        return GREY.computeIfAbsent(sprite, s -> {
            net.minecraft.resources.Identifier png = s.withPath(p -> "textures/" + p + ".png");
            net.minecraft.resources.Identifier grey = s.withPath(p -> "nelian/shield_status/" + p.replace('/', '_'));
            try (java.io.InputStream in = Minecraft.getInstance().getResourceManager().open(png);
                 com.mojang.blaze3d.platform.NativeImage img = com.mojang.blaze3d.platform.NativeImage.read(in)) {
                com.mojang.blaze3d.platform.NativeImage out = new com.mojang.blaze3d.platform.NativeImage(img.getWidth(), img.getHeight(), false);
                for (int y = 0; y < img.getHeight(); y++) {
                    for (int x = 0; x < img.getWidth(); x++) {
                        int argb = img.getPixel(x, y);
                        int g = Math.round(((argb >> 16) & 255) * 0.299F + ((argb >> 8) & 255) * 0.587F + (argb & 255) * 0.114F);
                        out.setPixel(x, y, (argb & 0xFF000000) | g << 16 | g << 8 | g);
                    }
                }
                Minecraft.getInstance().getTextureManager().register(grey, new net.minecraft.client.renderer.texture.DynamicTexture(grey::toString, out));
                return grey;
            } catch (Exception e) {
                return png;
            }
        });
    }

    private static int mix(int a, int b, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    /** The shield's components plus the overlay colour (a record, so equal states keep GUI item caching). */
    private record Tinted(DataComponentMap map, int color, boolean self) implements DataComponentMap {
        @Override
        public <T> @Nullable T get(DataComponentType<? extends T> type) {
            return map.get(type);
        }

        @Override
        public Set<DataComponentType<?>> keySet() {
            return map.keySet();
        }
    }
}

package client.Nelian.gui;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.ProfileResult;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Player faces for the account screens. The profile (with its skin texture) is fetched once per
 * UUID in the background; until then, and for offline accounts, the default skin for that UUID is
 * drawn.
 */
public final class HeadCache {
    private static final Map<UUID, PlayerSkin> SKINS = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> LOADING = new ConcurrentHashMap<>();

    private HeadCache() { }

    /** uuid: undashed or dashed Microsoft profile id; null = offline (Steve/Alex for the name). */
    public static void draw(GuiGraphics g, String uuid, String offlineName, int x, int y, int size, float alpha) {
        UUID id = parse(uuid);
        PlayerSkin skin;
        if (id == null) {
            String name = offlineName == null ? "Player" : offlineName;
            skin = DefaultPlayerSkin.get(UUIDUtil.createOfflinePlayerUUID(name));
        } else {
            skin = SKINS.get(id);
            if (skin == null) {
                load(id);
                skin = DefaultPlayerSkin.get(id);
            }
        }
        PlayerFaceRenderer.draw(g, skin, x, y, size, Draw.alpha(0xFFFFFFFF, alpha));
    }

    private static UUID parse(String uuid) {
        if (uuid == null || uuid.isEmpty()) return null;
        try {
            String s = uuid.replace("-", "");
            if (s.length() != 32) return null;
            return UUID.fromString(s.substring(0, 8) + "-" + s.substring(8, 12) + "-" + s.substring(12, 16) + "-"
                    + s.substring(16, 20) + "-" + s.substring(20));
        } catch (Exception e) {
            return null;
        }
    }

    private static void load(UUID id) {
        if (LOADING.putIfAbsent(id, Boolean.TRUE) != null) return;
        Minecraft mc = Minecraft.getInstance();
        CompletableFuture.supplyAsync(() -> {
            ProfileResult r = mc.services().sessionService().fetchProfile(id, false);
            return r != null ? r.profile() : new GameProfile(id, "");
        }, Util.nonCriticalIoPool()).thenCompose(profile -> mc.getSkinManager().get(profile))
                .thenAccept((Optional<PlayerSkin> skin) -> skin.ifPresent(s -> SKINS.put(id, s)))
                .exceptionally(t -> null);
    }
}

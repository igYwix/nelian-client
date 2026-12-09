package client.Nelian.cosmetics;

import client.Nelian.BadgeManager;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.network.NetworkPlayerInfo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shares cosmetics between Nelian players through the badge presence node in Firebase:
 * {@code /online/<uuid>/c} holds {@link CosmeticProfile#encode()}. The local player publishes
 * whenever the choice changes; for every player on the tab list who has the Nelian badge the
 * string is fetched once and refreshed every minute. Called every tick from Minecraft.
 */
public final class CosmeticSync {
    private static final long TICK = 1_500L;
    private static final long REFRESH = 60_000L;
    private static final long DEBOUNCE = 1_200L;
    private static final long RETRY = 15_000L;
    private static final long DENIED_RETRY = 300_000L;
    private static final int MAX_FETCH = 6;

    /** PRIVATE: sharing is off in the Network tab, cosmetics are drawn only for this player. */
    public enum Status { NO_WORLD, PRIVATE, SYNCING, SYNCED, FAILED }

    private static final Map<UUID, CosmeticProfile> remote = new ConcurrentHashMap<UUID, CosmeticProfile>();
    private static final Map<UUID, Long> fetchedAt = new ConcurrentHashMap<UUID, Long>();

    private static volatile boolean busy;
    private static long lastTick;
    private static Object world, netHandler;

    private static String localCode;
    private static long localChangedAt;
    private static volatile String publishedCode;
    private static volatile UUID publishedFor;
    private static volatile long nextPublish;
    private static volatile boolean publishFailed;
    private static volatile boolean loggedWrite, loggedRead;

    private CosmeticSync() { }

    /** Profile to draw for this player, or null when they wear nothing we know of. */
    public static CosmeticProfile profileFor(AbstractClientPlayer player) {
        if (player == null) return null;
        if (player.isUser()) return CosmeticProfile.local();
        UUID id = player.getUniqueID();
        return id == null ? null : remote.get(id);
    }

    public static Status status() {
        Minecraft mc = Minecraft.getMinecraft();
        if (!BadgeManager.isSharing()) return Status.PRIVATE;
        if (mc.getNetHandler() == null || mc.theWorld == null) return Status.NO_WORLD;
        String code = CosmeticProfile.local().encode();
        UUID me = BadgeManager.selfId();
        if (code.equals(publishedCode) && me != null && me.equals(publishedFor)) return Status.SYNCED;
        return publishFailed ? Status.FAILED : Status.SYNCING;
    }

    public static void update() {
        Minecraft mc = Minecraft.getMinecraft();
        if (BadgeManager.isShuttingDown() || mc.getNetHandler() == null || mc.theWorld == null) return;
        long now = System.currentTimeMillis();

        if (mc.theWorld != world || mc.getNetHandler() != netHandler) {
            world = mc.theWorld;
            netHandler = mc.getNetHandler();
            remote.clear();
            fetchedAt.clear();
        }

        String code = CosmeticProfile.local().encode();
        if (!code.equals(localCode)) {
            localCode = code;
            localChangedAt = now;
        }

        if (busy || now - lastTick < TICK) return;
        lastTick = now;

        final UUID me = BadgeManager.selfId();
        if (me == null) return;

        // Publish once the choice has settled (clicking through colours should not spam writes)
        // and the presence node exists: the database rules require "t" before "c" is accepted.
        if (!BadgeManager.isSharing()) {
            // BadgeManager deletes the whole presence node; publish again once sharing is back on.
            // Nothing about other players is fetched either while sharing is off.
            publishedCode = null;
            publishedFor = null;
            remote.clear();
            fetchedAt.clear();
            return;
        }
        boolean changed = !code.equals(publishedCode) || !me.equals(publishedFor);
        final String publish = changed && BadgeManager.isSharing() && BadgeManager.isOnline()
                && now - localChangedAt >= DEBOUNCE && now >= nextPublish ? code : null;

        // Players to fetch: Nelian users we have not fetched yet, or not for a minute.
        final List<UUID> fetch = new ArrayList<UUID>();
        Set<UUID> present = new HashSet<UUID>();
        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            UUID id = info.getGameProfile().getId();
            if (id == null || id.equals(me)) continue;
            if (!BadgeManager.hasBadge(id)) {
                remote.remove(id);
                continue;
            }
            present.add(id);
            Long at = fetchedAt.get(id);
            if ((at == null || now - at > REFRESH) && fetch.size() < MAX_FETCH) fetch.add(id);
        }
        remote.keySet().retainAll(present);
        fetchedAt.keySet().retainAll(present);

        if (publish == null && fetch.isEmpty()) return;
        for (UUID id : fetch) fetchedAt.put(id, now);
        busy = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (publish != null) publish(me, publish);
                    for (UUID id : fetch) fetch(id);
                } finally {
                    busy = false;
                }
            }
        }, "Nelian-Cosmetics").start();
    }

    private static void publish(UUID me, String code) {
        try {
            if (!BadgeManager.isSharing()) return;
            BadgeManager.firebase("PUT", "/online/" + me + "/c.json", "\"" + code + "\"");
            publishedCode = code;
            publishedFor = me;
            publishFailed = false;
        } catch (Exception e) {
            String message = String.valueOf(e.getMessage());
            boolean denied = message.contains("Permission denied");
            nextPublish = System.currentTimeMillis() + (denied ? DENIED_RETRY : RETRY);
            publishFailed = true;
            if (!denied || !loggedWrite) System.err.println("[Cosmetics] Could not publish: " + message);
            if (denied) loggedWrite = true;
        }
    }

    private static void fetch(UUID id) {
        if (!BadgeManager.isSharing()) return;
        try {
            String body = BadgeManager.firebase("GET", "/online/" + id + "/c.json", null).trim();
            JsonElement json = new JsonParser().parse(body);
            CosmeticProfile p = json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()
                    ? CosmeticProfile.decode(json.getAsString()) : null;
            if (p != null && !p.isEmpty()) remote.put(id, p);
            else remote.remove(id);
        } catch (Exception e) {
            String message = String.valueOf(e.getMessage());
            boolean denied = message.contains("Permission denied");
            if (!denied || !loggedRead) System.err.println("[Cosmetics] Could not read " + id + ": " + message);
            if (denied) loggedRead = true;
        }
    }
}

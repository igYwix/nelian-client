package client.Nelian;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BadgeManager {

    // Firebase address and web API key, XOR + Base64 encoded so they are not plain text in the jar.
    // dec() is a method call, so these are not compile-time constants: no ConstantValue, no inlined copies.
    private static final String url = dec("@NELIAN_FIREBASE_URL@");
    private static final String key = dec("@NELIAN_FIREBASE_KEY@");

    /** Reverses the encoding above. The XOR key is a local so it never depends on field init order. */
    private static String dec(String s) {
        byte[] k = "Nelian-2026".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] b = java.util.Base64.getDecoder().decode(s);
        for (int i = 0; i < b.length; i++) b[i] ^= k[i % k.length];
        return new String(b, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static final long TTL = 90_000;
    /** Largest response read from Firebase; our nodes are a few hundred bytes. */
    private static final int MAX_RESPONSE = 16 * 1024;
    private static final long heartbeat = 30_000;
    private static final long tick = 2_000;

    private static final Map<UUID, Boolean> status = new ConcurrentHashMap<UUID, Boolean>();
    private static final Object IO_LOCK = new Object();

    private static String idToken, refreshToken;
    private static long tokenExpiry;
    private static long lastBeat, lastCall;
    private static volatile boolean busy;
    private static volatile boolean shuttingDown;
    private static volatile boolean onlinePublished;
    private static Object checkedWorld;
    private static Object checkedNetHandler;
    private static final Set<UUID> knownPlayers = new HashSet<UUID>();
    private static volatile boolean loggedPermissionDenied;
    private static boolean lastSharing = true;

    /** "Badge & Cosmetic Manager" (Network tab): off = nothing about this player is sent to Nelian. */
    public static boolean isSharing() {
        return Nelianoptions.badgeSharingEnabled;
    }

    private static UUID myUuid() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.getSession() == null) return null;
        if (mc.thePlayer != null && mc.thePlayer.getUniqueID() != null) {
            return mc.thePlayer.getUniqueID();
        }
        UUID id = mc.getSession().getProfile().getId();
        if (id != null) return id;
        try {
            return UUID.nameUUIDFromBytes(
                    ("OfflinePlayer:" + mc.getSession().getUsername()).getBytes("UTF-8"));
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean hasBadge(UUID id) {
        if (id == null) return false;
        UUID mine = myUuid();
        if (mine != null && id.equals(mine)) return true;
        return Boolean.TRUE.equals(status.get(id));
    }

    public static void update() {
        if (shuttingDown) return;
        long now = System.currentTimeMillis();
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.getNetHandler() == null || mc.getSession() == null) return;
        Object world = mc.theWorld;
        Object netHandler = mc.getNetHandler();
        if (world != checkedWorld || netHandler != checkedNetHandler) {
            checkedWorld = world;
            checkedNetHandler = netHandler;
            knownPlayers.clear();
            status.clear();
        }
        final boolean share = isSharing();
        if (share && !lastSharing) {
            lastBeat = 0L; // turned back on: announce right away
            knownPlayers.clear(); // and check the players on the server again
        } else if (!share && lastSharing) {
            // Turned off: other players' UUIDs are no longer sent to Firebase, so forget what we knew.
            knownPlayers.clear();
            status.clear();
        }
        lastSharing = share;
        if (busy || now - lastCall < tick) return;
        lastCall = now;

        final UUID me = myUuid();
        if (me == null) return;

        List<UUID> toCheck = new ArrayList<UUID>();
        if (share && world != null) {
            Set<UUID> currentPlayers = new HashSet<UUID>();
            for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
                UUID id = info.getGameProfile().getId();
                if (id != null && !id.equals(me)) {
                    currentPlayers.add(id);
                    if (!knownPlayers.contains(id)) toCheck.add(id);
                }
            }
            knownPlayers.retainAll(currentPlayers);
            knownPlayers.addAll(currentPlayers);
        }

        final boolean beat = share && now - lastBeat > heartbeat;
        // Turned off while announced: remove the presence node (badge and cosmetics) at once.
        final boolean withdraw = !share && onlinePublished;
        if (toCheck.isEmpty() && !beat && !withdraw) return;
        if (beat) lastBeat = now;
        final List<UUID> check = toCheck;
        busy = true;

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    synchronized (IO_LOCK) {
                        if (shuttingDown) return;
                        ensureAuth();
                        if (shuttingDown) return;

                        if (withdraw) {
                            http("DELETE", url + "/online/" + me + ".json?auth=" + idToken, null, null);
                            onlinePublished = false;
                        }

                        if (beat && isSharing()) {
                            // PATCH keeps the other children of the presence node (cosmetics in "c").
                            http("PATCH", url + "/online/" + me + ".json?auth=" + idToken,
                                    "{\"t\":{\".sv\":\"timestamp\"}}", "application/json");
                            onlinePublished = true;
                        }

                        for (UUID id : check) {
                            if (!isSharing()) break;
                            try {
                                String response = http("GET", url + "/online/" + id + "/t.json?auth=" + idToken,
                                        null, null).trim();
                                boolean on = !response.equals("null")
                                        && System.currentTimeMillis() - Long.parseLong(response) < TTL;
                                status.put(id, on);
                            } catch (IOException playerCheckError) {
                                status.put(id, false);
                                String message = String.valueOf(playerCheckError.getMessage());
                                if (message.contains("Permission denied")) {
                                    if (!loggedPermissionDenied) {
                                        loggedPermissionDenied = true;
                                        System.err.println("[BadgeManager] Firebase rules deny badge reads for player UUIDs.");
                                    }
                                    break;
                                } else {
                                    System.err.println("[BadgeManager] " + message);
                                }
                            }
                        }
                    }
                } catch (Exception e) {
                    String message = String.valueOf(e.getMessage());
                    if (message.contains("HTTP 401") && !message.contains("Permission denied")) {
                        idToken = null;
                    }
                    if (beat) lastBeat = 0L;
                    if (!message.contains("Permission denied")) System.err.println("[BadgeManager] " + message);
                } finally {
                    busy = false;
                }
            }
        }, "Badge-Thread").start();
    }

    /** Current player's UUID as other players see it on this server. */
    public static UUID selfId() {
        return myUuid();
    }

    /** True once this session's presence node exists (cosmetics may only be written after it). */
    public static boolean isOnline() {
        return onlinePublished;
    }

    public static boolean isShuttingDown() {
        return shuttingDown;
    }

    /**
     * Blocking Firebase request with the shared anonymous session, for other Nelian features
     * (cosmetics). {@code path} starts with "/" and ends with ".json". Call off the main thread.
     */
    public static String firebase(String method, String path, String body) throws IOException {
        synchronized (IO_LOCK) {
            if (shuttingDown) throw new IOException("shutting down");
            ensureAuth();
            try {
                return http(method, url + path + "?auth=" + idToken, body, body == null ? null : "application/json");
            } catch (IOException e) {
                String message = String.valueOf(e.getMessage());
                if (message.contains("HTTP 401") && !message.contains("Permission denied")) idToken = null;
                throw e;
            }
        }
    }

    public static void goOffline() {
        shuttingDown = true;
        synchronized (IO_LOCK) {
            if (!onlinePublished) return;
            try {
                UUID me = myUuid();
                if (me == null) return;
                ensureAuth();
                http("DELETE", url + "/online/" + me + ".json?auth=" + idToken, null, null);
                onlinePublished = false;
            } catch (Exception e) {
                System.err.println("[BadgeManager] Could not clear online presence: " + e.getMessage());
            }
        }
    }

    private static void ensureAuth() throws IOException {
        long now = System.currentTimeMillis();
        if (idToken != null && now < tokenExpiry - 60_000) return;

        JsonObject j;
        try {
            if (refreshToken == null) {
                j = signUp();
                idToken = j.get("idToken").getAsString();
                refreshToken = j.get("refreshToken").getAsString();
                tokenExpiry = now + Long.parseLong(j.get("expiresIn").getAsString()) * 1000L;
            } else {
                j = new JsonParser().parse(http("POST",
                        "https://securetoken.googleapis.com/v1/token?key=" + key,
                        "grant_type=refresh_token&refresh_token=" + refreshToken,
                        "application/x-www-form-urlencoded")).getAsJsonObject();
                idToken = j.get("id_token").getAsString();
                refreshToken = j.get("refresh_token").getAsString();
                tokenExpiry = now + Long.parseLong(j.get("expires_in").getAsString()) * 1000L;
            }
        } catch (IOException e) {
            if (refreshToken != null) {
                refreshToken = null;
                idToken = null;
                ensureAuth();
            } else {
                throw e;
            }
        }
    }

    private static JsonObject signUp() throws IOException {
        return new JsonParser().parse(http("POST",
                "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=" + key,
                "{\"returnSecureToken\":true}", "application/json")).getAsJsonObject();
    }

    private static String http(String method, String url, String body, String type) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        if ("PATCH".equals(method)) {
            // HttpURLConnection has no PATCH; Firebase accepts it as an overridden POST.
            c.setRequestMethod("POST");
            c.setRequestProperty("X-HTTP-Method-Override", "PATCH");
        } else {
            c.setRequestMethod(method);
        }
        c.setConnectTimeout(5000);
        c.setReadTimeout(5000);

        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", type);
            OutputStream o = c.getOutputStream();
            try {
                o.write(body.getBytes("UTF-8"));
            } finally {
                o.close();
            }
        }

        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        StringBuilder sb = new StringBuilder();
        if (in != null) {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            try {
                char[] buf = new char[1024];
                int n;
                while ((n = r.read(buf)) > 0) {
                    if (sb.length() + n > MAX_RESPONSE) {
                        throw new IOException("Response too large: " + method + " "
                                + url.replaceAll("auth=[^&]*", "auth=***"));
                    }
                    sb.append(buf, 0, n);
                }
            } finally {
                r.close();
            }
        }
        if (code >= 400) throw new IOException("HTTP " + code + " " + method + " "
                + url.replaceAll("auth=[^&]*", "auth=***") + " -> " + sb);
        return sb.toString();
    }
}

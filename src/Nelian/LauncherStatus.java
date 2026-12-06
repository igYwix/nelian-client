package client.Nelian;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.lang.management.ManagementFactory;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Tells Nelian Launcher where the player is (main menu, singleplayer or a server) so its Discord
 * Rich Presence follows the game, not just the server the launcher started it with.
 *
 * Checked every tick, sent over the launcher's local bridge ({@code /bridge/game/status}) only when
 * the state has stayed the same for a second (loading screens between worlds don't flicker), on a
 * background thread. Nothing happens when the launcher isn't running.
 */
public final class LauncherStatus {
    private static final int SETTLE_TICKS = 20;

    private static String current = "";
    private static String sent = "";
    private static int stableTicks;
    private static volatile boolean sending;

    private LauncherStatus() { }

    /** Called from {@code Minecraft.runTick}. */
    public static void tick(Minecraft mc) {
        String state = state(mc);
        if (!state.equals(current)) {
            current = state;
            stableTicks = 0;
            return;
        }
        if (state.equals(sent) || sending || ++stableTicks < SETTLE_TICKS) return;

        sent = state;
        sending = true;
        final String s = state;
        Thread t = new Thread(() -> {
            try {
                send(s);
            } finally {
                sending = false;
            }
        }, "Nelian launcher status");
        t.setDaemon(true);
        t.start();
    }

    /** "menu", "singleplayer" or "server" + newline + address. */
    private static String state(Minecraft mc) {
        if (mc.theWorld == null) return "menu";
        if (mc.isSingleplayer()) return "singleplayer";
        ServerData data = mc.getCurrentServerData();
        return data != null && data.serverIP != null ? "server\n" + data.serverIP.trim() : "menu";
    }

    private static void send(String state) {
        try {
            File bridgeFile = new File(NelianPlatform.nelianDir(), "bridge.json");
            if (!bridgeFile.isFile()) return;
            JsonObject bridge;
            try (Reader r = new InputStreamReader(new FileInputStream(bridgeFile), StandardCharsets.UTF_8)) {
                bridge = new JsonParser().parse(r).getAsJsonObject();
            }

            int nl = state.indexOf('\n');
            JsonObject body = new JsonObject();
            body.addProperty("pid", pid());
            body.addProperty("state", nl < 0 ? state : state.substring(0, nl));
            if (nl >= 0) body.addProperty("server", state.substring(nl + 1));

            HttpURLConnection c = (HttpURLConnection) new URL("http://" + (bridge.has("host") ? bridge.get("host").getAsString() : "localhost") + ":" + bridge.get("port").getAsString()
                    + "/bridge/game/status").openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(2000);
            c.setReadTimeout(5000);
            c.setDoOutput(true);
            c.setRequestProperty("X-Nelian-Bridge", bridge.get("token").getAsString());
            c.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = c.getOutputStream()) {
                o.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            c.getResponseCode();
            c.disconnect();
        } catch (Exception ignored) {
            // launcher closed or restarted: nothing to update
        }
    }

    private static String pid() {
        String name = ManagementFactory.getRuntimeMXBean().getName(); // "1234@host"
        int at = name.indexOf('@');
        return at > 0 ? name.substring(0, at) : name;
    }
}

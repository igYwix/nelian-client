package client.Nelian;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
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

    /** Called from {@link NelianClient#tick}. */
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
        if (mc.level == null) return "menu";
        if (mc.hasSingleplayerServer()) return "singleplayer";
        ServerData data = mc.getCurrentServer();
        return data != null && data.ip != null ? "server\n" + data.ip.trim() : "menu";
    }

    private static void send(String state) {
        try {
            File bridgeFile = new File(NelianPlatform.nelianDir(), "bridge.json");
            if (!bridgeFile.isFile()) return;
            JsonObject bridge;
            try (Reader r = new InputStreamReader(new FileInputStream(bridgeFile), StandardCharsets.UTF_8)) {
                bridge = JsonParser.parseReader(r).getAsJsonObject();
            }

            int nl = state.indexOf('\n');
            JsonObject body = new JsonObject();
            body.addProperty("pid", Long.toString(ProcessHandle.current().pid()));
            body.addProperty("state", nl < 0 ? state : state.substring(0, nl));
            if (nl >= 0) body.addProperty("server", state.substring(nl + 1));

            HttpURLConnection c = (HttpURLConnection) new URL("http://localhost:" + bridge.get("port").getAsString()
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
}

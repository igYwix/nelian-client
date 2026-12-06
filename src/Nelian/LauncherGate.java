package client.Nelian;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.lang.management.ManagementFactory;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Nelian Client only starts when Nelian Launcher started it (replaces the old KFAX.dat temp file).
 *
 * The launcher puts a one-time ticket in the {@code NELIAN_LAUNCH_TICKET} environment variable of the
 * game process. At start-up the client sends the ticket, its username, its process id and a random
 * challenge to the launcher's local bridge ({@code bridge.json} in the Nelian folder). The launcher
 * accepts only an unused, recent ticket issued for that username and that exact process, and answers
 * with HMAC-SHA256(ticket, challenge), which is checked here.
 *
 * {@code --betaenv} (development, e.g. starting from Eclipse) skips the check.
 */
public final class LauncherGate {
    private static final Logger LOGGER = LogManager.getLogger("LauncherGate");
    private static final String TICKET_VARIABLE = "NELIAN_LAUNCH_TICKET";

    private LauncherGate() { }

    /** True when the running launcher confirmed this launch. */
    public static boolean verify(String username) {
        String ticket = System.getenv(TICKET_VARIABLE);
        if (ticket == null || ticket.isEmpty()) {
            LOGGER.fatal("No launch ticket: the client was not started by Nelian Launcher.");
            return false;
        }
        try {
            File bridgeFile = new File(NelianPlatform.nelianDir(), "bridge.json");
            if (!bridgeFile.isFile()) {
                LOGGER.fatal("Nelian Launcher is not running.");
                return false;
            }
            JsonObject bridge;
            try (Reader r = new InputStreamReader(new FileInputStream(bridgeFile), StandardCharsets.UTF_8)) {
                bridge = new JsonParser().parse(r).getAsJsonObject();
            }

            byte[] random = new byte[24];
            new SecureRandom().nextBytes(random);
            String challenge = hex(random);

            JsonObject body = new JsonObject();
            body.addProperty("ticket", ticket);
            body.addProperty("username", username);
            body.addProperty("pid", pid());
            body.addProperty("challenge", challenge);

            HttpURLConnection c = (HttpURLConnection) new URL("http://" + (bridge.has("host") ? bridge.get("host").getAsString() : "localhost") + ":" + bridge.get("port").getAsString()
                    + "/bridge/launch/verify").openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(3000);
            c.setReadTimeout(10000);
            c.setDoOutput(true);
            c.setRequestProperty("X-Nelian-Bridge", bridge.get("token").getAsString());
            c.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = c.getOutputStream()) {
                o.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (c.getResponseCode() != 200) {
                LOGGER.fatal("Nelian Launcher refused the launch check (HTTP " + c.getResponseCode() + ").");
                return false;
            }
            JsonObject res = new JsonParser().parse(readAll(c.getInputStream())).getAsJsonObject();
            if (!res.has("ok") || !res.get("ok").getAsBoolean() || !res.has("proof")) {
                LOGGER.fatal("Nelian Launcher did not confirm this launch.");
                return false;
            }
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(ticket.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = hex(mac.doFinal(challenge.getBytes(StandardCharsets.UTF_8)));
            boolean ok = MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    res.get("proof").getAsString().toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            if (!ok) LOGGER.fatal("The launch confirmation was not signed by the launcher.");
            else LOGGER.info("Launch confirmed by Nelian Launcher.");
            return ok;
        } catch (Exception ex) {
            LOGGER.fatal("Couldn't reach Nelian Launcher: " + ex.getMessage());
            return false;
        }
    }

    /** Tells the user and quits. Runs before the game window exists, so a native message box is used. */
    public static void refuse() {
        try {
            org.lwjgl.Sys.alert("Nelian Client", "Nelian Client has to be started from Nelian Launcher.\n\nOpen Nelian Launcher and press Play.");
        } catch (Throwable ignored) { }
        System.exit(0);
    }

    private static String pid() {
        String name = ManagementFactory.getRuntimeMXBean().getName(); // "1234@host"
        int at = name.indexOf('@');
        return at > 0 ? name.substring(0, at) : name;
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
        return sb.toString();
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}

package client.Nelian;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Microsoft accounts signed in through the launcher.
 *
 * The launcher (CmlLib JELoginHandler) stores them in {@code cml_accounts.json}: per account the
 * Microsoft OAuth tokens, Xbox tokens, the Minecraft (JE) token and profile. The client lists those
 * accounts and switches the session to one of them. A Minecraft token lives 24 hours; when it has
 * expired the same chain the launcher uses (Microsoft refresh -> Xbox Live -> XSTS -> Minecraft) is run
 * here and the new tokens are written back, so the launcher stays in sync.
 */
public final class PremiumAccounts {
    private static final Logger LOGGER = LogManager.getLogger("PremiumAccounts");

    /** CmlLib's default Microsoft OAuth client (XboxAuthNet, Minecraft launcher). */
    private static final String CLIENT_ID = "00000000402B5328";
    private static final String SCOPE = "service::user.auth.xboxlive.com::MBI_SSL";
    private static final String REDIRECT = "https://login.live.com/oauth20_desktop.srf";

    private static final Object FILE_LOCK = new Object();

    private PremiumAccounts() { }

    public static final class Account {
        public final String key;
        public final String name;
        /** Undashed UUID, as Minecraft sessions use it. */
        public final String uuid;
        final String accessToken;
        final long expiresAt;
        final boolean canRefresh;

        Account(String key, String name, String uuid, String accessToken, long expiresAt, boolean canRefresh) {
            this.key = key;
            this.name = name;
            this.uuid = uuid;
            this.accessToken = accessToken;
            this.expiresAt = expiresAt;
            this.canRefresh = canRefresh;
        }

        /** The stored Minecraft token is usable for at least another minute. */
        public boolean tokenValid() {
            return accessToken != null && !accessToken.isEmpty() && expiresAt - System.currentTimeMillis() > 60_000L;
        }

        public boolean canRefresh() {
            return canRefresh;
        }
    }

    public interface Callback {
        /** Runs on the client thread. {@code error} is null on success. */
        void done(String error);
    }

    // ------------------------------------------------------------------ reading

    public static List<Account> list() {
        File file = NelianPlatform.launcherAccountsFile();
        if (file == null) return Collections.emptyList();
        List<Account> out = new ArrayList<Account>();
        try {
            JsonObject root = read(file);
            for (java.util.Map.Entry<String, JsonElement> e : root.entrySet()) {
                if (!e.getValue().isJsonObject()) continue;
                JsonObject acc = e.getValue().getAsJsonObject();
                JsonObject profile = obj(acc, "JEProfile");
                if (profile == null || str(profile, "name") == null || str(profile, "id") == null) continue;
                JsonObject je = obj(acc, "JEToken");
                JsonObject ms = obj(acc, "MicrosoftOAuth");
                out.add(new Account(e.getKey(), str(profile, "name"), str(profile, "id").replace("-", ""),
                        je == null ? null : str(je, "access_token"),
                        je == null ? 0L : parseTime(str(je, "expires_on")),
                        ms != null && str(ms, "refresh_token") != null));
            }
        } catch (Exception ex) {
            LOGGER.warn("Couldn't read launcher accounts: " + ex);
        }
        return out;
    }

    public static boolean isActive(Account a) {
        Session s = Minecraft.getMinecraft().getSession();
        return s != null && a.uuid.equalsIgnoreCase(s.getPlayerID().replace("-", ""));
    }

    // ------------------------------------------------------------------ switching

    /**
     * Switches the session to the account. Uses the stored token when it is still valid, otherwise
     * refreshes it on a background thread first. The callback always runs on the client thread.
     */
    public static void login(final Account account, final Callback callback) {
        final Minecraft mc = Minecraft.getMinecraft();
        final String[] bridge = readBridge();
        if (bridge != null) {
            async(new Runnable() {
                public void run() {
                    String error;
                    String[] session = null;
                    try {
                        JsonObject body = new JsonObject();
                        body.addProperty("uuid", account.uuid);
                        JsonObject res = bridgePost(bridge, "/bridge/session", body, 30000);
                        if (res.has("ok") && res.get("ok").getAsBoolean()) {
                            session = new String[] { str(res, "name"), str(res, "uuid").replace("-", ""), str(res, "token") };
                            error = null;
                        } else {
                            error = res.has("error") ? str(res, "error") : "Couldn't switch the account.";
                        }
                    } catch (java.net.ConnectException ex) {
                        // launcher gone: fall back to the stored token / local refresh
                        mc.addScheduledTask(new Runnable() { public void run() { loginLocal(account, callback); } });
                        return;
                    } catch (Exception ex) {
                        LOGGER.warn("Account switch through the launcher failed: " + ex.getMessage());
                        error = "Couldn't reach the launcher.";
                    }
                    finish(mc, callback, error, session);
                }
            }, "Nelian-Account-Switch");
            return;
        }
        loginLocal(account, callback);
    }

    /** Without a launcher: stored token, or refresh here and write it back. */
    private static void loginLocal(final Account account, final Callback callback) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (account.tokenValid()) {
            String err = apply(account.name, account.uuid, account.accessToken);
            callback.done(err);
            return;
        }
        if (!account.canRefresh) {
            callback.done("This account has to be signed in again in the launcher.");
            return;
        }
        Thread t = new Thread(new Runnable() {
            public void run() {
                String error;
                String token = null;
                try {
                    token = refresh(account.key);
                    error = null;
                } catch (Exception ex) {
                    LOGGER.warn("Couldn't refresh " + account.name + ": " + ex.getMessage());
                    error = "Couldn't refresh the sign-in. Open the launcher and sign in again.";
                }
                final String finalToken = token;
                final String finalError = error;
                mc.addScheduledTask(new Runnable() {
                    public void run() {
                        callback.done(finalError != null ? finalError : apply(account.name, account.uuid, finalToken));
                    }
                });
            }
        }, "Nelian-Account-Refresh");
        t.setDaemon(true);
        t.start();
    }

    private static String apply(String name, String uuid, String token) {
        try {
            Session session = new Session(name, uuid, token, "mojang");
            Field field = Minecraft.class.getDeclaredField("session");
            field.setAccessible(true);
            field.set(Minecraft.getMinecraft(), session);
            return null;
        } catch (Exception ex) {
            LOGGER.warn("Couldn't switch session: " + ex);
            return "Couldn't switch the account.";
        }
    }

    // ------------------------------------------------------------------ token refresh

    /** Runs the Microsoft -> Xbox -> Minecraft chain for the account and stores the result. Returns the Minecraft token. */
    private static String refresh(String key) throws Exception {
        String refreshToken;
        synchronized (FILE_LOCK) {
            JsonObject acc = read(NelianPlatform.launcherAccountsFile()).getAsJsonObject(key);
            refreshToken = str(obj(acc, "MicrosoftOAuth"), "refresh_token");
        }
        if (refreshToken == null) throw new IllegalStateException("no refresh token");

        JsonObject msa = postForm("https://login.live.com/oauth20_token.srf",
                "client_id=" + enc(CLIENT_ID) + "&grant_type=refresh_token&refresh_token=" + enc(refreshToken)
                        + "&scope=" + enc(SCOPE) + "&redirect_uri=" + enc(REDIRECT));
        Chain chain = xboxAndMinecraft(msa);

        // store, keeping everything else the launcher wrote
        synchronized (FILE_LOCK) {
            File file = NelianPlatform.launcherAccountsFile();
            JsonObject root = read(file);
            JsonObject acc = root.getAsJsonObject(key);
            if (acc != null) {
                OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
                JsonObject ms = obj(acc, "MicrosoftOAuth");
                if (ms == null) acc.add("MicrosoftOAuth", ms = new JsonObject());
                fillMicrosoft(ms, msa, now);
                JsonObject je = obj(acc, "JEToken");
                if (je == null) acc.add("JEToken", je = new JsonObject());
                fillMinecraft(je, chain.minecraft, now);
                acc.addProperty("lastAccess", now.toString());
                write(file, root);
            }
        }
        return chain.mcToken;
    }

    // ------------------------------------------------------------------ add / remove

    /** Progress of a Microsoft sign-in started from the client. All calls arrive on the client thread. */
    public interface SignInListener {
        /** The launcher opened its own sign-in window; the user finishes there. */
        void launcherWindow();

        /** No launcher reachable: the user enters this code at {@code link} (already opened, code copied). */
        void deviceCode(String code, String link);

        /** Finished. {@code error} null = signed in and switched; "" = cancelled quietly. */
        void done(String error);
    }

    private static volatile boolean signInCancelled;

    /** Stops waiting for the current sign-in (a launcher window that is already open stays open). */
    public static void cancelSignIn() {
        signInCancelled = true;
    }

    /**
     * Adds a Microsoft account. First asks the running launcher to sign in (its normal login window,
     * the account is stored by CmlLib). If the launcher can't be reached, signs in here with a device
     * code (microsoft.com/link) and stores the account in the same format.
     */
    public static void signIn(final SignInListener listener) {
        final Minecraft mc = Minecraft.getMinecraft();
        signInCancelled = false;
        Thread t = new Thread(new Runnable() {
            public void run() {
                String error;
                String[] session = null;
                try {
                    String[] bridge = readBridge();
                    if (bridge != null) {
                        try {
                            session = viaLauncher(mc, bridge, listener);
                        } catch (java.net.ConnectException ex) {
                            session = viaDeviceCode(mc, listener); // stale bridge file: launcher not running
                        }
                    } else {
                        session = viaDeviceCode(mc, listener);
                    }
                    error = null;
                } catch (CancelledException ex) {
                    error = "";
                } catch (NotOwnedException ex) {
                    error = "This Microsoft account doesn't own Minecraft: Java Edition.";
                } catch (SignInException ex) {
                    error = ex.getMessage();
                } catch (Exception ex) {
                    LOGGER.warn("Microsoft sign-in failed: " + ex.getMessage());
                    error = "Sign-in failed. Try again.";
                }
                final String finalError = signInCancelled ? "" : error;
                final String[] finalSession = session;
                mc.addScheduledTask(new Runnable() {
                    public void run() {
                        listener.done(finalError != null ? finalError
                                : apply(finalSession[0], finalSession[1], finalSession[2]));
                    }
                });
            }
        }, "Nelian-Account-SignIn");
        t.setDaemon(true);
        t.start();
    }

    private static final class CancelledException extends Exception {
        CancelledException() { super("cancelled"); }
    }

    private static final class SignInException extends Exception {
        SignInException(String message) { super(message); }
    }

    /** {port, token} from the launcher's bridge.json, or null when no launcher published one. */
    private static String[] readBridge() {
        try {
            File f = new File(NelianPlatform.nelianDir(), "bridge.json");
            if (!f.isFile()) return null;
            JsonObject o = read(f);
            return new String[] { o.get("port").getAsString(), o.get("token").getAsString(),
                    o.has("host") ? o.get("host").getAsString() : "localhost" };
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * Asks the launcher to add an account: on Windows it opens its login window, elsewhere it hands back
     * a device code that is shown here. Returns {name, uuid, token} once the launcher stored the account.
     */
    private static String[] viaLauncher(final Minecraft mc, String[] bridge, final SignInListener listener) throws Exception {
        JsonObject start = bridgePost(bridge, "/bridge/microsoft/start", new JsonObject(), 30000);
        if (!start.has("ok") || !start.get("ok").getAsBoolean()) {
            throw new SignInException(start.has("error") ? str(start, "error") : "The launcher couldn't start the sign-in.");
        }
        final String id = str(start, "id");
        if ("code".equals(str(start, "mode"))) {
            final String code = str(start, "code");
            final String link = str(start, "link");
            final String open = str(start, "open");
            mc.addScheduledTask(new Runnable() {
                public void run() {
                    net.minecraft.client.gui.GuiScreen.setClipboardString(code);
                    try {
                        org.lwjgl.Sys.openURL(open);
                    } catch (Throwable ignored) { }
                    listener.deviceCode(code, link);
                }
            });
        } else {
            mc.addScheduledTask(new Runnable() { public void run() { listener.launcherWindow(); } });
        }

        JsonObject idBody = new JsonObject();
        idBody.addProperty("id", id);
        while (true) {
            for (int i = 0; i < 10; i++) {
                if (signInCancelled) {
                    try {
                        bridgePost(bridge, "/bridge/microsoft/cancel", idBody, 5000);
                    } catch (Exception ignored) { }
                    throw new CancelledException();
                }
                Thread.sleep(100);
            }
            JsonObject st = bridgePost(bridge, "/bridge/microsoft/status", idBody, 10000);
            String state = str(st, "state");
            if ("pending".equals(state)) continue;
            if ("cancelled".equals(state)) throw new CancelledException();
            if ("done".equals(state)) {
                JsonObject body = new JsonObject();
                body.addProperty("uuid", str(st, "uuid"));
                JsonObject s = bridgePost(bridge, "/bridge/session", body, 30000);
                if (!s.has("ok") || !s.get("ok").getAsBoolean()) throw new SignInException("Signed in, but switching failed. Pick the account in the list.");
                return new String[] { str(s, "name"), str(s, "uuid").replace("-", ""), str(s, "token") };
            }
            throw new SignInException(st.has("error") ? str(st, "error") : "Sign-in failed.");
        }
    }

    /** POST to the launcher's client bridge. ConnectException = no launcher listening. */
    private static JsonObject bridgePost(String[] bridge, String path, JsonObject body, int readTimeout) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("http://" + bridge[2] + ":" + bridge[0] + path).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(3000);
        c.setReadTimeout(readTimeout);
        c.setDoOutput(true);
        c.setRequestProperty("X-Nelian-Bridge", bridge[1]);
        c.setRequestProperty("Content-Type", "application/json");
        try (OutputStream o = c.getOutputStream()) {
            o.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String text = in == null ? "" : readAll(in);
        if (code == 403) throw new SignInException("The launcher refused the request. Restart the launcher.");
        try {
            return new JsonParser().parse(text).getAsJsonObject();
        } catch (Exception ex) {
            throw new SignInException("The launcher sent an unexpected reply.");
        }
    }

    private static void async(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.start();
    }

    private static void finish(Minecraft mc, final Callback callback, final String error, final String[] session) {
        mc.addScheduledTask(new Runnable() {
            public void run() {
                callback.done(error != null ? error : apply(session[0], session[1], session[2]));
            }
        });
    }

    /** Device code sign-in done by the client itself. */
    private static String[] viaDeviceCode(final Minecraft mc, final SignInListener listener) throws Exception {
        JsonObject start = postForm("https://login.live.com/oauth20_connect.srf",
                "client_id=" + enc(CLIENT_ID) + "&scope=" + enc(SCOPE) + "&response_type=device_code");
        final String userCode = str(start, "user_code");
        String deviceCode = str(start, "device_code");
        if (userCode == null || deviceCode == null) throw new SignInException("Microsoft didn't return a sign-in code.");
        final String link = start.has("verification_uri") ? str(start, "verification_uri") : "https://www.microsoft.com/link";
        int interval = start.has("interval") ? Math.max(1, start.get("interval").getAsInt()) : 5;
        long deadline = System.currentTimeMillis() + (start.has("expires_in") ? start.get("expires_in").getAsLong() : 900L) * 1000L;

        mc.addScheduledTask(new Runnable() {
            public void run() {
                net.minecraft.client.gui.GuiScreen.setClipboardString(userCode);
                try {
                    org.lwjgl.Sys.openURL(link + "?otc=" + enc(userCode));
                } catch (Throwable ignored) { }
                listener.deviceCode(userCode, link);
            }
        });

        while (true) {
            for (int i = 0; i < interval * 10; i++) {
                if (signInCancelled) throw new CancelledException();
                Thread.sleep(100);
            }
            if (System.currentTimeMillis() > deadline) throw new SignInException("The sign-in code expired. Try again.");
            try {
                JsonObject msa = postForm("https://login.live.com/oauth20_token.srf",
                        "client_id=" + enc(CLIENT_ID) + "&grant_type=" + enc("urn:ietf:params:oauth:grant-type:device_code")
                                + "&device_code=" + enc(deviceCode));
                return completeSignIn(msa);
            } catch (HttpException ex) {
                String err = ex.error == null ? "" : ex.error;
                if (err.equals("authorization_pending")) continue;
                if (err.equals("slow_down")) { interval += 5; continue; }
                if (err.equals("authorization_declined")) throw new CancelledException();
                if (err.equals("expired_token")) throw new SignInException("The sign-in code expired. Try again.");
                throw ex;
            }
        }
    }

    /** Removes the account (the launcher signs it out; without a launcher the entry is deleted here). */
    public static void remove(final Account account, final Callback callback) {
        final Minecraft mc = Minecraft.getMinecraft();
        async(new Runnable() {
            public void run() {
                String error = null;
                String[] bridge = readBridge();
                boolean done = false;
                if (bridge != null) {
                    try {
                        JsonObject body = new JsonObject();
                        body.addProperty("uuid", account.uuid);
                        JsonObject res = bridgePost(bridge, "/bridge/remove", body, 30000);
                        if (!res.has("ok") || !res.get("ok").getAsBoolean()) error = "The launcher couldn't remove the account.";
                        done = true;
                    } catch (java.net.ConnectException ex) {
                        // no launcher: edit the file below
                    } catch (Exception ex) {
                        error = "Couldn't reach the launcher.";
                        done = true;
                    }
                }
                if (!done && !removeLocal(account)) error = "Couldn't remove the account.";
                final String finalError = error;
                mc.addScheduledTask(new Runnable() { public void run() { callback.done(finalError); } });
            }
        }, "Nelian-Account-Remove");
    }

    private static boolean removeLocal(Account account) {
        synchronized (FILE_LOCK) {
            try {
                File file = NelianPlatform.launcherAccountsFile();
                if (file == null) return false;
                JsonObject root = read(file);
                if (root.remove(account.key) == null) return false;
                write(file, root);
                return true;
            } catch (Exception ex) {
                LOGGER.warn("Couldn't remove account: " + ex);
                return false;
            }
        }
    }

    private static final class NotOwnedException extends Exception {
        NotOwnedException() { super("game not owned"); }
    }

    /** Signs into Xbox and Minecraft with a fresh Microsoft token and stores the account. Returns {name, uuid, minecraft token}. */
    private static String[] completeSignIn(JsonObject msa) throws Exception {
        Chain chain = xboxAndMinecraft(msa);

        JsonObject profile;
        try {
            profile = get("https://api.minecraftservices.com/minecraft/profile", chain.mcToken);
        } catch (HttpException ex) {
            if (ex.code == 404) throw new NotOwnedException();
            throw ex;
        }
        String id = str(profile, "id");
        String name = str(profile, "name");
        if (id == null || name == null) throw new NotOwnedException();
        id = id.replace("-", "");

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        JsonObject acc = new JsonObject();
        JsonObject ms = new JsonObject();
        fillMicrosoft(ms, msa, now);
        acc.add("MicrosoftOAuth", ms);
        JsonObject xbox = new JsonObject();
        xbox.add("userToken", chain.xbl);
        xbox.add("xstsToken", chain.xsts);
        acc.add("XboxTokens", xbox);
        JsonObject je = new JsonObject();
        if (!chain.minecraft.has("roles")) je.add("roles", new JsonArray());
        fillMinecraft(je, chain.minecraft, now);
        acc.add("JEToken", je);
        JsonObject jeProfile = new JsonObject();
        jeProfile.addProperty("id", id);
        jeProfile.addProperty("name", name);
        jeProfile.add("skins", profile.has("skins") ? profile.get("skins") : new JsonArray());
        jeProfile.add("capes", profile.has("capes") ? profile.get("capes") : new JsonArray());
        acc.add("JEProfile", jeProfile);
        acc.addProperty("lastAccess", now.toString());

        synchronized (FILE_LOCK) {
            File file = NelianPlatform.launcherAccountsFile();
            if (file == null) file = new File(NelianPlatform.minecraftDir(), "cml_accounts.json");
            JsonObject root = file.isFile() ? read(file) : new JsonObject();
            root.add(id, acc); // CmlLib keys accounts by profile id; signing in again replaces the entry
            File parent = file.getParentFile();
            if (parent != null) parent.mkdirs();
            write(file, root);
        }
        return new String[] { name, id, chain.mcToken };
    }

    private static final class Chain {
        JsonObject xbl, xsts, minecraft;
        String mcToken;
    }

    /** Microsoft token -> Xbox Live user token -> XSTS (Minecraft services) -> Minecraft token. */
    private static Chain xboxAndMinecraft(JsonObject msa) throws Exception {
        String msAccess = str(msa, "access_token");
        if (msAccess == null) throw new IllegalStateException("no microsoft token");
        Chain c = new Chain();

        JsonObject xblReq = new JsonObject();
        JsonObject xblProps = new JsonObject();
        xblProps.addProperty("AuthMethod", "RPS");
        xblProps.addProperty("SiteName", "user.auth.xboxlive.com");
        xblProps.addProperty("RpsTicket", msAccess);
        xblReq.add("Properties", xblProps);
        xblReq.addProperty("RelyingParty", "http://auth.xboxlive.com");
        xblReq.addProperty("TokenType", "JWT");
        c.xbl = postJson("https://user.auth.xboxlive.com/user/authenticate", xblReq);

        JsonObject xstsReq = new JsonObject();
        JsonObject xstsProps = new JsonObject();
        xstsProps.addProperty("SandboxId", "RETAIL");
        JsonArray tokens = new JsonArray();
        tokens.add(new com.google.gson.JsonPrimitive(str(c.xbl, "Token")));
        xstsProps.add("UserTokens", tokens);
        xstsReq.add("Properties", xstsProps);
        xstsReq.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        xstsReq.addProperty("TokenType", "JWT");
        c.xsts = postJson("https://xsts.auth.xboxlive.com/xsts/authorize", xstsReq);
        String uhs = c.xsts.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject().get("uhs").getAsString();

        JsonObject mcReq = new JsonObject();
        mcReq.addProperty("identityToken", "XBL3.0 x=" + uhs + ";" + str(c.xsts, "Token"));
        c.minecraft = postJson("https://api.minecraftservices.com/authentication/login_with_xbox", mcReq);
        c.mcToken = str(c.minecraft, "access_token");
        if (c.mcToken == null) throw new IllegalStateException("minecraft login failed");
        return c;
    }

    private static void fillMicrosoft(JsonObject ms, JsonObject msa, OffsetDateTime now) {
        copy(msa, ms, "access_token", "token_type", "scope", "refresh_token");
        if (msa.has("expires_in")) {
            ms.addProperty("expires_in", msa.get("expires_in").getAsInt());
            ms.addProperty("expires_on", now.plusSeconds(msa.get("expires_in").getAsLong()).toString());
        }
    }

    private static void fillMinecraft(JsonObject je, JsonObject mcRes, OffsetDateTime now) {
        copy(mcRes, je, "username", "roles", "access_token", "token_type");
        long expiresIn = mcRes.has("expires_in") ? mcRes.get("expires_in").getAsLong() : 86400L;
        je.addProperty("expires_in", expiresIn);
        je.addProperty("expires_on", now.plusSeconds(expiresIn).toString());
    }

    // ------------------------------------------------------------------ helpers

    private static JsonObject read(File file) throws Exception {
        try (Reader r = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            JsonElement e = new JsonParser().parse(r);
            return e.getAsJsonObject();
        }
    }

    private static void write(File file, JsonObject root) throws Exception {
        File tmp = new File(file.getPath() + ".nelian.tmp");
        Gson gson = new GsonBuilder().disableHtmlEscaping().create();
        try (Writer w = new OutputStreamWriter(privateStream(tmp), StandardCharsets.UTF_8)) {
            w.write(gson.toJson(root));
        }
        if (!file.delete() || !tmp.renameTo(file)) {
            // fall back to an in-place write if the rename is refused
            try (Writer w = new OutputStreamWriter(privateStream(file), StandardCharsets.UTF_8)) {
                w.write(gson.toJson(root));
            }
            tmp.delete();
        }
    }

    /**
     * Opens {@code f} for writing so that only the current user can read it (macOS/Linux; on Windows the
     * per-user AppData ACL already does this). The accounts file holds Microsoft refresh tokens, and a new
     * file would otherwise get the default, world-readable mode.
     */
    private static FileOutputStream privateStream(File f) throws IOException {
        if (!NelianPlatform.WINDOWS) {
            java.nio.file.Path p = f.toPath();
            java.util.Set<java.nio.file.attribute.PosixFilePermission> owner =
                    java.nio.file.attribute.PosixFilePermissions.fromString("rw-------");
            try {
                if (java.nio.file.Files.exists(p)) java.nio.file.Files.setPosixFilePermissions(p, owner);
                else java.nio.file.Files.createFile(p, java.nio.file.attribute.PosixFilePermissions.asFileAttribute(owner));
            } catch (UnsupportedOperationException notPosix) {
                // a file system without POSIX modes: nothing to restrict
            }
        }
        return new FileOutputStream(f);
    }

    private static JsonObject obj(JsonObject o, String name) {
        if (o == null || !o.has(name) || !o.get(name).isJsonObject()) return null;
        return o.getAsJsonObject(name);
    }

    private static String str(JsonObject o, String name) {
        if (o == null || !o.has(name) || o.get(name).isJsonNull()) return null;
        return o.get(name).getAsString();
    }

    private static void copy(JsonObject from, JsonObject to, String... names) {
        for (String n : names) if (from.has(n)) to.add(n, from.get(n));
    }

    private static long parseTime(String s) {
        if (s == null) return 0L;
        try {
            return OffsetDateTime.parse(s).toInstant().toEpochMilli();
        } catch (Exception ex) {
            return 0L;
        }
    }

    private static String enc(String s) throws Exception {
        return URLEncoder.encode(s, "UTF-8");
    }

    private static JsonObject postForm(String url, String body) throws Exception {
        return post(url, "application/x-www-form-urlencoded", body);
    }

    private static JsonObject postJson(String url, JsonObject body) throws Exception {
        return post(url, "application/json", body.toString());
    }

    private static final class HttpException extends Exception {
        final int code;
        /** OAuth "error" field of the reply, if any. */
        final String error;

        HttpException(String url, int code, String error) {
            super(url.replaceAll("\\?.*", "") + " -> HTTP " + code + (error != null ? " " + error : ""));
            this.code = code;
            this.error = error;
        }
    }

    private static JsonObject get(String url, String bearer) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("Authorization", "Bearer " + bearer);
        c.setRequestProperty("Accept", "application/json");
        int code = c.getResponseCode();
        if (code >= 400) throw new HttpException(url, code, null);
        return new JsonParser().parse(readAll(c.getInputStream())).getAsJsonObject();
    }

    private static JsonObject post(String url, String contentType, String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", contentType);
        c.setRequestProperty("Accept", "application/json");
        try (OutputStream o = c.getOutputStream()) {
            o.write(body.getBytes(StandardCharsets.UTF_8));
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String text = in == null ? "" : readAll(in);
        if (code >= 400) {
            String error = null;
            try {
                JsonObject e = new JsonParser().parse(text).getAsJsonObject();
                if (e.has("error") && e.get("error").isJsonPrimitive()) error = e.get("error").getAsString();
            } catch (Exception ignored) { }
            throw new HttpException(url, code, error);
        }
        return new JsonParser().parse(text).getAsJsonObject();
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}

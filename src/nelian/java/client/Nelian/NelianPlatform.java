package client.Nelian;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Platform specific paths and helpers. They mirror the launcher's {@code Platform/Os.cs} so the
 * client finds the same folders and computes the same machine id on Windows, macOS and Linux.
 */
public final class NelianPlatform {

    private static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    public static final boolean WINDOWS = OS.contains("win");
    public static final boolean MAC = OS.contains("mac") || OS.contains("darwin");
    public static final boolean LINUX = !WINDOWS && !MAC;

    /** Set by Main from --gameDir when the launcher passes "<AppData>/.minecraft". */
    private static volatile File appDataOverride;

    /** This client's own game folder (--gameDir): Microsoft/Game/Nelian/minecraft-1.21 from the launcher. */
    private static volatile File gameDirectory;

    /** The --gameDir folder, or the shared .minecraft before boot. */
    public static File gameDir() {
        File dir = gameDirectory;
        return dir != null ? dir : minecraftDir();
    }

    private NelianPlatform() {
    }

    /**
     * Called with the --gameDir argument. The launcher always passes "<AppData>/.minecraft", so its
     * parent is exactly the folder .NET reports as ApplicationData on that platform.
     */
    public static void useGameDir(File gameDir) {
        if (gameDir == null) return;
        File abs = gameDir.getAbsoluteFile();
        gameDirectory = abs;
        if (".minecraft".equals(abs.getName()) && abs.getParentFile() != null) {
            appDataOverride = abs.getParentFile();
        }
    }

    /**
     * Roaming application data, same as .NET's SpecialFolder.ApplicationData:
     * Windows %APPDATA%, otherwise $XDG_CONFIG_HOME or ~/.config.
     */
    public static File appData() {
        File override = appDataOverride;
        if (override != null) return override;

        if (WINDOWS) {
            String appData = System.getenv("APPDATA");
            if (appData != null && !appData.isEmpty()) return new File(appData);
            return new File(System.getProperty("user.home"), "AppData" + File.separator + "Roaming");
        }

        String xdg = System.getenv("XDG_CONFIG_HOME");
        if (xdg != null && !xdg.isEmpty() && new File(xdg).isAbsolute()) return new File(xdg);
        return new File(System.getProperty("user.home"), ".config");
    }

    /** The .minecraft folder the launcher uses as game directory. */
    public static File minecraftDir() {
        return new File(appData(), ".minecraft");
    }

    /**
     * The launcher's Microsoft account store. CmlLib keeps it in its OS default Minecraft folder
     * (MinecraftPath.GetOSDefaultPath): Windows %APPDATA%\.minecraft, macOS
     * ~/Library/Application Support/minecraft, Linux ~/.minecraft. Returns null if none exists.
     */
    public static File launcherAccountsFile() {
        String home = System.getProperty("user.home");
        File[] candidates = {
                new File(minecraftDir(), "cml_accounts.json"),
                MAC ? new File(home, "Library/Application Support/minecraft/cml_accounts.json") : null,
                new File(home, ".minecraft/cml_accounts.json")
        };
        for (File f : candidates) {
            if (f != null && f.isFile()) return f;
        }
        return null;
    }

    /** A sub folder of .minecraft (resourcepacks, saves, shaderpacks, ...). */
    public static File minecraftDir(String child) {
        return new File(minecraftDir(), child);
    }

    /** Nelian's own data folder (the Windows layout is kept on every platform, like the launcher). */
    public static File nelianDir() {
        return new File(appData(), "Microsoft" + File.separator + "Game" + File.separator + "Nelian");
    }

    /**
     * Same value as the launcher's {@code $"{Environment.MachineName}_{Os.UserIdentity()}".ToUpperInvariant()}.
     * Windows: COMPUTERNAME + user SID. Elsewhere: host name (up to the first dot) + user name.
     */
    public static String machineId() {
        String machine = machineName();
        String user = WINDOWS ? windowsUserSid() : System.getProperty("user.name", "");
        if (user == null || user.isEmpty()) return "";
        return (machine + "_" + user).toUpperCase(Locale.ENGLISH);
    }

    private static String machineName() {
        if (WINDOWS) {
            String name = System.getenv("COMPUTERNAME");
            return name != null ? name : "";
        }

        // .NET uses gethostname() and cuts the name at the first dot.
        String name = run("hostname");
        if (name == null || name.isEmpty()) {
            name = System.getenv("HOSTNAME");
        }
        if (name == null || name.isEmpty()) {
            try {
                name = java.net.InetAddress.getLocalHost().getHostName();
            } catch (Exception e) {
                name = "";
            }
        }
        int dot = name.indexOf('.');
        return dot >= 0 ? name.substring(0, dot) : name;
    }

    private static String windowsUserSid() {
        // The JDK's own NTSystem gives the SID without starting a process.
        try {
            Class<?> nt = Class.forName("com.sun.security.auth.module.NTSystem");
            Object sys = nt.getConstructor().newInstance();
            Object sid = nt.getMethod("getUserSID").invoke(sys);
            if (sid instanceof String && !((String) sid).isEmpty()) return (String) sid;
        } catch (Throwable ignored) {
        }

        // Absolute path so a GNU "whoami" on PATH (Git Bash, MSYS) is never picked up.
        String root = System.getenv("SystemRoot");
        String whoami = (root != null ? root : "C:\\Windows") + "\\System32\\whoami.exe";
        String line = run(whoami, "/user", "/fo", "csv", "/nh");
        if (line != null) {
            String[] parts = line.replace("\"", "").split(",");
            if (parts.length >= 2) return parts[1].trim();
        }
        return "";
    }

    /**
     * A program of the Windows folder by absolute path, e.g. {@code "System32\whoami.exe"}. A bare name
     * would be searched in the Java and working folders (the game folder) before System32.
     */
    public static String windowsProgram(String relative) {
        String root = System.getenv("SystemRoot");
        return (root != null && !root.isEmpty() ? root : "C:\\Windows") + "\\" + relative;
    }

    /** Opens a file or folder in the system file manager. Returns false when nothing could open it. */
    public static boolean open(File target) {
        String path = target.getAbsolutePath();
        try {
            if (WINDOWS) {
                new ProcessBuilder(windowsProgram("explorer.exe"), path).start();
                return true;
            }
            new ProcessBuilder(MAC ? "/usr/bin/open" : "xdg-open", path).start();
            return true;
        } catch (Exception ignored) {
        }

        try {
            java.awt.Desktop.getDesktop().open(target);
            return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** Runs a short command and returns the first line of its output, or null. */
    private static String run(String... command) {
        Process process = null;
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
            String line = reader.readLine();
            process.waitFor(3, TimeUnit.SECONDS);
            return line != null ? line.trim() : null;
        } catch (Exception e) {
            return null;
        } finally {
            if (process != null) process.destroy();
        }
    }
}

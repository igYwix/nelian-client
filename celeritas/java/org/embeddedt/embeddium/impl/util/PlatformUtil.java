package org.embeddedt.embeddium.impl.util;

import org.embeddedt.embeddium.impl.loader.common.EarlyLoaderServices;

import java.nio.file.Path;

/**
 * Nelian: no mod loader. The game folder comes from {@link #setGameDir} (called by Nelian's boot with
 * --gameDir); config files go to {@code <gameDir>/config}.
 */
public class PlatformUtil {
    private static Path gameDir = Path.of("").toAbsolutePath();

    public static void setGameDir(Path dir) {
        gameDir = dir.toAbsolutePath();
    }

    public static boolean isLoadValid() {
        return true;
    }

    public static boolean modPresent(String modid) {
        return EarlyLoaderServices.INSTANCE.isModLoaded(modid);
    }

    public static String getModName(String modId) {
        return modId;
    }

    public static boolean isDevelopmentEnvironment() {
        return Boolean.getBoolean("celeritas.dev");
    }

    public static Path getConfigDir() {
        return gameDir.resolve("config");
    }

    public static Path getGameDir() {
        return gameDir;
    }
}

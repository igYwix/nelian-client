package client.Nelian;

public class Nelianinfo {
    public static boolean yes = true;
    public static boolean no = false;
    public static boolean isBeta = yes ;
    public static boolean isPre = no;
    public static boolean isRelease = no;
    private static boolean integrationArgumentPresent;
    private static boolean betaEnvironmentArgumentPresent;
    public static final String crtRENDER = "Venom v3";
    private static final String BLD = "21006";
    private static final String VER = "4.7.7";
    public static final String VERSION = "Nelian v" + VER;
    public static final String BUILD = "Nelian Build " + BLD;
    public static final String ALL = "Nelian v" + VER + ", Build" + BLD;
    public static final String VERSION_NUMBER = VER;
    public static final String BUILD_NUMBER = BLD;

    public static void CheckBeta() {
        isBeta = isBetaEnvironment();
        isPre = false;
        isRelease = integrationArgumentPresent;
    }

    public static void configureLaunchEnvironment(boolean integrationPresent, boolean betaEnvironmentPresent) {
        integrationArgumentPresent = integrationPresent;
        betaEnvironmentArgumentPresent = betaEnvironmentPresent;
        CheckBeta();
    }

    /** --betaenv: development start (e.g. Eclipse) that may run without Nelian Launcher. */
    public static boolean devLaunchAllowed() {
        return betaEnvironmentArgumentPresent;
    }

    public static boolean isTestEnvironment() {
        return !integrationArgumentPresent;
    }

    public static boolean isBetaEnvironment() {
        return isTestEnvironment() && betaEnvironmentArgumentPresent;
    }

    public static boolean blocksOnlineServers() {
        return !integrationArgumentPresent;
    }

    public static boolean blocksAllServerConnections() {
        return !integrationArgumentPresent && !betaEnvironmentArgumentPresent;
    }
    public static String getVersion() {
        return VERSION;
    }
    
    public static String getBuild() {
        return BUILD;
    }
    
    public static String getAll() {
        return ALL;
    }

    public static String getVersionNumber() {
        return VERSION_NUMBER;
    }
    
    public static String getBuildNumber() {
        return BUILD_NUMBER;
    }
    
    public String version() {
        return VERSION;
    }
    
    public String build() {
        return BUILD;
    }
    
    public String all() {
        return ALL;
    }
    
    @Override
    public String toString() {
        return ALL;
    }
}

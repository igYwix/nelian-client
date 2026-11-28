package client.Nelian;

import com.mojang.util.UndashedUuid;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Switches the game's signed-in account (Microsoft or offline). Client thread only. */
public final class NelianSession {
    private static final Logger LOGGER = LogManager.getLogger("NelianSession");

    private NelianSession() { }

    /** uuid may be dashed or undashed; an empty token means an offline account. */
    public static boolean set(String name, String uuid, String token) {
        try {
            UUID id = uuid.contains("-") ? UUID.fromString(uuid) : UndashedUuid.fromStringLenient(uuid);
            User user = new User(name, id, token == null ? "" : token, Optional.empty(), Optional.empty());
            Minecraft.getInstance().nelianSetUser(user);
            return true;
        } catch (Exception ex) {
            LOGGER.warn("Couldn't switch session: " + ex);
            return false;
        }
    }
}

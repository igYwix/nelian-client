package client.Nelian;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

import java.io.InputStream;
import java.time.LocalDate;

/**
 * Winter extras, on by themselves every December and off again in January: snow over the menu
 * background, the winter title panorama and Cheren (the logo octopus) in a santa hat.
 * {@code NELIAN_SEASON=winter|off} forces them on or off (testing). Read once per game start.
 */
public final class Seasonal {
    private static Boolean winter;

    private Seasonal() { }

    public static boolean winter() {
        if (winter == null) {
            String o = System.getenv("NELIAN_SEASON");
            if ("winter".equalsIgnoreCase(o)) winter = Boolean.TRUE;
            else if ("off".equalsIgnoreCase(o)) winter = Boolean.FALSE;
            else winter = LocalDate.now().getMonthValue() == 12;
        }
        return winter;
    }

    /** {@code xmas} in winter when that resource exists, otherwise {@code normal}. */
    public static ResourceLocation pick(ResourceLocation normal, ResourceLocation xmas) {
        return winter() && exists(xmas) ? xmas : normal;
    }

    public static boolean exists(ResourceLocation res) {
        try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(res).getInputStream()) {
            return in != null;
        } catch (Exception e) {
            return false;
        }
    }
}

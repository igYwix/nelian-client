package client.Nelian;

import java.time.LocalDate;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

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
    public static Identifier pick(Identifier normal, Identifier xmas) {
        return winter() && Minecraft.getInstance().getResourceManager().getResource(xmas).isPresent() ? xmas : normal;
    }

    /**
     * Title panorama base path for {@code CubeMap}: in December the winter faces ({@code background/winter/})
     * when the jar has all six. Asked before resources load ({@code GameRenderer}), so it looks at the
     * classpath; a missing face would crash the cube map ("textures must be square").
     */
    public static Identifier panorama() {
        if (winter()) {
            boolean all = true;
            for (int i = 0; i < 6 && all; i++) {
                all = Seasonal.class.getResource("/assets/minecraft/textures/gui/title/background/winter/panorama_" + i + ".png") != null;
            }
            if (all) return Identifier.withDefaultNamespace("textures/gui/title/background/winter/panorama");
        }
        return Identifier.withDefaultNamespace("textures/gui/title/background/panorama");
    }
}

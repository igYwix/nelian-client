package client.Nelian.gui;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Optional mod card icons: {@code assets/minecraft/nelian/icons/<key>.png}, key = lower case letters and digits. */
public final class ModIcons {
    private static final Map<String, Identifier> CACHE = new HashMap<>();
    private static final Set<String> MISSING = new HashSet<>();

    private ModIcons() { }

    private static final Map<String, String> KEYS = new HashMap<>();

    public static String key(String modName) {
        if (modName == null) return "";
        // The mod menu asks for every card every frame; the regex ran each time.
        String k = KEYS.get(modName);
        if (k == null) {
            k = modName.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
            KEYS.put(modName, k);
        }
        return k;
    }

    public static Identifier get(String modName) {
        String key = key(modName);
        if (key.isEmpty() || MISSING.contains(key)) return null;
        Identifier id = CACHE.get(key);
        if (id != null) return id;
        id = Identifier.fromNamespaceAndPath("minecraft", "nelian/icons/" + key + ".png");
        if (Minecraft.getInstance().getResourceManager().getResource(id).isPresent()) {
            CACHE.put(key, id);
            return id;
        }
        MISSING.add(key);
        return null;
    }

    public static void reload() {
        CACHE.clear();
        MISSING.clear();
    }

    /** Draws the icon stretched into a size x size square. False when the mod has no icon. */
    public static boolean draw(GuiGraphics g, String modName, int x, int y, int size, float alpha) {
        Identifier id = get(modName);
        if (id == null) return false;
        g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0.0F, 0.0F, size, size, 1, 1, 1, 1, Draw.alpha(0xFFFFFFFF, alpha));
        return true;
    }
}

package client.Nelian.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.client.renderer.texture.ITextureObject;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class ModIcons {

    private static final Map<String, ResourceLocation> cache = new HashMap<>();
    private static final Set<String> missing = new HashSet<>();

    private ModIcons() {}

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

    public static ResourceLocation get(String modName) {
        String key = key(modName);
        if (key.isEmpty() || missing.contains(key)) return null;

        ResourceLocation loc = cache.get(key);
        if (loc != null) return loc;

        loc = new ResourceLocation("nelian/icons/" + key + ".png");
        try {
            Minecraft.getMinecraft().getResourceManager().getResource(loc).getInputStream().close();
            cache.put(key, loc);
            return loc;
        } catch (Exception e) {
            missing.add(key);
            return null;
        }
    }

    /**
     * Vector-style icons (128px and up) get linear filtering + mipmaps so they stay smooth when
     * drawn at ~22 GUI units. 64px pixel-art icons keep vanilla nearest filtering.
     * Runs once per texture object (a resource reload creates new objects, so it re-applies).
     */
    private static final Set<ITextureObject> filtered =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<ITextureObject, Boolean>());

    private static void applySmoothFilter(ITextureObject tex) {
        if (tex == null || !filtered.add(tex)) return;
        int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        if (w < 128) return;

        boolean mip = false;
        try {
            if (GLContext.getCapabilities().OpenGL30) {
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
                mip = true;
            } else if (GLContext.getCapabilities().GL_EXT_framebuffer_object) {
                EXTFramebufferObject.glGenerateMipmapEXT(GL11.GL_TEXTURE_2D);
                mip = true;
            }
        } catch (Throwable ignored) {}

        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER,
                mip ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
    }

    public static boolean has(String modName) {
        return get(modName) != null;
    }

    public static void reload() {
        cache.clear();
        missing.clear();
    }

    public static boolean draw(String modName, float x, float y, float size, float alpha) {
        ResourceLocation loc = get(modName);
        if (loc == null) return false;

        Minecraft.getMinecraft().getTextureManager().bindTexture(loc);
        applySmoothFilter(Minecraft.getMinecraft().getTextureManager().getTexture(loc));
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, alpha);

        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0f, 0f); GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(0f, 1f); GL11.glVertex2f(x, y + size);
        GL11.glTexCoord2f(1f, 1f); GL11.glVertex2f(x + size, y + size);
        GL11.glTexCoord2f(1f, 0f); GL11.glVertex2f(x + size, y);
        GL11.glEnd();

        GlStateManager.color(1f, 1f, 1f, 1f);
        return true;
    }
}
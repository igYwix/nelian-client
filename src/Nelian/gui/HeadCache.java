package client.Nelian.gui;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.minecraft.MinecraftProfileTexture.Type;
import com.mojang.util.UUIDTypeAdapter;

import client.Nelian.NelianPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;

/**
 * Player faces for account lists and the account panel, taken from the player's own skin texture
 * through Minecraft's SkinManager (PNG cached on disk under assets/skins). The skin URL of every
 * UUID is remembered in {@code Nelian/heads.properties}, so after the first lookup the face loads
 * from disk without asking Mojang again. Offline accounts and anything still loading show the
 * default skin.
 */
public final class HeadCache {
    private static final Map<String, ResourceLocation> SKINS = new ConcurrentHashMap<String, ResourceLocation>();
    private static final Map<String, Boolean> REQUESTED = new ConcurrentHashMap<String, Boolean>();
    private static Properties urls;

    private HeadCache() { }

    /** Draws a square face of the given size. {@code uuid} null = offline account. */
    public static void draw(String uuid, float x, float y, float size, float alpha) {
        draw(uuid, x, y, size, 0f, alpha);
    }

    /** Draws a face with rounded corners ({@code radius} in screen pixels, 0 = square). */
    public static void draw(String uuid, float x, float y, float size, float radius, float alpha) {
        drawFace(skin(uuid), x, y, size, radius, alpha);
    }

    /** Full 64x64 skin texture for the UUID (dashes optional); default skin until it is loaded. */
    public static ResourceLocation skin(String uuid) {
        String key = normalize(uuid);
        if (key == null) return DefaultPlayerSkin.getDefaultSkinLegacy();

        ResourceLocation loc = SKINS.get(key);
        if (loc != null) return loc;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null && key.equals(normalize(mc.getSession().getPlayerID()))) {
            ResourceLocation own = ((AbstractClientPlayer) mc.thePlayer).getLocationSkin();
            if (own != null && !own.equals(defaultSkin(key))) return own;
        }

        if (REQUESTED.putIfAbsent(key, Boolean.TRUE) == null) load(key);
        return defaultSkin(key);
    }

    /** Draws the face and hat layer of a 64x64 skin texture as a (rounded) square. */
    public static void drawFace(ResourceLocation skin, float x, float y, float size, float radius, float alpha) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(skin);
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);
        roundedTexturedQuad(x, y, size, radius, 8f / 64f, 8f / 64f, 8f / 64f);
        roundedTexturedQuad(x, y, size, radius, 40f / 64f, 8f / 64f, 8f / 64f);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void roundedTexturedQuad(float x, float y, float size, float radius, float u0, float v0, float uv) {
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        float r = Math.max(0f, Math.min(radius, size / 2f));
        wr.begin(6, DefaultVertexFormats.POSITION_TEX);
        vertex(wr, x, y, size, u0, v0, uv, x + size / 2f, y + size / 2f);
        if (r <= 0f) {
            vertex(wr, x, y, size, u0, v0, uv, x, y);
            vertex(wr, x, y, size, u0, v0, uv, x, y + size);
            vertex(wr, x, y, size, u0, v0, uv, x + size, y + size);
            vertex(wr, x, y, size, u0, v0, uv, x + size, y);
            vertex(wr, x, y, size, u0, v0, uv, x, y);
        } else {
            int steps = Math.max(4, (int) Math.ceil(r * 1.5f));
            // corner centres in counter-clockwise screen order: top-left, bottom-left, bottom-right, top-right
            float[][] corners = {
                    { x + r, y + r, 90f },
                    { x + r, y + size - r, 180f },
                    { x + size - r, y + size - r, 270f },
                    { x + size - r, y + r, 0f } };
            for (float[] c : corners) {
                for (int i = 0; i <= steps; i++) {
                    double ang = Math.toRadians(c[2] + 90.0 * i / steps);
                    vertex(wr, x, y, size, u0, v0, uv, c[0] + (float) Math.cos(ang) * r, c[1] - (float) Math.sin(ang) * r);
                }
            }
            vertex(wr, x, y, size, u0, v0, uv, x + r, y);
        }
        tess.draw();
    }

    private static void vertex(WorldRenderer wr, float x, float y, float size, float u0, float v0, float uv, float px, float py) {
        wr.pos(px, py, 0).tex(u0 + (px - x) / size * uv, v0 + (py - y) / size * uv).endVertex();
    }

    private static void load(final String key) {
        final Minecraft mc = Minecraft.getMinecraft();
        final String known = urls().getProperty(key);
        if (known != null) {
            // Skin URL already known: SkinManager reads the PNG from assets/skins, no network if cached.
            mc.addScheduledTask(new Runnable() {
                public void run() {
                    apply(key, new MinecraftProfileTexture(known, null));
                }
            });
        }

        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    UUID id = UUIDTypeAdapter.fromString(key);
                    GameProfile profile = new GameProfile(id, null);
                    if (key.equals(normalize(mc.getSession().getPlayerID())) && !mc.getProfileProperties().isEmpty()) {
                        profile.getProperties().putAll(mc.getProfileProperties());
                    }
                    Map<Type, MinecraftProfileTexture> tex = mc.getSessionService().getTextures(profile, false);
                    if (!tex.containsKey(Type.SKIN)) {
                        profile = mc.getSessionService().fillProfileProperties(new GameProfile(id, null), false);
                        tex = mc.getSessionService().getTextures(profile, false);
                    }
                    final MinecraftProfileTexture skin = tex.get(Type.SKIN);
                    if (skin == null || skin.getUrl().equals(known)) return;
                    remember(key, skin.getUrl());
                    mc.addScheduledTask(new Runnable() {
                        public void run() {
                            apply(key, skin);
                        }
                    });
                } catch (Exception ignored) {
                    // keeps the cached or default skin
                }
            }
        }, "Nelian-Head");
        t.setDaemon(true);
        t.start();
    }

    private static void apply(String key, MinecraftProfileTexture texture) {
        try {
            SKINS.put(key, Minecraft.getMinecraft().getSkinManager().loadSkin(texture, Type.SKIN));
        } catch (Exception ignored) {
        }
    }

    private static ResourceLocation defaultSkin(String key) {
        try {
            return DefaultPlayerSkin.getDefaultSkin(UUIDTypeAdapter.fromString(key));
        } catch (Exception e) {
            return DefaultPlayerSkin.getDefaultSkinLegacy();
        }
    }

    private static String normalize(String uuid) {
        if (uuid == null) return null;
        String s = uuid.replace("-", "").trim().toLowerCase();
        return s.length() == 32 ? s : null;
    }

    private static File urlsFile() {
        return new File(NelianPlatform.nelianDir(), "heads.properties");
    }

    private static synchronized Properties urls() {
        if (urls == null) {
            urls = new Properties();
            File f = urlsFile();
            if (f.isFile()) {
                InputStream in = null;
                try {
                    in = new FileInputStream(f);
                    urls.load(in);
                } catch (Exception ignored) {
                } finally {
                    if (in != null) try { in.close(); } catch (Exception ignored) { }
                }
            }
        }
        return urls;
    }

    private static synchronized void remember(String key, String url) {
        Properties p = urls();
        p.setProperty(key, url);
        OutputStream out = null;
        try {
            File f = urlsFile();
            f.getParentFile().mkdirs();
            out = new FileOutputStream(f);
            p.store(out, "Nelian skin URLs by UUID");
        } catch (Exception ignored) {
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) { }
        }
    }
}

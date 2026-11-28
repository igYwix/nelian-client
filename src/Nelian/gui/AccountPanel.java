package client.Nelian.gui;

import java.awt.Color;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;

import com.mojang.authlib.GameProfile;
import client.Nelian.Render.animation.Animation;
import client.Nelian.Render.animation.Easing;
import client.Nelian.Render.RenderUtil;
import client.Nelian.Render.glass.GlassStyle;
import client.Nelian.Render.glass.LiquidGlass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;

public class AccountPanel {

    private int x, y;
    private int width = 148;
    private int height = 44;
    private float hover = 0f;
    private float clickpulse = 0f;
    private boolean copied = false;
    private long copiedshownat = -1L;
    private static final long copiedholdms = 1400L;
    private final Animation copymorph = new Animation(Easing.EASE_OUT_CUBIC, 220L);
    private long introstartms = -1L;
    private static final long textdelayms = 500L;
    private static final int charstaggerms = 55;
    private static final int scramblems = 300;
    private static final int scramblestepms = 40;
    private static final int stagegapms = 150;
    private static final int hintfadems = 350;
    private static final String namescambleset = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_";
    private static final String uuidscrambleset = "0123456789abcdef";
    private static final ResourceLocation clicksound = new ResourceLocation("gui.button.press");
    private long lastsoundtime = 0;
    private int lastplayedcharindex = -1;
    private boolean namehoundscomplete = false;
    private boolean uuidsoundcomplete = false;
    private static final int uuidvisiblechars = 13;
    private static final String uuidmask = "***";
    private static final int cbg = 0xE60F1422;
    private static final int cbghover = 0xE61A2740;
    private static final int caccent = 0xFF4F8EFF;
    private static final int caccentdim = 0x554F8EFF;
    private static final int cname = 0xFFF1F5F9;
    private static final int chint = 0xFF7FA8FF;
    private static final int ccopied = 0xFF3DD68C;
    private static final int cuuiddim = 0xFF5B6B85;
    private static final int conlinedot = 0xFF3DD68C;
    private static final int cborder = 0x24FFFFFF;
    private static final int cshadow = 0x55000000;
    private static final int cavatarbg = 0xFF0C1120;
    private static final int cornerr = 8;
    private static final int avatarsz = 26;
    private static final int avatarradius = 5;
    private static final int pad = 9;
    private final GlassStyle glassStyle = GlassStyle.panel().shadow(12f).refraction(6f).edge(10f);

    public AccountPanel(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public void draw(Minecraft mc, int mouseX, int mouseY) {
        Session session = mc.getSession();

        if (introstartms < 0L) {
            introstartms = System.currentTimeMillis();
            resetsoundstate();
        }

        boolean hovered = isHovered(mouseX, mouseY);
        float targethover = hovered ? 1f : 0f;
        hover += (targethover - hover) * 0.12f;
        hover = clamp01(hover);

        if (clickpulse > 0f)
            clickpulse = Math.max(0f, clickpulse - 0.06f);
        if (copied && copiedshownat >= 0L && System.currentTimeMillis() - copiedshownat > copiedholdms) {
            copied = false;
        }
        copymorph.animateTo(copied ? 1.0 : 0.0);

        if (LiquidGlass.isSupported()) {
            glassStyle.tint(lerpcolor(0x480B0E18, 0x40121A2C, hover))
                    .frost(0.04f * clickpulse)
                    .glow(((int) (0x30 * hover) << 24) | (caccent & 0xFFFFFF))
                    .hover(hover, mouseX, mouseY);
            LiquidGlass.draw(x, y, width, height, cornerr + 2, glassStyle);
        } else {
            drawshadow(x + 3, y + 4, width, height, cornerr, cshadow);
            int bgcolor = lerpcolor(cbg, cbghover, hover);
            RenderUtil.roundedRectangle(x, y, width, height, cornerr, bgcolor);
            if (clickpulse > 0f) {
                int pulsealpha = (int) (0x44 * clickpulse);
                RenderUtil.roundedRectangle(x, y, width, height, cornerr, pulsealpha << 24);
            }
            RenderUtil.roundedOutlineRectangle(x, y, width, height, cornerr, 1.0, new Color(cborder, true));
        }

        int avatarx = x + pad;
        int avatary = y + (height - avatarsz) / 2;
        int textx = avatarx + avatarsz + 8;

        RenderUtil.roundedRectangle(avatarx - 1, avatary - 1, avatarsz + 2, avatarsz + 2, avatarradius + 1, cavatarbg);
        HeadCache.draw(session.getPlayerID(), avatarx, avatary, avatarsz, avatarradius, 1f);
        GlStateManager.disableBlend();

        int dotsz = 6;
        int dotx = avatarx + avatarsz - dotsz + 2;
        int doty = avatary + avatarsz - dotsz + 2;
        drawfilledcircle(dotx + dotsz / 2, doty + dotsz / 2, dotsz / 2 + 1, 0xFF0C1120);
        drawfilledcircle(dotx + dotsz / 2, doty + dotsz / 2, dotsz / 2 - 1, conlinedot);

        int namey = y + 8;
        long namestart = textdelayms;
        long nameend = drawscrambletextwithsound(mc, session.getUsername(), textx, namey, cname, namestart, namescambleset, true, "name");

        int hinty = y + 19;
        int uuidy = hinty + 10;

        GameProfile profile = mc.getSession().getProfile();
        String rawuuid = profile.getId() != null ? profile.getId().toString().replace("-", "") : "unknown";

        long uuidstart = nameend + stagegapms;
        long uuidend = drawanimateduuidwithsound(mc, rawuuid, textx, uuidy, uuidstart);

        long hintstart = namestart;
        float hintalpha = hintalphaat(hintstart);
        float morph = (float) copymorph.getValue();

        float hintfade = clamp01(1f - morph) * hintalpha;
        if (hintfade > 0.01f) {
            int hintoffsety = Math.round(morph * -5f);
            int ha = (int) ((0x99 + (int) (0x66 * hover)) * hintfade);
            mc.fontRendererObj.drawString("\u29C9 Click to copy", textx, hinty + hintoffsety, (ha << 24) | (chint & 0x00FFFFFF));
        }

        float copiedfade = clamp01(morph) * hintalpha;
        if (copiedfade > 0.01f) {
            int copiedoffsety = Math.round((1f - morph) * 5f);
            int ca = (int) (0xFF * copiedfade);
            mc.fontRendererObj.drawStringWithShadow("\u2714 Copied!", textx, hinty + copiedoffsety, (ca << 24) | (ccopied & 0x00FFFFFF));
        }
    }

    private void resetsoundstate() {
        lastsoundtime = 0;
        lastplayedcharindex = -1;
        namehoundscomplete = false;
        uuidsoundcomplete = false;
    }

    private void playclicksound(Minecraft mc) {
        if (mc.getSoundHandler() != null) {
            mc.getSoundHandler().playSound(PositionedSoundRecord.create(clicksound, 0.3f));
        }
    }

    private boolean shouldplaysound(long elapsed, int charindex, String type) {
        if (elapsed < 0) return false;
        long charstart = (long) charindex * charstaggerms;
        long localelapsed = elapsed - charstart;

        if (localelapsed >= 0 && localelapsed < 50) {
            int soundkey = charindex;
            if (type.equals("uuid")) soundkey += 1000;

            if (lastplayedcharindex != soundkey) {
                lastplayedcharindex = soundkey;
                return true;
            }
        }
        return false;
    }

    private long drawscrambletextwithsound(Minecraft mc, String text, int drawx, int drawy, int basecolor, long startdelayms, String scrambleset, boolean withshadow, String type) {
        long now = introstartms < 0L ? 0L : System.currentTimeMillis();
        long elapsed = introstartms < 0L ? -1L : (now - introstartms) - startdelayms;
        int cx = drawx;

        for (int i = 0; i < text.length(); i++) {
            char actualchar = text.charAt(i);
            long charstart = (long) i * charstaggerms;
            long localelapsed = elapsed - charstart;
            char display;
            float alpha;

            if (localelapsed < 0L) {
                display = actualchar;
                alpha = 0f;
            } else if (localelapsed < scramblems) {
                int stepindex = (int) (localelapsed / scramblestepms) + i * 5;
                display = scrambleset.charAt(Math.floorMod(stepindex, scrambleset.length()));
                alpha = clamp01(localelapsed / 90f);

                if (shouldplaysound(elapsed, i, type)) {
                    playclicksound(mc);
                }
            } else {
                display = actualchar;
                alpha = 1f;
            }

            String s = String.valueOf(display);
            if (alpha > 0f) {
                int color = applyalpha(basecolor, alpha);
                if (withshadow) {
                    mc.fontRendererObj.drawStringWithShadow(s, cx, drawy, color);
                } else {
                    mc.fontRendererObj.drawString(s, cx, drawy, color);
                }
            }
            cx += mc.fontRendererObj.getStringWidth(s);
        }

        long duration = (long) Math.max(text.length() - 1, 0) * charstaggerms + scramblems;
        if (elapsed >= duration && !namehoundscomplete) {
            namehoundscomplete = true;
        }
        return startdelayms + duration;
    }

    private long drawanimateduuidwithsound(Minecraft mc, String rawuuid, int drawx, int drawy, long startdelayms) {
        int len = Math.min(uuidvisiblechars, rawuuid.length());
        boolean masked = rawuuid.length() > len;
        String finalstr = rawuuid.substring(0, len) + (masked ? uuidmask : "");

        long now = introstartms < 0L ? 0L : System.currentTimeMillis();
        long elapsed = introstartms < 0L ? -1L : (now - introstartms) - startdelayms;
        int cx = drawx;

        for (int i = 0; i < finalstr.length(); i++) {
            char actualchar = finalstr.charAt(i);
            boolean ismaskchar = masked && i >= len;
            long charstart = (long) i * charstaggerms;
            long localelapsed = elapsed - charstart;
            char display;
            float alpha;

            if (localelapsed < 0L) {
                display = actualchar;
                alpha = 0f;
            } else if (ismaskchar) {
                display = actualchar;
                alpha = clamp01(localelapsed / 150f);
            } else if (localelapsed < scramblems) {
                int stepindex = (int) (localelapsed / scramblestepms) + i * 5;
                display = uuidscrambleset.charAt(Math.floorMod(stepindex, uuidscrambleset.length()));
                alpha = clamp01(localelapsed / 90f);

                if (shouldplaysound(elapsed, i, "uuid")) {
                    playclicksound(mc);
                }
            } else {
                display = actualchar;
                alpha = 1f;
            }

            String s = String.valueOf(display);
            if (alpha > 0f) {
                mc.fontRendererObj.drawString(s, cx, drawy, applyalpha(cuuiddim, alpha));
            }
            cx += mc.fontRendererObj.getStringWidth(s);
        }

        long duration = (long) Math.max(finalstr.length() - 1, 0) * charstaggerms + scramblems;
        if (elapsed >= duration && !uuidsoundcomplete) {
            uuidsoundcomplete = true;
        }
        return startdelayms + duration;
    }

    public void mouseClicked(int mouseX, int mouseY, int button, Minecraft mc) {
        if (button != 0) return;
        if (!isHovered(mouseX, mouseY)) return;

        String uuid = mc.getSession().getPlayerID();
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(uuid), null);
        clickpulse = 1f;
        copied = true;
        copiedshownat = System.currentTimeMillis();

        if (mc.getSoundHandler() != null) {
            mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 0.7f));
        }
    }

    private boolean isHovered(int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static int lerpcolor(int a, int b, float t) {
        int aa = (a >> 24) & 0xFF, ra = (a >> 16) & 0xFF, ga = (a >> 8) & 0xFF, ba = a & 0xFF;
        int ab = (b >> 24) & 0xFF, rb = (b >> 16) & 0xFF, gb = (b >> 8) & 0xFF, bb = b & 0xFF;
        int rra = aa + (int) ((ab - aa) * t);
        int rrr = ra + (int) ((rb - ra) * t);
        int rrg = ga + (int) ((gb - ga) * t);
        int rrb = ba + (int) ((bb - ba) * t);
        return (rra << 24) | (rrr << 16) | (rrg << 8) | rrb;
    }

    private static float easeoutcubic(float t) {
        float f = t - 1f;
        return f * f * f + 1f;
    }

    private float hintalphaat(long startdelayms) {
        if (introstartms < 0L) return 1f;
        long elapsed = System.currentTimeMillis() - introstartms - startdelayms;
        if (elapsed <= 0L) return 0f;
        float t = clamp01(elapsed / (float) hintfadems);
        return easeoutcubic(t);
    }

    private static int applyalpha(int color, float alpha) {
        int a = (int) (((color >>> 24) & 0xFF) * clamp01(alpha));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static void drawRect(int x1, int y1, int x2, int y2, int color) {
        Gui.drawRect(x1, y1, x2, y2, color);
    }

    private static void drawfilledcircle(int cx, int cy, int rad, int color) {
        if (rad <= 0 || ((color >> 24) & 0xFF) == 0) return;
        float a = ((color >> 24) & 0xFF) / 255f;
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = ((color) & 0xFF) / 255f;

        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(r, g, b, a);

        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(6, DefaultVertexFormats.POSITION);
        wr.pos(cx, cy, 0).endVertex();
        int steps = Math.max(16, rad * 4);
        for (int i = 0; i <= steps; i++) {
            double ang = Math.toRadians(360.0 * i / steps);
            wr.pos(cx + rad * Math.cos(ang), cy + rad * Math.sin(ang), 0).endVertex();
        }
        tess.draw();

        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    private static void drawshadow(int x, int y, int width, int height, int radius, int basecolor) {
        int layers = 6;
        for (int i = layers; i > 0; i--) {
            int ba = (basecolor >> 24) & 0xFF;
            int la = (int) (ba * (float) (layers - i) / layers * 0.35f);
            RenderUtil.roundedRectangle(x - i, y - i, width + i * 2, height + i * 2, radius + i, (la << 24) | (basecolor & 0x00FFFFFF));
        }
    }
}
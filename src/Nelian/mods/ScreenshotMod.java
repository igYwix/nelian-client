package client.Nelian.mods;

import client.Nelian.NelianPlatform;
import client.Nelian.Nelianoptions;
import client.Nelian.Render.ShaderRect;
import client.Nelian.mods.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.function.Consumer;

/**
 * Screenshot mod (id 52). After F2 a preview slides in at the top right, drawn above every screen.
 * Hovering it (any open GUI frees the mouse) shows Copy / Folder / Open. The chat message gets the
 * same three buttons, without a preview.
 *
 * Hooks: {@code ScreenShotHelper} (preview + {@link #onSaved}), {@code venom/EntityRenderer} after the
 * current screen ({@link #render}), {@code GuiScreen.handleInput} ({@link #consumeMouseEvent}) and
 * {@code GuiScreen.handleComponentClick} ({@link #handleClick}).
 *
 * Chat buttons are RUN_COMMAND events with a private prefix; they are handled locally and never sent.
 * Actions only accept .png files inside the screenshots folder, so a server message carrying the same
 * prefix can't reach any other file.
 */
public final class ScreenshotMod {

    public static final Setting.Bool SHOW_PREVIEW = new Setting.Bool("Show Preview", true);
    public static final Setting.Slider DURATION = new Setting.Slider("Duration (s)", 5f, 2f, 10f, 1f);
    public static final Setting.Bool CHAT_BUTTONS = new Setting.Bool("Chat Buttons", true);

    private static final String PREFIX = "nelian:screenshot:";
    private static final int PREVIEW_WIDTH = 384;

    private static final long IN_MS = 280L, OUT_MS = 220L;
    private static final int WIDTH = 150, PAD = 4, MARGIN = 8, BTN_H = 14, BTN_GAP = 4;
    private static final String[] LABELS = {"Copy", "Folder", "Open"};

    // toast state (render thread only)
    private static File file;
    private static ResourceLocation texture;
    private static DynamicTexture dynamic;
    private static int texW, texH;
    private static long phaseStart, lastFrame;
    private static int phase; // 0 hidden, 1 in, 2 hold, 3 out
    private static float held, hover;
    private static String flash;
    private static long flashUntil;
    private static boolean pressConsumed;

    // last drawn layout, used by clicks
    private static float cardX, cardY, cardW, cardH;
    private static final float[][] buttons = new float[3][4];
    private static boolean buttonsLive;

    private static int counter;

    private ScreenshotMod() {}

    public static boolean enabled() {
        return Nelianoptions.screenshotModEnabled;
    }

    // ------------------------------------------------------------------ saving

    /** Worker thread: a small copy of the screenshot for the toast, or null when no toast is shown. */
    public static BufferedImage makePreview(BufferedImage full) {
        if (!enabled() || !SHOW_PREVIEW.isOn() || full == null) return null;
        int w = Math.min(PREVIEW_WIDTH, full.getWidth());
        int h = Math.max(1, Math.round(full.getHeight() * (w / (float) full.getWidth())));
        BufferedImage small = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(full.getScaledInstance(w, h, Image.SCALE_AREA_AVERAGING), 0, 0, null);
        g.dispose();
        return small;
    }

    /** Render thread, after the PNG is written. Starts the toast and adds the chat buttons. */
    public static IChatComponent onSaved(IChatComponent message, File saved, BufferedImage preview) {
        if (!enabled() || saved == null) return message;
        if (preview != null) show(saved, preview);
        if (CHAT_BUTTONS.isOn()) {
            String path = saved.getAbsolutePath();
            message.appendSibling(new ChatComponentText(" "));
            message.appendSibling(chatButton("Copy", "copy", path, "Copy the image to the clipboard"));
            message.appendSibling(new ChatComponentText(" "));
            message.appendSibling(chatButton("Folder", "folder", path, "Show it in the screenshots folder"));
            message.appendSibling(new ChatComponentText(" "));
            message.appendSibling(chatButton("Open", "open", path, "Open the image"));
        }
        return message;
    }

    private static IChatComponent chatButton(String label, String action, String path, String tooltip) {
        ChatComponentText c = new ChatComponentText("[" + label + "]");
        ChatStyle s = new ChatStyle();
        s.setColor(EnumChatFormatting.AQUA);
        s.setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, PREFIX + action + ":" + path));
        s.setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ChatComponentText(tooltip)));
        c.setChatStyle(s);
        return c;
    }

    /** {@code GuiScreen.handleComponentClick}: true when the click was one of ours (handled here). */
    public static boolean handleClick(ClickEvent event) {
        if (event == null || event.getAction() != ClickEvent.Action.RUN_COMMAND) return false;
        String v = event.getValue();
        if (v == null || !v.startsWith(PREFIX)) return false;
        String rest = v.substring(PREFIX.length());
        int sep = rest.indexOf(':');
        if (sep < 0) return true;
        File target = screenshotFile(rest.substring(sep + 1));
        if (target == null) return true;
        String action = rest.substring(0, sep);
        if ("copy".equals(action)) {
            copy(target, ok -> chat(ok ? "Screenshot copied to the clipboard." : "Couldn't copy the screenshot."));
        } else if ("folder".equals(action)) {
            showInFolder(target);
        } else if ("open".equals(action)) {
            NelianPlatform.open(target);
        }
        return true;
    }

    private static void chat(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI == null) return;
        ChatComponentText c = new ChatComponentText(text);
        c.getChatStyle().setColor(EnumChatFormatting.GRAY);
        mc.ingameGUI.getChatGUI().printChatMessage(c);
    }

    /** The file if it is an existing .png directly inside the screenshots folder, else null. */
    private static File screenshotFile(String path) {
        try {
            File dir = new File(Minecraft.getMinecraft().mcDataDir, "screenshots").getCanonicalFile();
            File f = new File(path).getCanonicalFile();
            if (!f.isFile() || !dir.equals(f.getParentFile())) return null;
            return f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".png") ? f : null;
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ actions

    private static void copy(final File target, final Consumer<Boolean> done) {
        Thread t = new Thread(() -> {
            boolean ok;
            try {
                final BufferedImage img = ImageIO.read(target);
                ok = img != null;
                if (ok) {
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new Transferable() {
                        public DataFlavor[] getTransferDataFlavors() {
                            return new DataFlavor[] {DataFlavor.imageFlavor};
                        }

                        public boolean isDataFlavorSupported(DataFlavor f) {
                            return DataFlavor.imageFlavor.equals(f);
                        }

                        public Object getTransferData(DataFlavor f) throws UnsupportedFlavorException {
                            if (!isDataFlavorSupported(f)) throw new UnsupportedFlavorException(f);
                            return img;
                        }
                    }, null);
                }
            } catch (Throwable e) {
                ok = false;
            }
            final boolean result = ok;
            Minecraft.getMinecraft().addScheduledTask(() -> done.accept(result));
        }, "Nelian Screenshot Copy");
        t.setDaemon(true);
        t.start();
    }

    private static void showInFolder(File target) {
        if (NelianPlatform.WINDOWS) {
            try {
                new ProcessBuilder("explorer.exe", "/select,", target.getAbsolutePath()).start();
                return;
            } catch (Exception ignored) {
            }
        } else if (NelianPlatform.MAC) {
            try {
                new ProcessBuilder("/usr/bin/open", "-R", target.getAbsolutePath()).start();
                return;
            } catch (Exception ignored) {
            }
        }
        NelianPlatform.open(target.getParentFile());
    }

    // ------------------------------------------------------------------ toast

    private static void show(File saved, BufferedImage preview) {
        Minecraft mc = Minecraft.getMinecraft();
        dispose();
        dynamic = new DynamicTexture(preview);
        texture = mc.getTextureManager().getDynamicTextureLocation("nelian_screenshot_" + (counter++), dynamic);
        GlStateManager.bindTexture(dynamic.getGlTextureId());
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        texW = preview.getWidth();
        texH = preview.getHeight();
        file = saved;
        // a toast already on screen is replaced in place, without sliding out first
        phase = phase == 2 ? 2 : 1;
        phaseStart = Minecraft.getSystemTime();
        held = 0f;
        flash = null;
    }

    private static void dispose() {
        if (texture != null) {
            Minecraft.getMinecraft().getTextureManager().deleteTexture(texture);
        }
        texture = null;
        dynamic = null;
        buttonsLive = false;
    }

    private static boolean visible() {
        return phase != 0 && texture != null;
    }

    /** True when the mouse is free (a GUI is open), so the toast can be hovered and clicked. */
    private static boolean mouseFree() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.currentScreen != null || !Mouse.isGrabbed();
    }

    /** Draws the toast. Called every frame after the current screen (scaled GUI coordinates). */
    public static void render() {
        if (!visible()) return;
        Minecraft mc = Minecraft.getMinecraft();
        long now = Minecraft.getSystemTime();
        float dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;

        ScaledResolution sr = new ScaledResolution(mc);
        int sw = sr.getScaledWidth(), sh = sr.getScaledHeight();
        float w = Math.min(WIDTH, sw * 0.4f);
        float imgW = w - PAD * 2;
        float imgH = imgW * texH / (float) texW;
        float h = PAD + imgH + 5 + 8 + 5;

        // phase / slide
        float p;
        long t = now - phaseStart;
        if (phase == 1) {
            p = easeOut(t / (float) IN_MS);
            if (t >= IN_MS) { phase = 2; phaseStart = now; }
        } else if (phase == 2) {
            p = 1f;
            if (hover < 0.5f) held += dt;
            if (held >= DURATION.getFloat()) { phase = 3; phaseStart = now; }
        } else {
            p = 1f - easeOut(t / (float) OUT_MS);
            if (t >= OUT_MS) { phase = 0; dispose(); return; }
        }

        float x = sw - w - MARGIN + (1f - p) * (w + MARGIN + 4);
        float y = MARGIN;
        cardX = x; cardY = y; cardW = w; cardH = h;

        int mx = -1, my = -1;
        if (mouseFree()) {
            mx = Mouse.getX() * sw / mc.displayWidth;
            my = sh - Mouse.getY() * sh / mc.displayHeight - 1;
        }
        boolean over = phase == 2 && inside(mx, my, x, y, w, h);
        hover += ((over ? 1f : 0f) - hover) * Math.min(1f, dt * 14f);
        if (Math.abs(hover) < 0.01f) hover = 0f;

        float a = Math.max(0f, Math.min(1f, p));
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, 0f, 300f);
        GlStateManager.disableDepth();

        // card
        ShaderRect.draw(x, y, w, h, 7, 7, argb(0x14121A, 0.92f * a), argb(0x0E0D13, 0.92f * a),
                argb(0xFFFFFF, 0.10f * a), 1.0f, 3.0f);
        restore();

        // preview
        float ix = x + PAD, iy = y + PAD;
        mc.getTextureManager().bindTexture(texture);
        GlStateManager.color(1f, 1f, 1f, a);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0f, 0f); GL11.glVertex2f(ix, iy);
        GL11.glTexCoord2f(0f, 1f); GL11.glVertex2f(ix, iy + imgH);
        GL11.glTexCoord2f(1f, 1f); GL11.glVertex2f(ix + imgW, iy + imgH);
        GL11.glTexCoord2f(1f, 0f); GL11.glVertex2f(ix + imgW, iy);
        GL11.glEnd();
        GlStateManager.color(1f, 1f, 1f, 1f);

        FontRenderer fr = mc.fontRendererObj;
        boolean flashing = flash != null && now < flashUntil;
        String caption = flashing ? flash : "Screenshot saved";
        text(fr, caption, x + PAD + 1, iy + imgH + 5, flashing ? 0x7EDB9A : 0xF2F2F5, a);

        // hover: dim the image, show the three buttons
        buttonsLive = hover > 0.5f;
        if (hover > 0.01f) {
            ShaderRect.draw(ix, iy, imgW, imgH, 0, 0, argb(0x000000, 0.55f * hover * a), argb(0x000000, 0.55f * hover * a),
                    0, 0f, 0f);
            restore();
            float[] bw = new float[3];
            float total = BTN_GAP * 2;
            for (int i = 0; i < 3; i++) {
                bw[i] = fr.getStringWidth(LABELS[i]) + 12;
                total += bw[i];
            }
            float bx = ix + (imgW - total) / 2f, by = iy + (imgH - BTN_H) / 2f;
            for (int i = 0; i < 3; i++) {
                boolean bh = inside(mx, my, bx, by, bw[i], BTN_H);
                int fill = i == 0 ? 0x6F5FD0 : 0xFFFFFF;
                float fa = i == 0 ? (bh ? 1f : 0.85f) : (bh ? 0.30f : 0.18f);
                ShaderRect.draw(bx, by, bw[i], BTN_H, 4, 4, argb(fill, fa * hover * a), argb(fill, fa * hover * a),
                        0, 0f, 0f);
                restore();
                text(fr, LABELS[i], bx + (bw[i] - fr.getStringWidth(LABELS[i])) / 2f, by + 3, 0xFFFFFF, hover * a);
                buttons[i][0] = bx; buttons[i][1] = by; buttons[i][2] = bw[i]; buttons[i][3] = BTN_H;
                bx += bw[i] + BTN_GAP;
            }
        }

        GlStateManager.enableDepth();
        GlStateManager.popMatrix();
    }

    /**
     * {@code GuiScreen.handleInput}, for each mouse event: true when the event hit the toast and must not
     * reach the screen underneath. The release that belongs to a consumed press is consumed too.
     */
    public static boolean consumeMouseEvent() {
        int button = Mouse.getEventButton();
        if (button == -1) return false;
        boolean down = Mouse.getEventButtonState();
        if (!down) {
            if (pressConsumed) {
                pressConsumed = false;
                return true;
            }
            return false;
        }
        if (!visible() || phase != 2) return false;
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution sr = new ScaledResolution(mc);
        int sw = sr.getScaledWidth(), sh = sr.getScaledHeight();
        int mx = Mouse.getEventX() * sw / mc.displayWidth;
        int my = sh - Mouse.getEventY() * sh / mc.displayHeight - 1;
        if (!inside(mx, my, cardX, cardY, cardW, cardH)) return false;
        pressConsumed = true;
        if (button != 0 || !buttonsLive || file == null) return true;
        for (int i = 0; i < 3; i++) {
            float[] b = buttons[i];
            if (!inside(mx, my, b[0], b[1], b[2], b[3])) continue;
            final File target = file;
            if (i == 0) {
                copy(target, ok -> {
                    if (target != file) return;
                    flash = ok ? "Copied to clipboard" : "Couldn't copy";
                    flashUntil = Minecraft.getSystemTime() + 1800L;
                    held = Math.min(held, DURATION.getFloat() - 1.8f);
                });
            } else if (i == 1) {
                showInFolder(target);
            } else {
                NelianPlatform.open(target);
            }
            mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord.create(
                    new ResourceLocation("gui.button.press"), 1.0F));
            break;
        }
        return true;
    }

    // ------------------------------------------------------------------ helpers

    private static boolean inside(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static float easeOut(float t) {
        t = Math.max(0f, Math.min(1f, t));
        float f = 1f - t;
        return 1f - f * f * f;
    }

    private static int argb(int rgb, float a) {
        int al = Math.round(Math.max(0f, Math.min(1f, a)) * 255f);
        return (al << 24) | (rgb & 0xFFFFFF);
    }

    /** Font renderer draws alpha < 4 as opaque, so skip nearly invisible text. */
    private static void text(FontRenderer fr, String s, float x, float y, int rgb, float a) {
        int al = Math.round(Math.max(0f, Math.min(1f, a)) * 255f);
        if (al < 8) return;
        fr.drawString(s, x, y, (al << 24) | (rgb & 0xFFFFFF), false);
        restore();
    }

    private static void restore() {
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}

package client.Nelian.mods;

import client.Nelian.NelianPlatform;
import client.Nelian.Nelianoptions;
import client.Nelian.gui.Draw;
import client.Nelian.mods.core.Setting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.io.File;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Screenshot mod (id 52), 1.21 port of the 1.8.9 mod (same settings). After F2 a preview slides in at
 * the top right, drawn after every screen and toast. Hovering it (any open screen frees the mouse)
 * shows Copy / Folder / Open; the chat message gets the same buttons, without a preview.
 *
 * Hooks: {@code Screenshot.grab} ({@link #makePreview}, {@link #onSaved}), {@code GameRenderer} after the
 * toasts ({@link #render}), {@code MouseHandler.onButton} ({@link #consumeClick}) and
 * {@code Screen.defaultHandleGameClickEvent} ({@link #handleClick}).
 *
 * Chat buttons are RunCommand events with a private prefix, handled locally and never sent. They only
 * accept .png files directly inside the screenshots folder.
 *
 * 1.21 runs with java.awt.headless=true, so Copy uses the system's own clipboard tool (PowerShell on
 * Windows, osascript on macOS, wl-copy/xclip on Linux); the path goes in an environment variable.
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
    private static Identifier texture;
    private static int texW, texH;
    private static long phaseStart, lastFrame;
    private static int phase; // 0 hidden, 1 in, 2 hold, 3 out
    private static float held, hover;
    private static String flash;
    private static long flashUntil;
    private static boolean pressConsumed;
    private static int counter;

    // last drawn layout, used by clicks (GUI coordinates)
    private static float cardX, cardY, cardW, cardH;
    private static final float[][] buttons = new float[3][4];
    private static boolean buttonsLive;

    private ScreenshotMod() {}

    public static boolean enabled() {
        return Nelianoptions.screenshotModEnabled;
    }

    // ------------------------------------------------------------------ saving

    /** IO thread: a small copy of the screenshot for the toast, or null when no toast is shown. */
    public static NativeImage makePreview(NativeImage full) {
        if (!enabled() || !SHOW_PREVIEW.isOn() || full == null) return null;
        int w = Math.min(PREVIEW_WIDTH, full.getWidth());
        int h = Math.max(1, Math.round(full.getHeight() * (w / (float) full.getWidth())));
        NativeImage small = new NativeImage(w, h, false);
        full.resizeSubRectTo(0, 0, full.getWidth(), full.getHeight(), small);
        return small;
    }

    /**
     * IO thread, after the PNG is written: adds the chat buttons and hands the preview to the render
     * thread. Takes ownership of {@code preview}.
     */
    public static Component onSaved(Component message, File saved, NativeImage preview) {
        if (!enabled() || saved == null) {
            if (preview != null) preview.close();
            return message;
        }
        if (preview != null) Minecraft.getInstance().execute(() -> show(saved, preview));
        if (!CHAT_BUTTONS.isOn()) return message;
        String path = saved.getAbsolutePath();
        MutableComponent out = message.copy();
        out.append(" ").append(chatButton("Copy", "copy", path, "Copy the image to the clipboard"));
        out.append(" ").append(chatButton("Folder", "folder", path, "Show it in the screenshots folder"));
        out.append(" ").append(chatButton("Open", "open", path, "Open the image"));
        return out;
    }

    private static Component chatButton(String label, String action, String path, String tooltip) {
        return Component.literal("[" + label + "]").withStyle(s -> s
                .withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent.RunCommand(PREFIX + action + ":" + path))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(tooltip))));
    }

    /** {@code Screen.defaultHandleGameClickEvent}: true when the click was one of ours (handled here). */
    public static boolean handleClick(ClickEvent event) {
        if (!(event instanceof ClickEvent.RunCommand(String v)) || v == null || !v.startsWith(PREFIX)) return false;
        String rest = v.substring(PREFIX.length());
        int sep = rest.indexOf(':');
        if (sep < 0) return true;
        File target = screenshotFile(rest.substring(sep + 1));
        if (target == null) return true;
        switch (rest.substring(0, sep)) {
            case "copy" -> copy(target, ok -> chat(ok ? "Screenshot copied to the clipboard." : "Couldn't copy the screenshot."));
            case "folder" -> showInFolder(target);
            case "open" -> NelianPlatform.open(target);
            default -> { }
        }
        return true;
    }

    private static void chat(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui == null) return;
        mc.gui.getChat().addMessage(Component.literal(text).withStyle(ChatFormatting.GRAY));
    }

    /** The file if it is an existing .png directly inside the screenshots folder, else null. */
    private static File screenshotFile(String path) {
        try {
            File dir = new File(Minecraft.getInstance().gameDirectory, "screenshots").getCanonicalFile();
            File f = new File(path).getCanonicalFile();
            if (!f.isFile() || !dir.equals(f.getParentFile())) return null;
            return f.getName().toLowerCase(Locale.ROOT).endsWith(".png") ? f : null;
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ actions

    private static void copy(File target, Consumer<Boolean> done) {
        Thread t = new Thread(() -> {
            boolean ok = copyImage(target);
            Minecraft.getInstance().execute(() -> done.accept(ok));
        }, "Nelian Screenshot Copy");
        t.setDaemon(true);
        t.start();
    }

    private static boolean copyImage(File target) {
        String path = target.getAbsolutePath();
        if (NelianPlatform.WINDOWS) {
            return run(path, "powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-Command",
                    "Add-Type -AssemblyName System.Windows.Forms,System.Drawing;"
                            + "$i=[System.Drawing.Image]::FromFile($env:NELIAN_SS_PATH);"
                            + "[System.Windows.Forms.Clipboard]::SetImage($i);$i.Dispose()");
        }
        if (NelianPlatform.MAC) {
            return run(path, "/usr/bin/osascript", "-e",
                    "set the clipboard to (read (POSIX file (system attribute \"NELIAN_SS_PATH\")) as «class PNGf»)");
        }
        return runWithInput(target, "wl-copy", "--type", "image/png")
                || run(path, "xclip", "-selection", "clipboard", "-t", "image/png", "-i", path);
    }

    private static boolean run(String path, String... command) {
        try {
            ProcessBuilder pb = new ProcessBuilder(command).redirectErrorStream(true);
            pb.environment().put("NELIAN_SS_PATH", path);
            Process p = pb.start();
            p.getInputStream().readAllBytes();
            return p.waitFor(10, java.util.concurrent.TimeUnit.SECONDS) && p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean runWithInput(File input, String... command) {
        try {
            Process p = new ProcessBuilder(command).redirectInput(input).redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            return p.waitFor(10, java.util.concurrent.TimeUnit.SECONDS) && p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static void showInFolder(File target) {
        try {
            if (NelianPlatform.WINDOWS) {
                new ProcessBuilder("explorer.exe", "/select,", target.getAbsolutePath()).start();
                return;
            }
            if (NelianPlatform.MAC) {
                new ProcessBuilder("/usr/bin/open", "-R", target.getAbsolutePath()).start();
                return;
            }
        } catch (Exception ignored) {
        }
        NelianPlatform.open(target.getParentFile());
    }

    // ------------------------------------------------------------------ toast

    private static void show(File saved, NativeImage preview) {
        Minecraft mc = Minecraft.getInstance();
        dispose();
        final String label = "nelian_screenshot_" + (counter++);
        DynamicTexture tex = new DynamicTexture(() -> label, preview) {
            {
                this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            }
        };
        texture = Identifier.fromNamespaceAndPath("minecraft", "nelian/" + label);
        mc.getTextureManager().register(texture, tex);
        texW = preview.getWidth();
        texH = preview.getHeight();
        file = saved;
        // a toast already on screen is replaced in place, without sliding out first
        phase = phase == 2 ? 2 : 1;
        phaseStart = System.currentTimeMillis();
        held = 0f;
        flash = null;
    }

    private static void dispose() {
        if (texture != null) Minecraft.getInstance().getTextureManager().release(texture);
        texture = null;
        buttonsLive = false;
    }

    private static boolean mouseFree() {
        Minecraft mc = Minecraft.getInstance();
        return mc.screen != null || !mc.mouseHandler.isMouseGrabbed();
    }

    /** Draws the toast. Called every frame after the screen and the vanilla toasts. */
    public static void render(GuiGraphics g, int mouseX, int mouseY) {
        if (phase == 0 || texture == null) return;
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;

        int sw = mc.getWindow().getGuiScaledWidth();
        float w = Math.min(WIDTH, sw * 0.4f);
        float imgW = w - PAD * 2;
        float imgH = imgW * texH / (float) texW;
        float h = PAD + imgH + 5 + 8 + 5;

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

        boolean free = mouseFree();
        double mx = free ? mouseX : -1, my = free ? mouseY : -1;
        boolean over = phase == 2 && Draw.inside(mx, my, x, y, w, h);
        hover += ((over ? 1f : 0f) - hover) * Math.min(1f, dt * 14f);
        if (Math.abs(hover) < 0.01f) hover = 0f;
        float a = Math.max(0f, Math.min(1f, p));

        g.nextStratum();
        Draw.glass(g, x, y, w, h, 7, 0xEB141218, 3f, a);

        float ix = x + PAD, iy = y + PAD;
        g.pose().pushMatrix();
        g.pose().translate(ix, iy);
        g.pose().scale(imgW / texW, imgH / texH);
        g.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0f, 0f, texW, texH, texW, texH, texW, texH,
                Draw.alpha(0xFFFFFFFF, a));
        g.pose().popMatrix();

        boolean flashing = flash != null && now < flashUntil;
        Draw.text(g, flashing ? flash : "Screenshot saved", x + PAD + 1, iy + imgH + 5,
                Draw.alpha(flashing ? 0xFF7EDB9A : 0xFFF2F2F5, a));

        buttonsLive = hover > 0.5f;
        if (hover > 0.01f) {
            g.fill(Math.round(ix), Math.round(iy), Math.round(ix + imgW), Math.round(iy + imgH),
                    Draw.alpha(0x8C000000, hover * a));
            float[] bw = new float[3];
            float total = BTN_GAP * 2;
            for (int i = 0; i < 3; i++) {
                bw[i] = Draw.width(LABELS[i]) + 12;
                total += bw[i];
            }
            float bx = ix + (imgW - total) / 2f, by = iy + (imgH - BTN_H) / 2f;
            for (int i = 0; i < 3; i++) {
                boolean bh = Draw.inside(mx, my, bx, by, bw[i], BTN_H);
                int fill = i == 0 ? (bh ? 0xFF6F5FD0 : 0xD96F5FD0) : (bh ? 0x4DFFFFFF : 0x2EFFFFFF);
                Draw.roundRect(g, bx, by, bw[i], BTN_H, 4, Draw.alpha(fill, hover * a));
                Draw.text(g, LABELS[i], bx + (bw[i] - Draw.width(LABELS[i])) / 2f, by + 3, Draw.alpha(0xFFFFFFFF, hover * a));
                buttons[i][0] = bx; buttons[i][1] = by; buttons[i][2] = bw[i]; buttons[i][3] = BTN_H;
                bx += bw[i] + BTN_GAP;
            }
        }
    }

    /**
     * {@code MouseHandler.onButton}, before the screen sees the event: true when it hit the toast and must
     * not reach the screen. The release that belongs to a consumed press is consumed too.
     */
    public static boolean consumeClick(double mx, double my, int button, boolean pressed) {
        if (!pressed) {
            if (pressConsumed) {
                pressConsumed = false;
                return true;
            }
            return false;
        }
        if (phase != 2 || texture == null || !Draw.inside(mx, my, cardX, cardY, cardW, cardH)) return false;
        pressConsumed = true;
        if (button != 0 || !buttonsLive || file == null) return true;
        for (int i = 0; i < 3; i++) {
            float[] b = buttons[i];
            if (!Draw.inside(mx, my, b[0], b[1], b[2], b[3])) continue;
            final File target = file;
            if (i == 0) {
                copy(target, ok -> {
                    if (target != file) return;
                    flash = ok ? "Copied to clipboard" : "Couldn't copy";
                    flashUntil = System.currentTimeMillis() + 1800L;
                    held = Math.min(held, DURATION.getFloat() - 1.8f);
                });
            } else if (i == 1) {
                showInFolder(target);
            } else {
                NelianPlatform.open(target);
            }
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            break;
        }
        return true;
    }

    private static float easeOut(float t) {
        t = Math.max(0f, Math.min(1f, t));
        float f = 1f - t;
        return 1f - f * f * f;
    }
}

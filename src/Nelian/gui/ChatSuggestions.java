package client.Nelian.gui;

import client.Nelian.Nelianoptions;
import client.Nelian.Render.RenderUtil;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.network.play.client.C14PacketTabComplete;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.input.Keyboard;

/**
 * Better Chat's command suggestions for 1.8.9, like the list 1.21 shows above the chat bar: it opens while a
 * command is typed, Tab / click fills one in, Up / Down and the wheel move through it, Escape hides it. For
 * anything that is not a command it opens with Tab (player names).
 *
 * In 1.8.9 only the server knows the completions (tab-complete packet, the one Tab always sent). Servers kick
 * for too many of them, so a word is asked for once and then narrowed down here while it is typed, after a
 * short pause and never more than twice a second.
 */
public final class ChatSuggestions {
    private static final int ROWS = 10, ROW_H = 12;
    private static final int PAUSE_TICKS = 3, REQUEST_GAP_TICKS = 10;

    private final GuiTextField input;
    private final FontRenderer font;
    /** Last answer: what stood before the word, the word it was asked for, and the completions. */
    private String base = "", askedWord = "";
    private List<String> all = new ArrayList<String>();
    private final List<String> shown = new ArrayList<String>();
    private int selected, offset;
    private String askedHead;     // text the last request was for; null = nothing asked yet
    private boolean waiting, tabWaiting;
    private String lastHead = "";
    private String appliedText;   // text after filling one in: the list stays, Tab goes on to the next
    private boolean hidden;       // Escape or chat history: closed until the text is edited
    private int ticks, editedAt, askedAt = -100;
    private int boxX, boxY, boxW, boxH, lastMouseX = -1, lastMouseY = -1;

    public ChatSuggestions(GuiTextField input, FontRenderer font) {
        this.input = input;
        this.font = font;
    }

    public static boolean on() {
        return Nelianoptions.betterChatEnabled;
    }

    private String head() {
        return input.getText().substring(0, input.getCursorPosition());
    }

    private static int wordStart(String head) {
        return head.lastIndexOf(' ') + 1;
    }

    public boolean isOpen() {
        return on() && !hidden && !shown.isEmpty();
    }

    // ------------------------------------------------------------------ asking the server

    /** Once per tick: follows the text and asks the server when a new word needs it. */
    public void tick() {
        ticks++;
        if (!on()) return;
        String head = head();
        if (!head.equals(lastHead)) {
            lastHead = head;
            editedAt = ticks;
            if (!input.getText().equals(appliedText)) {
                appliedText = null;
                tabWaiting = false;
                refilter(head);
            }
        }
        if (hidden || appliedText != null || !head.startsWith("/") || covers(head) || head.equals(askedHead)) return;
        if (ticks - editedAt >= PAUSE_TICKS && ticks - askedAt >= REQUEST_GAP_TICKS) ask(head);
    }

    /** The last answer also answers this text: same position, and the word only got longer. */
    private boolean covers(String head) {
        int ws = wordStart(head);
        return !waiting && askedHead != null && base.equals(head.substring(0, ws)) && startsWith(head.substring(ws), askedWord);
    }

    private void ask(String head) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || head.isEmpty()) return;
        BlockPos pos = null;
        if (mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            pos = mc.objectMouseOver.getBlockPos();
        }
        askedHead = head;
        askedAt = ticks;
        waiting = true;
        mc.thePlayer.sendQueue.addToSendQueue(new C14PacketTabComplete(head, pos));
    }

    /** The server's answer. Answers carry no id: one that does not fit the asked word belongs to an older request. */
    public void response(String[] completions) {
        if (!waiting || askedHead == null) return;
        int ws = wordStart(askedHead);
        String word = askedHead.substring(ws);
        List<String> list = new ArrayList<String>();
        for (String s : completions) {
            if (s.length() > 0 && !list.contains(s)) list.add(s);
        }
        boolean fits = list.isEmpty();
        for (String s : list) fits |= startsWith(s, word);
        if (!fits) return;
        waiting = false;
        base = askedHead.substring(0, ws);
        askedWord = word;
        all = list;
        refilter(head());
        if (tabWaiting) {
            tabWaiting = false;
            if (!shown.isEmpty()) apply(selected);
        }
    }

    private static boolean startsWith(String s, String prefix) {
        return s.regionMatches(true, 0, prefix, 0, prefix.length());
    }

    private void refilter(String head) {
        String before = selected < shown.size() ? shown.get(selected) : null;
        shown.clear();
        selected = offset = 0;
        int ws = wordStart(head);
        if (askedHead == null || !base.equals(head.substring(0, ws))) return;
        String word = head.substring(ws);
        if (!startsWith(word, askedWord)) return;
        for (String s : all) if (startsWith(s, word)) shown.add(s);
        // the word is already complete: nothing to suggest
        if (shown.size() == 1 && shown.get(0).equalsIgnoreCase(word)) shown.clear();
        int keep = before == null ? -1 : shown.indexOf(before);
        if (keep > 0) select(keep);
    }

    // ------------------------------------------------------------------ choosing

    private void select(int i) {
        int n = shown.size();
        if (n == 0) return;
        selected = (i % n + n) % n;
        if (selected < offset) offset = selected;
        else if (selected >= offset + ROWS) offset = selected - ROWS + 1;
    }

    private void apply(int i) {
        select(i);
        String text = input.getText();
        String rest = text.substring(input.getCursorPosition());
        String done = base + shown.get(selected);
        if ((done + rest).length() > input.getMaxStringLength()) return;
        input.setText(done + rest);
        input.setCursorPosition(done.length());
        appliedText = input.getText();
        lastHead = head();
    }

    /** Chat history put another text in the field: keep the list closed so Up / Down stay with the history. */
    public void historyUsed() {
        hidden = true;
        shown.clear();
    }

    /** True when the key was used by the suggestions. */
    public boolean key(int key) {
        if (!on()) return false;
        if (key == Keyboard.KEY_TAB) {
            if (isOpen()) {
                boolean again = input.getText().equals(appliedText);
                apply(again ? selected + (net.minecraft.client.gui.GuiScreen.isShiftKeyDown() ? -1 : 1) : selected);
            } else {
                hidden = false;
                appliedText = null;
                refilter(head());
                if (!shown.isEmpty()) {
                    apply(selected);
                } else if (!waiting || !head().equals(askedHead)) {
                    if (ticks - askedAt >= 2) ask(head()); // Tab held down must not flood the server
                    tabWaiting = waiting;
                } else {
                    tabWaiting = true;
                }
            }
            return true;
        }
        if (isOpen()) {
            if (key == Keyboard.KEY_UP) { select(selected - 1); return true; }
            if (key == Keyboard.KEY_DOWN) { select(selected + 1); return true; }
            if (key == Keyboard.KEY_ESCAPE) { hidden = true; return true; }
        }
        if (key != Keyboard.KEY_UP && key != Keyboard.KEY_DOWN) hidden = false; // typing opens it again
        return false;
    }

    private boolean inBox(int mx, int my) {
        return isOpen() && boxH > 0 && mx >= boxX && mx < boxX + boxW && my >= boxY && my < boxY + boxH;
    }

    public boolean click(int mx, int my, int button) {
        if (!inBox(mx, my)) return false;
        int i = offset + (my - boxY) / ROW_H;
        if (button == 0 && i < shown.size()) apply(i);
        return true;
    }

    public boolean wheel(int mx, int my, int direction) {
        if (!inBox(mx, my)) return false;
        offset = Math.max(0, Math.min(Math.max(0, shown.size() - ROWS), offset - direction));
        return true;
    }

    // ------------------------------------------------------------------ drawing

    /** Draws the list above the input bar ({@code barTop} is the bar's top edge). */
    public void draw(int screenWidth, int barTop, int mx, int my, float alpha) {
        if (!isOpen() || alpha <= 0.05F) return;
        int rows = Math.min(ROWS, shown.size());
        int w = 0;
        for (String s : shown) w = Math.max(w, font.getStringWidth(s));
        boolean scrolls = shown.size() > rows;
        boxW = Math.min(w + 8 + (scrolls ? 5 : 0), screenWidth - 8);
        boxH = rows * ROW_H;
        int left = Math.max(4, Math.min(textX(), screenWidth - boxW - 4));
        boxX = left;
        boxY = barTop - 5 - boxH;

        if (inBox(mx, my) && (mx != lastMouseX || my != lastMouseY)) {
            selected = Math.min(shown.size() - 1, offset + (my - boxY) / ROW_H);
        }
        lastMouseX = mx;
        lastMouseY = my;

        boolean light = Nelianoptions.betterChatLightTheme;
        int a = Math.round(Math.max(215, Nelianoptions.betterChatBackgroundOpacity) * alpha);
        double radius = Math.min(Nelianoptions.betterChatCornerRadius, 8);
        RenderUtil.roundedRectangle(boxX, boxY - 2, boxW, boxH + 4, radius, light ? new Color(245, 247, 250, a) : new Color(16, 16, 20, a));
        if (selected >= offset && selected < offset + rows) {
            RenderUtil.roundedRectangle(boxX + 2, boxY + (selected - offset) * ROW_H, boxW - 4 - (scrolls ? 5 : 0), ROW_H,
                    Math.min(3.0D, radius), new Color(0x6F, 0x5F, 0xD0, Math.round(255 * alpha)));
        }
        if (scrolls) {
            double thumb = Math.max(8.0D, boxH * rows / (double) shown.size());
            double top = boxY + (boxH - thumb) * offset / (double) (shown.size() - rows);
            RenderUtil.roundedRectangle(boxX + boxW - 4, top, 2, thumb, 1, light ? new Color(0, 0, 0, Math.round(100 * alpha)) : new Color(255, 255, 255, Math.round(136 * alpha)));
        }
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        int ta = Math.max(8, Math.round(255 * alpha)) << 24;
        for (int r = 0; r < rows; r++) {
            int i = offset + r;
            String s = w + 8 > screenWidth - 8 ? font.trimStringToWidth(shown.get(i), boxW - 8) : shown.get(i);
            int color = i == selected ? 0xFFFFFF : light ? 0x26272B : 0xB9B9C2;
            font.drawString(s, boxX + 4, boxY + r * ROW_H + 2, ta | color, !light);
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Where the completed word starts in the input bar, minus the list's padding. */
    private int textX() {
        String text = input.getText();
        int start = Math.min(base.length(), text.length());
        int x = font.getStringWidth(text.substring(0, start));
        int full = font.getStringWidth(text), room = input.getWidth();
        if (full > room) x = Math.max(0, x - (full - room)); // long text: the field shows its end
        else if (Nelianoptions.betterChatInputCentered) x += (room - full) / 2;
        return input.xPosition + x - 4;
    }
}

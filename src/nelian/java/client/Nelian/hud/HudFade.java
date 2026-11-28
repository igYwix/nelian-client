package client.Nelian.hud;

import client.Nelian.gui.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;

/**
 * Fades HUD widgets out while the tab list covers them and back in when it closes (1.8.9
 * {@code HudFade}). The tab list is drawn after the widgets, so the overlap test uses the box it
 * reported on its last draw ({@link #tabBounds}, from {@code PlayerTabOverlay} and {@code TabListHud}).
 * 1.8.9 drew a fading widget into an offscreen buffer; 1.21's GUI is deferred, so the fade is a
 * global alpha in {@link Draw} (shapes, text, icons); item icons are hidden below half alpha.
 */
public final class HudFade {
    private static final float HIDE_MS = 140.0F;
    private static final float SHOW_MS = 200.0F;
    private static final java.util.Map<Object, State> STATE = new java.util.IdentityHashMap<>();

    private static final class State {
        float progress = 1.0F;   // 1 = visible, 0 = hidden
        long last;
    }

    private static boolean tabKnown;
    private static int tabX0, tabY0, tabX1, tabY1;

    private HudFade() { }

    /** Called by the tab list renderers with the box they just drew (GUI coordinates). */
    public static void tabBounds(float x0, float y0, float x1, float y1) {
        tabX0 = (int) Math.floor(x0);
        tabY0 = (int) Math.floor(y0);
        tabX1 = (int) Math.ceil(x1);
        tabY1 = (int) Math.ceil(y1);
        tabKnown = true;
    }

    /** Same condition as {@code Gui.renderTabList}. */
    private static boolean tabOpen() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.options.keyPlayerList.isDown()) return false;
        Objective objective = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.LIST);
        return !(mc.isLocalServer() && mc.player.connection.getListedOnlinePlayers().size() <= 1 && objective == null);
    }

    /**
     * Fade of widget {@code key} with screen box (x, y, w, h); 0 = hidden (skip it), 1 = fully shown.
     * Sets {@link Draw#FADE} for the widget's draw; call {@link #end()} afterwards.
     */
    public static float begin(Object key, float x, float y, float w, float h) {
        long now = System.currentTimeMillis();
        State st = STATE.computeIfAbsent(key, k -> new State());
        boolean hide = tabKnown && tabOpen() && x < tabX1 && x + w > tabX0 && y < tabY1 && y + h > tabY0;
        float p = st.progress;
        if (st.last == 0L || now - st.last > 500L) {
            // not drawn recently (widget was off, or first frame): jump to the target
            p = hide ? 0.0F : 1.0F;
        } else {
            float dt = now - st.last;
            p = hide ? Math.max(0.0F, p - dt / HIDE_MS) : Math.min(1.0F, p + dt / SHOW_MS);
        }
        st.progress = p;
        st.last = now;
        float a = hide ? p * p * p : 1.0F - (1.0F - p) * (1.0F - p) * (1.0F - p);
        Draw.FADE = a;
        return a;
    }

    public static void end() {
        Draw.FADE = 1.0F;
    }

    /** Item icons cannot fade; they stay until the widget is half gone. */
    public static boolean itemsVisible() {
        return Draw.FADE >= 0.5F;
    }
}

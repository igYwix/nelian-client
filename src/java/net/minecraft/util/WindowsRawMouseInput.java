package net.minecraft.util;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.win32.StdCallLibrary;

import org.lwjgl.opengl.Display;

/** Uses Windows Raw Input so camera movement is not affected by cursor scaling or acceleration. */
public final class WindowsRawMouseInput {
    private static final int WM_INPUT = 0x00FF;
    private static final int RID_INPUT = 0x10000003;
    private static final int RIDEV_REMOVE = 0x00000001;
    private static final int GWL_WNDPROC = -4;
    private static final AtomicInteger DELTA_X = new AtomicInteger();
    private static final AtomicInteger DELTA_Y = new AtomicInteger();
    private static final AtomicBoolean RECEIVED_RAW_INPUT = new AtomicBoolean();

    private static NativeLibrary user32;
    private static Function getRawInputData;
    private static Function callWindowProc;
    private static Function setWindowProc;
    private static Function registerRawInput;
    private static Pointer window;
    private static long windowHandle;
    private static Pointer previousWindowProc;
    private static WindowProcedure windowProcedure;
    private static boolean installed;

    private WindowsRawMouseInput() {
    }

    private static long currentWindowHandle() throws Exception {
        Method getImplementation = Display.class.getDeclaredMethod("getImplementation");
        getImplementation.setAccessible(true);
        Object implementation = getImplementation.invoke(null);
        Field hwndField = implementation.getClass().getDeclaredField("hwnd");
        hwndField.setAccessible(true);
        return hwndField.getLong(implementation);
    }

    public static synchronized void install() {
        if (installed || !System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("windows")) {
            return;
        }

        try {
            user32 = NativeLibrary.getInstance("user32");
            getRawInputData = user32.getFunction("GetRawInputData", Function.ALT_CONVENTION);
            callWindowProc = user32.getFunction("CallWindowProcW", Function.ALT_CONVENTION);
            registerRawInput = user32.getFunction("RegisterRawInputDevices", Function.ALT_CONVENTION);
            try {
                setWindowProc = user32.getFunction("SetWindowLongPtrW", Function.ALT_CONVENTION);
            } catch (UnsatisfiedLinkError missingPtrApi) {
                setWindowProc = user32.getFunction("SetWindowLongW", Function.ALT_CONVENTION);
            }

            windowHandle = currentWindowHandle();
            window = Pointer.createConstant(windowHandle);

            windowProcedure = new WindowProcedure();
            // JNA turns a Callback argument into a native function pointer by itself.
            previousWindowProc = setWindowProc.invokePointer(new Object[] {window,
                    Integer.valueOf(GWL_WNDPROC), windowProcedure});
            if (previousWindowProc == null || Pointer.nativeValue(previousWindowProc) == 0L) {
                System.out.println("[RawInput] SetWindowLong returned null, raw input disabled.");
                windowProcedure = null;
                return;
            }

            int pointerSize = Native.POINTER_SIZE;
            Memory device = new Memory(pointerSize == 8 ? 16L : 12L);
            device.setShort(0L, (short) 0x01); // Generic Desktop Controls
            device.setShort(2L, (short) 0x02); // Mouse
            device.setInt(4L, 0); // Foreground window only
            device.setPointer(8L, window);

            if (register(device, 1)) {
                installed = true;
                System.out.println("[RawInput] installed on window " + windowHandle);
            } else {
                System.out.println("[RawInput] RegisterRawInputDevices failed, raw input disabled.");
                setWindowProc.invokePointer(new Object[] {window, Integer.valueOf(GWL_WNDPROC), previousWindowProc});
                previousWindowProc = null;
                windowProcedure = null;
            }
        } catch (Throwable error) {
            // Leave LWJGL's mouse input active if raw input cannot be installed.
            System.out.println("[RawInput] install failed, falling back to LWJGL mouse:");
            error.printStackTrace();
            restoreWindowProcedure();
            installed = false;
        }
    }

    /**
     * Display.setFullscreen() destroys and recreates the native window, which gives it a new HWND.
     * The old subclass and raw input registration die with the old window, so hook the new one.
     * Does nothing when the handle is unchanged, so the same window is never subclassed twice.
     */
    public static synchronized void ensureWindowHooked() {
        if (!installed) {
            return;
        }

        try {
            long current = currentWindowHandle();
            if (current == windowHandle) {
                return;
            }
            System.out.println("[RawInput] Window handle changed (" + windowHandle + " -> " + current + "), re-hooking.");
        } catch (Throwable ignored) {
            return;
        }

        installed = false;
        previousWindowProc = null;
        windowProcedure = null;
        window = null;
        discardPendingDeltas();
        install();
    }

    public static boolean isInstalled() {
        return installed;
    }

    public static boolean hasReceivedRawInput() {
        return RECEIVED_RAW_INPUT.get();
    }

    public static int consumeDeltaX() {
        return DELTA_X.getAndSet(0);
    }

    public static int consumeDeltaY() {
        return DELTA_Y.getAndSet(0);
    }

    public static void discardPendingDeltas() {
        DELTA_X.set(0);
        DELTA_Y.set(0);
        RECEIVED_RAW_INPUT.set(false);
    }

    public static synchronized void uninstall() {
        if (!installed) {
            return;
        }
        try {
            int pointerSize = Native.POINTER_SIZE;
            Memory device = new Memory(pointerSize == 8 ? 16L : 12L);
            device.setShort(0L, (short) 0x01);
            device.setShort(2L, (short) 0x02);
            device.setInt(4L, RIDEV_REMOVE);
            device.setPointer(8L, Pointer.NULL);
            register(device, 1);
        } catch (Throwable ignored) {
        }
        restoreWindowProcedure();
        DELTA_X.set(0);
        DELTA_Y.set(0);
        installed = false;
    }

    private static boolean register(Memory devices, int count) {
        return registerRawInput.invokeInt(new Object[] {devices, Integer.valueOf(count),
                Integer.valueOf(Native.POINTER_SIZE == 8 ? 16 : 12)}) != 0;
    }

    private static void restoreWindowProcedure() {
        if (window != null && previousWindowProc != null && setWindowProc != null) {
            try {
                setWindowProc.invokePointer(new Object[] {window, Integer.valueOf(GWL_WNDPROC), previousWindowProc});
            } catch (Throwable ignored) {
            }
        }
        previousWindowProc = null;
        windowProcedure = null;
        window = null;
    }

    private static void readRawMouse(Pointer rawInput) {
        try {
            Memory size = new Memory(4L);
            size.setInt(0L, 0);
            getRawInputData.invokeInt(new Object[] {rawInput, Integer.valueOf(RID_INPUT), Pointer.NULL, size,
                    Integer.valueOf(Native.POINTER_SIZE == 8 ? 24 : 16)});
            int bytes = size.getInt(0L);
            if (bytes < (Native.POINTER_SIZE == 8 ? 48 : 40) || bytes > 4096) {
                return;
            }

            Memory data = new Memory(bytes);
            size.setInt(0L, bytes);
            int result = getRawInputData.invokeInt(new Object[] {rawInput, Integer.valueOf(RID_INPUT), data, size,
                    Integer.valueOf(Native.POINTER_SIZE == 8 ? 24 : 16)});
            int headerSize = Native.POINTER_SIZE == 8 ? 24 : 16;
            if (result == -1 || data.getInt(0L) != 0) { // RIM_TYPEMOUSE
                return;
            }

            addSaturated(DELTA_X, data.getInt(headerSize + 12L));
            addSaturated(DELTA_Y, data.getInt(headerSize + 16L));
            RECEIVED_RAW_INPUT.set(true);
        } catch (Throwable ignored) {
        }
    }

    private static void addSaturated(AtomicInteger target, int delta) {
        for (;;) {
            int current = target.get();
            long sum = (long) current + delta;
            int next = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, sum));
            if (target.compareAndSet(current, next)) {
                return;
            }
        }
    }

    private static final class WindowProcedure implements StdCallLibrary.StdCallCallback {
        @SuppressWarnings("unused")
        public Pointer callback(Pointer hwnd, int message, Pointer wParam, Pointer lParam) {
            if (message == WM_INPUT) {
                readRawMouse(lParam);
            }
            return callWindowProc.invokePointer(new Object[] {previousWindowProc, hwnd, Integer.valueOf(message),
                    wParam, lParam});
        }
    }
}
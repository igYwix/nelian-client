using System.Runtime.InteropServices;
using System.Runtime.Versioning;

namespace Nelian.Platform
{
    /// <summary>
    /// The shell's own top bar on macOS and Linux (Windows: <see cref="WindowsChrome"/>).
    /// <list type="bullet">
    /// <item>Linux: the Photino window is created chromeless (<see cref="WantChromeless"/>); moving and
    /// resizing are handed to the window manager with <c>gtk_window_begin_move_drag</c> /
    /// <c>gtk_window_begin_resize_drag</c> (X11 and Wayland alike). The shell draws all eight resize edges.</item>
    /// <item>macOS: the native title bar stays but turns transparent over a full-size content view, so the
    /// shell's bar sits under the system's traffic-light buttons (native resize, snap and full screen
    /// keep working). Dragging the bar calls <c>performWindowDragWithEvent:</c>.</item>
    /// </list>
    /// Photino exposes no native handle outside Windows, so the window is found by its title.
    /// NELIAN_NATIVE_TITLEBAR=1 keeps the system title bar (the shell then hides its own bar).
    /// </summary>
    internal static class UnixChrome
    {
        private static string _title = "";
        private static IntPtr _window; // GtkWindow* (Linux) or NSWindow* (macOS)

        public static bool Active => _window != IntPtr.Zero;

        private static bool Disabled => Environment.GetEnvironmentVariable("NELIAN_NATIVE_TITLEBAR") == "1";

        /// <summary>Linux only: whether to create the window without decorations. Decided before the window exists.</summary>
        public static bool WantChromeless()
        {
            if (!OperatingSystem.IsLinux() || Disabled)
                return false;
            // without GTK we could not move the window afterwards: keep the system title bar then
            return NativeLibrary.TryLoad(Gtk, out _) && NativeLibrary.TryLoad(Gdk, out _);
        }

        /// <summary>Call from the window-created handler (UI thread).</summary>
        public static void Apply(string title)
        {
            if (Disabled || _window != IntPtr.Zero)
                return;
            _title = title;

            try
            {
                if (OperatingSystem.IsLinux())
                    _window = FindGtkWindow();
                else if (OperatingSystem.IsMacOS())
                    _window = SetUpMac();
            }
            catch
            {
                _window = IntPtr.Zero;
            }
        }

        /// <summary>
        /// Starts a native move (<see cref="WindowsChrome.HTCAPTION"/>) or resize (Windows hit-test codes
        /// 10–17) while the mouse button is held. Called on the UI thread from the shell's mousedown.
        /// </summary>
        public static void BeginDrag(int hitTest)
        {
            try
            {
                if (OperatingSystem.IsLinux())
                    LinuxDrag(hitTest);
                else if (OperatingSystem.IsMacOS())
                    MacDrag(hitTest);
            }
            catch
            {
            }
        }

        // ------------------------------------------------------------------ Linux (GTK 3)

        private const string Gtk = "libgtk-3.so.0";
        private const string Gdk = "libgdk-3.so.0";
        private const string GLib = "libglib-2.0.so.0";

        [SupportedOSPlatform("linux")]
        private static IntPtr FindGtkWindow()
        {
            IntPtr list = gtk_window_list_toplevels();
            IntPtr found = IntPtr.Zero, active = IntPtr.Zero;
            try
            {
                for (IntPtr node = list; node != IntPtr.Zero; node = Marshal.ReadIntPtr(node, IntPtr.Size))
                {
                    IntPtr w = Marshal.ReadIntPtr(node);
                    if (w == IntPtr.Zero)
                        continue;
                    if (Marshal.PtrToStringUTF8(gtk_window_get_title(w)) == _title)
                    {
                        found = w;
                        break;
                    }
                    if (active == IntPtr.Zero && gtk_window_is_active(w) != 0)
                        active = w;
                }
            }
            finally
            {
                if (list != IntPtr.Zero)
                    g_list_free(list);
            }
            return found != IntPtr.Zero ? found : active;
        }

        [SupportedOSPlatform("linux")]
        private static void LinuxDrag(int hitTest)
        {
            IntPtr w = _window;
            if (w == IntPtr.Zero)
                return;

            int x = 0, y = 0;
            IntPtr display = gdk_display_get_default();
            IntPtr seat = display != IntPtr.Zero ? gdk_display_get_default_seat(display) : IntPtr.Zero;
            IntPtr pointer = seat != IntPtr.Zero ? gdk_seat_get_pointer(seat) : IntPtr.Zero;
            if (pointer != IntPtr.Zero)
                gdk_device_get_position(pointer, IntPtr.Zero, out x, out y);

            uint time = gtk_get_current_event_time(); // 0 (GDK_CURRENT_TIME) outside a GTK event
            int edge = hitTest switch
            {
                WindowsChrome.HTTOPLEFT => 0,  // GDK_WINDOW_EDGE_NORTH_WEST
                WindowsChrome.HTTOP => 1,
                WindowsChrome.HTTOPRIGHT => 2,
                WindowsChrome.HTLEFT => 3,
                WindowsChrome.HTRIGHT => 4,
                HTBOTTOMLEFT => 5,
                HTBOTTOM => 6,
                HTBOTTOMRIGHT => 7,
                _ => -1,
            };

            if (edge < 0)
                gtk_window_begin_move_drag(w, 1, x, y, time);
            else
                gtk_window_begin_resize_drag(w, edge, 1, x, y, time);
        }

        public const int HTBOTTOM = 15, HTBOTTOMLEFT = 16, HTBOTTOMRIGHT = 17;

        [DllImport(Gtk)] private static extern IntPtr gtk_window_list_toplevels();
        [DllImport(Gtk)] private static extern IntPtr gtk_window_get_title(IntPtr window);
        [DllImport(Gtk)] private static extern int gtk_window_is_active(IntPtr window);
        [DllImport(Gtk)] private static extern void gtk_window_begin_move_drag(IntPtr window, int button, int rootX, int rootY, uint timestamp);
        [DllImport(Gtk)] private static extern void gtk_window_begin_resize_drag(IntPtr window, int edge, int button, int rootX, int rootY, uint timestamp);
        [DllImport(Gtk)] private static extern uint gtk_get_current_event_time();
        [DllImport(Gdk)] private static extern IntPtr gdk_display_get_default();
        [DllImport(Gdk)] private static extern IntPtr gdk_display_get_default_seat(IntPtr display);
        [DllImport(Gdk)] private static extern IntPtr gdk_seat_get_pointer(IntPtr seat);
        [DllImport(Gdk)] private static extern void gdk_device_get_position(IntPtr device, IntPtr screen, out int x, out int y);
        [DllImport(GLib)] private static extern void g_list_free(IntPtr list);

        // ------------------------------------------------------------------ macOS (AppKit through the Objective-C runtime)

        private const string ObjC = "/usr/lib/libobjc.A.dylib";
        private const ulong NSWindowStyleMaskFullSizeContentView = 1UL << 15;
        private const long NSWindowTitleHidden = 1;

        [SupportedOSPlatform("macos")]
        private static IntPtr SetUpMac()
        {
            IntPtr app = Msg(objc_getClass("NSApplication"), Sel("sharedApplication"));
            if (app == IntPtr.Zero)
                return IntPtr.Zero;

            IntPtr windows = Msg(app, Sel("windows"));
            ulong count = windows != IntPtr.Zero ? MsgU(windows, Sel("count")) : 0;
            IntPtr window = IntPtr.Zero;
            for (ulong i = 0; i < count && window == IntPtr.Zero; i++)
            {
                IntPtr w = MsgIdx(windows, Sel("objectAtIndex:"), i);
                IntPtr title = w != IntPtr.Zero ? Msg(w, Sel("title")) : IntPtr.Zero;
                if (title != IntPtr.Zero && Marshal.PtrToStringUTF8(Msg(title, Sel("UTF8String"))) == _title)
                    window = w;
            }
            if (window == IntPtr.Zero)
                return IntPtr.Zero;

            ulong mask = MsgU(window, Sel("styleMask"));
            MsgSetU(window, Sel("setStyleMask:"), mask | NSWindowStyleMaskFullSizeContentView);
            MsgSetBool(window, Sel("setTitlebarAppearsTransparent:"), true);
            MsgSetL(window, Sel("setTitleVisibility:"), NSWindowTitleHidden);
            return window;
        }

        [SupportedOSPlatform("macos")]
        private static void MacDrag(int hitTest)
        {
            // resizing stays native on macOS; only the bar's move comes here
            if (_window == IntPtr.Zero || hitTest != WindowsChrome.HTCAPTION)
                return;

            IntPtr app = Msg(objc_getClass("NSApplication"), Sel("sharedApplication"));
            IntPtr ev = app != IntPtr.Zero ? Msg(app, Sel("currentEvent")) : IntPtr.Zero;
            if (ev != IntPtr.Zero)
                MsgSet(_window, Sel("performWindowDragWithEvent:"), ev);
        }

        private static IntPtr Sel(string name) => sel_registerName(name);

        [DllImport(ObjC)] private static extern IntPtr objc_getClass(string name);
        [DllImport(ObjC)] private static extern IntPtr sel_registerName(string name);
        [DllImport(ObjC, EntryPoint = "objc_msgSend")] private static extern IntPtr Msg(IntPtr receiver, IntPtr selector);
        [DllImport(ObjC, EntryPoint = "objc_msgSend")] private static extern ulong MsgU(IntPtr receiver, IntPtr selector);
        [DllImport(ObjC, EntryPoint = "objc_msgSend")] private static extern IntPtr MsgIdx(IntPtr receiver, IntPtr selector, ulong index);
        [DllImport(ObjC, EntryPoint = "objc_msgSend")] private static extern void MsgSet(IntPtr receiver, IntPtr selector, IntPtr arg);
        [DllImport(ObjC, EntryPoint = "objc_msgSend")] private static extern void MsgSetU(IntPtr receiver, IntPtr selector, ulong arg);
        [DllImport(ObjC, EntryPoint = "objc_msgSend")] private static extern void MsgSetL(IntPtr receiver, IntPtr selector, long arg);
        [DllImport(ObjC, EntryPoint = "objc_msgSend")] private static extern void MsgSetBool(IntPtr receiver, IntPtr selector, [MarshalAs(UnmanagedType.I1)] bool arg);
    }
}

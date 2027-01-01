using System.Runtime.InteropServices;
using Photino.NET;

namespace Nelian.Platform
{
    public enum FormWindowState { Normal, Minimized, Maximized }

    /// <summary>WinForms Form-like wrapper around the main Photino window.</summary>
    public sealed class AppWindow
    {
        private readonly PhotinoWindow _w;
        private bool _hidden;

        internal AppWindow(PhotinoWindow w) => _w = w;

        public FormWindowState WindowState
        {
            get => Ui.Send(() => _w.Minimized ? FormWindowState.Minimized : _w.Maximized ? FormWindowState.Maximized : FormWindowState.Normal);
            set => Ui.Send(() =>
            {
                switch (value)
                {
                    case FormWindowState.Minimized:
                        _w.SetMinimized(true);
                        break;
                    case FormWindowState.Maximized:
                        _w.SetMinimized(false);
                        _w.SetMaximized(true);
                        break;
                    default:
                        _w.SetMinimized(false);
                        _w.SetMaximized(false);
                        break;
                }
            });
        }

        public void Close() => Ui.Post(() =>
        {
            try { _w.Close(); } catch { }
        });

        /// <summary>Hides the window (Windows) or minimizes it where hiding is not supported.</summary>
        public void Hide() => Ui.Send(() =>
        {
            if (Os.IsWindows && _w.WindowHandle != IntPtr.Zero)
            {
                Native.ShowWindow(_w.WindowHandle, Native.SW_HIDE);
                _hidden = true;
            }
            else
            {
                _w.SetMinimized(true);
            }
        });

        public void Show() => Ui.Send(() =>
        {
            if (_hidden && Os.IsWindows && _w.WindowHandle != IntPtr.Zero)
                Native.ShowWindow(_w.WindowHandle, Native.SW_SHOW);

            _hidden = false;
        });

        public void Activate() => Ui.Send(() =>
        {
            if (_w.Minimized)
                _w.SetMinimized(false);

            if (Os.IsWindows && _w.WindowHandle != IntPtr.Zero)
                Native.SetForegroundWindow(_w.WindowHandle);
        });

        public void BringToFront() => Activate();

        internal static class Native
        {
            public const int SW_HIDE = 0;
            public const int SW_SHOW = 5;

            [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr hWnd, int nCmdShow);
            [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr hWnd);
            [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool GetWindowRect(IntPtr hWnd, out NativeRect rect);
            [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool GetClientRect(IntPtr hWnd, out NativeRect rect);
            [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern uint GetDpiForWindow(IntPtr hWnd);
            [StructLayout(LayoutKind.Sequential)] private struct NativeRect { public int Left, Top, Right, Bottom; }

            /// <summary>The outer size (pixels) <paramref name="hWnd"/> needs for a client area of width x height DIPs, at the scale of the screen <paramref name="on"/> is on.</summary>
            [System.Runtime.Versioning.SupportedOSPlatform("windows")]
            public static Size OuterSize(IntPtr hWnd, IntPtr on, int width, int height)
            {
                GetWindowRect(hWnd, out var o);
                GetClientRect(hWnd, out var c);
                double scale = Math.Max(96u, GetDpiForWindow(on)) / 96.0;
                return new Size((int)Math.Ceiling(width * scale) + (o.Right - o.Left) - c.Right,
                                (int)Math.Ceiling(height * scale) + (o.Bottom - o.Top) - c.Bottom);
            }

            [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern IntPtr LoadImage(IntPtr hInst, string name, uint type, int cx, int cy, uint load);
            [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll", EntryPoint = "SendMessageW")] private static extern IntPtr SendMessage(IntPtr hWnd, uint msg, IntPtr wParam, IntPtr lParam);
            [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern int GetSystemMetrics(int index);
            [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll", EntryPoint = "SetClassLongPtrW")] private static extern IntPtr SetClassLongPtr(IntPtr hWnd, int index, IntPtr value);

            /// <summary>Sets both the small and the big (taskbar / Alt+Tab) window icon from an .ico file.</summary>
            public static void SetIcon(IntPtr hwnd, string? icoPath)
            {
                if (!Os.IsWindows || hwnd == IntPtr.Zero || string.IsNullOrEmpty(icoPath) || !File.Exists(icoPath))
                    return;

                try
                {
                    const uint IMAGE_ICON = 1, LR_LOADFROMFILE = 0x10, WM_SETICON = 0x80;
                    IntPtr big = LoadImage(IntPtr.Zero, icoPath, IMAGE_ICON, GetSystemMetrics(11), GetSystemMetrics(12), LR_LOADFROMFILE);
                    IntPtr small = LoadImage(IntPtr.Zero, icoPath, IMAGE_ICON, GetSystemMetrics(49), GetSystemMetrics(50), LR_LOADFROMFILE);
                    if (big != IntPtr.Zero) SendMessage(hwnd, WM_SETICON, (IntPtr)1, big);
                    if (small != IntPtr.Zero) SendMessage(hwnd, WM_SETICON, (IntPtr)0, small);
                    // The window class icon comes from the host exe (dotnet.exe when run as "dotnet Nelian.dll");
                    // the taskbar can fall back to it, so replace it as well.
                    if (big != IntPtr.Zero) SetClassLongPtr(hwnd, -14, big);
                    if (small != IntPtr.Zero) SetClassLongPtr(hwnd, -34, small);
                }
                catch { }

                SetTaskbarIdentity(hwnd, icoPath);
            }

            public const string AppId = "Nelian.Launcher";

            /// <summary>
            /// Writes the taskbar identity onto the window itself (AppUserModel ID, relaunch command, name, icon).
            /// Explorer caches an icon per AppUserModel ID; once it had seen "Nelian.Launcher" from dotnet.exe
            /// (dotnet Nelian.dll) it kept showing the .NET icon for windows that had no relaunch icon of their own.
            /// </summary>
            public static void SetTaskbarIdentity(IntPtr hwnd, string icoPath)
            {
                if (!OperatingSystem.IsWindows() || hwnd == IntPtr.Zero)
                    return;
                try
                {
                    var iid = typeof(IPropertyStore).GUID;
                    if (SHGetPropertyStoreForWindow(hwnd, ref iid, out IPropertyStore store) != 0 || store == null)
                        return;

                    string exe = Environment.ProcessPath ?? "";
                    Set(store, 5, AppId);                     // PKEY_AppUserModel_ID
                    if (exe.Length > 0)
                        Set(store, 2, "\"" + exe + "\"");       // PKEY_AppUserModel_RelaunchCommand
                    Set(store, 3, icoPath);                   // PKEY_AppUserModel_RelaunchIconResource
                    Set(store, 4, "Nelian Launcher");                  // PKEY_AppUserModel_RelaunchDisplayNameResource
                    store.Commit();
                    Marshal.ReleaseComObject(store);
                }
                catch { }

                static void Set(IPropertyStore store, uint pid, string value)
                {
                    var key = new PropertyKey { fmtid = new Guid("9F4C2855-9F79-4B39-A8D0-E1D42DE1D5F3"), pid = pid };
                    var pv = new PropVariant { vt = 31, p = Marshal.StringToCoTaskMemUni(value) }; // VT_LPWSTR
                    try { store.SetValue(ref key, ref pv); }
                    finally { Marshal.FreeCoTaskMem(pv.p); }
                }
            }

            [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("shell32.dll")] private static extern int SHGetPropertyStoreForWindow(IntPtr hwnd, ref Guid iid, [MarshalAs(UnmanagedType.Interface)] out IPropertyStore store);

            [ComImport, Guid("886D8EEB-8CF2-4446-8D02-CDBA1DBDCF99"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
            private interface IPropertyStore
            {
                [PreserveSig] int GetCount(out uint count);
                [PreserveSig] int GetAt(uint index, out PropertyKey key);
                [PreserveSig] int GetValue(ref PropertyKey key, out PropVariant value);
                [PreserveSig] int SetValue(ref PropertyKey key, ref PropVariant value);
                [PreserveSig] int Commit();
            }

            [StructLayout(LayoutKind.Sequential, Pack = 4)]
            private struct PropertyKey { public Guid fmtid; public uint pid; }

            [StructLayout(LayoutKind.Explicit, Size = 24)]
            private struct PropVariant { [FieldOffset(0)] public ushort vt; [FieldOffset(8)] public IntPtr p; }

            [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("dwmapi.dll")] public static extern int DwmSetWindowAttribute(IntPtr hwnd, int attr, ref int value, int size);

            public const int DWMWA_USE_IMMERSIVE_DARK_MODE = 20;
            public const int DWMWA_CAPTION_COLOR = 35;
            public const int DWMWA_TEXT_COLOR = 36;

            /// <summary>Dark title bar plus a caption colour matching the theme (Windows 10 2004+/11).</summary>
            public static void StyleTitleBar(IntPtr hwnd, Color caption)
            {
                if (!Os.IsWindows || hwnd == IntPtr.Zero)
                    return;

                try
                {
                    int dark = 1;
                    DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, ref dark, sizeof(int));

                    int bgr = caption.R | (caption.G << 8) | (caption.B << 16);
                    DwmSetWindowAttribute(hwnd, DWMWA_CAPTION_COLOR, ref bgr, sizeof(int));

                    int white = 0x00FFFFFF;
                    DwmSetWindowAttribute(hwnd, DWMWA_TEXT_COLOR, ref white, sizeof(int));
                }
                catch { }
            }
        }
    }
}

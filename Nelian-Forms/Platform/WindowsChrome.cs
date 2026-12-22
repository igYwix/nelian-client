using System.Runtime.InteropServices;

namespace Nelian.Platform
{
    /// <summary>
    /// Windows only: removes the native caption from the Photino window while keeping the resize
    /// borders, shadow, snap and minimize/maximize animations, so the shell's own top bar acts as
    /// the title bar (the same look the WinForms version had).
    /// </summary>
    internal static class WindowsChrome
    {
        private const int GWLP_WNDPROC = -4;
        private const uint WM_NCCALCSIZE = 0x0083;
        private const uint WM_NCLBUTTONDOWN = 0x00A1;
        private const uint WM_NCLBUTTONDBLCLK = 0x00A3;
        private const int SM_CXFRAME = 32, SM_CYFRAME = 33, SM_CXPADDEDBORDER = 92;
        private const uint SWP_NOSIZE = 0x1, SWP_NOMOVE = 0x2, SWP_NOZORDER = 0x4, SWP_FRAMECHANGED = 0x20;

        public const int HTCAPTION = 2, HTLEFT = 10, HTRIGHT = 11, HTTOP = 12, HTTOPLEFT = 13, HTTOPRIGHT = 14;

        private delegate IntPtr WndProc(IntPtr hWnd, uint msg, IntPtr wParam, IntPtr lParam);

        private static WndProc? _proc; // kept alive for the lifetime of the window
        private static IntPtr _old;
        private static IntPtr _hwnd;

        public static bool Active => _hwnd != IntPtr.Zero;

        public static void Apply(IntPtr hwnd)
        {
            if (!OperatingSystem.IsWindows() || hwnd == IntPtr.Zero || _hwnd != IntPtr.Zero)
                return;

            try
            {
                _proc = Hook;
                _old = SetWindowLongPtr(hwnd, GWLP_WNDPROC, Marshal.GetFunctionPointerForDelegate(_proc));
                if (_old == IntPtr.Zero)
                    return;

                _hwnd = hwnd;
                SetWindowPos(hwnd, IntPtr.Zero, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_NOZORDER | SWP_FRAMECHANGED);
            }
            catch
            {
                _hwnd = IntPtr.Zero;
            }
        }

[System.Runtime.Versioning.SupportedOSPlatform("windows")]
        private static IntPtr Hook(IntPtr hWnd, uint msg, IntPtr wParam, IntPtr lParam)
        {
            if (msg == WM_NCCALCSIZE && wParam != IntPtr.Zero)
            {
                // Let Windows compute the normal client area, then give the caption back to the client.
                int top = Marshal.ReadInt32(lParam, 4);
                IntPtr r = CallWindowProc(_old, hWnd, msg, wParam, lParam);

                int newTop = top;
                if (IsZoomed(hWnd))
                    newTop += GetSystemMetrics(SM_CYFRAME) + GetSystemMetrics(SM_CXPADDEDBORDER);

                Marshal.WriteInt32(lParam, 4, newTop);
                return r;
            }

            return CallWindowProc(_old, hWnd, msg, wParam, lParam);
        }

        /// <summary>Starts a native move or resize as if the given non-client area was pressed.</summary>
        public static void BeginDrag(int hitTest)
        {
            if (!OperatingSystem.IsWindows() || _hwnd == IntPtr.Zero)
                return;

            ReleaseCapture();
            SendMessage(_hwnd, WM_NCLBUTTONDOWN, (IntPtr)hitTest, IntPtr.Zero);
        }

        // ------------------------------------------------------------------ startup cloak

        private const int WH_CALLWNDPROC = 4;
        private const uint WM_CREATE = 0x0001;
        private const int DWMWA_CLOAK = 13;
        private const long WS_CHILD = 0x40000000L;
        private const int GWL_STYLE = -16;

        [StructLayout(LayoutKind.Sequential)]
        private struct CWPSTRUCT { public IntPtr lParam; public IntPtr wParam; public uint message; public IntPtr hwnd; }

        private delegate IntPtr HookProc(int code, IntPtr wParam, IntPtr lParam);

        private static HookProc? _hookProc; // kept alive while the hook is installed
        private static IntPtr _hook;
        private static IntPtr _cloaked;

        /// <summary>
        /// Photino shows its window as soon as the native side creates it, before WebView2 has painted
        /// anything. This hooks the current thread and DWM-cloaks the first top-level Photino window the
        /// moment it is created: it keeps rendering (so WebView2 loads normally) but nothing is on screen
        /// until <see cref="Reveal"/> is called.
        /// </summary>
        public static void HideNextWindow()
        {
            if (!OperatingSystem.IsWindows() || _hook != IntPtr.Zero)
                return;

            try
            {
                _hookProc = CallWndHook;
                _hook = SetWindowsHookEx(WH_CALLWNDPROC, _hookProc, IntPtr.Zero, GetCurrentThreadId());
            }
            catch
            {
                _hook = IntPtr.Zero;
            }
        }

[System.Runtime.Versioning.SupportedOSPlatform("windows")]
        private static IntPtr CallWndHook(int code, IntPtr wParam, IntPtr lParam)
        {
            if (code >= 0 && _cloaked == IntPtr.Zero)
            {
                try
                {
                    var m = Marshal.PtrToStructure<CWPSTRUCT>(lParam);
                    if (m.message == WM_CREATE && (GetWindowLongPtr(m.hwnd, GWL_STYLE).ToInt64() & WS_CHILD) == 0)
                    {
                        var cls = new System.Text.StringBuilder(64);
                        GetClassName(m.hwnd, cls, cls.Capacity);
                        if (cls.ToString().StartsWith("Photino", StringComparison.Ordinal))
                        {
                            int on = 1;
                            if (DwmSetWindowAttribute(m.hwnd, DWMWA_CLOAK, ref on, sizeof(int)) == 0)
                                _cloaked = m.hwnd;
                        }
                    }
                }
                catch { }
            }

            return CallNextHookEx(_hook, code, wParam, lParam);
        }

        /// <summary>Removes the startup hook once the window exists (cloaked or not).</summary>
        public static void StopHiding()
        {
            if (!OperatingSystem.IsWindows() || _hook == IntPtr.Zero)
                return;

            UnhookWindowsHookEx(_hook);
            _hook = IntPtr.Zero;
        }

        /// <summary>Makes the window cloaked by <see cref="HideNextWindow"/> visible. Safe to call more than once.</summary>
        public static void Reveal()
        {
            StopHiding();

            IntPtr hwnd = _cloaked;
            if (!OperatingSystem.IsWindows() || hwnd == IntPtr.Zero)
                return;

            _cloaked = IntPtr.Zero;
            try
            {
                int off = 0;
                DwmSetWindowAttribute(hwnd, DWMWA_CLOAK, ref off, sizeof(int));
                SetForegroundWindow(hwnd);
            }
            catch { }
        }

        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll", SetLastError = true)] private static extern IntPtr SetWindowsHookEx(int idHook, HookProc fn, IntPtr hMod, uint threadId);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool UnhookWindowsHookEx(IntPtr hook);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern IntPtr CallNextHookEx(IntPtr hook, int code, IntPtr wParam, IntPtr lParam);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("kernel32.dll")] private static extern uint GetCurrentThreadId();
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll", EntryPoint = "GetWindowLongPtrW")] private static extern IntPtr GetWindowLongPtr(IntPtr hWnd, int nIndex);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern int GetClassName(IntPtr hWnd, System.Text.StringBuilder name, int max);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool SetForegroundWindow(IntPtr hWnd);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("dwmapi.dll")] private static extern int DwmSetWindowAttribute(IntPtr hwnd, int attr, ref int value, int size);

        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll", EntryPoint = "SetWindowLongPtrW")] private static extern IntPtr SetWindowLongPtr(IntPtr hWnd, int nIndex, IntPtr dwNewLong);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll", EntryPoint = "CallWindowProcW")] private static extern IntPtr CallWindowProc(IntPtr prev, IntPtr hWnd, uint msg, IntPtr wParam, IntPtr lParam);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool SetWindowPos(IntPtr hWnd, IntPtr after, int x, int y, int cx, int cy, uint flags);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool IsZoomed(IntPtr hWnd);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern int GetSystemMetrics(int index);
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll")] private static extern bool ReleaseCapture();
        [System.Runtime.Versioning.SupportedOSPlatform("windows")] [DllImport("user32.dll", EntryPoint = "SendMessageW")] private static extern IntPtr SendMessage(IntPtr hWnd, uint msg, IntPtr wParam, IntPtr lParam);
    }
}

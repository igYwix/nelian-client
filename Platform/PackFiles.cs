using System.Runtime.InteropServices;
using System.Runtime.Versioning;
using Microsoft.Win32;
using Nelian.Services.LogService;

namespace Nelian.Platform
{
    /// <summary>
    /// Opening a .mrpack with the launcher: the file in the command line and, on Windows, the per-user file type.
    /// Nelian Setup removes the file type again when the launcher is uninstalled (Integration.Remove).
    /// </summary>
    internal static class PackFiles
    {
        private const string Extension = ".mrpack";
        private const string ProgId = "Nelian.mrpack";
        private const string Classes = @"Software\Classes\";

        /// <summary>The first .mrpack in the arguments, as a full path.</summary>
        public static string? FromArgs(IEnumerable<string> args) => args.Select(Check).FirstOrDefault(p => p != null);

        /// <summary>The full path when it is an existing .mrpack file, otherwise null.</summary>
        public static string? Check(string? path)
        {
            if (string.IsNullOrWhiteSpace(path) || !path.EndsWith(Extension, StringComparison.OrdinalIgnoreCase))
                return null;
            try
            {
                string full = Path.GetFullPath(path);
                return File.Exists(full) ? full : null;
            }
            catch { return null; }
        }

        /// <summary>
        /// Registers the installed launcher for .mrpack files. It always shows up in "Open with"; it only becomes the
        /// default when no other program is, or when that program is gone. A working one is never replaced.
        /// </summary>
        public static void Register()
        {
            if (!OperatingSystem.IsWindows())
                return;
            try
            {
                // development builds have no manifest next to them: don't point the file type at a build folder
                string? exe = Environment.ProcessPath;
                if (exe == null || !File.Exists(Path.Combine(AppContext.BaseDirectory, "manifest.json")))
                    return;

                bool changed = Set(ProgId, "", "Modrinth Modpack");
                changed |= Set(ProgId + @"\DefaultIcon", "", $"\"{exe}\",0");
                changed |= Set(ProgId + @"\shell\open\command", "", $"\"{exe}\" \"%1\"");
                changed |= Set(Extension + @"\OpenWithProgids", ProgId, "");
                if (!HasWorkingDefault())
                    changed |= Set(Extension, "", ProgId);

                if (changed)
                    SHChangeNotify(0x08000000 /* SHCNE_ASSOCCHANGED */, 0, IntPtr.Zero, IntPtr.Zero);
            }
            catch (Exception ex)
            {
                Logger.LogWarning($"Registering .mrpack failed: {ex.Message}");
            }
        }

        [SupportedOSPlatform("windows")]
        private static bool Set(string key, string name, string value)
        {
            using var k = Registry.CurrentUser.CreateSubKey(Classes + key);
            if (k.GetValue(name) as string == value)
                return false;
            k.SetValue(name, value);
            return true;
        }

        [SupportedOSPlatform("windows")]
        private static bool HasWorkingDefault()
        {
            using var ext = Registry.ClassesRoot.OpenSubKey(Extension);
            if (ext?.GetValue("") is not string { Length: > 0 } progId)
                return false;
            using var cmd = Registry.ClassesRoot.OpenSubKey(progId + @"\shell\open\command");
            return cmd?.GetValue("") is string command && ProgramExists(command);
        }

        /// <summary>False only when the command surely names a missing program. Some programs write the path without
        /// quotes even with spaces in it, so then everything up to ".exe" counts.</summary>
        internal static bool ProgramExists(string command)
        {
            command = Environment.ExpandEnvironmentVariables(command).Trim();
            string exe;
            if (command.StartsWith('"'))
                exe = command[1..].Split('"')[0];
            else
            {
                int end = command.IndexOf(".exe", StringComparison.OrdinalIgnoreCase);
                exe = end < 0 ? command : command[..(end + 4)];
            }
            // a bare name ("rundll32.exe") is looked up in PATH: leave it alone
            return exe.Length > 0 && (!Path.IsPathFullyQualified(exe) || File.Exists(exe));
        }

        [SupportedOSPlatform("windows")] [DllImport("shell32.dll")]
        private static extern void SHChangeNotify(int eventId, uint flags, IntPtr item1, IntPtr item2);
    }
}

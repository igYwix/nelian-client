using System.Text.Json;
using Nelian.Helper;
using Nelian.Platform;
using Nelian.Services.LogService;

namespace Nelian.Services.Java
{
    /// <summary>
    /// "Use an existing Java installation" (Settings → Game → Java). Empty = automatic: Nelian's own
    /// JDK for 1.8.9, Mojang's runtimes (through CmlLib) for everything else. A chosen Java is used for
    /// every game it is new enough for; older games get it too, newer ones fall back to automatic.
    /// </summary>
    public static class JavaSelection
    {
        public sealed record Install(string Path, int Major, string Version, string Vendor);

        /// <summary>The saved choice when it still points at a Java binary; null = automatic.</summary>
        public static string? Custom
        {
            get
            {
                string p = SettingsHelper.GetJavaPath();
                return p.Length > 0 && IsJavaBinary(p) && File.Exists(p) ? p : null;
            }
        }

        /// <summary>
        /// The Java to use for a game that needs at least <paramref name="requiredMajor"/>: the chosen one,
        /// or null (automatic) when none is chosen or it is too old.
        /// </summary>
        public static string? For(int requiredMajor, string game)
        {
            string? p = Custom;
            if (p == null)
                return null;

            var info = Describe(p);
            if (info != null && info.Major > 0 && info.Major < requiredMajor)
            {
                Logger.LogWarning($"Java: the selected Java {info.Major} is too old for {game} (needs {requiredMajor}); using automatic Java");
                return null;
            }
            Logger.LogInfo($"Java: using the selected {(info != null ? "Java " + info.Version : "Java")} for {game}: {p}");
            return p;
        }

        /// <summary>javaw.exe / java.exe (Windows) or java, nothing else.</summary>
        public static bool IsJavaBinary(string path)
        {
            string name = System.IO.Path.GetFileName(path);
            return Os.IsWindows
                ? name.Equals("javaw.exe", StringComparison.OrdinalIgnoreCase) || name.Equals("java.exe", StringComparison.OrdinalIgnoreCase)
                : name == "java";
        }

        /// <summary>
        /// Saves the choice ("" = automatic). Only an existing java binary inside a Java home (a
        /// <c>release</c> file or <c>lib/modules</c> / <c>lib/rt.jar</c> next to bin) is accepted.
        /// </summary>
        public static bool Set(string? path)
        {
            path = (path ?? "").Trim();
            if (path.Length == 0)
            {
                SettingsHelper.SetJavaPath("");
                return true;
            }

            try { path = System.IO.Path.GetFullPath(path); }
            catch { return false; }

            // the GUI-less javaw.exe so no console window opens next to the game
            if (Os.IsWindows && System.IO.Path.GetFileName(path).Equals("java.exe", StringComparison.OrdinalIgnoreCase))
            {
                string w = System.IO.Path.Combine(System.IO.Path.GetDirectoryName(path)!, "javaw.exe");
                if (File.Exists(w)) path = w;
            }

            if (!IsJavaBinary(path) || !File.Exists(path) || HomeOf(path) is not { } home || !LooksLikeJavaHome(home))
                return false;

            SettingsHelper.SetJavaPath(path);
            Logger.LogInfo($"Java: selected {path}");
            return true;
        }

        private static string? HomeOf(string binary)
        {
            string? bin = System.IO.Path.GetDirectoryName(binary);
            return bin != null && System.IO.Path.GetFileName(bin) == "bin" ? System.IO.Path.GetDirectoryName(bin) : null;
        }

        private static bool LooksLikeJavaHome(string home) =>
            File.Exists(System.IO.Path.Combine(home, "release"))
            || File.Exists(System.IO.Path.Combine(home, "lib", "modules"))
            || File.Exists(System.IO.Path.Combine(home, "lib", "rt.jar"))
            || File.Exists(System.IO.Path.Combine(home, "jre", "lib", "rt.jar"));

        /// <summary>Version and vendor from the home's <c>release</c> file; Major 0 when unknown.</summary>
        public static Install? Describe(string binary)
        {
            string? home = HomeOf(binary);
            if (home == null)
                return null;

            string version = "", vendor = "";
            try
            {
                string rel = System.IO.Path.Combine(home, "release");
                if (File.Exists(rel))
                {
                    foreach (string line in File.ReadLines(rel))
                    {
                        int eq = line.IndexOf('=');
                        if (eq <= 0) continue;
                        string key = line[..eq].Trim(), val = line[(eq + 1)..].Trim().Trim('"');
                        if (key == "JAVA_VERSION") version = val;
                        else if (key == "IMPLEMENTOR") vendor = val;
                        else if (key == "JAVA_RUNTIME_VERSION" && version.Length == 0) version = val;
                    }
                }
            }
            catch { }

            return new Install(binary, MajorOf(version), version, vendor);
        }

        /// <summary>"1.8.0_402" → 8, "17.0.2" → 17, "21" → 21; 0 when it cannot be read.</summary>
        public static int MajorOf(string version)
        {
            string[] p = version.Split('.', '_', '+', '-');
            if (p.Length == 0 || !int.TryParse(p[0], out int a))
                return 0;
            return a == 1 && p.Length > 1 && int.TryParse(p[1], out int b) ? b : a;
        }

        /// <summary>Java installations on this computer (newest first), the launcher's own included.</summary>
        public static List<Install> Detect()
        {
            var homes = new List<string>();
            void Roots(string? root, int depth)
            {
                if (string.IsNullOrEmpty(root) || !Directory.Exists(root)) return;
                try
                {
                    foreach (string d in Directory.EnumerateDirectories(root))
                    {
                        homes.Add(d);
                        homes.Add(System.IO.Path.Combine(d, "Contents", "Home"));
                        if (depth > 1) Roots(d, depth - 1);
                    }
                }
                catch { }
            }

            // the launcher's own JDK and Mojang's runtimes (…/runtime/<component>/<os>/<component>)
            Roots(System.IO.Path.Combine(Os.NelianData, "java"), 1);
            foreach (string rt in new[] { System.IO.Path.Combine(Os.NelianData, "runtime"), System.IO.Path.Combine(Os.MinecraftDir, "runtime") })
                Roots(rt, 3);

            if (Os.IsWindows)
            {
                foreach (string pf in new[] { Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86) }.Distinct())
                    foreach (string vendor in new[] { "Java", "Eclipse Adoptium", "Eclipse Foundation", "AdoptOpenJDK", "Zulu", "Microsoft", "BellSoft", "Amazon Corretto", "Semeru", "OpenJDK", "GraalVM", "Liberica" })
                        Roots(System.IO.Path.Combine(pf, vendor), vendor == "Zulu" ? 2 : 1);
            }
            else if (Os.IsMac)
            {
                Roots("/Library/Java/JavaVirtualMachines", 1);
                Roots(System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), "Library", "Java", "JavaVirtualMachines"), 1);
            }
            else
            {
                Roots("/usr/lib/jvm", 1);
                Roots("/usr/java", 1);
                Roots("/opt", 1);
                Roots(System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), ".sdkman", "candidates", "java"), 1);
            }

            if (Environment.GetEnvironmentVariable("JAVA_HOME") is { Length: > 0 } jh)
                homes.Add(jh);

            var list = new List<Install>();
            var seen = new HashSet<string>(Os.IsWindows ? StringComparer.OrdinalIgnoreCase : StringComparer.Ordinal);
            foreach (string home in homes)
            {
                string bin = System.IO.Path.Combine(home, "bin", Os.JavaBinaryName);
                try
                {
                    if (!File.Exists(bin) || !LooksLikeJavaHome(home)) continue;
                    string full = System.IO.Path.GetFullPath(bin);
                    if (!seen.Add(full)) continue;
                    if (Describe(full) is { } i) list.Add(i);
                }
                catch { }
            }

            // the saved choice stays in the list even if it is somewhere we do not look
            if (Custom is { } c && seen.Add(c) && Describe(c) is { } ci)
                list.Add(ci);

            return list.OrderByDescending(i => i.Major).ThenBy(i => i.Path, StringComparer.OrdinalIgnoreCase).ToList();
        }

        /// <summary>The minimum Java major a version json asks for (following inheritsFrom), null if unknown.</summary>
        public static int? RequiredFor(string versionsDir, string version)
        {
            string? id = version;
            for (int hop = 0; hop < 6 && !string.IsNullOrEmpty(id); hop++)
            {
                string json = System.IO.Path.Combine(versionsDir, id, id + ".json");
                if (!File.Exists(json))
                    return null;
                try
                {
                    using var doc = JsonDocument.Parse(File.ReadAllText(json));
                    var root = doc.RootElement;
                    if (root.TryGetProperty("javaVersion", out var jv) && jv.TryGetProperty("majorVersion", out var mv) && mv.TryGetInt32(out int major))
                        return major;
                    id = root.TryGetProperty("inheritsFrom", out var inh) ? inh.GetString() : null;
                }
                catch { return null; }
            }
            // very old versions have no javaVersion: they ran on Java 8
            return 8;
        }
    }
}

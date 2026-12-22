using Nelian.Services.UI.LanguageService;
using CmlLib.Core;
using CmlLib.Core.Installers;
using Nelian.Platform;
using Nelian.Services.Java;
using Nelian.Services.UpdateService;
using System.Diagnostics;
using System.IO.Compression;
using System.Security.Cryptography;
using System.Text.Json;
namespace Nelian.Api.NelianAPI
{
    public sealed class NelianLaunchOptions
    {
        public required string gd { get; init; }
        public required string rf { get; init; }
        public required string vj { get; init; }
        public required string us { get; init; }
        public required string uuid { get; init; }
        public required string at { get; init; }
        public string ut { get; init; } = "msa";
        public string? jp { get; init; }
        public int mr { get; init; } = 2048;
        public int sw { get; init; }
        public int sh { get; init; }
        public bool fs { get; init; }
        public string? si { get; init; }
        public int sp { get; init; } = 25565;
        public string ln { get; init; } = "Nelian";
        public string lv { get; init; } = NelianNetworks.LauncherVersion();
        public IEnumerable<string> ej { get; init; } = Array.Empty<string>();
        public string? rt { get; init; }
    }

    internal sealed class NelianLauncher : IDisposable
    {
        private readonly string _ = Convert.ToHexString(RandomNumberGenerator.GetBytes(6));
        public string wd { get; }
        public string cj { get; }
        public static string nbk = "runtime";
        public string nd { get; }

        public NelianLauncher()
        {
            wd = Path.Combine(Path.GetTempPath(), _);
            cj = Path.Combine(wd, _ + ".jar");
            nd = Path.Combine(wd, "natives");
        }

        public List<string> gmf(NelianLaunchOptions o)
        {
            var m = new List<string>();
            try
            {
                using var d = JsonDocument.Parse(o.vj);
                var r = d.RootElement;
                string ld = Path.Combine(o.gd, "libraries");
                string ad = Path.Combine(o.gd, "assets");
                string ai = r.GetProperty("assets").GetString()!;

                foreach (var lib in r.GetProperty("libraries").EnumerateArray())
                {
                    if (!ra(lib)) continue;
                    if (!lib.TryGetProperty("downloads", out var dl)) continue;

                    if (dl.TryGetProperty("artifact", out var art))
                    {
                        string rel = art.GetProperty("path").GetString()!;
                        string full = Path.Combine(ld, rel.Replace('/', Path.DirectorySeparatorChar));
                        if (!File.Exists(full)) m.Add(full);
                    }

                    if (lib.TryGetProperty("natives", out var nat) &&
                        nat.TryGetProperty(Os.MinecraftOsName, out var k) &&
                        dl.TryGetProperty("classifiers", out var cls))
                    {
                        string c = k.GetString()!.Replace("${arch}", Environment.Is64BitOperatingSystem ? "64" : "32");
                        if (cls.TryGetProperty(c, out var na))
                        {
                            string rel = na.GetProperty("path").GetString()!;
                            string full = Path.Combine(ld, rel.Replace('/', Path.DirectorySeparatorChar));
                            if (!File.Exists(full)) m.Add(full);
                        }
                    }
                }

                string ip = Path.Combine(ad, "indexes", ai + ".json");
                if (!File.Exists(ip)) m.Add(ip);
            }
            catch (Exception ex)
            {
                Debug.WriteLine(ex.Message);
            }
            return m;
        }

        public async Task efa(NelianLaunchOptions o, IProgress<string>? p = null, IProgress<int>? progressPercent = null)
        {
            try
            {
                if (gmf(o).Count == 0) return;
                p?.Report(LanguageManager.Get("Main.DownloadingGameFiles"));
                var mc = new MinecraftPath(o.gd);
                var l = new MinecraftLauncher(mc);

                l.FileProgressChanged += (sender, args) =>
                {
                    if (args.TotalTasks > 0)
                    {
                        int percent = (int)((args.ProgressedTasks * 100) / args.TotalTasks);
                        progressPercent?.Report(percent);
                    }
                };
                l.ByteProgressChanged += (sender, args) =>
                {
                    if (args.TotalBytes > 0)
                    {
                        int percent = (int)((args.ProgressedBytes * 100) / args.TotalBytes);
                        progressPercent?.Report(percent);
                    }
                };

                await l.InstallAsync("1.8.9");

                progressPercent?.Report(100);
                p?.Report(LanguageManager.Get("Main.GameFilesReady"));
            }
            catch (Exception ex)
            {
                throw new InvalidOperationException(ex.Message, ex);
            }
        }
        public Process cp(NelianLaunchOptions o)
        {
            try
            {
                if (o == null) throw new ArgumentNullException(nameof(o));
                if (!File.Exists(o.rf)) throw new FileNotFoundException(LanguageManager.Get("Main.RuntimeNotFound"), o.rf);

                using var d = JsonDocument.Parse(o.vj);
                var r = d.RootElement;
                string ld = Path.Combine(o.gd, "libraries");
                string ad = Path.Combine(o.gd, "assets");
                string ai = r.GetProperty("assets").GetString()!;

                var cp = new List<string>();
                var nj = new List<string>();
                var ms = new List<string>();

                void A(List<string> l, JsonElement a)
                {
                    try
                    {
                        string rel = a.GetProperty("path").GetString()!;
                        string full = Path.Combine(ld, rel.Replace('/', Path.DirectorySeparatorChar));
                        if (!File.Exists(full)) ms.Add(full);
                        l.Add(full);
                    }
                    catch (Exception ex) { throw new InvalidOperationException(ex.Message, ex); }
                }

                foreach (var lib in r.GetProperty("libraries").EnumerateArray())
                {
                    if (!ra(lib)) continue;
                    if (!lib.TryGetProperty("downloads", out var dl)) continue;

                    if (dl.TryGetProperty("artifact", out var art)) A(cp, art);

                    if (lib.TryGetProperty("natives", out var nat) &&
                        nat.TryGetProperty(Os.MinecraftOsName, out var k) &&
                        dl.TryGetProperty("classifiers", out var cls))
                    {
                        string c = k.GetString()!.Replace("${arch}", Environment.Is64BitOperatingSystem ? "64" : "32");
                        if (cls.TryGetProperty(c, out var na)) A(nj, na);
                    }
                }

                string ip = Path.Combine(ad, "indexes", ai + ".json");
                if (!File.Exists(ip)) ms.Add(ip);
                if (ms.Count > 0) throw new FileNotFoundException(LanguageManager.GetFormatted("Main.GameFilesMissing", string.Join("\n", ms)));

                Directory.CreateDirectory(wd);
                File.Copy(o.rf, cj, true);
                en(nj);

                string j = o.jp ?? fj(o.gd, r);
                var psi = new ProcessStartInfo(j)
                {
                    WorkingDirectory = o.gd,
                    UseShellExecute = false,
                    CreateNoWindow = true
                };
                var a = psi.ArgumentList;

                a.Add($"-Xmx{o.mr}M");
                foreach (var e in o.ej) a.Add(e);
                a.Add("-Djava.library.path=" + nd);
                a.Add("-Dminecraft.launcher.brand=" + o.ln);
                a.Add("-Dminecraft.launcher.version=" + o.lv);

                if (r.TryGetProperty("logging", out var lg) &&
                    lg.TryGetProperty("client", out var lc) &&
                    lc.TryGetProperty("file", out var lf) &&
                    lc.TryGetProperty("argument", out var la))
                {
                    try
                    {
                        string lcf = Path.Combine(ad, "log_configs", lf.GetProperty("id").GetString()!);
                        if (File.Exists(lcf)) a.Add(la.GetString()!.Replace("${path}", lcf));
                    }
                    catch (Exception ex) { Debug.WriteLine(ex.Message); }
                }

                a.Add("-cp");
                a.Add(string.Join(Path.PathSeparator, cp.Append(cj)));
                a.Add(r.GetProperty("mainClass").GetString()!);

                string vn = string.IsNullOrWhiteSpace(o.rt) ? _ : o.rt!;
                var v = new Dictionary<string, string>
                {
                    ["auth_player_name"] = o.us,
                    ["version_name"] = vn,
                    ["game_directory"] = o.gd,
                    ["assets_root"] = ad,
                    ["assets_index_name"] = ai,
                    ["auth_uuid"] = o.uuid,
                    ["auth_access_token"] = o.at,
                    ["user_properties"] = "{}",
                    ["user_type"] = o.ut
                };

                foreach (var t in r.GetProperty("minecraftArguments").GetString()!
                             .Split(' ', StringSplitOptions.RemoveEmptyEntries))
                {
                    if (t.StartsWith("${") && t.EndsWith("}") && v.TryGetValue(t[2..^1], out var val))
                        a.Add(val);
                    else a.Add(t);
                }

                if (o.fs) a.Add("--fullscreen");
                else if (o.sw > 0 && o.sh > 0)
                {
                    a.Add("--width"); a.Add(o.sw.ToString());
                    a.Add("--height"); a.Add(o.sh.ToString());
                }

                if (!string.IsNullOrWhiteSpace(o.si))
                {
                    a.Add("--server"); a.Add(o.si);
                    a.Add("--port"); a.Add(o.sp.ToString());
                }
                a.Add("--Integration");
                return new Process { StartInfo = psi };
            }
            catch (FileNotFoundException) { throw; }
            catch (Exception ex) { throw new InvalidOperationException(ex.Message, ex); }
        }

        private void en(IEnumerable<string> jars)
        {
            try
            {
                Directory.CreateDirectory(nd);
                foreach (var j in jars)
                {
                    if (!File.Exists(j)) continue;
                    using var z = ZipFile.OpenRead(j);
                    foreach (var e in z.Entries)
                    {
                        try
                        {
                            if (e.Name.Length == 0) continue;
                            if (e.FullName.StartsWith("META-INF/", StringComparison.OrdinalIgnoreCase)) continue;
                            e.ExtractToFile(Path.Combine(nd, e.Name), true);
                        }
                        catch (Exception ex) { Debug.WriteLine(ex.Message); }
                    }
                }
                // LWJGL 2's Linux natives need libjawt's old symbol version (Java 8); make them load on JDK 21
                if (Os.IsLinux) ElfNatives.FixLwjgl2(nd);
            }
            catch (Exception ex) { throw new InvalidOperationException(ex.Message, ex); }
        }

        private static bool ra(JsonElement lib)
        {
            try
            {
                if (!lib.TryGetProperty("rules", out var rules)) return true;
                bool ok = false;
                foreach (var r in rules.EnumerateArray())
                {
                    bool ap = true;
                    if (r.TryGetProperty("os", out var os) && os.TryGetProperty("name", out var n))
                        ap = n.GetString() == Os.MinecraftOsName;
                    if (ap) ok = r.GetProperty("action").GetString() == "allow";
                }
                return ok;
            }
            catch { return true; }
        }

        private static string fj(string gd, JsonElement r)
        {
            try
            {
                string? utilJava = JavaUtil.GetJavawPath();
                if (!string.IsNullOrEmpty(utilJava) && File.Exists(utilJava))
                    return utilJava;
                string c = "jre-legacy";
                if (r.TryGetProperty("javaVersion", out var jv) && jv.TryGetProperty("component", out var cc))
                    c = cc.GetString() ?? c;

                string rd = Path.Combine(gd, nbk, c);
                if (Directory.Exists(rd))
                {
                    var f = Directory.EnumerateFiles(rd, Os.JavaBinaryName, SearchOption.AllDirectories)
                        .FirstOrDefault(x => Path.GetFileName(Path.GetDirectoryName(x)) == "bin");
                    if (f != null) return f;
                }

                // 3) JAVA_HOME
                string? h = Environment.GetEnvironmentVariable("JAVA_HOME");
                if (!string.IsNullOrEmpty(h))
                {
                    string p = Path.Combine(h, "bin", Os.JavaBinaryName);
                    if (File.Exists(p)) return p;
                }
            }
            catch (Exception ex) { Debug.WriteLine(ex.Message); }
            return Os.IsWindows ? "javaw" : "java";
        }

        public void Dispose() => TryDelete(wd);

        public static bool TryDelete(string dir)
        {
            for (int i = 0; i < 8; i++)
            {
                try
                {
                    if (Directory.Exists(dir)) Directory.Delete(dir, true);
                    return true;
                }
                catch (Exception ex)
                {
                    Debug.WriteLine(ex.Message);
                }
            }
            return !Directory.Exists(dir);
        }
        public static void CleanStale()
        {
            try
            {
                foreach (var d in Directory.EnumerateDirectories(Path.GetTempPath()))
                {
                    string name = Path.GetFileName(d);
                    if (name.Length != 12 || !name.All(Uri.IsHexDigit)) continue;
                    if (!File.Exists(Path.Combine(d, name + ".jar"))) continue;
                    TryDelete(d);
                }
            }
            catch (Exception ex) { Debug.WriteLine(ex.Message); }
        }
    }
}
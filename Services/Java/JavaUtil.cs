using Nelian.Platform;
using Nelian.Services.UpdateService;
using System;
using System.Buffers;
using System.Formats.Tar;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Net.Http;
using System.Threading.Tasks;

namespace Nelian.Services.Java
{
    internal class JavaUtil
    {
        public static event Action<int> ProgressChanged;

        // JDKs are installed into the user's data folder (no admin rights needed). On Windows a JDK
        // that older versions put into "Program Files\Eclipse Adoptium" is still picked up.
        private static readonly string b = Path.Combine(Os.NelianData, "java");
        private static readonly string legacy = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Eclipse Adoptium");
        private static readonly string c = Path.Combine(Path.GetTempPath(), "j21tmp");
        private static readonly HttpClient _hc = CreateHttpClient();

        private const int BufferSize = 81920;
        private static readonly string[] SkipPrefixes =
        {
            "jmods/", "man/", "include/", "legal/", "demo/", "sample/"
        };
        private static readonly string[] libReq = { "modules", "jvm.cfg", "ct.sym", "classlist", "tzdb.dat" };

        private static string? _cachedJdk;
        private static string? _cachedJavaw;

        /// <summary>JAVA_HOME of a JDK folder (macOS archives nest it under Contents/Home).</summary>
        private static string HomeOf(string jdk)
        {
            string mac = Path.Combine(jdk, "Contents", "Home");
            return Directory.Exists(mac) ? mac : jdk;
        }

        /// <summary>The java launcher inside a JDK folder (javaw.exe on Windows, java elsewhere).</summary>
        public static string JavaIn(string jdk) => Path.Combine(HomeOf(jdk), "bin", Os.JavaBinaryName);

        private static string? GetJdkDir()
        {
            if (_cachedJdk != null && Directory.Exists(_cachedJdk)) return _cachedJdk;

            foreach (string root in Os.IsWindows ? new[] { b, legacy } : new[] { b })
            {
                if (!Directory.Exists(root)) continue;

                string? found = Directory.EnumerateDirectories(root, "jdk-21*")
                    .OrderByDescending(y => y)
                    .FirstOrDefault();

                if (found != null)
                {
                    _cachedJdk = found;
                    return found;
                }
            }

            return null;
        }

        public static string? GetJavawPath()
        {
            if (_cachedJavaw != null && File.Exists(_cachedJavaw)) return _cachedJavaw;
            var jdk = GetJdkDir();
            if (jdk == null) return null;
            string javaw = JavaIn(jdk);
            if (!File.Exists(javaw)) return null;
            _cachedJavaw = javaw;
            return javaw;
        }

        private static HttpClient CreateHttpClient()
        {
            var handler = new HttpClientHandler
            {
                AllowAutoRedirect = true,
                AutomaticDecompression = System.Net.DecompressionMethods.GZip | System.Net.DecompressionMethods.Deflate
            };
            var client = new HttpClient(handler) { Timeout = TimeSpan.FromMinutes(15) };
            client.DefaultRequestHeaders.UserAgent.ParseAdd("Nelian-Client/" + NelianNetworks.LauncherVersion());
            return client;
        }

        public static Task<bool> ac(bool initial = false) => Task.Run(() => acCore(initial));

        private static async Task<bool> acCore(bool initial)
        {
            try
            {
                var x = GetJdkDir();

                if (x != null && File.Exists(JavaIn(x)))
                {
                    ProgressChanged?.Invoke(100);
                    return true;
                }

                if (!initial)
                    return false;

                if (x != null)
                {
                    bool ok = libReq.All(f => File.Exists(Path.Combine(HomeOf(x), "lib", f)));
                    if (ok)
                    {
                        ProgressChanged?.Invoke(100);
                        return true;
                    }
                    try { Directory.Delete(x, true); _cachedJdk = null; } catch { }
                }

                Directory.CreateDirectory(c);
                bool zip = Os.IsWindows;
                string z = Path.Combine(c, zip ? "jdk21.zip" : "jdk21.tar.gz");

                if (File.Exists(z) && zip && !IsValidZip(z))
                {
                    try { File.Delete(z); } catch { }
                }

                if (!File.Exists(z))
                {
                    bool ok = await DownloadAsync(NelianNetworks.GetJava21Link(), z).ConfigureAwait(false);
                    if (!ok || (zip && !IsValidZip(z)))
                    {
                        try { File.Delete(z); } catch { }
                        return false;
                    }
                }

                ProgressChanged?.Invoke(100);

                string ex = Path.Combine(c, "ext");
                if (Directory.Exists(ex)) Directory.Delete(ex, true);

                if (zip) ExtractFiltered(z, ex);
                else ExtractTarGz(z, ex);

                var j = Directory.EnumerateDirectories(ex)
                    .FirstOrDefault(y => Path.GetFileName(y).StartsWith("jdk-21"));
                if (j == null) return false;

                Directory.CreateDirectory(b);
                string dst = Path.Combine(b, Path.GetFileName(j));
                if (Directory.Exists(dst)) Directory.Delete(dst, true);
                Directory.Move(j, dst);

                try { Directory.Delete(c, true); } catch { }

                _cachedJdk = dst;
                _cachedJavaw = null;
                Task.Run(() => e(dst));
                return true;
            }
            catch (Exception ex)
            {
                Nelian.Services.LogService.Logger.LogError($"Java install failed: {ex.Message}");
                return false;
            }
        }

        private static bool IsValidZip(string path)
        {
            try
            {
                var fi = new FileInfo(path);
                if (!fi.Exists || fi.Length < 1024) return false;

                using var fs = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.Read, 4096, FileOptions.SequentialScan);
                Span<byte> sig = stackalloc byte[4];

                if (fs.Read(sig) != 4) return false;
                if (sig[0] != (byte)'P' || sig[1] != (byte)'K' || sig[2] != 3 || sig[3] != 4) return false;
                if (fs.Length < 22) return false;
                fs.Seek(-22, SeekOrigin.End);
                if (fs.Read(sig) != 4) return false;
                return sig[0] == (byte)'P' && sig[1] == (byte)'K' && sig[2] == 5 && sig[3] == 6;
            }
            catch { return false; }
        }

        private static async Task<bool> DownloadAsync(string url, string dest)
        {
            try
            {
                using var response = await _hc.GetAsync(url, HttpCompletionOption.ResponseHeadersRead).ConfigureAwait(false);
                response.EnsureSuccessStatusCode();

                var total = response.Content.Headers.ContentLength ?? -1;
                var canReport = total > 0;
                long read = 0;
                int last = -1;

                using var contentStream = await response.Content.ReadAsStreamAsync().ConfigureAwait(false);
                using var fileStream = new FileStream(
                    dest, FileMode.Create, FileAccess.Write, FileShare.None,
                    BufferSize, FileOptions.Asynchronous | FileOptions.SequentialScan);

                var buffer = ArrayPool<byte>.Shared.Rent(BufferSize);
                try
                {
                    int n;
                    while ((n = await contentStream.ReadAsync(buffer.AsMemory(0, BufferSize)).ConfigureAwait(false)) > 0)
                    {
                        await fileStream.WriteAsync(buffer.AsMemory(0, n)).ConfigureAwait(false);
                        read += n;

                        if (canReport)
                        {
                            int p = Math.Min(100, Math.Max(0, (int)((read * 100) / total)));
                            if (p != last)
                            {
                                last = p;
                                int captured = p;
                                ThreadPool.QueueUserWorkItem(_ => ProgressChanged?.Invoke(captured));
                            }
                        }
                    }
                }
                finally { ArrayPool<byte>.Shared.Return(buffer); }

                return true;
            }
            catch { return false; }
        }

        private static void ExtractFiltered(string zipPath, string destDir)
        {
            Directory.CreateDirectory(destDir);
            string destRoot = Path.GetFullPath(destDir);
            if (!destRoot.EndsWith(Path.DirectorySeparatorChar)) destRoot += Path.DirectorySeparatorChar;

            using var archive = ZipFile.OpenRead(zipPath);
            foreach (var entry in archive.Entries)
            {
                string name = entry.FullName;

                bool skip = false;
                for (int i = 0; i < SkipPrefixes.Length; i++)
                {
                    if (name.StartsWith(SkipPrefixes[i], StringComparison.OrdinalIgnoreCase)) { skip = true; break; }
                }
                if (skip) continue;

                string fullPath = Path.GetFullPath(Path.Combine(destRoot, name));
                if (!fullPath.StartsWith(destRoot, StringComparison.OrdinalIgnoreCase)) continue;

                if (string.IsNullOrEmpty(entry.Name))
                {
                    Directory.CreateDirectory(fullPath);
                }
                else
                {
                    Directory.CreateDirectory(Path.GetDirectoryName(fullPath)!);
                    entry.ExtractToFile(fullPath, true);
                }
            }
        }

        /// <summary>.tar.gz JDK archives (macOS/Linux). Keeps file modes and symlinks.</summary>
        private static void ExtractTarGz(string archivePath, string destDir)
        {
            Directory.CreateDirectory(destDir);
            using var fs = File.OpenRead(archivePath);
            using var gz = new GZipStream(fs, CompressionMode.Decompress);
            TarFile.ExtractToDirectory(gz, destDir, overwriteFiles: true);
        }

        public static bool sdecx()
        {
            if (!OperatingSystem.IsWindows()) return true;

            try
            {
                string javaw = GetJavawPath();
                if (javaw == null) return false;
                using var key = Microsoft.Win32.Registry.CurrentUser.CreateSubKey(@"Software\Microsoft\DirectX\UserGpuPreferences");
                if (key == null) return false;
                key.SetValue(javaw, "GpuPreference=2;", Microsoft.Win32.RegistryValueKind.String);
                return true;
            }
            catch { return false; }
        }

        /// <summary>Hybrid-GPU preference is a Windows setting; other systems report it as already set.</summary>
        public static bool sdec()
        {
            if (!OperatingSystem.IsWindows()) return true;

            try
            {
                string javaw = GetJavawPath();
                if (javaw == null) return false;
                using var key = Microsoft.Win32.Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\DirectX\UserGpuPreferences");
                if (key == null) return false;
                string value = key.GetValue(javaw) as string;
                return value != null &&
                       value.Split(';').Any(x => x.Trim().Equals("GpuPreference=2", StringComparison.OrdinalIgnoreCase));
            }
            catch { return false; }
        }

        private static void e(string p)
        {
            try
            {
                string home = HomeOf(p);
                string bp = Path.Combine(home, "bin");
                char sep = Path.PathSeparator;
                var cur = Environment.GetEnvironmentVariable("PATH", EnvironmentVariableTarget.Process) ?? "";
                if (!cur.Split(sep).Any(s => s.TrimEnd(Path.DirectorySeparatorChar).Equals(bp.TrimEnd(Path.DirectorySeparatorChar), StringComparison.OrdinalIgnoreCase)))
                    Environment.SetEnvironmentVariable("PATH", cur.TrimEnd(sep) + sep + bp, EnvironmentVariableTarget.Process);

                Environment.SetEnvironmentVariable("JAVA_HOME", home, EnvironmentVariableTarget.Process);
            }
            catch { }
        }
    }
}

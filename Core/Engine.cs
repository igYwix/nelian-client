using System.Diagnostics;
using System.Formats.Tar;
using System.IO.Compression;
using System.Security.Cryptography;

namespace Nelian.Installer.Core
{
    /// <summary>Progress report: overall 0..1, a status line and an optional detail line.</summary>
    public readonly record struct Report(double Value, string Status, string? Detail = null);

    /// <summary>Install / update / repair / uninstall logic. UI free; reports through <see cref="IProgress{T}"/>.</summary>
    public sealed class Engine(IProgress<Report> progress)
    {
        private const string ManifestFile = "manifest.json";

        private void Report(double v, string key, string? detail = null) =>
            progress.Report(new Report(Math.Clamp(v, 0, 1), Strings.Get(key), detail));

        // ------------------------------------------------------------------ install / update

        /// <summary>
        /// Brings <paramref name="location"/> to the latest published launcher. Only changed files are
        /// replaced; files that are no longer part of the launcher are removed.
        /// </summary>
        /// <param name="integration">Shortcut choices for a fresh install; null keeps what exists (update).</param>
        /// <param name="waitPid">Launcher process to wait for before touching files.</param>
        /// <returns>The installed version.</returns>
        public async Task<string> InstallAsync(string location, Integration.Options? integration, int? waitPid, bool force, CancellationToken ct)
        {
            string files = Host.FilesDir(location);
            // Random name, created by us; on macOS/Linux owner-only (0700), so another user of a shared /tmp
            // can neither pre-create it nor swap files between the hash check and the copy.
            string temp = Directory.CreateTempSubdirectory("nelian-setup-").FullName;

            try
            {
                Report(0.01, "Step.Checking");
                var release = await Sources.GetLatestAsync(ct);
                var remote = release.Manifest;
                var local = Manifest.TryLoad(Path.Combine(files, ManifestFile));

                // Which files actually need to change?
                Report(0.04, "Step.Comparing");
                var needed = await Task.Run(() => remote.Files
                    .Where(f => !IsSetup(f.Path))
                    .Where(f =>
                    {
                        ct.ThrowIfCancellationRequested();
                        string target = Inside(files, f.Path);
                        return force || !File.Exists(target) || !Sha1(target).Equals(f.Sha1, StringComparison.OrdinalIgnoreCase);
                    })
                    .ToList(), ct);

                string extracted = Path.Combine(temp, "pkg");
                if (needed.Count > 0)
                    await FetchFilesAsync(release, needed, temp, extracted, ct);

                // From here on the install is modified; cancelling is no longer offered.
                await WaitForLauncherAsync(location, waitPid, ct);
                ct.ThrowIfCancellationRequested();

                EnsureWritable(files);
                Directory.CreateDirectory(files);
                CleanupOld(files);

                for (int i = 0; i < needed.Count; i++)
                {
                    var f = needed[i];
                    Report(0.82 + 0.12 * i / Math.Max(1, needed.Count), "Step.Copying", f.Path);
                    await ReplaceFileAsync(Inside(extracted, f.Path), Inside(files, f.Path));
                }

                // Remove files the previous version had but this one no longer ships.
                if (local != null)
                {
                    var keep = new HashSet<string>(remote.Files.Select(f => f.Path), Host.IsWindows ? StringComparer.OrdinalIgnoreCase : StringComparer.Ordinal);
                    foreach (var old in local.Files.Where(f => !keep.Contains(f.Path) && !IsSetup(f.Path)))
                    {
                        try { File.Delete(Inside(files, old.Path)); } catch { }
                    }
                }

                Report(0.95, "Step.Shortcuts");
                InstallSelf(files);
                await File.WriteAllTextAsync(Path.Combine(files, ManifestFile), release.Json, CancellationToken.None);

                if (integration != null)
                    Integration.Apply(location, remote.Version, integration);
                else
                    Integration.Refresh(location, remote.Version);

                Report(1, needed.Count == 0 ? "Step.UpToDate" : "Step.Finishing");
                return remote.Version;
            }
            catch (HttpRequestException ex)
            {
                throw new InstallerException(Strings.Get("Err.Network", ex.Message));
            }
            finally
            {
                try { if (Directory.Exists(temp)) Directory.Delete(temp, true); } catch { }
            }
        }

        /// <summary>
        /// Puts every file in <paramref name="needed"/> into <paramref name="extracted"/>, verified against the manifest.
        /// Uses the small update package (only the files changed since the previous release) when it has all of them
        /// with the right hashes, which is the case when the install is exactly one release behind; otherwise, or if
        /// anything about it goes wrong, the full package.
        /// </summary>
        /// <returns>True when the update package was used.</returns>
        private async Task<bool> FetchFilesAsync(RemoteRelease release, List<(string Path, string Sha1)> needed, string temp, string extracted, CancellationToken ct)
        {
            if (await TryUpdatePackageAsync(needed, temp, extracted, ct))
                return true;

            string archive = Path.Combine(temp, release.PackageUrl.Contains(".tar.gz") ? "Nelian.tar.gz" : "Nelian.zip");
            await DownloadAsync(release.PackageUrl, archive, 0.05, 0.75, ct);

            Report(0.76, "Step.Extracting");
            await Task.Run(() => Extract(archive, extracted), ct);

            // Verify everything before touching the installation.
            foreach (var f in needed)
            {
                ct.ThrowIfCancellationRequested();
                string src = Inside(extracted, f.Path);
                if (!File.Exists(src))
                    throw new InstallerException(Strings.Get("Err.Missing", f.Path));
                if (!Sha1(src).Equals(f.Sha1, StringComparison.OrdinalIgnoreCase))
                    throw new InstallerException(Strings.Get("Err.Hash", f.Path));
            }
            return false;
        }

        private async Task<bool> TryUpdatePackageAsync(List<(string Path, string Sha1)> needed, string temp, string extracted, CancellationToken ct)
        {
            var list = await Sources.TryGetUpdateListAsync(ct);
            if (list == null)
                return false;

            // Only worth downloading when it has every file this install needs, in the version the manifest wants.
            var offered = new Dictionary<string, string>(Host.IsWindows ? StringComparer.OrdinalIgnoreCase : StringComparer.Ordinal);
            foreach (var f in list.Files)
                offered[f.Path] = f.Sha1;
            if (!needed.All(f => offered.TryGetValue(f.Path, out var sha) && sha.Equals(f.Sha1, StringComparison.OrdinalIgnoreCase)))
                return false;

            string url = Sources.UpdatePackageUrl(Host.Rid);
            string archive = Path.Combine(temp, url.EndsWith(".tar.gz", StringComparison.Ordinal) ? "update.tar.gz" : "update.zip");
            try
            {
                await DownloadAsync(url, archive, 0.05, 0.75, ct);

                Report(0.76, "Step.Extracting");
                await Task.Run(() => Extract(archive, extracted), ct);

                foreach (var f in needed)
                {
                    ct.ThrowIfCancellationRequested();
                    string src = Inside(extracted, f.Path);
                    if (!File.Exists(src) || !Sha1(src).Equals(f.Sha1, StringComparison.OrdinalIgnoreCase))
                        return false;
                }
                return true;
            }
            catch (Exception) when (!ct.IsCancellationRequested)
            {
                // Network, a broken archive, an unsafe path: the full package decides.
                return false;
            }
            finally
            {
                try { File.Delete(archive); } catch { }
            }
        }

        private static bool IsSetup(string path) =>
            path.Equals("Updater.exe", StringComparison.OrdinalIgnoreCase) || path.Equals("NelianSetup", StringComparison.Ordinal);

        /// <summary>Waits for the launcher (the process that started us, or any copy running from this folder).</summary>
        private async Task WaitForLauncherAsync(string location, int? pid, CancellationToken ct)
        {
            var deadline = DateTime.UtcNow.AddSeconds(30);

            if (pid is int id)
            {
                try
                {
                    using var p = Process.GetProcessById(id);
                    Report(0.80, "Step.WaitingLauncher");
                    using var cts = CancellationTokenSource.CreateLinkedTokenSource(ct);
                    cts.CancelAfter(TimeSpan.FromSeconds(30));
                    await p.WaitForExitAsync(cts.Token);
                }
                catch (ArgumentException) { } // already gone
                catch (OperationCanceledException) when (!ct.IsCancellationRequested) { }
            }

            while (true)
            {
                var running = Host.RunningLaunchers(location);
                if (running.Count == 0) return;
                foreach (var p in running) p.Dispose();

                if (DateTime.UtcNow > deadline)
                    throw new InstallerException(Strings.Get("Err.Running"));

                Report(0.80, "Step.WaitingLauncher");
                await Task.Delay(500, ct);
            }
        }

        /// <summary>
        /// <paramref name="dir"/>/<paramref name="relative"/> for a manifest path, refusing anything that would land
        /// outside <paramref name="dir"/> (the manifest is downloaded, and Setup may run elevated).
        /// </summary>
        private static string Inside(string dir, string relative)
        {
            string root = Path.GetFullPath(dir).TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar) + Path.DirectorySeparatorChar;
            string full = Path.GetFullPath(Path.Combine(root, relative));
            if (!full.StartsWith(root, Host.IsWindows ? StringComparison.OrdinalIgnoreCase : StringComparison.Ordinal))
                throw new InstallerException(Strings.Get("Err.Hash", relative));
            return full;
        }

        private static void EnsureWritable(string dir)
        {
            if (!Host.CanWrite(dir))
                throw new NoAccessException(dir);
        }

        /// <summary>Replaces a file, coping with files that are briefly locked (antivirus, indexer, a closing launcher).</summary>
        private static async Task ReplaceFileAsync(string src, string dst)
        {
            Directory.CreateDirectory(Path.GetDirectoryName(dst)!);
            string staged = dst + ".new";

            for (int attempt = 0; ; attempt++)
            {
                try
                {
                    File.Copy(src, staged, true);
                    try
                    {
                        File.Move(staged, dst, true);
                    }
                    catch (Exception e) when ((e is IOException || e is UnauthorizedAccessException) && Host.IsWindows && File.Exists(dst))
                    {
                        // A running/locked file can still be renamed on Windows; the leftover is removed next time.
                        string old = dst + ".old";
                        if (File.Exists(old)) File.Delete(old);
                        File.Move(dst, old);
                        File.Move(staged, dst);
                    }

                    if (!Host.IsWindows)
                    {
#pragma warning disable CA1416
                        try { File.SetUnixFileMode(dst, File.GetUnixFileMode(src)); } catch { }
#pragma warning restore CA1416
                    }
                    return;
                }
                catch (Exception ex) when ((ex is IOException || ex is UnauthorizedAccessException) && attempt < 20)
                {
                    await Task.Delay(250);
                }
                catch (Exception ex) when (ex is IOException || ex is UnauthorizedAccessException)
                {
                    try { File.Delete(staged); } catch { }
                    throw new InstallerException(Strings.Get("Err.Locked", Path.GetFileName(dst)));
                }
            }
        }

        private static void CleanupOld(string dir)
        {
            try
            {
                foreach (var f in Directory.EnumerateFiles(dir, "*.old", SearchOption.AllDirectories))
                    try { File.Delete(f); } catch { }
                foreach (var f in Directory.EnumerateFiles(dir, "*.new", SearchOption.AllDirectories))
                    try { File.Delete(f); } catch { }
            }
            catch { }
        }

        /// <summary>Keeps a copy of this tool next to the launcher so the launcher can update itself and the user can uninstall.</summary>
        private static void InstallSelf(string files)
        {
            string? self = Environment.ProcessPath;
            if (self == null || Path.GetFileNameWithoutExtension(self).Equals("dotnet", StringComparison.OrdinalIgnoreCase))
                return;

            string target = Path.Combine(files, Host.SetupExe);
            if (Path.GetFullPath(self).Equals(Path.GetFullPath(target), Host.IsWindows ? StringComparison.OrdinalIgnoreCase : StringComparison.Ordinal))
                return;

            try
            {
                if (File.Exists(target) && Sha1(target) == Sha1(self))
                    return;

                File.Copy(self, target + ".new", true);
                File.Move(target + ".new", target, true);
                Integration.MakeExecutable(target);
            }
            catch { }
        }

        private async Task DownloadAsync(string url, string dest, double from, double to, CancellationToken ct)
        {
            Report(from, "Step.Downloading");

            using var res = await Sources.Http.GetAsync(url, HttpCompletionOption.ResponseHeadersRead, ct);
            res.EnsureSuccessStatusCode();

            long total = res.Content.Headers.ContentLength ?? -1;
            await using var input = await res.Content.ReadAsStreamAsync(ct);
            await using var output = new FileStream(dest, FileMode.Create, FileAccess.Write, FileShare.None, 1 << 16, true);

            var buffer = new byte[1 << 16];
            long read = 0;
            var sw = Stopwatch.StartNew();
            int n;
            using var idle = CancellationTokenSource.CreateLinkedTokenSource(ct);

            while (true)
            {
                idle.CancelAfter(TimeSpan.FromSeconds(60));
                try { n = await input.ReadAsync(buffer, idle.Token); }
                catch (OperationCanceledException) when (!ct.IsCancellationRequested)
                {
                    throw new HttpRequestException("timeout");
                }
                if (n == 0) break;

                await output.WriteAsync(buffer.AsMemory(0, n), ct);
                read += n;

                if (sw.ElapsedMilliseconds > 100)
                {
                    sw.Restart();
                    string detail = total > 0
                        ? Strings.Get("Bytes", Size(read), Size(total))
                        : Size(read);
                    double frac = total > 0 ? (double)read / total : 0.5;
                    progress.Report(new Report(from + (to - from) * frac, Strings.Get("Step.Downloading"), detail));
                }
            }
        }

        private static string Size(long bytes) => bytes >= 1 << 20
            ? $"{bytes / 1048576.0:0.0} MB"
            : $"{bytes / 1024.0:0} KB";

        private static void Extract(string archive, string dir)
        {
            if (Directory.Exists(dir)) Directory.Delete(dir, true);
            Directory.CreateDirectory(dir);

            if (archive.EndsWith(".zip", StringComparison.OrdinalIgnoreCase))
            {
                ZipFile.ExtractToDirectory(archive, dir);
                return;
            }

            using var fs = File.OpenRead(archive);
            using var gz = new GZipStream(fs, CompressionMode.Decompress);
            // TarFile keeps the Unix permission bits (the launcher binary stays executable).
            TarFile.ExtractToDirectory(gz, dir, overwriteFiles: true);
        }

        public static string Sha1(string file)
        {
            using var s = new FileStream(file, FileMode.Open, FileAccess.Read, FileShare.ReadWrite | FileShare.Delete);
            return Convert.ToHexString(SHA1.HashData(s));
        }

        // ------------------------------------------------------------------ uninstall

        public async Task UninstallAsync(string location, bool removeData, CancellationToken ct)
        {
            string files = Host.FilesDir(location);
            await WaitForLauncherAsync(location, null, ct);

            if (!Host.CanWrite(location))
                throw new NoAccessException(location);

            Report(0.1, "Step.Removing");
            Integration.Remove(location);

            string? self = Environment.ProcessPath;
            bool selfInside = self != null && Path.GetFullPath(self).StartsWith(Path.GetFullPath(location), StringComparison.OrdinalIgnoreCase);

            await Task.Run(() =>
            {
                var all = Directory.Exists(location)
                    ? Directory.GetFiles(location, "*", SearchOption.AllDirectories)
                    : Array.Empty<string>();
                for (int i = 0; i < all.Length; i++)
                {
                    if (Host.IsWindows && selfInside && string.Equals(all[i], self, StringComparison.OrdinalIgnoreCase))
                        continue;
                    try { File.Delete(all[i]); } catch { }
                    if (i % 20 == 0)
                        progress.Report(new Report(0.1 + 0.6 * i / Math.Max(1, all.Length), Strings.Get("Step.Removing"), Path.GetFileName(all[i])));
                }

                if (removeData && Directory.Exists(Host.NelianData))
                {
                    progress.Report(new Report(0.75, Strings.Get("Step.Removing"), Host.NelianData));
                    try { Directory.Delete(Host.NelianData, true); } catch { }
                }

                if (Host.IsWindows && selfInside)
                    ScheduleWindowsCleanup(location);
                else
                    try { Directory.Delete(location, true); } catch { }
            }, CancellationToken.None);

            Report(1, "Step.Finishing");
        }

        /// <summary>A running exe cannot delete itself on Windows; let cmd remove the rest after we exit.</summary>
        private static void ScheduleWindowsCleanup(string location)
        {
            var psi = new ProcessStartInfo("cmd.exe")
            {
                Arguments = $"/c ping 127.0.0.1 -n 4 >nul & rmdir /s /q \"{location}\"",
                CreateNoWindow = true,
                UseShellExecute = false,
                WorkingDirectory = Path.GetTempPath(),
            };
            Process.Start(psi);
        }
    }

    /// <summary>The target folder needs more rights than this process has.</summary>
    public sealed class NoAccessException(string dir) : Exception(Strings.Get("Err.NoAccess", dir))
    {
        public string Directory { get; } = dir;
    }
}

using Nelian.Services.LogService;

namespace Nelian.Platform
{
    /// <summary>
    /// Vanilla used to run with the Nelian data folder as its whole Minecraft folder, so versions,
    /// assets, libraries, worlds and options piled up next to the launcher's own files. Vanilla now
    /// uses .minecraft (like 1.8.9 and 1.21 already did); this moves what is left over there once.
    /// Nothing in .minecraft is overwritten: shared game files that already exist there are the same
    /// files (assets/libraries are named by hash, versions by id) and the duplicate is dropped; the
    /// player's own files that clash (options, server list, a world with the same name) go to
    /// <c>.minecraft/nelian-backup</c> or get a new name. Files that cannot be moved (in use) stay
    /// and are tried again at the next start.
    /// </summary>
    public static class GameDirMigration
    {
        /// <summary>Downloaded game files, identical wherever they come from.</summary>
        private static readonly string[] SharedDirs = { "versions", "assets", "libraries", "resources" };

        /// <summary>What the game itself wrote while running in the Nelian folder.</summary>
        private static readonly string[] GameDirs = { "resourcepacks", "shaderpacks", "screenshots", "crash-reports", "stats", "logs", "config" };
        private static readonly string[] GameFiles =
        {
            "options.txt", "optionsof.txt", "optionsshaders.txt", "servers.dat", "servers.dat_old",
            "usercache.json", "usernamecache.json", "realms_persistence.json"
        };

        public const string MarkerName = "#DONT_TOUCH_US";

        // the folders being worked on (parameters only so the move can be tried on test folders)
        [ThreadStatic] private static string? _src, _dst;
        private static string Src => _src ?? Os.NelianData;
        private static string Dst => _dst ?? Os.MinecraftDir;
        private static string Backup => Path.Combine(Dst, "nelian-backup");

        /// <summary>True when there is anything left to move. <c>NELIAN_NO_MIGRATE=1</c> skips it (testing a dev build).</summary>
        public static bool Pending =>
            Environment.GetEnvironmentVariable("NELIAN_NO_MIGRATE") != "1" &&
            Directory.Exists(Src) &&
            (SharedDirs.Concat(GameDirs).Append("saves").Any(d => Directory.Exists(Path.Combine(Src, d)))
             || GameFiles.Any(f => File.Exists(Path.Combine(Src, f)))
             || Directory.EnumerateFiles(Src, "hs_err_pid*.log").Any());

        /// <summary>Empty file in the launcher's bin folder asking people not to edit it; created once.</summary>
        public static void EnsureMarker()
        {
            try
            {
                Directory.CreateDirectory(Os.InstallRoot);
                string file = Path.Combine(Os.InstallRoot, MarkerName);
                if (!File.Exists(file))
                    using (File.Create(file)) { }
            }
            catch (Exception ex)
            {
                Logger.LogWarning($"{MarkerName}: {ex.Message}");
            }
        }

        public static void Run() => Run(Os.NelianData, Os.MinecraftDir);

        internal static void Run(string from, string to)
        {
            _src = from;
            _dst = to;
            try { RunCore(); }
            finally { _src = _dst = null; }
        }

        private static void RunCore()
        {
            if (!Pending)
                return;

            int moved = 0, dropped = 0, kept = 0, failed = 0;
            void Count(Result r)
            {
                switch (r)
                {
                    case Result.Moved: moved++; break;
                    case Result.Dropped: dropped++; break;
                    case Result.BackedUp: kept++; break;
                    default: failed++; break;
                }
            }

            Directory.CreateDirectory(Dst);

            foreach (string d in SharedDirs)
                MergeDir(Path.Combine(Src, d), Path.Combine(Dst, d), backupClash: false, Count);

            foreach (string d in GameDirs)
                MergeDir(Path.Combine(Src, d), Path.Combine(Dst, d), backupClash: true, Count);

            MoveSaves(Count);

            foreach (string f in GameFiles)
            {
                string s = Path.Combine(Src, f);
                if (File.Exists(s))
                    Count(MoveFile(s, Path.Combine(Dst, f), Path.Combine(Backup, f)));
            }

            foreach (string s in Directory.EnumerateFiles(Src, "hs_err_pid*.log").ToList())
                Count(MoveFile(s, Path.Combine(Dst, Path.GetFileName(s)), Path.Combine(Backup, Path.GetFileName(s))));

            Logger.LogInfo($"Game files moved to .minecraft: {moved} moved, {dropped} already there, {kept} kept in nelian-backup, {failed} left (in use)");
        }

        private enum Result { Moved, Dropped, BackedUp, Failed }

        private static void MergeDir(string src, string dst, bool backupClash, Action<Result> count)
        {
            if (!Directory.Exists(src))
                return;

            // nothing there yet: one rename instead of thousands of files (same drive)
            if (!Directory.Exists(dst))
            {
                try
                {
                    Directory.CreateDirectory(Path.GetDirectoryName(dst)!);
                    Directory.Move(src, dst);
                    count(Result.Moved);
                    return;
                }
                catch (Exception ex)
                {
                    Logger.LogWarning($"Move {src} → {dst} failed, moving file by file: {ex.Message}");
                }
            }

            foreach (string file in Directory.EnumerateFiles(src, "*", SearchOption.AllDirectories).ToList())
            {
                string rel = Path.GetRelativePath(src, file);
                string target = Path.Combine(dst, rel);
                // same name and size: the same downloaded file, the copy in .minecraft is kept; anything else is backed up
                if (!backupClash && File.Exists(target) && SameSize(file, target))
                {
                    count(TryDelete(file) ? Result.Dropped : Result.Failed);
                    continue;
                }
                string backup = Path.Combine(Backup, Path.GetFileName(src), rel);
                count(MoveFile(file, target, backup));
            }

            DeleteEmptyDirs(src);
        }

        /// <summary>Worlds move whole; a world whose name is taken in .minecraft gets " (Nelian)" added.</summary>
        private static void MoveSaves(Action<Result> count)
        {
            string src = Path.Combine(Src, "saves");
            if (!Directory.Exists(src))
                return;

            string dst = Path.Combine(Dst, "saves");
            Directory.CreateDirectory(dst);

            foreach (string world in Directory.EnumerateDirectories(src).ToList())
            {
                string name = Path.GetFileName(world);
                string target = Path.Combine(dst, name);
                for (int n = 1; Directory.Exists(target) || File.Exists(target); n++)
                    target = Path.Combine(dst, n == 1 ? $"{name} (Nelian)" : $"{name} (Nelian {n})");
                try
                {
                    Directory.Move(world, target);
                    count(Result.Moved);
                }
                catch (Exception ex)
                {
                    Logger.LogWarning($"World '{name}' not moved: {ex.Message}");
                    count(Result.Failed);
                }
            }

            foreach (string file in Directory.EnumerateFiles(src).ToList())
                count(MoveFile(file, Path.Combine(dst, Path.GetFileName(file)), Path.Combine(Backup, "saves", Path.GetFileName(file))));

            DeleteEmptyDirs(src);
        }

        /// <summary>Moves a file; when the target exists it goes to the backup path instead (never overwrites).</summary>
        private static Result MoveFile(string src, string target, string backup)
        {
            try
            {
                bool clash = File.Exists(target);
                string to = clash ? backup : target;
                if (clash && File.Exists(to))
                    to = Path.Combine(Path.GetDirectoryName(to)!, Path.GetFileNameWithoutExtension(to) + "-" + DateTime.Now.ToString("yyyyMMddHHmmss") + Path.GetExtension(to));
                Directory.CreateDirectory(Path.GetDirectoryName(to)!);
                File.Move(src, to);
                return clash ? Result.BackedUp : Result.Moved;
            }
            catch (Exception ex)
            {
                Logger.LogWarning($"Not moved: {src} ({ex.Message})");
                return Result.Failed;
            }
        }

        private static bool SameSize(string a, string b)
        {
            try { return new FileInfo(a).Length == new FileInfo(b).Length; }
            catch { return false; }
        }

        private static bool TryDelete(string file)
        {
            try { File.Delete(file); return true; }
            catch { return false; }
        }

        private static void DeleteEmptyDirs(string dir)
        {
            try
            {
                foreach (string d in Directory.EnumerateDirectories(dir))
                    DeleteEmptyDirs(d);
                if (!Directory.EnumerateFileSystemEntries(dir).Any())
                    Directory.Delete(dir);
            }
            catch { }
        }
    }
}

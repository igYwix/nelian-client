using CmlLib.Core;
using CmlLib.Core.Installers;
using CmlLib.Core.ProcessBuilder;
using CmlLib.Core.VersionLoader;
using Nelian.Services.Java;
using Nelian.Services.LogService;
using System.Diagnostics;
using System.Net.NetworkInformation;
using System.Text.Json;

namespace Nelian.Services
{
    /// <summary>
    /// Offline support for CmlLib. Its normal path (version list, InstallAndBuildProcess) always asks
    /// Mojang first and throws without internet, even when the version is already in versions/.
    /// These helpers fall back to the local version jsons and launch without installing.
    /// </summary>
    internal static class LocalVersions
    {
        /// <summary>A launcher that only reads versions/ (inheritsFrom included), never the network.</summary>
        public static MinecraftLauncher Launcher(MinecraftPath path)
        {
            var p = MinecraftLauncherParameters.CreateDefault(path);
            p.VersionLoader = new LocalJsonVersionLoader(path);
            return new MinecraftLauncher(p);
        }

        public static bool IsInstalled(MinecraftPath path, string version) =>
            File.Exists(Path.Combine(path.Versions, version, version + ".json"));

        public static bool Online()
        {
            try { return NetworkInterface.GetIsNetworkAvailable(); }
            catch { return true; }
        }

        /// <summary>Installs/checks files and builds the process; offline (or if that fails) launches the local copy.</summary>
        public static async Task<Process> InstallAndBuildAsync(
            MinecraftPath path, string version, MLaunchOption option,
            IProgress<InstallerProgressChangedEventArgs>? files = null, IProgress<ByteProgress>? bytes = null)
        {
            if (!Online() && IsInstalled(path, version))
            {
                PickJava(path, version, option);
                return await Launcher(path).BuildProcessAsync(version, option);
            }

            try
            {
                var launcher = new MinecraftLauncher(path);
                if (JavaSelection.Custom != null && option.JavaPath == null)
                {
                    // the version json (with its Java requirement) is only there after the install step
                    await launcher.InstallAsync(version, files, bytes, default);
                    PickJava(path, version, option);
                    return await launcher.BuildProcessAsync(version, option);
                }
                return files != null || bytes != null
                    ? await launcher.InstallAndBuildProcessAsync(version, option, files, bytes, default)
                    : await launcher.InstallAndBuildProcessAsync(version, option);
            }
            catch (Exception ex) when (IsInstalled(path, version))
            {
                Logger.LogError($"Could not check {version} online ({ex.Message}); launching the local files.");
                PickJava(path, version, option);
                return await Launcher(path).BuildProcessAsync(version, option);
            }
        }

        /// <summary>The Java picked in settings, when it is new enough for this version (else CmlLib's own).</summary>
        private static void PickJava(MinecraftPath path, string version, MLaunchOption option)
        {
            if (option.JavaPath == null && JavaSelection.Custom != null)
                option.JavaPath = JavaSelection.For(JavaSelection.RequiredFor(path.Versions, version) ?? 8, "Minecraft " + version);
        }

        /// <summary>Install step only; returns false (and logs) when it failed but the version is already there.</summary>
        public static async Task<bool> TryInstallAsync(MinecraftLauncher launcher, string version)
        {
            if (!Online() && IsInstalled(launcher.MinecraftPath, version))
                return false;

            try
            {
                await launcher.InstallAsync(version);
                return true;
            }
            catch (Exception ex) when (IsInstalled(launcher.MinecraftPath, version))
            {
                Logger.LogError($"Could not check {version} online ({ex.Message}); using the local files.");
                return false;
            }
        }

        /// <summary>Release versions found in versions/ (for the version list when Mojang is unreachable).</summary>
        public static Task<List<string>> ReleaseNamesAsync(MinecraftPath path) => Task.Run(() =>
        {
            // LocalJsonVersionLoader leaves Type empty, so read "type" from each json ourselves
            var names = new List<string>();
            foreach (var (name, json) in new LocalJsonVersionLoader(path).GetVersionNameAndPaths())
            {
                if (!Version.TryParse(name, out _) || !File.Exists(json))
                    continue;
                try
                {
                    using var doc = JsonDocument.Parse(File.ReadAllText(json));
                    if (doc.RootElement.TryGetProperty("type", out var t) && t.GetString() == "release"
                        && !doc.RootElement.TryGetProperty("inheritsFrom", out _))
                        names.Add(name);
                }
                catch { }
            }
            return names;
        });
    }
}

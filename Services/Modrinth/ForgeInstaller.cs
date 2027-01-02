using CmlLib.Core;
using CmlLib.Core.Installer.Forge;
using CmlLib.Core.Installer.Forge.Versions;
using CmlLib.Core.Version;

namespace Nelian.Services.Modrinth
{
    public static class ForgeInstaller
    {
        private static readonly HttpClient Http = new();

        /// <summary>
        /// Installs Forge with the library's own parts. Not with its ForgeInstaller.Install: that one opens an
        /// advertising page in the browser after every install, unasked. See <see cref="ForgeSupport"/> for ours.
        /// </summary>
        public static async Task<string> InstallAsync(
            string minecraftFolder,
            string mcVersion,
            string forgeVersion)
        {
            var launcher = new MinecraftLauncher(
                new MinecraftPath(minecraftFolder));

            var versions = await new ForgeVersionLoader(Http).GetForgeVersions(mcVersion);
            var forge = versions.FirstOrDefault(v => v.ForgeVersionName == forgeVersion)
                ?? throw new InvalidOperationException("Cannot find version name " + forgeVersion);

            var installer = new ForgeInstallerVersionMapper().CreateInstaller(forge);
            if (await IsInstalledAsync(launcher, installer.VersionName))
                return installer.VersionName;

            // Forge patches the vanilla game, which has to be there first
            IVersion vanilla = await launcher.GetVersionAsync(forge.MinecraftVersionName);
            await launcher.InstallAsync(vanilla);

            await installer.Install(launcher.MinecraftPath, launcher.GameInstaller,
                new ForgeInstallOptions { JavaPath = JavaPath(launcher, vanilla) });

            ForgeSupport.Installed();
            return installer.VersionName;
        }

        private static async Task<bool> IsInstalledAsync(MinecraftLauncher launcher, string version)
        {
            try
            {
                await launcher.GetVersionAsync(version);
                return true;
            }
            catch (KeyNotFoundException)
            {
                return false;
            }
        }

        private static string JavaPath(MinecraftLauncher launcher, IVersion version)
        {
            string? java = launcher.GetJavaPath(version);
            if (string.IsNullOrEmpty(java) || !File.Exists(java))
                java = launcher.GetDefaultJavaPath();
            if (string.IsNullOrEmpty(java) || !File.Exists(java))
                throw new InvalidOperationException("Cannot find any java binary. Set java binary path");
            return java;
        }
    }
}

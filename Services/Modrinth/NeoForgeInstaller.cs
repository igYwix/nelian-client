using CmlLib.Core;

namespace Nelian.Services.Modrinth
{
    public static class NeoForgeInstaller
    {
        public static async Task<string> InstallAsync(
            string minecraftFolder,
            string mcVersion,
            string neoForgeVersion)
        {
            var launcher = new MinecraftLauncher(
                new MinecraftPath(minecraftFolder));

            var installer = new CmlLib.Core.Installer.NeoForge.NeoForgeInstaller(
                launcher);

            var version = await installer.Install(
                mcVersion,
                neoForgeVersion);

            return version;
        }
    }
}
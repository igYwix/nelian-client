using System.Text.Json;

namespace Nelian.Helper
{
    /// <summary>What Settings → Info → Advanced info lists: the packages this build ships and the services it talks to.</summary>
    internal static class ComponentInfo
    {
        /// <summary>Full NuGet package names and versions from Nelian.deps.json, so the list always matches the build.</summary>
        public static List<(string Name, string Version)> Packages()
        {
            var list = new List<(string Name, string Version)> { (".NET", Environment.Version.ToString()) };
            try
            {
                using var doc = JsonDocument.Parse(File.ReadAllText(Path.Combine(AppContext.BaseDirectory, "Nelian.deps.json")));
                foreach (var lib in doc.RootElement.GetProperty("libraries").EnumerateObject())
                {
                    int slash = lib.Name.LastIndexOf('/');
                    if (slash > 0 && lib.Value.TryGetProperty("type", out var type) && type.GetString() == "package")
                        list.Add((lib.Name[..slash], lib.Name[(slash + 1)..]));
                }
            }
            catch (Exception ex)
            {
                Nelian.Services.LogService.Logger.LogWarning("Package list: " + ex.Message);
            }
            return list;
        }

        /// <summary>Base addresses of the services the launcher uses (keep in step with the code when one is added).
        /// Names are brands, or "@key" texts of the language table.</summary>
        public static readonly (string Name, string Url)[] Services =
        {
            ("@Info.MojangVersions", "https://piston-meta.mojang.com"),
            ("@Info.MojangFiles", "https://piston-data.mojang.com"),
            ("@Info.MojangLibraries", "https://libraries.minecraft.net"),
            ("@Info.MojangAssets", "https://resources.download.minecraft.net"),
            ("Minecraft Services", "https://api.minecraftservices.com"),
            ("@AccountManager.MicrosoftAccount", "https://login.live.com"),
            ("Xbox Live", "https://user.auth.xboxlive.com"),
            ("Fabric Meta", "https://meta.fabricmc.net/v2"),
            ("Forge", "https://files.minecraftforge.net"),
            ("Forge Maven", "https://maven.minecraftforge.net"),
            ("NeoForge Maven", "https://maven.neoforged.net"),
            ("Modrinth API", "https://api.modrinth.com/v2"),
            ("Modrinth CDN", "https://cdn.modrinth.com"),
            ("Adoptium (Java)", "https://api.adoptium.net/v3"),
            ("mc-heads", "https://mc-heads.net"),
            ("mcsrvstat", "https://api.mcsrvstat.us"),
            ("GitHub Releases", "https://github.com/igYwix/nelian-client/releases"),
            ("Nelian", "https://nelianclient.com"),
        };
    }
}

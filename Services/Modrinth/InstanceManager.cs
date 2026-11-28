// Managers/InstanceManager.cs
using System.Diagnostics;
using System.Text.Json;

namespace Nelian.Services.Modrinth
{
    public class InstanceManager
    {
        private static readonly string AppDataPath = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData),
            "Microsoft", "Game", "Nelian"
        );

        private static readonly string InstancesPath = Path.Combine(AppDataPath, "Instances");
        private static readonly string InstanceConfigFile = "instance.json";

        static InstanceManager()
        {
            if (!Directory.Exists(InstancesPath))
                Directory.CreateDirectory(InstancesPath);
        }

        public static string GetInstancesPath() => InstancesPath;

        public static Instance Create(string name, string mcVersion, string loader, string loaderVersion)
        {
            var instance = new Instance
            {
                Name = name,
                MinecraftVersion = mcVersion,
                Loader = loader,
                LoaderVersion = loaderVersion,
                Path = UniqueFolder(SanitizeFolderName(name))
            };

            if (!Directory.Exists(instance.Path))
                Directory.CreateDirectory(instance.Path);
            SaveInstance(instance);

            return instance;
        }

        public static void Delete(string instanceName)
        {
            var instance = Get(instanceName);
            if (instance == null) return;

            if (Directory.Exists(instance.Path))
                Directory.Delete(instance.Path, true);
        }

        public static Instance Rename(string oldName, string newName)
        {
            newName = (newName ?? "").Trim();
            if (newName.Length == 0)
                throw new ArgumentException("Name cannot be empty.");

            var all = GetAll();
            var instance = all.FirstOrDefault(i => i.Name == oldName)
                ?? throw new InvalidOperationException($"Instance '{oldName}' not found.");

            if (newName == instance.Name)
                return instance;

            if (all.Any(i => i != instance && string.Equals(i.Name, newName, StringComparison.OrdinalIgnoreCase)))
                throw new InvalidOperationException($"An instance named '{newName}' already exists.");

            string target = Path.Combine(InstancesPath, SanitizeFolderName(newName));
            bool sameFolder = string.Equals(Path.GetFullPath(target), Path.GetFullPath(instance.Path), StringComparison.OrdinalIgnoreCase);

            // Klasörü yeni isme taşı; hedef başka bir klasörle çakışıyorsa eski klasörde kal.
            if (!sameFolder && !Directory.Exists(target) && Directory.Exists(instance.Path))
            {
                Directory.Move(instance.Path, target);
                instance.Path = target;
            }

            instance.Name = newName;
            SaveInstance(instance);
            return instance;
        }

        public static Instance Get(string instanceName)
        {
            var instances = GetAll();
            return instances.FirstOrDefault(i => i.Name == instanceName);
        }

        public static List<Instance> GetAll()
        {
            var instances = new List<Instance>();

            if (!Directory.Exists(InstancesPath))
                return instances;

            foreach (var dir in Directory.GetDirectories(InstancesPath))
            {
                var configPath = Path.Combine(dir, InstanceConfigFile);
                if (File.Exists(configPath))
                {
                    try
                    {
                        var json = File.ReadAllText(configPath);
                        var instance = JsonSerializer.Deserialize<Instance>(json);
                        if (instance != null)
                            instances.Add(instance);
                    }
                    catch { Debug.WriteLine("InstanceManager: Invalid Config!"); }
                }
            }

            return instances;
        }

        public static void SaveInstance(Instance instance)
        {
            var configPath = Path.Combine(instance.Path, InstanceConfigFile);
            var options = new JsonSerializerOptions { WriteIndented = true };
            var json = JsonSerializer.Serialize(instance, options);
            File.WriteAllText(configPath, json);
        }

        public static void UpdateInstance(Instance instance)
        {
            SaveInstance(instance);
        }

        // İki farklı isim aynı klasör adına düşerse (ör. "a?" ve "a") birbirinin üstüne yazmasın.
        private static string UniqueFolder(string folder)
        {
            string path = Path.Combine(InstancesPath, folder);
            for (int n = 2; Directory.Exists(path); n++)
                path = Path.Combine(InstancesPath, $"{folder} ({n})");
            return path;
        }

        private static string SanitizeFolderName(string name)
        {
            var invalidChars = Path.GetInvalidFileNameChars();
            var sanitized = new string(name.Where(c => !invalidChars.Contains(c)).ToArray());
            return string.IsNullOrEmpty(sanitized) ? "Instance" : sanitized;
        }
    }
}
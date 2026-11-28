using System.Text.Json.Serialization;

namespace Nelian.Models
{
    public class ModrinthSearchResponse
    {
        [JsonPropertyName("hits")]
        public List<ModrinthSearchHit> Hits { get; set; }

        [JsonPropertyName("offset")]
        public int Offset { get; set; }

        [JsonPropertyName("limit")]
        public int Limit { get; set; }

        [JsonPropertyName("total_hits")]
        public int TotalHits { get; set; }
    }

    public class ModrinthSearchHit
    {
        [JsonPropertyName("project_id")]
        public string ProjectId { get; set; }

        [JsonPropertyName("project_type")]
        public string ProjectType { get; set; } // "mod", "modpack", "resourcepack", "shader"

        [JsonPropertyName("slug")]
        public string Slug { get; set; }

        [JsonPropertyName("author")]
        public string Author { get; set; }

        [JsonPropertyName("title")]
        public string Title { get; set; }

        [JsonPropertyName("description")]
        public string Description { get; set; }

        [JsonPropertyName("categories")]
        public List<string> Categories { get; set; }

        [JsonPropertyName("versions")]
        public List<string> Versions { get; set; } // supported MC versions

        [JsonPropertyName("downloads")]
        public long Downloads { get; set; }

        [JsonPropertyName("icon_url")]
        public string IconUrl { get; set; }

        [JsonPropertyName("latest_version")]
        public string LatestVersion { get; set; }
    }

    // GET /v2/project/{id}/version
    public class ModrinthProjectVersion
    {
        [JsonPropertyName("id")]
        public string Id { get; set; }

        [JsonPropertyName("name")]
        public string Name { get; set; }

        [JsonPropertyName("version_number")]
        public string VersionNumber { get; set; }

        [JsonPropertyName("game_versions")]
        public List<string> GameVersions { get; set; }

        [JsonPropertyName("loaders")]
        public List<string> Loaders { get; set; }

        [JsonPropertyName("files")]
        public List<ModrinthVersionFile> Files { get; set; }
    }

    public class ModrinthVersionFile
    {
        [JsonPropertyName("url")]
        public string Url { get; set; }

        [JsonPropertyName("filename")]
        public string Filename { get; set; }

        [JsonPropertyName("primary")]
        public bool Primary { get; set; }

        [JsonPropertyName("size")]
        public long Size { get; set; }
    }
}
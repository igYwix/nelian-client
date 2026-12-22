using Nelian.Services.UI.LanguageService;
using Nelian.Models;
using System.Text;
using System.Text.Json;
using System.Net;
using Nelian.Services.UpdateService;

namespace Nelian.Api
{
    public static class ModrinthApiClient
    {
        private const string BaseUrl = "https://api.modrinth.com/v2";

        private static readonly HttpClient _http = CreateClient();
        private static string launcherversion = NelianNetworks.LauncherVersion();
        private static HttpClient CreateClient()
        {
            var client = new HttpClient();
            client.DefaultRequestHeaders.UserAgent.ParseAdd("Nelian-Client/" + launcherversion + "(information: nelianclient.com");
            client.Timeout = TimeSpan.FromSeconds(30);
            return client;
        }

        private static string BuildQueryString(Dictionary<string, string> parameters)
        {
            var sb = new StringBuilder();
            foreach (var kvp in parameters)
            {
                if (sb.Length > 0) sb.Append('&');
                sb.Append(Uri.EscapeDataString(kvp.Key));
                sb.Append('=');
                sb.Append(Uri.EscapeDataString(kvp.Value ?? string.Empty));
            }
            return sb.ToString();
        }

        public static async Task<ModrinthSearchResponse> SearchAsync(
            string query,
            string projectType = null,
            string mcVersion = null,
            string loader = null,
            int limit = 20,
            int offset = 0)
        {
            var facets = new List<List<string>>();
            if (!string.IsNullOrEmpty(projectType))
                facets.Add(new List<string> { $"project_type:{projectType}" });
            if (!string.IsNullOrEmpty(mcVersion))
                facets.Add(new List<string> { $"versions:{mcVersion}" });
            if (!string.IsNullOrEmpty(loader))
                facets.Add(new List<string> { $"categories:{loader}" });

            var queryParams = new Dictionary<string, string>
            {
                ["query"] = query ?? string.Empty,
                ["limit"] = limit.ToString(),
                ["offset"] = offset.ToString()
            };
            if (facets.Count > 0)
                queryParams["facets"] = JsonSerializer.Serialize(facets);

            string url = $"{BaseUrl}/search?{BuildQueryString(queryParams)}";

            try
            {
                using var response = await _http.GetAsync(url);
                response.EnsureSuccessStatusCode();
                string json = await response.Content.ReadAsStringAsync();
                return JsonSerializer.Deserialize<ModrinthSearchResponse>(json);
            }
            catch (HttpRequestException ex)
            {
                throw new Exception(LanguageManager.GetFormatted("Modrinth.SearchFailed", ex.Message), ex);
            }
        }

        public static async Task<List<ModrinthProjectVersion>> GetVersionsAsync(
            string projectId, string mcVersion = null, string loader = null)
        {
            try
            {
                var queryParams = new Dictionary<string, string>();

                if (!string.IsNullOrEmpty(mcVersion))
                    queryParams["game_versions"] = JsonSerializer.Serialize(new[] { mcVersion });
                if (!string.IsNullOrEmpty(loader))
                    queryParams["loaders"] = JsonSerializer.Serialize(new[] { loader });

                string url = $"{BaseUrl}/project/{projectId}/version";
                if (queryParams.Count > 0)
                    url += $"?{BuildQueryString(queryParams)}";

                using var response = await _http.GetAsync(url);

                if (response.StatusCode == HttpStatusCode.NotFound)
                {
                    throw new Exception(LanguageManager.GetFormatted("Modrinth.ProjectNotFound", projectId));
                }

                response.EnsureSuccessStatusCode();
                string json = await response.Content.ReadAsStringAsync();

                if (string.IsNullOrEmpty(json) || json == "[]" || json == "null")
                {
                    return new List<ModrinthProjectVersion>();
                }

                var options = new JsonSerializerOptions
                {
                    PropertyNameCaseInsensitive = true
                };

                var versions = JsonSerializer.Deserialize<List<ModrinthProjectVersion>>(json, options);
                return versions ?? new List<ModrinthProjectVersion>();
            }
            catch (JsonException ex)
            {
                throw new Exception(LanguageManager.GetFormatted("Modrinth.ApiReadFailedRetry", ex.Message));
            }
            catch (HttpRequestException ex)
            {
                throw new Exception(LanguageManager.GetFormatted("Modrinth.NetworkError", ex.Message));
            }
        }

        public static async Task<ModrinthProjectVersion> GetVersionAsync(string versionId)
        {
            try
            {
                string url = $"{BaseUrl}/version/{versionId}";
                using var response = await _http.GetAsync(url);

                if (response.StatusCode == HttpStatusCode.NotFound)
                {
                    throw new Exception(LanguageManager.GetFormatted("Modrinth.VersionNotFound", versionId));
                }

                response.EnsureSuccessStatusCode();
                string json = await response.Content.ReadAsStringAsync();

                var options = new JsonSerializerOptions
                {
                    PropertyNameCaseInsensitive = true
                };

                return JsonSerializer.Deserialize<ModrinthProjectVersion>(json, options);
            }
            catch (JsonException ex)
            {
                throw new Exception(LanguageManager.GetFormatted("Modrinth.ApiReadFailed", ex.Message));
            }
        }
    }
}
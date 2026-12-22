namespace Nelian.Api
{
    public class ModrinthSearchHit
    {
        public string ProjectId { get; set; }
        public string Title { get; set; }
        public string Description { get; set; }
        public string Author { get; set; }
        public int Downloads { get; set; }
        public string IconUrl { get; set; }
        public List<string> Categories { get; set; }
        public List<string> Versions { get; set; }
    }
}
using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Bom
{
    public class ArtifactoryDependencyDto : Dto<int>
    {
        public int Id { get; set; }
        public string Url { get; set; }
        public string Root { get; set; }

        public List<string> Files { get; set; }

        public DateTime Timestamp { get; set; }

        public override int Identity() => Id;

        public static ArtifactoryDependencyDto Create(ArtifactoryDependency a, ArtifactoryInstance ai) =>
            new ArtifactoryDependencyDto
            {
                Id = a.Id,
                Url = ai.Url,
                Root = a.Root,
                Timestamp = a.Timestamp,
            };
    }
}

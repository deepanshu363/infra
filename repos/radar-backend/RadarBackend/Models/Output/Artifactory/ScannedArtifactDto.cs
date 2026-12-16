using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Artifactory
{
    public class ScannedArtifactDto : Dto<int>
    {
        public int Id { get; set; }
        public required string Path { get; set; }
        public required string Checksum { get; set; }

        public override int Identity() => Id;

        public static ScannedArtifactDto Create(ScannedArtifact artifact) =>
            new ScannedArtifactDto
            {
                Id = artifact.Id,
                Path = artifact.Path,
                Checksum = artifact.Checksum,
            };
    }
}

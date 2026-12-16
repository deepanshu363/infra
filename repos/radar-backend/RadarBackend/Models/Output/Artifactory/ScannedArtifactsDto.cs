using RadarBackend.Models.Local.Artifact;

namespace RadarBackend.Models.Output.Artifactory
{
    public class ScannedArtifactsDto : Dto<int>
    {
        public int ArtifactoryInstanceId { get; set; }
        public required string ArtifactoryInstanceName { get; set; }
        public required string ArtifactoryInstanceUrl { get; set; }
        public required string ArtifactoryCredentialId { get; set; }
        public required string Root { get; set; }
        public required string Url { get; set; }
        public required IEnumerable<ScannedArtifactDto> Artifacts { get; set; }

        public override int Identity() => 0;

        public static ScannedArtifactsDto Create(IEnumerable<FlatScannedArtifact> artifacts) =>
            new ScannedArtifactsDto
            {
                ArtifactoryInstanceId = artifacts.First().Instance.Id,
                ArtifactoryInstanceName = artifacts.First().Instance.Name,
                ArtifactoryInstanceUrl = artifacts.First().Instance.Url,
                ArtifactoryCredentialId = artifacts.First().Instance.CredentialId,
                Url = artifacts.First().Url,
                Root = artifacts.First().Root,
                Artifacts = artifacts.Select(a => a.Artifact).Select(ScannedArtifactDto.Create),
            };
    }
}

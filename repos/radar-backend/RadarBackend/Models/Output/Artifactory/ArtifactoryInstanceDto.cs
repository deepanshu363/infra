using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Artifactory
{
    public class ArtifactoryInstanceDto
    {
        public int Id { get; set; }
        public required string Name { get; set; }
        public required string Domain { get; set; }
        public required string Url { get; set; }
        public required string CredentialId { get; set; }
        public required string BuildUrlFormat { get; set; }
        public bool Active { get; set; }

        public static ArtifactoryInstanceDto Create(ArtifactoryInstance instance) =>
            new ArtifactoryInstanceDto
            {
                Id = instance.Id,
                Name = instance.Name,
                Domain = instance.Domain,
                Url = instance.Url,
                CredentialId = instance.CredentialId,
                BuildUrlFormat = instance.BuildUrlFormat,
                Active = instance.Active,
            };
    }
}

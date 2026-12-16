using RadarBackend.Models.Local.Build;

namespace RadarBackend.Models.Output.Build
{
    public class BuildArtifactFileshareDto
    {
        public string FullPath { get; set; }
        public string Server { get; set; }
        public string RelativePath { get; set; }

        public static BuildArtifactFileshareDto Create(FlatBuildRecord record)
        {
            if (record.ArtifactFileshare == null)
            {
                return null;
            }
            return new BuildArtifactFileshareDto
            {
                FullPath = "\\\\" + record.ArtifactFileshare.Server + "\\" + record.ArtifactFileshare.RelativePath,
                Server = record.ArtifactFileshare.Server,
                RelativePath = record.ArtifactFileshare.RelativePath,
            };
        }
    }
}

using RadarBackend.Models.Local.Build;

namespace RadarBackend.Models.Output.Build
{
    public class BuildMilestoneActionBuildDto : Dto<int>
    {
        public int BuildRecordId { get; set; }
        public required string ProductLongName { get; set; }
        public required string ProductShortName { get; set; }
        public required string ComponentLongName { get; set; }
        public required string ComponentShortName { get; set; }
        public string? Version { get; set; }
        public int Build { get; set; }
        public int? Package { get; set; }
        public string? Branch { get; set; }

        public override int Identity() => BuildRecordId;

        public static BuildMilestoneActionBuildDto? Create(FlatBuildMilestoneAction record)
        {
            if (record.BuildRecord == null)
            {
                return null;
            }
            else
            {
                return new BuildMilestoneActionBuildDto
                {
                    BuildRecordId = record.BuildRecord.BuildRecordId,
                    ProductLongName = record.Product.ProductLongName,
                    ProductShortName = record.Product.ProductShortName,
                    ComponentLongName = record.Config.LongName,
                    ComponentShortName = record.Config.ShortName,
                    Version = record.Component.ComponentVersion,
                    Build = record.BuildRecord.BuildNumber,
                    Package = record.BuildRecord.PackageNumber,
                    Branch = record.BuildRecord.Branch,
                };
            }
        }
    }
}

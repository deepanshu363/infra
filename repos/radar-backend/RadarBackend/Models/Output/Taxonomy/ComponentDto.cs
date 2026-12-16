using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Taxonomy;

namespace RadarBackend.Models.Output.Taxonomy
{
    public class ComponentDto : Dto<int>
    {
        public bool Active { get; set; }
        public int ComponentConfigId { get; set; }
        public int ComponentID { get; set; }
        public required string ComponentLongName { get; set; }
        public required string ComponentName { get; set; }
        public required string ComponentVersion { get; set; }
        public IEnumerable<ComponentConfigWhitelistingExclusions>? ComponentWhitelistingExclusions { get; set; }
        public int? NextBuildNumber { get; set; }
        public int ProductID { get; set; }

        public override int Identity() => ComponentID;

        public static ComponentDto Create(FlatComponent c) =>
            new ComponentDto
            {
                Active = c.Component.Active > 0,
                ComponentConfigId = c.Config.Id,
                ComponentID = c.Component.ComponentId,
                ComponentLongName = c.Config.LongName,
                ComponentName = c.Config.ShortName,
                ComponentVersion = c.Component.ComponentVersion,
                NextBuildNumber = c.Component.NextBuildNumber,
                ProductID = c.Config.ProductId,
                ComponentWhitelistingExclusions = c.Config.WhitelistingExclusions,
            };

        public static ComponentDto Create(FlatProduct p) =>
            new ComponentDto
            {
                Active = p.Component.Active > 0,
                ComponentConfigId = p.ComponentConfig.Id,
                ComponentID = p.Component.ComponentId,
                ComponentLongName = p.ComponentConfig.LongName,
                ComponentName = p.ComponentConfig.ShortName,
                ComponentVersion = p.Component.ComponentVersion,
                NextBuildNumber = p.Component.NextBuildNumber,
                ProductID = p.Product.ProductId,
                ComponentWhitelistingExclusions = p.ComponentConfig.WhitelistingExclusions,
            };
    }
}

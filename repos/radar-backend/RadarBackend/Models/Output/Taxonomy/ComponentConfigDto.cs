using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Taxonomy
{
    public class ComponentConfigDto : Dto<int>
    {
        public int Id { get; set; }
        public required string LongName { get; set; }
        public required string ShortName { get; set; }
        public int? WhitelistingPromotionState { get; set; }
        public bool Active { get; set; }
        public IEnumerable<string> WhitelistingExclusions { get; set; }

        public override int Identity() => Id;

        public static ComponentConfigDto Create(ComponentConfig c) =>
            new ComponentConfigDto
            {
                Id = c.Id,
                LongName = c.LongName,
                ShortName = c.ShortName,
                WhitelistingPromotionState = c.WhitelistingPromotionState,
                Active = c.Active,
                WhitelistingExclusions = c.WhitelistingExclusions.Select(x => x.Value),
            };
    }
}

using System.ComponentModel.DataAnnotations;
using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Taxonomy
{
    public class CreateComponentModel
    {
        public required int productId { get; set; }

        [Required(AllowEmptyStrings = false)]
        [MaxLength(18)]
        public required string shortName { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string longName { get; set; }
        public int? whitelistingPromotionState { get; set; }
        public required bool active { get; set; }
        public IEnumerable<string>? whitelistingExclusions { get; set; }

        public override bool Equals(object obj)
        {
            if (obj is ComponentConfig config)
                return Equals(config);
            if (obj is CreateComponentModel model)
            {
                return productId == model.productId
                    && shortName == model.shortName
                    && longName == model.longName
                    && whitelistingPromotionState == model.whitelistingPromotionState
                    && active == model.active
                    && whitelistingExclusions.SequenceEqual(model.whitelistingExclusions);
            }
            return false;
        }

        public bool Equals(ComponentConfig config)
        {
            return this.productId == config.ProductId
                && this.shortName == config.ShortName
                && this.longName == config.LongName
                && this.whitelistingPromotionState == config.WhitelistingPromotionState
                && this.active == config.Active
                && this.whitelistingExclusions.SequenceEqual(config.WhitelistingExclusions.Select(x => x.Value));
        }

        public override int GetHashCode() =>
            HashCode.Combine(productId, shortName, longName, whitelistingPromotionState, active, whitelistingExclusions);
    }
}

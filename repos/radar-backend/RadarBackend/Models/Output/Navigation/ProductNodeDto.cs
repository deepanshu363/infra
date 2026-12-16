using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Navigation
{
    public class ProductNodeDto : Dto<string>
    {
        public string shortName { get; set; }
        public string longName { get; set; }
        public bool isFavorite { get; set; }
        public IEnumerable<ComponentNodeDto> children { get; set; }

        public override string Identity() => $"{shortName}>>{longName}";

        public static ProductNodeDto Create(Product product, bool isFavorite) =>
            new ProductNodeDto
            {
                shortName = product.ProductShortName,
                longName = product.ProductLongName,
                isFavorite = isFavorite,
            };
    }
}

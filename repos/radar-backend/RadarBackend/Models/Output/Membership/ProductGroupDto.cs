using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Membership;

namespace RadarBackend.Models.Output.Membership
{
    public class ProductGroupDto : Dto<int>
    {
        public int id { get; set; }
        public string name { get; set; }
        public bool restricted { get; set; }
        public IEnumerable<string> permissions { get; set; }

        public override int Identity() => id;

        public static ProductGroupDto Create(FlatProductGroup group) =>
            new ProductGroupDto
            {
                id = group.Group.Id,
                name = group.Group.Name,
                restricted = group.Group.IsRestricted,
                permissions = group.Permissions,
            };

        public static ProductGroupDto Create(ProductGroup group) =>
            new ProductGroupDto
            {
                id = group.Id,
                name = group.Name,
                restricted = group.IsRestricted,
            };
    }
}

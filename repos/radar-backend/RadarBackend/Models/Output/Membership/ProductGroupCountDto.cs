using RadarBackend.Models.Local.Membership;

namespace RadarBackend.Models.Output.Membership
{
    public class ProductGroupCountDto : Dto<int>
    {
        public int id { get; set; }
        public string name { get; set; }
        public bool restricted { get; set; }
        public int permissions { get; set; }

        public override int Identity() => id;

        public static ProductGroupCountDto Create(FlatProductGroupCount group) =>
            new ProductGroupCountDto
            {
                id = group.Group.Id,
                name = group.Group.Name,
                restricted = group.Group.IsRestricted,
                permissions = group.Permissions,
            };
    }
}

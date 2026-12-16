using RadarBackend.Models.Local.Membership;

namespace RadarBackend.Models.Output.Membership
{
    public class GroupCountDto : Dto<int>
    {
        public int id { get; set; }
        public string name { get; set; }
        public bool restricted { get; set; }
        public int permissions { get; set; }
        public int users { get; set; }

        public override int Identity() => id;

        public static GroupCountDto Create(FlatGroupCount group) =>
            new GroupCountDto
            {
                id = group.Group.Id,
                name = group.Group.Name,
                restricted = group.Group.IsRestricted,
                permissions = group.Permissions,
                users = group.Users,
            };
    }
}

using RadarBackend.Models.Local.Membership;

namespace RadarBackend.Models.Output.Membership
{
    public class GroupDto : Dto<int>
    {
        public int id { get; set; }
        public string name { get; set; }
        public bool restricted { get; set; }
        public IEnumerable<string> permissions { get; set; }
        public IEnumerable<UserDto> users { get; set; }

        public override int Identity() => id;

        public static GroupDto Create(FlatGroup group) =>
            new GroupDto
            {
                id = group.Group.Id,
                name = group.Group.Name,
                restricted = group.Group.IsRestricted,
                permissions = group.Permissions,
                users = group.Users.Select(UserDto.Create),
            };
    }
}

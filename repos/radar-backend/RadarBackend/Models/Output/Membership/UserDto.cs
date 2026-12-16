namespace RadarBackend.Models.Output.Membership
{
    public class UserDto : Dto<int>
    {
        public int id { get; set; }
        public string name { get; set; }
        public string email { get; set; }
        public string buildSystemLogin { get; set; }
        public DateTime? lastLogin { get; set; }
        public string type { get; set; }
        public bool active { get; set; }

        public override int Identity() => id;

        public static UserDto Create(Entities.User user) =>
            new UserDto
            {
                id = user.Id,
                name = user.Username?.Trim(),
                email = user.Email?.Trim(),
                buildSystemLogin = user.BuildSystemLogin,
                lastLogin = user.LastLogin,
                type = string.IsNullOrEmpty(user.Password) ? "LDAP" : "Radar",
                active = user.Active,
            };
    }
}

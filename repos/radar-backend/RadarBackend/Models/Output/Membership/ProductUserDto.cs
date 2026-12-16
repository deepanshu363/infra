using RadarBackend.Models.Local.Membership;

namespace RadarBackend.Models.Output.Membership
{
    public class ProductUserDto : Dto<int>
    {
        public int id { get; set; }
        public string name { get; set; }
        public string email { get; set; }
        public string buildSystemLogin { get; set; }
        public string type { get; set; }
        public ProductGroupDto group { get; set; }

        public override int Identity() => id;

        public static ProductUserDto Create(FlatProductUser user) =>
            new ProductUserDto
            {
                id = user.User.Id,
                name = user.User.Username?.Trim(),
                email = user.User.Email?.Trim(),
                buildSystemLogin = user.User.BuildSystemLogin,
                type = string.IsNullOrEmpty(user.User.Password) ? "LDAP" : "Radar",
                group = ProductGroupDto.Create(user.Group),
            };
    }
}

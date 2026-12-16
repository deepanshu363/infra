namespace RadarBackend.Models.Output.User
{
    public class UserRoleDto : Dto<string>
    {
        public string Role { get; set; }

        public override string Identity() => Role;
    }
}

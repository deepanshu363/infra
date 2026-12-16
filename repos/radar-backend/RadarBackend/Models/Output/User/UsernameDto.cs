namespace RadarBackend.Models.Output.User
{
    public class UsernameDto : Dto<string>
    {
        public string Username { get; set; }

        public override string Identity() => Username;
    }
}

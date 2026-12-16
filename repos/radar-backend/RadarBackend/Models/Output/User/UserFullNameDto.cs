namespace RadarBackend.Models.Output.User
{
    public class UserFullNameDto : Dto<string>
    {
        public string Name { get; set; }

        public override string Identity() => Name;
    }
}

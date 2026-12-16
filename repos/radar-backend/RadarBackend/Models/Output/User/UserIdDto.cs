namespace RadarBackend.Models.Output.User
{
    public class UserIdDto : Dto<int>
    {
        public int UserId { get; set; }

        public override int Identity() => UserId;
    }
}

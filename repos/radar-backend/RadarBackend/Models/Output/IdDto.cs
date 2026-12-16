namespace RadarBackend.Models.Output
{
    public class IdDto : Dto<int>
    {
        public int Id { get; set; }

        public override int Identity() => Id;
    }
}

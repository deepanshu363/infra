namespace RadarBackend.Models.Output.Test
{
    public class TestRecordIdDto : Dto<int>
    {
        public int TestRecordId { get; set; }

        public override int Identity() => TestRecordId;
    }
}

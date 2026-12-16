namespace RadarBackend.Models.Output.InterOp
{
    public class InterOpTestRecordIdDto : Dto<int>
    {
        public int InterOpTestRecordId { get; set; }

        public override int Identity() => InterOpTestRecordId;
    }
}

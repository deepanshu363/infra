namespace RadarBackend.Models.Local.Provision.Messages
{
    public class OperationMessage
    {
        public required string RequestId { get; set; }
        public required int Id { get; set; }
        public required string VMName { get; set; }
    }
}

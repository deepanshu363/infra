namespace RadarBackend.Models.Local.Provision.Messages
{
    public class ReconfigureMessage : OperationMessage
    {
        public required string ProductName { get; set; }
        public required int ProductId { get; set; }
        public required string VMSize { get; set; }
        public required string Token { get; set; }
        public required string Action { get; set; }
    }
}

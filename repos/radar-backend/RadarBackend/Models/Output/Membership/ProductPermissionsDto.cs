namespace RadarBackend.Models.Output.Membership
{
    public class ProductPermissionsDto
    {
        public required string name { get; set; }
        public required IEnumerable<string> permissions { get; set; }
        public required IEnumerable<int> productIds { get; set; }
    }
}

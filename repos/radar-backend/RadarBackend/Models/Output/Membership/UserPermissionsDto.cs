namespace RadarBackend.Models.Output.Membership
{
    public class UserPermissionsDto
    {
        public bool isRoot { get; set; }
        public required IEnumerable<string> global { get; set; }
        public required IEnumerable<ProductPermissionsDto> productGroups { get; set; }
    }
}

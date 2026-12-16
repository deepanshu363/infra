namespace RadarBackend.Models.Output.Membership
{
    public class GroupCountsDto
    {
        public IEnumerable<GroupCountDto> UserGroups { get; set; }
        public IEnumerable<ProductGroupCountDto> ProductGroups { get; set; }
    }
}

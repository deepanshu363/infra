namespace RadarBackend.Models.Output.Membership
{
    public class AllPermissionsDto
    {
        public required IEnumerable<string> Permissions { get; set; }
        public required GroupCountsDto Groups { get; set; }
        public required IEnumerable<UserDto> Users { get; set; }
        public IEnumerable<ProductUserDto>? Product { get; set; }
    }
}

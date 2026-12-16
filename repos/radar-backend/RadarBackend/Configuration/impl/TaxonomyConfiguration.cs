namespace RadarBackend.Configuration.impl
{
    public class TaxonomyConfiguration : ITaxonomyConfiguration
    {
        public required string JobNameRegEx { get; set; }
        public required string Mappers { get; set; }
        public required string NamesRegEx { get; set; }
        public required string OwnersNamesRegEx { get; set; }
        public required string VersionsRegEx { get; set; }
    }
}

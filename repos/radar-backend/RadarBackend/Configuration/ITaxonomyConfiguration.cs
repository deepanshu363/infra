namespace RadarBackend.Configuration
{
    public interface ITaxonomyConfiguration
    {
        string JobNameRegEx { get; }
        string Mappers { get; }
        string NamesRegEx { get; }
        string OwnersNamesRegEx { get; }
        string VersionsRegEx { get; }
    }
}

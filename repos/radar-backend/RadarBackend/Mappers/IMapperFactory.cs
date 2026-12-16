namespace RadarBackend.Mappers
{
    public interface IMapperFactory
    {
        ITaxonomyMapper CreateInstance(string typeName);
    }
}

using RadarBackend.Models.Local.Mapper;

namespace RadarBackend.Mappers
{
    public interface ITaxonomyMapper
    {
        TaxonomyMapperModel? Map(TaxonomyMapperModel taxonomyMapperModel);
    }
}

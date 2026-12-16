using RadarBackend.Models.Local.Mapper;
using RadarBackend.Services;

namespace RadarBackend.Mappers.impl
{
    public class EcmMapper(IBuildSystemsMappingService buildSystemsMappingService) : ITaxonomyMapper
    {
        public TaxonomyMapperModel? Map(TaxonomyMapperModel taxonomyMapperModel)
        {
            var buildSystem = "ECM";
            var buildSystemsMapping = buildSystemsMappingService.GetBuildSystemsMapping(taxonomyMapperModel.Component, buildSystem);
            if (buildSystemsMapping == null)
            {
                return null;
            }
            return new TaxonomyMapperModel { Product = buildSystemsMapping.ProductName, Component = buildSystemsMapping.ComponentName };
        }
    }
}

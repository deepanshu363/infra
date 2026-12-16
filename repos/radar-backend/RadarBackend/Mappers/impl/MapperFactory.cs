namespace RadarBackend.Mappers.impl
{
    public class MapperFactory(IServiceProvider serviceProvider) : IMapperFactory
    {
        /// <summary>
        /// Creates an instance of a ITaxonomyMapper object
        /// </summary>
        /// <param name="typeName">The type to instanciate</param>
        /// <returns>An object of type ITaxonomyMapper</returns>
        public ITaxonomyMapper CreateInstance(string typeName)
        {
            var type = Type.GetType("RadarBackend.Mappers.impl." + typeName);
            if (type == null)
            {
                throw new InvalidOperationException($"Failed to load type '{typeName}' when creating a mapper.");
            }
            if (serviceProvider.GetService(type) is not ITaxonomyMapper mapper)
            {
                throw new InvalidOperationException($"Failed to load service '{typeName}' when creating a mapper.");
            }
            return mapper;
        }
    }
}

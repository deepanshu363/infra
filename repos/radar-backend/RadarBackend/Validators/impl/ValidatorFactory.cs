namespace RadarBackend.Validators.impl
{
    /// <summary>
    /// This factory allows to inject mocks in place of validators when unit testing code
    /// that instanciates validators that have their own dependencies.
    /// </summary>
    public class ValidatorFactory(IServiceProvider serviceProvider) : IValidatorFactory
    {
        public IValidator CreateValidator(string typeName)
        {
            var type = Type.GetType("RadarBackend.Validators.impl." + typeName);
            if (type == null)
            {
                throw new InvalidOperationException($"Failed to load type '{typeName}' when creating a validator.");
            }
            if (serviceProvider.GetService(type) is not IValidator validator)
            {
                throw new InvalidOperationException($"Failed to load service '{typeName}' when creating a validator.");
            }
            return validator;
        }
    }
}

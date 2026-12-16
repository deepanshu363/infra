namespace RadarBackend.Actions.impl
{
    /// <summary>
    /// This factory allows to inject mocks in place of actions when unit testing code
    /// that instanciates actions that have their own dependencies.
    /// </summary>
    public class ActionFactory(IServiceProvider serviceProvider) : IActionFactory
    {
        public IAction CreateAction(string typeName)
        {
            var type = Type.GetType("RadarBackend.Actions.impl." + typeName);
            if (type == null)
            {
                throw new InvalidOperationException($"Failed to load type '{typeName}' when creating an action.");
            }
            if (serviceProvider.GetService(type) is not IAction validator)
            {
                throw new InvalidOperationException($"Failed to load service '{typeName}' when creating an action.");
            }
            return validator;
        }
    }
}

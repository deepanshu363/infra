using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output.Navigation;

namespace RadarBackend.Services
{
    public interface IComponentService
    {
        int GetComponentID(string productName, string componentName, string componentVersion);
        int GetComponentID(string componentName, string componentVersion);
        Component getComponentByProductIdAndName(int productId, string shortName);
        Component getComponentByProductIdAndNameAndVersion(int productId, string shortName, string version);
        FlatComponent CreateNewComponent(Component component);
        IEnumerable<FlatComponent> GetComponentsByProductId(int productId);
        IEnumerable<FlatComponent> GetAllActiveComponents();
        Component getComponentById(int id);
        IEnumerable<FlatComponent> GetComponentsByName(string shortName);
        Component getComponentByNameAndVersion(string shortName, string version);
        Component UpdateComponent(Component component);
        ComponentConfig CreateNewComponentConfig(ComponentConfig component);
        ComponentConfig UpdateComponentConfig(ComponentConfig component);
        ComponentConfig getComponentConfigById(int id);
        ComponentConfig getComponentConfigByProductIdAndName(int productId, string shortName);
        IEnumerable<FlatComponent> GetComponentsByConfigId(int configId);
        IEnumerable<ComponentConfig> getComponentConfigsByProductId(int productId);
        ComponentConfig getComponentConfigByProductIdAndLongName(int productId, string longName);
        ComponentConfig? GetComponentConfig(string productName, string shortName);
        Component? GetComponent(string productName, string shortName, string version);
        IEnumerable<ProductNodeDto> GetComponentsForNavigation();
        ComponentConfig? GetConfigByComponentId(int componentId);
    }
}

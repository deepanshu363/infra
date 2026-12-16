using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Navigation;
using RadarBackend.Models.Local.Taxonomy;

namespace RadarBackend.Repositories
{
    public interface IComponentRepository
    {
        Component getComponentByProductIdAndName(int productId, string shortName);
        Component getComponentByProductIdAndNameAndVersion(int productId, string shortName, string version);
        Component getComponentByConfigIdAndVersion(int configId, string version);
        FlatComponent CreateNewComponent(Component component);
        IEnumerable<FlatComponent> GetComponentsByProductId(int productId);
        IEnumerable<FlatComponent> GetAllActiveComponents();
        Component getComponentById(int id);
        IEnumerable<FlatComponent> GetComponentsByName(string shortName);
        Component getComponentByNameAndVersion(string shortName, string version);
        Component UpdateComponent(Component component);
        ComponentConfig CreateNewComponentConfig(ComponentConfig componentConfig);
        ComponentConfig UpdateComponentConfig(ComponentConfig componentConfig);
        void UpdateComponentsByConfig(ComponentConfig componentConfig);
        ComponentConfig getComponentConfigById(int id);
        ComponentConfig getComponentConfigByProductIdAndName(int productId, string shortName);
        IEnumerable<FlatComponent> GetComponentsByConfigId(int configId);
        IEnumerable<ComponentConfig> getComponentConfigsByProductId(int productId);
        ComponentConfig getComponentConfigByProductIdAndLongName(int productId, string longName);
        Component? GetComponent(string productName, string shortName, string version);
        int GetComponentId(string productName, string shortName, string version);
        ComponentConfig? GetComponentConfig(string productName, string shortName);
        IEnumerable<FlatNavigationNode> GetComponentsForNavigation();
        ComponentConfig? GetConfigByComponentId(int id);
    }
}

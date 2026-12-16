using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Navigation;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output.Taxonomy;

namespace RadarBackend.Mocks
{
    public class ComponentMocks
    {
        public static IEnumerable<ComponentConfigDto> GetComponentConfigDtos() =>
            [GetComponentConfigDto(1601), GetComponentConfigDto(1602), GetComponentConfigDto(1603)];

        public static ComponentConfigDto GetComponentConfigDto(int id = 1601) =>
            new ComponentConfigDto
            {
                Active = true,
                Id = id,
                LongName = $"test component config long name {id}",
                ShortName = $"test component config short name {id}",
                WhitelistingPromotionState = 1,
                WhitelistingExclusions = new List<string> { "*.exe" },
            };

        public static ComponentConfig GetComponentConfig(int id = 1601, int product_id = 1501) =>
            new ComponentConfig
            {
                Active = true,
                Id = id,
                LongName = $"test component config long name {id}",
                ShortName = $"test component config short name {id}",
                ProductId = product_id,
                WhitelistingPromotionState = 1,
                WhitelistingExclusions = new List<ComponentConfigWhitelistingExclusions>
                {
                    new()
                    {
                        Id = 6301 + (id - 1601),
                        Value = "*.exe",
                        ComponentConfigId = id,
                    },
                },
            };

        public static IEnumerable<ComponentConfig> GetComponentConfigs() =>
            [GetComponentConfig(1601), GetComponentConfig(1602), GetComponentConfig(1603)];

        public static ComponentDto GetComponentDto(int id = 1701, int config_id = 1601, int product_id = 1501) =>
            new ComponentDto
            {
                Active = true,
                ComponentID = id,
                ComponentConfigId = config_id,
                ComponentLongName = $"test component config long name {config_id}",
                ComponentName = $"test component config short name {config_id}",
                ComponentVersion = $"test component version {id}",
                ComponentWhitelistingExclusions = new List<ComponentConfigWhitelistingExclusions>
                {
                    new()
                    {
                        Id = 6301,
                        Value = "*.exe",
                        ComponentConfigId = config_id,
                    },
                },
                NextBuildNumber = 1,
                ProductID = product_id,
            };

        public static Component GetComponent(int id = 1701, int config_id = 1601, int product_id = 1501, int active = 1) =>
            new Models.Entities.Component
            {
                Active = active,
                ComponentId = id,
                ComponentConfigId = config_id,
                ComponentVersion = $"test component version {id}",
                NextBuildNumber = 1,
                ProductId = product_id,
            };

        public static ComponentNameDto GetComponentNameDto(int id = 1601) =>
            new ComponentNameDto
            {
                ComponentLongName = $"test component config long name {id}",
                ComponentName = $"test component config short name {id}",
            };

        public static IEnumerable<Component> GetComponents() => [GetComponent(1701), GetComponent(1702), GetComponent(1703)];

        public static IEnumerable<FlatComponent> GetFlatComponents() =>
            [GetFlatComponent(1701), GetFlatComponent(1702), GetFlatComponent(1703)];

        public static IEnumerable<ComponentDto> GetComponentDtos() => [GetComponentDto(1701), GetComponentDto(1702), GetComponentDto(1703)];

        public static IEnumerable<ComponentNameDto> GetComponentNameDtos() =>
            [GetComponentNameDto(1601), GetComponentNameDto(1601), GetComponentNameDto(1601)];

        public static IEnumerable<FlatNavigationNode> GetNavigation() =>
            [
                new FlatNavigationNode
                {
                    Product = ProductMocks.GetProduct(),
                    Component = GetComponentConfig(),
                    Version = GetComponent(),
                    Favorite = true,
                },
                new FlatNavigationNode
                {
                    Product = ProductMocks.GetProduct(),
                    Component = GetComponentConfig(),
                    Version = GetComponent(1702),
                    Favorite = true,
                },
                new FlatNavigationNode
                {
                    Product = ProductMocks.GetProduct(1502),
                    Component = GetComponentConfig(1602, 1502),
                    Version = GetComponent(1703, 1602, 1502),
                    Favorite = false,
                },
                new FlatNavigationNode
                {
                    Product = ProductMocks.GetProduct(1502),
                    Component = GetComponentConfig(1603, 1502),
                    Version = GetComponent(1704, 1602, 1502),
                    Favorite = false,
                },
                new FlatNavigationNode
                {
                    Product = ProductMocks.GetProduct(1502),
                    Component = GetComponentConfig(1603, 1502),
                    Version = GetComponent(1705, 1602, 1502),
                    Favorite = false,
                },
                new FlatNavigationNode
                {
                    Product = ProductMocks.GetProduct(1503),
                    Component = GetComponentConfig(1604, 1503),
                    Version = null,
                    Favorite = false,
                },
                new FlatNavigationNode
                {
                    Product = ProductMocks.GetProduct(1504),
                    Component = null,
                    Version = null,
                    Favorite = false,
                },
            ];

        public static CreateComponentModel GetCreateComponentModel(int id = 1701, int product_id = 1501) =>
            new CreateComponentModel
            {
                shortName = $"test_component_short_name_{id}",
                longName = $"test_component_long_name_{id}",
                productId = product_id,
                active = true,
                whitelistingExclusions = new List<string> { "*.exe" },
            };

        public static UpdateComponentModel GetUpdateComponentModel(
            int id = 1701,
            int product_id = 1501,
            int? whitelistingPromotionState = null
        ) =>
            new UpdateComponentModel
            {
                id = id,
                shortName = $"test_component_short_name_{id}",
                longName = $"test_component_long_name_{id}",
                productId = product_id,
                whitelistingPromotionState = whitelistingPromotionState,
                active = true,
                whitelistingExclusions = new List<string> { "*.exe" },
            };

        public static UpdateComponentVersionModel GetUpdateComponentVersionModel(int id = 1701, int? nextNuildNumber = 100) =>
            new UpdateComponentVersionModel
            {
                id = id,
                NextBuildNumber = nextNuildNumber,
                active = true,
            };

        public static FlatComponent GetFlatComponent(int id = 1701) =>
            new FlatComponent { Component = GetComponent(id), Config = GetComponentConfig() };
    }
}

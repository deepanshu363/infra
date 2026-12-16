using RadarBackend.Models.Entities;
using RadarBackend.Models.Local;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output.Taxonomy;

namespace RadarBackend.Mocks
{
    public class ProductMocks
    {
        public static CreateProductModel GetCreateModel(string? short_name = null, string? long_name = null) =>
            new CreateProductModel
            {
                ShortName = short_name ?? "test product short name 1504",
                LongName = long_name ?? "test product long name 1504",
            };

        public static UpdateProductModel GetUpdateModel(
            int id = 1501,
            string? short_name = null,
            string? long_name = null,
            bool user_warned = false
        ) =>
            new UpdateProductModel
            {
                Id = id,
                ShortName = short_name ?? "test product short name 1501",
                LongName = long_name ?? "test product long name 1501",
                User_warned = user_warned,
            };

        public static MaxVMSizeData GetMockVmSizeData(int product_id = 1501, string size = "small") =>
            new MaxVMSizeData { MaxVMSize = size, ProductID = product_id };

        public static Product GetProduct(int id = 1501, int active = 1) =>
            new Product
            {
                Active = active,
                ProductId = id,
                ProductShortName = $"test product short name {id}",
                ProductLongName = $"test product long name {id}",
                CanKeepNodeOnFailure = false,
                MaxVmsize = "medium",
                CreatedOn = new DateTime(2020, 2, 2, 2, 2, 2, DateTimeKind.Utc),
                UpdatedOn = new DateTime(2020, 2, 2, 2, 2, 2, DateTimeKind.Utc),
                S3promotionState = 420,
                BusinessUnit = $"test product business unit {id}",
                BusinessGroup = $"test product business group {id}",
                CostCenter = $"test product cost center {id}",
            };

        public static IEnumerable<Product> GetProducts() => [GetProduct(1501), GetProduct(1502), GetProduct(1503, 0)];

        public static IEnumerable<FlatProduct> GetFlatProducts() =>
            [
                new FlatProduct
                {
                    Component = ComponentMocks.GetComponent(1701),
                    ComponentConfig = ComponentMocks.GetComponentConfig(),
                    Product = GetProduct(),
                    ServerStatus = "ready",
                    ServerIp = "test ip",
                },
                new FlatProduct
                {
                    Component = ComponentMocks.GetComponent(1702),
                    ComponentConfig = ComponentMocks.GetComponentConfig(),
                    Product = GetProduct(),
                    ServerStatus = "ready",
                    ServerIp = "test ip",
                },
            ];

        public static IEnumerable<ProductDto> GetProductDtos() => [GetProductDto()];

        public static ProductDto GetProductDto(int id = 1501) =>
            new ProductDto
            {
                Active = true,
                MaxVMSize = "medium",
                ProductID = 1501,
                ProductShortName = $"test product short name {id}",
                ProductLongName = $"test product long name {id}",
                S3PromotionState = 420,
                Ip = "test ip",
                ServerStatus = "ready",
                CanKeepNodeOnFailure = false,
                Components = new List<ComponentDto> { ComponentMocks.GetComponentDto(1701), ComponentMocks.GetComponentDto(1702) },
                ComponentConfigs = new List<ComponentConfigDto> { ComponentMocks.GetComponentConfigDto() },
            };

        public static FavoriteModel GetFavoriteModel(string product_name = "test product short name 1501") =>
            new FavoriteModel { IsFavorite = true, ProductName = product_name };

        public static ActiveFlagModel GetActiveFlagModel(int product_id = 1501) =>
            new ActiveFlagModel { ProductID = product_id, Active = 1 };

        public static ActionByProductIdModel GetActionByProductIdModel(int product_id = 1501) =>
            new ActionByProductIdModel { ProductId = product_id };
    }
}

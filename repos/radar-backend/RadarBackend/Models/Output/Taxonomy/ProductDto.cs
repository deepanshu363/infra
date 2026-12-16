using RadarBackend.Models.Local.Taxonomy;

namespace RadarBackend.Models.Output.Taxonomy
{
    public class ProductDto : Dto<int>
    {
        public bool Active { get; set; }
        public string MaxVMSize { get; set; }
        public int ProductID { get; set; }
        public string ProductLongName { get; set; }
        public string ProductShortName { get; set; }
        public int? S3PromotionState { get; set; }
        public string Ip { get; set; }
        public string ServerStatus { get; set; }
        public bool CanKeepNodeOnFailure { get; set; }
        public IEnumerable<ComponentDto> Components { get; set; }
        public IEnumerable<ComponentConfigDto> ComponentConfigs { get; set; }

        public override int Identity() => ProductID;

        public static ProductDto Create(FlatProduct p) =>
            new ProductDto
            {
                Active = p.Product.Active > 0,
                MaxVMSize = p.Product.MaxVmsize,
                ProductID = p.Product.ProductId,
                ProductLongName = p.Product.ProductLongName,
                ProductShortName = p.Product.ProductShortName,
                S3PromotionState = p.Product.S3promotionState,
                Ip = p.ServerIp,
                ServerStatus = p.ServerStatus,
                CanKeepNodeOnFailure = p.Product.CanKeepNodeOnFailure,
            };
    }
}

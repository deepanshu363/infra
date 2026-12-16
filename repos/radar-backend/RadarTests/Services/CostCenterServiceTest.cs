using NSubstitute;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Output.CostCenter;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class CostCenterServiceTest
    {
        private class TestBundle
        {
            public required IMembershipRepository MembershipRepository { get; set; }
            public required IProductRepository ProductRepository { get; set; }
            public required CostCenterService CostCenterService { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var membershipRepository = Dependencies.GetInstance<IMembershipRepository>();
            var productRepository = Dependencies.GetInstance<IProductRepository>();
            return new TestBundle
            {
                MembershipRepository = membershipRepository,
                ProductRepository = productRepository,
                CostCenterService = new CostCenterService(membershipRepository, productRepository),
            };
        }

        [Test]
        public void GetCostCenterByUser()
        {
            var bundle = GetBundle();
            var actual = bundle.CostCenterService.GetCostCenter("testLogin", "testProdct");
            JsonAssert.AreEqual(new CostCenterDto("test cost center 1405", "test business group 1405", "test business unit 1405"), actual);
            bundle.MembershipRepository.Received(1).GetUserByBuildSystemLogin("testLogin");
        }

        [Test]
        public void GetCostCenterByProduct()
        {
            var bundle = GetBundle();
            var actual = bundle.CostCenterService.GetCostCenter(null, "test product short name 1501");
            JsonAssert.AreEqual(
                new CostCenterDto("test product cost center 1501", "test product business group 1501", "test product business unit 1501"),
                actual
            );
            bundle.ProductRepository.Received(1).GetProductByShortName("test product short name 1501");
        }

        [Test]
        public void GetCostCenterNotFound()
        {
            var bundle = GetBundle();
            Assert.Throws<NotFoundException>(() => bundle.CostCenterService.GetCostCenter(null, "invalidProduct"));
            bundle.ProductRepository.Received(1).GetProductByShortName("invalidProduct");
        }
    }
}

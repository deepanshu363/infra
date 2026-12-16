using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Models.Output.CostCenter;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class CostCenterControllerTest
    {
        [Test]
        public void GetTest()
        {
            var costCenterService = Dependencies.GetInstance<ICostCenterService>();
            costCenterService.GetCostCenter("testLogin", "testProduct").Returns(new CostCenterDto("1111", "TestGroup", "TestUnit"));
            var costCenterController = new CostCenterController(costCenterService);
            var actual = costCenterController.Get("testProduct", "testLogin");
            JsonAssert.AreEqual(new CostCenterDto("1111", "TestGroup", "TestUnit"), actual);
            costCenterService.Received(1).GetCostCenter("testLogin", "testProduct");
        }
    }
}

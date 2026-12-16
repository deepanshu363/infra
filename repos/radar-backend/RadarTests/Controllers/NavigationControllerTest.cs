using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Models.Output.Navigation;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class NavigationControllerTest
    {
        [Test]
        public void NavigationSuccessTest()
        {
            var nodes = new List<ProductNodeDto>
            {
                new ProductNodeDto { shortName = "test short name", longName = "test long name" },
            };
            var service = Substitute.For<IComponentService>();
            service.GetComponentsForNavigation().Returns(nodes);
            var controller = new NavigationController(service);
            var actual = controller.Navigation();
            JsonAssert.AreEqual(nodes, actual);
            service.Received().GetComponentsForNavigation();
        }
    }
}

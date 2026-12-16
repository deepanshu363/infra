using RadarBackend.Controllers;
using RadarBackend.Mocks;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class GithubInstanceControllerTest
    {
        #region Unit Tests for GetAll

        [Test]
        public void GetAllTest()
        {
            var service = Dependencies.GetInstance<IGithubInstanceService>();
            var controller = new GithubInstanceController(service);
            var actual = controller.GetAll();
            JsonAssert.AreEqual(GithubMocks.GetGithubInstancesDto(), actual);
        }

        #endregion
    }
}

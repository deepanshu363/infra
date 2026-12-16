using RadarBackend.Controllers;
using RadarBackend.Security;

namespace RadarTests.Controllers
{
    [TestFixture]
    public class UserControllerTest
    {
        #region Unit Tests for GetUsername

        [Test]
        public void GetUsernameSuccessTest()
        {
            var claimHandler = Dependencies.GetInstance<IClaimHandler>();
            var controller = new UserController(claimHandler);
            var actual = controller.GetUsername();
            JsonAssert.AreEqual(new { Username = "test user name 1401" }, actual);
        }

        #endregion

        #region Unit Tests for GetId

        [Test]
        public void GetIdSuccessTest()
        {
            var claimHandler = Dependencies.GetInstance<IClaimHandler>();
            var controller = new UserController(claimHandler);
            var actual = controller.GetId();
            JsonAssert.AreEqual(new { UserId = 1401 }, actual);
        }

        #endregion
    }
}

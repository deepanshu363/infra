using RadarBackend.Controllers;
using RadarBackend.Mocks;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class QwietAIControllerTest
    {
        private class TestBundle
        {
            public required IQwietAiService Service { get; set; }
            public required QwietAiController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var qwietAiService = Dependencies.GetInstance<IQwietAiService>();
            return new TestBundle { Service = qwietAiService, Controller = new QwietAiController(qwietAiService) };
        }

        #region Scan
        [Test]
        public void TestCreateScan()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Scan(QwietAiMocks.GetQwietAiScanModel());
            JsonAssert.AreEqual(QwietAiMocks.GetScanDto(), actual);
        }

        [Test]
        public void TestGetScansSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Scans(3401);
            JsonAssert.AreEqual(QwietAiMocks.GetScanDtos(), actual);
        }

        [Test]
        public void TestGetScansNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Scans(3409); // Build Record Id 3409 does not exist
            Assert.IsEmpty(actual);
        }
        #endregion
    }
}

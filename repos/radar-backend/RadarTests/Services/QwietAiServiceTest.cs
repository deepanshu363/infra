using NSubstitute;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class QwietAiServiceTest
    {
        private class TestBundle
        {
            public required IQwietAiRepository qwietAiRepository { get; set; }
            public required IBomRepository bomRepository { get; set; }
            public required IBuildRepository buildRepository { get; set; }
            public required QwietAiService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var qwietAiRepo = Dependencies.GetInstance<IQwietAiRepository>();
            var bomRepo = Dependencies.GetInstance<IBomRepository>();
            var buildRepo = Dependencies.GetInstance<IBuildRepository>();

            return new TestBundle
            {
                qwietAiRepository = qwietAiRepo,
                bomRepository = bomRepo,
                buildRepository = buildRepo,
                Service = new QwietAiService(qwietAiRepo, bomRepo, buildRepo),
            };
        }

        #region GetScans

        [Test]
        public void TestGetScansSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetScans(3401);
            JsonAssert.AreEqual(QwietAiMocks.GetScanDtos(), actual);
            bundle.qwietAiRepository.Received().GetScans(3401);
        }

        [Test]
        public void TestGetScansNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetScans(3405);
            bundle.qwietAiRepository.Received().GetScans(3405);
            Assert.IsEmpty(actual);
        }
        #endregion

        #region CreateScan

        [Test]
        public void TestCreateScanSuccess()
        {
            var bundle = GetBundle();
            var created = bundle.Service.CreateScan(QwietAiMocks.GetQwietAiScanModel(3301, 3401, 3501));
            JsonAssert.Equals(QwietAiMocks.GetScanDto(3301), created);
            bundle.buildRepository.Received().GetBuildRecordByBuildRecordId(3401);
            bundle.bomRepository.Received().GetSourceCode(3501);
            bundle.qwietAiRepository.Received().Create(Arg.Any<QwietAiScan>());
        }

        [Test]
        public void TestCreateScanNoBuildRecord()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BuildNotFoundException>(() =>
                bundle.Service.CreateScan(QwietAiMocks.GetQwietAiScanModel(3301, 3409, 3501))
            );
            Assert.AreEqual("The build record with id '3409' was not found.", ex.Message);
            bundle.buildRepository.Received().GetBuildRecordByBuildRecordId(3409);
        }

        [Test]
        public void TestCreateScanNoSourceCode()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.CreateScan(QwietAiMocks.GetQwietAiScanModel(3301, 3401, 3509)));
            Assert.AreEqual("The source code with id '3509' was not found.", ex.Message);
            bundle.buildRepository.Received().GetBuildRecordByBuildRecordId(3401);
            bundle.bomRepository.Received().GetSourceCode(3509);
        }

        #endregion
    }
}

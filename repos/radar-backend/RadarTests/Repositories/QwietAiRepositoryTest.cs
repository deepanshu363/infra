using RadarBackend.Mocks;
using RadarBackend.Repositories.impl;

namespace RadarTests.Repositories
{
    public class QwietAiRepositoryTest
    {
        #region GetScans
        [Test]
        public void TestGetScansSuccessful()
        {
            var repo = Dependencies.GetInstance<QwietAiRepository>();
            var scans = repo.GetScans(3401);
            Assert.AreEqual(1, scans.Count());
            Assert.AreEqual("test appName 3301", scans.First().QwietAiScan.AppName);
        }

        [Test]
        public void TestGetScansNotFound()
        {
            var repo = Dependencies.GetInstance<QwietAiRepository>();
            var scans = repo.GetScans(1); //buildRecordId does not exist
            Assert.IsEmpty(scans);
        }
        #endregion

        #region GetScanCount
        [Test]
        public void TestGetScanCountSuccessful()
        {
            var repo = Dependencies.GetInstance<QwietAiRepository>();
            var count = repo.GetScanCount(3401);
            Assert.AreEqual(1, count);
        }

        [Test]
        public void TestGetScanCountNotFound()
        {
            var repo = Dependencies.GetInstance<QwietAiRepository>();
            var count = repo.GetScanCount(1);
            Assert.AreEqual(0, count);
        }
        #endregion

        #region CreateScan
        [Test]
        public void TestCreateScanSuccessfully()
        {
            var repo = Dependencies.GetInstance<QwietAiRepository>();
            var scanToCreate = QwietAiMocks.GetQwietAiScan(3304, 3401, 3501);
            var created = repo.Create(scanToCreate);
            Assert.AreEqual(scanToCreate, created);
        }

        #endregion
    }
}

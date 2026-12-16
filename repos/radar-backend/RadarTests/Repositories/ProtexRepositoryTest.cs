using RadarBackend.Repositories.impl;

namespace RadarTests.Repositories
{
    public class ProtexRepositoryTest
    {
        [Test]
        public void GetProtextResultsSuccessTest()
        {
            var repo = Dependencies.GetInstance<ProtexRepository>();
            var actual = repo.GetProtexResults(3401);
            Assert.AreEqual(2, actual.Count());
            Assert.AreEqual(4501, actual.First().Id);
        }

        [Test]
        public void GetProtextResultsNotFoundTest()
        {
            var repo = Dependencies.GetInstance<ProtexRepository>();
            var actual = repo.GetProtexResults(3405);
            Assert.AreEqual(0, actual.Count());
        }

        [Test]
        public void GetProtextResultsCountSuccessTest()
        {
            var repo = Dependencies.GetInstance<ProtexRepository>();
            var actual = repo.GetProtexResultsCount(3401);
            Assert.AreEqual(2, actual);
        }

        [Test]
        public void GetProtextResultsCountNotFoundTest()
        {
            var repo = Dependencies.GetInstance<ProtexRepository>();
            var actual = repo.GetProtexResultsCount(3405);
            Assert.AreEqual(0, actual);
        }
    }
}

using RadarBackend.Mocks;
using RadarBackend.Repositories.impl;

namespace RadarTests.Repositories
{
    public class ArtifactsRepositoryTest
    {
        #region GetArtifacts
        [Test]
        public void GetArtifactsSuccessTest()
        {
            var repo = Dependencies.GetInstance<ArtifactsRepository>();
            var actual = repo.Get(3401)!;
            Assert.AreEqual(3401, actual.First().Artifact.BuildRecordId);
        }
        #endregion

        #region SetArtifacts
        [Test]
        public void SetArtifactsSuccessTest()
        {
            var repo = Dependencies.GetInstance<ArtifactsRepository>();
            var models = ArtifactMocks.GetArtifactsModel();
            Assert.DoesNotThrow(() => repo.Set(models));
        }
        #endregion
    }
}

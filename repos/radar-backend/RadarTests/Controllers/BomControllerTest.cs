using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Local.Github;
using RadarBackend.Models.Output.Bom;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class BomControllerTest
    {
        private class TestBundle
        {
            public required IArtifactoryInstanceService ArtifactoryInstanceService { get; set; }
            public required IBomService BomService { get; set; }
            public required IGithubInstanceService GithubInstanceService { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required BomController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var artifactoryInstanceService = Dependencies.GetInstance<IArtifactoryInstanceService>();
            var bomService = Dependencies.GetInstance<IBomService>();
            var githubInstanceService = Dependencies.GetInstance<IGithubInstanceService>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                ArtifactoryInstanceService = artifactoryInstanceService,
                BomService = bomService,
                GithubInstanceService = githubInstanceService,
                TimeProvider = timeProvider,
                Controller = new BomController(artifactoryInstanceService, bomService, githubInstanceService, timeProvider),
            };
        }

        #region Unit Tests for BOM [POST]

        [Test]
        public void BomAlreadyExistsTest()
        {
            var bundle = GetBundle();
            var model = BomMocks.GetBomModel();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.Bom(model));
            Assert.AreEqual("A BOM record already exists for this build.", ex.Message);
        }

        [Test]
        public void BomCreatedSuccessfullyTest()
        {
            var bundle = GetBundle();
            var model = BomMocks.GetBomModel(0);
            Assert.DoesNotThrow(() => bundle.Controller.Bom(model));
        }

        #endregion

        #region Unit Tests for SymbolTransaction [POST]

        [Test]
        public void SymbolTransactionTest()
        {
            var bundle = GetBundle();
            bundle.Controller.SymbolTransaction(BomMocks.GetSymbolTransactionModel(3402));
            bundle.BomService.Received().CreateSymbolTransaction(Arg.Is<SymbolTransaction>(t => t.TransactionId == "0000000926"));
        }

        [Test]
        public void SymbolTransactionBomNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomNotFoundException>(() => bundle.Controller.SymbolTransaction(BomMocks.GetSymbolTransactionModel(0)));
            Assert.AreEqual("BOM record not found for the build with id '0'.", ex.Message);
        }

        [Test]
        public void SymbolTransactionBomIsLocked()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomIsLockedException>(() => bundle.Controller.SymbolTransaction(BomMocks.GetSymbolTransactionModel()));
            Assert.AreEqual("The BOM is locked for the build with id '3401'.", ex.Message);
        }

        #endregion

        #region Unit Test for EcmMockMasterRecord [POST]

        [Test]
        public void GetEcmMockMasterRecordTest()
        {
            var bundle = GetBundle();
            var model = BomMocks.GetEcmMockMasterRecord(3402);
            Assert.DoesNotThrow(() => bundle.Controller.EcmMockMasterRecord(model));
        }

        [Test]
        public void GetEcmMockMasterRecordNotFound()
        {
            var bundle = GetBundle();
            var model = BomMocks.GetEcmMockMasterRecord(0);
            var ex = Assert.Throws<BomNotFoundException>(() => bundle.Controller.EcmMockMasterRecord(model));
            Assert.AreEqual("BOM record not found for the build with id '0'.", ex.Message);
        }

        [Test]
        public void GetEcmMockMasterRecordBomsLocked()
        {
            var bundle = GetBundle();
            var model = BomMocks.GetEcmMockMasterRecord();
            var ex = Assert.Throws<BomIsLockedException>(() => bundle.Controller.EcmMockMasterRecord(model));
            Assert.AreEqual("The BOM is locked for the build with id '3401'.", ex.Message);
        }

        #endregion

        #region Unit Tests for EcmMockMasterRecord [GET]

        [Test]
        public void EcmMockMasterRecordBomNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomNotFoundException>(() => bundle.Controller.EcmMockMasterRecord(0));
            Assert.AreEqual("BOM record not found for the build with id '0'.", ex.Message);
        }

        [Test]
        public void EcmMockMasterRecordTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.EcmMockMasterRecord(3401);
            JsonAssert.AreEqual(new List<int> { 8001, 8002, 8003 }, actual.Result);
        }

        #endregion

        #region Unit Tests for CodeExport [POST]

        [Test]
        public void CodeExportBomNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomNotFoundException>(() => bundle.Controller.CodeExport(BomMocks.GetCodeExportModel(0)));
            Assert.AreEqual("BOM record not found for the build with id '0'.", ex.Message);
        }

        [Test]
        public void CodeExportBomIsLocked()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomIsLockedException>(() => bundle.Controller.CodeExport(BomMocks.GetCodeExportModel()));
            Assert.AreEqual("The BOM is locked for the build with id '3401'.", ex.Message);
        }

        [Test]
        public void CodeExportTest()
        {
            var bundle = GetBundle();
            bundle
                .BomService.SplitScmUrl(Arg.Any<string>())
                .Returns(
                    new ParsedGithubUrl
                    {
                        Protocol = "https://",
                        Server = "github.trellix.com",
                        Path = "/a/b",
                        GithubInstanceId = 1101,
                    }
                );
            bundle.Controller.CodeExport(BomMocks.GetCodeExportModel(3402));
            bundle.BomService.Received().CreateCodeExportRecord(Arg.Is<CodeExport>(e => e.BomId == 5102));
        }

        [Test]
        public void CodeExportLfsParametersNotCorrectTest()
        {
            var bundle = GetBundle();
            var model = BomMocks.GetCodeExportModel(3402);
            model.LfsRepository = "Set";
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.CodeExport(model));
            Assert.AreEqual("LfsArtifactoryInstance must be included when LfsRepository is not null.", ex.Message);
        }

        [Test]
        public void CodeExportArtifactoryInstanceNotFoundTest()
        {
            var bundle = GetBundle();
            var model = BomMocks.GetCodeExportModel(3402);
            model.LfsRepository = "Set";
            model.LfsArtifactoryInstance = "invalid";
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.CodeExport(model));
            Assert.AreEqual("The artifactory instance with name 'invalid' was not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for EcmDependency [POST]

        [Test]
        public void EcmDependencyBomNotFound()
        {
            var bundle = GetBundle();
            bundle.BomService.DoesBomExist(123).Returns(false);
            var ex = Assert.Throws<BomNotFoundException>(() => bundle.Controller.EcmDependency(BomMocks.GetEcmDependencyModel(0)));
            Assert.AreEqual("BOM record not found for the build with id '0'.", ex.Message);
        }

        [Test]
        public void EcmDependencyBomIsLocked()
        {
            var bundle = GetBundle();
            bundle.BomService.DoesBomExist(123).Returns(true);
            bundle.BomService.IsBomLocked(123).Returns(true);
            var ex = Assert.Throws<BomIsLockedException>(() => bundle.Controller.EcmDependency(BomMocks.GetEcmDependencyModel()));
            Assert.AreEqual("The BOM is locked for the build with id '3401'.", ex.Message);
        }

        [Test]
        public void EcmDependencyUpdateTest()
        {
            var bundle = GetBundle();
            bundle.Controller.EcmDependency(BomMocks.GetEcmDependencyModel(3402));
            bundle.BomService.Received().CreateEcmDependencyRecord(Arg.Is<EcmDependency>(d => d.BomId == 5102));
        }

        #endregion

        #region Unit Tests for OrbitDependency [POST]

        [Test]
        public void OrbitDependencyBomNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomNotFoundException>(() => bundle.Controller.OrbitDependency(BomMocks.GetOrbitDependencyModel(0)));
            Assert.AreEqual("BOM record not found for the build with id '0'.", ex.Message);
        }

        [Test]
        public void OrbitDependencyBomIsLocked()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomIsLockedException>(() => bundle.Controller.OrbitDependency(BomMocks.GetOrbitDependencyModel()));
            Assert.AreEqual("The BOM is locked for the build with id '3401'.", ex.Message);
        }

        [Test]
        public void OrbitDependencyUpdateTest()
        {
            var bundle = GetBundle();
            bundle.Controller.OrbitDependency(BomMocks.GetOrbitDependencyModel(3402));
            bundle
                .BomService.Received()
                .CreateOrbitDependencyRecord(Arg.Is<OrbitDependency>(d => d.BuildRecordId == 3402 && d.DependencyBuildRecordId == 3403));
        }

        #endregion

        #region Unit Tests for LockBom [POST]

        [Test]
        public void LockBomBomNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomNotFoundException>(() => bundle.Controller.LockBom(new LockBomModel { BuildRecordId = 0 }));
            Assert.AreEqual("BOM record not found for the build with id '0'.", ex.Message);
        }

        [Test]
        public void LockBomBomAlreadyLockedTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomIsLockedException>(() => bundle.Controller.LockBom(new LockBomModel { BuildRecordId = 3401 }));
            Assert.AreEqual("The BOM is locked for the build with id '3401'.", ex.Message);
        }

        [Test]
        public void LockBomSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.LockBom(new LockBomModel { BuildRecordId = 3402 });
            bundle.BomService.Received().LockBom(5102);
        }

        #endregion

        #region Unit Tests for Bom [GET]

        [Test]
        public void BomSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Bom(3401);
            JsonAssert.AreEqual(BomMocks.GetBomDto(), actual);
        }

        [Test]
        public void BomNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomNotFoundException>(() => bundle.Controller.Bom(0));
            Assert.AreEqual("BOM record not found for the build with id '0'.", ex.Message);
        }

        #endregion

        #region Unit Tests for ExternalBom [GET]

        [Test]
        public void ExternalBomSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ExternalBom(3401);
            JsonAssert.AreEqual(BomMocks.GetExternalBomDto(), actual);
        }

        [Test]
        public void ExternalBomNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomNotFoundException>(() => bundle.Controller.ExternalBom(0));
            Assert.AreEqual("BOM record not found for the build with id '0'.", ex.Message);
        }

        #endregion

        #region Unit Tests for BuildDependencyGraph [GET]

        [Test]
        public void BuildDependencyGraphTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.BuildDependencyGraph(3401);
            JsonAssert.AreEqual(GraphMocks.GetGraph(), actual);
        }

        #endregion

        #region Unit Tests for BuildDependencyTable [GET]

        [Test]
        public void BuildDependencyTableTest()
        {
            var bundle = GetBundle();
            var table = new AllBuildDependenciesDto
            {
                ArtifactoryDependencies = new List<ArtifactoryDependencyDto>(),
                EcmDependencies = new List<EcmDependencyDto>(),
                GitCheckouts = new List<GitCheckoutDto>(),
                OrbitDependencies = new List<OrbitDependencyDto>(),
                UpstreamOrbitDependencies = new List<OrbitDependencyDto>(),
            };
            bundle.BomService.GetBuildDependencies(3401).Returns(table);
            var actual = bundle.Controller.BuildDependencyTable(3401);
            JsonAssert.AreEqual(table, actual);
        }

        #endregion

        #region Unit Tests for ArtifactoryDependency [POST]

        [Test]
        public void ArtifactoryDependencyBomNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BomNotFoundException>(() =>
                bundle.Controller.ArtifactoryDependency(BomMocks.GetArtifactoryDependencyModel(0))
            );
            Assert.AreEqual("BOM record not found for the build with id '0'.", ex.Message);
        }

        [Test]
        public void ArtifactoryDependencySuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.ArtifactoryDependency(BomMocks.GetArtifactoryDependencyModel(3402));
            bundle
                .BomService.Received()
                .CreateArtifactoryDependencyRecord(Arg.Is<ArtifactoryDependency>(d => d.BomId == 5102 && d.ArtifactoryInstanceId == 1001));
        }

        [Test]
        public void ArtifactoryDependencyInstanceNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.ArtifactoryDependency(BomMocks.GetArtifactoryDependencyModel(3401, "invalid"))
            );
            Assert.AreEqual("The artifactory instance with name 'invalid' was not found.", ex.Message);
        }
        #endregion

        #region Unit Tests for ArtifactoryDependencies [GET]

        [Test]
        public void ArtifactoryDependenciesSuccessTest()
        {
            var bundle = GetBundle();
            bundle.BomService.GetArtifactoryDependenciesByBuildId(3401).Returns(BomMocks.GetGroupedArtifactoryDependencies());
            var actual = bundle.Controller.ArtifactoryDependencies(3401);
            JsonAssert.AreEqual(BomMocks.GetGroupedArtifactoryDependencies(), actual);
        }

        #endregion
    }
}

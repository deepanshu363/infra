using NSubstitute;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Local.Github;
using RadarBackend.Models.Output.Bom;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class BomServiceTest
    {
        private class TestBundle
        {
            public required IApiUtils ApiUtils { get; set; }
            public required IBomRepository BomRepository { get; set; }
            public required IBuildRepository BuildRepository { get; set; }
            public required IRadarConfiguration RadarConfiguration { get; set; }
            public required IGithubInstanceRepository GithubInstanceRepository { get; set; }
            public required IGraphHelper GraphHelper { get; set; }
            public required IProductRepository ProductRepository { get; set; }
            public required BomService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var apiUtils = Dependencies.GetInstance<IApiUtils>();
            var bomRepository = Dependencies.GetInstance<IBomRepository>();
            var buildRepository = Dependencies.GetInstance<IBuildRepository>();
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var githubInstanceRepository = Dependencies.GetInstance<IGithubInstanceRepository>();
            var graphHelper = Dependencies.GetInstance<IGraphHelper>();
            var productRepository = Dependencies.GetInstance<IProductRepository>();
            var ecmConfiguration = Dependencies.GetInstance<IEcmConfiguration>();
            return new TestBundle
            {
                ApiUtils = apiUtils,
                BomRepository = bomRepository,
                BuildRepository = buildRepository,
                RadarConfiguration = radarConfiguration,
                GithubInstanceRepository = githubInstanceRepository,
                GraphHelper = graphHelper,
                ProductRepository = productRepository,
                Service = new BomService(
                    apiUtils,
                    bomRepository,
                    buildRepository,
                    githubInstanceRepository,
                    graphHelper,
                    productRepository,
                    radarConfiguration,
                    ecmConfiguration
                ),
            };
        }

        #region Unit Tests for GetBom

        [Test]
        public void BomNotFoundTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBom(0);
            Assert.IsNull(actual);
        }

        [Test]
        public void BomSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBom(3401);
            JsonAssert.AreEqual(BomMocks.GetBomDto(), actual);
        }
        #endregion

        #region Unit Tests for GetExternalBom

        [Test]
        public void ExternalBomNotFoundTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetExternalBom(0);
            Assert.IsNull(actual);
        }

        [Test]
        public void ExternalBomSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetExternalBom(3401);
            JsonAssert.AreEqual(BomMocks.GetExternalBomDto(), actual);
        }

        #endregion

        #region Unit Tests for CreateSymbolTransaction

        [Test]
        public void CreateSymbolTransactionTest()
        {
            var bundle = GetBundle();
            var symbols = new SymbolTransaction { TransactionId = "0000000926" };
            bundle.Service.CreateSymbolTransaction(symbols);
            bundle.BomRepository.Received().CreateSymbolTransaction(Arg.Is<SymbolTransaction>(t => t.TransactionId == "0000000926"));
        }

        #endregion

        #region Unit Tests for DoesBomExist

        [Test]
        public void DoesBomExistSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.DoesBomExist(3401);
            Assert.IsTrue(actual);
        }

        #endregion

        #region Unit Tests for IsBomLocked


        [Test]
        public void IsBomLockedSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.IsBomLocked(3401);
            Assert.IsTrue(actual);
        }

        #endregion

        #region Unit Tests for LookupBomId

        [Test]
        public void LookupBomIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.LookupBomId(3401);
            Assert.AreEqual(5101, actual);
        }

        #endregion

        #region Unit Tests for GetOrbitDependenciesByBuildId

        [Test]
        public void GetOrbitDependenciesByBuildIdSuccessTest()
        {
            var bundle = GetBundle();
            bundle
                .BomRepository.GetFlatOrbitDependenciesByBuildId(Arg.Any<int>(), Arg.Any<bool>())
                .Returns(BomMocks.GetFlatOrbitDependencies());
            var actual = bundle.Service.GetOrbitDependenciesByBuildId(1, false);
            JsonAssert.AreEqual(BomMocks.GetOrbitDependencyDtos(), actual);
        }
        #endregion

        #region Unit Tests for GetEcmDependenciesByBuildId

        [Test]
        public void GetEcmDependencyByBuildIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetEcmDependenciesByBuildId(3401);
            JsonAssert.AreEqual(BomMocks.GetEcmDependencyDtoResultList(), actual);
        }

        #endregion

        #region Unit Tests for CreateBOM

        [Test]
        public void CreateBomSuccessTest()
        {
            var bundle = GetBundle();
            var bom = BomMocks.GetBom();
            bundle.Service.CreateBom(bom);
            bundle.BomRepository.Received().CreateBom(bom);
        }

        #endregion

        #region Unit Tests for GetBomByBuildId

        [Test]
        public void GetBomByBuildIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBomByBuildId(3401);
            JsonAssert.AreEqual(BomMocks.GetBom(), actual);
        }

        #endregion

        #region Unit Tests for UpdateEcmMockMasterRecordId

        [Test]
        public void UpdateEcmMockMasterRecordIdSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateEcmMockMasterRecordId(3401, 8001);
            bundle.BomRepository.Received().UpdateEcmMockMasterRecordId(3401, 8001);
        }

        #endregion

        #region Unit Tests for CreateCodeExportRecord

        [Test]
        public void CreateCodeExportRecordSuccessTest()
        {
            var bundle = GetBundle();
            var export = new CodeExport { BomId = 5101 };
            bundle.Service.CreateCodeExportRecord(export);
            bundle.BomRepository.Received().CreateCodeExportRecord(export);
        }

        #endregion

        #region Unit Tests for CreateEcmDependencyRecord

        [Test]
        public void CreateEcmDependencyRecordSuccessTest()
        {
            var bundle = GetBundle();
            var dependency = new EcmDependency { BomId = 5101 };
            bundle.Service.CreateEcmDependencyRecord(dependency);
            bundle.BomRepository.Received().CreateEcmDependencyRecord(dependency);
        }

        #endregion

        #region Unit Tests for CreateOrbitDependencyRecord

        [Test]
        public void CreateOrbitDependencyRecordSuccessTest()
        {
            var bundle = GetBundle();
            var dependency = new OrbitDependency { BuildRecordId = 3401 };
            bundle.Service.CreateOrbitDependencyRecord(dependency);
            bundle.BomRepository.Received().CreateOrbitDependencyRecord(dependency);
        }

        #endregion

        #region Unit Tests for LockBom

        [Test]
        public void LockBomSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Service.LockBom(5101);
            bundle.BomRepository.Received().LockBom(5101);
        }

        #endregion

        #region Unit Tests for GetUntaggedGitCodeExports

        [Test]
        public void GetUntaggedGitCodeExportsSuccess()
        {
            var bundle = GetBundle();
            var exports = new List<CodeExport> { new CodeExport { CodeExportId = 8401 } };
            bundle.BomRepository.GetGitCodeExports(3401).Returns(exports);
            var actual = bundle.Service.GetGitCodeExports(3401);
            JsonAssert.AreEqual(exports, actual);
        }

        #endregion

        #region Unit Tests for TagGitCodeExport

        [Test]
        public void TagGitCodeExportSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.TagGitCodeExport(
                new FlatCodeExport
                {
                    CodeExport = new CodeExport(),
                    SourceCode = SourceCodeMocks.GetSourceCode(3502),
                    ArtifactoryInstance = ArtifactMocks.GetArtifactoryInstance(),
                    GithubInstance = GithubMocks.GetInstance(),
                    QwietAiScans = QwietAiMocks.GetQwietAiScans(),
                },
                "test tag name"
            );
            Assert.IsEmpty(actual);
            bundle
                .ApiUtils.Received()
                .TagGithubRepository("test_path_3502", Arg.Any<string>(), "test tag name", "test_commit_3502", Arg.Any<GithubInstance>());
        }

        [Test]
        public void TagGitCodeExportAlreadyExistsSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.TagGitCodeExport(
                new FlatCodeExport
                {
                    CodeExport = new CodeExport(),
                    SourceCode = SourceCodeMocks.GetSourceCode(3503),
                    ArtifactoryInstance = ArtifactMocks.GetArtifactoryInstance(),
                    GithubInstance = GithubMocks.GetInstance(),
                    QwietAiScans = QwietAiMocks.GetQwietAiScans(),
                },
                "test tag name"
            );
            Assert.IsEmpty(actual);
            bundle
                .ApiUtils.DidNotReceive()
                .TagGithubRepository(Arg.Any<string>(), Arg.Any<string>(), Arg.Any<string>(), Arg.Any<string>(), Arg.Any<GithubInstance>());
        }

        [Test]
        public void TagGitCodeExportExistsDifferentCommitTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.TagGitCodeExport(
                new FlatCodeExport
                {
                    CodeExport = new CodeExport(),
                    SourceCode = SourceCodeMocks.GetSourceCode(),
                    ArtifactoryInstance = ArtifactMocks.GetArtifactoryInstance(),
                    GithubInstance = GithubMocks.GetInstance(),
                    QwietAiScans = QwietAiMocks.GetQwietAiScans(),
                },
                "test tag name"
            );
            Assert.AreEqual(
                "The given tag name 'test tag name' is already applied to a different commit '12345678' for 'test_path_3501'.",
                actual
            );
        }
        #endregion

        #region Unit Tests for CreateArtifactoryDependencyRecord

        [Test]
        public void CreateArtifactoryDependencyRecordTest()
        {
            var bundle = GetBundle();
            var dependency = new ArtifactoryDependency { BomId = 5101 };
            bundle.Service.CreateArtifactoryDependencyRecord(dependency);
            bundle.BomRepository.Received().CreateArtifactoryDependencyRecord(dependency);
        }

        #endregion

        #region Unit Tests for getArtifactoryDependencies

        [Test]
        public void GetArtifactoryDependenciesByBuildIdTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetArtifactoryDependenciesByBuildId(3401);
            JsonAssert.AreEqual(BomMocks.GetGroupedArtifactoryDependencies(), actual);
        }

        #endregion

        #region Unit Tests for GetBuildDependenciesTest

        [Test]
        public void GetBuildDependenciesTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildDependencies(3401);
            var expected = new AllBuildDependenciesDto
            {
                ArtifactoryDependencies = BomMocks.GetGroupedArtifactoryDependencies(),
                OrbitDependencies = BomMocks.GetOrbitDependencyDtos(),
                UpstreamOrbitDependencies = BomMocks.GetOrbitDependencyDtos(),
                EcmDependencies = BomMocks.GetEcmDependencyDtoResultList(),
                GitCheckouts = BomMocks.GetGitCheckoutsDtoResultList(),
            };
            JsonAssert.AreEqual(expected, actual);
        }

        #endregion

        #region Unit Tests for SplitScmUrl

        [Test]
        public void SplitScmUrlHttpsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.SplitScmUrl("https://1101.example.com/a/b.git");
            var expected = new ParsedGithubUrl
            {
                Protocol = "https://",
                Server = "1101.example.com",
                Path = "a/b",
                GithubInstanceId = 1101,
            };
            JsonAssert.AreEqual(expected, actual);
            var actualShared = bundle.Service.SplitScmUrl("https://1102.example.com/a/b.git");
            var expectedShared = new ParsedGithubUrl
            {
                Protocol = "https://",
                Server = "1102.example.com",
                Path = "a/b",
                GithubInstanceId = 1102,
            };
            JsonAssert.AreEqual(expectedShared, actualShared);
        }

        [Test]
        public void SplitScmUrlSshSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.SplitScmUrl("ssh://git@1101.example.com/a/b.git");
            var expected = new ParsedGithubUrl
            {
                Protocol = "ssh://",
                Server = "1101.example.com",
                Path = "a/b",
                GithubInstanceId = 1101,
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void SplitScmUrlSshOverHttpsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.SplitScmUrl("ssh://git@1102.example.com:443/trellix-shared/jcmcore.git");
            var expected = new ParsedGithubUrl
            {
                Protocol = "ssh://",
                Server = "1102.example.com",
                Path = "trellix-shared/jcmcore",
                GithubInstanceId = 1102,
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void SplitScmUrlGitSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.SplitScmUrl("git@1101.example.com:a/b.git");
            var expected = new ParsedGithubUrl
            {
                Protocol = "ssh://",
                Server = "1101.example.com",
                Path = "a/b",
                GithubInstanceId = 1101,
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void SplitScmUrlFailedNoProtocolTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<UriFormatException>(() =>
            {
                bundle.Service.SplitScmUrl("1101.example.com/a/b.git");
            });
            Assert.AreEqual("Invalid URI: The format of the URI could not be determined.", ex.Message);
        }

        [Test]
        public void SplitScmUrlFailedInvalidProtocolTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
            {
                bundle.Service.SplitScmUrl("ftp://1101.example.com/a/b.git");
            });
            Assert.AreEqual("Failed to parse SCM url 'ftp://1101.example.com/a/b.git', invalid protocol 'ftp'.", ex.Message);
        }

        [Test]
        public void SplitScmUrlNullUrlTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
            {
                bundle.Service.SplitScmUrl(null);
            });
            Assert.AreEqual("URL cannot be null.", ex.Message);
        }

        [Test]
        public void SplitScmUrlNullInstancesTest()
        {
            var bundle = GetBundle();
            bundle.GithubInstanceRepository.GetAll().Returns((IEnumerable<GithubInstance>)null);
            var ex = Assert.Throws<BadRequestException>(() =>
            {
                bundle.Service.SplitScmUrl("https://1101.example.com/a/b.git");
            });
            Assert.AreEqual("Instances cannot be null.", ex.Message);
        }

        [Test]
        public void SplitScmUrlFailedToParseRepoTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
            {
                bundle.Service.SplitScmUrl("https://1101.example.com/a/");
            });
            Assert.AreEqual("Failed to parse repository path from SCM url 'https://1101.example.com/a/'.", ex.Message);
        }

        [Test]
        public void SplitScmUrlInvalidHostnameTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
            {
                bundle.Service.SplitScmUrl("https://invalid.com/a/b.git");
            });
            Assert.AreEqual("Failed to validate hostname for SCM Url 'https://invalid.com/a/b.git'.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetDependencyGraph

        [Test]
        public void GetDependencyGraphTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetDependencyGraph(3401, 10);
            JsonAssert.AreEqual(GraphMocks.GetGraph(), actual);
        }

        [Test]
        public void GetDependencyGraphLimitedDepthTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetDependencyGraph(3401, 11);
            JsonAssert.AreEqual(GraphMocks.GetGraph(), actual);
        }

        #endregion
    }
}

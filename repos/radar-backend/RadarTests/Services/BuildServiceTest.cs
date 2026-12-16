using System.Linq.Expressions;
using Microsoft.Extensions.Logging;
using NSubstitute;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output.Build;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class BuildServiceTest
    {
        private class TestBundle
        {
            public required IBackendHelper BackendHelper { get; set; }
            public required IBomRepository BomRepository { get; set; }
            public required IBuildRepository BuildRepository { get; set; }
            public required ICodeCoverageRepository CodeCoverageRepository { get; set; }
            public required IComponentRepository ComponentRepository { get; set; }
            public required IRadarConfiguration RadarConfiguration { get; set; }
            public required ICoverityRepository CoverityRepository { get; set; }
            public required IEcmApiHelper EcmApiHelper { get; set; }
            public required IInterOpRepository InterOpRepository { get; set; }
            public required ILogger<BuildService> Logger { get; set; }
            public required IProductRepository ProductRepository { get; set; }
            public required IProvisioningRepository ProvisioningRepository { get; set; }
            public required IProtexRepository ProtexRepository { get; set; }
            public required ISystemRepository SystemRepository { get; set; }
            public required ITableTools<
                VHighLevelBuildReportsForComponent,
                MappedHighLevelBuildReportsForComponent
            > TableTools { get; set; }
            public required ITestRepository TestRepository { get; set; }
            public required IVerDirRepository VerDirRepository { get; set; }
            public required IQwietAiRepository QwietAiRepository { get; set; }
            public required BuildService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var backendHelper = Dependencies.GetInstance<IBackendHelper>();
            var bomRepository = Dependencies.GetInstance<IBomRepository>();
            var buildRepository = Dependencies.GetInstance<IBuildRepository>();
            var codeCoverageRepository = Dependencies.GetInstance<ICodeCoverageRepository>();
            var componentRepository = Dependencies.GetInstance<IComponentRepository>();
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var coverityRepository = Dependencies.GetInstance<ICoverityRepository>();
            var ecmApiHelper = Dependencies.GetInstance<IEcmApiHelper>();
            var interOpRepository = Dependencies.GetInstance<IInterOpRepository>();
            var logger = Dependencies.GetInstance<ILogger<BuildService>>();
            var productRepository = Dependencies.GetInstance<IProductRepository>();
            var provisioningRepository = Dependencies.GetInstance<IProvisioningRepository>();
            var protexRepository = Dependencies.GetInstance<IProtexRepository>();
            var systemRepository = Dependencies.GetInstance<ISystemRepository>();
            var tableTools = Dependencies.GetInstance<
                ITableTools<VHighLevelBuildReportsForComponent, MappedHighLevelBuildReportsForComponent>
            >();
            var testRepository = Dependencies.GetInstance<ITestRepository>();
            var verDirRepository = Dependencies.GetInstance<IVerDirRepository>();
            var qwietAiRepository = Dependencies.GetInstance<IQwietAiRepository>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                BackendHelper = backendHelper,
                BomRepository = bomRepository,
                BuildRepository = buildRepository,
                CodeCoverageRepository = codeCoverageRepository,
                ComponentRepository = componentRepository,
                RadarConfiguration = radarConfiguration,
                CoverityRepository = coverityRepository,
                EcmApiHelper = ecmApiHelper,
                InterOpRepository = interOpRepository,
                Logger = logger,
                ProductRepository = productRepository,
                ProvisioningRepository = provisioningRepository,
                ProtexRepository = protexRepository,
                SystemRepository = systemRepository,
                TableTools = tableTools,
                TestRepository = testRepository,
                VerDirRepository = verDirRepository,
                QwietAiRepository = qwietAiRepository,
                Service = new BuildService(
                    backendHelper,
                    bomRepository,
                    buildRepository,
                    codeCoverageRepository,
                    componentRepository,
                    coverityRepository,
                    ecmApiHelper,
                    interOpRepository,
                    logger,
                    productRepository,
                    provisioningRepository,
                    protexRepository,
                    radarConfiguration,
                    systemRepository,
                    tableTools,
                    testRepository,
                    verDirRepository,
                    qwietAiRepository,
                    timeProvider
                ),
            };
        }

        #region Unit Tests for AssertBuildRecordExists

        [Test]
        public void AssertBuildRecordNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BuildNotFoundException>(() => bundle.Service.AssertBuildRecordExists(0));
            Assert.AreEqual("The build record with id '0' was not found.", ex.Message);
        }

        [Test]
        public void AssertBuildRecordExists()
        {
            var bundle = GetBundle();
            bundle.Service.AssertBuildRecordExists(3401);
            bundle.BuildRepository.Received().GetBuildRecordByBuildRecordId(3401);
        }

        #endregion

        #region Unit Tests for UpdateBuildStep

        [Test]
        public void UpdateBuildStepCreateTest()
        {
            var bundle = GetBundle();
            var model = BuildMocks.GetStepModel(3402);
            bundle.Service.UpdateBuildStep(model);
            bundle.BuildRepository.Received().CreateBuildStep(model);
        }

        [Test]
        public void UpdateBuildStepUpdateTest()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateBuildStep(BuildMocks.GetStepModel());
            bundle.BuildRepository.Received().UpdateBuildStep(5901, "test step result 3401");
        }

        #endregion

        #region Unit Tests for AddNewBuildRecord

        [Test]
        public void AddNewBuildRecordProductNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.AddNewBuildRecord(BuildMocks.GetModel("invalid"), true, true));
            Assert.AreEqual("The product with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void AddNewBuildRecordComponentNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Service.AddNewBuildRecord(BuildMocks.GetModel("test product short name 1501", "invalid"), true, true)
            );
            Assert.AreEqual("The component with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void AddNewBuildRecordSuccessTest()
        {
            var bundle = GetBundle();
            var data = BuildMocks.GetModel();
            var actual = bundle.Service.AddNewBuildRecord(data, true, true);
            Assert.AreEqual(3404, actual);
            bundle
                .ComponentRepository.Received()
                .CreateNewComponent(Arg.Is<Component>(c => c.ComponentVersion == "test component version 1701"));
        }

        [Test]
        public void AddNewBuildRecordNextBuildNumberExistsTest()
        {
            var bundle = GetBundle();
            var data = BuildMocks.GetModel("test product short name 1501", "test component config short name 1602");
            var actual = bundle.Service.AddNewBuildRecord(data, true, true);
            Assert.AreEqual(3404, actual);
            bundle.ComponentRepository.Received().UpdateComponent(Arg.Is<Component>(c => c.NextBuildNumber == null));
        }

        #endregion

        #region Unit Tests for CheckBuildMilestoneProgressionIsValid
        [Test]
        public void CheckBuildMilestoneProgressionIsValidSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CheckBuildMilestoneProgressionIsValid(3601, 3602);
            Assert.IsTrue(actual);
        }

        [Test]
        public void CheckBuildMilestoneProgressionIsValidInvalidProgressionTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CheckBuildMilestoneProgressionIsValid(3602, 3601);
            Assert.IsFalse(actual);
        }

        #endregion

        #region Unit Tests for SearchLatestBuild

        [Test]
        public void SearchLatestBuildNoBuildsFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Service.SearchLatestBuild(
                    "test product short name 1501",
                    "test component config short name 1602",
                    "test component version 1702",
                    "test milestone name 3601",
                    true
                )
            );
            Assert.AreEqual("Not found", ex.Message);
        }

        [Test]
        public void SearchLatestBuildExactMilestoneSuccessTest()
        {
            var bundle = GetBundle();
            var expected = new BuildSearchResponseDto
            {
                BuildRecordId = 3402,
                BuildNumber = 200,
                ArtifactoryUrl = "test artifactory url 2",
            };
            var actual = bundle.Service.SearchLatestBuild(
                "test product short name 1501",
                "test component config short name 1601",
                "test component version 1701",
                "test milestone name 3601",
                true
            );
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void SearchLatestBuildPromotionStateSuccessTest()
        {
            var bundle = GetBundle();
            var expected = new BuildSearchResponseDto
            {
                BuildRecordId = 3403,
                BuildNumber = 300,
                ArtifactoryUrl = "test artifactory url 3",
            };

            var actual = bundle.Service.SearchLatestBuild(
                "test product short name 1501",
                "test component config short name 1601",
                "test component version 1701",
                "test milestone name 3602",
                false
            );
            JsonAssert.AreEqual(expected, actual);
        }

        #endregion

        #region Unit Tests for GetHighLevelBuildReport

        [Test]
        public void GetHighLevelBuildReportProductNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Service.GetHighLevelBuildReport(
                    "invalid",
                    "test component config short name 1601",
                    "test component version 1701",
                    "100",
                    "test branch"
                )
            );
            Assert.AreEqual("The product with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void GetHighLevelBuildReportComponentNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Service.GetHighLevelBuildReport(
                    "test product short name 1501",
                    "invalid",
                    "test component version 1701",
                    "100",
                    "test branch"
                )
            );
            Assert.AreEqual("The component with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void GetHighLevelBuildReportBuildNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Service.GetHighLevelBuildReport(
                    "test product short name 1501",
                    "test component config short name 1601",
                    "test component version 1701",
                    "0",
                    "test branch"
                )
            );
            Assert.AreEqual("The build with number '0' was not found.", ex.Message);
        }

        [Test]
        public void GetHighLevelBuildReportByTaxonomySuccessTest()
        {
            var bundle = GetBundle();
            bundle.TestRepository.GetOverallTestResult(3401).Returns("PASSED");
            bundle.ProtexRepository.GetProtexResultsCount(Arg.Any<int>()).Returns(6);
            var actual = bundle.Service.GetHighLevelBuildReport(
                "test product short name 1501",
                "test component config short name 1601",
                "test component version 1701",
                "100",
                "test branch"
            );
            JsonAssert.AreEqual(
                new HighLevelBuildReportDto
                {
                    ProductId = 1501,
                    BuildRecordID = 3401,
                    BuildNumber = 100,
                    Branch = "test branch",
                    MileStone = "test milestone name 3601",
                    BuildResult = "test result",
                    BuildStartTime = "2000-01-01 12:00:00 AM",
                    OpenDefects = 10,
                    QwietAiScans = 3,
                    VerDirFailures = 4,
                    CoverityOutstandingDefects = 5,
                    ProtexScans = 6,
                    TestingResult = "PASSED",
                    CodeCoverageScans = 1,
                    InterTestOpResult = "PASSED",
                    Type = "Default",
                    Parameters = 0,
                    Promotions = 0,
                    Dependencies = new HighLevelBuildReportDependenciesDto { Upstream = 7, Downstream = 8 },
                    Previous = new BuildLinkDto { Branch = "test prev branch", BuildNumber = "99.10" },
                    Next = new BuildLinkDto { Branch = "test next branch", BuildNumber = "101" },
                },
                actual
            );
        }

        #endregion

        #region Unit Tests for GetAllActiveBuildMilestones

        [Test]
        public void GetAllActiveBuildMilestonesTest()
        {
            var bundle = GetBundle();
            bundle.BuildRepository.GetActiveBuildMilestones(100).Returns(BuildMilestoneMocks.GetMilestones());
            var actual = bundle.Service.GetActiveBuildMilestones(100);
            JsonAssert.AreEqual(BuildMilestoneMocks.GetMilestoneDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetBuildMilestoneHistory

        [Test]
        public void GetBuildMilestoneHistoryTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildMilestoneHistory(3401);
            JsonAssert.AreEqual(BuildMilestoneMocks.GetRecordDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetBuildMilestoneProgression

        [Test]
        public void GetBuildMilestoneProgressionTest()
        {
            var bundle = GetBundle();
            bundle
                .BuildRepository.GetAllowedBuildMilestoneProgressions(Arg.Any<Expression<Func<FlatBuildMilestone, bool>>>())
                .Returns(BuildMilestoneMocks.GetFlatMilestones());
            var actual = bundle.Service.GetBuildMilestoneProgression(3401);
            IEnumerable<BuildMilestoneDto> expected = [BuildMilestoneMocks.GetMilestoneDto(3601, true)];
            JsonAssert.AreEqual(expected, actual);
        }

        #endregion

        #region Unit Tests for GetBuildRecord

        [Test]
        public void GetBuildRecordTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildRecord(3401);
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordDto(), actual);
        }

        #endregion

        #region Unit Tests for GetBuildRecord

        [Test]
        public void GetBuildByGuidNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetBuildByGuid("invalid"));
            Assert.AreEqual("The build with guid 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void GetBuildByGuidSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildByGuid("test guid");
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordDto(), actual);
        }

        #endregion

        #region Unit Tests for RetainBuildPermanently

        [Test]
        public void RetainBuildPermanentlyTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.SetRetainPermanentlyFlag(3401, false);
            JsonAssert.AreEqual(
                new List<FlatBuildMilestoneAction>
                {
                    BuildMilestoneMocks.GetFlatAction(type: "Warning"),
                    BuildMilestoneMocks.GetFlatAction(),
                },
                actual
            );
        }

        #endregion

        #region Unit Tests for GetNextBuildNumber

        [Test]
        public void GetNextBuildNumberTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetNextBuildNumber(1701);
            Assert.AreEqual(101, actual);
            bundle.BuildRepository.Received().GetNextBuildNumber(1701);
        }

        #endregion

        #region Unit Tests for GetEcmMockMasterRecordId

        [Test]
        public void GetEcmMockMasterRecordIdTest()
        {
            var bundle = GetBundle();
            bundle.BomRepository.GetEcmMockMasterRecordIds(3401).Returns(BomMocks.GetEcmMockMasterRecordIds());
            var actual = bundle.Service.GetEcmMockMasterRecordId(3401);
            bundle.BomRepository.Received().GetEcmMockMasterRecordIds(3401);
            JsonAssert.AreEqual(BomMocks.GetEcmMockMasterRecordIds(), actual);
        }

        #endregion

        #region Unit Tests for UpdateEcmBuildMilestoneTest

        [Test]
        public void UpdateEcmBuildMilestoneTest()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateEcmBuildMilestone("test master id", "test milestone", "test comment");
            bundle.EcmApiHelper.Received().UpdateEcmBuildMilestone("test master id", "test milestone", "test comment");
        }

        #endregion

        #region Unit Tests for CreateBuildMilestone

        [Test]
        public void CreateBuildMilestoneTest()
        {
            var bundle = GetBundle();
            bundle.BuildRepository.CreateBuildMilestone(Arg.Any<BuildMilestonesRecord>(), 1401).Returns(3604);
            var actual = bundle.Service.CreateBuildMilestone(BuildMilestoneMocks.GetRecord(), 1401);
            JsonAssert.AreEqual(3604, actual);
        }

        #endregion

        #region Unit Tests for CreateBuildLog

        [Test]
        public void CreateBuildLogTest()
        {
            var bundle = GetBundle();
            var model = BuildLogMocks.GetModel();
            bundle.Service.CreateBuildLog(model);
            bundle.BuildRepository.Received().CreateBuildLog(model);
        }

        #endregion

        #region Unit Tests for GetBuildLogs

        [Test]
        public void GetBuildLogsTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildLogs(3401);
            JsonAssert.AreEqual(BuildLogMocks.GetDtos(), actual);
        }
        #endregion

        #region Unit Tests for GetBugTrackingBuildInfo

        [Test]
        public void GetBugTrackingBuildInfoBuildNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BuildNotFoundException>(() => bundle.Service.GetBugTrackingBuildInfo(0));
            Assert.AreEqual("The build record with id '0' was not found.", ex.Message);
        }

        [Test]
        public void GetBugTrackingBuildInfoSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBugTrackingBuildInfo(3401);
            JsonAssert.AreEqual(
                new BugTrackingInfoDto
                {
                    BugTrackingProjectName = "test bug tracking project name",
                    BugTrackingProjectVersion = "test bug tracking project version",
                    BugTrackingComponents = "test bug tracking components",
                },
                actual
            );
        }

        #endregion

        #region Unit Tests for GetBuildRecordByBuildRecordId

        [Test]
        public void GetBuildRecordByBuildRecordIdTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildRecordByBuildRecordId(3401);
            JsonAssert.AreEqual(BuildMocks.GetBuildRecord(), actual);
        }

        #endregion

        #region Unit Tests for GetBuildMilestoneName

        [Test]
        public void GetBuildMilestoneNameNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetBuildMilestoneName(0));
            Assert.AreEqual("The milestone with id '0' was not found.", ex.Message);
        }

        [Test]
        public void GetBuildMilestoneNameSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildMilestoneName(3601);
            Assert.AreEqual("test milestone name 3601", actual);
        }

        #endregion

        #region Unit Tests for GetBuildMilestoneId

        [Test]
        public void GetBuildMilestoneIdNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetBuildMilestoneId("invalid"));
            Assert.AreEqual("The milestone with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void GetBuildMilestoneIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildMilestoneId("test milestone name 3601");
            Assert.AreEqual(3601, actual);
        }

        #endregion

        #region Unit Tests for GetBuildMilestonePromotionState

        [Test]
        public void GetBuildMilestonePromotionStateNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetBuildMilestonePromotionState(0));
            Assert.AreEqual("The milestone with id '0' was not found.", ex.Message);
        }

        [Test]
        public void GetBuildMilestonePromotionStateSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildMilestonePromotionState(3601);
            Assert.AreEqual(420, actual);
        }

        #endregion

        #region Unit Tests for GenerateBuildInfoAsString

        [Test]
        public void GenerateBuildInfoAsStringTest()
        {
            var bundle = GetBundle();
            bundle.BackendHelper.GenerateBuildInfoAsString(Arg.Any<BuildRecordModel>()).Returns("test info");
            var actual = bundle.Service.GenerateBuildInfoAsString(BuildMocks.GetBuildRecordModel());
            Assert.AreEqual("test info", actual);
        }

        #endregion

        #region Unit Tests for SetArtifactoryUrl

        [Test]
        public void SetArtifactoryUrlTest()
        {
            var bundle = GetBundle();
            var model = new ArtifactoryUrlModel
            {
                BuildRecordID = 3401,
                ArtifactoryURL = "test artifactory url",
                ArtifactsRoot = "test artifacts root",
                ArtifactoryBuildURL = "test artifactory build url",
                ArtifactoryInstanceName = "test artifactory instance",
            };
            bundle.Service.SetArtifactoryUrl(model, 1001, 1401);
            bundle.BuildRepository.Received().SetArtifactoryUrl(model, 1001, 1401);
        }

        #endregion

        #region Unit Tests for UpdateBuildWithResult

        [Test]
        public void UpdateBuildWithResultTest()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateBuildWithResult(3401, "test result", 1401);
            bundle.BuildRepository.Received().UpdateBuildWithResult(3401, "test result", 1401);
        }

        #endregion

        #region Unit Tests for DoesBuildRecordExistForPackaging

        [Test]
        public void DoesBuildRecordExistForPackagingTest()
        {
            var bundle = GetBundle();
            var model = BuildMocks.GetModel("test product short name 1501", "test component config short name 1601", 20);
            var actual = bundle.Service.DoesBuildRecordExistForPackaging(model);
            Assert.AreEqual(string.Empty, actual);
        }

        [Test]
        public void DoesBuildRecordExistForPackagingTypeDefaultTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.DoesBuildRecordExistForPackaging(BuildMocks.GetModel());
            Assert.AreEqual("Cannot create a package for type 'Default'.", actual);
        }

        [Test]
        public void DoesBuildRecordExistForPackagingBuildDoesNotExistTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.DoesBuildRecordExistForPackaging(BuildMocks.GetModel("invalid"));
            Assert.AreEqual("The build with number '10' was not found.", actual);
        }

        #endregion

        #region Unit Tests for SearchBuildRecord

        [Test]
        public void SearchBuildRecordTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.SearchBuildRecord(
                "test product short name 1501",
                "test component config short name 1601",
                "test component version 1701",
                "test milestone name 3601",
                10,
                "test build type",
                "test package type",
                20,
                true
            );
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordDto(), actual);
        }

        [Test]
        public void SearchBuildRecordMilestoneNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Service.SearchBuildRecord(
                    "test product short name 1501",
                    "test component config short name 1601",
                    "test component version 1701",
                    "invalid",
                    10,
                    "test build type",
                    "test package type",
                    20,
                    true
                )
            );
            Assert.AreEqual("The milestone with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void SearchBuildRecordNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Service.SearchBuildRecord(
                    "test product short name 1501",
                    "test component config short name 1601",
                    "test component version 1701",
                    "test milestone name 3601",
                    0,
                    "test build type",
                    "test package type",
                    20,
                    true
                )
            );
            Assert.AreEqual("Not found", ex.Message);
        }

        #endregion

        #region Unit Tests for GetBuildNumberByLatestBuildMilestone

        [Test]
        public void GetBuildNumberByLatestBuildMilestoneSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildNumberByLatestBuildMilestone(BuildMocks.GetBuildRecordModel());
            Assert.AreEqual(100, actual);
        }

        [Test]
        public void GetBuildNumberByLatestBuildMilestoneNotFound()
        {
            var bundle = GetBundle();
            var model = BuildMocks.GetBuildRecordModel();
            model.PackageToLatestBuildMilestone = "invalid";
            var actual = bundle.Service.GetBuildNumberByLatestBuildMilestone(model);
            Assert.IsNull(actual);
        }

        [Test]
        public void GetBuildNumberByLatestBuildMilestoneBuildNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildNumberByLatestBuildMilestone(BuildMocks.GetBuildRecordModel(1602));
            Assert.IsNull(actual);
        }

        #endregion

        #region Unit Tests for GeneratePackageNumber

        [Test]
        public void GeneratePackageNumberSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GeneratePackageNumber(1701, 100, "Package");
            Assert.AreEqual(2, actual);
            actual = bundle.Service.GeneratePackageNumber(1701, 100, "BuildAndPackage");
            Assert.AreEqual(2, actual);
        }

        [Test]
        public void GeneratePackageNumberFirstPackageTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GeneratePackageNumber(1702, 100, "Package");
            Assert.AreEqual(1, actual);
            actual = bundle.Service.GeneratePackageNumber(1702, 100, "BuildAndPackage");
            Assert.AreEqual(1, actual);
        }

        #endregion

        #region Unit Tests for IsBuildTypeValid

        [Test]
        public void IsBuildTypeValidTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.IsBuildTypeValid("test value");
            Assert.IsTrue(actual);
        }

        #endregion

        #region Unit Tests for GetJobTypeByBuildType

        [Test]
        public void GetJobTypeByBuildTypeTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetJobTypeByBuildType("test value");
            JsonAssert.AreEqual(new List<string>() { "8101", "8102" }, actual);
        }

        #endregion

        #region Unit Tests for GetBuildRecord

        [Test]
        public void GetBuildRecordSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildRecord(
                "test component config short name 1601",
                "test component version 1701",
                10,
                2,
                "Default"
            );
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordDto(), actual);
        }

        [Test]
        public void GetBuildRecordComponentNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Service.GetBuildRecord("invalid", "test component version 1701", 10, 2, "Default")
            );
            Assert.AreEqual("Could not find the specified component and version.", ex.Message);
        }

        [Test]
        public void GetBuildRecordNoBuildNumber()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Service.GetBuildRecord("test component config short name 1601", "test component version 1701", null, 2, "Default")
            );
            Assert.AreEqual("Build number is not specified.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetBuildRecords

        [Test]
        public void GetBuildRecordsLimitIsNegativeTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Service.GetBuildRecords("test", "test", "Build", "master", 10, 2, false, 1, false, 1, false, -1)
            );
            Assert.AreEqual("Limit must be a positive number", ex.Message);
        }

        [Test]
        public void GetBuildRecordsMilestoneHistoryTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Service.GetBuildRecords("test", "test", "Build", "master", 10, 2, false, 0, true, 1, false, 1)
            );
            Assert.AreEqual("Milestone ID is needed for milestone history", ex.Message);
        }

        [Test]
        public void GetBuildRecordsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildRecords(
                "test component config short name 1601",
                "test component version 1701",
                "Build",
                "master",
                1,
                1,
                false,
                1,
                false,
                1,
                false,
                1
            );
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordWithMilestoneDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetLatestPromotedBuilds

        [Test]
        public void GetLatestPromotedBuildsSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetLatestPromotedBuilds(20, 10, "Build");
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordWithMilestoneDtos(), actual);
        }

        [Test]
        public void GetLatestPromotedBuildsInvalidType()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.GetLatestPromotedBuilds(20, 20, "invalid"));
            Assert.AreEqual("Type 'invalid' is not recognized.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetLatestBuildMilestones

        [Test]
        public void GetLatestBuildMilestonesSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetLatestBuildMilestones(20, "Build");
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordWithMilestoneDtos(), actual);
        }

        [Test]
        public void GetLatestBuildMilestonesInvalidType()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.GetLatestBuildMilestones(20, "invalid"));
            Assert.AreEqual("Type 'invalid' is not recognized.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetBuildMilestones

        [Test]
        public void GetBuildMilestonesComponentNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetBuildMilestones("invalid", "null"));
            Assert.AreEqual("The component with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void GetBuildMilestonesNoVersionSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildMilestones("test component config short name 1601", "null");
            JsonAssert.AreEqual(BuildMilestoneMocks.GetMilestoneDtos(), actual);
        }

        [Test]
        public void GetBuildMilestonesComponentVersionNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetBuildMilestones("test component", "test version"));
            Assert.AreEqual("The component with name 'test component test version' was not found.", ex.Message);
        }

        [Test]
        public void GetBuildMilestonesSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildMilestones("test component config short name 1601", "test component version 1701");
            JsonAssert.AreEqual(
                new List<BuildMilestoneDto>
                {
                    new BuildMilestoneDto { BuildMileStoneId = 3601, BuildMilestoneName = "test milestone name 3601" },
                },
                actual
            );
        }

        #endregion

        #region Unit Tests for GetBuildNumbersWithVersionForComponents

        [Test]
        public void GetBuildNumbersWithVersionForComponentsSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildNumbersWithVersionForComponent("test component config short name 1601", "Build", 0);
            JsonAssert.AreEqual(new List<string>() { "1.0.0.10.2" }, actual);
        }

        [Test]
        public void GetBuildNumbersWithVersionForComponentsNoComponents()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetBuildNumbersWithVersionForComponent("test", "Build", 0));
            Assert.AreEqual("The component with name 'test' was not found.", ex.Message);
        }

        [Test]
        public void GetBuildNumbersWithVersionForComponentsInvalidBuildType()
        {
            var bundle = GetBundle();
            bundle
                .ComponentRepository.GetComponentsByName(Arg.Any<string>())
                .Returns(
                    new List<FlatComponent>
                    {
                        new FlatComponent { Component = new Component(), Config = new ComponentConfig() },
                    }
                );
            bundle
                .SystemRepository.GetEnumerateExistByDomainAndText(Arg.Any<int>(), Arg.Any<string>())
                .Returns(new Enumerate() { Key = "25" });
            bundle.SystemRepository.GetEnumeratesByDomain(Arg.Any<int>()).Returns(new List<Enumerate>() { new Enumerate { Key = "test" } });
            bundle.SystemRepository.DoesEnumerateExistByDomainAndText(Arg.Any<int>(), Arg.Any<string>()).Returns(false);
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.GetBuildNumbersWithVersionForComponent("test", "invalid", 0));
            Assert.AreEqual("Type 'invalid' is not recognized.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetBuildsWithIDsForComponents

        [Test]
        public void GetBuildsWithIDsForComponentsSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildsWithIDsForComponents("test component config short name 1601", "Build", 0);
            var expected = new List<BuildIdAndVersionDto>
            {
                new BuildIdAndVersionDto { BuildRecordID = 3401, version = "1.0.0" },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void GetBuildsWithIDsForComponentsNoComponents()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetBuildsWithIDsForComponents("invalid", "Build", 0));
            Assert.AreEqual("The component with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void GetBuildsWithIDsForComponentsInvalidBuildType()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Service.GetBuildsWithIDsForComponents("test component config short name 1601", "invalid", 0)
            );
            Assert.AreEqual("Type 'invalid' is not recognized.", ex.Message);
        }

        #endregion

        #region Unit Tests for UpdateWhitelistingStatus

        [Test]
        public void UpdateWhitelistingStatusTest()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateWhitelistingStatus(3401, 8301, 1401);
            bundle.BuildRepository.Received().UpdateWhitelistingStatus(3401, 8301, 1401);
        }

        #endregion

        #region Unit Tests for GetWhitelistStatusByName

        [Test]
        public void GetWhitelistStatusByNameTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetWhitelistingStatusByName("test name");
            JsonAssert.AreEqual(WhitelistingMocks.GetStatus(), actual);
        }

        #endregion

        #region Unit Tests for CreateBuildNode

        [Test]
        public void CreateBuildNodeTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CreateBuildNode(BuildNodeMocks.GetModel(), 1401);
            JsonAssert.AreEqual(8204, actual);
        }

        #endregion

        #region Unit Tests for GetBuildNodeById

        [Test]
        public void GetBuildNodeByIdTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildNodeById(8201);
            JsonAssert.AreEqual(BuildNodeMocks.GetNode(), actual);
        }

        #endregion

        #region Unit Tests for UpdateAvScanStatus

        [Test]
        public void UpdateAvScanStatusTest()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateAvScanStatus(3401, "test status", 2, "test error");
            bundle.BuildRepository.Received().UpdateAvScanStatus(3401, "test status", 2, "test error");
        }

        #endregion

        #region Unit Tests for GetBuildParameters

        [Test]
        public void GetBuildParametersTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildParameters(3401);
            JsonAssert.AreEqual(BuildMocks.GetParameterDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetBuildsForComponent

        [Test]
        public void GetBuildsForComponentTest()
        {
            var bundle = GetBundle();
            var request = new GetBuildsByComponentModel
            {
                Component = "test component config short name 1601",
                Product = "test product short name 1501",
                Filters = new List<Filter>(),
                SortColumn = "test column",
                Skip = 0,
                Take = 10,
            };
            var sourceBuilds = new VHighLevelBuildReportsForComponent[]
            {
                new VHighLevelBuildReportsForComponent { Number = 123 },
            }.AsQueryable();
            var sinkBuilds = new MappedHighLevelBuildReportsForComponent[]
            {
                new MappedHighLevelBuildReportsForComponent { Number = "123" },
            }.AsEnumerable();
            var columns = new List<TableColumn>
            {
                new TableColumn { Name = "Number", Type = "Int32" },
            };
            bundle.BuildRepository.GetBuildsForComponent(1601, Arg.Any<GetBuildsByComponentModel>()).Returns(sourceBuilds);
            bundle
                .TableTools.Count(Arg.Any<IQueryable<VHighLevelBuildReportsForComponent>>(), Arg.Any<GetBuildsByComponentModel>())
                .Returns(1);
            bundle.TableTools.Columns().Returns(columns);
            bundle
                .TableTools.Process(Arg.Any<IQueryable<VHighLevelBuildReportsForComponent>>(), Arg.Any<GetBuildsByComponentModel>())
                .Returns(sinkBuilds);
            var actual = bundle.Service.GetBuildsForComponent(1601, request);
            var expected = new
            {
                Builds = sinkBuilds,
                Count = 1,
                Columns = columns,
            };
            JsonAssert.AreEqual(actual, expected);
        }

        #endregion

        #region Unit Tests for GetBuildsForComponentVersion

        [Test]
        public void GetBuildsForComponentVersionTest()
        {
            var bundle = GetBundle();

            var request = new GetBuildsByVersionModel
            {
                Component = "test component config short name 1601",
                Product = "test product short name 1501",
                Version = "test component version 1701",
                Filters = new List<Filter>(),
                SortColumn = "test column",
                Skip = 0,
                Take = 10,
            };
            var sourceBuilds = new VHighLevelBuildReportsForComponent[]
            {
                new VHighLevelBuildReportsForComponent { Number = 123 },
            }.AsQueryable();
            var sinkBuilds = new MappedHighLevelBuildReportsForComponent[]
            {
                new MappedHighLevelBuildReportsForComponent { Number = "123" },
            }.AsEnumerable();
            var columns = new List<TableColumn>
            {
                new TableColumn { Name = "Number", Type = "Int32" },
            };
            bundle.BuildRepository.GetBuildsForComponentVersion(1701, Arg.Any<GetBuildsByVersionModel>()).Returns(sourceBuilds);
            bundle
                .TableTools.Count(Arg.Any<IQueryable<VHighLevelBuildReportsForComponent>>(), Arg.Any<GetBuildsByVersionModel>())
                .Returns(1);
            bundle.TableTools.Columns().Returns(columns);
            bundle
                .TableTools.Process(Arg.Any<IQueryable<VHighLevelBuildReportsForComponent>>(), Arg.Any<GetBuildsByVersionModel>())
                .Returns(sinkBuilds);
            var actual = bundle.Service.GetBuildsForComponentVersion(1701, request);
            var expected = new
            {
                Builds = sinkBuilds,
                Count = 1,
                Columns = columns,
            };
            JsonAssert.AreEqual(actual, expected);
        }
        #endregion

        #region Unit Tests for CleanUp

        [Test]
        public void CleanUpSuccessTest()
        {
            var bundle = GetBundle();
            var ids = new int[] { 1, 2, 3 };
            bundle.Service.CleanUp(ids, 1401);
            bundle.BuildRepository.Received().CleanUp(ids, 1401);
        }

        #endregion

        #region Unit Tests for GetBuildRecord

        [Test]
        public void GetBuildRecordByTaxonomyAndBuildPackageNumberTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBuildRecord(1501, 1701, 10, 20);
            JsonAssert.AreEqual(BuildMocks.GetBuildRecord(), actual);
        }

        #endregion

        #region Unit Tests for SaveBuildData

        [Test]
        public void SaveBuildDataSuccessTest()
        {
            var bundle = GetBundle();
            var br = BuildRecordMocks.GetBuildRecord();
            var bom = BomMocks.GetBom();
            var history = BuildMilestoneMocks.GetRecords();
            bundle.Service.SaveBuildData(br, bom, history, null, null);
            bundle.BuildRepository.Received().SaveBuildData(br, bom, history, null, null);
        }

        #endregion

        #region Unit Tests for GetBuildMilestonesHistoryFromModel

        [Test]
        public void GetBuildMilestonesHistoryFromModelNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Service.GetBuildMilestonesHistoryFromModel(BuildMilestoneMocks.GetModels(0))
            );
            Assert.AreEqual("The milestone with name 'test milestone name 0' was not found.", ex.Message);
        }

        [Test]
        public void GetBuildMilestonesHistoryFromModelSuccessTest()
        {
            var bundle = GetBundle();
            var expected = new List<BuildMilestonesRecord>()
            {
                new BuildMilestonesRecord
                {
                    PreviousBuildMilestoneId = 1,
                    NewBuildMilestoneId = 3601,
                    Comment = "test milestone comment 3601",
                    Username = "test milestone user 3601",
                    Timestamp = "mock timestamp",
                    CreatedOn = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
                new BuildMilestonesRecord
                {
                    PreviousBuildMilestoneId = 3601,
                    NewBuildMilestoneId = 3602,
                    Comment = "test milestone comment 3602",
                    Username = "test milestone user 3602",
                    Timestamp = "mock timestamp",
                    CreatedOn = new DateTime(2000, 1, 1, 1, 0, 0, DateTimeKind.Utc),
                },
            };
            var actual = bundle.Service.GetBuildMilestonesHistoryFromModel(BuildMilestoneMocks.GetModels());
            JsonAssert.AreEqual(expected, actual);
        }

        #endregion

        #region Unit Tests for SetS3Copied

        [Test]
        public void SetS3CopiedSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Service.SetS3Copied(3401, 1401);
            bundle.BuildRepository.Received().SetS3Copied(3401, 1401);
        }

        #endregion

        #region Unit Tests for SetComment

        [Test]
        public void SetCommentNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BuildNotFoundException>(() => bundle.Service.SetComment(0, "test comment"));
            Assert.AreEqual("The build record with id '0' was not found.", ex.Message);
        }

        [Test]
        public void SetCommentSuccess()
        {
            var bundle = GetBundle();
            bundle.Service.SetComment(3401, "test comment");
            bundle.BuildRepository.Received().GetBuildRecordByBuildRecordId(3401);
            bundle.BuildRepository.Received().SetComment(3401, "test comment");
        }

        #endregion

        #region Unit Tests for CancelAllBuildsForProduct

        [Test]
        public void CancelAllBuildsForProductSuccess()
        {
            var bundle = GetBundle();
            var product = ProductMocks.GetProduct(1501);
            var cancelledBuilds = bundle.Service.CancelAllBuildsForProduct(product);
            bundle.BuildRepository.Received().CancelAllBuildsForProduct(product);
            Assert.AreEqual(product.ProductId, cancelledBuilds.First().ProductId);
        }

        [Test]
        public void CancelAllBuildsForProductNoBuilds()
        {
            var bundle = GetBundle();
            var product = ProductMocks.GetProduct(1601);
            var cancelledBuilds = bundle.Service.CancelAllBuildsForProduct(product);
            bundle.BuildRepository.Received().CancelAllBuildsForProduct(product);
            Assert.That(cancelledBuilds, Is.Empty);
        }

        #endregion
    }
}

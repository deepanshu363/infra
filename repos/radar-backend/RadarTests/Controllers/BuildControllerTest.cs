using System.Net;
using Microsoft.Extensions.Logging;
using NSubstitute;
using NUnit.Framework.Internal;
using RadarBackend.Actions;
using RadarBackend.Configuration;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Helpers;
using RadarBackend.Libraries;
using RadarBackend.Mappers;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Artifact;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Local.Mapper;
using RadarBackend.Models.Local.Validation;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.Taxonomy;
using RadarBackend.Security;
using RadarBackend.Services;
using RadarBackend.Validators;

namespace RadarTests.Controllers
{
    public class BuildControllerTest
    {
        private class TestBundle
        {
            public required IActionFactory ActionFactory { get; set; }
            public required IArtifactoryInstanceService ArtifactoryInstanceService { get; set; }
            public required IAvScanService AvScanService { get; set; }
            public required IBackendHelper BackendHelper { get; set; }
            public required IBuildService BuildService { get; set; }
            public required IClaimHandler ClaimHandler { get; set; }
            public required IComponentService ComponentService { get; set; }
            public required IRadarConfiguration RadarConfiguration { get; set; }
            public required ILogger<BuildController> Logger { get; set; }
            public required IJenkinsService JenkinsService { get; set; }
            public required IMapperFactory MapperFactory { get; set; }
            public required IProductService ProductService { get; set; }
            public required IProvisioningService ProvisioningService { get; set; }
            public required ISystemService SystemService { get; set; }
            public required ITaxonomyConfiguration TaxonomyConfiguration { get; set; }
            public required IValidatorFactory ValidatorFactory { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required BuildController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var actionFactory = Dependencies.GetInstance<IActionFactory>();
            var artifactoryInstanceService = Dependencies.GetInstance<IArtifactoryInstanceService>();
            var avScanService = Dependencies.GetInstance<IAvScanService>();
            var backendHelper = Dependencies.GetInstance<IBackendHelper>();
            var buildService = Dependencies.GetInstance<IBuildService>();
            var claimHandler = Dependencies.GetInstance<IClaimHandler>();
            var componentService = Dependencies.GetInstance<IComponentService>();
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var logger = Dependencies.GetInstance<ILogger<BuildController>>();
            var jenkinsService = Dependencies.GetInstance<IJenkinsService>();
            var mapperFactory = Dependencies.GetInstance<IMapperFactory>();
            var productService = Dependencies.GetInstance<IProductService>();
            var provisioningService = Dependencies.GetInstance<IProvisioningService>();
            var systemService = Dependencies.GetInstance<ISystemService>();
            var validatorFactory = Dependencies.GetInstance<IValidatorFactory>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            var taxonomyConfiguration = Dependencies.GetInstance<ITaxonomyConfiguration>();
            return new TestBundle
            {
                ActionFactory = actionFactory,
                ArtifactoryInstanceService = artifactoryInstanceService,
                AvScanService = avScanService,
                BackendHelper = backendHelper,
                BuildService = buildService,
                ClaimHandler = claimHandler,
                ComponentService = componentService,
                RadarConfiguration = radarConfiguration,
                Logger = logger,
                JenkinsService = jenkinsService,
                MapperFactory = mapperFactory,
                ProductService = productService,
                ProvisioningService = provisioningService,
                SystemService = systemService,
                ValidatorFactory = validatorFactory,
                TaxonomyConfiguration = taxonomyConfiguration,
                TimeProvider = timeProvider,
                Controller = new BuildController(
                    actionFactory,
                    artifactoryInstanceService,
                    avScanService,
                    backendHelper,
                    buildService,
                    claimHandler,
                    componentService,
                    radarConfiguration,
                    logger,
                    jenkinsService,
                    mapperFactory,
                    productService,
                    provisioningService,
                    systemService,
                    taxonomyConfiguration,
                    validatorFactory,
                    timeProvider
                ),
            };
        }

        #region Unit Tests for BuildRecord [POST]

        [Test]
        public void BuildRecordInvalidType()
        {
            var bundle = GetBundle();
            var build = BuildMocks.GetBuildRecordModel(type: "INVALID");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.BuildRecord(build));
            Assert.AreEqual("Unrecognized type 'INVALID'.", ex.Message);
        }

        [Test]
        public void BuildRecordPackageByBuildNumberError()
        {
            var bundle = GetBundle();
            bundle.BuildService.DoesBuildRecordExistForPackaging(Arg.Any<BuildRecordModel>()).Returns("test error");
            var build = BuildMocks.GetBuildRecordModel(type: "Package");
            build.PackageToBuildNumber = 100;
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.BuildRecord(build));
            Assert.AreEqual("test error", ex.Message);
        }

        [Test]
        public void BuildRecordMilestoneError()
        {
            var bundle = GetBundle();
            var build = BuildMocks.GetBuildRecordModel(type: "Package");
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.BuildRecord(build));
            Assert.AreEqual("Could not find a build for milestone 'test milestone name 3601'.", ex.Message);
        }

        [Test]
        public void BuildRecordSuccess()
        {
            var bundle = GetBundle();
            bundle.BuildService.GetBuildRecordByBuildRecordId(3404).Returns(BuildMocks.GetBuildRecord(3404));
            var actual = bundle.Controller.BuildRecord(BuildMocks.GetBuildRecordModel());
            JsonAssert.AreEqual(
                new BuildNumberDto<string>
                {
                    BuildNumber = "100",
                    BuildRecordID = "3404",
                    PackageNumber = "10",
                },
                actual
            );
        }

        #endregion

        #region Unit Tests for BuildStep [POST]

        [Test]
        public void BuildStepTest()
        {
            var bundle = GetBundle();
            var model = BuildMocks.GetStepModel();
            bundle.Controller.BuildStep(model);
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
            bundle.BuildService.Received().UpdateBuildStep(model);
        }

        #endregion

        #region Unit Tests for BuildMilestone [POST]

        [Test]
        public void BuildMilestoneBuildNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BuildNotFoundException>(() =>
                bundle.Controller.BuildMilestone(BuildMilestoneMocks.GetMilestoneData(0, 0))
            );
            Assert.AreEqual("The build record with id '0' was not found.", ex.Message);
        }

        [Test]
        public void BuildMilestoneEcmRecordNotFound()
        {
            var bundle = GetBundle();
            bundle.Controller.BuildMilestone(BuildMilestoneMocks.GetMilestoneData(build_record_id: 3402));
            bundle.BuildService.DidNotReceive().UpdateEcmBuildMilestone("8001", "test milestone", "test comment");
            bundle.BuildService.DidNotReceive().UpdateEcmBuildMilestone("8002", "test milestone", "test comment");
        }

        [Test]
        public void BuildMilestoneEcmRecordUpdated()
        {
            var bundle = GetBundle();
            bundle.Controller.BuildMilestone(BuildMilestoneMocks.GetMilestoneData());
            bundle.BuildService.Received().UpdateEcmBuildMilestone("8001", "test milestone name 3601", "test milestone comment 3601");
            bundle.BuildService.Received().UpdateEcmBuildMilestone("8002", "test milestone name 3601", "test milestone comment 3601");
        }

        [Test]
        public void BuildMilestoneValidationFailed()
        {
            var bundle = GetBundle();
            var validator = Substitute.For<IValidator>();
            validator.Validate(Arg.Any<ValidatorModel>()).Returns("test error");
            bundle.ValidatorFactory.CreateValidator("CleanedUpRecordValidator").Returns(validator);
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.BuildMilestone(BuildMilestoneMocks.GetMilestoneData()));
            Assert.AreEqual("test error", ex.Message);
        }

        [Test]
        public void BuildMilestoneSuccessfulValidation()
        {
            var bundle = GetBundle();
            var buildMilestoneData = BuildMilestoneMocks.GetMilestoneData();
            bundle.Controller.BuildMilestone(buildMilestoneData);
        }

        #endregion

        #region Unit Tests for BuildMilestone [GET]

        [Test]
        public void BuildMilestoneGetSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.BuildMilestone(420);
            Assert.AreEqual(BuildMilestoneMocks.GetMilestoneDtos(), actual);
            bundle.BuildService.Received().GetActiveBuildMilestones(420);
        }

        #endregion

        #region Unit Tests for BuildMilestoneHistory [GET]

        [Test]
        public void BuildMilestoneHistoryGetSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.BuildMilestoneHistory(3401);
            Assert.AreEqual(BuildMilestoneMocks.GetRecordDtos(), actual);
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
            bundle.BuildService.Received().GetBuildMilestoneHistory(3401);
        }

        #endregion

        #region Unit Tests for BuildMilestoneProgressions [GET]

        [Test]
        public void BuildMilestoneProgressionsGetSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.BuildMilestoneProgressions(3401);
            Assert.AreEqual(BuildMilestoneMocks.GetMilestoneDtos(), actual);
        }

        #endregion

        #region Unit Tests for ArtifactoryUrl [POST]

        [Test]
        public void ArtifactoryUrlInstanceNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.ArtifactoryUrl(ArtifactMocks.GetArtifactoryUrlModel("invalid"))
            );
            Assert.AreEqual("The artifactory instance with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void ArtifactoryUrlSuccess()
        {
            var bundle = GetBundle();
            var model = ArtifactMocks.GetArtifactoryUrlModel();
            bundle.Controller.ArtifactoryUrl(model);
            bundle.BuildService.Received().SetArtifactoryUrl(model, 1001, 1401);
        }

        #endregion

        #region Unit Tests for BuildResult [POST]

        [Test]
        public void BuildResultUpdateUnsuccessful()
        {
            var bundle = GetBundle();
            bundle.Controller.BuildResult(BuildMocks.GetBuildResultModel());
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
            bundle.BuildService.Received().UpdateBuildWithResult(3401, "test result", 1401);
        }

        #endregion

        #region Unit Tests for HighLevelBuildReport By product/component [GET]

        [Test]
        public void HighLevelBuildReportGetSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.HighLevelBuildReport(
                "test product short name 1501",
                "test component config short name 1601",
                "test component version 1701",
                "100",
                "test branch"
            );
            JsonAssert.AreEqual(BuildMocks.GetBuildReportDto(), actual);
        }

        #endregion

        #region Unit Tests for BuildRecord [GET]

        [Test]
        public void BuildRecordByIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.BuildRecord(3401);
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordDto(), actual);
        }

        [Test]
        public void BuildRecordByNameSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.BuildRecord(
                null,
                "test component config short name 1601",
                "test component version 1701",
                100,
                20,
                "Package"
            );
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordDto(), actual);
        }

        #endregion

        #region Unit Tests for BuildSearch [GET]

        [Test]
        public void BuildSearchResultFoundTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.BuildSearch(
                "test product short name 1501",
                "test component config short name 1601",
                "test component version 1701",
                "test milestone name 3601"
            );
            JsonAssert.AreEqual(BuildMocks.GetSearchResult(), actual);
            bundle
                .BuildService.Received()
                .SearchLatestBuild(
                    "test product short name 1501",
                    "test component config short name 1601",
                    "test component version 1701",
                    "test milestone name 3601"
                );
        }

        #endregion

        #region Unit Tests for RetainBuildPermanently [POST]

        [Test]
        public void RetainBuildPermanentlyUpdateError()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<RetainedWithErrorsException>(() =>
                bundle.Controller.RetainBuildPermanently(BuildMocks.GetActionByBuildRecordId(3403))
            );
            JsonAssert.AreEqual(
                new List<BuildMilestoneActionDto>
                {
                    new BuildMilestoneActionDto
                    {
                        Id = 6001,
                        Name = "test action name 6001",
                        Type = "Error",
                        Message = "test action message 6001",
                        Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                    },
                },
                ex.Actions
            );
        }

        [Test]
        public void RetainBuildPermanentlyUpdateWarning()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.RetainBuildPermanently(BuildMocks.GetActionByBuildRecordId(3402));
            JsonAssert.AreEqual(
                new List<BuildMilestoneActionDto>
                {
                    new BuildMilestoneActionDto
                    {
                        Id = 6001,
                        Name = "test action name 6001",
                        Type = "Warning",
                        Message = "test action message 6001",
                        Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                    },
                },
                actual
            );
        }

        [Test]
        public void RetainBuildPermanentlyUpdateSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.RetainBuildPermanently(BuildMocks.GetActionByBuildRecordId(3401));
            JsonAssert.AreEqual(
                new List<BuildMilestoneActionDto>
                {
                    new BuildMilestoneActionDto
                    {
                        Id = 6001,
                        Name = "test action name 6001",
                        Type = "Info",
                        Message = "test action message 6001",
                        Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                    },
                },
                actual
            );
        }

        #endregion

        #region Unit Tests for BuildLog

        [Test]
        public void BuildLogTest()
        {
            var bundle = GetBundle();
            var model = BuildLogMocks.GetModel();
            bundle.Controller.BuildLog(model);
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
            bundle.BuildService.Received().CreateBuildLog(model);
        }

        #endregion

        #region Unit Tests for Logs

        [Test]
        public void LogsTest()
        {
            var bundle = GetBundle();
            bundle.BuildService.GetBuildLogs(3401).Returns(BuildMocks.GetLogDtos());
            var actual = bundle.Controller.Logs(3401);
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
            bundle.BuildService.Received().GetBuildLogs(3401);
            JsonAssert.AreEqual(BuildMocks.GetLogDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetBugTrackingBuildInfo

        [Test]
        public void GetBugTrackingBuildInfoSuccessTest()
        {
            var bundle = GetBundle();
            bundle.BuildService.GetBugTrackingBuildInfo(3401).Returns(BuildMocks.GetBugTrackingInfoDto());
            var actual = bundle.Controller.GetBugTrackingBuildInfo(3401);
            JsonAssert.AreEqual(BuildMocks.GetBugTrackingInfoDto(), actual);
        }

        #endregion

        #region Unit Tests for GetRecentBuildsByComponent [GET]

        [Test]
        public void GetRecentBuildsByComponentSuccessTest()
        {
            var bundle = GetBundle();
            bundle
                .BuildService.GetBuildRecords(
                    "test component config short name 1601",
                    "test component version 1701",
                    "Build",
                    "",
                    null,
                    null,
                    true,
                    0,
                    false,
                    null,
                    false,
                    100
                )
                .Returns(BuildMocks.GetBuildRecordWithMilestoneDtos());
            var actual = bundle.Controller.BuildRecords("test component config short name 1601", "test component version 1701");
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordWithMilestoneDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetLatestPromotedBuilds [GET]

        [Test]
        public void GetLatestPromotedBuildsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetLatestPromotedBuilds(10);
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordWithMilestoneDtos(), actual);
        }

        #endregion

        #region Unit Tests for BuildSearchByType [GET]

        [Test]
        public void BuildSearchByTypeSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.BuildSearchByType(
                "test product short name 1501",
                "test component config short name 1601",
                "test component version 1701",
                "test milestone name 3601",
                100,
                "test build type",
                "test package type",
                10,
                true
            );
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordDto(), actual);
        }

        #endregion

        #region Unit Tests for GetLatestBuildMilestones [GET]

        [Test]
        public void GetLatestBuildMilestonesSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetLatestBuildMilestones(10);
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordWithMilestoneDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetBuildMilestones [GET]

        [Test]
        public void GetBuildMilestonesSuccessTest()
        {
            var bundle = GetBundle();
            bundle
                .BuildService.GetBuildMilestones("test component config short name 1601", "test component version 1701")
                .Returns(BuildMilestoneMocks.GetMilestoneDtos());
            var actual = bundle.Controller.GetBuildMilestones("test component config short name 1601", "test component version 1701");
            JsonAssert.AreEqual(BuildMilestoneMocks.GetMilestoneDtos(), actual);
            bundle.BuildService.Received().GetBuildMilestones("test component config short name 1601", "test component version 1701");
        }

        #endregion

        #region Unit Tests for GetBuildsByComponentForAllVersion [GET]

        [Test]
        public void GetBuildsByComponentForAllVersionSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetBuildsByComponentForAllVersion("test component config short name 1601");
            JsonAssert.AreEqual(new List<string> { "test build number" }, actual);
        }

        #endregion

        #region Unit Tests for GetBuildsWithIDsByComponentForAllVersions [GET]

        [Test]
        public void GetBuildsWithIDsByComponentForAllVersionsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetBuildsWithIDsByComponentForAllVersions("test component config short name 1601");
            JsonAssert.AreEqual(BuildMocks.GetBuildIdAndVersionDtos(), actual);
        }

        #endregion

        #region Unit Tests for WhitelistingStatus [POST]

        [Test]
        public void WhitelistingStatusInvalidStatusTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.UpdateWhitelistStatus(WhitelistingMocks.GetModel("invalid"))
            );
            Assert.AreEqual("Invalid whitelisting status 'invalid'.", ex.Message);
        }

        [Test]
        public void WhitelistingStatusInvalidPromotion()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.UpdateWhitelistStatus(WhitelistingMocks.GetModel("test status 8303"))
            );
            Assert.AreEqual("Can't move whitelisting status from 'test status 8301' to 'test status 9999'.", ex.Message);
        }

        [Test]
        public void WhitelistingStatusFreshSuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.UpdateWhitelistStatus(WhitelistingMocks.GetModel());
            bundle.BuildService.Received().UpdateWhitelistingStatus(3401, 8301, 1401);
        }

        [Test]
        public void WhitelistingStatusExistingSuccess()
        {
            var bundle = GetBundle();
            bundle.BuildService.GetWhitelistingStatus(3401).Returns(WhitelistingMocks.GetStatus());
            bundle.Controller.UpdateWhitelistStatus(WhitelistingMocks.GetModel("test status 8302"));
            bundle.BuildService.Received().UpdateWhitelistingStatus(3401, 8302, 1401);
        }

        #endregion

        #region Unit Tests for Node [POST]

        [Test]
        public void NodeSuccessTest()
        {
            var bundle = GetBundle();
            bundle.BuildService.CreateBuildNode(Arg.Any<NodeModel>(), 1401).Returns(8201);
            var actual = bundle.Controller.Node(
                new NodeModel
                {
                    BuildRecordID = 3401,
                    NodeName = "test node name",
                    JobGuid = "1234",
                    NodeLabel = "test node label",
                }
            );
            JsonAssert.AreEqual(new NodeIdDto { NodeId = 8201 }, actual);
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
            bundle.BuildService.Received().CreateBuildNode(Arg.Any<NodeModel>(), 1401);
        }

        #endregion

        #region Unit Tests for AvScanStatus [POST]

        [Test]
        public void AvScanStatusBuildNotFoundTest()
        {
            var bundle = GetBundle();
            var model = BuildMocks.GetAvScanStatusModel(0);
            var ex = Assert.Throws<BuildNotFoundException>(() => bundle.Controller.AvScanStatus(model));
            Assert.AreEqual("The build record with id '0' was not found.", ex.Message);
        }

        [Test]
        public void AvScanStatusInvalidStatusTest()
        {
            var bundle = GetBundle();
            var model = BuildMocks.GetAvScanStatusModel(3401, "invalid");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.AvScanStatus(model));
            Assert.AreEqual("Av scan status 'invalid' is not valid.", ex.Message);
        }

        [Test]
        public void AvScanStatusTransitionNotAllowedTest()
        {
            var bundle = GetBundle();
            var model = BuildMocks.GetAvScanStatusModel();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.AvScanStatus(model));
            Assert.AreEqual("Cannot move from status 'test enumerate value 8101' to 'test enumerate value 8101'.", ex.Message);
        }

        [Test]
        public void AvScanStatusSuccessTest()
        {
            var bundle = GetBundle();
            var model = BuildMocks.GetAvScanStatusModel(3401, "test enumerate value 8102", "test error");
            bundle.Controller.AvScanStatus(model);
            bundle.BuildService.Received().UpdateAvScanStatus(3401, "test enumerate value 8102", 2, "test error");
        }

        #endregion

        #region Unit Tests for AntivirusDatVer [POST]

        [Test]
        public void AvDatVersionSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.AntivirusDatVer(new AvScanDatVersionModel { BuildRecordId = 3401, Version = "test status" });
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
            bundle.BuildService.Received().UpdateAvDatVersion(3401, "test status");
        }

        #endregion

        #region Unit Tests for ConsoleLog [GET]

        [Test]
        public async Task ConsoleLogForwardsRequestSuccess()
        {
            var bundle = GetBundle();
            bundle
                .JenkinsService.GetConsoleLogResponse(
                    "test product short name 1501",
                    "http://jenkins.example.com/cleanLogText/progressiveText?start=0"
                )
                .Returns(new HttpResponseMessage(HttpStatusCode.OK));
            var actual = (HttpResponseMessageResult)bundle.Controller.ConsoleLog(3401);
            var context = actual.GetMockActionContext();
            await actual.ExecuteResultAsync(context);
            Assert.AreEqual(200, context.HttpContext.Response.StatusCode);
        }

        [Test]
        public void ConsoleLogBuildRecordNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BuildNotFoundException>(() => bundle.Controller.ConsoleLog(0));
            Assert.AreEqual("The build record with id '0' was not found.", ex.Message);
        }

        [Test]
        public void ConsoleLogServerNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.ConsoleLog(3402));
            Assert.AreEqual("The product does not have a server associated with it.", ex.Message);
        }

        [Test]
        public void ConsoleLogReprovisionedServer()
        {
            var bundle = GetBundle();
            bundle.ProvisioningService.GetServerCreationTime(3401).Returns(new DateTime(2222, 1, 1, 0, 0, 0, DateTimeKind.Utc));
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.ConsoleLog(3401));
            Assert.AreEqual("Product server has been re-provisioned since build record '3401' was created.", ex.Message);
        }

        [Test]
        public void ConsoleLogServerNotReady()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<InvalidServerStatusException>(() => bundle.Controller.ConsoleLog(3403));
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetParameters [GET]

        [Test]
        public void GetParametersSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetParameters(3401);
            JsonAssert.AreEqual(BuildMocks.GetParameterDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetBuildsForComponent [POST]

        [Test]
        public void GetBuildsForComponentNotFoundTest()
        {
            var bundle = GetBundle();
            var request = new GetBuildsByComponentModel
            {
                Component = "invalid",
                Product = "test product short name 1501",
                Filters = new List<Filter>(),
                SortColumn = "test column",
                Skip = 0,
                Take = 10,
            };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.GetBuildsForComponent(request));
            Assert.AreEqual("Component 'invalid' with product 'test product short name 1501' not found.", ex.Message);
        }

        [Test]
        public void GetBuildsForComponentTest()
        {
            var bundle = GetBundle();
            var response = new BuildsForComponentDto
            {
                Builds = [],
                Columns = [],
                Count = 0,
            };
            bundle.BuildService.GetBuildsForComponent(1601, Arg.Any<GetBuildsByComponentModel>()).Returns(response);
            var request = new GetBuildsByComponentModel
            {
                Component = "test component config short name 1601",
                Product = "test product short name 1501",
                Filters = new List<Filter>(),
                SortColumn = "test column",
                Skip = 0,
                Take = 10,
            };
            var actual = bundle.Controller.GetBuildsForComponent(request);
            JsonAssert.AreEqual(response, actual);
        }

        #endregion

        #region Unit Tests for GetBuildsForComponentVersion [POST]

        [Test]
        public void GetBuildsForComponentVersionNotFoundTest()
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
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.GetBuildsForComponentVersion(request));
            Assert.AreEqual(
                "Component 'test component config short name 1601' with version 'test component version 1701' for product 'test product short name 1501' not found.",
                ex.Message
            );
        }

        [Test]
        public void GetBuildsForComponentVersionTest()
        {
            var bundle = GetBundle();
            var response = new BuildsForComponentDto
            {
                Builds = new List<MappedHighLevelBuildReportsForComponent>(),
                Columns = new List<TableColumn>(),
                Count = 0,
            };
            bundle
                .ComponentService.GetComponent(
                    "test product short name 1501",
                    "test component config short name 1601",
                    "test component version 1701"
                )
                .Returns(
                    new Component
                    {
                        ComponentId = 1701,
                        Active = 1,
                        ComponentConfig = new ComponentConfig { Active = true },
                    }
                );
            bundle.BuildService.GetBuildsForComponentVersion(1701, Arg.Any<GetBuildsByVersionModel>()).Returns(response);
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
            var actual = bundle.Controller.GetBuildsForComponentVersion(request);
            JsonAssert.AreEqual(response, actual);
        }

        #endregion

        #region Unit Tests for GetBuildByGuid [GET]

        [Test]
        public void GetBuildByGuidSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetBuildByGuid("test guid");
            JsonAssert.AreEqual(BuildMocks.GetBuildRecordDto(), actual);
        }

        #endregion

        #region Unit Tests for CleanUp [POST]

        [Test]
        public void CleanUpEmptyParameterTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.CleanUp(null));
            Assert.AreEqual("Invalid cleanup request", ex.Message);
        }

        [Test]
        public void CleanUpSuccess()
        {
            var bundle = GetBundle();
            var ids = new int[] { 1, 2, 3 };
            bundle.Controller.CleanUp(ids);
            bundle.BuildService.Received().CleanUp(ids, 1401);
        }

        #endregion

        #region Unit Tests for Create [POST]

        [Test]
        public void CreateProductDoesNotExistTest()
        {
            var bundle = GetBundle();
            var model = BuildRecordMocks.GetCreateBuildRecordModel(product_name: "invalid");
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Create(model));
            Assert.AreEqual("The product with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void CreateComponentDoesNotExistTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.Create(BuildRecordMocks.GetCreateBuildRecordModel("invalid component", "invalid version"))
            );
            Assert.AreEqual(
                "Product 'test product short name 1501' does not have a component with short name 'invalid component'.",
                ex.Message
            );
        }

        [Test]
        public void CreateInvalidTypeTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.Create(BuildRecordMocks.GetCreateBuildRecordModel(type: "Invalid"))
            );
            Assert.AreEqual("Type 'Invalid' is not recognized.", ex.Message);
        }

        [Test]
        public void CreateBuildNumberAlreadyExistsTest()
        {
            var bundle = GetBundle();
            bundle.ComponentService.CreateNewComponent(Arg.Any<Component>()).Returns(ComponentMocks.GetFlatComponent());
            bundle.BuildService.GetBuildRecord(1501, 1701, 100, null).Returns(BuildMocks.GetBuildRecord());
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.Create(BuildRecordMocks.GetCreateBuildRecordModel(type: "Default"))
            );
            Assert.AreEqual("The build record already exists for this component.", ex.Message);
        }

        [Test]
        public void CreatePackageNumberIsNullTest()
        {
            var bundle = GetBundle();
            bundle.ComponentService.CreateNewComponent(Arg.Any<Component>()).Returns(ComponentMocks.GetFlatComponent());
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.Create(BuildRecordMocks.GetCreateBuildRecordModel(type: "Package"))
            );
            Assert.AreEqual("Package number is required for type package.", ex.Message);
        }

        [Test]
        public void CreateBuildNumberDoesNotExistTest()
        {
            var bundle = GetBundle();
            bundle.ComponentService.CreateNewComponent(Arg.Any<Component>()).Returns(ComponentMocks.GetFlatComponent());
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.Create(BuildRecordMocks.GetCreateBuildRecordModel(build_number: 0, package_number: 10, type: "Package"))
            );
            Assert.AreEqual("A build with number '0' does not exist.", ex.Message);
        }

        [Test]
        public void CreatePackageAlreadyExistsTest()
        {
            var bundle = GetBundle();
            bundle.ComponentService.CreateNewComponent(Arg.Any<Component>()).Returns(ComponentMocks.GetFlatComponent());
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.Create(BuildRecordMocks.GetCreateBuildRecordModel(package_number: 10, type: "Package"))
            );
            Assert.AreEqual("A package with number '100.10' already exists.", ex.Message);
        }

        [Test]
        public void CreateInsufficientArtifactoryDataTest()
        {
            var bundle = GetBundle();
            bundle.ComponentService.CreateNewComponent(Arg.Any<Component>()).Returns(ComponentMocks.GetFlatComponent());
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.Create(
                    BuildRecordMocks.GetCreateBuildRecordModel(
                        build_number: 10,
                        package_number: 10,
                        type: "Build",
                        artifact_artifactory: ArtifactMocks.GetEmptyArtifactModel()
                    )
                )
            );
            Assert.AreEqual(
                "Please populate all ArtifactoryBuildURL, ArtifactoryServer, ArtifactoryURL and ArtifactsRoot for buildArtifactArtifactory.",
                ex.Message
            );
        }

        [Test]
        public void CreateInsufficientFileshareDataTest()
        {
            var bundle = GetBundle();
            bundle.ComponentService.CreateNewComponent(Arg.Any<Component>()).Returns(ComponentMocks.GetFlatComponent());
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.Create(
                    BuildRecordMocks.GetCreateBuildRecordModel(
                        build_number: 10,
                        package_number: 10,
                        type: "Build",
                        artifact_fileshare: ArtifactMocks.GetEmptyFileshareModel()
                    )
                )
            );
            Assert.AreEqual("Please populate both Server and RelativePath for buildArtifactFileshare.", ex.Message);
        }

        [Test]
        public void CreateSuccessWithFileshareTest()
        {
            var bundle = GetBundle();
            bundle.ComponentService.CreateNewComponent(Arg.Any<Component>()).Returns(ComponentMocks.GetFlatComponent());
            var model = BuildRecordMocks.GetCreateBuildRecordModel(
                build_number: 10,
                package_number: 10,
                type: "Build",
                artifact_fileshare: ArtifactMocks.GetFileshareModel()
            );
            var actual = bundle.Controller.Create(model);
            JsonAssert.AreEqual(
                new BuildNumberDto<int>
                {
                    BuildNumber = "10",
                    BuildRecordID = 3404,
                    PackageNumber = "",
                },
                actual
            );
        }

        [Test]
        public void CreateArtifactoryInstanceNotFoundTest()
        {
            var bundle = GetBundle();
            bundle.ComponentService.CreateNewComponent(Arg.Any<Component>()).Returns(ComponentMocks.GetFlatComponent());
            bundle.BuildService.GetBuildRecord(1501, 1701, 100, 10).Returns(BuildMocks.GetBuildRecord());
            var model = BuildRecordMocks.GetCreateBuildRecordModel(
                build_number: 10,
                package_number: 1,
                type: "Build",
                artifact_artifactory: ArtifactMocks.GetArtifactModel("invalid")
            );
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Create(model));
            Assert.AreEqual("Can't find an artifactory instance with url 'invalid'.", ex.Message);
        }

        [Test]
        public void CreateSuccessWithArtifactoryTest()
        {
            var bundle = GetBundle();
            var model = BuildRecordMocks.GetCreateBuildRecordModel(
                build_number: 10,
                package_number: 2,
                type: "Build",
                artifact_artifactory: ArtifactMocks.GetArtifactModel(),
                component_version: "1.0.0"
            );
            var product = ProductMocks.GetProductDto();
            // Regression test for PDSBUIL-3329. Make sure that we have the same version in multiple components.
            product.Components = new List<ComponentDto>
            {
                new ComponentDto
                {
                    Active = true,
                    ComponentID = 1701,
                    ComponentConfigId = 1601,
                    ComponentLongName = $"test component config long name 1601",
                    ComponentName = $"test component config short name 1601",
                    ComponentVersion = "1.0.0",
                    NextBuildNumber = 1,
                    ProductID = 1501,
                },
                new ComponentDto
                {
                    Active = true,
                    ComponentID = 1701,
                    ComponentConfigId = 1602,
                    ComponentLongName = $"test component config long name 1602",
                    ComponentName = $"test component config short name 1602",
                    ComponentVersion = "1.0.0",
                    NextBuildNumber = 1,
                    ProductID = 1501,
                },
            };
            bundle.ProductService.GetProductByShortName("test product short name 1501").Returns(product);
            var actual = bundle.Controller.Create(model);
            bundle
                .BuildService.Received()
                .SaveBuildData(
                    Arg.Any<BuildRecord>(),
                    Arg.Any<Bom>(),
                    Arg.Any<IEnumerable<BuildMilestonesRecord>>(),
                    Arg.Is<BuildArtifactArtifactory>(x =>
                        x.ArtifactoryBuildUrl == "test artifact build url"
                        && x.ArtifactoryInstanceId == 1001
                        && x.ArtifactoryUrl == "test artifact url"
                        && x.ArtifactsRoot == "test artifact root"
                    ),
                    null
                );
            JsonAssert.AreEqual(
                new BuildNumberDto<int>
                {
                    BuildNumber = "10",
                    BuildRecordID = 3404,
                    PackageNumber = "",
                },
                actual
            );
            bundle.ComponentService.DidNotReceive().CreateNewComponent(Arg.Any<Component>());
        }

        [Test]
        public void CreateNoProjectMappingFoundTest()
        {
            var bundle = GetBundle();
            var model = BuildRecordMocks.GetCreateBuildRecordModel(
                package_number: 1,
                type: "Build",
                artifact_artifactory: ArtifactMocks.GetArtifactModel()
            );
            model.BuildSystemName = "Ecm";
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Create(model));
            Assert.AreEqual(
                "Found a taxonomy mapper for build system 'Ecm' but could not find the product and component in Radar.",
                ex.Message
            );
        }

        [Test]
        public void CreateSuccessWithMappedProjectTest()
        {
            var bundle = GetBundle();
            var taxonomyMapper = Substitute.For<ITaxonomyMapper>();
            taxonomyMapper
                .Map(Arg.Any<TaxonomyMapperModel>())
                .Returns(
                    new TaxonomyMapperModel
                    {
                        Product = "test product short name 1501",
                        Component = "test component config short name 1601",
                    }
                );
            bundle.MapperFactory.CreateInstance("EcmMapper").Returns(taxonomyMapper);
            var model = BuildRecordMocks.GetCreateBuildRecordModel(
                build_number: 10,
                type: "Build",
                artifact_fileshare: new BuildArtifactFileshareModel { Server = "test", RelativePath = "test" }
            );
            model.BuildSystemName = "ecm";
            var actual = bundle.Controller.Create(model);
            bundle
                .BuildService.Received()
                .SaveBuildData(
                    Arg.Any<BuildRecord>(),
                    Arg.Any<Bom>(),
                    Arg.Is<IEnumerable<BuildMilestonesRecord>>(arg => arg.Count() == 2),
                    null,
                    null
                );
            JsonAssert.AreEqual(
                new BuildNumberDto<int>
                {
                    BuildNumber = "10",
                    BuildRecordID = 3404,
                    PackageNumber = "",
                },
                actual
            );
        }

        [Test]
        public void CreateSuccessWithImplicitMilestoneTest()
        {
            var bundle = GetBundle();
            var model = BuildRecordMocks.GetCreateBuildRecordModel(build_number: 10, type: "Build");
            model.BuildMilestone = "test milestone name 3603";
            var actual = bundle.Controller.Create(model);
            bundle
                .BuildService.Received()
                .SaveBuildData(
                    Arg.Any<BuildRecord>(),
                    Arg.Any<Bom>(),
                    Arg.Is<IEnumerable<BuildMilestonesRecord>>(arg => arg.Count() == 3),
                    null,
                    null
                );
            JsonAssert.AreEqual(
                new BuildNumberDto<int>
                {
                    BuildNumber = "10",
                    BuildRecordID = 3404,
                    PackageNumber = "",
                },
                actual
            );
        }

        #endregion

        #region Unit Tests for SetS3Copied [POST]

        [Test]
        public void SetS3CopiedSuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.SetS3Copied(3401);
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
            bundle.BuildService.Received().SetS3Copied(3401, 1401);
        }

        #endregion

        #region Unit Tests for Note [POST]

        [Test]
        public void NoteTest()
        {
            var bundle = GetBundle();
            bundle.Controller.Note(new BuildNoteModel { BuildRecordId = 3401, Note = "test note" });
            bundle.BuildService.Received().SetComment(3401, "test note");
        }

        #endregion
    }
}

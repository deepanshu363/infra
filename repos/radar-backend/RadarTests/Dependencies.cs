using System.Linq.Expressions;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Time.Testing;
using MimeKit;
using NSubstitute;
using RabbitMQ.Client;
using RadarBackend.Actions;
using RadarBackend.Actions.impl;
using RadarBackend.Aws;
using RadarBackend.Configuration;
using RadarBackend.Controllers;
using RadarBackend.Data;
using RadarBackend.Libraries;
using RadarBackend.Libraries.impl;
using RadarBackend.Mappers;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Local.Docker;
using RadarBackend.Models.Local.Github;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Local.Job;
using RadarBackend.Models.Local.Notification;
using RadarBackend.Models.Local.Provision;
using RadarBackend.Models.Local.QwietAi;
using RadarBackend.Models.Local.Servers;
using RadarBackend.Models.Local.Signing;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Local.Trigger;
using RadarBackend.Queue;
using RadarBackend.Queue.impl;
using RadarBackend.Repositories;
using RadarBackend.Repositories.impl;
using RadarBackend.Security;
using RadarBackend.Services;
using RadarBackend.Services.impl;
using RadarBackend.Validators;

namespace RadarTests
{
    public class Dependencies
    {
        public static ServiceProvider Register()
        {
            var services = new ServiceCollection();

            // Mock http context
            var accessor = Substitute.For<IHttpContextAccessor>();
            accessor.HttpContext.Returns(new DefaultHttpContext());
            services.AddSingleton(accessor);

            // Mock message queue connection factory
            services.AddTransient<MessageQueueConnectionFactory>();
            services.AddSingleton<IConnectionFactory, MessageQueueConnectionFactory>();

            // Mock database
            services.AddScoped<BaseContext, MockContext>();

            // Mock time provider
            services.AddScoped<TimeProvider, FakeTimeProvider>();

            // Repositories to wire the mock database into
            services.AddTransient<ArtifactoryInstanceRepository>();
            services.AddTransient<ArtifactsRepository>();
            services.AddTransient<BuildSystemsMappingRepository>();
            services.AddTransient<ComponentRepository>();
            services.AddTransient<GithubInstanceRepository>();
            services.AddTransient<MembershipRepository>();
            services.AddTransient<ProductRepository>();
            services.AddTransient<QwietAiRepository>();
            services.AddTransient<SigningRepository>();
            services.AddTransient<ProtexRepository>();

            // Loggers
            services.AddSingleton(Substitute.For<ILogger<BackendHelper>>());
            services.AddSingleton(Substitute.For<ILogger<BuildController>>());
            services.AddSingleton(Substitute.For<ILogger<ComponentController>>());
            services.AddSingleton(Substitute.For<ILogger<BuildService>>());
            services.AddSingleton(Substitute.For<ILogger<CredentialController>>());
            services.AddSingleton(Substitute.For<ILogger<EmailService>>());
            services.AddSingleton(Substitute.For<ILogger<NotificationService>>());
            services.AddSingleton(Substitute.For<ILogger<ProvisioningService>>());
            services.AddSingleton(Substitute.For<ILogger<SetRetainPermanentlyFlag>>());
            services.AddSingleton(Substitute.For<ILogger<TagGithub>>());
            services.AddSingleton(Substitute.For<ILogger<TriggerAvScan>>());
            services.AddSingleton(Substitute.For<ILogger<TriggerJob>>());

            // Mocks of repositories
            var artifactoryInstanceRepository = Substitute.For<IArtifactoryInstanceRepository>();
            artifactoryInstanceRepository
                .GetArtifactoryInstanceByName("test instance 1001")
                .Returns(ArtifactMocks.GetArtifactoryInstance());
            artifactoryInstanceRepository.GetArtifactoryInstanceByUrl("test url 1001").Returns(ArtifactMocks.GetArtifactoryInstance());
            artifactoryInstanceRepository.GetActiveArtifactoryInstances().Returns(ArtifactMocks.GetArtifactoryInstances());
            services.AddSingleton(artifactoryInstanceRepository);

            var artifactsRepository = Substitute.For<IArtifactsRepository>();
            artifactsRepository.Get(3401).Returns(ArtifactMocks.GetFlatScannedArtifacts());
            services.AddSingleton(artifactsRepository);

            var buildConfigurationRepository = Substitute.For<IBuildConfigurationRepository>();
            buildConfigurationRepository.ValueExists("test value key 4201").Returns(true);
            buildConfigurationRepository.GetValue("test value key 4201").Returns(BuildConfigurationMocks.GetValue());
            buildConfigurationRepository.GetValues().Returns(BuildConfigurationMocks.GetFlatValues());
            buildConfigurationRepository.GroupExists("test group name 4101").Returns(true);
            buildConfigurationRepository.GetGroupByName("test group name 4101").Returns(BuildConfigurationMocks.GetGroup());
            buildConfigurationRepository.GetGroups().Returns(BuildConfigurationMocks.GetGroups());
            buildConfigurationRepository.GetValuesForGroup("test group name 4101").Returns(BuildConfigurationMocks.GetValuesDictionary());
            services.AddSingleton(buildConfigurationRepository);

            var buildSystemJobRepository = Substitute.For<IBuildSystemJobRepository>();
            buildSystemJobRepository.GetJob(2601).Returns(BuildSystemJobMocks.GetFlatJob());
            buildSystemJobRepository.GetJob(1601, "test job name 2601").Returns(BuildSystemJobMocks.GetFlatJob());
            buildSystemJobRepository.GetJobs(Arg.Any<Expression<Func<FlatJob, bool>>>()).Returns(BuildSystemJobMocks.GetFlatJobs());
            buildSystemJobRepository.CreateJob(Arg.Any<BuildSystemJob>()).Returns(2604);
            services.AddSingleton(buildSystemJobRepository);

            var buildSigningRepository = Substitute.For<IBuildSigningRepository>();
            buildSigningRepository.createBuildSigning(Arg.Any<BuildSigning>());
            services.AddSingleton(buildSigningRepository);

            var buildSystemMappingRepository = Substitute.For<IBuildSystemsMappingRepository>();
            buildSystemMappingRepository
                .GetBuildSystemsMapping("test value 1201", "test name 1301")
                .Returns(BuildSystemMappingMocks.GetBuildSystemMapping());
            services.AddSingleton(buildSystemMappingRepository);

            var bomRepository = Substitute.For<IBomRepository>();
            bomRepository.GetNumberOfUpstreamDependencies(3401).Returns(7);
            bomRepository.GetNumberOfDownstreamDependencies(3401).Returns(8);
            bomRepository.GetSourceCode(3501).Returns(SourceCodeMocks.GetFlatSourceCode(3501));
            bomRepository
                .GetOrbitDependenciesByBuildId(3401, true, 0)
                .Returns(
                    new List<OrbitDependency>
                    {
                        new OrbitDependency { DependencyBuildRecord = new BuildRecord { BuildRecordId = 3402 } },
                        new OrbitDependency
                        {
                            DependencyBuildRecord = new BuildRecord { BuildRecordId = 3403, RetainPermanently = 1 },
                        },
                    }
                );
            bomRepository.GetOrbitDependenciesByBuildId(3402, true, 0).Returns(new List<OrbitDependency>());
            bomRepository.GetBomByBuildId(3401).Returns(BomMocks.GetBom());
            bomRepository.GetEcmDependenciesByBuildId(3401).Returns(BomMocks.GetEcmDependencies());
            bomRepository.DoesBomExist(3401).Returns(true);
            bomRepository.IsBomLocked(3401).Returns(true);
            bomRepository.LookupBomId(3401).Returns(5101);
            bomRepository.GetArtifactoryDependenciesByBuildId(3401).Returns(BomMocks.GetFlatArtifactroryDependencies());
            bomRepository.GetEcmDependenciesByBuildId(3401).Returns(BomMocks.GetEcmDependencies());
            bomRepository.GetFlatOrbitDependenciesByBuildId(3401, true).Returns(BomMocks.GetFlatOrbitDependencies());
            bomRepository.GetFlatOrbitDependenciesByBuildId(3401, false).Returns(BomMocks.GetFlatOrbitDependencies());
            bomRepository.GetCodeExports(3401, Arg.Any<Func<FlatCodeExport, bool>>()).Returns(BomMocks.GetFlatGitCheckouts());
            bomRepository
                .GetSymbolTransactions(3401)
                .Returns(new List<SymbolTransaction> { new SymbolTransaction { TransactionId = "123-456-789" } });
            bomRepository.GetWhitelistExclusionFilesByBuildRecordID(3401).Returns(new List<string> { "*test.zip", "any_*_match" });
            services.AddSingleton(bomRepository);

            var buildRepository = Substitute.For<IBuildRepository>();
            buildRepository.CreateBuildNode(Arg.Any<NodeModel>(), 1401).Returns(8204);
            buildRepository.GetBuildByGuid("test guid").Returns(BuildMocks.GetFlatBuildRecord());
            buildRepository.GetBuildLogs(3401).Returns(BuildLogMocks.GetLogs());
            buildRepository.GetBuildMilestoneById(3601).Returns(BuildMilestoneMocks.GetMilestone(3601));
            buildRepository.GetBuildMilestoneById(3602).Returns(BuildMilestoneMocks.GetMilestone(3602));
            buildRepository.GetBuildMilestoneByName("test milestone name 3601").Returns(BuildMilestoneMocks.GetMilestone());
            buildRepository.GetBuildMilestoneByName("test milestone name 3602").Returns(BuildMilestoneMocks.GetMilestone(3602));
            buildRepository.GetBuildMilestoneHistory(3401).Returns(BuildMilestoneMocks.GetFlatRecords());
            buildRepository.GetBuildMilestoneId("test milestone name 3601").Returns(3601);
            buildRepository.GetBuildMilestoneId("test milestone name 3602").Returns(3602);
            buildRepository.GetBuildMilestoneName(3601).Returns("test milestone name 3601");
            buildRepository.GetBuildMilestoneName(3602).Returns("test milestone name 3602");
            buildRepository.GetBuildMilestonePromotionState(3601).Returns(420);
            buildRepository.GetBuildMilestones().Returns(BuildMilestoneMocks.GetMilestones());
            buildRepository.GetBuildMilestones(1701).Returns(BuildMilestoneMocks.GetMilestoneInfos());
            buildRepository.GetBuildNodeById(8201).Returns(BuildNodeMocks.GetNode());
            buildRepository.GetBuildParameters(3401).Returns(BuildMocks.GetParameters());
            buildRepository.GetBuildRecord(1501, 1701, 10, 20).Returns(BuildMocks.GetBuildRecord());
            buildRepository.GetBuildRecord(1701, 10, 2, Arg.Any<List<string>>()).Returns(BuildMocks.GetFlatBuildRecord());
            buildRepository.GetBuildRecord(3401).Returns(BuildMocks.GetFlatBuildRecord());
            buildRepository.GetBuildRecordByBuildRecordId(3401).Returns(BuildMocks.GetBuildRecord());
            buildRepository.GetBuildRecordByTaxonomyAndBuildNumber(1501, 1701, 10).Returns(BuildRecordMocks.GetBuildRecord());
            buildRepository
                .GetBuildRecordByTaxonomyAndBuildNumber(1501, 1701, 20)
                .Returns(BuildRecordMocks.GetBuildRecord(3401, 3601, 1501, 1701, 1401, "BuildAndPackage"));
            buildRepository
                .GetBuildRecordByTaxonomyBuildNumberBranch(1501, 1701, "100", "test branch")
                .Returns(BuildRecordMocks.GetBuildRecord());
            buildRepository.GetLatestBuildRecordByComponentProduct(1501, 1701, 3601).Returns(BuildMocks.GetLatestBuildRecord());
            buildRepository.GetHighestPromotionStateBuild(1501, 1701).Returns(BuildMocks.GetLatestBuildRecordWithPromotionState());
            buildRepository
                .GetBuildRecordWithComponentAndMilestoneInfos(
                    Arg.Any<IEnumerable<RadarBackend.Models.Entities.Component>>(),
                    Arg.Any<List<string>>(),
                    Arg.Any<int>()
                )
                .Returns(BuildMocks.GetBuildRecordWithMilestones());
            buildRepository.GetBuildStepId(3401, "test step name 3401").Returns(5901);
            buildRepository.GetLatestBuildMilestones(20, Arg.Any<List<string>>()).Returns(BuildMocks.GetBuildRecordWithMilestones());
            buildRepository.GetLatestBuildRecordByMilestone(1501, 1701, Arg.Any<BuildMilestone>()).Returns(BuildMocks.GetBuildRecord());
            buildRepository.GetLatestPackageByComponentAndBuildNumber(1701, Arg.Any<int>()).Returns(new BuildRecord { PackageNumber = 1 });
            buildRepository
                .GetLatestPromotedBuilds(20, 10, Arg.Any<IEnumerable<string>>())
                .Returns(BuildMocks.GetBuildRecordWithMilestones());
            buildRepository.GetNextBuild(3401, 1701).Returns(new BuildRecord { Branch = "test next branch", BuildNumber = 101 });
            buildRepository.GetNextBuildNumber(1701).Returns(101);
            buildRepository
                .GetPreviousBuild(3401, 1701)
                .Returns(
                    new BuildRecord
                    {
                        Branch = "test prev branch",
                        BuildNumber = 99,
                        PackageNumber = 10,
                    }
                );
            buildRepository.GetWhitelistingStatusByName("test name").Returns(WhitelistingMocks.GetStatus());
            buildRepository.SaveBuildRecord(Arg.Any<BuildRecord>()).Returns(3404);
            buildRepository
                .SearchBuildRecord(
                    1501,
                    1701,
                    10,
                    "test build type",
                    "test package type",
                    20,
                    true,
                    Arg.Any<BuildMilestone>(),
                    Arg.Any<List<string>>()
                )
                .Returns(BuildMocks.GetFlatBuildRecord());
            buildRepository.SetRetainPermanentlyFlag(3401, false).Returns(BuildMilestoneMocks.GetFlatAction());
            buildRepository.SetRetainPermanentlyFlag(3402, true).Returns(BuildMilestoneMocks.GetFlatAction(type: "Warning"));
            buildRepository
                .GetBuildRecords(
                    Arg.Any<string>(),
                    Arg.Any<string>(),
                    Arg.Any<List<string>>(),
                    Arg.Any<string>(),
                    Arg.Any<int?>(),
                    Arg.Any<int?>(),
                    Arg.Any<bool>(),
                    Arg.Any<int>(),
                    Arg.Any<bool>(),
                    Arg.Any<int?>(),
                    Arg.Any<bool>(),
                    Arg.Any<int?>()
                )
                .Returns(BuildMocks.GetBuildRecordWithMilestones());
            buildRepository
                .CancelAllBuildsForProduct(Arg.Is<Product>(p => p.ProductId == 1501))
                .Returns(new List<BuildRecord> { BuildMocks.GetBuildRecord() });
            buildRepository.CancelAllBuildsForProduct(Arg.Is<Product>(p => p.ProductId == 1601)).Returns(new List<BuildRecord>());

            services.AddSingleton(buildRepository);

            var codeCoverageRepository = Substitute.For<ICodeCoverageRepository>();
            codeCoverageRepository.GetCodeCoverageResults(3401).Returns(CodeCoverageMocks.GetFlatResults());
            codeCoverageRepository.GetCodeCoverageTool("test coverage tool").Returns(CodeCoverageMocks.GetTool());
            services.AddSingleton(codeCoverageRepository);

            var componentRepository = Substitute.For<IComponentRepository>();
            componentRepository.getComponentById(1701).Returns(ComponentMocks.GetComponent());
            componentRepository
                .getComponentByNameAndVersion("test component config short name 1601", "test component version 1701")
                .Returns(ComponentMocks.GetComponent());
            componentRepository
                .getComponentByProductIdAndNameAndVersion(1501, "test component config short name 1601", "test component version 1701")
                .Returns(ComponentMocks.GetComponent());
            componentRepository.GetAllActiveComponents().Returns(ComponentMocks.GetFlatComponents());
            componentRepository
                .GetComponent("test product short name 1501", "test component config short name 1601", "test component version 1701")
                .Returns(ComponentMocks.GetComponent());
            componentRepository
                .GetComponentId("test product short name 1501", "test component config short name 1601", "test component version 1701")
                .Returns(1701);
            componentRepository
                .GetComponentId("test product short name 1501", "test component config short name 1602", "test component version 1702")
                .Returns(1702);
            componentRepository
                .GetComponentConfig("test product short name 1501", "test component config short name 1601")
                .Returns(ComponentMocks.GetComponentConfig());
            componentRepository.getComponentConfigById(1601).Returns(ComponentMocks.GetComponentConfig());
            componentRepository
                .getComponentConfigByProductIdAndName(1501, "test component config short name 1601")
                .Returns(ComponentMocks.GetComponentConfig());
            componentRepository
                .getComponentConfigByProductIdAndName(1501, "test component config short name 1602")
                .Returns(ComponentMocks.GetComponentConfig(1602));
            componentRepository
                .getComponentConfigByProductIdAndLongName(1501, "test component config long name 1601")
                .Returns(ComponentMocks.GetComponentConfig());
            componentRepository.getComponentConfigsByProductId(1501).Returns(ComponentMocks.GetComponentConfigs());
            componentRepository.GetComponentsByConfigId(1601).Returns(ComponentMocks.GetFlatComponents());
            componentRepository
                .getComponentByConfigIdAndVersion(1602, "test component version 1701")
                .Returns(ComponentMocks.GetComponent(1701));
            componentRepository
                .getComponentByConfigIdAndVersion(1602, "test component version 1702")
                .Returns(ComponentMocks.GetComponent(1702));
            componentRepository.GetComponentsByName("test component config short name 1601").Returns(ComponentMocks.GetFlatComponents());
            componentRepository.GetComponentsByProductId(1501).Returns(ComponentMocks.GetFlatComponents());
            componentRepository
                .getComponentByProductIdAndName(1501, "test component config short name 1601")
                .Returns(ComponentMocks.GetComponent());
            componentRepository.CreateNewComponent(Arg.Any<Component>()).Returns(ComponentMocks.GetFlatComponent());
            componentRepository.CreateNewComponentConfig(Arg.Any<ComponentConfig>()).Returns(ComponentMocks.GetComponentConfig());
            componentRepository.UpdateComponent(Arg.Any<Component>()).Returns(ComponentMocks.GetComponent());
            componentRepository.UpdateComponentConfig(Arg.Any<ComponentConfig>()).Returns(ComponentMocks.GetComponentConfig());
            componentRepository.GetComponentsForNavigation().Returns(ComponentMocks.GetNavigation());
            componentRepository.GetConfigByComponentId(1701).Returns(ComponentMocks.GetComponentConfig());
            services.AddSingleton(componentRepository);

            var coverityRepository = Substitute.For<ICoverityRepository>();
            coverityRepository.GetFailureCount(3401).Returns(5);
            services.AddSingleton(coverityRepository);

            var credentialConfigRepository = Substitute.For<ICredentialConfigRepository>();
            services.AddSingleton(credentialConfigRepository);

            var dockerImageRepository = Substitute.For<IDockerImageRepository>();
            dockerImageRepository.CreateImage(Arg.Any<DockerImage>()).Returns(DockerMocks.GetFlatImages());
            dockerImageRepository.UpdateImage(Arg.Any<DockerImage>()).Returns(DockerMocks.GetFlatImages());
            dockerImageRepository.GetNodes().Returns(DockerMocks.GetNodes());
            dockerImageRepository.GetImage(2901).Returns(DockerMocks.GetImage());
            dockerImageRepository.GetImages(Arg.Any<Expression<Func<FlatDockerImage, bool>>>()).Returns(DockerMocks.GetFlatImages());
            dockerImageRepository.GetNodeByKey("centos").Returns(DockerMocks.GetNode());
            dockerImageRepository.GetLabels(2901).Returns("test_label_1 test_label_2");
            services.AddSingleton(dockerImageRepository);

            var githubInstanceRepository = Substitute.For<IGithubInstanceRepository>();
            githubInstanceRepository.Get(1101).Returns(GithubMocks.GetInstance());
            githubInstanceRepository.Get("test instance 1101").Returns(GithubMocks.GetInstance());
            githubInstanceRepository.GetAll().Returns(GithubMocks.GetGithubInstances());
            services.AddSingleton(githubInstanceRepository);

            var interopRepository = Substitute.For<IInterOpRepository>();
            interopRepository.InterOpTestRecordExists(5501).Returns(true);
            interopRepository.GetInterOpTestResultsByBuildId(3401).Returns(InteropMocks.GetFlatTestRecords());
            interopRepository.GetInterOpTestSuiteId(5501, "test suite name 5601").Returns(5601);
            interopRepository.SaveInterOpTestRecord(Arg.Any<InterOpTestRecord>()).Returns(5504);
            interopRepository.GetInterOpTestRecordByBuildRecordId(3401).Returns([InteropMocks.GetTestRecord()]);
            services.AddSingleton(interopRepository);

            var jobTriggerConfigRepository = Substitute.For<IJobTriggerConfigRepository>();
            jobTriggerConfigRepository
                .getJobTriggerConfigs(Arg.Any<Expression<Func<FlatTrigger, bool>>>())
                .Returns(JobTriggerMocks.GetMockFlatTriggers());
            jobTriggerConfigRepository.anyJobTriggerConfigByJobId(3901).Returns(true);
            jobTriggerConfigRepository.deleteJobTriggerConfigById(3901);
            jobTriggerConfigRepository.Exists(3901).Returns(true);
            jobTriggerConfigRepository.ExistsInProduct(3901, "test", 1601).Returns(true);
            jobTriggerConfigRepository.getAllParameterConfigs().Returns(JobTriggerMocks.GetMockConfigs());
            jobTriggerConfigRepository
                .getJobTriggerConfigs(Arg.Any<Expression<Func<FlatTrigger, bool>>>())
                .Returns(JobTriggerMocks.GetMockFlatTriggers());
            jobTriggerConfigRepository.createJobTriggerConfig(JobTriggerMocks.GetConfig(0)).Returns(3904);
            jobTriggerConfigRepository.getJobTriggerConfigsByComponentId(1701).Returns(JobTriggerMocks.GetConfigs());
            services.AddSingleton(jobTriggerConfigRepository);

            var membershipRepository = Substitute.For<IMembershipRepository>();
            membershipRepository.AdminWillExistAfterRemoval(1501, Arg.Any<int[]>()).Returns(true);
            membershipRepository.AdminWillExistAfterUpdate(1501, 1401).Returns(true);
            membershipRepository.GetUser(1401).Returns(UserMocks.GetUser());
            membershipRepository.GetUser("test user name 1401").Returns(UserMocks.GetUser());
            membershipRepository.GetUser("test user name 1405").Returns(UserMocks.GetUser(1405, is_service_account: true));
            membershipRepository.GetUserByBuildSystemLogin("testLogin").Returns(UserMocks.GetUser(1405));
            membershipRepository.GetUserByWWID("test user wwid 1401").Returns(UserMocks.GetUser());
            membershipRepository.GetUsers().Returns(UserMocks.GetUsers());
            membershipRepository.GetLDAPUsersByIds(Arg.Any<int[]>()).Returns(UserMocks.GetUsers());
            membershipRepository.GetProductGroupCounts().Returns(UserMocks.GetFlatProductGroupCounts());
            membershipRepository.GetGroupCounts().Returns(UserMocks.GetFlatUserGroupCounts());
            membershipRepository.GetGroupById(2001).Returns(UserMocks.GetFlatUserGroup());
            membershipRepository.GetGroupByName("test group name 2001").Returns(UserMocks.GetFlatUserGroup());
            membershipRepository.GetProductGroupById(2101).Returns(UserMocks.GetFlatProductGroup());
            membershipRepository.GetProductGroupByName("test product group name 2101").Returns(UserMocks.GetFlatProductGroup());
            membershipRepository.GetUsersInProduct(1501).Returns(UserMocks.GetFlatProductUsers());
            membershipRepository.SaveUser(Arg.Any<User>()).Returns(x => x.Arg<User>());
            membershipRepository.SaveGroup(Arg.Any<Group>()).Returns(2004);
            membershipRepository.AddUsersToGroup(Arg.Any<int[]>(), 2001, 1401).Returns(true);
            membershipRepository.RemoveUsersFromGroup(Arg.Any<int[]>(), 2001).Returns(true);
            membershipRepository.AddUsersToProduct(Arg.Any<int[]>(), 1501, 1401).Returns(true);
            membershipRepository.RemoveUsersFromProduct(Arg.Any<int[]>(), 1501).Returns(true);
            membershipRepository.SaveProductGroup(Arg.Any<ProductGroup>()).Returns(2104);
            membershipRepository.UpdateProductGroupUser(1402, 1501, 2101, 1401).Returns(true);
            services.AddSingleton(membershipRepository);

            var notificationRepository = Substitute.For<INotificationRepository>();
            notificationRepository.GetNotification("test notification name").Returns(NotificationMocks.GetNotification());
            notificationRepository.GetNotification(2701).Returns(NotificationMocks.GetNotification());
            notificationRepository.GetSubscription(1501, 2701).Returns(NotificationMocks.GetSubscription());
            notificationRepository.ManageSubscription(1501, 2701, "test@trellix.com").Returns(NotificationMocks.GetFlatSubscription());
            notificationRepository.ManageSubscription(1501, 2701, "").Returns(NotificationMocks.GetFlatSubscription(string.Empty));
            notificationRepository.GetSubscriptions(1501).Returns(NotificationMocks.GetFlatSubscriptions());
            services.AddSingleton(notificationRepository);

            var productRepository = Substitute.For<IProductRepository>();
            productRepository.CreateProduct(Arg.Any<Product>()).Returns(1504);
            productRepository.GetAllActiveProducts().Returns(ProductMocks.GetProducts());
            productRepository.GetProductById(1501).Returns(ProductMocks.GetProduct(1501));
            productRepository.GetProductById(1502).Returns(ProductMocks.GetProduct(1502));
            productRepository.GetProductId("invalid").Returns(-1);
            productRepository.GetProductId("test product short name 1501").Returns(1501);
            productRepository.GetProducts(Arg.Any<Expression<Func<FlatProduct, bool>>>()).Returns(ProductMocks.GetFlatProducts());
            productRepository.GetProductByShortName("test product short name 1501").Returns(ProductMocks.GetProduct());
            productRepository.GetProductByShortName("invalidProduct").Returns(p => null);
            productRepository.GetProductByLongName("test product long name 1501").Returns(ProductMocks.GetProduct());
            productRepository.GetServers(1501).Returns(ServerMocks.GetServers());
            productRepository.GetServerStatus(1501).Returns("ready");
            productRepository.ProductExistsById(1501).Returns(true);
            productRepository.ProductExistsByShortName("test product short name 1501").Returns(true);
            services.AddSingleton(productRepository);

            var protexRepository = Substitute.For<IProtexRepository>();
            protexRepository.GetProtexResultsCount(3401).Returns(6);
            services.AddSingleton(protexRepository);

            var provisioningRepository = Substitute.For<IProvisioningRepository>();
            provisioningRepository.CreateServer(Arg.Any<Server>()).Returns(x => x.ArgAt<Server>(0).ProductId + 300);
            provisioningRepository.GetServer(1801).Returns(ServerMocks.GetServer());
            provisioningRepository.GetServer(1802).Returns(new Server());
            provisioningRepository.GetServer(1803).Returns(ServerMocks.GetServer(1803));
            provisioningRepository.GetServer(1804).Returns(ServerMocks.GetServer(1804));
            provisioningRepository.GetServer(1805).Returns(ServerMocks.GetServer(1805));
            provisioningRepository.GetServer(1806).Returns(ServerMocks.GetServer(1806, 1502));
            provisioningRepository.GetServerStatus(1801).Returns("ready");
            provisioningRepository.GetServerStatus(1802).Returns("ready");
            provisioningRepository.GetServerStatus(1803).Returns("invalid");
            provisioningRepository.GetServerStatus(1804).Returns("configuring");
            provisioningRepository.GetServerStatus(1805).Returns("none");
            provisioningRepository.GetServerCreationTime(3401).Returns(new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc));
            services.AddSingleton(provisioningRepository);

            var protextRepository = Substitute.For<IProtexRepository>();
            protextRepository.GetProtexResults(3403).Returns([ProtexMocks.GetProtexResult(4503, 3403)]);
            services.AddSingleton(protextRepository);

            var qwietAiRepository = Substitute.For<IQwietAiRepository>();
            qwietAiRepository.GetScanCount(3401).Returns(3);
            qwietAiRepository.GetScans(3401).Returns(QwietAiMocks.GetFlatQwietAiScans(3401));
            qwietAiRepository.Create(Arg.Any<QwietAiScan>()).Returns(QwietAiMocks.GetQwietAiScan(3301, 3401, 3501));
            services.AddSingleton(qwietAiRepository);

            var serverRepository = Substitute.For<IServerRepository>();
            serverRepository.GetScriptByName("test script name 3101").Returns(JenkinsMocks.GetScript(3101));
            serverRepository.GetScriptByName("test script name 3102").Returns(JenkinsMocks.GetScript(3102));
            serverRepository.GetScriptByName("test script name 3109").Returns(JenkinsMocks.GetScript(3109));
            serverRepository.GetAllScripts().Returns(JenkinsMocks.GetScripts());
            serverRepository.GetServerToken("test product short name 1501").Returns("MOCK_TOKEN");
            serverRepository.GetServerToken("test product short name 1502").Returns("MOCK_TOKEN");
            services.AddSingleton(serverRepository);

            var signingRepository = Substitute.For<ISigningRepository>();
            signingRepository.CreateCertificate(Arg.Any<Certificate>()).Returns(SigningMocks.GetCertificate(3705));
            signingRepository.CreateConfig(Arg.Any<SigningTypeConfig>()).Returns(SigningMocks.GetFlatSigningConfig(4005));
            signingRepository
                .CreateService(Arg.Any<RadarBackend.Models.Entities.SigningService>())
                .Returns(SigningMocks.GetSigningService(3805));
            signingRepository.CreateType(Arg.Any<SigningType>()).Returns(SigningMocks.GetFlatSigningType(3905));
            signingRepository.GetCertificates().Returns(SigningMocks.GetCertificates());
            signingRepository.GetCertificate(3701).Returns(SigningMocks.GetCertificate(3701));
            signingRepository.GetCertificate("test").Returns(SigningMocks.GetCertificate(3701));
            signingRepository.GetConfig(Arg.Any<int>()).Returns(SigningMocks.GetSigningTypeConfig(4001));
            signingRepository.GetServiceByType("sha2").Returns(SigningMocks.GetSigningService(3801));
            signingRepository
                .GetTypeConfigs(Arg.Any<Expression<Func<FlatSigningConfig, bool>>>())
                .Returns(SigningMocks.GetFlatSigningConfigs());
            signingRepository.GetService(3801).Returns(SigningMocks.GetSigningService(3801));
            signingRepository.GetType(3901).Returns(SigningMocks.GetSigningType(3901));
            signingRepository.GetType("test").Returns(SigningMocks.GetFlatSigningType(3901));
            signingRepository
                .UpdateCertificate(Arg.Any<UpdateCertificateModel>(), Arg.Any<int>())
                .Returns(SigningMocks.GetCertificate(3701));
            signingRepository
                .UpdateConfig(Arg.Any<UpdateSigningConfigModel>(), Arg.Any<int>())
                .Returns(SigningMocks.GetFlatSigningConfig(4001));
            signingRepository
                .UpdateService(Arg.Any<UpdateSigningServiceModel>(), Arg.Any<int>())
                .Returns(SigningMocks.GetSigningService(3801));
            signingRepository.UpdateType(Arg.Any<UpdateSigningTypeModel>(), Arg.Any<int>()).Returns(SigningMocks.GetFlatSigningType(3901));
            signingRepository.GetServices().Returns(SigningMocks.GetSigningServices());
            signingRepository.GetTypes().Returns(SigningMocks.GetFlatSigningTypes());
            services.AddSingleton(signingRepository);

            var systemRepository = Substitute.For<ISystemRepository>();
            systemRepository.CheckForValidPlatformValue("test platform", 10).Returns(true);
            systemRepository.DoesEnumerateExistByDomainAndText(11, "test value").Returns(true);
            systemRepository.DoesEnumerateExistByDomainAndText(11, "Build").Returns(true);
            systemRepository.GetEnumerateExistByDomainAndText(11, "test value").Returns(EnumerateMocks.GetEnumerate());
            systemRepository.GetEnumerateExistByDomainAndText(11, "Build").Returns(EnumerateMocks.GetEnumerate());
            systemRepository.GetEnumeratesByDomain(14).Returns(EnumerateMocks.GetEnumerates());
            systemRepository.GetEnumeratesByDomain(8101).Returns(EnumerateMocks.GetEnumerates());
            services.AddSingleton(systemRepository);

            var testRepository = Substitute.For<ITestRepository>();
            testRepository.GetTestSuite("test suite name", 5201).Returns(TestMocks.GetTestSuite());
            testRepository.UpdateTestResult(5201, "test result").Returns(true);
            services.AddSingleton(testRepository);

            var verdirRepository = Substitute.For<IVerDirRepository>();
            verdirRepository.GetFailureCount(3401).Returns(4);
            verdirRepository.VerdirResultsExist(3401).Returns(true);
            services.AddSingleton(verdirRepository);

            // Mocks of services
            var artifactoryInstanceService = Substitute.For<IArtifactoryInstanceService>();
            artifactoryInstanceService.GetArtifactoryInstanceByUrl("test url 1001").Returns(ArtifactMocks.GetArtifactoryInstance());
            artifactoryInstanceService
                .GetArtifactoryInstanceByName("test instance 1001")
                .Returns(ArtifactMocks.GetArtifactoryInstanceDto());
            artifactoryInstanceService.GetActiveArtifactoryInstances().Returns(ArtifactMocks.GetArtifactoryInstancesDto());
            services.AddSingleton(artifactoryInstanceService);

            var avScanService = Substitute.For<IAvScanService>();
            avScanService.TriggerScan(3401).Returns("test job id");
            services.AddSingleton(avScanService);

            var artifactsService = Substitute.For<IArtifactsService>();
            artifactsService.Get(3401).Returns(ArtifactMocks.GetScannedArtifactsDto());
            services.AddSingleton(artifactsService);

            var authService = Substitute.For<IAuthService>();
            authService.AuthenticateUserLDAP("test user name 1401", "test user password 1401").Returns(UserMocks.GetModel());
            authService.HashAndSaltPassword("test user password 1401", Arg.Any<string>()).Returns("invalid");
            authService.HashAndSaltPassword("test user password 1402", Arg.Any<string>()).Returns("test user password 1402");
            services.AddSingleton(authService);

            var awsConfiguration = Substitute.For<IAwsConfiguration>();
            awsConfiguration.RadarEnvironment.Returns("test aws environment");
            awsConfiguration.AvScanJobDefinition.Returns("test aws job definition");
            awsConfiguration.AvScanJobQueue.Returns("test aws job queue");
            services.AddSingleton(awsConfiguration);

            var awsBatchJob = Substitute.For<IAwsBatchJob>();
            awsBatchJob
                .AvScan(3401, 1501, "test product short name 1501", "test component config short name 1601", "0.0.0")
                .Returns("test job id");
            services.AddSingleton(awsBatchJob);

            var awsSecretService = Substitute.For<IAwsSecretService>();
            services.AddSingleton(awsSecretService);

            var bomService = Substitute.For<IBomService>();
            bomService.GetDependencyGraph(3401, Arg.Any<int>()).Returns(GraphMocks.GetGraph());
            bomService.GetBom(3401).Returns(BomMocks.GetBomDto());
            bomService.GetExternalBom(3401).Returns(BomMocks.GetExternalBomDto());
            bomService.DoesBomExist(3401).Returns(true);
            bomService.DoesBomExist(3402).Returns(true);
            bomService.GetBomByBuildId(3401).Returns(BomMocks.GetBom());
            bomService.GetBomByBuildId(3402).Returns(BomMocks.GetBom(5102));
            bomService.LookupBomId(3401).Returns(5101);
            bomService.LookupBomId(3402).Returns(5102);
            bomService.IsBomLocked(3401).Returns(true);
            bomService.CreateSourceCode(1101, "/a/b", "test commit").Returns(SourceCodeMocks.GetSourceCode());
            bomService.GetEcmMockMasterRecordIds(3401).Returns(new List<int> { 8001, 8002, 8003 });
            bomService.GetFlatGitCodeExports(3401).Returns(BomMocks.GetFlatGitCheckouts());
            services.AddSingleton(bomService);

            var buildConfigurationService = Substitute.For<IBuildConfigurationService>();
            buildConfigurationService.IsValueInGroup(4201, 4101).Returns(true);
            buildConfigurationService.ValidateConfigurationGroup("test group name 4102", Arg.Any<string>()).Returns("oops");
            buildConfigurationService.ValidateConfigurationGroup("test_group_new_name_4103", Arg.Any<string>()).Returns("oops");
            buildConfigurationService
                .ValidateConfigurationValue("test value new key 4202", Arg.Any<string>(), Arg.Any<string>())
                .Returns("oops");
            buildConfigurationService
                .ValidateConfigurationValue("test value key 4204", Arg.Any<string>(), Arg.Any<string>())
                .Returns("oops");
            buildConfigurationService.GetGroups().Returns(BuildConfigurationMocks.GetGroupDtos());
            buildConfigurationService.GroupExists("test group name 4101").Returns(true);
            buildConfigurationService.ValueExists("test value key 4201").Returns(true);
            buildConfigurationService.GetValuesForGroup("test group name 4101").Returns(BuildConfigurationMocks.GetValuesDictionary());
            buildConfigurationService.GetValue("test value key 4201").Returns(BuildConfigurationMocks.GetValue(4201));
            buildConfigurationService.GetValue("test value key 4202").Returns(BuildConfigurationMocks.GetValue(4202));
            buildConfigurationService.GetValue("new_key").Returns(BuildConfigurationMocks.GetValue(0));
            buildConfigurationService.GetValue("ORBIT_PYPELINE_VERSION").Returns(new BuildConfigurationValue { Value = "0.0.0" });
            buildConfigurationService.GetGroupByName("test group name 4101").Returns(BuildConfigurationMocks.GetGroup(4101));
            buildConfigurationService.GetGroupByName("test group name 4102").Returns(BuildConfigurationMocks.GetGroup(4102));
            buildConfigurationService.GetGroupByName("test group name 4103").Returns(BuildConfigurationMocks.GetGroup(4103));
            buildConfigurationService.GetGroupByName("test_new_group_name_4101").Returns(BuildConfigurationMocks.GetGroup(4101));
            buildConfigurationService.GetGroupByName("new_name").Returns(BuildConfigurationMocks.GetGroup(0));
            services.AddSingleton(buildConfigurationService);

            var buildSigningService = Substitute.For<IBuildSigningService>();
            services.AddSingleton(buildSigningService);

            var buildSystemJobService = Substitute.For<IBuildSystemJobService>();
            buildSystemJobService.GetJobsForProduct(1501).Returns(BuildSystemJobMocks.GetJobsDtos());
            buildSystemJobService.GetJobsForConfig(1601).Returns(BuildSystemJobMocks.GetJobsDtos());
            buildSystemJobService.GetJob(1601, "test job name 2601").Returns(BuildSystemJobMocks.GetJobDto(2601));
            buildSystemJobService.TryGetJob(1601, "test_job_name_2601").Returns(BuildSystemJobMocks.GetJobDto(2601));
            buildSystemJobService.TryGetJob(1603, "test_job_name_2603").Returns(BuildSystemJobMocks.GetJobDto(0));
            buildSystemJobService.GetJob(2601).Returns(BuildSystemJobMocks.GetJobDto(2601));
            buildSystemJobService.GetJob(2602).Returns(BuildSystemJobMocks.GetJobDto(2602, 1503, 1602));
            buildSystemJobService.GetJob(2603).Returns(BuildSystemJobMocks.GetJobDto(2603, 1501, 1603));
            buildSystemJobService.CreateJob(Arg.Any<BuildSystemJob>()).Returns(2604);
            buildSystemJobService.GetFlatJob(2601).Returns(BuildSystemJobMocks.GetFlatJob());
            buildSystemJobService.GetFlatJob(2602).Returns(BuildSystemJobMocks.GetFlatJob(2602, 1501, "pipeline"));
            buildSystemJobService.GetFlatJob(2603).Returns(BuildSystemJobMocks.GetFlatJob(2603, 1503));
            services.AddSingleton(buildSystemJobService);

            var buildService = Substitute.For<IBuildService>();
            buildService.AddNewBuildRecord(Arg.Any<BuildRecordModel>(), Arg.Any<bool>(), Arg.Any<bool>()).Returns(3404);
            buildService.CancelAllBuildsForProduct(Arg.Is<Product>(p => p.ProductId == 1501)).Returns(BuildRecordMocks.GetBuildRecords());
            buildService.CheckBuildMilestoneProgressionIsValid(3601, 3602).Returns(true);
            buildService.GetActiveBuildMilestones(420).Returns(BuildMilestoneMocks.GetMilestoneDtos());
            buildService
                .GetBuildsWithIDsForComponents("test component config short name 1601", "Build", 0)
                .Returns(BuildMocks.GetBuildIdAndVersionDtos());
            buildService
                .GetBuildNumbersWithVersionForComponent("test component config short name 1601", "Build", 0)
                .Returns(new List<string> { "test build number" });
            buildService.GetBuildNodeById(8201).Returns(BuildNodeMocks.GetNode());
            buildService.GetBuildMilestoneId("test milestone name 3601").Returns(3601);
            buildService.GetBuildMilestoneId("test milestone name 3602").Returns(3602);
            buildService.GetBuildMilestoneId("test milestone name 3603").Returns(3603);
            buildService.GetBuildMilestoneName(3601).Returns("test milestone name 3601");
            buildService.GetBuildMilestoneName(3602).Returns("test milestone name 3602");
            buildService.GetBuildMilestoneName(3603).Returns("test milestone name 3603");
            buildService.GetBuildMilestoneHistory(3401).Returns(BuildMilestoneMocks.GetRecordDtos());
            buildService
                .GetBuildMilestonesHistoryFromModel(Arg.Any<IEnumerable<BuildMilestoneModel>>())
                .Returns([BuildMilestoneMocks.GetRecord(3601), BuildMilestoneMocks.GetRecord(3602)]);
            buildService.GetBuildMilestoneProgression(3401).Returns(BuildMilestoneMocks.GetMilestoneDtos());
            buildService.GetBuildMilestonePromotionState(3601).Returns(3602);
            buildService.GetBuildByGuid("test guid").Returns(BuildMocks.GetBuildRecordDto());
            buildService.GetBuildParameters(3401).Returns(BuildMocks.GetParameterDtos());
            buildService.GetBuildRecord(1501, 1701, 100, null).Returns(BuildMocks.GetBuildRecord());
            buildService.GetBuildRecord(1501, 1701, 100, 10).Returns(BuildMocks.GetBuildRecord());
            buildService
                .GetBuildRecord("test component config short name 1601", "test component version 1701", 100, 20, "Package")
                .Returns(BuildMocks.GetBuildRecordDto());
            buildService.GetBuildRecord(3401).Returns(BuildMocks.GetBuildRecordDto());
            buildService.GetBuildRecordByBuildRecordId(3401).Returns(BuildMocks.GetBuildRecord(3401));
            buildService.GetBuildRecordByBuildRecordId(3402).Returns(BuildMocks.GetBuildRecord(3402));
            buildService.GetBuildRecordByBuildRecordId(3403).Returns(BuildMocks.GetBuildRecord(3403, product_id: 1503));
            buildService.GetBuildRecordByBuildRecordId(3405).Returns(BuildMocks.GetBuildRecordWithoutAvScan(3405));
            buildService.GetNextBuildNumber(1703).Returns(200);
            buildService.GetMilestoneActionConfigs(420).Returns(BuildMilestoneMocks.GetBuildMilestoneActionConfigs());
            buildService.GetEcmMockMasterRecordId(3401).Returns(new List<int> { 8001, 8002 });
            buildService
                .GetHighLevelBuildReport(
                    "test product short name 1501",
                    "test component config short name 1601",
                    "test component version 1701",
                    "100",
                    "test branch"
                )
                .Returns(BuildMocks.GetBuildReportDto());
            buildService.GetLatestBuildMilestones(10, "Build").Returns(BuildMocks.GetBuildRecordWithMilestoneDtos());
            buildService.GetLatestPromotedBuilds(0, 10, "Build").Returns(BuildMocks.GetBuildRecordWithMilestoneDtos());
            buildService.GetWhitelistingStatusByName("test status 8301").Returns(WhitelistingMocks.GetStatus());
            buildService.GetWhitelistingStatusByName("test status 8302").Returns(WhitelistingMocks.GetStatus(8302));
            buildService.GetWhitelistingStatusByName("test status 8303").Returns(WhitelistingMocks.GetStatus(9999));
            buildService.GetWhitelistingStatus(3401).Returns(WhitelistingMocks.GetStatus());
            buildService.GetWhitelistingStatus(3402).Returns(WhitelistingMocks.GetStatus(0));
            buildService.IsAvScanSuccessful(3401).Returns(true);
            buildService
                .SaveBuildData(
                    Arg.Any<BuildRecord>(),
                    Arg.Any<Bom>(),
                    Arg.Any<IEnumerable<BuildMilestonesRecord>>(),
                    Arg.Any<BuildArtifactArtifactory?>(),
                    Arg.Any<BuildArtifactFileshare?>()
                )
                .Returns(3404);
            buildService
                .SearchBuildRecord(
                    "test product short name 1501",
                    "test component config short name 1601",
                    "test component version 1701",
                    "test milestone name 3601",
                    100,
                    "test build type",
                    "test package type",
                    10,
                    true
                )
                .Returns(BuildMocks.GetBuildRecordDto());
            buildService
                .SearchLatestBuild(
                    "test product short name 1501",
                    "test component config short name 1601",
                    "test component version 1701",
                    "test milestone name 3601",
                    Arg.Any<bool>()
                )
                .Returns(BuildMocks.GetSearchResult());
            buildService
                .SetRetainPermanentlyFlag(0, Arg.Any<bool>())
                .Returns(x =>
                {
                    throw new Exception("OOPS!");
                });
            buildService.SetRetainPermanentlyFlag(3401, Arg.Any<bool>()).Returns(BuildMilestoneMocks.GetFlatActions("Info"));
            buildService.SetRetainPermanentlyFlag(3402, Arg.Any<bool>()).Returns(BuildMilestoneMocks.GetFlatActions("Warning"));
            buildService.SetRetainPermanentlyFlag(3403, Arg.Any<bool>()).Returns(BuildMilestoneMocks.GetFlatActions("Error"));
            services.AddSingleton(buildService);

            var buildSystemMappingService = Substitute.For<IBuildSystemsMappingService>();
            buildSystemMappingService
                .GetBuildSystemsMapping("test value 1201", "test name 1301")
                .Returns(BuildSystemMappingMocks.GetBuildSystemMapping());
            services.AddSingleton(buildSystemMappingService);

            var codeCoverageService = Substitute.For<ICodeCoverageService>();
            codeCoverageService.GetCodeCoverageResults(3401).Returns(CodeCoverageMocks.GetResultDtos());
            services.AddSingleton(codeCoverageService);

            var componentService = Substitute.For<IComponentService>();
            componentService.CreateNewComponent(Arg.Any<Component>()).Returns(ComponentMocks.GetFlatComponent(1704));
            componentService.CreateNewComponentConfig(Arg.Any<ComponentConfig>()).Returns(ComponentMocks.GetComponentConfig(1605));
            componentService.GetAllActiveComponents().Returns(ComponentMocks.GetFlatComponents());
            componentService.getComponentById(1701).Returns(ComponentMocks.GetComponent());
            componentService.getComponentById(1703).Returns(ComponentMocks.GetComponent(1703));
            componentService.GetComponentsByConfigId(1601).Returns(ComponentMocks.GetFlatComponents());
            componentService.GetComponentsByName("TestShortName").Returns(ComponentMocks.GetFlatComponents());
            componentService.GetComponentsByProductId(1501).Returns(ComponentMocks.GetFlatComponents());
            componentService
                .getComponentByProductIdAndName(1501, "test component config short name 1601")
                .Returns(ComponentMocks.GetComponent());
            componentService
                .getComponentByProductIdAndNameAndVersion(1501, "test component config short name 1601", "test component version 1701")
                .Returns(ComponentMocks.GetComponent());
            componentService
                .getComponentByNameAndVersion("test component name", "test component version")
                .Returns(ComponentMocks.GetComponent(1702));
            componentService
                .getComponentConfigByProductIdAndName(1501, "test component config short name 1601")
                .Returns(ComponentMocks.GetComponentConfig(1601, 1501));
            componentService
                .getComponentConfigByProductIdAndLongName(1501, "test_component_long_name_1708")
                .Returns(ComponentMocks.GetComponentConfig(1608, 1501));
            componentService
                .getComponentConfigByProductIdAndLongName(1501, "test_component_long_name_1601")
                .Returns(ComponentMocks.GetComponentConfig(1601, 1501));
            componentService.getComponentConfigsByProductId(1501).Returns(ComponentMocks.GetComponentConfigs());
            componentService.getComponentConfigById(1601).Returns(ComponentMocks.GetComponentConfig());
            componentService.getComponentConfigById(1602).Returns(ComponentMocks.GetComponentConfig(1602, 1502));
            componentService.getComponentConfigById(1603).Returns(ComponentMocks.GetComponentConfig(1603, 1503));
            componentService
                .GetComponentConfig("test product short name 1501", "test component config short name 1601")
                .Returns(ComponentMocks.GetComponentConfig());
            componentService
                .GetComponentConfig("test product short name 1502", "test component config short name 1602")
                .Returns(ComponentMocks.GetComponentConfig(1602, 1502));
            componentService.GetConfigByComponentId(1701).Returns(ComponentMocks.GetComponentConfig());
            componentService.GetConfigByComponentId(1703).Returns(ComponentMocks.GetComponentConfig());
            services.AddSingleton(componentService);

            var costCenterService = Substitute.For<ICostCenterService>();
            services.AddSingleton(costCenterService);

            var coverityService = Substitute.For<ICoverityService>();
            services.AddSingleton(coverityService);

            var credentialConfigService = Substitute.For<ICredentialConfigService>();
            credentialConfigService.Get(1501).Returns(CredentialConfigMocks.GetCredentialDtos());
            services.AddSingleton(credentialConfigService);

            var dockerImageService = Substitute.For<IDockerImageService>();
            dockerImageService.GetNodeByKey(Arg.Any<string>()).Returns(DockerMocks.GetNode());
            dockerImageService.CreateImage(Arg.Any<DockerImage>()).Returns(DockerMocks.GetImageDto());
            dockerImageService.UpdateImage(Arg.Any<DockerImage>()).Returns(DockerMocks.GetImageDto());
            dockerImageService.GetNodes().Returns(DockerMocks.GetNodeDtos());
            dockerImageService.GetImage(2901).Returns(DockerMocks.GetImage());
            dockerImageService.GetImages(Arg.Any<Expression<Func<FlatDockerImage, bool>>>()).Returns(DockerMocks.GetImageDtos());
            services.AddSingleton(dockerImageService);

            var emailService = Substitute.For<IEmailService>();
            emailService
                .SendEmail("test@trellix.com", "test notification subject", "test notification template", Arg.Any<object>())
                .Returns(string.Empty);
            emailService.ValidateDomains("invalid@trellix.com").Returns("invalid");
            services.AddSingleton(emailService);

            var githubInstanceService = Substitute.For<IGithubInstanceService>();
            githubInstanceService.GetAll().Returns(GithubMocks.GetGithubInstancesDto());
            githubInstanceService.Get(1101).Returns(GithubMocks.GetInstance());
            githubInstanceService.Get("test instance 1101").Returns(GithubMocks.GetInstance());
            services.AddSingleton(githubInstanceService);

            var interopService = Substitute.For<IInterOpService>();
            interopService.CheckForValidInterOpTestResult("test result").Returns(true);
            interopService.LookupInterOpTestSuiteId(0, Arg.Any<string>()).Returns(-1);
            interopService.LookupInterOpTestSuiteId(5501, "test suite name").Returns(5601);
            interopService.InterOpTestRecordExists(5501).Returns(true);
            interopService.SaveInterOpTestRecord(Arg.Any<InterOpTestRecord>()).Returns(5504);
            interopService.GetInterOpTestResultsByBuildId(5501).Returns(InteropMocks.GetTestRecordDtos());
            services.AddSingleton(interopService);

            var jenkinsService = Substitute.For<IJenkinsService>();
            jenkinsService
                .GetJobUrlAndParameters(
                    "test product short name 1501",
                    "test component config short name 1603",
                    "test_job_name_2603",
                    "test branch"
                )
                .Returns(JenkinsMocks.GetJenkinsUrlAndParameters());
            jenkinsService.GetBranches(Arg.Any<FlatJob>()).Returns(["test branch"]);
            jenkinsService
                .CreatePath("test product short name 1501", Arg.Any<JenkinsPath>(), Arg.Any<GithubInstance>())
                .Returns("http://job.example.com/");
            jenkinsService
                .CreatePath("test product short name 1502", Arg.Any<JenkinsPath>(), Arg.Any<GithubInstance>())
                .Returns("http://job.example.com/");
            jenkinsService.FolderExists(Arg.Any<string>(), Arg.Any<string>()).Returns(true);
            jenkinsService.GetServerUrl(Arg.Any<string>()).Returns("http://example.com");
            jenkinsService.Execute(Arg.Any<string>(), Arg.Any<string>()).Returns("{\"result\":\"OK\", \"productId\":1501}");
            services.AddSingleton(jenkinsService);

            var jobTriggerConfigService = Substitute.For<IJobTriggerConfigService>();
            jobTriggerConfigService.Exists(3901).Returns(true);
            jobTriggerConfigService.createJobTriggerConfig(Arg.Any<CreateTriggerModel>()).Returns(JobTriggerMocks.GetMockTriggerDto());
            jobTriggerConfigService.editJobtriggerConfig(Arg.Any<EditTriggerModel>()).Returns(JobTriggerMocks.GetMockTriggerDto());
            jobTriggerConfigService.ExistsInProduct(3901, "test trigger name 3901", 1601).Returns(true);
            jobTriggerConfigService.ExistsInProduct(0, "test trigger name 3901", 1601).Returns(true);
            jobTriggerConfigService.getJobTriggerConfigsByProductId(1501).Returns(JobTriggerMocks.GetTriggerDtos());
            jobTriggerConfigService.getAllParameterConfigs().Returns(JobTriggerMocks.GetMockParamaterConfigs());
            jobTriggerConfigService.getJobTriggerConfigsByComponentId(1701).Returns(JobTriggerMocks.GetConfigs());
            services.AddSingleton(jobTriggerConfigService);

            var membershipService = Substitute.For<IMembershipService>();
            membershipService.AdminWillExistAfterRemoval(1501, Arg.Any<int[]>()).Returns(true);
            membershipService.AdminWillExistAfterRemoval(1503, Arg.Any<int[]>()).Returns(true);
            membershipService.AdminWillExistAfterRemoval(1505, Arg.Any<int[]>()).Returns(true);
            membershipService.AdminWillExistAfterUpdate(1501, Arg.Any<int>()).Returns(true);
            membershipService.AdminWillExistAfterUpdate(1503, Arg.Any<int>()).Returns(true);
            membershipService.AddUsersToGroup(Arg.Any<int[]>(), 2001, 1401).Returns(true);
            membershipService.AddUsersToProduct(Arg.Any<int[]>(), 1501, 1401).Returns(true);
            membershipService.RemoveUsersFromGroup(Arg.Any<int[]>(), 2001).Returns(true);
            membershipService.RemoveUsersFromProduct(Arg.Any<int[]>(), 1501).Returns(true);
            membershipService.UpdateProductGroupUser(1401, 1501, 2101, 1401).Returns(true);
            membershipService.GetProductGroupById(2101).Returns(UserMocks.GetProductGroupDto(2101));
            membershipService.GetProductGroupById(2102).Returns(UserMocks.GetProductGroupDto(2102, false));
            membershipService.GetProductGroupByName("test user group name 2101").Returns(UserMocks.GetProductGroupDto(2101));
            membershipService.GetProductGroupByName("test user group name 2102").Returns(UserMocks.GetProductGroupDto(2102, false));
            membershipService.GetGroups().Returns(UserMocks.GetGroupCountsDto());
            membershipService.GetGroupById(2001).Returns(UserMocks.GetUserGroupDto(2001));
            membershipService.GetGroupById(2002).Returns(UserMocks.GetUserGroupDto(2002, false));
            membershipService.GetGroupByName("test user group name 2001").Returns(UserMocks.GetUserGroupDto());
            membershipService.GetGroupByName("test user group name 2002").Returns(UserMocks.GetUserGroupDto(2002, false));
            membershipService.GetUser("radar").Returns(UserMocks.GetUser());
            membershipService.GetUser("test user name 1401").Returns(UserMocks.GetUser());
            membershipService.GetUser("test user name 1402").Returns(UserMocks.GetUser(1402, "test user password 1402", false));
            membershipService.GetUsers().Returns(UserMocks.GetUserDtos());
            membershipService.GetUsersInProduct(1501).Returns(UserMocks.GetProductUserDtos());
            membershipService.GetServiceAccountForProduct(Arg.Any<Product>()).Returns(UserMocks.GetUser());
            membershipService.SaveGroup(Arg.Any<Group>()).Returns(2004);
            membershipService.SaveProductGroup(Arg.Any<ProductGroup>()).Returns(2104);
            membershipService
                .EnsureUser(
                    "test user name 1401",
                    "test user email 1401",
                    "test user wwid 1401",
                    "test user cost center 1401",
                    "test user business group 1401",
                    "test user business unit 1401"
                )
                .Returns(UserMocks.GetUser());
            services.AddSingleton(membershipService);

            var notificationService = Substitute.For<INotificationService>();
            notificationService.Notify(1501, "Milestone Change", Arg.Any<object>()).Returns(new Result("test message", "test type"));
            notificationService.Subscriptions(1501).Returns(NotificationMocks.GetSubscriptionDtos());
            notificationService.ManageSubscription(1501, 2701, "test@example.com").Returns(NotificationMocks.GetSubscriptionDto());
            services.AddSingleton(notificationService);

            var productService = Substitute.For<IProductService>();
            productService.CreateProduct(Arg.Any<Product>()).Returns(1504);
            productService.GetProductId("invalid").Returns(-1);
            productService.GetProductId("test product short name 1501").Returns(1501);
            productService.GetProductById(1501).Returns(ProductMocks.GetProduct(1501));
            productService.GetProductById(1502).Returns(ProductMocks.GetProduct(1502));
            productService.GetProductById(1503).Returns(ProductMocks.GetProduct(1503));
            productService.GetProductById(1504).Returns(ProductMocks.GetProduct(1504));
            productService.GetProductById(1505).Returns(ProductMocks.GetProduct(1505));
            productService.GetProductByShortName("test product short name 1501").Returns(ProductMocks.GetProductDto());
            productService.GetProductByLongName("test product long name 1501").Returns(ProductMocks.GetProduct());
            productService.GetServer(1801).Returns(ServerMocks.GetServerDto(1501));
            productService.GetServerCount(1501).Returns(3);
            productService.GetServers().Returns(ServerMocks.GetServerDtos());
            productService
                .GetServers(Arg.Any<Expression<Func<FlatServer, bool>>>())
                .Returns([
                    ServerMocks.GetServerDto(1501, 1803),
                    ServerMocks.GetServerDto(1501, 1804),
                    ServerMocks.GetServerDto(1501, 1805),
                ]);
            productService.GetServerStatus(1501).Returns("ready");
            productService.GetServerStatus(1502).Returns("ready");
            productService.GetServerStatus(1503).Returns("invalid");
            productService.GetServerStatus(1504).Returns("configuring");
            productService.GetServerStatus(1505).Returns("ready");
            productService.GetServerStatus(1506).Returns("none");
            productService.GetServerByProduct(1501).Returns(ServerMocks.GetServerDto(1501));
            productService.GetServerByProduct(1502).Returns(ServerMocks.GetServerDto(1502));
            productService.GetServerByProduct(1503).Returns(ServerMocks.GetServerDto(1503));
            productService.GetServerByProduct(1504).Returns(ServerMocks.GetServerDto(1504));
            productService.GetServerByProduct(1505).Returns(ServerMocks.GetServerDto(1505));
            productService.ProductExistsById(1501).Returns(true);
            productService.ProductExistsByShortName("test product short name 1501").Returns(true);
            productService.GetProducts(Arg.Any<Expression<Func<FlatProduct, bool>>>()).Returns(ProductMocks.GetProductDtos());
            productService.TryGetServer(1501).Returns(ServerMocks.GetServerDto(1501));
            productService.TryGetServer(1502).Returns(ServerMocks.GetServerDto(1502));
            productService.TryGetServer(1503).Returns(ServerMocks.GetServerDto(1503, 1803));
            productService.TryGetServer(1504).Returns(ServerMocks.GetServerDto(1504));
            productService.TryGetServer(1505).Returns(ServerMocks.GetServerDto(1505));
            services.AddSingleton(productService);

            var protexService = Substitute.For<IProtexService>();
            services.AddSingleton(protexService);

            var provisioningService = Substitute.For<IProvisioningService>();
            provisioningService.CreateServer(Arg.Any<Server>()).Returns(x => x.ArgAt<Server>(0).ProductId + 300);
            provisioningService.GetVmTemplates().Returns(ServerMocks.GetTemplates());
            provisioningService.GetServer(1801).Returns(ServerMocks.GetServer(1801));
            provisioningService.GetServer(1802).Returns(new Server());
            provisioningService.GetServer(1803).Returns(ServerMocks.GetServer(1803));
            provisioningService.GetServer(1804).Returns(ServerMocks.GetServer(1804));
            provisioningService.GetServer(1805).Returns(ServerMocks.GetServer(1805));
            provisioningService.GetServerStatus(1801).Returns("ready");
            provisioningService.GetServerStatus(1802).Returns("ready");
            provisioningService.GetServerStatus(1803).Returns("invalid");
            provisioningService.GetServerStatus(1804).Returns("configuring");
            provisioningService.GetServerStatus(1805).Returns("none");
            provisioningService.GetServer(1802).Returns(new Server());
            provisioningService.GetActiveVMs().Returns(ServerMocks.GetVmNames());
            provisioningService.GetServerCreationTime(3401).Returns(new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc));
            provisioningService.GetServerCreationTime(3403).Returns(new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc));
            provisioningService
                .ProvisionServer(Arg.Any<ProvisionProductModel>(), "test user name 1401")
                .Returns(ServerMocks.GetServerDto());
            services.AddSingleton(provisioningService);

            var qwietAIService = Substitute.For<IQwietAiService>();
            qwietAIService.CreateScan(Arg.Any<QwietAiScanModel>()).Returns(QwietAiMocks.GetScanDto());
            qwietAIService.GetScans(3401).Returns(QwietAiMocks.GetScanDtos());
            services.AddSingleton(qwietAIService);

            var reverseProxyService = Substitute.For<IReverseProxyService>();
            services.AddSingleton(reverseProxyService);

            var signingService = Substitute.For<ISigningService>();
            signingService.GetAll().Returns(SigningMocks.GetAllSigningDataDto());
            signingService.GetConfig("sha2", Arg.Any<string>(), Arg.Any<string>()).Returns(SigningMocks.GetSigningConfigDto());
            signingService.GetConfig(4001).Returns(SigningMocks.GetSigningTypeConfig(4001));
            signingService.GetConfig(4009).Returns(s => null);
            signingService
                .UpdateConfig(Arg.Any<UpdateSigningConfigModel>(), Arg.Any<int>())
                .Returns(SigningMocks.GetFlatConfigSigningDto(4001));
            signingService.CreateConfig(Arg.Any<SigningTypeConfig>()).Returns(SigningMocks.GetFlatConfigSigningDto());

            signingService.GetService(3809).Returns(c => null);
            signingService.GetService(3801).Returns(SigningMocks.GetSigningService());
            signingService.GetServiceByType("sha2").Returns(SigningMocks.GetSigningServiceDto(3801));
            signingService
                .CreateService(Arg.Any<RadarBackend.Models.Entities.SigningService>())
                .Returns(SigningMocks.GetSigningServiceDto(3801));
            signingService.UpdateService(Arg.Any<UpdateSigningServiceModel>(), Arg.Any<int>()).Returns(SigningMocks.GetSigningServiceDto());

            signingService.IsHostedOnValid("windows").Returns(true);
            signingService.GetType("test").Returns(SigningMocks.GetSigningTypeDto());
            signingService.GetType("invalid").Returns(s => null);
            signingService.GetType(3901).Returns(SigningMocks.GetSigningType(3901));
            signingService.GetType(3905).Returns(SigningMocks.GetSigningType(3905));
            signingService.GetType(3909).Returns(s => null);
            signingService.CreateType(Arg.Any<SigningType>()).Returns(SigningMocks.GetSigningTypeDto());
            signingService.UpdateType(Arg.Any<UpdateSigningTypeModel>(), Arg.Any<int>()).Returns(SigningMocks.GetSigningTypeDto());

            signingService.GetCertificate("test").Returns(SigningMocks.GetCertficateDto());
            signingService.CreateCertificate(Arg.Any<Certificate>()).Returns(SigningMocks.GetCertficateDto());
            signingService.GetCertificate(3701).Returns(SigningMocks.GetCertificate(3701));
            signingService.GetCertificate(3709).Returns(s => null);
            signingService.GetCertificate("invalid").Returns(s => null);
            signingService.UpdateCertificate(Arg.Any<UpdateCertificateModel>(), 1401).Returns(SigningMocks.GetCertficateDto());
            services.AddSingleton(signingService);

            var serverService = Substitute.For<IServerService>();
            serverService
                .RunScript("test script name 3101", Arg.Any<Dictionary<string, string>>(), Arg.Any<int>())
                .Returns(x => ServerMocks.GetJenkinsResponse(x.ArgAt<int>(2)));
            serverService.GetAllScripts().Returns(JenkinsMocks.GetScripts());
            serverService.GetScriptByName("test script name 3101").Returns(JenkinsMocks.GetScript(3101));
            serverService.GetScriptByName("test script name 3102").Returns(JenkinsMocks.GetScript(3102));
            serverService
                .GetScriptParameters("test script body 3101 with <%param1> and <%param2>")
                .Returns(new List<string> { "param1", "param2" });
            serverService
                .GetScriptParameters("test script body 3102 with <%param1> and <%param2>")
                .Returns(new List<string> { "param1", "param2" });
            serverService.TryCatchScriptWrapper("test script body 3101").Returns("test script body 3101 with try catch");
            services.AddSingleton(serverService);

            var systemService = Substitute.For<ISystemService>();
            systemService.GetEnumeratesByDomain(14).Returns(EnumerateMocks.GetEnumerates());
            systemService
                .GetEnumeratesByDomain(15)
                .Returns(
                    new List<Enumerate>
                    {
                        new Enumerate { Text = "small", PromotionState = 1 },
                        new Enumerate { Text = "medium", PromotionState = 2 },
                        new Enumerate { Text = "large", PromotionState = 3 },
                    }
                );
            services.AddSingleton(systemService);

            var testService = Substitute.For<ITestService>();
            testService.CheckForValidTestResult("test result").Returns(true);
            testService.CheckForValidPlatformValue("test platform").Returns(true);
            testService.CheckForValidArchitectureValue("test architecture").Returns(true);
            testService.GetTestRecords(3401).Returns(TestMocks.GetTestResultDtos());
            testService.UpdateTestResult(5201, "test result").Returns(true);
            testService.LookupTestSuiteId(0, "test suite name").Returns(-1);
            testService.LookupTestSuiteId(5201, "test suite name").Returns(5301);
            services.AddSingleton(testService);

            var tokenService = Substitute.For<ITokenService>();
            tokenService.GetToken(1401, "test user name 1401", Arg.Any<bool>()).Returns(AuthMocks.GetToken());
            tokenService.GetToken(1402, "test user name 1402", Arg.Any<bool>()).Returns(AuthMocks.GetToken());
            services.AddSingleton(tokenService);

            var trace = Substitute.For<ITrace>();
            trace.GetTraceId().Returns("test trace id");
            services.AddSingleton(trace);

            var verDirService = Substitute.For<IVerDirService>();
            services.AddSingleton(verDirService);

            // Mocks of libraries
            var actionFactory = Substitute.For<IActionFactory>();
            services.AddSingleton(actionFactory);

            var apiUtils = Substitute.For<IApiUtils>();
            apiUtils
                .GetRepositorySearchResults(Arg.Any<string>(), "test owner", "test repo", Arg.Any<GithubInstance>())
                .Returns(GithubMocks.GetSearchResults());
            apiUtils
                .GetRepositorySearchResults(Arg.Any<string>(), "invalid", "test repo", Arg.Any<GithubInstance>())
                .Returns(GithubMocks.GetSearchResults(false));
            apiUtils
                .GetRepositorySearchResults(Arg.Any<string>(), "test owner", "test fork", Arg.Any<GithubInstance>())
                .Returns(GithubMocks.GetSearchResults(true, true));
            apiUtils
                .GetRepositorySearchResults(Arg.Any<string>(), "invalid", "invalid", Arg.Any<GithubInstance>())
                .Returns(_ => throw new ApplicationException("oops"));
            apiUtils
                .JenkinsCheckJobGETApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/job/path/job/to/job/folder/",
                    AuthMocks.GetJenkinsAuth()
                )
                .Returns(true);
            apiUtils
                .GetJenkinsWorkflowByUrl(
                    "https://jenkins.example.com/product/test_product_short_name_1501/job/test_product_short_name_1501/job/test_component_config_short_name_1601/job/test_job_name_2601/api/json",
                    AuthMocks.GetJenkinsAuth()
                )
                .Returns(JenkinsMocks.GetWorkflow(true));
            apiUtils
                .GetJenkinsWorkflowByUrl(
                    "https://jenkins.example.com/product/test_product_short_name_1501/job/test_product_short_name_1501/job/test_component_config_short_name_1601/job/test_job_name_2601/job/master/api/json",
                    AuthMocks.GetJenkinsAuth()
                )
                .Returns(JenkinsMocks.GetWorkflow(true));
            apiUtils
                .GetJenkinsWorkflowByUrl(
                    "https://jenkins.example.com/product/test_product_short_name_1502/job/test_product_short_name_1502/job/test_component_config_short_name_1602/job/test_job_name_2601/job/master/api/json",
                    AuthMocks.GetJenkinsAuth()
                )
                .Returns(JenkinsMocks.GetWorkflow(false));
            apiUtils
                .JenkinsRequestApiHelperWithScript(
                    "https://jenkins.example.com/product/test_product_short_name_1501",
                    AuthMocks.GetJenkinsAuth(),
                    "MOCK_SCRIPT"
                )
                .Returns("MOCK_RESPONSE");
            apiUtils
                .JenkinsRequestApiHelperWithScript(
                    "https://jenkins.example.com/product/test_product_short_name_1501",
                    AuthMocks.GetJenkinsAuth(),
                    "MOCK_SCRIPT({\"username\":\"test_user\",\"job\":[\"test product short name 1501\",\"test_component_short_name_1601\",\"test_job\"],\"parameters\":{\"test_parameter_name\":\"test_parameter_value\"}})"
                )
                .Returns("true");
            apiUtils
                .JenkinsRequestApiHelperWithScript(
                    "https://jenkins.example.com/product/test_product_short_name_1502",
                    AuthMocks.GetJenkinsAuth(),
                    Arg.Any<string>()
                )
                .Returns("oops");
            apiUtils
                .GenericGetRequestWithAuth(Arg.Is("https://jenkins.example.com:9999/product/dummy_product/"), Arg.Is("DUMMY_TOKEN"))
                .Returns(200);
            apiUtils
                .GenericGetRequestWithAuth(Arg.Is("https://jenkins.example.com:9999/product/invalid/"), Arg.Is("DUMMY_TOKEN"))
                .Returns(500);
            apiUtils.GetVmTemplates().Returns(ServerMocks.GetTemplates());
            apiUtils
                .GetTag("test_path_3501", Arg.Any<string>(), Arg.Any<string>(), Arg.Any<GithubInstance>())
                .Returns(new RefTag { @object = new GithubTag { sha = "12345678" } });
            apiUtils
                .GetTag("test_path_3503", Arg.Any<string>(), Arg.Any<string>(), Arg.Any<GithubInstance>())
                .Returns(new RefTag { @object = new GithubTag { sha = "test_commit_3503" } });
            services.AddSingleton(apiUtils);

            var backendHelper = Substitute.For<IBackendHelper>();
            backendHelper.IsNotNullOrEqual(Arg.Any<string>(), Arg.Any<string>()).Returns(true);
            backendHelper.CheckForValidArchitectureValue("test architecture").Returns(true);
            backendHelper.CheckForValidTestResult("test result").Returns(true);
            backendHelper.validateAgainstTaxonomyJobNameRegEx("test_name").Returns("oops");
            backendHelper.validateAgainstTaxonomyNameRegEx("test product short name 1501").Returns(string.Empty);
            backendHelper.validateAgainstTaxonomyNameRegEx("test product long name 1501").Returns(string.Empty);
            backendHelper.validateAgainstTaxonomyNameRegEx("test_component_short_name_1701").Returns(string.Empty);
            backendHelper.validateAgainstTaxonomyNameRegEx("test_component_short_name_1706").Returns("oops");
            backendHelper.validateAgainstTaxonomyNameRegEx("invalid").Returns("oops");
            backendHelper.GetParameter("SAMLResponse").Returns("test string");
            backendHelper.GetParameter("RelayState").Returns("aHR0cDovL3JlZGlyZWN0LmV4YW1wbGUuY29tLw==");
            backendHelper.GetTimestamp(Arg.Any<DateTime>()).Returns("mock timestamp");
            backendHelper.getGuid().Returns("MOCK_GUID");
            backendHelper
                .SearchForRepoForOwner("test job repo owner 2602", "test job repo name 2602", Arg.Any<GithubInstance>())
                .Returns("oops");
            services.AddSingleton(backendHelper);

            var backgroundWorker = Substitute.For<IBackgroundWorker>();
            services.AddSingleton(backgroundWorker);

            var claimHandler = Substitute.For<IClaimHandler>();
            claimHandler.GetLoggedInUserId().Returns(1401);
            claimHandler.GetLoggedInUsername().Returns("test user name 1401");
            services.AddSingleton(claimHandler);

            var configurationService = Substitute.For<IRadarConfiguration>();
            configurationService.AVScanStatusDomain.Returns("14");

            configurationService.Environment.Returns("dev");
            configurationService.MileStoneChangeValidation.Returns("3601,CleanedUpRecordValidator,orbit");
            configurationService.RadarClientUrl.Returns("http://client.example.com/");
            configurationService.ValidBuildTypeValuesDomain.Returns("11");
            configurationService.ValidVmSizeValuesDomain.Returns("15");
            configurationService.ValidOSPlatformValuesDomain.Returns("10");
            services.AddSingleton(configurationService);

            var ecmApiHelper = Substitute.For<IEcmApiHelper>();
            services.AddSingleton(ecmApiHelper);

            var fileUtils = Substitute.For<IFileUtils>();
            fileUtils.ReadFile("Saml/cert.cer").Returns("MOCK_CERTIFICATE");
            fileUtils.ReadFile("Launchpad/folder.xml").Returns("MOCK_PAYLOAD");
            fileUtils.ReadFile("Launchpad/git_pipeline.xml").Returns("MOCK_XML");
            fileUtils.ReadFile("Launchpad/git_mb_pipeline.xml").Returns("MOCK_XML");
            fileUtils.ReadFile("Launchpad/github_mb_pipeline.xml").Returns("MOCK_XML");
            fileUtils.ReadFile("Scripts/ScheduleBuild.groovy").Returns("MOCK_SCRIPT(%PAYLOAD%)");
            services.AddSingleton(fileUtils);

            var fluidParserWrapper = Substitute.For<IFluidParserWrapper>();
            fluidParserWrapper.Parse("EmailTemplates/test.liquid", new { }).Returns("<p>Test</p>");
            services.AddSingleton(fluidParserWrapper);

            var graphHelper = Substitute.For<IGraphHelper>();
            graphHelper.GetDependencyGraph(3401, 10).Returns(GraphMocks.GetGraph());
            services.AddSingleton(graphHelper);

            var jobConfigBuilder = Substitute.For<IJobConfigBuilder>();
            services.AddSingleton(jobConfigBuilder);

            var mapperFactory = Substitute.For<IMapperFactory>();
            mapperFactory.CreateInstance("EcmMapper").Returns(Substitute.For<ITaxonomyMapper>());
            services.AddSingleton(mapperFactory);

            var messageQueue = Substitute.For<IMessageQueue>();
            services.AddSingleton(messageQueue);

            var messageQueueConnectionProvider = Substitute.For<IMessageQueueConnectionProvider>();
            services.AddSingleton(messageQueueConnectionProvider);

            var samlRequestWrapper = Substitute.For<ISamlRequestWrapper>();
            samlRequestWrapper.GetRedirectUrl(Arg.Any<string>(), Arg.Any<string>()).Returns("http://redirect.example.com/");
            services.AddSingleton(samlRequestWrapper);

            var samlResponseWrapper = Substitute.For<ISamlResponseWrapper>();
            samlResponseWrapper.GetNameID().Returns("test user email 1401");
            samlResponseWrapper.GetUsername().Returns("test user name 1401");
            samlResponseWrapper.GetWWID().Returns("test user wwid 1401");
            samlResponseWrapper.GetCostCenter().Returns("test user cost center 1401");
            samlResponseWrapper.GetBusinessGroup().Returns("test user business group 1401");
            samlResponseWrapper.GetBusinessUnit().Returns("test user business unit 1401");
            services.AddSingleton(samlResponseWrapper);

            var smtpService = Substitute.For<ISmtpService>();
            smtpService
                .When(it =>
                    it.SendEmail("smpt.example.com", 25, Arg.Is<MimeMessage>(it => it.To.Any(a => a.ToString() == "error@trellix.com")))
                )
                .Do(x =>
                {
                    throw new ApplicationException("oops");
                });
            services.AddSingleton(smtpService);

            var triggerHelper = Substitute.For<ITriggerHelper>();
            triggerHelper
                .ParseParameters(JobTriggerMocks.GetMockParamaters(), JobTriggerMocks.GetMockConfigs())
                .Returns(JobTriggerMocks.GetMockParsedParameters());
            services.AddSingleton(triggerHelper);

            var tableTools = Substitute.For<ITableTools<VHighLevelBuildReportsForComponent, MappedHighLevelBuildReportsForComponent>>();
            services.AddSingleton(tableTools);

            var validatorFactory = Substitute.For<IValidatorFactory>();
            services.AddSingleton(validatorFactory);

            var authenticationConfiguration = Substitute.For<IAuthenticationConfiguration>();
            authenticationConfiguration.CookieDomain.Returns("cookie.example.com");
            authenticationConfiguration.IsSignupEnabled.Returns(true);
            authenticationConfiguration.OrbitServiceAccountName.Returns("svc-orbit-radar");
            authenticationConfiguration.OrbitServiceAccountPassword.Returns("123456");
            authenticationConfiguration.SSOLoginUrl.Returns("sso.example.com");
            services.AddSingleton(authenticationConfiguration);

            var integrationConfiguration = Substitute.For<IIntegrationConfiguration>();
            integrationConfiguration.JenkinsReverseProxy.Returns("jenkins.example.com");
            integrationConfiguration.JenkinsReverseProxyAuth.Returns("DUMMY_TOKEN");
            integrationConfiguration.TagGithubStatus.Returns("on");
            integrationConfiguration.ProvisionerMessageQueueHostname.Returns("rabbitmq.service");
            integrationConfiguration.ProvisionerMessageQueueUsername.Returns("guest_user");
            integrationConfiguration.ProvisionerMessageQueuePassword.Returns("guest_password");
            services.AddSingleton(integrationConfiguration);

            var networkConfiguration = Substitute.For<INetworkConfiguration>();
            networkConfiguration.ProxyHost.Returns("proxy.example.com");
            networkConfiguration.ProxyPort.Returns(9090);
            services.AddSingleton(networkConfiguration);

            var taxonomyConfiguration = Substitute.For<ITaxonomyConfiguration>();
            taxonomyConfiguration.Mappers.Returns("ecm,EcmMapper");
            taxonomyConfiguration.NamesRegEx.Returns(".");
            services.AddSingleton(taxonomyConfiguration);

            var smtpConfiguration = Substitute.For<ISmtpConfiguration>();
            smtpConfiguration.EmailFrom.Returns("noreply@trellix.com");
            smtpConfiguration.SmtpHost.Returns("smpt.example.com");
            smtpConfiguration.SmtpPort.Returns(25);
            smtpConfiguration.ValidEmailDomains.Returns(" mcafee.com, , trellix.com ");
            services.AddSingleton(smtpConfiguration);

            var ecmConfiguration = Substitute.For<IEcmConfiguration>();
            ecmConfiguration.Url.Returns("http://ecm.example.com/");
            services.AddSingleton(ecmConfiguration);

            return services.BuildServiceProvider();
        }

        public static T GetInstance<T>()
        {
            var instance = Register().GetService<T>();
            if (instance == null)
            {
                throw new TypeLoadException($"Cannot resolve type '{typeof(T).Name}'. Did you register it as a dependency?");
            }
            return instance;
        }
    }
}

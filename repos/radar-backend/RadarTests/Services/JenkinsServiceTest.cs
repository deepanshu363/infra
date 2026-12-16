using NSubstitute;
using RadarBackend.Configuration;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class JenkinsServiceTest
    {
        private class TestBundle
        {
            public required IAuthenticationConfiguration AuthenticationConfiguration { get; set; }
            public required IRadarConfiguration RadarConfiguration { get; set; }
            public required IIntegrationConfiguration IntegrationConfiguration { get; set; }
            public required IApiUtils ApiUtils { get; set; }
            public required IFileUtils FileUtils { get; set; }
            public required IJobConfigBuilder JobConfigBuilder { get; set; }
            public required IServerRepository ServerRepository { get; set; }
            public required JenkinsService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var configuration = Dependencies.GetInstance<IRadarConfiguration>();
            var authenticationConfiguration = Dependencies.GetInstance<IAuthenticationConfiguration>();
            var apiUtils = Dependencies.GetInstance<IApiUtils>();
            var fileUtils = Dependencies.GetInstance<IFileUtils>();
            var jobConfigBuilder = Dependencies.GetInstance<IJobConfigBuilder>();
            var serverRepository = Dependencies.GetInstance<IServerRepository>();
            var integrationConfiguration = Dependencies.GetInstance<IIntegrationConfiguration>();
            return new TestBundle
            {
                RadarConfiguration = configuration,
                AuthenticationConfiguration = authenticationConfiguration,
                ApiUtils = apiUtils,
                FileUtils = fileUtils,
                JobConfigBuilder = jobConfigBuilder,
                ServerRepository = serverRepository,
                IntegrationConfiguration = integrationConfiguration,
                Service = new JenkinsService(
                    authenticationConfiguration,
                    integrationConfiguration,
                    apiUtils,
                    fileUtils,
                    jobConfigBuilder,
                    serverRepository
                ),
            };
        }

        [Test]
        public void GetServerUrlTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetServerUrl("test product short name 1501");
            Assert.AreEqual("https://jenkins.example.com/product/test_product_short_name_1501", actual);
        }

        [Test]
        public void FolderExistsTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.FolderExists("test product short name 1501", "path/to/folder");
            Assert.IsTrue(actual);
        }

        [Test]
        public void CreateRootFolderTest()
        {
            var bundle = GetBundle();
            bundle.Service.CreateRootFolder("test product short name 1501");
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelperWithPayload(
                    "https://jenkins.example.com/product/test_product_short_name_1501/createItem?name=test_product_short_name_1501",
                    AuthMocks.GetJenkinsAuth(),
                    "MOCK_PAYLOAD",
                    true
                );
        }

        [Test]
        public void CreateFolderTest()
        {
            var bundle = GetBundle();
            bundle.Service.CreateFolder("test product short name 1501", "path/to/folder with spaces", "dummy");
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelperWithPayload(
                    "https://jenkins.example.com/product/test_product_short_name_1501/job/path/job/to/job/folder_with_spaces/createItem?name=dummy",
                    AuthMocks.GetJenkinsAuth(),
                    "MOCK_PAYLOAD",
                    true
                );
        }

        [Test]
        public void RenameFolderTest()
        {
            var bundle = GetBundle();
            bundle.Service.RenameFolder("test product short name 1501", "old folder with spaces", "new folder with spaces");
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/job/old_folder_with_spaces/confirmRename?newName=new_folder_with_spaces",
                    AuthMocks.GetJenkinsAuth(),
                    "POST"
                );
        }

        [Test]
        public void DeleteFolderTest()
        {
            var bundle = GetBundle();
            bundle.Service.DeleteFolder("test product short name 1501", "path/to/folder with spaces");
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/job/path/job/to/job/folder_with_spaces/doDelete",
                    AuthMocks.GetJenkinsAuth(),
                    "POST"
                );
        }

        [Test]
        public void CreatePathTest()
        {
            var bundle = GetBundle();
            var path = new JenkinsPath
            {
                ProductName = "test product short name 1501",
                ComponentName = "test_component_short_name_1601",
                JobName = "test_job",
                MovePrevious = false,
            };
            var instance = new GithubInstance { Id = 345 };
            var jobBuilder = Substitute.For<IJobConfigBuilder>();
            jobBuilder.Build(path, instance).Returns("MOCK_PAYLOAD");
            var actual = bundle.Service.CreatePath("test product short name 1501", path, instance);
            Assert.AreEqual(
                "https://jenkins.example.com/product/test_product_short_name_1501/job/test_product_short_name_1501/job/test_component_short_name_1601/job/test_job",
                actual
            );
            bundle.ApiUtils.JenkinsRequestApiHelperWithPayload(
                "https://jenkins.example.com/product/test_product_short_name_1501/job/test_product_short_name_1501/job/test_component_short_name_1601/createItem?name=test_job",
                AuthMocks.GetJenkinsAuth(),
                "MOCK_PAYLOAD",
                false
            );
        }

        [Test]
        public void UpdatePathTest()
        {
            var bundle = GetBundle();
            var path = new JenkinsPath
            {
                ProductName = "test product short name 1501",
                ComponentName = "test_component_short_name_1601",
                JobName = "test_job",
                MovePrevious = true,
            };
            var instance = new GithubInstance { Id = 345 };
            var jobBuilder = Substitute.For<IJobConfigBuilder>();
            jobBuilder.Build(path, instance).Returns("MOCK_PAYLOAD");
            var actual = bundle.Service.CreatePath("test product short name 1501", path, instance);
            Assert.AreEqual(
                "https://jenkins.example.com/product/test_product_short_name_1501/job/test_product_short_name_1501/job/test_component_short_name_1601/job/test_job",
                actual
            );
            bundle.ApiUtils.JenkinsRequestApiHelperWithPayload(
                "https://jenkins.example.com/product/test_product_short_name_1501/job/test_product_short_name_1501/job/test_component_short_name_1601/job/test_job/config.xml",
                AuthMocks.GetJenkinsAuth(),
                "MOCK_PAYLOAD",
                false
            );
        }

        [Test]
        public void DeleteJobTest()
        {
            var bundle = GetBundle();
            bundle.Service.DeleteJob(BuildSystemJobMocks.GetFlatJob());
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/job/test_product_short_name_1501/job/test_component_config_short_name_1601/job/test_job_name_2601/doDelete",
                    AuthMocks.GetJenkinsAuth(),
                    "POST"
                );
        }

        [Test]
        public void GetJobUrlAndParametersTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetJobUrlAndParameters(
                "test product short name 1501",
                "test_component_config_short_name_1601",
                "test_job_name_2601",
                "master"
            );
            var expected = new JenkinsJobUrlAndParams
            {
                url = "http://jenkins.example.com/",
                parameters = new List<JenkinsParameterDefinition> { new JenkinsParameterDefinition { name = "test parameter name" } },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void GetJobUrlAndNoParametersTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetJobUrlAndParameters(
                "test product short name 1502",
                "test_component_config_short_name_1602",
                "test_job_name_2601",
                "master"
            );
            var expected = new JenkinsJobUrlAndParams
            {
                url = "http://jenkins.example.com/",
                parameters = new List<JenkinsParameterDefinition>(),
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void GetBranchesTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetBranches(BuildSystemJobMocks.GetFlatJob());
            JsonAssert.AreEqual(new List<string> { "master", "develop" }, actual);
        }

        [Test]
        public void ExecuteTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.Execute("test product short name 1501", "MOCK_SCRIPT");
            JsonAssert.AreEqual("MOCK_RESPONSE", actual);
        }

        [Test]
        public void AddUserRolesTest()
        {
            var bundle = GetBundle();
            var users = new List<User>
            {
                new User { Email = "user@trellix.com" },
                new User { Username = "test_user" },
            };
            bundle.Service.UpdateUserRoles("test product short name 1501", users, "test_role", true);
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/role-strategy/strategy/assignRole?type=projectRoles&roleName=test_role&sid=user@trellix.com",
                    AuthMocks.GetJenkinsAuth(),
                    "POST"
                );
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/role-strategy/strategy/assignRole?type=globalRoles&roleName=test_role&sid=user@trellix.com",
                    AuthMocks.GetJenkinsAuth(),
                    "POST"
                );
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/role-strategy/strategy/assignRole?type=projectRoles&roleName=test_role&sid=test_user",
                    AuthMocks.GetJenkinsAuth(),
                    "POST"
                );
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/role-strategy/strategy/assignRole?type=globalRoles&roleName=test_role&sid=test_user",
                    AuthMocks.GetJenkinsAuth(),
                    "POST"
                );
        }

        [Test]
        public void RemoveUserRolesTest()
        {
            var bundle = GetBundle();
            var users = new List<User>
            {
                new User { Email = "user@trellix.com" },
                new User { Username = "test_user" },
            };
            bundle.Service.UpdateUserRoles("test product short name 1501", users, "test_role", false);
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/role-strategy/strategy/unassignRole?type=projectRoles&roleName=test_role&sid=user@trellix.com",
                    AuthMocks.GetJenkinsAuth(),
                    "POST"
                );
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/role-strategy/strategy/unassignRole?type=globalRoles&roleName=test_role&sid=user@trellix.com",
                    AuthMocks.GetJenkinsAuth(),
                    "POST"
                );
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/role-strategy/strategy/unassignRole?type=projectRoles&roleName=test_role&sid=test_user",
                    AuthMocks.GetJenkinsAuth(),
                    "POST"
                );
            bundle
                .ApiUtils.Received()
                .JenkinsRequestApiHelper(
                    "https://jenkins.example.com/product/test_product_short_name_1501/role-strategy/strategy/unassignRole?type=globalRoles&roleName=test_role&sid=test_user",
                    AuthMocks.GetJenkinsAuth(),
                    "POST"
                );
        }

        [Test]
        public void TriggerBuildSuccessTest()
        {
            var bundle = GetBundle();
            bundle.FileUtils.ReadFile("Scripts/ScheduleBuild.groovy").Returns("MOCK_SCRIPT(%PAYLOAD%)");
            var job = new List<string> { "test product short name 1501", "test_component_short_name_1601", "test_job" };
            var parameters = new Dictionary<string, object> { { "test_parameter_name", "test_parameter_value" } };
            bundle.Service.TriggerBuild("test product short name 1501", "test_user", job, parameters);
        }

        [Test]
        public void TriggerBuildErrorTest()
        {
            var bundle = GetBundle();
            var job = new List<string> { "test_product_short_name_1502", "test_component_short_name_1601", "test_job" };
            var parameters = new Dictionary<string, object> { { "test_parameter_name", "test_parameter_value" } };
            var ex = Assert.Throws<ApplicationException>(() =>
                bundle.Service.TriggerBuild("test product short name 1502", "test_user", job, parameters)
            );
            Assert.AreEqual(
                "Failed to trigger a build for job 'test_product_short_name_1502/test_component_short_name_1601/test_job'. Jenkins responded with 'oops'.",
                ex.Message
            );
        }

        [Test]
        public void ForwardConsoleLogRequestTest()
        {
            var bundle = GetBundle();
            bundle.Service.GetConsoleLogResponse("test product short name 1501", "http://jenkins.example.com/");
            bundle.ApiUtils.Received().GetJenkinsConsoleLogResponse("http://jenkins.example.com/", AuthMocks.GetJenkinsAuth());
        }
    }
}

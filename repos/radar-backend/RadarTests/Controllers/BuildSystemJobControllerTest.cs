using System.Net;
using NSubstitute;
using NUnit.Framework.Internal;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Local.Job;
using RadarBackend.Models.Output.Job;
using RadarBackend.Security;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class BuildSystemJobControllerTest
    {
        private class TestBundle
        {
            public required IBackendHelper BackendHelper { get; set; }
            public required IBuildSystemJobService BuildSystemJobService { get; set; }
            public required IClaimHandler ClaimHandler { get; set; }
            public required IComponentService ComponentService { get; set; }
            public required IGithubInstanceService GithubInstanceService { get; set; }
            public required IJenkinsService JenkinsService { get; set; }
            public required IJobTriggerConfigService JobTriggerConfigService { get; set; }
            public required IMembershipService MembershipService { get; set; }
            public required IProductService ProductService { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required BuildSystemJobController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var backendHelper = Dependencies.GetInstance<IBackendHelper>();
            var buildSystemJobService = Dependencies.GetInstance<IBuildSystemJobService>();
            var claimHandler = Dependencies.GetInstance<IClaimHandler>();
            var componentService = Dependencies.GetInstance<IComponentService>();
            var githubInstanceService = Dependencies.GetInstance<IGithubInstanceService>();
            var jenkinsService = Dependencies.GetInstance<IJenkinsService>();
            var jobTriggerConfigService = Dependencies.GetInstance<IJobTriggerConfigService>();
            var membershipService = Dependencies.GetInstance<IMembershipService>();
            var productService = Dependencies.GetInstance<IProductService>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                BackendHelper = backendHelper,
                BuildSystemJobService = buildSystemJobService,
                ClaimHandler = claimHandler,
                ComponentService = componentService,
                GithubInstanceService = githubInstanceService,
                JenkinsService = jenkinsService,
                JobTriggerConfigService = jobTriggerConfigService,
                MembershipService = membershipService,
                ProductService = productService,
                TimeProvider = timeProvider,
                Controller = new BuildSystemJobController(
                    backendHelper,
                    buildSystemJobService,
                    claimHandler,
                    componentService,
                    githubInstanceService,
                    jenkinsService,
                    jobTriggerConfigService,
                    membershipService,
                    productService,
                    timeProvider
                ),
            };
        }

        #region Unit Tests for GetBuildSystemJobs

        [Test]
        public void GetBuildSystemJobsSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetBuildSystemJobs("test product short name 1501", "test component config short name 1601");
            JsonAssert.AreEqual(BuildSystemJobMocks.GetJobsDtos(), actual);
        }

        [Test]
        public void GetBuildSystemJobsNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.GetBuildSystemJobs("test product short name 1502", "invalid")
            );
            Assert.AreEqual("The component with name 'invalid' was not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetBuildSystemJobsByConfigId
        [Test]
        public void GetBuildSystemJobsByConfigIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetBuildSystemJobsByConfigId(1601);
            JsonAssert.AreEqual(BuildSystemJobMocks.GetJobsDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetBuildSystemJobsByProductId
        [Test]
        public void GetBuildSystemJobsByProductIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetBuildSystemJobsByProductId(1501);
            JsonAssert.AreEqual(BuildSystemJobMocks.GetJobsDtos(), actual);
        }

        #endregion

        #region Unit Tests for Create

        [Test]
        public void CreateJobGithubInstanceNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Create(BuildSystemJobMocks.GetCreateJobModel(2601, 0)));
            Assert.AreEqual("The GitHub instance with id '0' was not found.", ex.Message);
        }

        [Test]
        public void CreateJobConfigNotFound()
        {
            var bundle = GetBundle();
            bundle.GithubInstanceService.Get(567).Returns(new GithubInstance());
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Create(BuildSystemJobMocks.GetCreateJobModel(2601, 1101, 0)));
            Assert.AreEqual("The component config with id '0' was not found.", ex.Message);
        }

        [Test]
        public void CreateJobServerNotReady()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<InvalidServerStatusException>(() =>
                bundle.Controller.Create(BuildSystemJobMocks.GetCreateJobModel(2601, 1101, 1603))
            );
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        [Test]
        public void CreateJobNameExists()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<AlreadyExistsException>(() => bundle.Controller.Create(BuildSystemJobMocks.GetCreateJobModel(2601)));
            Assert.AreEqual("The job with name 'test_job_name_2601' already exists.", ex.Message);
        }

        [Test]
        public void CreateJobGitHubRepoOwnerDoesNotExist()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.Create(BuildSystemJobMocks.GetCreateJobModel(2602, 1101, 1602))
            );
            Assert.AreEqual("oops", ex.Message);
        }

        [Test]
        public void CreateJobSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Create(BuildSystemJobMocks.GetCreateJobModel(2601, 1101, 1602, "git"));
            JsonAssert.AreEqual(new JenkinsUrlDto { JenkinsUrl = "http://job.example.com/", Id = 2604 }, actual);
            bundle.BuildSystemJobService.Received().Validate(Arg.Any<CreateJobModel>());
            bundle.JenkinsService.Received().CreateRootFolder("test product short name 1502");
            bundle
                .JenkinsService.Received()
                .CreateFolder("test product short name 1502", "test_product_short_name_1502", "test_component_config_short_name_1602");
            bundle.JenkinsService.Received().CreatePath("test product short name 1502", Arg.Any<JenkinsPath>(), Arg.Any<GithubInstance>());
        }

        #endregion

        #region Unit Tests for Update

        [Test]
        public void UpdateJobGithubInstanceNotFound()
        {
            var bundle = GetBundle();
            bundle.BuildSystemJobService.GetJob(234).Returns(BuildSystemJobMocks.GetJobDto());
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Update(BuildSystemJobMocks.GetCreateJobModel(2601, 0)));
            Assert.AreEqual("The github instance with id '0' was not found.", ex.Message);
        }

        [Test]
        public void UpdateJobAlreadyExists()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<AlreadyExistsException>(() =>
                bundle.Controller.Update(BuildSystemJobMocks.GetCreateJobModel(2603, 1101, 1603))
            );
            Assert.AreEqual("The job with name 'test_job_name_2603' already exists.", ex.Message);
        }

        [Test]
        public void UpdateJobServerNotReady()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<InvalidServerStatusException>(() =>
                bundle.Controller.Update(BuildSystemJobMocks.GetCreateJobModel(2602, 1101, 1603))
            );
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        [Test]
        public void UpdateJobGitHubRepoOwnerNotFound()
        {
            var bundle = GetBundle();
            bundle.BackendHelper.SearchForRepoForOwner(Arg.Any<string>(), Arg.Any<string>(), Arg.Any<GithubInstance>()).Returns("oops");
            bundle.BackendHelper.validateAgainstTaxonomyJobNameRegEx(Arg.Any<string>()).Returns(string.Empty);
            bundle.BuildSystemJobService.GetJob(234).Returns(BuildSystemJobMocks.GetJobDto());
            bundle.GithubInstanceService.Get(567).Returns(new GithubInstance());
            bundle.ProductService.GetServerStatus(456).Returns("ready");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.Update(BuildSystemJobMocks.GetCreateJobModel(2601)));
            Assert.AreEqual("oops", ex.Message);
        }

        [Test]
        public void UpdateJobSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Update(BuildSystemJobMocks.GetCreateJobModel(2601));
            JsonAssert.AreEqual(new JenkinsUrlDto { JenkinsUrl = "http://job.example.com/" }, actual);
            bundle.JenkinsService.Received().CreatePath("test product short name 1501", Arg.Any<JenkinsPath>(), Arg.Any<GithubInstance>());
            bundle.BuildSystemJobService.Received().Validate(Arg.Any<UpdateJobModel>());
            bundle.BuildSystemJobService.Received().UpdateJob(Arg.Any<BuildSystemJob>());
        }

        [Test]
        public void UpdateJobWithRenameSuccess()
        {
            var bundle = GetBundle();
            var model = BuildSystemJobMocks.GetCreateJobModel();
            model.Name = "updated_test_name";
            model.Type = BuildSystemJobMocks.GetJob().Type;
            var actual = bundle.Controller.Update(model);
            JsonAssert.AreEqual(new JenkinsUrlDto { JenkinsUrl = "http://job.example.com/" }, actual);
            bundle
                .JenkinsService.Received()
                .RenameFolder(
                    "test product short name 1501",
                    "test_product_short_name_1501/test component config short name 1601/test_job_name_2601",
                    "updated_test_name"
                );
            bundle.JenkinsService.Received().CreatePath("test product short name 1501", Arg.Any<JenkinsPath>(), Arg.Any<GithubInstance>());
            bundle.BuildSystemJobService.Received().UpdateJob(Arg.Any<BuildSystemJob>());
        }

        [Test]
        public void UpdateJobDifferentTypeSuccess()
        {
            var bundle = GetBundle();
            var model = BuildSystemJobMocks.GetCreateJobModel();
            model.Name = "updated_test_name";
            var actual = bundle.Controller.Update(model);
            JsonAssert.AreEqual(new JenkinsUrlDto { JenkinsUrl = "http://job.example.com/" }, actual);
            bundle.JenkinsService.Received().CreatePath("test product short name 1501", Arg.Any<JenkinsPath>(), Arg.Any<GithubInstance>());
            bundle.BuildSystemJobService.Received().UpdateJob(Arg.Any<BuildSystemJob>());
        }

        [Test]
        public void UpdateJobJenkinsBadRequest()
        {
            var bundle = GetBundle();
            var response = Substitute.For<HttpWebResponse>();
            response.StatusCode.Returns(HttpStatusCode.BadRequest);
            response.Headers.Returns(new WebHeaderCollection { "X-Error:Test error" });
            bundle
                .JenkinsService.CreatePath("test product short name 1501", Arg.Any<JenkinsPath>(), Arg.Any<GithubInstance>())
                .Returns(x =>
                {
                    throw new WebException("Test", null, WebExceptionStatus.ProtocolError, response);
                });
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.Update(BuildSystemJobMocks.GetCreateJobModel()));
            JsonAssert.AreEqual("Jenkins responded with: Test error", ex.Message);
        }

        #endregion

        #region Unit Tests for Delete

        [Test]
        public void DeleteJobSuccess()
        {
            var bundle = GetBundle();
            bundle.BuildSystemJobService.GetFlatJob(123).Returns(BuildSystemJobMocks.GetFlatJob());
            bundle.BackendHelper.validateAgainstTaxonomyNameRegEx(Arg.Any<string>()).Returns(string.Empty);
            bundle.JobTriggerConfigService.anyJobTriggerConfigByJobId(Arg.Any<int>()).Returns(true);
            bundle.ProductService.GetServerStatus(456).Returns("ready");
            bundle.Controller.Delete(new DeleteByIdModel { Id = 123 });
            bundle.BuildSystemJobService.Received().DeleteJob(123);
        }

        [Test]
        public void DeleteJobDoesNotExist()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Delete(new DeleteByIdModel { Id = 234 }));
            Assert.AreEqual("The job with id '234' was not found.", ex.Message);
        }

        [Test]
        public void DeleteJobServerNotReady()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<InvalidServerStatusException>(() => bundle.Controller.Delete(new DeleteByIdModel { Id = 2603 }));
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        #endregion

        #region Unit Tests for Trigger

        [Test]
        public void TriggerJobIsMbButNoBranch()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BranchMissingException>(() =>
                bundle.Controller.Trigger(new TriggerBuildModel { Id = 2602, Parameters = new Dictionary<string, object>() })
            );
            Assert.AreEqual("The job 'test_job_name_2602' is a multi branch pipeline. Please provide a branch to trigger.", ex.Message);
        }

        [Test]
        public void TriggerServerIsNotReady()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<InvalidServerStatusException>(() =>
                bundle.Controller.Trigger(
                    new TriggerBuildModel
                    {
                        Id = 2602,
                        Branch = "master",
                        Parameters = new Dictionary<string, object>(),
                    }
                )
            );
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        [Test]
        public void TriggerUserNoBuildSystemLoginSuccess()
        {
            var bundle = GetBundle();
            // override the user, so that the membership service will return
            // a user object without a BuildSystemLogin property value
            bundle.ClaimHandler.GetLoggedInUsername().Returns("test user name 1402");
            var actual = bundle.Controller.Trigger(
                new TriggerBuildModel
                {
                    Id = 2601,
                    Branch = "master",
                    Parameters = new Dictionary<string, object> { { "foo", "bar" }, { "orbitGUID", "thisValueShouldGetOverwritten" } },
                }
            );
            JsonAssert.AreEqual(
                new TriggerBuildDto
                {
                    JobUrl =
                        "http://example.com/job/test_product_short_name_1501/job/test_component_config_short_name_1601/job/test_job_name_2601/",
                    orbitGUID = "MOCK_GUID",
                },
                actual
            );

            bundle
                .JenkinsService.Received()
                .TriggerBuild(
                    "test product short name 1501",
                    "test user name 1402",
                    Arg.Is<IEnumerable<string>>(list =>
                        list.SequenceEqual(
                            new string[]
                            {
                                "test_product_short_name_1501",
                                "test_component_config_short_name_1601",
                                "test_job_name_2601",
                                "master",
                            }
                        )
                    ),
                    Arg.Is<Dictionary<string, object>>(dict =>
                        dict.Count == 2
                        && dict.SequenceEqual(new Dictionary<string, object> { { "foo", "bar" }, { "orbitGUID", "MOCK_GUID" } })
                    )
                );
        }

        [Test]
        public void TriggerSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Trigger(
                new TriggerBuildModel
                {
                    Id = 2601,
                    Branch = "master",
                    Parameters = new Dictionary<string, object> { { "foo", "bar" }, { "orbitGUID", "thisValueShouldGetOverwritten" } },
                }
            );
            JsonAssert.AreEqual(
                new TriggerBuildDto
                {
                    JobUrl =
                        "http://example.com/job/test_product_short_name_1501/job/test_component_config_short_name_1601/job/test_job_name_2601/",
                    orbitGUID = "MOCK_GUID",
                },
                actual
            );

            bundle
                .JenkinsService.Received()
                .TriggerBuild(
                    "test product short name 1501",
                    "test user login 1401",
                    Arg.Is<IEnumerable<string>>(list =>
                        list.SequenceEqual(
                            new string[]
                            {
                                "test_product_short_name_1501",
                                "test_component_config_short_name_1601",
                                "test_job_name_2601",
                                "master",
                            }
                        )
                    ),
                    Arg.Is<Dictionary<string, object>>(dict =>
                        dict.Count == 2
                        && dict.SequenceEqual(new Dictionary<string, object> { { "foo", "bar" }, { "orbitGUID", "MOCK_GUID" } })
                    )
                );
        }

        #endregion

        #region Unit Tests for WebhookJobTrigger

        [Test]
        public void WebhookJobTriggerNoJobId()
        {
            var bundle = GetBundle();
            var model = new TriggerBuildModel
            {
                Id = 0,
                Parameters = new Dictionary<string, object> { { "branch", "master" }, { "parameter1", "testParameter" } },
            };
            bundle.BackendHelper.GetParameters().Returns(model);
            var ex = Assert.ThrowsAsync<BadRequestException>(() => bundle.Controller.WebhookJobTrigger());
            Assert.AreEqual("The job id was not passed in as a parameter.", ex.Message);
        }

        [Test]
        public async Task WebhookJobTriggerSuccess()
        {
            var bundle = GetBundle();
            bundle.BuildSystemJobService.GetJob(234).Returns(BuildSystemJobMocks.GetJobDto());
            var model = new TriggerBuildModel
            {
                Id = 0,
                Parameters = new Dictionary<string, object>
                {
                    { "jobId", "2601" },
                    { "branch", "master" },
                    { "parameter1", "testParameter" },
                },
            };
            bundle.BackendHelper.GetParameters().Returns(model);
            var actual = await bundle.Controller.WebhookJobTrigger();
            JsonAssert.AreEqual(
                new TriggerBuildDto
                {
                    JobUrl =
                        "http://example.com/job/test_product_short_name_1501/job/test_component_config_short_name_1601/job/test_job_name_2601/",
                    orbitGUID = "MOCK_GUID",
                },
                actual
            );
            bundle
                .JenkinsService.Received()
                .TriggerBuild(
                    "test product short name 1501",
                    "test user login 1401",
                    Arg.Is<IEnumerable<string>>(list =>
                        list.SequenceEqual(
                            new string[]
                            {
                                "test_product_short_name_1501",
                                "test_component_config_short_name_1601",
                                "test_job_name_2601",
                                "master",
                            }
                        )
                    ),
                    Arg.Is<Dictionary<string, object>>(dict => dict.Count == 2)
                );
        }

        [Test]
        public async Task WebhookJobTriggerAnonymousSuccess()
        {
            var bundle = GetBundle();
            var model = new TriggerBuildModel
            {
                Id = 0,
                Parameters = new Dictionary<string, object>
                {
                    { "jobId", "2601" },
                    { "branch", "master" },
                    { "parameter1", "testParameter" },
                },
            };
            bundle.BackendHelper.GetParameters().Returns(model);
            bundle.ClaimHandler.GetLoggedInUsername().Returns(string.Empty);
            var actual = await bundle.Controller.WebhookJobTrigger();
            JsonAssert.AreEqual(
                new TriggerBuildDto
                {
                    JobUrl =
                        "http://example.com/job/test_product_short_name_1501/job/test_component_config_short_name_1601/job/test_job_name_2601/",
                    orbitGUID = "MOCK_GUID",
                },
                actual
            );

            bundle
                .JenkinsService.Received()
                .TriggerBuild(
                    "test product short name 1501",
                    "upstream-process",
                    Arg.Is<IEnumerable<string>>(list =>
                        list.SequenceEqual(
                            new string[]
                            {
                                "test_product_short_name_1501",
                                "test_component_config_short_name_1601",
                                "test_job_name_2601",
                                "master",
                            }
                        )
                    ),
                    Arg.Is<Dictionary<string, object>>(dict => dict.Count == 2)
                );
        }

        #endregion

        #region Unit Tests for GetBuildSystemJobIdByName

        [Test]
        public void GetBuildSystemJobIdByNameNoProduct()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.GetBuildSystemJobIdByName("invalid", "test component config short name 1601", "test job name 2601")
            );
            Assert.AreEqual("The product with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void GetBuildSystemJobIdByNameNoComponent()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.GetBuildSystemJobIdByName("test product short name 1501", "invalid", "test job name 2601")
            );
            Assert.AreEqual("The component with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void GetBuildSystemJobIdByNameNoJob()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.GetBuildSystemJobIdByName(
                    "test product short name 1501",
                    "test component config short name 1601",
                    "invalid"
                )
            );
            Assert.AreEqual("The job with name 'invalid' was not found.", ex.Message);
            bundle.BuildSystemJobService.Received().GetJob(1601, "invalid");
        }

        [Test]
        public void GetBuildSystemJobIdByNameSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetBuildSystemJobIdByName(
                "test product short name 1501",
                "test component config short name 1601",
                "test job name 2601"
            );
            JsonAssert.AreEqual(new JobIdDto { BuildSystemJobId = 2601 }, actual);
        }
        #endregion

        #region Unit Tests for GetBuildSystemJobByJobId

        [Test]
        public void GetBuildSystemJobByIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetBuildSystemJobByJobId(2601);
            JsonAssert.AreEqual(BuildSystemJobMocks.GetJobDto(), actual);
        }

        #endregion
    }
}

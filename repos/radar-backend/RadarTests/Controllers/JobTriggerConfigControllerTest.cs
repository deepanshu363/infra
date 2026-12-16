using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local;
using RadarBackend.Models.Output.Trigger;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class JobTriggerConfigControllerTest
    {
        private class TestBundle
        {
            public required IJobTriggerConfigService JobTriggerConfigService { get; set; }
            public required IBuildSystemJobService BuildSystemJobService { get; set; }
            public required IJenkinsService JenkinsService { get; set; }
            public required IProductService ProductService { get; set; }
            public required JobTriggerConfigController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var jobTriggerConfigService = Dependencies.GetInstance<IJobTriggerConfigService>();
            var buildSystemJobService = Dependencies.GetInstance<IBuildSystemJobService>();
            var jenkinsService = Dependencies.GetInstance<IJenkinsService>();
            var productService = Dependencies.GetInstance<IProductService>();
            return new TestBundle
            {
                BuildSystemJobService = buildSystemJobService,
                JobTriggerConfigService = jobTriggerConfigService,
                JenkinsService = jenkinsService,
                ProductService = productService,
                Controller = new JobTriggerConfigController(jobTriggerConfigService, buildSystemJobService, jenkinsService, productService),
            };
        }

        [Test]
        public void JobTriggerParameterConfigsTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.JobTriggerParameterConfigs();
            JsonAssert.AreEqual(JobTriggerMocks.GetMockParamaterConfigs(), actual);
        }

        [Test]
        public void GetJobBranchesJobDoesntExistTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.GetJobBranches(0));
            Assert.AreEqual("The job with id '0' was not found.", ex.Message);
        }

        [Test]
        public void GetJobBranchesJobIsNotMbTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.GetJobBranches(2602));
            Assert.AreEqual("The job is not a multi branch pipeline job.", ex.Message);
        }

        [Test]
        public void GetJobBranchesServerNotReadyTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<InvalidServerStatusException>(() => bundle.Controller.GetJobBranches(2603));
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        [Test]
        public void GetJobBranchesSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetJobBranches(2601);
            JsonAssert.AreEqual(new List<string> { "test branch" }, actual);
        }

        [Test]
        public void GetJobParametersServerNotReadyTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<InvalidServerStatusException>(() => bundle.Controller.GetJobParameters(2602));
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        [Test]
        public void GetJobParametersSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetJobParameters(2603, "test branch");
            JsonAssert.AreEqual(JenkinsMocks.GetJenkinsUrlAndParametersDto(), actual);
        }

        [Test]
        public void JobTriggerConfigSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.JobTriggerConfig(1501);
            JsonAssert.AreEqual(JobTriggerMocks.GetTriggerDtos(), actual);
        }

        [Test]
        public void JobTriggerConfigSuccessEmptyListOfComponentsTest()
        {
            var bundle = GetBundle();
            bundle.JobTriggerConfigService.getJobTriggerConfigsByProductId(123).Returns(new List<TriggerDto>());
            var actual = bundle.Controller.JobTriggerConfig(123);
            JsonAssert.AreEqual(new List<object>(), actual);
        }

        [Test]
        public void CreateJobTriggerConfigMbJobNoBranchTest()
        {
            var bundle = GetBundle();
            bundle.BuildSystemJobService.GetJob(123).Returns(BuildSystemJobMocks.GetJobDto());
            var ex = Assert.Throws<BranchMissingException>(() => bundle.Controller.JobTriggerConfig(JobTriggerMocks.GetModel()));
            Assert.AreEqual("The job 'test_job_name_2601' is a multi branch pipeline. Please provide a branch to trigger.", ex.Message);
        }

        [Test]
        public void CreateJobTriggerConfigNameExistsTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<AlreadyExistsException>(() =>
                bundle.Controller.JobTriggerConfig(JobTriggerMocks.GetModel(3901, "test branch"))
            );
            Assert.AreEqual("The trigger with name 'test trigger name 3901' already exists.", ex.Message);
        }

        [Test]
        public void CreateJobTriggerConfigSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.JobTriggerConfig(JobTriggerMocks.GetModel(0, "test branch"));
            JsonAssert.AreEqual(JobTriggerMocks.GetMockTriggerDto(), actual);
        }

        [Test]
        public void EditJobTriggerConfigNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.EditJobTriggerConfig(JobTriggerMocks.GetModel(0)));
            Assert.AreEqual("The trigger with id '0' was not found.", ex.Message);
        }

        [Test]
        public void EditJobTriggerConfigMbJobNoBranchTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BranchMissingException>(() => bundle.Controller.EditJobTriggerConfig(JobTriggerMocks.GetModel()));
            Assert.AreEqual("The job 'test_job_name_2601' is a multi branch pipeline. Please provide a branch to trigger.", ex.Message);
        }

        [Test]
        public void EditJobTriggerConfigNameExistsTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<AlreadyExistsException>(() =>
                bundle.Controller.EditJobTriggerConfig(JobTriggerMocks.GetModel(3901, "test branch"))
            );
            Assert.AreEqual("The trigger with name 'test trigger name 3901' already exists.", ex.Message);
        }

        [Test]
        public void EditJobTriggerConfigSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.EditJobTriggerConfig(JobTriggerMocks.GetModel(3901, "test branch", "new name"));
            JsonAssert.AreEqual(JobTriggerMocks.GetMockTriggerDto(), actual);
        }

        [Test]
        public void DeleteJobTriggerConfigDoesNotExistTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.DeleteJobTriggerConfig(new DeleteByIdModel { Id = 0 }));
            Assert.AreEqual("The trigger with id '0' was not found.", ex.Message);
        }

        [Test]
        public void DeleteJobTriggerConfigSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.DeleteJobTriggerConfig(new DeleteByIdModel { Id = 3901 });
            bundle.JobTriggerConfigService.Received().deleteJobTriggerConfigById(3901);
        }
    }
}

using NSubstitute;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class BuildSystemJobServiceTest
    {
        private class TestBundle
        {
            public required IJenkinsService JenkinsService { get; set; }
            public required IBackendHelper BackendHelper { get; set; }
            public required IBuildSystemJobRepository Repository { get; set; }
            public required BuildSystemJobService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var jenkinsService = Dependencies.GetInstance<IJenkinsService>();
            var backendHelper = Dependencies.GetInstance<IBackendHelper>();
            var buildSystemJobRepository = Dependencies.GetInstance<IBuildSystemJobRepository>();
            return new TestBundle
            {
                JenkinsService = jenkinsService,
                BackendHelper = backendHelper,
                Repository = buildSystemJobRepository,
                Service = new BuildSystemJobService(jenkinsService, backendHelper, buildSystemJobRepository),
            };
        }

        #region Tests

        [Test]
        public void GetJobByIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetJob(2601);
            JsonAssert.AreEqual(BuildSystemJobMocks.GetJobDto(), actual);
            bundle.Repository.Received().GetJob(2601);
        }

        [Test]
        public void GetJobByIdNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetJob(0));
            Assert.AreEqual("The job with id '0' was not found.", ex.Message);
        }

        [Test]
        public void GetJobByConfigIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetJob(1601, "test job name 2601");
            JsonAssert.AreEqual(BuildSystemJobMocks.GetJobDto(), actual);
        }

        [Test]
        public void GetJobByConfigIdNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetJob(1601, "invalid"));
            Assert.AreEqual("The job with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void GetFlatJobSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetFlatJob(2601);
            JsonAssert.AreEqual(BuildSystemJobMocks.GetFlatJob(), actual);
        }

        [Test]
        public void GetFlatJobNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetFlatJob(0));
            Assert.AreEqual("The job with id '0' was not found.", ex.Message);
        }

        [Test]
        public void GetJobsForConfigSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetJobsForConfig(123);
            JsonAssert.AreEqual(BuildSystemJobMocks.GetJobsDtos(), actual);
        }

        [Test]
        public void GetJobsForProductSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetJobsForProduct(1501);
            JsonAssert.AreEqual(BuildSystemJobMocks.GetJobsDtos(), actual);
        }

        [Test]
        public void CreateJobSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CreateJob(BuildSystemJobMocks.GetJob(2604));
            bundle.Repository.Received().CreateJob(Arg.Is<BuildSystemJob>(j => j.Id == 2604));
            JsonAssert.AreEqual(2604, actual);
        }

        [Test]
        public void UpdateJobSuccess()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateJob(BuildSystemJobMocks.GetJob(2601));
            bundle.Repository.Received().UpdateJob(Arg.Is<BuildSystemJob>(j => j.Id == 2601));
        }

        [Test]
        public void DeleteJobSuccess()
        {
            var bundle = GetBundle();
            bundle.Service.DeleteJob(2601);
            bundle.Repository.Received().DeleteJob(2601);
        }

        [Test]
        public void ValidateBadName()
        {
            var bundle = GetBundle();
            var model = BuildSystemJobMocks.GetCreateJobModel();
            model.Name = "test_name";
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.Validate(model));
            Assert.AreEqual("Invalid name. oops", ex.Message);
        }

        [Test]
        public void ValidateNameWithSpaces()
        {
            var bundle = GetBundle();
            var model = BuildSystemJobMocks.GetCreateJobModel();
            model.Name = "test name";
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.Validate(model));
            Assert.AreEqual("Invalid name. Please use _ instead of spaces.", ex.Message);
        }

        [Test]
        public void ValidateBadType()
        {
            var bundle = GetBundle();
            var model = BuildSystemJobMocks.GetCreateJobModel();
            model.Type = "invalid";
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.Validate(model));
            Assert.AreEqual("Invalid type 'invalid'.", ex.Message);
        }

        [Test]
        public void ValidateBadProvider()
        {
            var bundle = GetBundle();
            var model = BuildSystemJobMocks.GetCreateJobModel();
            model.Type = "mb pipeline";
            model.ScmProvider = "invalid";
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.Validate(model));
            Assert.AreEqual("Invalid SCM provider 'invalid'.", ex.Message);
        }

        [Test]
        public void ValidateBadTrust()
        {
            var bundle = GetBundle();
            var model = BuildSystemJobMocks.GetCreateJobModel();
            model.Type = "mb pipeline";
            model.ScmProvider = "github";
            model.BuildForkTrust = "invalid";
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.Validate(model));
            Assert.AreEqual("Invalid build fork trust 'invalid'.", ex.Message);
        }

        [Test]
        public void ValidateBadGithubType()
        {
            var bundle = GetBundle();
            var model = BuildSystemJobMocks.GetCreateJobModel();
            model.Type = "pipeline";
            model.ScmProvider = "github";
            model.BuildForkTrust = "everyone";
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.Validate(model));
            Assert.AreEqual("Job type is invalid. GitHub only supports multi branch jobs.", ex.Message);
        }

        [Test]
        public void ValidateSuccess()
        {
            var bundle = GetBundle();
            var model = BuildSystemJobMocks.GetCreateJobModel();
            model.Type = "mb pipeline";
            model.ScmProvider = "github";
            model.BuildForkTrust = "everyone";
            Assert.DoesNotThrow(() => bundle.Service.Validate(model));
        }

        #endregion
    }
}

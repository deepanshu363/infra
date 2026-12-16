using NSubstitute;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class JobTriggerConfigServiceTest
    {
        private class TestBundle
        {
            public required IJobTriggerConfigRepository JobTriggerConfigRepository { get; set; }
            public required IComponentRepository ComponentRepository { get; set; }
            public required IBuildSystemJobRepository BuildSystemJobRepository { get; set; }
            public required ITriggerHelper TriggerHelper { get; set; }
            public required INotificationService NotificationService { get; set; }
            public required JobTriggerConfigService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var jobTriggerConfigRepository = Dependencies.GetInstance<IJobTriggerConfigRepository>();
            var componentRepository = Dependencies.GetInstance<IComponentRepository>();
            var buildSystemJobRepository = Dependencies.GetInstance<IBuildSystemJobRepository>();
            var triggerHelper = Dependencies.GetInstance<ITriggerHelper>();
            var notificationService = Dependencies.GetInstance<INotificationService>();
            return new TestBundle
            {
                JobTriggerConfigRepository = jobTriggerConfigRepository,
                ComponentRepository = componentRepository,
                BuildSystemJobRepository = buildSystemJobRepository,
                TriggerHelper = triggerHelper,
                NotificationService = notificationService,
                Service = new JobTriggerConfigService(
                    jobTriggerConfigRepository,
                    componentRepository,
                    buildSystemJobRepository,
                    triggerHelper,
                    notificationService
                ),
            };
        }

        [Test]
        public void GetAllParameterConfigsTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getAllParameterConfigs();
            var expected = new List<string> { "test parameter name 1" };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void CreateJobTriggerConfigTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.createJobTriggerConfig(JobTriggerMocks.GetMockModel(0));
            JsonAssert.AreEqual(JobTriggerMocks.GetMockTriggerDto(), actual);
        }

        [Test]
        public void EditJobTriggerConfigTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.editJobtriggerConfig(JobTriggerMocks.GetMockModel(123));
            JsonAssert.AreEqual(JobTriggerMocks.GetMockTriggerDto(), actual);
        }

        [Test]
        public void GetJobTriggerConfigsByComponentIdTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getJobTriggerConfigsByComponentId(1701);
            JsonAssert.AreEqual(JobTriggerMocks.GetConfigs(), actual);
        }

        [Test]
        public void ExistsTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.Exists(3901);
            Assert.IsTrue(actual);
        }

        [Test]
        public void ExistsInProductTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.ExistsInProduct(3901, "test", 1601);
            Assert.IsTrue(actual);
        }

        [Test]
        public void DeleteJobTriggerConfigByIdTest()
        {
            var bundle = GetBundle();
            bundle.Service.Exists(3901);
            bundle.JobTriggerConfigRepository.Received().deleteJobTriggerConfigById(3901);
        }

        [Test]
        public void AnyJobTriggerConfigByJobIdTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.anyJobTriggerConfigByJobId(3901);
            Assert.IsTrue(actual);
        }

        [Test]
        public void GetJobTriggerConfigsTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getJobTriggerConfigs(t => true);
            var expected = JobTriggerMocks.GetMockTriggersDto();
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void GetJobTriggerConfigsByProductIdOneTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getJobTriggerConfigsByProductId(1501);
            var expected = JobTriggerMocks.GetMockTriggersDto();
            JsonAssert.AreEqual(expected, actual);
        }
    }
}

using Microsoft.Extensions.Logging;
using NSubstitute;
using RadarBackend.Actions.impl;
using RadarBackend.Configuration;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Services;

namespace RadarTests.Actions
{
    public class TriggerJobTest
    {
        private class TestBundle
        {
            public required IAuthenticationConfiguration AuthenticationConfiguration { get; set; }
            public required IBuildService BuildService { get; set; }
            public required IBuildSystemJobService BuildSystemJobService { get; set; }
            public required IComponentService ComponentService { get; set; }
            public required IJenkinsService JenkinsService { get; set; }
            public required IJobTriggerConfigService JobTriggerConfigService { get; set; }
            public required INotificationService NotificationService { get; set; }
            public required IProductService ProductService { get; set; }
            public required ILogger<TriggerJob> Logger { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required TriggerJob Action { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var authenticationConfiguration = Dependencies.GetInstance<IAuthenticationConfiguration>();
            var buildService = Dependencies.GetInstance<IBuildService>();
            var buildSystemJobService = Dependencies.GetInstance<IBuildSystemJobService>();
            var componentService = Dependencies.GetInstance<IComponentService>();
            var jenkinsService = Dependencies.GetInstance<IJenkinsService>();
            var jobTriggerConfigService = Dependencies.GetInstance<IJobTriggerConfigService>();
            var notificationService = Dependencies.GetInstance<INotificationService>();
            var productService = Dependencies.GetInstance<IProductService>();
            var logger = Dependencies.GetInstance<ILogger<TriggerJob>>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                AuthenticationConfiguration = authenticationConfiguration,
                BuildService = buildService,
                BuildSystemJobService = buildSystemJobService,
                ComponentService = componentService,
                JenkinsService = jenkinsService,
                JobTriggerConfigService = jobTriggerConfigService,
                NotificationService = notificationService,
                ProductService = productService,
                Logger = logger,
                TimeProvider = timeProvider,
                Action = new TriggerJob(
                    authenticationConfiguration,
                    buildService,
                    buildSystemJobService,
                    componentService,
                    jenkinsService,
                    jobTriggerConfigService,
                    notificationService,
                    productService,
                    logger,
                    timeProvider
                ),
            };
        }

        [Test]
        public void ExecuteExceptionTest()
        {
            var bundle = GetBundle();
            bundle
                .JobTriggerConfigService.getJobTriggerConfigsByComponentId(Arg.Any<int>())
                .Returns(x =>
                {
                    throw new Exception();
                });
            var actual = bundle.Action.Execute(ActionMocks.GetModel());
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerJob",
                    Type = "Error",
                    Message = "Exception of type 'System.Exception' was thrown.",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void ExecuteNoParamsSuccessTest()
        {
            var bundle = GetBundle();
            bundle.JobTriggerConfigService.getJobTriggerConfigsByComponentId(Arg.Any<int>()).Returns(GetMockConfigsNoParams());
            var actual = bundle.Action.Execute(ActionMocks.GetModel());
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerJob",
                    Type = "Info",
                    Message = "Successfully triggered downstream job 'test_job_name_2601'.",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
            bundle
                .JenkinsService.Received()
                .TriggerBuild(
                    Arg.Any<string>(),
                    "svc-orbit-radar",
                    Arg.Is<IEnumerable<string>>(list =>
                        list.SequenceEqual(
                            new string[]
                            {
                                "test_product_short_name_1501",
                                "test component config short name 1601",
                                "test_job_name_2601",
                                "test",
                            }
                        )
                    ),
                    Arg.Is<Dictionary<string, object>>(dict => dict.Count == 0)
                );
        }

        [Test]
        public void ExecuteNoServerError()
        {
            var bundle = GetBundle();
            var actual = bundle.Action.Execute(ActionMocks.GetModel(product_id: 1506));
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerJob",
                    Type = "Error",
                    Message = "The job can't be triggered because there is no server provisioned for the specified product.",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void ExecuteNoParamsTriggeringJobFailedTest()
        {
            var bundle = GetBundle();
            bundle.JobTriggerConfigService.getJobTriggerConfigsByComponentId(Arg.Any<int>()).Returns(GetMockConfigsNoParams());
            bundle.JenkinsService.GetServerUrl(Arg.Any<string>()).Returns("http://example.com");
            bundle
                .JenkinsService.When(x =>
                    x.TriggerBuild(
                        Arg.Any<string>(),
                        Arg.Any<string>(),
                        Arg.Any<IEnumerable<string>>(),
                        Arg.Any<Dictionary<string, object>>()
                    )
                )
                .Throw(new ApplicationException("oops"));
            var actual = bundle.Action.Execute(ActionMocks.GetModel());
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerJob",
                    Type = "Error",
                    Message =
                        "Failed to trigger job test product short name 1501/test component config short name 1601/test_job_name_2601 on milestone change for component test component config short name 1601/test component version 1701",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
            bundle
                .JenkinsService.Received()
                .TriggerBuild(
                    Arg.Any<string>(),
                    "svc-orbit-radar",
                    Arg.Is<IEnumerable<string>>(list =>
                        list.SequenceEqual(
                            new string[]
                            {
                                "test_product_short_name_1501",
                                "test component config short name 1601",
                                "test_job_name_2601",
                                "test",
                            }
                        )
                    ),
                    Arg.Is<Dictionary<string, object>>(dict => dict.Count == 0)
                );
        }

        [Test]
        public void ExecuteNoParamsTriggeringJobWithParamsTest()
        {
            var bundle = GetBundle();
            bundle.JobTriggerConfigService.getJobTriggerConfigsByComponentId(Arg.Any<int>()).Returns(GetMockConfigsWithParams());
            bundle.JenkinsService.GetServerUrl(Arg.Any<string>()).Returns("http://example.com");
            var actual = bundle.Action.Execute(ActionMocks.GetModel());
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerJob",
                    Type = "Info",
                    Message = "Successfully triggered downstream job 'test_job_name_2601'.",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
            bundle
                .JenkinsService.Received()
                .TriggerBuild(
                    Arg.Any<string>(),
                    "svc-orbit-radar",
                    Arg.Is<IEnumerable<string>>(list =>
                        list.SequenceEqual(
                            new string[]
                            {
                                "test_product_short_name_1501",
                                "test component config short name 1601",
                                "test_job_name_2601",
                                "test",
                            }
                        )
                    ),
                    Arg.Is<Dictionary<string, object>>(dict => dict.Count == 1)
                );
        }

        [Test]
        public void ExecuteWrongParamsTest()
        {
            var bundle = GetBundle();
            bundle.JobTriggerConfigService.getJobTriggerConfigsByComponentId(Arg.Any<int>()).Returns(GetMockConfigsWithParamsError());
            bundle.JenkinsService.GetServerUrl(Arg.Any<string>()).Returns("http://example.com");
            var actual = bundle.Action.Execute(ActionMocks.GetModel());
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerJob",
                    Type = "Error",
                    Message =
                        "Parameter is not configured correctly. Unknown type: 'Doesn't exist'. Failed to trigger job 'test_job_name_2601'.",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void ExecuteEmptyValueTest()
        {
            var bundle = GetBundle();
            bundle.JobTriggerConfigService.getJobTriggerConfigsByComponentId(Arg.Any<int>()).Returns(GetMockConfigsWithParams());
            bundle
                .ComponentService.getComponentById(Arg.Any<int>())
                .Returns(new Component { Product = new Product() { ProductShortName = "test" } });
            bundle.JenkinsService.GetServerUrl(Arg.Any<string>()).Returns("http://example.com");
            var actual = bundle.Action.Execute(ActionMocks.GetModel());
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerJob",
                    Type = "Error",
                    Message = "Could not determine the value of parameter 'test' for job 'test_job_name_2601'.",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void ExecuteTriggeringJobWithServerNotReadyTest()
        {
            var bundle = GetBundle();
            bundle.JobTriggerConfigService.getJobTriggerConfigsByComponentId(Arg.Any<int>()).Returns(GetMockConfigsWithParams());
            var actual = bundle.Action.Execute(ActionMocks.GetModel(product_id: 1503));
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerJob",
                    Type = "Error",
                    Message = "The job can't be triggered because the server is at status 'invalid'.",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        private IEnumerable<JobTriggerConfig> GetMockConfigsNoParams() =>
            [
                new JobTriggerConfig
                {
                    Id = 4301,
                    Branch = "test",
                    BuildMilestoneId = 3601,
                    BuildSystemJobId = 2601,
                },
            ];

        private IEnumerable<JobTriggerConfig> GetMockConfigsWithParams() =>
            [
                new JobTriggerConfig
                {
                    Id = 4301,
                    Branch = "test",
                    BuildMilestoneId = 3601,
                    BuildSystemJobId = 2601,
                    JobTriggerParameters =
                    [
                        new JobTriggerParameter
                        {
                            Key = "test",
                            JobTriggerConfigId = 4301,
                            JobTriggerParameterValues =
                            [
                                new JobTriggerParameterValue
                                {
                                    Seq = 1,
                                    Value = "",
                                    JobParameterConfig = new JobTriggerParameterConfig { Type = "Literal" },
                                },
                                new JobTriggerParameterValue
                                {
                                    Seq = 2,
                                    Value = "test",
                                    JobParameterConfig = new JobTriggerParameterConfig { Type = "Literal" },
                                },
                                new JobTriggerParameterValue
                                {
                                    Seq = 3,
                                    Value = "test",
                                    JobParameterConfig = new JobTriggerParameterConfig
                                    {
                                        Type = "BuildReflection",
                                        ColumnName = "BuildNumber",
                                    },
                                },
                                new JobTriggerParameterValue
                                {
                                    Seq = 4,
                                    Value = "test",
                                    JobParameterConfig = new JobTriggerParameterConfig
                                    {
                                        Type = "ComponentReflection",
                                        ColumnName = "ComponentVersion",
                                    },
                                },
                                new JobTriggerParameterValue
                                {
                                    Seq = 5,
                                    Value = "test",
                                    JobParameterConfig = new JobTriggerParameterConfig
                                    {
                                        Type = "ComponentConfigReflection",
                                        ColumnName = "ShortName",
                                    },
                                },
                                new JobTriggerParameterValue
                                {
                                    Seq = 6,
                                    Value = "test",
                                    JobParameterConfig = new JobTriggerParameterConfig
                                    {
                                        Type = "ProductReflection",
                                        ColumnName = "ProductShortName",
                                    },
                                },
                            ],
                        },
                    ],
                },
            ];

        private IEnumerable<JobTriggerConfig> GetMockConfigsWithParamsError() =>
            [
                new JobTriggerConfig
                {
                    Id = 4301,
                    Branch = "test",
                    BuildMilestoneId = 3601,
                    BuildSystemJobId = 2601,
                    JobTriggerParameters =
                    [
                        new JobTriggerParameter
                        {
                            Key = "test",
                            JobTriggerConfigId = 4301,
                            JobTriggerParameterValues =
                            [
                                new JobTriggerParameterValue
                                {
                                    Seq = 1,
                                    Value = "test",
                                    JobParameterConfig = new JobTriggerParameterConfig { Type = "Doesn't exist" },
                                },
                            ],
                        },
                    ],
                },
            ];
    }
}

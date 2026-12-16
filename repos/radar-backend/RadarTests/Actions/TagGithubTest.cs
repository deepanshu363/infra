using Microsoft.Extensions.Logging;
using NSubstitute;
using RadarBackend.Actions.impl;
using RadarBackend.Configuration;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Services;

namespace RadarTests.Actions
{
    public class TagGithubTest
    {
        private class TestBundle
        {
            public required IBomService BomService { get; set; }
            public required IIntegrationConfiguration IntegrationConfiguration { get; set; }
            public required ILogger<TagGithub> Logger { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required TagGithub Action { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var bomService = Dependencies.GetInstance<IBomService>();
            var integrationConfiguration = Dependencies.GetInstance<IIntegrationConfiguration>();
            var logger = Dependencies.GetInstance<ILogger<TagGithub>>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                BomService = bomService,
                IntegrationConfiguration = integrationConfiguration,
                Logger = logger,
                TimeProvider = timeProvider,
                Action = new TagGithub(bomService, integrationConfiguration, logger, timeProvider),
            };
        }

        [Test]
        public void ExecuteTagGithubSuccessTest()
        {
            var bundle = GetBundle();
            var model = ActionMocks.GetModel();
            var actual = bundle.Action.Execute(model);
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TagGithub",
                    Type = "Info",
                    Message =
                        "Successfully tagged build in GitHub with tag 'test_product_short_name_1501_test component config short name 1601_vtest component version 1701_btest build number'.",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void ExecuteTagGithubFailedTest()
        {
            var bundle = GetBundle();
            bundle.BomService.TagGitCodeExport(Arg.Any<FlatCodeExport>(), Arg.Any<string>()).Returns("ERROR");
            var model = ActionMocks.GetModel();
            var actual = bundle.Action.Execute(model);
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TagGithub",
                    Type = "Error",
                    Message = "ERROR",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void ExecuteTagGithubExceptionTest()
        {
            var bundle = GetBundle();
            string errorMessageThrown = "This is a test";
            bundle
                .BomService.TagGitCodeExport(Arg.Any<FlatCodeExport>(), Arg.Any<string>())
                .Returns(x =>
                {
                    throw new Exception(errorMessageThrown);
                });
            var model = ActionMocks.GetModel();
            var actual = bundle.Action.Execute(model);
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TagGithub",
                    Type = "Error",
                    Message = "This is a test",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void ExecuteTagGithubTurnedOffTest()
        {
            var bundle = GetBundle();
            bundle.IntegrationConfiguration.TagGithubStatus.Returns("off");
            var model = ActionMocks.GetModel();
            var actual = bundle.Action.Execute(model);
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TagGithub",
                    Type = "Warning",
                    Message = "GitHub tagging disabled in configuration",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void ExecuteTagGithubNotRequestedTest()
        {
            var bundle = GetBundle();
            var model = ActionMocks.GetModel(tag_github: false);
            var actual = bundle.Action.Execute(model);
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TagGithub",
                    Type = "Info",
                    Message = "GitHub tagging not requested",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }
    }
}

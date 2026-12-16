using Microsoft.Extensions.Logging;
using RadarBackend.Actions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Services;

namespace RadarTests.Actions
{
    public class SetRetainPermanentlyFlagTest
    {
        private class TestBundle
        {
            public required IBuildService BuildService { get; set; }
            public required ILogger<SetRetainPermanentlyFlag> Logger { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required SetRetainPermanentlyFlag Action { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var buildService = Dependencies.GetInstance<IBuildService>();
            var logger = Dependencies.GetInstance<ILogger<SetRetainPermanentlyFlag>>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                BuildService = buildService,
                Logger = logger,
                TimeProvider = timeProvider,
                Action = new SetRetainPermanentlyFlag(buildService, logger, timeProvider),
            };
        }

        [Test]
        public void SetRetainPermanentlyFlagSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Action.Execute(ActionMocks.GetModel());
            JsonAssert.AreEqual(BuildMilestoneMocks.GetActions(), actual);
        }

        [Test]
        public void SetRetainPermanentlyFlagExceptionTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Action.Execute(ActionMocks.GetModel(0));
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "SetRetainPermanentlyFlag",
                    Type = "Error",
                    Message = "OOPS!",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }
    }
}

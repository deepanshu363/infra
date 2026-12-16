using Microsoft.Extensions.Logging;
using NSubstitute;
using RadarBackend.Actions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Services;

namespace RadarTests.Actions
{
    public class TriggerAvScanTest
    {
        private class TestBundle
        {
            public required IAvScanService AvScanService { get; set; }
            public required ILogger<TriggerAvScan> Logger { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required TriggerAvScan Action { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var avScanService = Dependencies.GetInstance<IAvScanService>();
            var logger = Dependencies.GetInstance<ILogger<TriggerAvScan>>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                AvScanService = avScanService,
                Logger = logger,
                TimeProvider = timeProvider,
                Action = new TriggerAvScan(avScanService, logger, timeProvider),
            };
        }

        #region Unit Tests for TriggerAvScan

        [Test]
        public void AvscanStatusTest()
        {
            var bundle = GetBundle();
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerAvScan",
                    Type = "Warning",
                    Message = "Skipping avscan as the status is Successful.",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            var actual = bundle.Action.Execute(ActionMocks.GetModel(av_scan_status: "Successful"));
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void ArtifactoryUrlEmptyTest()
        {
            var bundle = GetBundle();
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerAvScan",
                    Type = "Warning",
                    Message = "Skipping avscan as the Artifactory url is empty.",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            var actual = bundle.Action.Execute(ActionMocks.GetModel(artifactory_url: string.Empty));
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void SuccessTest()
        {
            var bundle = GetBundle();
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerAvScan",
                    Type = "Info",
                    Message = "Successfully triggered avscan. Job id 'test job id'.",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            var actual = bundle.Action.Execute(ActionMocks.GetModel());
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void ExceptionTest()
        {
            var bundle = GetBundle();
            bundle
                .AvScanService.TriggerScan(3401)
                .Returns(x =>
                {
                    throw new Exception("oops");
                });
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "TriggerAvScan",
                    Type = "Error",
                    Message = "oops",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            var actual = bundle.Action.Execute(ActionMocks.GetModel());
            JsonAssert.AreEqual(expected, actual);
        }

        #endregion
    }
}

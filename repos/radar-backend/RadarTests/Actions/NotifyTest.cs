using RadarBackend.Actions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Services;

namespace RadarTests.Actions
{
    public class NotifyTest
    {
        #region Unit Tests Notify

        [Test]
        public void NotifySuccessTest()
        {
            var service = Dependencies.GetInstance<INotificationService>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            var action = new Notify(service, timeProvider);
            var model = ActionMocks.GetModel();
            var actual = action.Execute(model);
            var expected = new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = "Notify",
                    Type = "test type",
                    Message = "test message",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        #endregion
    }
}

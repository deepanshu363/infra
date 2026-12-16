using RadarBackend.Mocks;
using RadarBackend.Services;
using RadarBackend.Validators.impl;

namespace RadarTests.Validators
{
    public class MilestoneProgressionValidatorTest
    {
        [Test]
        public void NotValidTest()
        {
            var validator = new MilestoneProgressionValidator(Dependencies.GetInstance<IBuildService>());
            var actual = validator.Validate(ValidatorMocks.GetModel(milestone_id: 3602));
            Assert.AreEqual(
                "You cannot progress from milestone 'test milestone name 3602' to milestone 'test milestone name 3603'.",
                actual
            );
        }

        [Test]
        public void ValidTest()
        {
            var validator = new MilestoneProgressionValidator(Dependencies.GetInstance<IBuildService>());
            var actual = validator.Validate(ValidatorMocks.GetModel(3401));
            Assert.IsEmpty(actual);
        }
    }
}

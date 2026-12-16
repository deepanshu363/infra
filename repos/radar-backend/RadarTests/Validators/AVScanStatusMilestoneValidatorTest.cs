using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Services;
using RadarBackend.Validators.impl;

namespace RadarTests.Validators
{
    public class AvScanStatusMilestoneValidatorTest
    {
        [Test]
        public void IsValidBecauseSuccessful()
        {
            var validator = new AvScanStatusMilestoneValidator(Dependencies.GetInstance<IBuildService>());
            var model = ValidatorMocks.GetModel();
            model.BuildRecord.BuildArtifactArtifactory = new BuildArtifactArtifactory();
            Assert.IsEmpty(validator.Validate(model));
        }

        [Test]
        public void IsIValidBecauseNoArtifactsSuccessful()
        {
            var validator = new AvScanStatusMilestoneValidator(Dependencies.GetInstance<IBuildService>());
            var actual = validator.Validate(ValidatorMocks.GetModel(3402));
            Assert.IsEmpty(actual);
        }

        [Test]
        public void IsInvalidBecauseNotSuccessful()
        {
            var validator = new AvScanStatusMilestoneValidator(Dependencies.GetInstance<IBuildService>());
            var model = ValidatorMocks.GetModel(3402);
            model.BuildRecord.BuildArtifactArtifactory = new BuildArtifactArtifactory();
            Assert.AreEqual("The AV scan must complete successfully to proceed.", validator.Validate(model));
        }
    }
}

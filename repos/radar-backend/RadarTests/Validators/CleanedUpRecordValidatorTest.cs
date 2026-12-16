using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Validators.impl;

namespace RadarTests.Validators
{
    public class CleanedUpRecordValidatorTest
    {
        [Test]
        public void IsValidBecauseNullTest()
        {
            var validator = new CleanedUpRecordValidator();
            Assert.IsEmpty(validator.Validate(ValidatorMocks.GetModel()));
        }

        [Test]
        public void IsValidBecauseZero()
        {
            var validator = new CleanedUpRecordValidator();
            Assert.IsEmpty(validator.Validate(ValidatorMocks.GetModel(clean_up_complete: 0)));
        }

        [Test]
        public void IsInvalidBecauseOne()
        {
            var validator = new CleanedUpRecordValidator();
            Assert.AreEqual("Cannot promote a cleaned-up build.", validator.Validate(ValidatorMocks.GetModel(clean_up_complete: 1)));
        }
    }
}

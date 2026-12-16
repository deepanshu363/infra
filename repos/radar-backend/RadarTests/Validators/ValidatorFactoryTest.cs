using NSubstitute;
using RadarBackend.Validators.impl;

namespace RadarTests.Validators
{
    public class ValidatorFactoryTest
    {
        [Test]
        public void CreateInstanceTest()
        {
            var serviceProvider = Substitute.For<IServiceProvider>();
            serviceProvider.GetService(typeof(CleanedUpRecordValidator)).Returns(new CleanedUpRecordValidator());
            var validatorFactory = new ValidatorFactory(serviceProvider);
            var validator = validatorFactory.CreateValidator("CleanedUpRecordValidator");
            Assert.AreEqual(validator.GetType(), typeof(CleanedUpRecordValidator));
        }
    }
}

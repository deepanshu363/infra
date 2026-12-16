using System.Net;
using Provisioner.Libraries;
using Provisioner.Libraries.impl;

namespace ProvisionerTests.Libraries
{
    public class SigningCredentialsTest
    {
        [Test]
        public void TestGenerateSigningServiceToken_Valid()
        {
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().OrbitEnvironment.Returns("dev");
            mocker
                .GetSubstituteFor<ISettings>()
                .SigningServiceSecret.Returns("12345678901234567890123456789012");
            var signing = mocker.CreateInstance<Signing>();
            var result = signing.GenerateSigningServiceToken("user");
            Assert.NotNull(result);
            Assert.AreEqual(64, result.Length);
        }

        [Test]
        public void GenerateSigningServiceToken_Same_Input_Produces_Same_Output()
        {
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().OrbitEnvironment.Returns("dev");
            mocker
                .GetSubstituteFor<ISettings>()
                .SigningServiceSecret.Returns("12345678901234567890123456789012");
            var signing = mocker.CreateInstance<Signing>();
            var hash1 = signing.GenerateSigningServiceToken("user");
            var hash2 = signing.GenerateSigningServiceToken("user");
            Assert.AreEqual(hash1, hash2);
        }

        [Test]
        public void GenerateSigningServiceToken_When_Username_Is_Empty_Should_Throw()
        {
            var mocker = new AutoSubstitute();
            var signing = mocker.CreateInstance<Signing>();
            mocker.GetSubstituteFor<ISettings>().OrbitEnvironment.Returns("dev");
            mocker
                .GetSubstituteFor<ISettings>()
                .SigningServiceSecret.Returns("12345678901234567890123456789012");
            var ex = Assert.Throws<ArgumentException>(() =>
                signing.GenerateSigningServiceToken("")
            );
            StringAssert.Contains("invalid input", ex.Message);
        }

        [Test]
        public void GenerateSigningServiceToken_When_Secret_Is_Invalid_Length_Should_Throw()
        {
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().OrbitEnvironment.Returns("dev");
            mocker
                .GetSubstituteFor<ISettings>()
                .SigningServiceSecret.Returns("secret-is-too-short");
            var signing = mocker.CreateInstance<Signing>();
            var ex = Assert.Throws<ArgumentException>(() =>
                signing.GenerateSigningServiceToken("user")
            );
            StringAssert.Contains("secret must be 32 characters", ex.Message);
        }
    }
}

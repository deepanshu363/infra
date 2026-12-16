using System.Linq.Expressions;
using NSubstitute;
using RadarBackend.Mocks;
using RadarBackend.Models.Local.Signing;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class SigningServiceTest
    {
        private class TestBundle
        {
            public required ISigningRepository Repository { get; set; }
            public required SigningService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var repository = Dependencies.GetInstance<ISigningRepository>();
            return new TestBundle { Repository = repository, Service = new SigningService(repository) };
        }

        #region GetAll
        [Test]
        public void TestGetAllSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetAll();
            JsonAssert.AreEqual(SigningMocks.GetAllSigningDataDto(), actual);
        }
        #endregion

        #region Signing Service
        [Test]
        public void TestGetServiceByType()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetServiceByType("sha2")!;
            JsonAssert.AreEqual(SigningMocks.GetSigningServiceDto(3801), actual);
        }

        [Test]
        public void TestGetSigningService()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetService(3801);
            JsonAssert.AreEqual(SigningMocks.GetSigningService(3801), actual);
        }

        [Test]
        public void TestCreateSigningService()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CreateService(SigningMocks.GetSigningService(3805));
            JsonAssert.AreEqual(SigningMocks.GetSigningServiceDto(3805), actual);
        }

        [Test]
        public void TestUpdateSigningService()
        {
            var bundle = GetBundle();
            var model = SigningMocks.GetSigningServiceModel(3801);
            var actual = bundle.Service.UpdateService(model, 1401);
            JsonAssert.AreEqual(model, actual);
        }

        [Test]
        public void TestDeleteSigningService()
        {
            var bundle = GetBundle();
            Assert.DoesNotThrow(() =>
            {
                bundle.Service.DeleteService(3801);
            });
        }
        #endregion

        #region Signing Type
        [Test]
        public void TestGetSigningTypeById()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetType(3901)!;
            JsonAssert.AreEqual(SigningMocks.GetSigningType(3901), actual);
        }

        [Test]
        public void TestGetSigningTypeByName()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetType("test")!;
            JsonAssert.AreEqual(SigningMocks.GetSigningTypeDto(3901), actual);
        }

        [Test]
        public void TestGetSigningTypeByNameNull()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetType("invalid");
            Assert.AreEqual(null, actual);
        }

        [Test]
        public void TestCreateSigningType()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CreateType(SigningMocks.GetSigningType(3905));
            JsonAssert.AreEqual(SigningMocks.GetSigningTypeDto(3905), actual);
        }

        [Test]
        public void TestUpdateSigningType()
        {
            var bundle = GetBundle();
            var model = SigningMocks.GetSigningTypeModel(3901);
            var actual = bundle.Service.UpdateType(model, 1401);
            JsonAssert.AreEqual(SigningMocks.GetSigningTypeDto(3901), actual);
        }

        [Test]
        public void TestDeleteSigningType()
        {
            var bundle = GetBundle();
            Assert.DoesNotThrow(() =>
            {
                bundle.Service.DeleteType(3901);
            });
        }
        #endregion

        #region Valid Hosts
        [Test]
        public void TestIsHostedOnValid()
        {
            var bundle = GetBundle();
            Assert.IsTrue(bundle.Service.IsHostedOnValid("windows"));
            Assert.IsTrue(bundle.Service.IsHostedOnValid("linux"));
            Assert.IsTrue(bundle.Service.IsHostedOnValid("osx"));
            Assert.IsFalse(bundle.Service.IsHostedOnValid("mock"));
        }
        #endregion

        #region Certificates
        [Test]
        public void TestGetCertificateById()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetCertificate(3701)!;
            JsonAssert.AreEqual(SigningMocks.GetCertificate(3701), actual);
        }

        [Test]
        public void TestGetCertificateByName()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetCertificate("test")!;
            JsonAssert.AreEqual(SigningMocks.GetCertficateDto(3701), actual);
        }

        [Test]
        public void TestGetCertificateByNameNull()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetCertificate("invalid");
            Assert.AreEqual(null, actual);
        }

        [Test]
        public void TestCreateCertificate()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CreateCertificate(SigningMocks.GetCertificate(3705));
            JsonAssert.AreEqual(SigningMocks.GetCertficateDto(3705), actual);
        }

        [Test]
        public void TestUpdateCertificate()
        {
            var bundle = GetBundle();
            var model = SigningMocks.GetCertificateModel(3701);
            model.Name = "Updated Name 3701";
            var actual = bundle.Service.UpdateCertificate(model, 1401);
            JsonAssert.AreEqual(SigningMocks.GetCertficateDto(3701), actual);
        }

        [Test]
        public void TestDeleteCertificate()
        {
            var bundle = GetBundle();
            Assert.DoesNotThrow(() =>
            {
                bundle.Service.DeleteCertificate(3701);
            });
        }
        #endregion

        #region Signing Configs
        [Test]
        public void TestGetSigningConfigByProps()
        {
            var bundle = GetBundle();
            bundle
                .Repository.GetTypeConfigs(Arg.Any<Expression<Func<FlatSigningConfig, bool>>>())
                .Returns([SigningMocks.GetFlatSigningConfig(4001)]);
            var actual = bundle.Service.GetConfig("sha2", "CURRENT", "skyhigh")!;
            JsonAssert.AreEqual(SigningMocks.GetSigningConfigDto(4001), actual);
        }

        [Test]
        public void TestGetConfigById()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetConfig(4001)!;
            JsonAssert.AreEqual(SigningMocks.GetSigningTypeConfig(4001), actual);
        }

        [Test]
        public void TestCreateConfig()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CreateConfig(SigningMocks.GetSigningTypeConfig(4005));
            JsonAssert.AreEqual(SigningMocks.GetFlatSigningConfigDto(4005), actual);
        }

        [Test]
        public void TestUpdateConfig()
        {
            var bundle = GetBundle();
            var model = SigningMocks.GetSigningConfigModel(4001);
            model.Name = "Updated Name 4001";
            var actual = bundle.Service.UpdateConfig(model, UserMocks.GetUser(1401).Id);
            JsonAssert.AreEqual(SigningMocks.GetFlatSigningConfigDto(4001), actual);
        }

        [Test]
        public void TestDeleteConfig()
        {
            var bundle = GetBundle();
            Assert.DoesNotThrow(() =>
            {
                bundle.Service.DeleteConfig(4001);
            });
        }
        #endregion
    }
}

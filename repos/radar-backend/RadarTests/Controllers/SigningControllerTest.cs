using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local;
using RadarBackend.Security;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class SigningControllerTest
    {
        private class TestBundle
        {
            public required ISigningService Service { get; set; }
            public required IClaimHandler ClaimHandler { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required SigningController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var service = Dependencies.GetInstance<ISigningService>();
            var claimHandler = Dependencies.GetInstance<IClaimHandler>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                Service = service,
                ClaimHandler = claimHandler,
                TimeProvider = timeProvider,
                Controller = new SigningController(service, claimHandler, timeProvider),
            };
        }

        #region SigningController
        [Test]
        public void GetAllSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.All();
            JsonAssert.AreEqual(SigningMocks.GetAllSigningDataDto(), actual);
        }

        [Test]
        public void GetConfigNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Config("invalid", "CURRENT"));
            Assert.AreEqual("Not found", ex.Message);
        }

        [Test]
        public void GetConfigSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Config("sha2", "CURRENT");
            JsonAssert.AreEqual(SigningMocks.GetSigningConfigDto(), actual);
        }

        [Test]
        public void GetServiceNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Service("invalid"));
            Assert.AreEqual("Not found", ex.Message);
        }

        [Test]
        public void GetServiceSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Service("sha2");
            JsonAssert.AreEqual(SigningMocks.GetSigningServiceDto(3801), actual);
        }

        [Test]
        public void CreateServiceSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.CreateService(SigningMocks.GetSigningServiceModel(3801));
            JsonAssert.AreEqual(SigningMocks.GetSigningServiceDto(3801), actual);
        }

        [Test]
        public void UpdateServiceSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.UpdateService(SigningMocks.GetSigningServiceModel());
            JsonAssert.AreEqual(SigningMocks.GetSigningServiceDto(), actual);
        }

        [Test]
        public void UpdateServiceNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateService(SigningMocks.GetSigningServiceModel(3809)));
            Assert.AreEqual("The service with id '3809' was not found.", ex.Message);
        }

        [Test]
        public void DeleteServiceSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.DeleteService(new DeleteByIdModel { Id = 3801 });
            bundle.Service.Received().DeleteService(3801);
        }

        [Test]
        public void DeleteServiceNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.DeleteService(new DeleteByIdModel { Id = 3809 }));
            Assert.AreEqual("The service with id '3809' was not found.", ex.Message);
        }

        [Test]
        public void GetTypeNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Type("invalid"));
            Assert.AreEqual("Not found", ex.Message);
        }

        [Test]
        public void GetTypeSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Type("test");
            JsonAssert.AreEqual(SigningMocks.GetSigningTypeDto(), actual);
        }

        [Test]
        public void CreateTypeNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.CreateType(SigningMocks.GetSigningTypeModel(3901, 3809)));
            Assert.AreEqual("The service with id '3809' was not found.", ex.Message);
        }

        [Test]
        public void CreateTypeInvalidHostedOnTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.CreateType(SigningMocks.GetSigningTypeModel(3901, 3809, "invalid host"))
            );
            Assert.AreEqual(
                "The 'HostedOn' value 'invalid host' is not valid. Choose a value from 'windows', 'linux' or 'osx'.",
                ex.Message
            );
        }

        [Test]
        public void CreateTypeSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.CreateType(SigningMocks.GetSigningTypeModel());
            JsonAssert.AreEqual(SigningMocks.GetSigningTypeDto(), actual);
        }

        [Test]
        public void UpdateTypeInvalidHostedOnTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.UpdateType(SigningMocks.GetSigningTypeModel(3902, 3809, "invalid"))
            );
            Assert.AreEqual("The 'HostedOn' value 'invalid' is not valid. Choose a value from 'windows', 'linux' or 'osx'.", ex.Message);
        }

        [Test]
        public void UpdateTypeSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.UpdateType(SigningMocks.GetSigningTypeModel());
            JsonAssert.AreEqual(SigningMocks.GetSigningTypeDto(), actual);
        }

        [Test]
        public void UpdateTypeServiceNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateType(SigningMocks.GetSigningTypeModel(3905, 3809)));
            Assert.AreEqual("The service with id '3809' was not found.", ex.Message);
        }

        [Test]
        public void UpdateTypeNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateType(SigningMocks.GetSigningTypeModel(3909)));
            Assert.AreEqual("The type with id '3909' was not found.", ex.Message);
        }

        [Test]
        public void DeleteTypeSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.DeleteType(new DeleteByIdModel { Id = 3901 });
            bundle.Service.Received().DeleteType(3901);
        }

        [Test]
        public void DeleteTypeNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.DeleteType(new DeleteByIdModel { Id = 3909 }));
            Assert.AreEqual("The type with id '3909' was not found.", ex.Message);
        }

        [Test]
        public void GetCertificateNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Certificate("invalid"));
            Assert.AreEqual("Not found", ex.Message);
        }

        [Test]
        public void GetCertificateSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Certificate("test");
            JsonAssert.AreEqual(SigningMocks.GetCertficateDto(), actual);
        }

        [Test]
        public void CreateCertificateSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.CreateCertificate(SigningMocks.GetCertificateModel());
            JsonAssert.AreEqual(SigningMocks.GetCertficateDto(), actual);
        }

        [Test]
        public void UpdateCertificateSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.UpdateCertificate(SigningMocks.GetCertificateModel(3701));
            JsonAssert.AreEqual(SigningMocks.GetCertficateDto(), actual);
        }

        [Test]
        public void UpdateCertificateNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateCertificate(SigningMocks.GetCertificateModel(3709)));
            Assert.AreEqual("The certificate with id '3709' was not found.", ex.Message);
        }

        [Test]
        public void DeleteCertificateSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.DeleteCertificate(new DeleteByIdModel { Id = 3701 });
            bundle.Service.Received().DeleteCertificate(3701);
        }

        [Test]
        public void DeleteCertificateNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.DeleteCertificate(new DeleteByIdModel { Id = 3709 }));
            Assert.AreEqual("The certificate with id '3709' was not found.", ex.Message);
        }

        [Test]
        public void CreateConfigSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.CreateConfig(SigningMocks.GetSigningConfigModel());
            JsonAssert.AreEqual(SigningMocks.GetFlatConfigSigningDto(), actual);
        }

        [Test]
        public void CreateConfigTypeNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.CreateConfig(SigningMocks.GetSigningConfigModel(4001, 3909)));
            Assert.AreEqual("The type with id '3909' was not found.", ex.Message);
        }

        [Test]
        public void CreateConfigCertificateNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.CreateConfig(SigningMocks.GetSigningConfigModel(4001, 3901, 3709))
            );
            Assert.AreEqual("The certificate with id '3709' was not found.", ex.Message);
        }

        [Test]
        public void UpdateConfigSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.UpdateConfig(SigningMocks.GetSigningConfigModel(4001));
            JsonAssert.AreEqual(SigningMocks.GetFlatConfigSigningDto(4001), actual);
        }

        [Test]
        public void UpdateConfigTypeNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateConfig(SigningMocks.GetSigningConfigModel(4001, 3909)));
            Assert.AreEqual("The type with id '3909' was not found.", ex.Message);
        }

        [Test]
        public void UpdateConfigCertificateNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.UpdateConfig(SigningMocks.GetSigningConfigModel(4001, 3901, 3709))
            );
            Assert.AreEqual("The certificate with id '3709' was not found.", ex.Message);
        }

        [Test]
        public void UpdateConfigNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateConfig(SigningMocks.GetSigningConfigModel(4009)));
            Assert.AreEqual("The config with id '4009' was not found.", ex.Message);
        }

        [Test]
        public void DeleteConfigSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.DeleteConfig(new DeleteByIdModel { Id = 4001 });
            bundle.Service.Received().DeleteConfig(4001);
        }

        [Test]
        public void DeleteConfigNotFoundTest()
        {
            var bundle = GetBundle();
            var mockSigningService = Substitute.For<ISigningService>();
            mockSigningService.GetConfig(4).Returns(s => null);
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.DeleteConfig(new DeleteByIdModel { Id = 4 }));
            Assert.AreEqual("The config with id '4' was not found.", ex.Message);
        }
        #endregion SigningController
    }
}

using RadarBackend.Mocks;
using RadarBackend.Repositories.impl;

namespace RadarTests.Repositories
{
    public class SigningRepositoryTest
    {
        #region Certificates
        [Test]
        public void TestGetCertificatesSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var certificates = repo.GetCertificates();
            Assert.AreEqual(3, certificates.Count());
            Assert.AreEqual("Cert Name 3701", certificates.First().Name);
        }

        [Test]
        public void TestGetCertificateByIdSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var certificate = repo.GetCertificate(3701)!;
            Assert.AreEqual("Cert Name 3701", certificate.Name);
        }

        [Test]
        public void TestGetCertificateByIdNotFound()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var certificate = repo.GetCertificate(3709);
            Assert.IsNull(certificate);
        }

        [Test]
        public void TestGetCertificateByNameSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var certificate = repo.GetCertificate("Cert Name 3701")!;
            Assert.AreEqual(3701, certificate.Id);
        }

        [Test]
        public void TestGetCertificateByNameNotFound()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var certificate = repo.GetCertificate("Cert Name 3709");
            Assert.IsNull(certificate);
        }

        [Test]
        public void TestCreateCertificateSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var certificate = repo.CreateCertificate(SigningMocks.GetCertificate(3705));
            Assert.AreEqual(3705, certificate.Id);
        }

        [Test]
        public void TestUpdateCertificateSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var model = SigningMocks.GetCertificateModel(3701);
            model.Name = "Updated Name 3701";
            var certificate = repo.UpdateCertificate(model, 1401);
            Assert.AreEqual("Updated Name 3701", certificate.Name);
            Assert.AreEqual(1401, certificate.UpdatedBy);
        }

        [Test]
        public void TestDeleteCertificateSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var created = repo.CreateCertificate(SigningMocks.GetCertificate(3705));
            Assert.AreEqual(3705, created.Id);
            repo.DeleteCertificate(3705);
            var certificate = repo.GetCertificate(3705);
            Assert.IsNull(certificate);
        }
        #endregion

        #region Signing Type Configs
        [Test]
        public void TestGetConfigSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var config = repo.GetConfig(4001)!;
            Assert.AreEqual("signing config 4001", config.Name);
            Assert.AreEqual(4001, config.Id);
        }

        [Test]
        public void TestGetConfigNotFound()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var config = repo.GetConfig(4009);
            Assert.IsNull(config);
        }

        [Test]
        public void TestCreateConfigSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var config = repo.CreateConfig(SigningMocks.GetSigningTypeConfig(4008));
            Assert.AreEqual("signing config 4008", config.Config.Name);
            Assert.AreEqual(4008, config.Config.Id);
        }

        [Test]
        public void TestUpdateConfigSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var model = SigningMocks.GetSigningConfigModel(4001);
            model.Name = "Updated Name 4001";
            var config = repo.UpdateConfig(model, 1401);
            Assert.AreEqual("Updated Name 4001", config.Config.Name);
            Assert.AreEqual(3701, config.Certificate.Id);
        }

        [Test]
        public void TestDeleteConfigSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var created = repo.CreateConfig(SigningMocks.GetSigningTypeConfig(4005));
            Assert.AreEqual(4005, created.Config.Id);
            repo.DeleteConfig(4005);
            var config = repo.GetConfig(4005);
            Assert.IsNull(config);
        }
        #endregion

        #region Signing Services

        [Test]
        public void TestGetSigningServicesSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var services = repo.GetServices();
            Assert.AreEqual(3, services.Count());
            Assert.AreEqual("Service Name 3801", services.First().Name);
        }

        [Test]
        public void TestGetSigningServiceByTypeSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var service = repo.GetServiceByType("Type Name 3901")!;
            Assert.AreEqual(3801, service.Id);
        }

        [Test]
        public void TestGetSigningServiceByTypeNotFound()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var service = repo.GetServiceByType("Invalid");
            Assert.IsNull(service);
        }

        [Test]
        public void TestCreateSigningServiceSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var service = repo.CreateService(SigningMocks.GetSigningService(3805));
            Assert.AreEqual(3805, service.Id);
        }

        [Test]
        public void TestUpdateSigningServiceSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var model = SigningMocks.GetSigningServiceModel(3801);
            model.Name = "Updated Name 3801";
            var service = repo.UpdateService(model, 1401);
            Assert.AreEqual("Updated Name 3801", service.Name);
            Assert.AreEqual(1401, service.UpdatedBy);
        }

        [Test]
        public void TestDeleteSigningServiceSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var created = repo.CreateService(SigningMocks.GetSigningService(3805));
            Assert.AreEqual(3805, created.Id);
            repo.DeleteService(3805);
            var service = repo.GetService(3805);
            Assert.IsNull(service);
        }
        #endregion

        #region Signing Types

        [Test]
        public void TestGetSigningTypesSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var types = repo.GetTypes();
            Assert.AreEqual(4, types.Count());
        }

        [Test]
        public void TestGetSigningTypeByIdSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var type = repo.GetType(3901)!;
            Assert.AreEqual(3901, type.Id);
        }

        [Test]
        public void TestGetSigningTypeByIdNotFound()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var type = repo.GetType(3909);
            Assert.IsNull(type);
        }

        [Test]
        public void TestGetSigningTypeByNameSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var type = repo.GetType("sha2")!;
            Assert.AreEqual(3904, type.Type.Id);
        }

        [Test]
        public void TestGetSigningTypeByNameNotFound()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var type = repo.GetType("signing_type_3909");
            Assert.IsNull(type);
        }

        [Test]
        public void TestCreateSigningTypeSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var type = repo.CreateType(SigningMocks.GetSigningType(3905));
            Assert.AreEqual(3905, type.Type.Id);
        }

        [Test]
        public void TestUpdateSigningTypeSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var model = SigningMocks.GetSigningTypeModel(3901);
            model.Name = "Updated Name 3901";
            var type = repo.UpdateType(model, 1401);
            Assert.AreEqual("Updated Name 3901", type.Type.Name);
            Assert.AreEqual(1401, type.Type.UpdatedBy);
        }

        [Test]
        public void TestDeleteSigningTypeSuccess()
        {
            var repo = Dependencies.GetInstance<SigningRepository>();
            var created = repo.CreateType(SigningMocks.GetSigningType(3905));
            Assert.AreEqual(3905, created.Type.Id);
            repo.DeleteType(3905);
            var type = repo.GetType(3905);
            Assert.IsNull(type);
        }
        #endregion
    }
}

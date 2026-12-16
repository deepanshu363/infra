using System.Linq.Expressions;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Signing;

namespace RadarBackend.Repositories
{
    public interface ISigningRepository
    {
        IEnumerable<FlatSigningConfig> GetTypeConfigs(Expression<Func<FlatSigningConfig, bool>> predicate);
        FlatSigningConfig GetTypeConfig(int id);
        IEnumerable<Certificate> GetCertificates();
        IEnumerable<SigningService> GetServices();
        IEnumerable<FlatSigningType> GetTypes();
        SigningService? GetServiceByType(string type);
        SigningService? GetService(int id);
        SigningService CreateService(SigningService service);
        SigningService UpdateService(UpdateSigningServiceModel service, int userId);
        void DeleteService(int id);
        SigningType? GetType(int id);
        FlatSigningType? GetType(string name);
        FlatSigningType CreateType(SigningType type);
        FlatSigningType UpdateType(UpdateSigningTypeModel type, int userId);
        void DeleteType(int id);
        Certificate? GetCertificate(int id);
        Certificate? GetCertificate(string name);
        Certificate CreateCertificate(Certificate certificate);
        Certificate UpdateCertificate(UpdateCertificateModel certificate, int userId);
        void DeleteCertificate(int id);
        SigningTypeConfig? GetConfig(int id);
        FlatSigningConfig CreateConfig(SigningTypeConfig config);
        FlatSigningConfig UpdateConfig(UpdateSigningConfigModel config, int userId);
        void DeleteConfig(int id);
    }
}

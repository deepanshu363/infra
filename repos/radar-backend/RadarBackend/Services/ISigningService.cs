using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Signing;
using RadarBackend.Models.Output.Signing;

namespace RadarBackend.Services
{
    public interface ISigningService
    {
        AllSigningDataDto GetAll();
        SigningConfigDto? GetConfig(string type, string config, string? customCert);
        SigningServiceDto? GetServiceByType(string type);
        SigningService? GetService(int id);
        SigningServiceDto CreateService(SigningService service);
        SigningServiceDto UpdateService(UpdateSigningServiceModel service, int userId);
        void DeleteService(int id);
        SigningType? GetType(int id);
        SigningTypeDto? GetType(string name);
        SigningTypeDto CreateType(SigningType type);
        SigningTypeDto UpdateType(UpdateSigningTypeModel type, int userId);
        void DeleteType(int id);
        Certificate? GetCertificate(int id);
        CertificateDto? GetCertificate(string name);
        CertificateDto CreateCertificate(Certificate certificate);
        CertificateDto UpdateCertificate(UpdateCertificateModel certificate, int userId);
        void DeleteCertificate(int id);
        SigningTypeConfig? GetConfig(int id);
        FlatSigningConfigDto CreateConfig(SigningTypeConfig config);
        FlatSigningConfigDto UpdateConfig(UpdateSigningConfigModel config, int userId);
        void DeleteConfig(int id);
        bool IsHostedOnValid(string hostedOn);
    }
}

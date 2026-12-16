using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Signing;
using RadarBackend.Models.Output.Signing;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class SigningService(ISigningRepository signingRepository) : ISigningService
    {
        /// <summary>
        /// Gets all signing certificates, configurations, services and types
        /// </summary>
        /// <returns>An object containing a list of signing certificates, configurations, services and types</returns>
        public AllSigningDataDto GetAll() =>
            AllSigningDataDto.Create(
                signingRepository.GetCertificates().Select(CertificateDto.Create),
                signingRepository
                    .GetTypeConfigs(c => true)
                    .Select(c => FlatSigningConfigDto.Create(c.Config, c.Certificate, c.Type))
                    .ToList(),
                signingRepository.GetServices().Select(s => SigningServiceDto.Create(s)).ToList(),
                signingRepository.GetTypes().Select(t => SigningTypeDto.Create(t.Type, t.Service)).ToList()
            );

        /// <summary>
        /// Gets a signing configuration by type, config name and customCert
        /// </summary>
        /// <param name="type">Th signing type name</param>
        /// <param name="config">The signing configuration name</param>
        /// <param name="customCert">The custom cert name</param>
        /// <returns>A Signing type configuration</returns>
        public SigningConfigDto? GetConfig(string type, string config, string? customCert)
        {
            customCert = customCert ?? string.Empty;
            return signingRepository
                .GetTypeConfigs(c => c.Type.Name == type && c.Config.Name == config && c.Config.CustomCert == customCert)
                .Select(c => SigningConfigDto.Create(c.Config, c.Certificate, c.Type, c.Service))
                .SingleOrDefault();
        }

        /// <summary>
        /// Getsa signing service by type
        /// </summary>
        /// <param name="type">The signing type</param>
        /// <returns>a Signing Service</returns>
        public SigningServiceDto? GetServiceByType(string type)
        {
            var service = signingRepository.GetServiceByType(type);
            return service == null ? null : SigningServiceDto.Create(service);
        }

        /// <summary>
        /// Get a signing service
        /// </summary>
        /// <param name="id">The signing service id</param>
        /// <returns>A Signing Service</returns>
        public Models.Entities.SigningService? GetService(int id)
        {
            return signingRepository.GetService(id);
        }

        /// <summary>
        /// Creates a signing service
        /// </summary>
        /// <param name="service">The signing service to be created</param>
        /// <returns>The created Signing Service</returns>
        public SigningServiceDto CreateService(Models.Entities.SigningService service)
        {
            return SigningServiceDto.Create(signingRepository.CreateService(service));
        }

        /// <summary>
        /// Update a signing service
        /// </summary>
        /// <param name="service">The signing service to be updated</param>
        /// <param name="userId">The user id</param>
        /// <returns>The updated Signing Service</returns>
        public SigningServiceDto UpdateService(UpdateSigningServiceModel service, int userId)
        {
            return SigningServiceDto.Create(signingRepository.UpdateService(service, userId));
        }

        /// <summary>
        /// Deletes a signing service
        /// </summary>
        /// <param name="id">The id of the signing service to be deleted</param>
        public void DeleteService(int id)
        {
            signingRepository.DeleteService(id);
        }

        /// <summary>
        /// Get a signing type by id
        /// </summary>
        /// <param name="id">The signing type id</param>
        /// <returns>A Signing Type</returns>
        public SigningType? GetType(int id)
        {
            return signingRepository.GetType(id);
        }

        /// <summary>
        /// Get a signing type by name
        /// </summary>
        /// <param name="name">The signing type name</param>
        /// <returns>A Signing Type</returns>
        public SigningTypeDto? GetType(string name)
        {
            var flatType = signingRepository.GetType(name);
            return flatType == null ? null : SigningTypeDto.Create(flatType.Type, flatType.Service);
        }

        /// <summary>
        /// Creates a signing type
        /// </summary>
        /// <param name="type">The signing type to be created</param>
        /// <returns>The created Signing Type</returns>
        public SigningTypeDto CreateType(SigningType type)
        {
            var created = signingRepository.CreateType(type);
            return SigningTypeDto.Create(created.Type, created.Service);
        }

        /// <summary>
        /// Update a signing type
        /// </summary>
        /// <param name="type">The signing type to be updated</param>
        /// <param name="userId">The user id</param>
        /// <returns>The updated Signing Type</returns>
        public SigningTypeDto UpdateType(UpdateSigningTypeModel type, int userId)
        {
            var updated = signingRepository.UpdateType(type, userId);
            return SigningTypeDto.Create(updated.Type, updated.Service);
        }

        /// <summary>
        /// Deletes a signing type
        /// </summary>
        /// <param name="id">The id of the signing type to be deleted</param>
        public void DeleteType(int id)
        {
            signingRepository.DeleteType(id);
        }

        /// <summary>
        /// Get a certificate by id
        /// </summary>
        /// <param name="id">The certificate id</param>
        /// <returns>A Certificate</returns>
        public Certificate? GetCertificate(int id)
        {
            return signingRepository.GetCertificate(id);
        }

        /// <summary>
        /// Get a certificate by name
        /// </summary>
        /// <param name="name">The certificate name</param>
        /// <returns>A Certificate</returns>
        public CertificateDto? GetCertificate(string name)
        {
            var certificate = signingRepository.GetCertificate(name);
            return certificate == null ? null : CertificateDto.Create(certificate);
        }

        /// <summary>
        /// Creates a certificate
        /// </summary>
        /// <param name="certificate">The certificate to be created</param>
        /// <returns>The created Certificate</returns>
        public CertificateDto CreateCertificate(Certificate certificate)
        {
            var created = signingRepository.CreateCertificate(certificate);

            return CertificateDto.Create(created);
        }

        /// <summary>
        /// Updates a certificate
        /// </summary>
        /// <param name="certificate">The certificate to be updated</param>
        /// <param name="userId">The user id</param>
        /// <returns>The updated Certificate</returns>
        public CertificateDto UpdateCertificate(UpdateCertificateModel certificate, int userId)
        {
            var updated = signingRepository.UpdateCertificate(certificate, userId);
            return CertificateDto.Create(updated);
        }

        /// <summary>
        /// Deletes a certificate
        /// </summary>
        /// <param name="id">The id of the certificate to be deleted</param>
        public void DeleteCertificate(int id)
        {
            signingRepository.DeleteCertificate(id);
        }

        /// <summary>
        /// Get a Signing type config
        /// </summary>
        /// <param name="id">The config id</param>
        /// <returns>A Signing type config</returns>
        public SigningTypeConfig? GetConfig(int id)
        {
            return signingRepository.GetConfig(id);
        }

        /// <summary>
        /// Creates a Signing type config
        /// </summary>
        /// <param name="config">The config to be created</param>
        /// <returns>The created Signing type config</returns>
        public FlatSigningConfigDto CreateConfig(SigningTypeConfig config)
        {
            var created = signingRepository.CreateConfig(config);
            return FlatSigningConfigDto.Create(created.Config, created.Certificate, created.Type);
        }

        /// <summary>
        /// Updates a Signing type config
        /// </summary>
        /// <param name="config">The config to be updated</param>
        /// <param name="userId">The user id</param>
        /// <returns>The updated Signing type config</returns>
        public FlatSigningConfigDto UpdateConfig(UpdateSigningConfigModel config, int userId)
        {
            var updated = signingRepository.UpdateConfig(config, userId);
            return FlatSigningConfigDto.Create(updated.Config, updated.Certificate, updated.Type);
        }

        /// <summary>
        /// Deletes a Signing type config
        /// </summary>
        /// <param name="id">The id of the config to be deleted</param>
        public void DeleteConfig(int id)
        {
            signingRepository.DeleteConfig(id);
        }

        /// <summary>
        /// Check if hostedOn value is valid
        /// </summary>
        /// <param name="hostedOn">The value of hostedOn</param>
        /// <returns>True if it is valid, otherwise false</returns>
        public bool IsHostedOnValid(string hostedOn)
        {
            return new List<string> { "windows", "osx", "linux" }.Contains(hostedOn);
        }
    }
}

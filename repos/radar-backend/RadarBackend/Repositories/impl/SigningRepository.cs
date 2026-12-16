using System.Linq.Expressions;
using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Signing;

namespace RadarBackend.Repositories.impl
{
    public class SigningRepository(BaseContext context, TimeProvider timeProvider) : ISigningRepository
    {
        /// <summary>
        /// Gets all signing cerificates
        /// </summary>
        /// <returns>a List of all certificates</returns>
        public IEnumerable<Certificate> GetCertificates()
        {
            return context.Certificates.AsNoTracking().ToList();
        }

        /// <summary>
        /// Gets all signing services
        /// </summary>
        /// <returns>a List of all signing services</returns>
        public IEnumerable<SigningService> GetServices()
        {
            return context.SigningServices.AsNoTracking().ToList();
        }

        /// <summary>
        /// Gets all signing type configurations
        /// </summary>
        /// <param name="predicate">The filter to apply to the list of signing configs</param>
        /// <returns>a List of Signing type configurations</returns>
        public IEnumerable<FlatSigningConfig> GetTypeConfigs(Expression<Func<FlatSigningConfig, bool>> predicate)
        {
            return (
                from SigningTypeConfig in context.SigningTypeConfigs.AsNoTracking()
                join Certificate in context.Certificates.AsNoTracking() on SigningTypeConfig.CertificateId equals Certificate.Id into Join1
                from Certificate in Join1.DefaultIfEmpty()
                join SigningType in context.SigningTypes.AsNoTracking() on SigningTypeConfig.SigningTypeId equals SigningType.Id into Join2
                from SigningType in Join2.DefaultIfEmpty()
                join SigningService in context.SigningServices.AsNoTracking()
                    on SigningType.SigningServiceId equals SigningService.Id
                    into Join3
                from SigningService in Join3.DefaultIfEmpty()
                select new FlatSigningConfig
                {
                    Config = SigningTypeConfig,
                    Certificate = Certificate,
                    Type = SigningType,
                    Service = SigningService,
                }
            )
                .Where(predicate)
                .ToList();
        }

        /// <summary>
        /// Get a signing config by id
        /// </summary>
        /// <param name="id">The id to look up</param>
        /// <returns>The signing config</returns>
        public FlatSigningConfig GetTypeConfig(int id) => GetTypeConfigs(c => c.Config.Id == id).Single();

        /// <summary>
        /// Gets all signing types
        /// </summary>
        /// <returns>a List of Signing types</returns>
        public IEnumerable<FlatSigningType> GetTypes()
        {
            return (
                from SigningType in context.SigningTypes.AsNoTracking()
                join SigningService in context.SigningServices.AsNoTracking()
                    on SigningType.SigningServiceId equals SigningService.Id
                    into Join1
                from SigningService in Join1.DefaultIfEmpty()
                select new FlatSigningType { Type = SigningType, Service = SigningService }
            ).ToList();
        }

        /// <summary>
        /// Get a signing service by type
        /// </summary>
        /// <param name="type">The signing type</param>
        /// <returns>a Signing Service</returns>
        public SigningService? GetServiceByType(string type)
        {
            return context
                .SigningTypes.AsNoTracking()
                .Include(t => t.SigningService)
                .Where(t => t.Name == type)
                .Select(t => t.SigningService)
                .SingleOrDefault();
        }

        /// <summary>
        /// Get a signing service
        /// </summary>
        /// <param name="id">The signing service id</param>
        /// <returns>A Signing Service</returns>
        public SigningService? GetService(int id)
        {
            return context.SigningServices.AsNoTracking().SingleOrDefault(s => s.Id == id);
        }

        /// <summary>
        /// Creates a signing service
        /// </summary>
        /// <param name="service">The signing service to be created</param>
        /// <returns>The created Signing Service</returns>
        public SigningService CreateService(SigningService service)
        {
            context.SigningServices.Add(service);
            context.SaveChanges();
            return service;
        }

        /// <summary>
        /// Update a signing service
        /// </summary>
        /// <param name="service">The signing service to be updated</param>
        /// <param name="userId">The user id</param>
        /// <returns>The updated Signing Service</returns>
        public SigningService UpdateService(UpdateSigningServiceModel service, int userId)
        {
            var date = timeProvider.GetUtcNow().UtcDateTime;
            var updated = context.SigningServices.Single(s => s.Id == service.Id);
            updated.Name = service.Name;
            updated.Url = service.Url;
            updated.Description = service.Description;
            updated.UpdatedBy = userId;
            updated.UpdatedOn = date;
            updated.IsCloud = service.IsCloud;
            context.SaveChanges();
            return updated;
        }

        /// <summary>
        /// Deletes a signing service
        /// </summary>
        /// <param name="id">The id of the signing service to be deleted</param>
        public void DeleteService(int id)
        {
            var service = context.SigningServices.Single(s => s.Id == id);
            context.SigningServices.Remove(service);
            context.SaveChanges();
        }

        /// <summary>
        /// Get a signing type by id
        /// </summary>
        /// <param name="id">The signing type id</param>
        /// <returns>A Signing Type</returns>
        public SigningType? GetType(int id)
        {
            return context.SigningTypes.AsNoTracking().SingleOrDefault(s => s.Id == id);
        }

        /// <summary>
        /// Get a signing type by name
        /// </summary>
        /// <param name="name">The signing type name</param>
        /// <returns>A Signing Type</returns>
        public FlatSigningType? GetType(string name)
        {
            var type = context.SigningTypes.AsNoTracking().Include(t => t.SigningService).SingleOrDefault(s => s.Name == name);
            return type == null ? null : new FlatSigningType { Type = type, Service = type.SigningService };
        }

        /// <summary>
        /// Creates a signing type
        /// </summary>
        /// <param name="type">The signing type to be created</param>
        /// <returns>The created Signing Type</returns>
        public FlatSigningType CreateType(SigningType type)
        {
            context.SigningTypes.Add(type);
            context.SaveChanges();
            return GetType(type.Name)!;
        }

        /// <summary>
        /// Update a signing type
        /// </summary>
        /// <param name="type">The signing type to be updated</param>
        /// <param name="userId">The user id</param>
        /// <returns>The updated Signing Type</returns>
        public FlatSigningType UpdateType(UpdateSigningTypeModel type, int userId)
        {
            var date = timeProvider.GetUtcNow().UtcDateTime;
            var updated = context.SigningTypes.Single(s => s.Id == type.Id);
            updated.Name = type.Name;
            updated.Description = type.Description;
            updated.HostedOn = type.HostedOn;
            updated.FileDifference = type.FileDifference;
            updated.SigningServiceId = type.ServiceId;
            updated.UpdatedBy = userId;
            updated.UpdatedOn = date;
            context.SaveChanges();
            return GetType(type.Name)!;
        }

        /// <summary>
        /// Deletes a signing type
        /// </summary>
        /// <param name="id">The id of the signing type to be deleted</param>
        public void DeleteType(int id)
        {
            var type = context.SigningTypes.Single(s => s.Id == id);
            context.SigningTypes.Remove(type);
            context.SaveChanges();
        }

        /// <summary>
        /// Get a certificate by id
        /// </summary>
        /// <param name="id">The certificate id</param>
        /// <returns>A Certificate</returns>
        public Certificate? GetCertificate(int id) => context.Certificates.AsNoTracking().SingleOrDefault(c => c.Id == id);

        /// <summary>
        /// Get a certificate by name
        /// </summary>
        /// <param name="name">The certificate name</param>
        /// <returns>A Certificate</returns>
        public Certificate? GetCertificate(string name) => context.Certificates.AsNoTracking().SingleOrDefault(c => c.Name == name);

        /// <summary>
        /// Creates a certificate
        /// </summary>
        /// <param name="certificate">The certificate to be created</param>
        /// <returns>The created Certificate</returns>
        public Certificate CreateCertificate(Certificate certificate)
        {
            context.Certificates.Add(certificate);
            context.SaveChanges();
            return certificate;
        }

        /// <summary>
        /// Update a certificate
        /// </summary>
        /// <param name="certificate">The certificate to be updated</param>
        /// <param name="userId">The user id</param>
        /// <returns>The updated Certificate</returns>
        public Certificate UpdateCertificate(UpdateCertificateModel certificate, int userId)
        {
            var date = timeProvider.GetUtcNow().UtcDateTime;
            var updated = context.Certificates.Single(c => c.Id == certificate.Id);
            updated.Name = certificate.Name;
            updated.Description = certificate.Description;
            updated.PublicCert = certificate.PublicCert;
            updated.KeyContainer = certificate.KeyContainer;
            updated.Hash = certificate.Hash;
            updated.DescriptionUrl = certificate.DescriptionUrl;
            updated.ExpirationDate = certificate.ExpirationDate;
            updated.SelfSigned = certificate.SelfSigned;
            updated.UpdatedBy = userId;
            updated.UpdatedOn = date;
            context.SaveChanges();
            return updated;
        }

        /// <summary>
        /// Deletes a certificate
        /// </summary>
        /// <param name="id">The id of the certificate to be deleted</param>
        public void DeleteCertificate(int id)
        {
            var certificate = context.Certificates.Single(c => c.Id == id);
            context.Certificates.Remove(certificate);
            context.SaveChanges();
        }

        /// <summary>
        /// Get a Signing type config
        /// </summary>
        /// <param name="id">The config id</param>
        /// <returns>A Signing type config</returns>
        public SigningTypeConfig? GetConfig(int id) => context.SigningTypeConfigs.AsNoTracking().SingleOrDefault(c => c.Id == id);

        /// <summary>
        /// Creates a Signing type config
        /// </summary>
        /// <param name="config">The config to be created</param>
        /// <returns>The created Signing type config</returns>
        public FlatSigningConfig CreateConfig(SigningTypeConfig config)
        {
            context.SigningTypeConfigs.Add(config);
            context.SaveChanges();
            return GetTypeConfig(config.Id);
        }

        /// <summary>
        /// Update a Signing type config
        /// </summary>
        /// <param name="config">The config to be updated</param>
        /// <param name="userId">The user id</param>
        /// <returns>The updated Signing type config</returns>
        public FlatSigningConfig UpdateConfig(UpdateSigningConfigModel config, int userId)
        {
            var date = timeProvider.GetUtcNow().UtcDateTime;
            var updated = context.SigningTypeConfigs.Single(c => c.Id == config.Id);
            updated.Name = config.Name;
            updated.CustomCert = config.CustomCert ?? string.Empty;
            updated.SigningTypeId = config.TypeId;
            updated.CertificateId = config.CertificateId;
            updated.UpdatedBy = userId;
            updated.UpdatedOn = date;
            context.SaveChanges();
            return GetTypeConfig(config.Id);
        }

        /// <summary>
        /// Deletes a Signing type config
        /// </summary>
        /// <param name="id">The id of the config to be deleted</param>
        public void DeleteConfig(int id)
        {
            var config = context.SigningTypeConfigs.Single(c => c.Id == id);
            context.SigningTypeConfigs.Remove(config);
            context.SaveChanges();
        }
    }
}

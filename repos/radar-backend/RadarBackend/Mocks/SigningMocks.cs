using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Signing;
using RadarBackend.Models.Output.Signing;

namespace RadarBackend.Mocks
{
    public class SigningMocks
    {
        public static Certificate GetCertificate(int id = 3701) =>
            new Certificate
            {
                Id = id,
                Name = $"Cert Name {id}",
                PublicCert = $"PublicCert{id}",
                KeyContainer = $"KeyContainer{id}",
                Hash = $"Hash{id}",
                Description = $"Description{id}",
                DescriptionUrl = $"DescriptionUrl{id}",
                ExpirationDate = new DateOnly(2027, 1, 1),
                SelfSigned = false,
                CreatedBy = UserMocks.GetUser().Id,
                CreatedOn = new DateTime(2025, 1, 1, 1, 1, 1, DateTimeKind.Utc),
                UpdatedBy = UserMocks.GetUser().Id,
                UpdatedOn = new DateTime(2025, 1, 1, 1, 1, 1, DateTimeKind.Utc),
            };

        public static List<Certificate> GetCertificates() => [GetCertificate(3701), GetCertificate(3702), GetCertificate(3703)];

        public static SigningService GetSigningService(int id = 3801, bool is_cloud = false) =>
            new SigningService
            {
                Id = id,
                Name = $"Service Name {id}",
                Url = $"http://SigningService{id}.com/",
                Description = $"Service Description {id}",
                CreatedBy = UserMocks.GetUser().Id,
                CreatedOn = new DateTime(2025, 1, 1, 1, 1, 1, DateTimeKind.Utc),
                UpdatedBy = UserMocks.GetUser().Id,
                UpdatedOn = new DateTime(2025, 1, 1, 1, 1, 1, DateTimeKind.Utc),
                IsCloud = is_cloud,
            };

        public static UpdateSigningServiceModel GetSigningServiceModel(int id = 3801, bool is_cloud = false) =>
            new UpdateSigningServiceModel
            {
                Id = id,
                Name = $"Service Name {id}",
                Url = $"http://SigningService{id}.com/",
                Description = $"Service Description {id}",
                IsCloud = is_cloud,
            };

        public static List<SigningService> GetSigningServices() =>
            [GetSigningService(3801), GetSigningService(3802, false), GetSigningService(3803, false)];

        public static SigningType GetSigningType(int id = 3901, string name = "default") =>
            new SigningType
            {
                Id = id,
                Name = name == "default" ? $"Type Name {id}" : name,
                Description = $"Type Description {id}",
                HostedOn = $"platform {id}",
                FileDifference = false,
                SigningServiceId = GetSigningService(3801).Id,
                CreatedBy = UserMocks.GetUser().Id,
                CreatedOn = new DateTime(2025, 1, 1, 1, 1, 1, DateTimeKind.Utc),
                UpdatedBy = UserMocks.GetUser().Id,
                UpdatedOn = new DateTime(2025, 1, 1, 1, 1, 1, DateTimeKind.Utc),
            };

        public static UpdateSigningTypeModel GetSigningTypeModel(int id = 3901, int service_id = 3801, string hosted_on = "windows") =>
            new UpdateSigningTypeModel
            {
                Id = id,
                Name = $"Type Name {id}",
                Description = $"Type Description {id}",
                HostedOn = hosted_on,
                FileDifference = false,
                ServiceId = GetSigningService(service_id).Id,
            };

        public static IEnumerable<SigningType> GetSigningTypes() =>
            [GetSigningType(3901), GetSigningType(3902), GetSigningType(3903), GetSigningType(3904, "sha2")];

        public static SigningTypeConfig GetSigningTypeConfig(int id = 4001, int type_id = 3901, int cert_id = 3701) =>
            new SigningTypeConfig
            {
                Id = id,
                Name = $"signing config {id}",
                CustomCert = string.Empty,
                SigningTypeId = type_id,
                CertificateId = cert_id,
                CreatedBy = UserMocks.GetUser().Id,
                CreatedOn = new DateTime(2025, 1, 1, 1, 1, 1, DateTimeKind.Utc),
                UpdatedBy = UserMocks.GetUser().Id,
                UpdatedOn = new DateTime(2025, 1, 1, 1, 1, 1, DateTimeKind.Utc),
            };

        public static IEnumerable<SigningTypeConfig> GetSigningTypeConfigs() =>
            [GetSigningTypeConfig(4001), GetSigningTypeConfig(4002), GetSigningTypeConfig(4003)];

        public static UpdateCertificateModel GetCertificateModel(int id = 3701) =>
            new UpdateCertificateModel
            {
                Id = id,
                Name = $"Cert Name {id}",
                PublicCert = $"PublicCert{id}",
                KeyContainer = $"KeyContainer{id}",
                Hash = $"Hash{id}",
                Description = $"Description{id}",
                DescriptionUrl = $"DescriptionUrl{id}",
                ExpirationDate = new DateOnly(2027, 1, 1),
                SelfSigned = false,
            };

        public static UpdateSigningConfigModel GetSigningConfigModel(int id = 4001, int type_id = 3901, int cert_id = 3701) =>
            new UpdateSigningConfigModel
            {
                Id = id,
                Name = $"Config Name {id}",
                TypeId = type_id,
                CertificateId = cert_id,
            };

        public static CertificateDto GetCertficateDto(int cert_id = 3701)
        {
            return CertificateDto.Create(GetCertificate(cert_id));
        }

        public static IEnumerable<CertificateDto> GetCertficateDtos() =>
            [GetCertficateDto(3701), GetCertficateDto(3702), GetCertficateDto(3703)];

        public static FlatSigningConfig GetFlatSigningConfig(
            int config_id = 4001,
            int cert_id = 3701,
            int type_id = 3901,
            int service_id = 3801
        ) =>
            new FlatSigningConfig
            {
                Config = GetSigningTypeConfig(config_id),
                Certificate = GetCertificate(cert_id),
                Type = GetSigningType(type_id),
                Service = GetSigningService(service_id),
            };

        public static List<FlatSigningConfig> GetFlatSigningConfigs() =>
            [GetFlatSigningConfig(4001), GetFlatSigningConfig(4002), GetFlatSigningConfig(4003)];

        public static FlatSigningConfigDto GetFlatConfigSigningDto(int id = 4001, int cert_id = 3701, int type_id = 3901) =>
            new FlatSigningConfigDto
            {
                Id = id,
                Name = $"signing config {id}",
                CertificateId = cert_id,
                CertificateName = GetCertificate(cert_id).Name,
                TypeId = type_id,
                TypeName = GetSigningType(type_id).Name,
            };

        public static FlatSigningType GetFlatSigningType(int type_id = 3901, int service_id = 3801) =>
            new FlatSigningType { Type = GetSigningType(type_id), Service = GetSigningService(service_id) };

        public static List<FlatSigningType> GetFlatSigningTypes() =>
            [GetFlatSigningType(3901), GetFlatSigningType(3902), GetFlatSigningType(3903)];

        public static SigningConfigDto GetSigningConfigDto(
            int config_id = 4001,
            int cert_id = 3701,
            int type_id = 3901,
            int service_id = 3801
        )
        {
            return SigningConfigDto.Create(
                GetSigningTypeConfig(config_id),
                GetCertificate(cert_id),
                GetSigningType(type_id),
                GetSigningService(service_id)
            );
        }

        public static FlatSigningConfigDto GetFlatSigningConfigDto(int config_id = 4001, int cert_id = 3701, int type_id = 3901)
        {
            return FlatSigningConfigDto.Create(GetSigningTypeConfig(config_id), GetCertificate(cert_id), GetSigningType(type_id));
        }

        public static IEnumerable<FlatSigningConfigDto> GetSigningConfigDtos() =>
            [GetFlatSigningConfigDto(4001), GetFlatSigningConfigDto(4002), GetFlatSigningConfigDto(4003)];

        public static SigningServiceDto GetSigningServiceDto(int service_id = 3801)
        {
            return SigningServiceDto.Create(GetSigningService(service_id));
        }

        public static IEnumerable<SigningServiceDto> GetSigningServiceDtos() =>
            [GetSigningServiceDto(3801), GetSigningServiceDto(3802), GetSigningServiceDto(3803)];

        public static SigningTypeDto GetSigningTypeDto(int type_id = 3901, int service_id = 3801)
        {
            return SigningTypeDto.Create(GetSigningType(type_id), GetSigningService(service_id));
        }

        public static IEnumerable<SigningTypeDto> GetSigningTypeDtos() =>
            [GetSigningTypeDto(3901), GetSigningTypeDto(3902), GetSigningTypeDto(3903)];

        public static AllSigningDataDto GetAllSigningDataDto() =>
            new AllSigningDataDto
            {
                Certificates = GetCertficateDtos(),
                Configs = GetSigningConfigDtos(),
                Services = GetSigningServiceDtos(),
                Types = GetSigningTypeDtos(),
            };
    }
}

using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local;
using RadarBackend.Models.Local.Signing;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.Signing;
using RadarBackend.Security;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Signing controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class SigningController(ISigningService signingService, IClaimHandler claimHandler, TimeProvider timeProvider) : BaseController
    {
        /// <summary>
        /// Get all signing certificates, types, services and configurations.
        /// </summary>
        /// <returns>Signing data.</returns>
        [HttpGet("All")]
        public AllSigningDataDto All() => signingService.GetAll();

        /// <summary>
        /// Get a signing configuration by name, type and custom cert.
        /// </summary>
        /// <param name="type">The signing type.</param>
        /// <param name="config">The signing config.</param>
        /// <param name="customCert">The custom cert.</param>
        /// <returns>The signing configuration.</returns>
        [HttpGet("Config")]
        [ProducesResponseType(typeof(SigningConfigDto), 200)]
        [SwaggerResponse(404, "Config not found.", typeof(ErrorResponse))]
        public SigningConfigDto Config([Required] string type, [Required] string config, string? customCert = null)
        {
            var result = signingService.GetConfig(type, config, customCert);
            if (result == null)
            {
                throw new NotFoundException();
            }
            return result;
        }

        /// <summary>
        /// Get a certificate by name.
        /// </summary>
        /// <param name="name">The certificate name.</param>
        /// <returns>The signing certificate.</returns>
        [HttpGet("Certificate")]
        [ProducesResponseType(typeof(CertificateDto), 200)]
        [SwaggerResponse(404, "Certificate not found.", typeof(ErrorResponse))]
        public CertificateDto Certificate([Required] string name)
        {
            var result = signingService.GetCertificate(name);
            if (result == null)
            {
                throw new NotFoundException();
            }
            return result;
        }

        /// <summary>
        /// Gets a signing service by signing type.
        /// </summary>
        /// <param name="type">The signing type.</param>
        /// <returns>The signing service.</returns>
        [HttpGet("Service")]
        [ProducesResponseType(typeof(SigningServiceDto), 200)]
        [SwaggerResponse(404, "Service not found.", typeof(ErrorResponse))]
        public SigningServiceDto Service([Required] string type)
        {
            var result = signingService.GetServiceByType(type);
            if (result == null)
            {
                throw new NotFoundException();
            }
            return result;
        }

        /// <summary>
        /// Create a signing service.
        /// </summary>
        /// <param name="model">The signing service model.</param>
        /// <returns>The signing service</returns>
        [ValidateModelFilter]
        [HttpPost("CreateService")]
        [DuplicateFilter("service")]
        [ProducesResponseType(typeof(SigningServiceDto), 200)]
        [SwaggerResponse(409, "Service already exists.", typeof(ErrorResponse))]
        public SigningServiceDto CreateService([Required] CreateSigningServiceModel model)
        {
            var currentUserId = claimHandler.GetLoggedInUserId();
            return signingService.CreateService(
                new SigningService
                {
                    Name = model.Name,
                    Url = model.Url,
                    Description = model.Description,
                    IsCloud = model.IsCloud,
                    CreatedBy = currentUserId,
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                    UpdatedBy = currentUserId,
                    UpdatedOn = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
        }

        /// <summary>
        /// Update a signing service.
        /// </summary>
        /// <param name="model">The signing service model.</param>
        /// <returns>The signing service</returns>
        [HttpPost("UpdateService")]
        [ValidateModelFilter]
        [DuplicateFilter("service with the new name")]
        [ProducesResponseType(typeof(SigningServiceDto), 200)]
        [SwaggerResponse(404, "Service not found.", typeof(ErrorResponse))]
        [SwaggerResponse(409, "Service already exists.", typeof(ErrorResponse))]
        public SigningServiceDto UpdateService([Required] UpdateSigningServiceModel model)
        {
            if (signingService.GetService(model.Id) == null)
            {
                throw new NotFoundException("service", model.Id);
            }
            return signingService.UpdateService(model, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Delete a signing service.
        /// </summary>
        /// <param name="model">The signing service model.</param>
        [HttpPost("DeleteService")]
        [ValidateModelFilter]
        [DuplicateFilter("service")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Service not found.", typeof(ErrorResponse))]
        [SwaggerResponse(409, "Service is in use.", typeof(ErrorResponse))]
        public void DeleteService([Required] DeleteByIdModel model)
        {
            if (signingService.GetService(model.Id) == null)
            {
                throw new NotFoundException("service", model.Id);
            }
            signingService.DeleteService(model.Id);
        }

        /// <summary>
        /// Get a signing type by name.
        /// </summary>
        /// <param name="name">The signing type name.</param>
        /// <returns>The signing type.</returns>
        [HttpGet("Type")]
        [ProducesResponseType(typeof(SigningTypeDto), 200)]
        [SwaggerResponse(404, "Type not found.", typeof(ErrorResponse))]
        public SigningTypeDto Type([Required] string name)
        {
            var result = signingService.GetType(name);
            if (result == null)
            {
                throw new NotFoundException();
            }
            return result;
        }

        /// <summary>
        /// Create a signing type.
        /// </summary>
        /// <param name="model">The signing type model.</param>
        [HttpPost("CreateType")]
        [ValidateModelFilter]
        [DuplicateFilter("type")]
        [ProducesResponseType(typeof(SigningTypeDto), 200)]
        [SwaggerResponse(400, "Invalid value for 'HostedOn' property.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Service not found.", typeof(ErrorResponse))]
        [SwaggerResponse(409, "Type already exists.", typeof(ErrorResponse))]
        public SigningTypeDto CreateType([Required] CreateSigningTypeModel model)
        {
            if (!signingService.IsHostedOnValid(model.HostedOn.ToLower()))
            {
                throw new BadRequestException(
                    $"The 'HostedOn' value '{model.HostedOn}' is not valid. " + "Choose a value from 'windows', 'linux' or 'osx'."
                );
            }
            if (signingService.GetService(model.ServiceId) == null)
            {
                throw new NotFoundException("service", model.ServiceId);
            }
            var currentUserId = claimHandler.GetLoggedInUserId();
            return signingService.CreateType(
                new SigningType
                {
                    Name = model.Name,
                    Description = model.Description,
                    HostedOn = model.HostedOn.ToLower(),
                    FileDifference = model.FileDifference,
                    SigningServiceId = model.ServiceId,
                    CreatedBy = currentUserId,
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                    UpdatedBy = currentUserId,
                    UpdatedOn = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
        }

        /// <summary>
        /// Update a signing type.
        /// </summary>
        /// <param name="model">The signing type model.</param>
        [HttpPost("UpdateType")]
        [ValidateModelFilter]
        [DuplicateFilter("type with the new name")]
        [ProducesResponseType(typeof(SigningTypeDto), 200)]
        [SwaggerResponse(400, "Invalid value for 'HostedOn' property.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Type not found.", typeof(ErrorResponse))]
        [SwaggerResponse(409, "Type already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Service not found.", typeof(ErrorResponse))]
        public SigningTypeDto UpdateType([Required] UpdateSigningTypeModel model)
        {
            if (!signingService.IsHostedOnValid(model.HostedOn.ToLower()))
            {
                throw new BadRequestException(
                    $"The 'HostedOn' value '{model.HostedOn}' is not valid. " + "Choose a value from 'windows', 'linux' or 'osx'."
                );
            }
            if (signingService.GetType(model.Id) == null)
            {
                throw new NotFoundException("type", model.Id);
            }
            if (signingService.GetService(model.ServiceId) == null)
            {
                throw new NotFoundException("service", model.ServiceId);
            }
            return signingService.UpdateType(model, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Delete a signing type.
        /// </summary>
        /// <param name="model">The signing type model.</param>
        [HttpPost("DeleteType")]
        [ValidateModelFilter]
        [DuplicateFilter("type")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Type not found.", typeof(ErrorResponse))]
        [SwaggerResponse(409, "Type is in use.", typeof(ErrorResponse))]
        public void DeleteType([Required] DeleteByIdModel model)
        {
            if (signingService.GetType(model.Id) == null)
            {
                throw new NotFoundException("type", model.Id);
            }
            signingService.DeleteType(model.Id);
        }

        /// <summary>
        /// Create a signing certificate.
        /// </summary>
        /// <param name="model">The signing certificate model.</param>
        [HttpPost("CreateCertificate")]
        [ValidateModelFilter]
        [DuplicateFilter("certificate")]
        [ProducesResponseType(typeof(CertificateDto), 200)]
        [SwaggerResponse(409, "Certificate already exists.", typeof(ErrorResponse))]
        public CertificateDto CreateCertificate([Required] CreateCertificateModel model)
        {
            var currentUserId = claimHandler.GetLoggedInUserId();
            return signingService.CreateCertificate(
                new Certificate
                {
                    Name = model.Name,
                    Description = model.Description,
                    DescriptionUrl = model.DescriptionUrl,
                    PublicCert = model.PublicCert,
                    KeyContainer = model.KeyContainer,
                    Hash = model.Hash,
                    ExpirationDate = model.ExpirationDate,
                    SelfSigned = model.SelfSigned,
                    CreatedBy = currentUserId,
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                    UpdatedBy = currentUserId,
                    UpdatedOn = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
        }

        /// <summary>
        /// Update a signing certificate.
        /// </summary>
        /// <param name="model">The signing certificate model.</param>
        [HttpPost("UpdateCertificate")]
        [ValidateModelFilter]
        [DuplicateFilter("certificate with the new name")]
        [ProducesResponseType(typeof(CertificateDto), 200)]
        [SwaggerResponse(409, "Certificate already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Certificate not found.", typeof(ErrorResponse))]
        public CertificateDto UpdateCertificate([Required] UpdateCertificateModel model)
        {
            if (signingService.GetCertificate(model.Id) == null)
            {
                throw new NotFoundException("certificate", model.Id);
            }
            return signingService.UpdateCertificate(model, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Delete a signing certificate.
        /// </summary>
        /// <param name="model">The signing certificate model.</param>
        [HttpPost("DeleteCertificate")]
        [ValidateModelFilter]
        [DuplicateFilter("certificate")]
        [ProducesResponseType(204)]
        [SwaggerResponse(409, "Certificate is in use.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Certificate not found.", typeof(ErrorResponse))]
        public void DeleteCertificate([Required] DeleteByIdModel model)
        {
            if (signingService.GetCertificate(model.Id) == null)
            {
                throw new NotFoundException("certificate", model.Id);
            }
            signingService.DeleteCertificate(model.Id);
        }

        /// <summary>
        /// Create a signing config.
        /// </summary>
        /// <param name="model">The signing config model.</param>
        [HttpPost("CreateConfig")]
        [ValidateModelFilter]
        [DuplicateFilter("config")]
        [ProducesResponseType(typeof(FlatSigningConfigDto), 200)]
        [SwaggerResponse(409, "Config already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Type not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Certificate not found.", typeof(ErrorResponse))]
        public FlatSigningConfigDto CreateConfig([Required] CreateSigningConfigModel model)
        {
            if (signingService.GetType(model.TypeId) == null)
            {
                throw new NotFoundException("type", model.TypeId);
            }
            if (signingService.GetCertificate(model.CertificateId) == null)
            {
                throw new NotFoundException("certificate", model.CertificateId);
            }
            var currentUserId = claimHandler.GetLoggedInUserId();
            return signingService.CreateConfig(
                new SigningTypeConfig
                {
                    Name = model.Name,
                    CustomCert = model.CustomCert ?? string.Empty,
                    SigningTypeId = model.TypeId,
                    CertificateId = model.CertificateId,
                    CreatedBy = currentUserId,
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                    UpdatedBy = currentUserId,
                    UpdatedOn = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
        }

        /// <summary>
        /// Update a signing config.
        /// </summary>
        /// <param name="model">The signing config model.</param>
        [HttpPost("UpdateConfig")]
        [ValidateModelFilter]
        [DuplicateFilter("config")]
        [ProducesResponseType(typeof(FlatSigningConfigDto), 200)]
        [SwaggerResponse(409, "Config already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Config not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Type not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Certificate not found.", typeof(ErrorResponse))]
        public FlatSigningConfigDto UpdateConfig([Required] UpdateSigningConfigModel model)
        {
            if (signingService.GetConfig(model.Id) == null)
            {
                throw new NotFoundException("config", model.Id);
            }
            if (signingService.GetType(model.TypeId) == null)
            {
                throw new NotFoundException("type", model.TypeId);
            }
            if (signingService.GetCertificate(model.CertificateId) == null)
            {
                throw new NotFoundException("certificate", model.CertificateId);
            }
            return signingService.UpdateConfig(model, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Delete a signing config.
        /// </summary>
        /// <param name="model">The signing config model.</param>
        [HttpPost("DeleteConfig")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Config not found.", typeof(ErrorResponse))]
        public void DeleteConfig([Required] DeleteByIdModel model)
        {
            if (signingService.GetConfig(model.Id) == null)
            {
                throw new NotFoundException("config", model.Id);
            }
            signingService.DeleteConfig(model.Id);
        }
    }
}

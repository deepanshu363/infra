using System.Diagnostics.CodeAnalysis;
using Amazon.Batch;
using Amazon.SecretsManager;
using MailKit.Net.Smtp;
using Microsoft.Extensions.Options;
using RabbitMQ.Client;
using RadarBackend.Actions;
using RadarBackend.Actions.impl;
using RadarBackend.Aws;
using RadarBackend.Aws.impl;
using RadarBackend.Configuration;
using RadarBackend.Configuration.impl;
using RadarBackend.Data;
using RadarBackend.Libraries;
using RadarBackend.Libraries.impl;
using RadarBackend.Libraries.impl.JobConfig;
using RadarBackend.Mappers;
using RadarBackend.Mappers.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Queue;
using RadarBackend.Queue.impl;
using RadarBackend.Repositories;
using RadarBackend.Repositories.impl;
using RadarBackend.Security;
using RadarBackend.Security.impl;
using RadarBackend.Services;
using RadarBackend.Services.impl;
using RadarBackend.Validators;
using RadarBackend.Validators.impl;

namespace RadarBackend
{
    public class Dependencies
    {
        [ExcludeFromCodeCoverage]
        public static void Register(WebApplicationBuilder builder, bool mocked_database)
        {
            builder.Services.AddHttpContextAccessor();
            if (mocked_database)
            {
                builder.Services.AddScoped<BaseContext, MockContext>();
            }
            else
            {
                builder.Services.AddScoped<BaseContext, RadarContext>();
            }

            builder.Services.AddSingleton<AwsBatchCredentials>();
            builder.Services.AddSingleton<AwsSecretServiceCredentials>();
            builder.Services.AddScoped<IAwsBatchJob, AwsBatchJob>();
            builder.Services.AddScoped<IAmazonBatch, RadarAmazonBatch>();
            builder.Services.AddScoped<IAwsSecretService, AwsSecretService>();
            builder.Services.AddScoped<IAmazonSecretsManager, RadarAmazonSecretsManager>();
            builder.Services.AddScoped<IAwsConfiguration, AwsConfiguration>();
            builder.Services.AddScoped<IActionFactory, ActionFactory>();
            builder.Services.AddScoped<IApiUtils, ApiUtils>();
            builder.Services.AddScoped<IAuthorizationHelper, AuthorizationHelper>();
            builder.Services.AddScoped<IBackendHelper, BackendHelper>();
            builder.Services.AddScoped<IClaimHandler, ClaimHandler>();
            builder.Services.AddScoped<IEcmApiHelper, EcmApiHelper>();
            builder.Services.AddScoped<IFileUtils, FileUtils>();
            builder.Services.AddScoped<IFluidParserWrapper, FluidParserWrapper>();
            builder.Services.AddScoped<IGraphHelper, CompleteGraphHelper>();
            builder.Services.AddScoped<IJobConfigBuilder, JobConfigBuilder>();
            builder.Services.AddScoped<IJobConfigHelper, JobConfigHelper>();
            builder.Services.AddScoped<IJobConfigTraits, JobConfigTraits>();
            builder.Services.AddScoped<ILdapConnectionWrapper, LdapConnectionWrapper>();
            builder.Services.AddScoped<IMapperFactory, MapperFactory>();
            builder.Services.AddSingleton<IConnectionFactory, MessageQueueConnectionFactory>();
            builder.Services.AddSingleton<IMessageQueueConnectionProvider, MessageQueueConnectionProvider>();
            builder.Services.AddScoped<IMessageQueue, MessageQueue>();
            builder.Services.AddScoped<ISamlRequestWrapper, SamlRequestWrapper>();
            builder.Services.AddScoped<ISamlResponseWrapper, SamlResponseWrapper>();
            builder.Services.AddScoped<ISmtpClient, SmtpClient>();
            builder.Services.AddScoped<ISmtpService, SmtpService>();
            builder.Services.AddScoped<
                ITableTools<VHighLevelBuildReportsForComponent, MappedHighLevelBuildReportsForComponent>,
                BuildsForComponentTableTools
            >();
            builder.Services.AddScoped<ITokenService, TokenService>();
            builder.Services.AddScoped<ITrace, Trace>();
            builder.Services.AddScoped<ITriggerHelper, TriggerHelper>();
            builder.Services.AddScoped<IValidatorFactory, ValidatorFactory>();

            builder.Services.AddScoped<IArtifactoryInstanceService, ArtifactoryInstanceService>();
            builder.Services.AddScoped<IArtifactsService, ArtifactsService>();
            builder.Services.AddScoped<IAuthService, AuthService>();
            builder.Services.AddScoped<IAvScanService, AvScanService>();
            builder.Services.AddScoped<IBomService, BomService>();
            builder.Services.AddScoped<IBuildConfigurationService, BuildConfigurationService>();
            builder.Services.AddScoped<IBuildService, BuildService>();
            builder.Services.AddScoped<IBuildSigningService, BuildSigningService>();
            builder.Services.AddScoped<IBuildSystemJobService, BuildSystemJobService>();
            builder.Services.AddScoped<IBuildSystemsMappingService, BuildSystemsMappingService>();
            builder.Services.AddScoped<ICodeCoverageService, CodeCoverageService>();
            builder.Services.AddScoped<IComponentService, ComponentService>();
            builder.Services.AddScoped<ICostCenterService, CostCenterService>();
            builder.Services.AddScoped<ICoverityService, CoverityService>();
            builder.Services.AddScoped<ICredentialConfigService, CredentialConfigService>();
            builder.Services.AddScoped<IDockerImageService, DockerImageService>();
            builder.Services.AddScoped<IEmailService, EmailService>();
            builder.Services.AddScoped<IGithubInstanceService, GithubInstanceService>();
            builder.Services.AddScoped<IInterOpService, InterOpService>();
            builder.Services.AddScoped<IJenkinsService, JenkinsService>();
            builder.Services.AddScoped<IJobTriggerConfigService, JobTriggerConfigService>();
            builder.Services.AddScoped<IMembershipService, MembershipService>();
            builder.Services.AddScoped<INotificationService, NotificationService>();
            builder.Services.AddScoped<IProductService, ProductService>();
            builder.Services.AddScoped<IProtexService, ProtexService>();
            builder.Services.AddScoped<IProvisioningService, ProvisioningService>();
            builder.Services.AddScoped<IQwietAiService, QwietAiService>();
            builder.Services.AddScoped<IReverseProxyService, ReverseProxyService>();
            builder.Services.AddScoped<ISigningService, Services.impl.SigningService>();
            builder.Services.AddScoped<IServerService, ServerService>();
            builder.Services.AddScoped<ISystemService, SystemService>();
            builder.Services.AddScoped<ITestService, TestService>();
            builder.Services.AddScoped<ITokenService, TokenService>();
            builder.Services.AddScoped<IVerDirService, VerDirService>();

            builder.Services.AddScoped<IArtifactoryInstanceRepository, ArtifactoryInstanceRepository>();
            builder.Services.AddScoped<IArtifactsRepository, ArtifactsRepository>();
            builder.Services.AddScoped<IBomRepository, BomRepository>();
            builder.Services.AddScoped<IBuildConfigurationRepository, BuildConfigurationRepository>();
            builder.Services.AddScoped<IBuildRepository, BuildRepository>();
            builder.Services.AddScoped<IBuildSigningRepository, BuildSigningRepository>();
            builder.Services.AddScoped<IBuildSystemJobRepository, BuildSystemJobRepository>();
            builder.Services.AddScoped<IBuildSystemsMappingRepository, BuildSystemsMappingRepository>();
            builder.Services.AddScoped<ICodeCoverageRepository, CodeCoverageRepository>();
            builder.Services.AddScoped<IComponentRepository, ComponentRepository>();
            builder.Services.AddScoped<ICoverityRepository, CoverityRepository>();
            builder.Services.AddScoped<ICredentialConfigRepository, CredentialConfigRepository>();
            builder.Services.AddScoped<IDockerImageRepository, DockerImageRepository>();
            builder.Services.AddScoped<IGithubInstanceRepository, GithubInstanceRepository>();
            builder.Services.AddScoped<IInterOpRepository, InterOpRepository>();
            builder.Services.AddScoped<IJobTriggerConfigRepository, JobTriggerConfigRepository>();
            builder.Services.AddScoped<ILdapConfigRepository, LdapConfigRepository>();
            builder.Services.AddScoped<IMembershipRepository, MembershipRepository>();
            builder.Services.AddScoped<INotificationRepository, NotificationRepository>();
            builder.Services.AddScoped<IProductRepository, ProductRepository>();
            builder.Services.AddScoped<IProtexRepository, ProtexRepository>();
            builder.Services.AddScoped<IProvisioningRepository, ProvisioningRepository>();
            builder.Services.AddScoped<IQwietAiRepository, QwietAiRepository>();
            builder.Services.AddScoped<IServerRepository, ServerRepository>();
            builder.Services.AddScoped<ISigningRepository, SigningRepository>();
            builder.Services.AddScoped<ISystemRepository, SystemRepository>();
            builder.Services.AddScoped<ITestRepository, TestRepository>();
            builder.Services.AddScoped<IVerDirRepository, VerDirRepository>();

            // Actions
            builder.Services.AddScoped<Notify>();
            builder.Services.AddScoped<SetRetainPermanentlyFlag>();
            builder.Services.AddScoped<TagGithub>();
            builder.Services.AddScoped<TriggerAvScan>();
            builder.Services.AddScoped<TriggerJob>();

            // Mappers
            builder.Services.AddScoped<EcmMapper>();

            // Validators
            builder.Services.AddScoped<AvScanStatusMilestoneValidator>();
            builder.Services.AddScoped<CleanedUpRecordValidator>();
            builder.Services.AddScoped<MilestoneProgressionValidator>();
            builder.Services.AddScoped<ValidateUserGroup>();

            var configuration = builder.Configuration;
            builder.Services.Configure<AuthenticationConfiguration>(configuration.GetSection("Authentication"));
            builder.Services.Configure<EcmConfiguration>(configuration.GetSection("Ecm"));
            builder.Services.Configure<IntegrationConfiguration>(configuration.GetSection("Integrations"));
            builder.Services.Configure<NetworkConfiguration>(configuration.GetSection("Network"));
            builder.Services.Configure<RadarConfiguration>(configuration.GetSection("Radar"));
            builder.Services.Configure<SmtpConfiguration>(configuration.GetSection("Smtp"));
            builder.Services.Configure<TaxonomyConfiguration>(configuration.GetSection("Taxonomy"));

            builder.Services.AddSingleton<IAuthenticationConfiguration>(sp =>
            {
                var authConfig = sp.GetRequiredService<IOptions<AuthenticationConfiguration>>().Value;
                var radarConfig = sp.GetRequiredService<IOptions<RadarConfiguration>>().Value;
                authConfig.IsSignupEnabled = radarConfig.IsProd || authConfig.IsSignupEnabled;
                return authConfig;
            });
            builder.Services.AddSingleton<IEcmConfiguration>(sp => sp.GetRequiredService<IOptions<EcmConfiguration>>().Value);
            builder.Services.AddSingleton<IIntegrationConfiguration>(sp =>
                sp.GetRequiredService<IOptions<IntegrationConfiguration>>().Value
            );
            builder.Services.AddSingleton<INetworkConfiguration>(sp => sp.GetRequiredService<IOptions<NetworkConfiguration>>().Value);
            builder.Services.AddSingleton<IRadarConfiguration>(sp => sp.GetRequiredService<IOptions<RadarConfiguration>>().Value);
            builder.Services.AddSingleton<ISmtpConfiguration>(sp => sp.GetRequiredService<IOptions<SmtpConfiguration>>().Value);
            builder.Services.AddSingleton<ITaxonomyConfiguration>(sp => sp.GetRequiredService<IOptions<TaxonomyConfiguration>>().Value);
        }
    }
}

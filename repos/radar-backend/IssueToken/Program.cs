using System.CommandLine;
using IssueToken;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using RadarBackend.Configuration;
using RadarBackend.Configuration.impl;
using RadarBackend.Libraries;
using RadarBackend.Libraries.impl;
using RadarBackend.Repositories;
using RadarBackend.Repositories.impl;
using RadarBackend.Security;
using RadarBackend.Security.impl;
using RadarBackend.Services;
using RadarBackend.Services.impl;

/// Use this command to issue non-expiring tokens for service accounts.
/// Provide a unique identifier for each token that you issue,
/// so that we can track usage in logs and have the ability to revoke the tokens.
///
/// Usage: dotnet run IssueToken --user 1 --name orbit --uid my-very-descriptive-identifier
var host = Host.CreateDefaultBuilder()
    .ConfigureServices(
        (context, services) =>
        {
            services.AddScoped<IApiUtils, ApiUtils>();
            services.AddScoped<IClaimHandler, ClaimHandler>();
            services.AddScoped<IRadarConfiguration, RadarConfiguration>();
            services.AddScoped<IAuthenticationConfiguration, AuthenticationConfiguration>();
            services.AddScoped<IEcmConfiguration, EcmConfiguration>();
            services.AddScoped<IIntegrationConfiguration, IntegrationConfiguration>();
            services.AddScoped<INetworkConfiguration, NetworkConfiguration>();
            services.AddScoped<ISmtpConfiguration, SmtpConfiguration>();
            services.AddScoped<ITaxonomyConfiguration, TaxonomyConfiguration>();
            services.AddScoped<IBackendHelper, BackendHelper>();
            services.AddScoped<IHttpContextAccessor, FakeContextAccessor>();
            services.AddScoped<IMembershipService, MembershipService>();
            services.AddScoped<IMembershipRepository, MembershipRepository>();
            services.AddScoped<ITokenService, TokenService>();
            services.AddSingleton(TimeProvider.System);
        }
    )
    .Build();

using var scope = host.Services.CreateScope();
var services = scope.ServiceProvider;
var tokenService = services.GetRequiredService<ITokenService>();

var userIdOption = new Option<int>("--user", "The user id.") { IsRequired = true };
var userNameOption = new Option<string>("--name", "The user name.") { IsRequired = true };
var uidOption = new Option<string>("--uid", "A unique token identifier.") { IsRequired = true };
var command = new RootCommand { userIdOption, userNameOption, uidOption };
command.SetHandler(
    (userId, userName, uid) =>
    {
        var jwt = tokenService.GetToken(userId, userName, uid);
        Console.WriteLine(jwt.Token);
    },
    userIdOption,
    userNameOption,
    uidOption
);

return await command.InvokeAsync(args);

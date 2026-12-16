using Google.Cloud.Compute.V1;
using Microsoft.Extensions.Options;
using Provisioner;
using Provisioner.Factories;
using Provisioner.Factories.impl;
using Provisioner.Gcp;
using Provisioner.Helpers;
using Provisioner.Libraries;
using Provisioner.Libraries.Gce;
using Provisioner.Libraries.Gce.impl;
using Provisioner.Libraries.impl;
using Provisioner.Middlewares;
using Provisioner.Models;
using Provisioner.Models.Operations;
using Provisioner.Processors;
using Provisioner.Processors.impl;
using Serilog;
using Serilog.Events;

var builder = WebApplication.CreateBuilder(args);
builder.Services.AddControllers();
builder.Services.AddHttpClient();
builder.Services.AddHttpContextAccessor();
builder.Services.Configure<Settings>(builder.Configuration.GetSection("AppSettings"));
builder.Services.AddHttpClient<IRequest, Request>();
builder.Services.AddSingleton<AddressesClient>(provider => AddressesClient.Create());
builder.Services.AddSingleton<IAmqpWrapper, AmqpWrapper>();
builder.Services.AddSingleton<ICda, Cda>();
builder.Services.AddSingleton<IFileUtils, FileUtils>();
builder.Services.AddSingleton<IGceInstanceUtils, GceInstanceUtils>();
builder.Services.AddSingleton<IGceTemplateUtils, GceTemplateUtils>();
builder.Services.AddSingleton<IKubernetes, Kubernetes>();
builder.Services.AddSingleton<InstancesClient>(provider => InstancesClient.Create());
builder.Services.AddSingleton<IProvisioner, GcpProvisioner>();
builder.Services.AddSingleton<IRadar, Radar>();
builder.Services.AddSingleton<ISettings>(sp => sp.GetRequiredService<IOptions<Settings>>().Value);
builder.Services.AddSingleton<ISigning, Signing>();
builder.Services.AddSingleton<ISsh, Ssh>();
builder.Services.AddSingleton<ISshFactory, SshFactory>();
builder.Services.AddSingleton<ITrace, Trace>();
builder.Services.AddSingleton<ITemplateUtils, TemplateUtils>();
builder.Services.AddSingleton<IValidator, Validator>();
builder.Services.AddSingleton<RegionInstanceTemplatesClient>(provider =>
    RegionInstanceTemplatesClient.Create()
);
builder.Services.AddTransient<ConfigureProcessor>();
builder.Services.AddTransient<DestroyProcessor>();
builder.Services.AddTransient<ProvisionProcessor>();
builder.Services.AddTransient<RestartProcessor>();
builder.Services.AddHostedService<MessageListener<MachineConfigureRequest, ConfigureProcessor>>();
builder.Services.AddHostedService<MessageListener<MachineOperationRequest, DestroyProcessor>>();
builder.Services.AddHostedService<MessageListener<MachineProvisionRequest, ProvisionProcessor>>();
builder.Services.AddHostedService<MessageListener<MachineOperationRequest, RestartProcessor>>();
builder.Services.AddLogging(logging => logging.ClearProviders());
Log.Logger = new LoggerConfiguration()
    .MinimumLevel.Debug()
    .Destructure.ToMaximumDepth(2)
    .MinimumLevel.Override("Microsoft", LogEventLevel.Warning)
    .MinimumLevel.Override("System", LogEventLevel.Warning)
    .MinimumLevel.Override("Microsoft.Hosting.Lifetime", LogEventLevel.Information)
    .Enrich.FromLogContext()
    .WriteTo.Async(a => a.Console(new GcpLogFormatter()))
    .CreateLogger();
builder.Host.UseSerilog();
builder.Services.AddProblemDetails();

var app = builder.Build();
if (app.Environment.IsDevelopment())
{
    app.UseDeveloperExceptionPage();
}
else
{
    app.UseExceptionHandler();
}
app.UseStatusCodePages();
app.UseSerilogRequestLogging();
app.UseMiddleware<AuthenticationMiddleware>();
app.MapControllers();
app.Run();

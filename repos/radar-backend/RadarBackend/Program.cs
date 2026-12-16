using Microsoft.AspNetCore.Authentication.JwtBearer;
using Microsoft.AspNetCore.Mvc;
using Microsoft.IdentityModel.Tokens;
using Microsoft.OpenApi.Models;
using RadarBackend;
using RadarBackend.Configuration;
using RadarBackend.Filters;
using RadarBackend.Helpers;
using RadarBackend.Libraries;
using RadarBackend.Libraries.impl;
using RadarBackend.Middlewares;
using RadarBackend.Models.Output;
using RadarBackend.Services.impl;
using Serilog;
using Serilog.Events;

var builder = WebApplication.CreateBuilder(args);

var mock_database = Environment.GetEnvironmentVariable("MOCK_DATABASE");
Dependencies.Register(builder, !string.IsNullOrEmpty(mock_database));
builder.Services.AddSingleton<IBackgroundWorker, BackgroundWorker>();
builder.Services.AddSingleton<IHostedService>(sp => sp.GetRequiredService<IBackgroundWorker>());
builder.Services.Configure<HostOptions>(options =>
{
    // Don't stop the server when an exception is thrown from a background service
    options.BackgroundServiceExceptionBehavior = BackgroundServiceExceptionBehavior.Ignore;
});
builder.Services.AddHttpContextAccessor();
builder.Services.AddControllers(options =>
{
    // No respect for the browser. JSON output only.
    options.RespectBrowserAcceptHeader = false;
    options.ReturnHttpNotAcceptable = true;
    options.Filters.Add(new NoContentFilter());
});

// Learn more about configuring Swagger/OpenAPI at https://aka.ms/aspnetcore/swashbuckle
builder.Services.AddEndpointsApiExplorer();
builder.Services.AddSwaggerGen(options =>
{
    options.SwaggerDoc("v1", new OpenApiInfo { Title = "RadarBackend", Version = "v1" });
    options.IncludeXmlComments("RadarBackend.xml");
    options.EnableAnnotations();
    options.OperationFilter<SwaggerOperationIdFilter>();
    options.AddSecurityDefinition(
        "Bearer",
        new OpenApiSecurityScheme
        {
            Description = "Enter your JWT token below.",
            Name = "Authorization",
            In = ParameterLocation.Header,
            Type = SecuritySchemeType.Http,
            Scheme = "Bearer",
            BearerFormat = "JWT",
        }
    );
    options.AddSecurityRequirement(
        new OpenApiSecurityRequirement
        {
            {
                new OpenApiSecurityScheme
                {
                    Reference = new OpenApiReference { Type = ReferenceType.SecurityScheme, Id = "Bearer" },
                },
                Array.Empty<string>()
            },
        }
    );
});

// For authentication, we need a secret value that we will use to issue and validate jwt tokens.
var secret = Environment.GetEnvironmentVariable("JWT_SECRET");
if (string.IsNullOrEmpty(secret))
{
    throw new InvalidOperationException("The JWT_SECRET environment variable is not set.");
}

builder
    .Services.AddAuthentication(JwtBearerDefaults.AuthenticationScheme)
    .AddJwtBearer(options =>
    {
        options.TokenValidationParameters = new TokenValidationParameters
        {
            ValidateIssuerSigningKey = true,
            IssuerSigningKey = new SymmetricSecurityKey(Convert.FromBase64String(secret)),
            ValidateIssuer = true,
            ValidIssuer = "radar",
            ValidateAudience = false,
            ValidateLifetime = true,
            ClockSkew = TimeSpan.Zero,
        };
        options.Events = new JwtBearerEvents
        {
            OnAuthenticationFailed = context =>
            {
                Console.WriteLine(context.Exception.Message);
                return Task.CompletedTask;
            },
        };
    });
builder.Services.AddAuthorization();

builder.Services.AddCors(options =>
    options.AddPolicy(
        "AllowAll",
        policy =>
        {
            policy.AllowAnyHeader().AllowAnyMethod().AllowAnyOrigin();
        }
    )
);

builder.Services.AddCors(options =>
    options.AddPolicy(
        "AllowDocsServer",
        policy =>
        {
            policy.AllowAnyHeader().AllowAnyMethod().WithOrigins("https://docs.orbit.corp.entsec.com");
        }
    )
);

builder.Services.Configure<ApiBehaviorOptions>(options =>
{
    options.InvalidModelStateResponseFactory = context =>
    {
        var response = new ErrorResponse { Error = ValidateModelFilter.SerializeErrors(context.ModelState) };
        return new BadRequestObjectResult(response);
    };
});
builder.Services.Configure<Microsoft.AspNetCore.Http.Json.JsonOptions>(options => options.SerializerOptions.PropertyNamingPolicy = null);
builder.Services.Configure<Microsoft.AspNetCore.Mvc.JsonOptions>(options => options.JsonSerializerOptions.PropertyNamingPolicy = null);
builder.Services.AddLogging(logging =>
{
    logging.ClearProviders();
});
builder.Host.UseSerilog();

var app = builder.Build();
Log.Logger = new LoggerConfiguration()
    .MinimumLevel.Information()
    .MinimumLevel.Override("Microsoft", LogEventLevel.Warning)
    .MinimumLevel.Override("System", LogEventLevel.Warning)
    .MinimumLevel.Override("Microsoft.Hosting.Lifetime", LogEventLevel.Information)
    .Enrich.FromLogContext()
    .Enrich.With(new LogEventEnricher(app.Services.GetRequiredService<IHttpContextAccessor>()))
    .WriteTo.Async(a => a.Console(new GcpLogFormatter()))
    .CreateLogger();
app.UseSerilogRequestLogging();
var radarConfiguration = app.Services.GetRequiredService<IRadarConfiguration>();

if (radarConfiguration.Environment == "dev")
{
    var factory = app.Services.GetRequiredService<ILoggerFactory>();
    var backendHelper = app.Services.GetRequiredService<IBackendHelper>();
    var timeProvider = app.Services.GetRequiredService<TimeProvider>();
    var logger = factory.CreateLogger("Startup");
    logger.LogInformation(
        "Development jwt token for user 'orbit': {token}",
        new TokenService(radarConfiguration, backendHelper, timeProvider).GetToken(1, "orbit", true).Token
    );

    // Configure the HTTP request pipeline.
    app.UseCors("AllowAll"); // Allow all CORS origins for DEV environments
    app.UseSwagger();
    app.UseSwaggerUI();
}
else
{
    app.UseCors("AllowDocsServer"); // Allow documentation server as CORS origin for all other environments
}

app.UseHttpsRedirection();

app.UseAuthentication();
app.UseAuthorization();
app.UseMiddleware<HttpRequestSummaryMiddleware>();
app.UseMiddleware<ExceptionHandlingMiddleware>();

app.MapControllers();

app.Run();

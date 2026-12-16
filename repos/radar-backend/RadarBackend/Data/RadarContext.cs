using System.Diagnostics.CodeAnalysis;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Data;

[ExcludeFromCodeCoverage]
public class RadarContext : BaseContext
{
    protected override void OnConfiguring(DbContextOptionsBuilder optionsBuilder)
    {
        var configuration = new ConfigurationBuilder()
            .SetBasePath(Directory.GetCurrentDirectory())
            .AddJsonFile("appsettings.json")
            .AddEnvironmentVariables()
            .Build();
        var connectionString = configuration.GetConnectionString("DefaultConnection");
        optionsBuilder.UseSqlServer(connectionString);
    }
}

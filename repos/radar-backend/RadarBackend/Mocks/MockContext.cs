using Microsoft.Data.Sqlite;
using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;

namespace RadarBackend.Mocks;

public sealed class MockContext : BaseContext
{
    public MockContext()
    {
        Database.OpenConnection();
        MockMissingFunctions();
        Database.EnsureCreated(); // WARNING: This method does not support migrations.

        // Membership
        Users.AddRange(UserMocks.GetUsers());
        Groups.AddRange(UserMocks.GetGroups());
        GroupUsers.AddRange(UserMocks.GetGroupUsers());
        GroupPermissions.AddRange(UserMocks.GetGroupPermissions());
        ProductGroups.AddRange(UserMocks.GetProductGroups());
        ProductGroupPermissions.AddRange(UserMocks.GetProductGroupPermissions());
        ProductGroupUsers.AddRange(UserMocks.GetProductUsers());

        ArtifactoryInstances.AddRange(ArtifactMocks.GetArtifactoryInstances());
        Products.AddRange(ProductMocks.GetProducts());
        ServerStatuses.AddRange(ServerMocks.GetServerStatuses());
        Servers.AddRange(ServerMocks.GetServers());
        ComponentConfigs.AddRange(ComponentMocks.GetComponentConfigs());
        Components.AddRange(ComponentMocks.GetComponents());
        GithubInstances.AddRange(GithubMocks.GetGithubInstances());
        BuildSystems.AddRange(BuildSystemMocks.GetBuildSystems());
        BuildSystemsMappings.AddRange(BuildSystemMappingMocks.GetBuildSystemMappings());
        BuildMilestones.AddRange(BuildMilestoneMocks.GetMilestones());
        BuildRecords.AddRange(BuildRecordMocks.GetBuildRecords());
        SourceCodes.AddRange(SourceCodeMocks.GetSourceCodes());
        QwietAiScans.AddRange(QwietAiMocks.GetQwietAiScans());
        Certificates.AddRange(SigningMocks.GetCertificates());
        SigningServices.AddRange(SigningMocks.GetSigningServices());
        SigningTypes.AddRange(SigningMocks.GetSigningTypes());
        SigningTypeConfigs.AddRange(SigningMocks.GetSigningTypeConfigs());
        ProtexResults.AddRange(ProtexMocks.GetProtexResults());
        BuildArtifactArtifactories.AddRange(ArtifactMocks.GetBuildArtifactArtifactories());
        ScannedArtifacts.AddRange(ArtifactMocks.GetScannedArtifacts());

        SaveChanges();
    }

    public void MockMissingFunctions()
    {
        var connection = Database.GetDbConnection() as SqliteConnection;
        if (connection == null)
        {
            throw new ArgumentNullException("connection");
        }
        connection.CreateFunction("getdate", () => new DateTime(2020, 2, 2, 2, 2, 2, DateTimeKind.Utc));
    }

    protected override void OnConfiguring(DbContextOptionsBuilder optionsBuilder)
    {
        optionsBuilder.UseSqlite(new SqliteConnection("Filename=:memory:"));
    }
}

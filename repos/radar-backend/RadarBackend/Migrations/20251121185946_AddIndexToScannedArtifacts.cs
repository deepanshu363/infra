using Microsoft.EntityFrameworkCore.Migrations;
using RadarBackend.Libraries.impl;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class AddIndexToScannedArtifacts : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            var fileUtils = new FileUtils(null);
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.IX_ScannedArtifacts_BuildRecordId.sql"));
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.Sql("DROP INDEX IF EXISTS [dbo].[ScannedArtifacts].[IX_ScannedArtifacts_BuildRecordId]");
        }
    }
}

using Microsoft.EntityFrameworkCore.Migrations;
using RadarBackend.Libraries.impl;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class AddCompositeIndexOnBuildRecords : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            var fileUtils = new FileUtils(null);
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.IX_BuildRecords_BuildNumber_ComponentId.sql"));
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.Sql("DROP INDEX IF EXISTS [dbo].[BuildRecords].[IX_BuildRecords_BuildNumber_ComponentId]");
        }
    }
}

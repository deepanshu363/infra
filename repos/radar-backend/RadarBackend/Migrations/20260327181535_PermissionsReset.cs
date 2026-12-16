using Microsoft.EntityFrameworkCore.Migrations;
using RadarBackend.Libraries.impl;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class PermissionsReset : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            var fileUtils = new FileUtils(null);
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.PermissionsReset.GlobalProductWrite.sql"));
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.PermissionsReset.OrbitServiceAccounts.sql"));
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.PermissionsReset.ProductAdmin.sql"));
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.PermissionsReset.ProductWrite.sql"));
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.PermissionsReset.Root.sql"));
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            // There is no Down, only Zuul.
        }
    }
}

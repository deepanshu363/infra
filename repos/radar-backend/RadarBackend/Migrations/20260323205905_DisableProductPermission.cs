using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class DisableProductPermission : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.Sql("""
                INSERT INTO [dbo].[ProductGroupPermissions] ([ProductGroupId], [Permission], [GrantedBy], [GrantedOn])
                VALUES (1,'productcontroller/disable', 1, GETDATE());
            """);
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.Sql("""
                DELETE FROM [dbo].[ProductGroupPermissions]
                WHERE [Permission] = 'productcontroller/disable';
            """);
        }
    }
}

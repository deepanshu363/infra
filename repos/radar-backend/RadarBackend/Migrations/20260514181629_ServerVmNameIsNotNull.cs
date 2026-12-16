using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class ServerVmNameIsNotNull : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            // Drop all the servers without a vm name first
            migrationBuilder.Sql("DELETE FROM [ServerLogging] WHERE [Id] IN (SELECT [Id] FROM [Servers] WHERE [VMName] IS NULL);");
            migrationBuilder.Sql("DELETE FROM [Servers] WHERE [VMName] IS NULL;");
            migrationBuilder.AlterColumn<string>(
                name: "VmName",
                table: "Servers",
                type: "nvarchar(100)",
                maxLength: 100,
                nullable: false,
                defaultValue: "",
                oldClrType: typeof(string),
                oldType: "nvarchar(100)",
                oldMaxLength: 100,
                oldNullable: true);
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.AlterColumn<string>(
                name: "VmName",
                table: "Servers",
                type: "nvarchar(100)",
                maxLength: 100,
                nullable: true,
                oldClrType: typeof(string),
                oldType: "nvarchar(100)",
                oldMaxLength: 100);
        }
    }
}

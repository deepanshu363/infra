using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class AddComponentFilesToExclude : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.CreateTable(
                name: "ComponentConfigWhitelistingExclusions",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ComponentConfigId = table.Column<int>(type: "int", nullable: false),
                    Value = table.Column<string>(type: "nvarchar(max)", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ComponentConfigWhitelistingExclusions", x => x.Id);
                    table.ForeignKey(
                        name: "FK_ComponentConfigWhitelistingExclusions_ComponentConfig_ComponentConfigId",
                        column: x => x.ComponentConfigId,
                        principalTable: "ComponentConfig",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Cascade);
                });

            migrationBuilder.CreateIndex(
                name: "IX_ComponentConfigWhitelistingExclusions_ComponentConfigId",
                table: "ComponentConfigWhitelistingExclusions",
                column: "ComponentConfigId");
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropTable(
                name: "ComponentConfigWhitelistingExclusions");
        }
    }
}

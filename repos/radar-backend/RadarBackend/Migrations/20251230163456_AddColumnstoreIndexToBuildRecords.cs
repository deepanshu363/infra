using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class AddColumnstoreIndexToBuildRecords : Migration
    {
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.CreateIndex(
                "IDX_COLUMNSTORE_BuildRecords_All",
                "BuildRecords",
                new[] {
                    "BuildRecordID",
                    "ComponentID",
                    "BuildNumber",
                    "PackageNumber",
                    "BuildMilestone",
                    "Branch",
                    "BuildResult",
                    "OpenProjectDefects",
                    "CreatedOn",
                    "Type",
                    "BuildSystemJobName"
                }
            ).Annotation("SqlServer:ColumnstoreIndex", true);
        }

        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropIndex("IDX_COLUMNSTORE_BuildRecords_All", "BuildRecords");
        }
    }
}

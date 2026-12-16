using Microsoft.EntityFrameworkCore.Migrations;
using RadarBackend.Libraries.impl;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class AddLegacyViewsAndSprocs : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            var fileUtils = new FileUtils(null);
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.MoveComponentToAnotherProduct.sql"));
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.V_BuildMilestonesWithComponentIdInfo.sql"));
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.V_BuildRecordWithComponentAndMilestoneInfo.sql"));
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.V_HighLevelBuildReportsForComponent.sql"));
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.V_UniqueDockerLabels.sql"));
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.V_UniqueProductDockerLabels.sql"));
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.Idx_Labels_1.sql"));
            migrationBuilder.Sql(fileUtils.ReadResource("RadarBackend.Sql.Idx_Labels_2.sql"));
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.Sql("DROP PROCEDURE IF EXISTS MoveComponentToAnotherProduct");
            migrationBuilder.Sql("DROP VIEW IF EXISTS V_BuildMilestonesWithComponentIdInfo");
            migrationBuilder.Sql("DROP VIEW IF EXISTS V_BuildRecordWithComponentAndMilestoneInfo");
            migrationBuilder.Sql("DROP VIEW IF EXISTS V_HighLevelBuildReportsForComponent");
            migrationBuilder.Sql("DROP VIEW IF EXISTS V_UniqueDockerLabels");
            migrationBuilder.Sql("DROP VIEW IF EXISTS V_UniqueProductDockerLabels");
        }
    }
}

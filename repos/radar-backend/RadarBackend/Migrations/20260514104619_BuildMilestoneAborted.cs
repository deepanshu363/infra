using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class BuildMilestoneAborted : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.Sql(@"
                INSERT INTO [dbo].[BuildMilestones]
                    ([BuildMilestoneName],[BuildMilestoneLevel],[PromotionState],[Searchable],[Active],[CanRepeatMilestoneLevel])
                VALUES
                    ('BUILD ABORTED',10,0,0,1,NULL)
            ");
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.Sql(@"
                DELETE FROM [dbo].[BuildMilestones] WHERE [BuildMilestoneName] = 'BUILD ABORTED'
            ");
        }
    }
}

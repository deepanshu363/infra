using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class UpdateGitTrellixCredDescriptionOnCredentialConfig : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.Sql(@"
                    UPDATE [dbo].[CredentialConfig]
                    SET Description = 'Trellix GitHub username and token'
                    WHERE Id = 'git_trellix_cred'
                ");
        }


        protected override void Down(MigrationBuilder migrationBuilder)
        {

        }
    }
}

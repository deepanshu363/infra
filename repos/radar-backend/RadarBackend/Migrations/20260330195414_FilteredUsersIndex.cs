using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class FilteredUsersIndex : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropIndex("IX_Users_BuildSystemLogin_Unique", "Users");
            migrationBuilder.DropIndex("IX_Users_Email_Unique", "Users");
            migrationBuilder.DropIndex("IX_Users_Username", "Users");
            migrationBuilder.DropIndex("IX_Users_Wwid", "Users");
            migrationBuilder.CreateIndex("IX_Users_BuildSystemLogin_Unique", "Users", "BuildSystemLogin", null, true, "[Active] = 1 AND [BuildSystemLogin] IS NOT NULL");
            migrationBuilder.CreateIndex("IX_Users_Email_Unique", "Users", "Email", null, true, "[Active] = 1 AND [Email] IS NOT NULL");
            migrationBuilder.CreateIndex("IX_Users_Username_Unique", "Users", "Username", null, true, "[Active] = 1");
            migrationBuilder.CreateIndex("IX_Users_Wwid_Unique", "Users", "Wwid", null, true, "[Active] = 1 AND [Wwid] IS NOT NULL");
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropIndex("IX_Users_BuildSystemLogin_Unique", "Users");
            migrationBuilder.DropIndex("IX_Users_Email_Unique", "Users");
            migrationBuilder.DropIndex("IX_Users_Username_Unique", "Users");
            migrationBuilder.DropIndex("IX_Users_Wwid_Unique", "Users");
            migrationBuilder.CreateIndex("IX_Users_BuildSystemLogin_Unique", "Users", "BuildSystemLogin", null, true);
            migrationBuilder.CreateIndex("IX_Users_Email_Unique", "Users", "Email", null, true);
            migrationBuilder.CreateIndex("IX_Users_Username", "Users", "Username", null, true);
            migrationBuilder.CreateIndex("IX_Users_Wwid", "Users", "Wwid", null, true);
        }
    }
}

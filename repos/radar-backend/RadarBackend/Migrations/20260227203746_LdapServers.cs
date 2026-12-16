using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class LdapServers : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.Sql("UPDATE [LDAPConfig] SET [Server] = 'ldap-vip.corp.entsec.com' WHERE [Server] LIKE '%.corp.entsec.com';");
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.Sql("UPDATE [LDAPConfig] SET [Server] = 'LVSCORPENTLDAPVIP.corp.entsec.com' WHERE [Server] LIKE '%.corp.entsec.com';");
        }
    }
}

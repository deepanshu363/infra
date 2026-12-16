using System;
using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class InitialCreate : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.CreateTable(
                name: "ArtifactoryInstance",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    Url = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    CredentialId = table.Column<string>(type: "nvarchar(35)", maxLength: 35, nullable: false),
                    Active = table.Column<bool>(type: "bit", nullable: false),
                    Domain = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    BuildUrlFormat = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ArtifactoryInstance", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "BuildConfigurationGroupsAuditLog",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    GroupId = table.Column<int>(type: "int", nullable: false),
                    Name = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedAt = table.Column<DateTime>(type: "datetime", nullable: false),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedAt = table.Column<DateTime>(type: "datetime", nullable: false),
                    Action = table.Column<string>(type: "nvarchar(6)", maxLength: 6, nullable: false),
                    DbUser = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false, defaultValueSql: "(original_login())"),
                    Timestamp = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildConfigurationGroupAuditLog_Id", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "BuildConfigurationGroupValueAuditLog",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    GroupValueId = table.Column<int>(type: "int", nullable: false),
                    GroupId = table.Column<int>(type: "int", nullable: false),
                    ValueId = table.Column<int>(type: "int", nullable: false),
                    Action = table.Column<string>(type: "nvarchar(6)", maxLength: 6, nullable: false),
                    DbUser = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false, defaultValueSql: "(original_login())"),
                    Timestamp = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildConfigurationGroupValueAuditLog_Id", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "BuildConfigurationValuesAuditLog",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ValueId = table.Column<int>(type: "int", nullable: false),
                    Key = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Value = table.Column<string>(type: "nvarchar(1000)", maxLength: 1000, nullable: true),
                    Description = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedAt = table.Column<DateTime>(type: "datetime", nullable: false),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedAt = table.Column<DateTime>(type: "datetime", nullable: false),
                    Action = table.Column<string>(type: "nvarchar(6)", maxLength: 6, nullable: false),
                    DbUser = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false, defaultValueSql: "(original_login())"),
                    Timestamp = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildConfigurationValueAuditLog_Id", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "BuildMilestones",
                columns: table => new
                {
                    BuildMilestoneId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildMilestoneName = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    BuildMilestoneLevel = table.Column<int>(type: "int", nullable: false),
                    PromotionState = table.Column<int>(type: "int", nullable: false),
                    Searchable = table.Column<int>(type: "int", nullable: false),
                    Active = table.Column<int>(type: "int", nullable: false),
                    CanRepeatMilestoneLevel = table.Column<int>(type: "int", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildMilestones", x => x.BuildMilestoneId);
                });

            migrationBuilder.CreateTable(
                name: "CodeCoverageTools",
                columns: table => new
                {
                    CodeCoverageToolId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    CodeCoverageToolName = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    isActive = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_CodeCoverageTools", x => x.CodeCoverageToolId);
                });

            migrationBuilder.CreateTable(
                name: "CredentialConfig",
                columns: table => new
                {
                    Id = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false),
                    Type = table.Column<string>(type: "varchar(50)", unicode: false, maxLength: 50, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    Access = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    Optional = table.Column<bool>(type: "bit", nullable: false),
                    Active = table.Column<bool>(type: "bit", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_CredentialConfig", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "DockerImagesAuditLog",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    DockerImagesId = table.Column<int>(type: "int", nullable: false),
                    ProductId = table.Column<int>(type: "int", nullable: true),
                    Image = table.Column<string>(type: "nvarchar(200)", maxLength: 200, nullable: false),
                    Node = table.Column<int>(type: "int", nullable: false),
                    Is64Bit = table.Column<bool>(type: "bit", nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: false),
                    Action = table.Column<string>(type: "nvarchar(6)", maxLength: 6, nullable: false),
                    DbUser = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false, defaultValueSql: "(original_login())"),
                    Timestamp = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_DockerImagesAutditLog_Id", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "DockerNodes",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Key = table.Column<string>(type: "varchar(10)", unicode: false, maxLength: 10, nullable: false),
                    Name = table.Column<string>(type: "varchar(100)", unicode: false, maxLength: 100, nullable: false),
                    Description = table.Column<string>(type: "varchar(max)", unicode: false, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_DockerNodes", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "DockerNodesAuditLog",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    DockerNodesId = table.Column<int>(type: "int", nullable: false),
                    Key = table.Column<string>(type: "varchar(10)", unicode: false, maxLength: 10, nullable: false),
                    Name = table.Column<string>(type: "varchar(100)", unicode: false, maxLength: 100, nullable: false),
                    Description = table.Column<string>(type: "varchar(max)", unicode: false, nullable: false),
                    Action = table.Column<string>(type: "nvarchar(6)", maxLength: 6, nullable: false),
                    DbUser = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false, defaultValueSql: "(original_login())"),
                    Timestamp = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_DockerNodesAutditLog_Id", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "Domain",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nchar(50)", fixedLength: true, maxLength: 50, nullable: false),
                    Description = table.Column<string>(type: "nchar(150)", fixedLength: true, maxLength: 150, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Domain_Id", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "GithubInstance",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(10)", maxLength: 10, nullable: false),
                    Domain = table.Column<string>(type: "nvarchar(40)", maxLength: 40, nullable: false),
                    SshCredentialId = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    TokenCredentialId = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: false),
                    Username = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: false),
                    Token = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Proxy = table.Column<string>(type: "varchar(100)", unicode: false, maxLength: 100, nullable: false, defaultValue: ""),
                    API = table.Column<string>(type: "nvarchar(60)", maxLength: 60, nullable: false),
                    Active = table.Column<bool>(type: "bit", nullable: false),
                    CloneUrl = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    PollingIntervalMinutes = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_GithubInstance", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "JenkinsScripts",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Script = table.Column<string>(type: "nvarchar(max)", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_JenkinsScripts", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "JobTriggerParameterConfig",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false),
                    Type = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    ColumnName = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_JobTriggerParameterConfig", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "LDAPConfig",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(10)", maxLength: 10, nullable: false),
                    Server = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    Port = table.Column<int>(type: "int", nullable: false),
                    Username = table.Column<string>(type: "nvarchar(70)", maxLength: 70, nullable: false),
                    Userstore = table.Column<string>(type: "nvarchar(60)", maxLength: 60, nullable: false),
                    Filter = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Priority = table.Column<int>(type: "int", nullable: false),
                    SSL = table.Column<byte>(type: "tinyint", nullable: false),
                    Active = table.Column<byte>(type: "tinyint", nullable: false),
                    Credential = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_LDAPConfig", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "ServerStatus",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Status = table.Column<string>(type: "nvarchar(45)", maxLength: 45, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ServerStatus_Id", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "Users",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Username = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Email = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: true),
                    Password = table.Column<string>(type: "nvarchar(150)", maxLength: 150, nullable: true),
                    Salt = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: true),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    LastLogin = table.Column<DateTime>(type: "datetime", nullable: true),
                    WWID = table.Column<string>(type: "nvarchar(8)", maxLength: 8, nullable: true),
                    BuildSystemLogin = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: true),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    CostCenter = table.Column<string>(type: "nvarchar(256)", maxLength: 256, nullable: true),
                    BusinessUnit = table.Column<string>(type: "nvarchar(256)", maxLength: 256, nullable: true),
                    BusinessGroup = table.Column<string>(type: "nvarchar(256)", maxLength: 256, nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Users_Id", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "WhitelistingStatus",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    PromotionState = table.Column<int>(type: "int", nullable: false),
                    NextMaxPromotionState = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_WhitelistingStatus", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "Enumerate",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    DomainId = table.Column<int>(type: "int", nullable: false),
                    Key = table.Column<string>(type: "nchar(50)", fixedLength: true, maxLength: 50, nullable: false),
                    Text = table.Column<string>(type: "nchar(80)", fixedLength: true, maxLength: 80, nullable: false),
                    Description = table.Column<string>(type: "nchar(150)", fixedLength: true, maxLength: 150, nullable: false),
                    PromotionState = table.Column<int>(type: "int", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Enumerate_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_Enumerate_DomainId",
                        column: x => x.DomainId,
                        principalTable: "Domain",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "SourceCode",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    GithubInstanceId = table.Column<int>(type: "int", nullable: false),
                    ScmPath = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    ScmCommit = table.Column<string>(type: "nvarchar(80)", maxLength: 80, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_SourceCode_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_SourceCode_GithubInstanceId",
                        column: x => x.GithubInstanceId,
                        principalTable: "GithubInstance",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "LDAPPropertiesMapping",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: false),
                    Property = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: false),
                    LDAPConfigId = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_LDAPPropertiesMapping", x => x.Id);
                    table.ForeignKey(
                        name: "FK_LDAPConfig",
                        column: x => x.LDAPConfigId,
                        principalTable: "LDAPConfig",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "BuildConfigurationGroups",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedAt = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedAt = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildConfigurationGroup_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_BuildConfigurationGroup_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildConfigurationGroup_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "BuildConfigurationValues",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Key = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Value = table.Column<string>(type: "nvarchar(1000)", maxLength: 1000, nullable: true),
                    Description = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedAt = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedAt = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildConfigurationValue_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_BuildConfigurationValue_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildConfigurationValue_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "BuildSystems",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedAt = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getutcdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedAt = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getutcdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildSystem_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_BuildSystem_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildSystem_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "Certificate",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: false),
                    PublicCert = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    KeyContainer = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    Hash = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    DescriptionUrl = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    ExpirationDate = table.Column<DateOnly>(type: "date", nullable: false),
                    SelfSigned = table.Column<bool>(type: "bit", nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Certificate_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_Certificate_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_Certificate_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "Groups",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    IsRestricted = table.Column<bool>(type: "bit", nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false),
                    UpdatedBy = table.Column<int>(type: "int", nullable: true),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Group", x => x.Id);
                    table.ForeignKey(
                        name: "FK_Groups_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_Groups_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "MilestoneActionConfig",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    ClassInfo = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    MinPromotionState = table.Column<int>(type: "int", nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_MilestoneActionConfig_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_MilestoneActionConfig_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_MilestoneActionConfig_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "Notification",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    Subject = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    TemplateName = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getutcdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getutcdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Notification_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_Notification_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_Notification_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "ProductGroups",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    IsRestricted = table.Column<bool>(type: "bit", nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false),
                    UpdatedBy = table.Column<int>(type: "int", nullable: true),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ProductGroups", x => x.Id);
                    table.ForeignKey(
                        name: "FK_ProductGroups_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_ProductGroups_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "Products",
                columns: table => new
                {
                    ProductID = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ProductLongName = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    ProductShortName = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    Active = table.Column<int>(type: "int", nullable: true),
                    CreatedBy = table.Column<int>(type: "int", nullable: true),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    UpdatedBy = table.Column<int>(type: "int", nullable: true),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    excludeFromStats = table.Column<bool>(type: "bit", nullable: false),
                    MaxVMSize = table.Column<string>(type: "nvarchar(6)", maxLength: 6, nullable: false, defaultValue: "small"),
                    S3PromotionState = table.Column<int>(type: "int", nullable: true),
                    ServiceAccountId = table.Column<int>(type: "int", nullable: true),
                    CanKeepNodeOnFailure = table.Column<bool>(type: "bit", nullable: false),
                    CostCenter = table.Column<string>(type: "nvarchar(256)", maxLength: 256, nullable: true),
                    BusinessUnit = table.Column<string>(type: "nvarchar(256)", maxLength: 256, nullable: true),
                    BusinessGroup = table.Column<string>(type: "nvarchar(256)", maxLength: 256, nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Products", x => x.ProductID);
                    table.ForeignKey(
                        name: "FK_Products_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_Products_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_ServiceAccount_User",
                        column: x => x.ServiceAccountId,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "SigningService",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    Url = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    IsCloud = table.Column<bool>(type: "bit", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_SigningService_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_SigningService_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_SigningService_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "BuildConfigurationGroupValue",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Group = table.Column<int>(type: "int", nullable: false),
                    Value = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildConfigurationGroupValue_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_BuildConfigurationGroupValue_Group",
                        column: x => x.Group,
                        principalTable: "BuildConfigurationGroups",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildConfigurationGroupValue_Value",
                        column: x => x.Value,
                        principalTable: "BuildConfigurationValues",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "BuildSystemsMappings",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Value = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    ProductName = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    ComponentName = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: true),
                    BuildSystemID = table.Column<int>(type: "int", nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedAt = table.Column<DateOnly>(type: "date", nullable: false, defaultValueSql: "(getutcdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedAt = table.Column<DateOnly>(type: "date", nullable: false, defaultValueSql: "(getutcdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildSystemMapping_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_BuildSystemMapping_BuildSystemId",
                        column: x => x.BuildSystemID,
                        principalTable: "BuildSystems",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildSystemMapping_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildSystemMapping_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "GroupPermissions",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    GroupId = table.Column<int>(type: "int", nullable: false),
                    Permission = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    GrantedBy = table.Column<int>(type: "int", nullable: false),
                    GrantedOn = table.Column<DateTime>(type: "datetime", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_GroupPermission", x => x.Id);
                    table.ForeignKey(
                        name: "FK_GroupPermission_Group",
                        column: x => x.GroupId,
                        principalTable: "Groups",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_GroupPermissions_GrantedBy",
                        column: x => x.GrantedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "GroupUsers",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    GroupId = table.Column<int>(type: "int", nullable: false),
                    UserId = table.Column<int>(type: "int", nullable: false),
                    GrantedBy = table.Column<int>(type: "int", nullable: false),
                    GrantedOn = table.Column<DateTime>(type: "datetime", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_GroupUser", x => x.Id);
                    table.ForeignKey(
                        name: "FK_GroupUser_Group",
                        column: x => x.GroupId,
                        principalTable: "Groups",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_GroupUser_Users",
                        column: x => x.UserId,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_GroupUser_Users1",
                        column: x => x.GrantedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "ProductGroupPermissions",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ProductGroupId = table.Column<int>(type: "int", nullable: false),
                    Permission = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    GrantedBy = table.Column<int>(type: "int", nullable: false),
                    GrantedOn = table.Column<DateTime>(type: "datetime", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ProductGroupPermissions", x => x.Id);
                    table.ForeignKey(
                        name: "FK_ProductGroupPermissions_GrantedBy",
                        column: x => x.GrantedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_ProductGroupPermissions_ProductGroups",
                        column: x => x.ProductGroupId,
                        principalTable: "ProductGroups",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "ComponentConfig",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ShortName = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false),
                    LongName = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false),
                    ProductId = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    CreatedBy = table.Column<int>(type: "int", nullable: true),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    UpdatedBy = table.Column<int>(type: "int", nullable: true),
                    Active = table.Column<bool>(type: "bit", nullable: false),
                    WhitelistingPromotionState = table.Column<int>(type: "int", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ComponentConfig", x => x.Id);
                    table.ForeignKey(
                        name: "FK_ComponentConfig_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_ComponentConfig_ProductID",
                        column: x => x.ProductId,
                        principalTable: "Products",
                        principalColumn: "ProductID");
                    table.ForeignKey(
                        name: "FK_ComponentConfig_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "DockerImages",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ProductId = table.Column<int>(type: "int", nullable: true),
                    Image = table.Column<string>(type: "nvarchar(200)", maxLength: 200, nullable: false),
                    Node = table.Column<int>(type: "int", nullable: false),
                    Is64Bit = table.Column<bool>(type: "bit", nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_DockerImages", x => x.Id);
                    table.ForeignKey(
                        name: "FK_DockerImages_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_DockerImages_DockerNodes",
                        column: x => x.Node,
                        principalTable: "DockerNodes",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_DockerImages_Products",
                        column: x => x.ProductId,
                        principalTable: "Products",
                        principalColumn: "ProductID");
                    table.ForeignKey(
                        name: "FK_DockerImages_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "ProductGroupUsers",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ProductId = table.Column<int>(type: "int", nullable: false),
                    UserId = table.Column<int>(type: "int", nullable: false),
                    ProductGroupId = table.Column<int>(type: "int", nullable: false),
                    GrantedBy = table.Column<int>(type: "int", nullable: false),
                    GrantedOn = table.Column<DateTime>(type: "datetime", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ProductUser", x => x.Id);
                    table.ForeignKey(
                        name: "FK_ProductGroupUser_Product",
                        column: x => x.ProductId,
                        principalTable: "Products",
                        principalColumn: "ProductID");
                    table.ForeignKey(
                        name: "FK_ProductUser_Group",
                        column: x => x.ProductGroupId,
                        principalTable: "ProductGroups",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_ProductUser_Users",
                        column: x => x.UserId,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_ProductUser_Users1",
                        column: x => x.GrantedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "Servers",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Ip = table.Column<string>(type: "nvarchar(45)", maxLength: 45, nullable: true),
                    VmName = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: true),
                    VmSize = table.Column<string>(type: "nvarchar(6)", maxLength: 6, nullable: false),
                    ServerImageType = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: true),
                    ServerImageVersion = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    Status = table.Column<int>(type: "int", nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: true),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: true),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    Active = table.Column<bool>(type: "bit", nullable: false),
                    Token = table.Column<string>(type: "varchar(40)", unicode: false, maxLength: 40, nullable: true),
                    ProductId = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Servers_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_Servers_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_Servers_Product",
                        column: x => x.ProductId,
                        principalTable: "Products",
                        principalColumn: "ProductID");
                    table.ForeignKey(
                        name: "FK_Servers_Status",
                        column: x => x.Status,
                        principalTable: "ServerStatus",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_Servers_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "Subscription",
                columns: table => new
                {
                    NotificationId = table.Column<int>(type: "int", nullable: false),
                    ProductId = table.Column<int>(type: "int", nullable: false),
                    Email = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getutcdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getutcdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Subscription_Id", x => new { x.NotificationId, x.ProductId });
                    table.ForeignKey(
                        name: "FK_Subscription_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_Subscription_NotificationId",
                        column: x => x.NotificationId,
                        principalTable: "Notification",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_Subscription_ProductId",
                        column: x => x.ProductId,
                        principalTable: "Products",
                        principalColumn: "ProductID");
                    table.ForeignKey(
                        name: "FK_Subscription_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "SigningType",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    HostedOn = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    FileDifference = table.Column<bool>(type: "bit", nullable: false),
                    SigningServiceId = table.Column<int>(type: "int", nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_SigningType_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_SigningType_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_SigningType_SigningService",
                        column: x => x.SigningServiceId,
                        principalTable: "SigningService",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_SigningType_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "BuildSystemJob",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false),
                    Type = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    ComponentConfigId = table.Column<int>(type: "int", nullable: true),
                    ScmProvider = table.Column<string>(type: "nvarchar(6)", maxLength: 6, nullable: true),
                    ScmIncludes = table.Column<string>(type: "nvarchar(512)", maxLength: 512, nullable: true),
                    ScmScriptPath = table.Column<string>(type: "nvarchar(1024)", maxLength: 1024, nullable: true),
                    ScmExcludes = table.Column<string>(type: "nvarchar(512)", maxLength: 512, nullable: true),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    CreatedBy = table.Column<int>(type: "int", nullable: true),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    UpdatedBy = table.Column<int>(type: "int", nullable: true),
                    Active = table.Column<int>(type: "int", nullable: true),
                    BuildForkTrust = table.Column<string>(type: "nvarchar(12)", maxLength: 12, nullable: true),
                    BuildOriginPRHead = table.Column<bool>(type: "bit", nullable: false),
                    BuildOriginPRMerge = table.Column<bool>(type: "bit", nullable: false),
                    BuildForkPRHead = table.Column<bool>(type: "bit", nullable: false),
                    BuildForkPRMerge = table.Column<bool>(type: "bit", nullable: false),
                    RepoName = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    RepoOwner = table.Column<string>(type: "nvarchar(40)", maxLength: 40, nullable: false),
                    RemoteAuthToken = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: true),
                    NoScmTriggerBranch = table.Column<string>(type: "nvarchar(1024)", maxLength: 1024, nullable: true),
                    GithubInstanceId = table.Column<int>(type: "int", nullable: false),
                    ScmDiscovery = table.Column<string>(type: "varchar(8)", unicode: false, maxLength: 8, nullable: false),
                    BranchBuildStrategy = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildSystemJob", x => x.Id);
                    table.ForeignKey(
                        name: "FK_BuildSystemJob_ComponentConfigId",
                        column: x => x.ComponentConfigId,
                        principalTable: "ComponentConfig",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildSystemJob_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildSystemJob_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_Job_GithubInstanceId",
                        column: x => x.GithubInstanceId,
                        principalTable: "GithubInstance",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "Components",
                columns: table => new
                {
                    ComponentID = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ComponentVersion = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    ProductID = table.Column<int>(type: "int", nullable: false),
                    Active = table.Column<int>(type: "int", nullable: true),
                    CreatedBy = table.Column<int>(type: "int", nullable: true),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    UpdatedBy = table.Column<int>(type: "int", nullable: true),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    ComponentConfigId = table.Column<int>(type: "int", nullable: false),
                    NextBuildNumber = table.Column<int>(type: "int", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Components", x => x.ComponentID);
                    table.ForeignKey(
                        name: "FK_Components_ComponentConfigId",
                        column: x => x.ComponentConfigId,
                        principalTable: "ComponentConfig",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_Components_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_Components_Products",
                        column: x => x.ProductID,
                        principalTable: "Products",
                        principalColumn: "ProductID");
                    table.ForeignKey(
                        name: "FK_Components_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "DockerLabels",
                columns: table => new
                {
                    DockerImageId = table.Column<int>(type: "int", nullable: false),
                    Label = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_DockerLabels_1", x => new { x.DockerImageId, x.Label });
                    table.ForeignKey(
                        name: "FK_DockerLabels_DockerImages",
                        column: x => x.DockerImageId,
                        principalTable: "DockerImages",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "JenkinsScriptRecords",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ServerId = table.Column<int>(type: "int", nullable: false),
                    ScriptId = table.Column<int>(type: "int", nullable: false),
                    Time = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_JenkinsScriptRecords", x => x.Id);
                    table.ForeignKey(
                        name: "FK_JenkinsScriptRecords_Server",
                        column: x => x.ServerId,
                        principalTable: "Servers",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Cascade);
                    table.ForeignKey(
                        name: "FK_JenkinsScripts",
                        column: x => x.ScriptId,
                        principalTable: "JenkinsScripts",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "ServerIpConfig",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ServerId = table.Column<int>(type: "int", nullable: true),
                    Ip = table.Column<string>(type: "nvarchar(45)", maxLength: 45, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ServerIpConfig_Id", x => x.Id);
                    table.ForeignKey(
                        name: "fk_serverIpConfig_server",
                        column: x => x.ServerId,
                        principalTable: "Servers",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "ServerLogging",
                columns: table => new
                {
                    ServerLogId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Id = table.Column<int>(type: "int", nullable: false),
                    Message = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    Operation = table.Column<string>(type: "nvarchar(45)", maxLength: 45, nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    Type = table.Column<string>(type: "nvarchar(5)", maxLength: 5, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ServerLogging_Id", x => x.ServerLogId);
                    table.ForeignKey(
                        name: "FK_ServerLoggings_Server",
                        column: x => x.Id,
                        principalTable: "Servers",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Cascade);
                });

            migrationBuilder.CreateTable(
                name: "SigningTypeConfig",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: false),
                    CustomCert = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: false),
                    SigningTypeId = table.Column<int>(type: "int", nullable: false),
                    CertificateId = table.Column<int>(type: "int", nullable: false),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    UpdatedBy = table.Column<int>(type: "int", nullable: false),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_SigningTypeConfig_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_SignConfig_Cert",
                        column: x => x.CertificateId,
                        principalTable: "Certificate",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_SignConfig_Type",
                        column: x => x.SigningTypeId,
                        principalTable: "SigningType",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_SigningTypeConfig_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_SigningTypeConfig_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "BuildRecords",
                columns: table => new
                {
                    BuildRecordID = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ProductID = table.Column<int>(type: "int", nullable: false),
                    ComponentID = table.Column<int>(type: "int", nullable: false),
                    BuildNumber = table.Column<int>(type: "int", nullable: false),
                    BuildMilestone = table.Column<int>(type: "int", nullable: false),
                    Branch = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true),
                    TimeStamp = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    BuildURL = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    BuildResult = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true),
                    BuildComment = table.Column<string>(type: "nvarchar(max)", nullable: true),
                    OpenProjectDefects = table.Column<int>(type: "int", nullable: true),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false),
                    KickOffComment = table.Column<string>(type: "nchar(250)", fixedLength: true, maxLength: 250, nullable: true),
                    UserInfo = table.Column<string>(type: "nchar(50)", fixedLength: true, maxLength: 50, nullable: true),
                    RetainPermanently = table.Column<int>(type: "int", nullable: true),
                    BugTrackingProjectName = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true),
                    BugTrackingProjectVersion = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true),
                    BugTrackingComponents = table.Column<string>(type: "nvarchar(1500)", maxLength: 1500, nullable: true),
                    CleanUpComplete = table.Column<int>(type: "int", nullable: true),
                    Type = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: true),
                    PackageNumber = table.Column<int>(type: "int", nullable: true),
                    PackageType = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true),
                    BuildSystemNumber = table.Column<int>(type: "int", nullable: true),
                    BuildSystemJobName = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: true),
                    WhitelistingStatus = table.Column<int>(type: "int", nullable: true),
                    CreatedBy = table.Column<int>(type: "int", nullable: true),
                    GUID = table.Column<string>(type: "nvarchar(36)", maxLength: 36, nullable: true),
                    S3Copied = table.Column<byte>(type: "tinyint", nullable: false),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    UpdatedBy = table.Column<int>(type: "int", nullable: true),
                    AvScanDatVersion = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    AvScanStatus = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: true),
                    AvScanJobId = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: true),
                    AvScanError = table.Column<string>(type: "nvarchar(max)", nullable: true),
                    ScannedOn = table.Column<DateTime>(type: "datetime", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Build", x => x.BuildRecordID);
                    table.ForeignKey(
                        name: "FK_BuildRecord_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildRecords_ComponentID",
                        column: x => x.ComponentID,
                        principalTable: "Components",
                        principalColumn: "ComponentID");
                    table.ForeignKey(
                        name: "FK_BuildRecords_ProductID",
                        column: x => x.ProductID,
                        principalTable: "Products",
                        principalColumn: "ProductID");
                    table.ForeignKey(
                        name: "FK_BuildRecords_Users",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildRecords_WhitelistingStatus",
                        column: x => x.WhitelistingStatus,
                        principalTable: "WhitelistingStatus",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildResults_BuildMilestones",
                        column: x => x.BuildMilestone,
                        principalTable: "BuildMilestones",
                        principalColumn: "BuildMilestoneId");
                });

            migrationBuilder.CreateTable(
                name: "JobTriggerConfig",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    BuildMilestoneId = table.Column<int>(type: "int", nullable: false),
                    ComponentId = table.Column<int>(type: "int", nullable: true),
                    BuildSystemJobId = table.Column<int>(type: "int", nullable: false),
                    Branch = table.Column<string>(type: "nvarchar(512)", maxLength: 512, nullable: true),
                    ComponentConfigId = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_JobTriggerConfig", x => x.Id);
                    table.ForeignKey(
                        name: "FK_JobTriggerConfig_BuildMilestone",
                        column: x => x.BuildMilestoneId,
                        principalTable: "BuildMilestones",
                        principalColumn: "BuildMilestoneId");
                    table.ForeignKey(
                        name: "FK_JobTriggerConfig_BuildSystemJob",
                        column: x => x.BuildSystemJobId,
                        principalTable: "BuildSystemJob",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_JobTriggerConfig_Component",
                        column: x => x.ComponentId,
                        principalTable: "Components",
                        principalColumn: "ComponentID");
                    table.ForeignKey(
                        name: "FK_JobTriggerConfig_ComponentConfig",
                        column: x => x.ComponentConfigId,
                        principalTable: "ComponentConfig",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "BOM",
                columns: table => new
                {
                    BomId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    BomType = table.Column<string>(type: "nvarchar(200)", maxLength: 200, nullable: false),
                    BuildSystem = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    BuildSystemVersion = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    AntiVirusDatVer = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    BomLocked = table.Column<int>(type: "int", nullable: true),
                    EcmMockMasterRecordId = table.Column<int>(type: "int", nullable: true),
                    OriginalIdentifier = table.Column<int>(type: "int", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BOM", x => x.BomId);
                    table.ForeignKey(
                        name: "FK_BOM_BuildRecordId",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "BuildArtifactArtifactory",
                columns: table => new
                {
                    BuildRecordID = table.Column<int>(type: "int", nullable: false),
                    ArtifactoryURL = table.Column<string>(type: "nvarchar(max)", nullable: true),
                    ArtifactoryBuildURL = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    ArtifactsRoot = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getutcdate())"),
                    CreatedBy = table.Column<int>(type: "int", nullable: false),
                    ArtifactoryInstanceId = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildArtifactArtifactory_BuildRecordId", x => x.BuildRecordID);
                    table.ForeignKey(
                        name: "FK_BuildArtifactArtifactory_ArtifactoryId",
                        column: x => x.ArtifactoryInstanceId,
                        principalTable: "ArtifactoryInstance",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildArtifactArtifactory_BuildRecordId",
                        column: x => x.BuildRecordID,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                    table.ForeignKey(
                        name: "FK_BuildArtifactArtifactory_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "BuildArtifactFileshare",
                columns: table => new
                {
                    BuildRecordID = table.Column<int>(type: "int", nullable: false),
                    Server = table.Column<string>(type: "nvarchar(250)", maxLength: 250, nullable: false),
                    RelativePath = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getutcdate())"),
                    CreatedBy = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildArtifactFileshare_BuildRecordId", x => x.BuildRecordID);
                    table.ForeignKey(
                        name: "FK_BuildArtifactFileshare_BuildRecordId",
                        column: x => x.BuildRecordID,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                    table.ForeignKey(
                        name: "FK_BuildArtifactFileshare_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "BuildLog",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    Type = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false, defaultValue: "Default"),
                    Level = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Stage = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false),
                    Message = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    Service = table.Column<string>(type: "nvarchar(200)", maxLength: 200, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildLog_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_BuildLog_BuildRecordId",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "BuildMilestonesRecord",
                columns: table => new
                {
                    BuildMilestonesRecordId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    PreviousBuildMilestoneId = table.Column<int>(type: "int", nullable: false),
                    NewBuildMilestoneId = table.Column<int>(type: "int", nullable: false),
                    Username = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Comment = table.Column<string>(type: "nvarchar(max)", nullable: true),
                    Timestamp = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildMilestonesRecord", x => x.BuildMilestonesRecordId);
                    table.ForeignKey(
                        name: "FK_BuildMilestonesRecord_BuildMilestones",
                        column: x => x.PreviousBuildMilestoneId,
                        principalTable: "BuildMilestones",
                        principalColumn: "BuildMilestoneId");
                    table.ForeignKey(
                        name: "FK_BuildMilestonesRecord_BuildMilestones1",
                        column: x => x.NewBuildMilestoneId,
                        principalTable: "BuildMilestones",
                        principalColumn: "BuildMilestoneId");
                    table.ForeignKey(
                        name: "FK_BuildMilestonesRecord_BuildRecords",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "BuildNode",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Name = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    AntiVirusDatVer = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    AVScanStatus = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: true),
                    Seq = table.Column<int>(type: "int", nullable: true),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    CreatedBy = table.Column<int>(type: "int", nullable: true),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: true),
                    UpdatedBy = table.Column<int>(type: "int", nullable: true),
                    jobGuid = table.Column<string>(type: "nvarchar(36)", maxLength: 36, nullable: true),
                    NodeLabel = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    GuestNodeLabel = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    GuestImage = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildNode", x => x.Id);
                    table.ForeignKey(
                        name: "FK_BuildNode_BuildRecord",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                    table.ForeignKey(
                        name: "FK_BuildNode_CreatedBy",
                        column: x => x.CreatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildNode_UpdatedBy",
                        column: x => x.UpdatedBy,
                        principalTable: "Users",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "BuildParameters",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    Name = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    Value = table.Column<string>(type: "nvarchar(max)", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildParameter_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_BuildParameter_BuildRecordId",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "BuildSteps",
                columns: table => new
                {
                    BuildStepId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    StepName = table.Column<string>(type: "varchar(500)", unicode: false, maxLength: 500, nullable: false),
                    StepResult = table.Column<string>(type: "varchar(500)", unicode: false, maxLength: 500, nullable: false),
                    TimeStamp = table.Column<DateTime>(type: "datetime", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildStep", x => x.BuildStepId);
                    table.ForeignKey(
                        name: "FK_BuildStep_Build",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "CodeCoverageResults",
                columns: table => new
                {
                    CodeCoverageResultId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    FunctionCoverage = table.Column<decimal>(type: "decimal(6,2)", nullable: false),
                    UncoveredFunctions = table.Column<int>(type: "int", nullable: false),
                    DecisionCoverage = table.Column<decimal>(type: "decimal(6,2)", nullable: false),
                    UncoveredDecision = table.Column<int>(type: "int", nullable: false),
                    CoverageType = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    CoverageToolId = table.Column<int>(type: "int", nullable: false),
                    CoverageToolVersion = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    URL = table.Column<string>(type: "nvarchar(1000)", maxLength: 1000, nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_CodeCoverageResults", x => x.CodeCoverageResultId);
                    table.ForeignKey(
                        name: "FK_CodeCoverageResults_CodeCoverageResults",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                    table.ForeignKey(
                        name: "FK_CodeCoverageResults_CodeCoverageTools",
                        column: x => x.CoverageToolId,
                        principalTable: "CodeCoverageTools",
                        principalColumn: "CodeCoverageToolId");
                });

            migrationBuilder.CreateTable(
                name: "CoverityResults",
                columns: table => new
                {
                    CoverityResultId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    FilesAnalyzed = table.Column<int>(type: "int", nullable: false),
                    TotalLOCAnalyzed = table.Column<int>(type: "int", nullable: false),
                    FunctionsAnalyzed = table.Column<int>(type: "int", nullable: false),
                    PathsAnalyzed = table.Column<int>(type: "int", nullable: false),
                    Duration = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    URL = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true),
                    NewDefectsFound = table.Column<int>(type: "int", nullable: false),
                    OutstandingDefects = table.Column<int>(type: "int", nullable: true),
                    BuildTarget = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_CoverityResults", x => x.CoverityResultId);
                    table.ForeignKey(
                        name: "FK_CoverityResults_BuildRecords",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "InterOpTestRecord",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    Platform = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Architecture = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    URL = table.Column<string>(type: "nvarchar(1000)", maxLength: 1000, nullable: false),
                    Result = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Type = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_InteropTestRecord_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_InterOpTestRecord_BuildRecordId",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "JiraDefects",
                columns: table => new
                {
                    JiraDefectId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    JiraKey = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    Title = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false),
                    Components = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true),
                    Priority = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    Status = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: true),
                    Link = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_JiraDefect_Id", x => x.JiraDefectId);
                    table.ForeignKey(
                        name: "FK_JiraDefect_BuildRecordId",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "ProtexResults",
                columns: table => new
                {
                    ID = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordID = table.Column<int>(type: "int", nullable: false),
                    FilesAnalyzed = table.Column<int>(type: "int", nullable: false),
                    FilesSkipped = table.Column<int>(type: "int", nullable: false),
                    ProjectID = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false),
                    PendingID = table.Column<int>(type: "int", nullable: false),
                    URL = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false),
                    NoDiscoveries = table.Column<int>(type: "int", nullable: false),
                    RepoScanned = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: false),
                    DiscoveredComponents = table.Column<int>(type: "int", nullable: false),
                    TotalComponents = table.Column<int>(type: "int", nullable: false),
                    TotalLicenses = table.Column<int>(type: "int", nullable: false),
                    PendingReview = table.Column<int>(type: "int", nullable: false),
                    LicenseViolations = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ProtextResult_Id", x => x.ID);
                    table.ForeignKey(
                        name: "FK_ProtextResult_BuildRecordId",
                        column: x => x.BuildRecordID,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "QwietAiScan",
                columns: table => new
                {
                    AppName = table.Column<string>(type: "nvarchar(250)", maxLength: 250, nullable: false),
                    Id = table.Column<int>(type: "int", nullable: false),
                    Branch = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: true),
                    Timestamp = table.Column<DateTime>(type: "datetime", nullable: false),
                    Location = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    SourceCodeId = table.Column<int>(type: "int", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_QwietAiScan", x => new { x.AppName, x.Id });
                    table.ForeignKey(
                        name: "FK_QwietAiScan_BuildRecordId",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                    table.ForeignKey(
                        name: "FK_QwietSAican_SourceCodeId",
                        column: x => x.SourceCodeId,
                        principalTable: "SourceCode",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "ScannedArtifacts",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    Path = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    Checksum = table.Column<string>(type: "char(64)", unicode: false, fixedLength: true, maxLength: 64, nullable: false),
                    CreatedOn = table.Column<DateTime>(type: "datetime", nullable: false),
                    UpdatedOn = table.Column<DateTime>(type: "datetime", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ScannedArtifacts", x => x.Id);
                    table.ForeignKey(
                        name: "FK_ScannedArtifacts_BuildRecords",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "TestRecords",
                columns: table => new
                {
                    TestRecordId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    TestType = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    Platform = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    Architecture = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    URL = table.Column<string>(type: "nvarchar(1000)", maxLength: 1000, nullable: true),
                    Result = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_TestData", x => x.TestRecordId);
                    table.ForeignKey(
                        name: "FK_TestData_BuildResults",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "VerDirResults",
                columns: table => new
                {
                    VerDirId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    BuildNumber = table.Column<int>(type: "int", nullable: false),
                    FileAnalyzed = table.Column<int>(type: "int", nullable: false),
                    FailureCount = table.Column<int>(type: "int", nullable: false),
                    Status = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_VerDir", x => x.VerDirId);
                    table.ForeignKey(
                        name: "FK_VerDir_VerDir",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "JobTriggerParameter",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    Key = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    JobTriggerConfigId = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_JobTriggerParameter", x => x.Id);
                    table.ForeignKey(
                        name: "FK_JobTriggerParameter_JobTriggerConfig",
                        column: x => x.JobTriggerConfigId,
                        principalTable: "JobTriggerConfig",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "ArtifactoryDependency",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BomId = table.Column<int>(type: "int", nullable: false),
                    Root = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    Timestamp = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())"),
                    ArtifactoryInstanceId = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ArtifactoryDependency_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_ArtifactoryDependency_ArtifactoryInstanceId",
                        column: x => x.ArtifactoryInstanceId,
                        principalTable: "ArtifactoryInstance",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_ArtifactoryDependency_BomId",
                        column: x => x.BomId,
                        principalTable: "BOM",
                        principalColumn: "BomId");
                });

            migrationBuilder.CreateTable(
                name: "CodeExports",
                columns: table => new
                {
                    CodeExportId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BomId = table.Column<int>(type: "int", nullable: true),
                    BomType = table.Column<string>(type: "nvarchar(200)", maxLength: 200, nullable: false),
                    ScmType = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    ScmVersion = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    ScmProtocol = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    ScmServer = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    Credential = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    TimeStamp = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getutcdate())"),
                    LfsRepository = table.Column<string>(type: "nvarchar(200)", maxLength: 200, nullable: true),
                    LfsArtifactoryInstance = table.Column<int>(type: "int", nullable: true),
                    SourceCodeId = table.Column<int>(type: "int", nullable: false),
                    ScmBranch = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_CodeExports", x => x.CodeExportId);
                    table.ForeignKey(
                        name: "FK_CodeExports_ArtifactoryInstance",
                        column: x => x.LfsArtifactoryInstance,
                        principalTable: "ArtifactoryInstance",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_CodeExports_BOM",
                        column: x => x.BomId,
                        principalTable: "BOM",
                        principalColumn: "BomId");
                    table.ForeignKey(
                        name: "FK_CodeExports_SourceCodeId",
                        column: x => x.SourceCodeId,
                        principalTable: "SourceCode",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "EcmDependencies",
                columns: table => new
                {
                    EcmDependencyId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BomId = table.Column<int>(type: "int", nullable: true),
                    BomType = table.Column<string>(type: "nvarchar(200)", maxLength: 200, nullable: false),
                    EcmMasterId = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    EcmProjectName = table.Column<string>(type: "nvarchar(200)", maxLength: 200, nullable: false),
                    EcmBuildNumber = table.Column<int>(type: "int", nullable: false),
                    EcmPackageNumber = table.Column<int>(type: "int", nullable: true),
                    EcmVersion = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    TimeStamp = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getutcdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_EcmDependencies", x => x.EcmDependencyId);
                    table.ForeignKey(
                        name: "FK_EcmDependencies_BOM",
                        column: x => x.BomId,
                        principalTable: "BOM",
                        principalColumn: "BomId");
                });

            migrationBuilder.CreateTable(
                name: "EcmMasterRecord",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BomId = table.Column<int>(type: "int", nullable: false),
                    EcmMockMasterRecordId = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_EcmMasterRecord_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_EcmMasterRecord_BomId",
                        column: x => x.BomId,
                        principalTable: "BOM",
                        principalColumn: "BomId");
                });

            migrationBuilder.CreateTable(
                name: "OrbitDependencies",
                columns: table => new
                {
                    OrbitDependencyId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BomId = table.Column<int>(type: "int", nullable: true),
                    BuildRecordId = table.Column<int>(type: "int", nullable: false),
                    BomType = table.Column<string>(type: "nvarchar(200)", maxLength: 200, nullable: false),
                    DependencyBuildRecordId = table.Column<int>(type: "int", nullable: false),
                    TimeStamp = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getutcdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_OrbitDependencies", x => x.OrbitDependencyId);
                    table.ForeignKey(
                        name: "FK_OrbitDependencies_BOM",
                        column: x => x.BomId,
                        principalTable: "BOM",
                        principalColumn: "BomId");
                    table.ForeignKey(
                        name: "FK_OrbitDependencies_BuildRecords",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                    table.ForeignKey(
                        name: "FK_OrbitDependencies_BuildRecords1",
                        column: x => x.DependencyBuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "SymbolTransaction",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BomId = table.Column<int>(type: "int", nullable: false),
                    TransactionId = table.Column<string>(type: "nvarchar(10)", maxLength: 10, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_SymbolTransaction_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_SymbolTransaction_BomId",
                        column: x => x.BomId,
                        principalTable: "BOM",
                        principalColumn: "BomId");
                });

            migrationBuilder.CreateTable(
                name: "BuildMilestonesAction",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    BuildMilestonesRecordId = table.Column<int>(type: "int", nullable: false),
                    BuildRecordId = table.Column<int>(type: "int", nullable: true),
                    Name = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    Type = table.Column<string>(type: "nvarchar(10)", maxLength: 10, nullable: false),
                    Message = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    Timestamp = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildMilestonesAction", x => x.Id);
                    table.ForeignKey(
                        name: "FK_BuildMilestonesAction_BuildMilestonesRecord",
                        column: x => x.BuildMilestonesRecordId,
                        principalTable: "BuildMilestonesRecord",
                        principalColumn: "BuildMilestonesRecordId",
                        onDelete: ReferentialAction.Cascade);
                    table.ForeignKey(
                        name: "FK_BuildMilestonesAction_BuildRecords",
                        column: x => x.BuildRecordId,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "BuildSigning",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    FileName = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    BuildRecordID = table.Column<int>(type: "int", nullable: false),
                    CertificateIdentity = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    Tool = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Status = table.Column<string>(type: "nvarchar(10)", maxLength: 10, nullable: false),
                    Message = table.Column<string>(type: "nvarchar(max)", nullable: true),
                    TimestampServer = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: true),
                    BuildNode = table.Column<int>(type: "int", nullable: false),
                    Timestamp = table.Column<DateTime>(type: "datetime", nullable: false, defaultValueSql: "(getdate())")
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_BuildSigning_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_BuildSigning_BuildNode",
                        column: x => x.BuildNode,
                        principalTable: "BuildNode",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_BuildSigning_BuildRecordId",
                        column: x => x.BuildRecordID,
                        principalTable: "BuildRecords",
                        principalColumn: "BuildRecordID");
                });

            migrationBuilder.CreateTable(
                name: "CoverityFailures",
                columns: table => new
                {
                    CoverityFailureId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    CoverityResultId = table.Column<int>(type: "int", nullable: false),
                    Cid = table.Column<int>(type: "int", nullable: false),
                    Severity = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    Classification = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    Impact = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    File = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    Category = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    Type = table.Column<string>(type: "nvarchar(1000)", maxLength: 1000, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_CoverityFailures", x => x.CoverityFailureId);
                    table.ForeignKey(
                        name: "FK_CoverityFailures_CoverityResults",
                        column: x => x.CoverityResultId,
                        principalTable: "CoverityResults",
                        principalColumn: "CoverityResultId");
                });

            migrationBuilder.CreateTable(
                name: "InterOpTestSuite",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    InterOpTestRecordId = table.Column<int>(type: "int", nullable: false),
                    Name = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    TotalNumberOfTests = table.Column<int>(type: "int", nullable: false),
                    Passed = table.Column<int>(type: "int", nullable: false),
                    Failed = table.Column<int>(type: "int", nullable: false),
                    Result = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_InteropTestSuite_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_InterOpTestSuite_TestRecord",
                        column: x => x.InterOpTestRecordId,
                        principalTable: "InterOpTestRecord",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "TestSuites",
                columns: table => new
                {
                    TestSuiteId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    TestRecordId = table.Column<int>(type: "int", nullable: false),
                    TestSuiteName = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    TotalNumberOfTests = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_TestSuites", x => x.TestSuiteId);
                    table.ForeignKey(
                        name: "FK_TestSuites_TestRecords",
                        column: x => x.TestRecordId,
                        principalTable: "TestRecords",
                        principalColumn: "TestRecordId");
                });

            migrationBuilder.CreateTable(
                name: "VerDirFailures",
                columns: table => new
                {
                    VerDirFailureId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    VerDirId = table.Column<int>(type: "int", nullable: false),
                    FilePath = table.Column<string>(type: "nvarchar(2000)", maxLength: 2000, nullable: false),
                    Error = table.Column<string>(type: "nvarchar(1000)", maxLength: 1000, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_VerDirFailure", x => x.VerDirFailureId);
                    table.ForeignKey(
                        name: "FK_VerDirFailure_VerDir",
                        column: x => x.VerDirId,
                        principalTable: "VerDirResults",
                        principalColumn: "VerDirId");
                });

            migrationBuilder.CreateTable(
                name: "JobTriggerParameterValue",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    JobTriggerParameterId = table.Column<int>(type: "int", nullable: false),
                    Seq = table.Column<int>(type: "int", nullable: false),
                    Value = table.Column<string>(type: "nvarchar(255)", maxLength: 255, nullable: true),
                    JobParameterConfigId = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_JobTriggerParameterValue", x => x.Id);
                    table.ForeignKey(
                        name: "FK_JobTriggerParameterValue_JobParameterConfig",
                        column: x => x.JobParameterConfigId,
                        principalTable: "JobTriggerParameterConfig",
                        principalColumn: "Id");
                    table.ForeignKey(
                        name: "FK_JobTriggerParameterValue_JobTriggerParameter",
                        column: x => x.JobTriggerParameterId,
                        principalTable: "JobTriggerParameter",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "ArtifactoryDependencyFile",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    ArtifactoryDependencyId = table.Column<int>(type: "int", nullable: false),
                    Name = table.Column<string>(type: "nvarchar(max)", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ArtifactoryDependencyFile_Id", x => x.Id);
                    table.ForeignKey(
                        name: "FK_ArtifactoryDependencyFile_ArtifactoryDependencyId",
                        column: x => x.ArtifactoryDependencyId,
                        principalTable: "ArtifactoryDependency",
                        principalColumn: "Id");
                });

            migrationBuilder.CreateTable(
                name: "TestCaseResults",
                columns: table => new
                {
                    TestResultId = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    TestSuiteId = table.Column<int>(type: "int", nullable: false),
                    Name = table.Column<string>(type: "nvarchar(1000)", maxLength: 1000, nullable: false),
                    Result = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_TestResults", x => x.TestResultId);
                    table.ForeignKey(
                        name: "FK_TestCaseResults_TestSuites",
                        column: x => x.TestSuiteId,
                        principalTable: "TestSuites",
                        principalColumn: "TestSuiteId");
                });

            migrationBuilder.CreateIndex(
                name: "IX_ArtifactoryDependency_ArtifactoryInstanceId",
                table: "ArtifactoryDependency",
                column: "ArtifactoryInstanceId");

            migrationBuilder.CreateIndex(
                name: "IX_ArtifactoryDependency_BomId",
                table: "ArtifactoryDependency",
                column: "BomId");

            migrationBuilder.CreateIndex(
                name: "IX_ArtifactoryDependencyFile_ArtifactoryDependencyId",
                table: "ArtifactoryDependencyFile",
                column: "ArtifactoryDependencyId");

            migrationBuilder.CreateIndex(
                name: "IX_BOM_BuildRecordId",
                table: "BOM",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildArtifactArtifactory_ArtifactoryInstanceId",
                table: "BuildArtifactArtifactory",
                column: "ArtifactoryInstanceId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildArtifactArtifactory_CreatedBy",
                table: "BuildArtifactArtifactory",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildArtifactFileshare_CreatedBy",
                table: "BuildArtifactFileshare",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildConfigurationGroups_CreatedBy",
                table: "BuildConfigurationGroups",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildConfigurationGroups_Name",
                table: "BuildConfigurationGroups",
                column: "Name",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_BuildConfigurationGroups_UpdatedBy",
                table: "BuildConfigurationGroups",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildConfigurationGroupValue_Composite",
                table: "BuildConfigurationGroupValue",
                columns: new[] { "Group", "Value" },
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_BuildConfigurationGroupValue_Value",
                table: "BuildConfigurationGroupValue",
                column: "Value");

            migrationBuilder.CreateIndex(
                name: "IX_BuildConfigurationValues_CreatedBy",
                table: "BuildConfigurationValues",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildConfigurationValues_Key",
                table: "BuildConfigurationValues",
                column: "Key",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_BuildConfigurationValues_UpdatedBy",
                table: "BuildConfigurationValues",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildLog_BuildRecordId",
                table: "BuildLog",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildLog_BuildRecordIdLevel",
                table: "BuildLog",
                columns: new[] { "BuildRecordId", "Level" });

            migrationBuilder.CreateIndex(
                name: "IX_BuildLog_BuildRecordIdType",
                table: "BuildLog",
                columns: new[] { "BuildRecordId", "Type" });

            migrationBuilder.CreateIndex(
                name: "IX_BuildLog_CreatedOn",
                table: "BuildLog",
                column: "CreatedOn");

            migrationBuilder.CreateIndex(
                name: "IX_BuildMilestonesAction_BuildMilestonesRecordId",
                table: "BuildMilestonesAction",
                column: "BuildMilestonesRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildMilestonesAction_BuildRecordId",
                table: "BuildMilestonesAction",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildMilestoneRecord_BuildRecordId",
                table: "BuildMilestonesRecord",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildMilestonesRecord_CreatedOn",
                table: "BuildMilestonesRecord",
                column: "CreatedOn");

            migrationBuilder.CreateIndex(
                name: "IX_BuildMilestonesRecord_NewBuildMilestoneId",
                table: "BuildMilestonesRecord",
                column: "NewBuildMilestoneId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildMilestonesRecord_PreviousBuildMilestoneId",
                table: "BuildMilestonesRecord",
                column: "PreviousBuildMilestoneId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildNode_BuildNameSeq",
                table: "BuildNode",
                columns: new[] { "BuildRecordId", "Name", "Seq" },
                unique: true,
                filter: "[Seq] IS NOT NULL");

            migrationBuilder.CreateIndex(
                name: "IX_BuildNode_BuildRecordId",
                table: "BuildNode",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildNode_CreatedBy",
                table: "BuildNode",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildNode_UpdatedBy",
                table: "BuildNode",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildParameters_BuildRecord",
                table: "BuildParameters",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildParameters_Unique",
                table: "BuildParameters",
                columns: new[] { "BuildRecordId", "Name" },
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_BuildRecords_BuildMilestone",
                table: "BuildRecords",
                column: "BuildMilestone");

            migrationBuilder.CreateIndex(
                name: "IX_BuildRecords_Component",
                table: "BuildRecords",
                column: "ComponentID");

            migrationBuilder.CreateIndex(
                name: "IX_BuildRecords_CreatedBy",
                table: "BuildRecords",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildRecords_Guid",
                table: "BuildRecords",
                column: "GUID",
                unique: true,
                filter: "([GUID] IS NOT NULL)");

            migrationBuilder.CreateIndex(
                name: "IX_BuildRecords_ProductID",
                table: "BuildRecords",
                column: "ProductID");

            migrationBuilder.CreateIndex(
                name: "IX_BuildRecords_UpdatedBy",
                table: "BuildRecords",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildRecords_WhitelistingStatus",
                table: "BuildRecords",
                column: "WhitelistingStatus");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSigning_BuildNode",
                table: "BuildSigning",
                column: "BuildNode");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSigning_BuildRecordID",
                table: "BuildSigning",
                column: "BuildRecordID");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSteps_BuildRecordId",
                table: "BuildSteps",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSystemJob_CreatedBy",
                table: "BuildSystemJob",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSystemJob_GithubInstanceId",
                table: "BuildSystemJob",
                column: "GithubInstanceId");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSystemJob_Name",
                table: "BuildSystemJob",
                column: "Name");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSystemJob_ShortNameProduct",
                table: "BuildSystemJob",
                columns: new[] { "ComponentConfigId", "Name" },
                unique: true,
                filter: "[ComponentConfigId] IS NOT NULL");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSystemJob_UpdatedBy",
                table: "BuildSystemJob",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSystems_CreatedBy",
                table: "BuildSystems",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSystems_UpdatedBy",
                table: "BuildSystems",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "UQ_BuildSystem_Name",
                table: "BuildSystems",
                column: "Name",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_BuildSystemsMappings_BuildSystemID",
                table: "BuildSystemsMappings",
                column: "BuildSystemID");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSystemsMappings_CreatedBy",
                table: "BuildSystemsMappings",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_BuildSystemsMappings_UpdatedBy",
                table: "BuildSystemsMappings",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_Certificate_CreatedBy",
                table: "Certificate",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_Certificate_UpdatedBy",
                table: "Certificate",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "UC_Certificate_Name",
                table: "Certificate",
                column: "Name",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_CodeCoverageResults_BuildRecordId",
                table: "CodeCoverageResults",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_CodeCoverageResults_CoverageToolId",
                table: "CodeCoverageResults",
                column: "CoverageToolId");

            migrationBuilder.CreateIndex(
                name: "IX_CodeCoverageTools_Name",
                table: "CodeCoverageTools",
                column: "CodeCoverageToolName",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_CodeExports_BomId",
                table: "CodeExports",
                column: "BomId");

            migrationBuilder.CreateIndex(
                name: "IX_CodeExports_LfsArtifactoryInstance",
                table: "CodeExports",
                column: "LfsArtifactoryInstance");

            migrationBuilder.CreateIndex(
                name: "IX_CodeExports_SourceCodeId",
                table: "CodeExports",
                column: "SourceCodeId");

            migrationBuilder.CreateIndex(
                name: "IX_ComponentConfig_CreatedBy",
                table: "ComponentConfig",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_ComponentConfig_LongName",
                table: "ComponentConfig",
                column: "LongName");

            migrationBuilder.CreateIndex(
                name: "IX_ComponentConfig_ProductId",
                table: "ComponentConfig",
                column: "ProductId");

            migrationBuilder.CreateIndex(
                name: "IX_ComponentConfig_ShortName",
                table: "ComponentConfig",
                column: "ShortName");

            migrationBuilder.CreateIndex(
                name: "IX_ComponentConfig_ShortNameProduct",
                table: "ComponentConfig",
                columns: new[] { "ShortName", "ProductId" },
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_ComponentConfig_UpdatedBy",
                table: "ComponentConfig",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_Components_ComponentConfigId",
                table: "Components",
                column: "ComponentConfigId");

            migrationBuilder.CreateIndex(
                name: "IX_Components_CreatedBy",
                table: "Components",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_Components_ProductID",
                table: "Components",
                column: "ProductID");

            migrationBuilder.CreateIndex(
                name: "IX_Components_UpdatedBy",
                table: "Components",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_CoverityFailures_ResultId",
                table: "CoverityFailures",
                column: "CoverityResultId");

            migrationBuilder.CreateIndex(
                name: "IX_CoverityResults_BuildRecordId",
                table: "CoverityResults",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_DockerImages_CreatedBy",
                table: "DockerImages",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_DockerImages_Node",
                table: "DockerImages",
                column: "Node");

            migrationBuilder.CreateIndex(
                name: "IX_DockerImages_ProductId",
                table: "DockerImages",
                column: "ProductId");

            migrationBuilder.CreateIndex(
                name: "IX_DockerImages_UpdatedBy",
                table: "DockerImages",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "AK_Node",
                table: "DockerNodes",
                column: "Key",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_Domain_Name",
                table: "Domain",
                column: "Name");

            migrationBuilder.CreateIndex(
                name: "IX_EcmDependencies_BomId",
                table: "EcmDependencies",
                column: "BomId");

            migrationBuilder.CreateIndex(
                name: "IX_EcmMasterRecord_BomId",
                table: "EcmMasterRecord",
                column: "BomId");

            migrationBuilder.CreateIndex(
                name: "IX_Enumerate_Domain",
                table: "Enumerate",
                column: "DomainId");

            migrationBuilder.CreateIndex(
                name: "IX_Enumerate_Domain_Text",
                table: "Enumerate",
                columns: new[] { "DomainId", "Text" });

            migrationBuilder.CreateIndex(
                name: "IX_GroupPermissions_GrantedBy",
                table: "GroupPermissions",
                column: "GrantedBy");

            migrationBuilder.CreateIndex(
                name: "IX_UniqueGroupPermission",
                table: "GroupPermissions",
                columns: new[] { "GroupId", "Permission" },
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_Groups_CreatedBy",
                table: "Groups",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_Groups_UpdatedBy",
                table: "Groups",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_GroupUsers_GrantedBy",
                table: "GroupUsers",
                column: "GrantedBy");

            migrationBuilder.CreateIndex(
                name: "IX_GroupUsers_UserId",
                table: "GroupUsers",
                column: "UserId");

            migrationBuilder.CreateIndex(
                name: "UQ_GroupUsers",
                table: "GroupUsers",
                columns: new[] { "GroupId", "UserId" },
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_InterOpTestRecord_BuildRecord",
                table: "InterOpTestRecord",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_InterOpTestSuite_InterOpTestRecordId",
                table: "InterOpTestSuite",
                column: "InterOpTestRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_JenkinsScriptRecords_ScriptId",
                table: "JenkinsScriptRecords",
                column: "ScriptId");

            migrationBuilder.CreateIndex(
                name: "IX_JenkinsScriptRecords_ServerId",
                table: "JenkinsScriptRecords",
                column: "ServerId");

            migrationBuilder.CreateIndex(
                name: "IX_JiraDefects_BuildRecordId",
                table: "JiraDefects",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_JobTriggerConfig_BuildMilestoneId",
                table: "JobTriggerConfig",
                column: "BuildMilestoneId");

            migrationBuilder.CreateIndex(
                name: "IX_JobTriggerConfig_BuildSystemJobId",
                table: "JobTriggerConfig",
                column: "BuildSystemJobId");

            migrationBuilder.CreateIndex(
                name: "IX_JobTriggerConfig_ComponentConfigId",
                table: "JobTriggerConfig",
                column: "ComponentConfigId");

            migrationBuilder.CreateIndex(
                name: "IX_JobTriggerConfig_ComponentId",
                table: "JobTriggerConfig",
                column: "ComponentId");

            migrationBuilder.CreateIndex(
                name: "IX_JobTriggerParameter_JobTriggerConfigId",
                table: "JobTriggerParameter",
                column: "JobTriggerConfigId");

            migrationBuilder.CreateIndex(
                name: "IX_JobTriggerParameterValue_JobParameterConfigId",
                table: "JobTriggerParameterValue",
                column: "JobParameterConfigId");

            migrationBuilder.CreateIndex(
                name: "IX_JobTriggerParameterValue_JobTriggerParameterId",
                table: "JobTriggerParameterValue",
                column: "JobTriggerParameterId");

            migrationBuilder.CreateIndex(
                name: "IX_LDAPPropertiesMapping_LDAPConfigId",
                table: "LDAPPropertiesMapping",
                column: "LDAPConfigId");

            migrationBuilder.CreateIndex(
                name: "IX_MilestoneActionConfig_CreatedBy",
                table: "MilestoneActionConfig",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_MilestoneActionConfig_UpdatedBy",
                table: "MilestoneActionConfig",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "UC_MilestoneAction_Name",
                table: "MilestoneActionConfig",
                column: "Name",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_Notification_CreatedBy",
                table: "Notification",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_Notification_UpdatedBy",
                table: "Notification",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "UC_Notification_Name",
                table: "Notification",
                column: "Name",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_OrbitDependencies_BomId",
                table: "OrbitDependencies",
                column: "BomId");

            migrationBuilder.CreateIndex(
                name: "IX_OrbitDependencies_BuildRecordId",
                table: "OrbitDependencies",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_OrbitDependencies_DependencyBuildRecordId",
                table: "OrbitDependencies",
                column: "DependencyBuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_ProductGroupPermissions_GrantedBy",
                table: "ProductGroupPermissions",
                column: "GrantedBy");

            migrationBuilder.CreateIndex(
                name: "IX_UniqueProductGroupPermission",
                table: "ProductGroupPermissions",
                columns: new[] { "ProductGroupId", "Permission" },
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_ProductGroups_CreatedBy",
                table: "ProductGroups",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_ProductGroups_UpdatedBy",
                table: "ProductGroups",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_ProductGroupUsers_GrantedBy",
                table: "ProductGroupUsers",
                column: "GrantedBy");

            migrationBuilder.CreateIndex(
                name: "IX_ProductGroupUsers_ProductGroupId",
                table: "ProductGroupUsers",
                column: "ProductGroupId");

            migrationBuilder.CreateIndex(
                name: "IX_ProductGroupUsers_UserId",
                table: "ProductGroupUsers",
                column: "UserId");

            migrationBuilder.CreateIndex(
                name: "UQ_ProductGroupUsers",
                table: "ProductGroupUsers",
                columns: new[] { "ProductId", "ProductGroupId", "UserId" },
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_Products_CreatedBy",
                table: "Products",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_Products_ServiceAccountId",
                table: "Products",
                column: "ServiceAccountId");

            migrationBuilder.CreateIndex(
                name: "IX_Products_UpdatedBy",
                table: "Products",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_ProtexResults_BuildRecordID",
                table: "ProtexResults",
                column: "BuildRecordID");

            migrationBuilder.CreateIndex(
                name: "IX_QwietAIScan_BuildRecordId",
                table: "QwietAiScan",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_QwietAIScan_SourceCodeId",
                table: "QwietAiScan",
                column: "SourceCodeId");

            migrationBuilder.CreateIndex(
                name: "IX_ScannedArtifacts_BuildRecordId",
                table: "ScannedArtifacts",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_ServerIpConfig_ServerId",
                table: "ServerIpConfig",
                column: "ServerId");

            migrationBuilder.CreateIndex(
                name: "IX_ServerLogging_Id",
                table: "ServerLogging",
                column: "Id");

            migrationBuilder.CreateIndex(
                name: "IX_Servers_Active_Products",
                table: "Servers",
                columns: new[] { "ProductId", "Active" },
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_Servers_CreatedBy",
                table: "Servers",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_Servers_Status",
                table: "Servers",
                column: "Status");

            migrationBuilder.CreateIndex(
                name: "IX_Servers_UpdatedBy",
                table: "Servers",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_SigningService_CreatedBy",
                table: "SigningService",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_SigningService_UpdatedBy",
                table: "SigningService",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "UC_Service_Name",
                table: "SigningService",
                column: "Name",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_SigningType_CreatedBy",
                table: "SigningType",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_SigningType_SigningServiceId",
                table: "SigningType",
                column: "SigningServiceId");

            migrationBuilder.CreateIndex(
                name: "IX_SigningType_UpdatedBy",
                table: "SigningType",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "UC_Type_Name",
                table: "SigningType",
                column: "Name",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_SigningTypeConfig_CertificateId",
                table: "SigningTypeConfig",
                column: "CertificateId");

            migrationBuilder.CreateIndex(
                name: "IX_SigningTypeConfig_CreatedBy",
                table: "SigningTypeConfig",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_SigningTypeConfig_SigningTypeId",
                table: "SigningTypeConfig",
                column: "SigningTypeId");

            migrationBuilder.CreateIndex(
                name: "IX_SigningTypeConfig_UpdatedBy",
                table: "SigningTypeConfig",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "UC_SignConfig_NameTypeCustomCert",
                table: "SigningTypeConfig",
                columns: new[] { "Name", "CustomCert", "SigningTypeId" },
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_SourceCode_Composite",
                table: "SourceCode",
                columns: new[] { "GithubInstanceId", "ScmPath", "ScmCommit" },
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_Subscription_CreatedBy",
                table: "Subscription",
                column: "CreatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_Subscription_ProductId",
                table: "Subscription",
                column: "ProductId");

            migrationBuilder.CreateIndex(
                name: "IX_Subscription_UpdatedBy",
                table: "Subscription",
                column: "UpdatedBy");

            migrationBuilder.CreateIndex(
                name: "IX_SymbolTransaction_BomId",
                table: "SymbolTransaction",
                column: "BomId");

            migrationBuilder.CreateIndex(
                name: "IX_TestCaseResults",
                table: "TestCaseResults",
                column: "TestSuiteId",
                descending: new bool[0]);

            migrationBuilder.CreateIndex(
                name: "IX_TestRecords_BuildRecordId",
                table: "TestRecords",
                column: "BuildRecordId");

            migrationBuilder.CreateIndex(
                name: "IX_TestSuites",
                table: "TestSuites",
                column: "TestRecordId",
                descending: new bool[0]);

            migrationBuilder.CreateIndex(
                name: "IX_Users_BuildSystemLogin_Unique",
                table: "Users",
                column: "BuildSystemLogin",
                unique: true,
                filter: "([BuildSystemLogin] IS NOT NULL)");

            migrationBuilder.CreateIndex(
                name: "IX_Users_Email_Unique",
                table: "Users",
                column: "Email",
                unique: true,
                filter: "([Email] IS NOT NULL)");

            migrationBuilder.CreateIndex(
                name: "IX_Users_Username",
                table: "Users",
                column: "Username",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_Users_Wwid",
                table: "Users",
                column: "WWID",
                unique: true,
                filter: "([WWID] IS NOT NULL)");

            migrationBuilder.CreateIndex(
                name: "IX_VerDirFailures_VerDirId",
                table: "VerDirFailures",
                column: "VerDirId");

            migrationBuilder.CreateIndex(
                name: "IX_VerDirResults_BuildRecordId",
                table: "VerDirResults",
                column: "BuildRecordId");
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropTable(
                name: "ArtifactoryDependencyFile");

            migrationBuilder.DropTable(
                name: "BuildArtifactArtifactory");

            migrationBuilder.DropTable(
                name: "BuildArtifactFileshare");

            migrationBuilder.DropTable(
                name: "BuildConfigurationGroupsAuditLog");

            migrationBuilder.DropTable(
                name: "BuildConfigurationGroupValue");

            migrationBuilder.DropTable(
                name: "BuildConfigurationGroupValueAuditLog");

            migrationBuilder.DropTable(
                name: "BuildConfigurationValuesAuditLog");

            migrationBuilder.DropTable(
                name: "BuildLog");

            migrationBuilder.DropTable(
                name: "BuildMilestonesAction");

            migrationBuilder.DropTable(
                name: "BuildParameters");

            migrationBuilder.DropTable(
                name: "BuildSigning");

            migrationBuilder.DropTable(
                name: "BuildSteps");

            migrationBuilder.DropTable(
                name: "BuildSystemsMappings");

            migrationBuilder.DropTable(
                name: "CodeCoverageResults");

            migrationBuilder.DropTable(
                name: "CodeExports");

            migrationBuilder.DropTable(
                name: "CoverityFailures");

            migrationBuilder.DropTable(
                name: "CredentialConfig");

            migrationBuilder.DropTable(
                name: "DockerImagesAuditLog");

            migrationBuilder.DropTable(
                name: "DockerLabels");

            migrationBuilder.DropTable(
                name: "DockerNodesAuditLog");

            migrationBuilder.DropTable(
                name: "EcmDependencies");

            migrationBuilder.DropTable(
                name: "EcmMasterRecord");

            migrationBuilder.DropTable(
                name: "Enumerate");

            migrationBuilder.DropTable(
                name: "GroupPermissions");

            migrationBuilder.DropTable(
                name: "GroupUsers");

            migrationBuilder.DropTable(
                name: "InterOpTestSuite");

            migrationBuilder.DropTable(
                name: "JenkinsScriptRecords");

            migrationBuilder.DropTable(
                name: "JiraDefects");

            migrationBuilder.DropTable(
                name: "JobTriggerParameterValue");

            migrationBuilder.DropTable(
                name: "LDAPPropertiesMapping");

            migrationBuilder.DropTable(
                name: "MilestoneActionConfig");

            migrationBuilder.DropTable(
                name: "OrbitDependencies");

            migrationBuilder.DropTable(
                name: "ProductGroupPermissions");

            migrationBuilder.DropTable(
                name: "ProductGroupUsers");

            migrationBuilder.DropTable(
                name: "ProtexResults");

            migrationBuilder.DropTable(
                name: "QwietAiScan");

            migrationBuilder.DropTable(
                name: "ScannedArtifacts");

            migrationBuilder.DropTable(
                name: "ServerIpConfig");

            migrationBuilder.DropTable(
                name: "ServerLogging");

            migrationBuilder.DropTable(
                name: "SigningTypeConfig");

            migrationBuilder.DropTable(
                name: "Subscription");

            migrationBuilder.DropTable(
                name: "SymbolTransaction");

            migrationBuilder.DropTable(
                name: "TestCaseResults");

            migrationBuilder.DropTable(
                name: "VerDirFailures");

            migrationBuilder.DropTable(
                name: "ArtifactoryDependency");

            migrationBuilder.DropTable(
                name: "BuildConfigurationGroups");

            migrationBuilder.DropTable(
                name: "BuildConfigurationValues");

            migrationBuilder.DropTable(
                name: "BuildMilestonesRecord");

            migrationBuilder.DropTable(
                name: "BuildNode");

            migrationBuilder.DropTable(
                name: "BuildSystems");

            migrationBuilder.DropTable(
                name: "CodeCoverageTools");

            migrationBuilder.DropTable(
                name: "CoverityResults");

            migrationBuilder.DropTable(
                name: "DockerImages");

            migrationBuilder.DropTable(
                name: "Domain");

            migrationBuilder.DropTable(
                name: "Groups");

            migrationBuilder.DropTable(
                name: "InterOpTestRecord");

            migrationBuilder.DropTable(
                name: "JenkinsScripts");

            migrationBuilder.DropTable(
                name: "JobTriggerParameterConfig");

            migrationBuilder.DropTable(
                name: "JobTriggerParameter");

            migrationBuilder.DropTable(
                name: "LDAPConfig");

            migrationBuilder.DropTable(
                name: "ProductGroups");

            migrationBuilder.DropTable(
                name: "SourceCode");

            migrationBuilder.DropTable(
                name: "Servers");

            migrationBuilder.DropTable(
                name: "Certificate");

            migrationBuilder.DropTable(
                name: "SigningType");

            migrationBuilder.DropTable(
                name: "Notification");

            migrationBuilder.DropTable(
                name: "TestSuites");

            migrationBuilder.DropTable(
                name: "VerDirResults");

            migrationBuilder.DropTable(
                name: "ArtifactoryInstance");

            migrationBuilder.DropTable(
                name: "BOM");

            migrationBuilder.DropTable(
                name: "DockerNodes");

            migrationBuilder.DropTable(
                name: "JobTriggerConfig");

            migrationBuilder.DropTable(
                name: "ServerStatus");

            migrationBuilder.DropTable(
                name: "SigningService");

            migrationBuilder.DropTable(
                name: "TestRecords");

            migrationBuilder.DropTable(
                name: "BuildSystemJob");

            migrationBuilder.DropTable(
                name: "BuildRecords");

            migrationBuilder.DropTable(
                name: "GithubInstance");

            migrationBuilder.DropTable(
                name: "Components");

            migrationBuilder.DropTable(
                name: "WhitelistingStatus");

            migrationBuilder.DropTable(
                name: "BuildMilestones");

            migrationBuilder.DropTable(
                name: "ComponentConfig");

            migrationBuilder.DropTable(
                name: "Products");

            migrationBuilder.DropTable(
                name: "Users");
        }
    }
}

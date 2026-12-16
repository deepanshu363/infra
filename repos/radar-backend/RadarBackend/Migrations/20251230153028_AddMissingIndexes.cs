using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace RadarBackend.Migrations
{
    /// <inheritdoc />
    public partial class AddMissingIndexes : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.CreateIndex("IDX_ArtifactoryDependency_BomId", "ArtifactoryDependency", new string[] { "BomId" });
            migrationBuilder.CreateIndex("IDX_BuildSteps_BuildRecordId", "BuildSteps", new string[] { "BuildRecordId", "StepName" });
            migrationBuilder.CreateIndex("IDX_Bom_BuildRecordId", "BOM", new string[] { "BuildRecordId" });
            migrationBuilder.CreateIndex("IDX_CodeExports_BomId", "CodeExports", new string[] { "BomId" });
            migrationBuilder.CreateIndex("IDX_EcmDependencies_BomId", "EcmDependencies", new string[] { "BomId" });
            migrationBuilder.CreateIndex("IDX_OrbitDependencies_BuildRecordId", "OrbitDependencies", new string[] { "BuildRecordId" });
            migrationBuilder.CreateIndex("IDX_OrbitDependencies_DependencyBuildRecordId", "OrbitDependencies", new string[] { "DependencyBuildRecordId" });
            migrationBuilder.CreateIndex("IDX_BuildMilestonesAction_BuildMilestonesRecordId", "BuildMilestonesAction", new string[] { "BuildMilestonesRecordId" });
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropIndex("IDX_ArtifactoryDependency_BomId", "ArtifactoryDependency");
            migrationBuilder.DropIndex("IDX_BuildSteps_BuildRecordId", "BuildSteps");
            migrationBuilder.DropIndex("IDX_Bom_BuildRecordId", "BOM");
            migrationBuilder.DropIndex("IDX_CodeExports_BomId", "CodeExports");
            migrationBuilder.DropIndex("IDX_EcmDependencies_BomId", "EcmDependencies");
            migrationBuilder.DropIndex("IDX_OrbitDependencies_BuildRecordId", "OrbitDependencies");
            migrationBuilder.DropIndex("IDX_OrbitDependencies_DependencyBuildRecordId", "OrbitDependencies");
            migrationBuilder.DropIndex("IDX_BuildMilestonesAction_BuildMilestonesRecordId", "BuildMilestonesAction");
        }
    }
}

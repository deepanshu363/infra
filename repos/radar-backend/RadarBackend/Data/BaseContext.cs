using System;
using System.Collections.Generic;
using Microsoft.EntityFrameworkCore;
using RadarBackend.Models.Entities;

namespace RadarBackend.Data;

public partial class BaseContext : DbContext
{
    public virtual DbSet<ArtifactoryDependency> ArtifactoryDependencies { get; set; }

    public virtual DbSet<ArtifactoryDependencyFile> ArtifactoryDependencyFiles { get; set; }

    public virtual DbSet<ArtifactoryInstance> ArtifactoryInstances { get; set; }

    public virtual DbSet<Bom> Boms { get; set; }

    public virtual DbSet<BuildArtifactArtifactory> BuildArtifactArtifactories { get; set; }

    public virtual DbSet<BuildArtifactFileshare> BuildArtifactFileshares { get; set; }

    public virtual DbSet<BuildConfigurationGroup> BuildConfigurationGroups { get; set; }

    public virtual DbSet<BuildConfigurationGroupValue> BuildConfigurationGroupValues { get; set; }

    public virtual DbSet<BuildConfigurationGroupValueAuditLog> BuildConfigurationGroupValueAuditLogs { get; set; }

    public virtual DbSet<BuildConfigurationGroupsAuditLog> BuildConfigurationGroupsAuditLogs { get; set; }

    public virtual DbSet<BuildConfigurationValue> BuildConfigurationValues { get; set; }

    public virtual DbSet<BuildConfigurationValuesAuditLog> BuildConfigurationValuesAuditLogs { get; set; }

    public virtual DbSet<BuildLog> BuildLogs { get; set; }

    public virtual DbSet<BuildMilestone> BuildMilestones { get; set; }

    public virtual DbSet<BuildMilestonesAction> BuildMilestonesActions { get; set; }

    public virtual DbSet<BuildMilestonesRecord> BuildMilestonesRecords { get; set; }

    public virtual DbSet<BuildNode> BuildNodes { get; set; }

    public virtual DbSet<BuildParameter> BuildParameters { get; set; }

    public virtual DbSet<BuildRecord> BuildRecords { get; set; }

    public virtual DbSet<BuildSigning> BuildSignings { get; set; }

    public virtual DbSet<BuildStep> BuildSteps { get; set; }

    public virtual DbSet<BuildSystem> BuildSystems { get; set; }

    public virtual DbSet<BuildSystemJob> BuildSystemJobs { get; set; }

    public virtual DbSet<BuildSystemsMapping> BuildSystemsMappings { get; set; }

    public virtual DbSet<Certificate> Certificates { get; set; }

    public virtual DbSet<CodeCoverageResult> CodeCoverageResults { get; set; }

    public virtual DbSet<CodeCoverageTool> CodeCoverageTools { get; set; }

    public virtual DbSet<CodeExport> CodeExports { get; set; }

    public virtual DbSet<Component> Components { get; set; }

    public virtual DbSet<ComponentConfig> ComponentConfigs { get; set; }

    public virtual DbSet<ComponentConfigWhitelistingExclusions> ComponentConfigWhitelistingExclusions { get; set; }

    public virtual DbSet<CoverityFailure> CoverityFailures { get; set; }

    public virtual DbSet<CoverityResult> CoverityResults { get; set; }

    public virtual DbSet<CredentialConfig> CredentialConfigs { get; set; }

    public virtual DbSet<DockerImage> DockerImages { get; set; }

    public virtual DbSet<DockerImagesAuditLog> DockerImagesAuditLogs { get; set; }

    public virtual DbSet<DockerLabel> DockerLabels { get; set; }

    public virtual DbSet<DockerNode> DockerNodes { get; set; }

    public virtual DbSet<DockerNodesAuditLog> DockerNodesAuditLogs { get; set; }

    public virtual DbSet<Domain> Domains { get; set; }

    public virtual DbSet<EcmDependency> EcmDependencies { get; set; }

    public virtual DbSet<EcmMasterRecord> EcmMasterRecords { get; set; }

    public virtual DbSet<Enumerate> Enumerates { get; set; }
    public virtual DbSet<Favorite> Favorites { get; set; }

    public virtual DbSet<GithubInstance> GithubInstances { get; set; }

    public virtual DbSet<Group> Groups { get; set; }

    public virtual DbSet<GroupPermission> GroupPermissions { get; set; }

    public virtual DbSet<GroupUser> GroupUsers { get; set; }

    public virtual DbSet<InterOpTestRecord> InterOpTestRecords { get; set; }

    public virtual DbSet<InterOpTestSuite> InterOpTestSuites { get; set; }

    public virtual DbSet<JenkinsScript> JenkinsScripts { get; set; }

    public virtual DbSet<JenkinsScriptRecord> JenkinsScriptRecords { get; set; }

    public virtual DbSet<JiraDefect> JiraDefects { get; set; }

    public virtual DbSet<JobTriggerConfig> JobTriggerConfigs { get; set; }

    public virtual DbSet<JobTriggerParameter> JobTriggerParameters { get; set; }

    public virtual DbSet<JobTriggerParameterConfig> JobTriggerParameterConfigs { get; set; }

    public virtual DbSet<JobTriggerParameterValue> JobTriggerParameterValues { get; set; }

    public virtual DbSet<Ldapconfig> Ldapconfigs { get; set; }

    public virtual DbSet<LdappropertiesMapping> LdappropertiesMappings { get; set; }

    public virtual DbSet<MilestoneActionConfig> MilestoneActionConfigs { get; set; }

    public virtual DbSet<Notification> Notifications { get; set; }

    public virtual DbSet<OrbitDependency> OrbitDependencies { get; set; }

    public virtual DbSet<Product> Products { get; set; }

    public virtual DbSet<ProductGroup> ProductGroups { get; set; }

    public virtual DbSet<ProductGroupPermission> ProductGroupPermissions { get; set; }

    public virtual DbSet<ProductGroupUser> ProductGroupUsers { get; set; }

    public virtual DbSet<ProtexResult> ProtexResults { get; set; }

    public virtual DbSet<QwietAiScan> QwietAiScans { get; set; }

    public virtual DbSet<ScannedArtifact> ScannedArtifacts { get; set; }

    public virtual DbSet<Server> Servers { get; set; }

    public virtual DbSet<ServerLogging> ServerLoggings { get; set; }

    public virtual DbSet<ServerStatus> ServerStatuses { get; set; }

    public virtual DbSet<SigningService> SigningServices { get; set; }

    public virtual DbSet<SigningType> SigningTypes { get; set; }

    public virtual DbSet<SigningTypeConfig> SigningTypeConfigs { get; set; }

    public virtual DbSet<SourceCode> SourceCodes { get; set; }

    public virtual DbSet<Subscription> Subscriptions { get; set; }

    public virtual DbSet<SymbolTransaction> SymbolTransactions { get; set; }

    public virtual DbSet<TestCaseResult> TestCaseResults { get; set; }

    public virtual DbSet<TestRecord> TestRecords { get; set; }

    public virtual DbSet<TestSuite> TestSuites { get; set; }

    public virtual DbSet<User> Users { get; set; }

    public virtual DbSet<VBuildMilestonesWithComponentIdInfo> VBuildMilestonesWithComponentIdInfos { get; set; }

    public virtual DbSet<VBuildRecordWithComponentAndMilestoneInfo> VBuildRecordWithComponentAndMilestoneInfos { get; set; }

    public virtual DbSet<VHighLevelBuildReportsForComponent> VHighLevelBuildReportsForComponents { get; set; }

    public virtual DbSet<VUniqueDockerLabel> VUniqueDockerLabels { get; set; }

    public virtual DbSet<VUniqueProductDockerLabel> VUniqueProductDockerLabels { get; set; }

    public virtual DbSet<VerDirFailure> VerDirFailures { get; set; }

    public virtual DbSet<VerDirResult> VerDirResults { get; set; }

    public virtual DbSet<WhitelistingStatus> WhitelistingStatuses { get; set; }

    protected override void OnModelCreating(ModelBuilder modelBuilder)
    {
        modelBuilder.Entity<ArtifactoryDependency>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_ArtifactoryDependency_Id");

            entity.Property(e => e.Timestamp).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.ArtifactoryInstance)
                .WithMany(p => p.ArtifactoryDependencies)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ArtifactoryDependency_ArtifactoryInstanceId");

            entity
                .HasOne(d => d.Bom)
                .WithMany(p => p.ArtifactoryDependencies)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ArtifactoryDependency_BomId");
        });

        modelBuilder.Entity<ArtifactoryDependencyFile>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_ArtifactoryDependencyFile_Id");

            entity
                .HasOne(d => d.ArtifactoryDependency)
                .WithMany(p => p.ArtifactoryDependencyFiles)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ArtifactoryDependencyFile_ArtifactoryDependencyId");
        });

        modelBuilder.Entity<Bom>(entity =>
        {
            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.Boms)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BOM_BuildRecordId");
        });

        modelBuilder.Entity<BuildArtifactArtifactory>(entity =>
        {
            entity.HasKey(e => e.BuildRecordId).HasName("PK_BuildArtifactArtifactory_BuildRecordId");

            entity.Property(e => e.BuildRecordId).ValueGeneratedNever();
            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getutcdate())");

            entity
                .HasOne(d => d.ArtifactoryInstance)
                .WithMany(p => p.BuildArtifactArtifactories)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildArtifactArtifactory_ArtifactoryId");

            entity
                .HasOne(d => d.BuildRecord)
                .WithOne(p => p.BuildArtifactArtifactory)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildArtifactArtifactory_BuildRecordId");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.BuildArtifactArtifactories)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildArtifactArtifactory_CreatedBy");
        });

        modelBuilder.Entity<BuildArtifactFileshare>(entity =>
        {
            entity.HasKey(e => e.BuildRecordId).HasName("PK_BuildArtifactFileshare_BuildRecordId");

            entity.Property(e => e.BuildRecordId).ValueGeneratedNever();
            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getutcdate())");

            entity
                .HasOne(d => d.BuildRecord)
                .WithOne(p => p.BuildArtifactFileshare)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildArtifactFileshare_BuildRecordId");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.BuildArtifactFileshares)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildArtifactFileshare_CreatedBy");
        });

        modelBuilder.Entity<BuildConfigurationGroup>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_BuildConfigurationGroup_Id");

            entity.ToTable(tb =>
            {
                tb.HasTrigger("TR_BuildConfigurationGroups_DELETE");
                tb.HasTrigger("TR_BuildConfigurationGroups_INSERT");
                tb.HasTrigger("TR_BuildConfigurationGroups_UPDATE");
            });

            entity.Property(e => e.CreatedAt).HasDefaultValueSql("(getdate())");
            entity.Property(e => e.UpdatedAt).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.BuildConfigurationGroupCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildConfigurationGroup_CreatedBy");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.BuildConfigurationGroupUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildConfigurationGroup_UpdatedBy");
        });

        modelBuilder.Entity<BuildConfigurationGroupValue>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_BuildConfigurationGroupValue_Id");

            entity.ToTable(
                "BuildConfigurationGroupValue",
                tb =>
                {
                    tb.HasTrigger("TR_BuildConfigurationGroupValue_DELETE");
                    tb.HasTrigger("TR_BuildConfigurationGroupValue_INSERT");
                    tb.HasTrigger("TR_BuildConfigurationGroupValue_UPDATE");
                }
            );

            entity
                .HasOne(d => d.GroupNavigation)
                .WithMany(p => p.BuildConfigurationGroupValues)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildConfigurationGroupValue_Group");

            entity
                .HasOne(d => d.ValueNavigation)
                .WithMany(p => p.BuildConfigurationGroupValues)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildConfigurationGroupValue_Value");
        });

        modelBuilder.Entity<BuildConfigurationGroupValueAuditLog>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_BuildConfigurationGroupValueAuditLog_Id");

            entity.Property(e => e.DbUser).HasDefaultValueSql("(original_login())");
            entity.Property(e => e.Timestamp).HasDefaultValueSql("(getdate())");
        });

        modelBuilder.Entity<BuildConfigurationGroupsAuditLog>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_BuildConfigurationGroupAuditLog_Id");

            entity.Property(e => e.DbUser).HasDefaultValueSql("(original_login())");
            entity.Property(e => e.Timestamp).HasDefaultValueSql("(getdate())");
        });

        modelBuilder.Entity<BuildConfigurationValue>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_BuildConfigurationValue_Id");

            entity.ToTable(tb =>
            {
                tb.HasTrigger("TR_BuildConfigurationValues_DELETE");
                tb.HasTrigger("TR_BuildConfigurationValues_INSERT");
                tb.HasTrigger("TR_BuildConfigurationValues_UPDATE");
            });

            entity.Property(e => e.CreatedAt).HasDefaultValueSql("(getdate())");
            entity.Property(e => e.UpdatedAt).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.BuildConfigurationValueCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildConfigurationValue_CreatedBy");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.BuildConfigurationValueUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildConfigurationValue_UpdatedBy");
        });

        modelBuilder.Entity<BuildConfigurationValuesAuditLog>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_BuildConfigurationValueAuditLog_Id");

            entity.Property(e => e.DbUser).HasDefaultValueSql("(original_login())");
            entity.Property(e => e.Timestamp).HasDefaultValueSql("(getdate())");
        });

        modelBuilder.Entity<BuildLog>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_BuildLog_Id");

            entity.Property(e => e.Type).HasDefaultValue("Default");

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.BuildLogs)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildLog_BuildRecordId");
        });

        modelBuilder.Entity<BuildMilestonesAction>(entity =>
        {
            entity.Property(e => e.Timestamp).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.BuildMilestonesRecord)
                .WithMany(p => p.BuildMilestonesActions)
                .HasConstraintName("FK_BuildMilestonesAction_BuildMilestonesRecord");

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.BuildMilestonesActions)
                .HasConstraintName("FK_BuildMilestonesAction_BuildRecords");
        });

        modelBuilder.Entity<BuildMilestonesRecord>(entity =>
        {
            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.BuildMilestonesRecords)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildMilestonesRecord_BuildRecords");

            entity
                .HasOne(d => d.NewBuildMilestone)
                .WithMany(p => p.BuildMilestonesRecordNewBuildMilestones)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildMilestonesRecord_BuildMilestones1");

            entity
                .HasOne(d => d.PreviousBuildMilestone)
                .WithMany(p => p.BuildMilestonesRecordPreviousBuildMilestones)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildMilestonesRecord_BuildMilestones");
        });

        modelBuilder.Entity<BuildNode>(entity =>
        {
            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.BuildNodes)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildNode_BuildRecord");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.BuildNodeCreatedByNavigations)
                .HasConstraintName("FK_BuildNode_CreatedBy");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.BuildNodeUpdatedByNavigations)
                .HasConstraintName("FK_BuildNode_UpdatedBy");
        });

        modelBuilder.Entity<BuildParameter>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_BuildParameter_Id");

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.BuildParameters)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildParameter_BuildRecordId");
        });

        modelBuilder.Entity<BuildRecord>(entity =>
        {
            entity.HasKey(e => e.BuildRecordId).HasName("PK_Build");

            entity.HasIndex(e => e.Guid, "IX_BuildRecords_Guid").IsUnique().HasFilter("([GUID] IS NOT NULL)");

            entity.Property(e => e.KickOffComment).IsFixedLength();
            entity.Property(e => e.UserInfo).IsFixedLength();

            entity
                .HasOne(d => d.BuildMilestoneNavigation)
                .WithMany(p => p.BuildRecords)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildResults_BuildMilestones");

            entity
                .HasOne(d => d.Component)
                .WithMany(p => p.BuildRecords)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildRecords_ComponentID");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.BuildRecordCreatedByNavigations)
                .HasConstraintName("FK_BuildRecord_CreatedBy");

            entity
                .HasOne(d => d.Product)
                .WithMany(p => p.BuildRecords)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildRecords_ProductID");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.BuildRecordUpdatedByNavigations)
                .HasConstraintName("FK_BuildRecords_Users");

            entity
                .HasOne(d => d.WhitelistingStatusNavigation)
                .WithMany(p => p.BuildRecords)
                .HasConstraintName("FK_BuildRecords_WhitelistingStatus");
        });

        modelBuilder.Entity<BuildSigning>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_BuildSigning_Id");

            entity.Property(e => e.Timestamp).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.BuildNodeNavigation)
                .WithMany(p => p.BuildSignings)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildSigning_BuildNode");

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.BuildSignings)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildSigning_BuildRecordId");
        });

        modelBuilder.Entity<BuildStep>(entity =>
        {
            entity.HasKey(e => e.BuildStepId).HasName("PK_BuildStep");

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.BuildSteps)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildStep_Build");
        });

        modelBuilder.Entity<BuildSystem>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_BuildSystem_Id");

            entity.Property(e => e.CreatedAt).HasDefaultValueSql("(getutcdate())");
            entity.Property(e => e.UpdatedAt).HasDefaultValueSql("(getutcdate())");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.BuildSystemCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildSystem_CreatedBy");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.BuildSystemUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildSystem_UpdatedBy");
        });

        modelBuilder.Entity<BuildSystemJob>(entity =>
        {
            entity.HasOne(d => d.ComponentConfig).WithMany(p => p.BuildSystemJobs).HasConstraintName("FK_BuildSystemJob_ComponentConfigId");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.BuildSystemJobCreatedByNavigations)
                .HasConstraintName("FK_BuildSystemJob_CreatedBy");

            entity
                .HasOne(d => d.GithubInstance)
                .WithMany(p => p.BuildSystemJobs)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Job_GithubInstanceId");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.BuildSystemJobUpdatedByNavigations)
                .HasConstraintName("FK_BuildSystemJob_UpdatedBy");
        });

        modelBuilder.Entity<BuildSystemsMapping>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_BuildSystemMapping_Id");

            entity.Property(e => e.CreatedAt).HasDefaultValueSql("(getutcdate())");
            entity.Property(e => e.UpdatedAt).HasDefaultValueSql("(getutcdate())");

            entity
                .HasOne(d => d.BuildSystem)
                .WithMany(p => p.BuildSystemsMappings)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildSystemMapping_BuildSystemId");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.BuildSystemsMappingCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildSystemMapping_CreatedBy");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.BuildSystemsMappingUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_BuildSystemMapping_UpdatedBy");
        });

        modelBuilder.Entity<Certificate>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_Certificate_Id");

            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getdate())");
            entity.Property(e => e.UpdatedOn).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.CertificateCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Certificate_CreatedBy");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.CertificateUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Certificate_UpdatedBy");
        });

        modelBuilder.Entity<CodeCoverageResult>(entity =>
        {
            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.CodeCoverageResults)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_CodeCoverageResults_CodeCoverageResults");

            entity
                .HasOne(d => d.CoverageTool)
                .WithMany(p => p.CodeCoverageResults)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_CodeCoverageResults_CodeCoverageTools");
        });

        modelBuilder.Entity<CodeExport>(entity =>
        {
            entity.Property(e => e.TimeStamp).HasDefaultValueSql("(getutcdate())");

            entity.HasOne(d => d.Bom).WithMany(p => p.CodeExports).HasConstraintName("FK_CodeExports_BOM");

            entity
                .HasOne(d => d.LfsArtifactoryInstanceNavigation)
                .WithMany(p => p.CodeExports)
                .HasConstraintName("FK_CodeExports_ArtifactoryInstance");

            entity
                .HasOne(d => d.SourceCode)
                .WithMany(p => p.CodeExports)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_CodeExports_SourceCodeId");
        });

        modelBuilder.Entity<Component>(entity =>
        {
            entity
                .HasOne(d => d.ComponentConfig)
                .WithMany(p => p.Components)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Components_ComponentConfigId");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.ComponentCreatedByNavigations)
                .HasConstraintName("FK_Components_CreatedBy");

            entity
                .HasOne(d => d.Product)
                .WithMany(p => p.Components)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Components_Products");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.ComponentUpdatedByNavigations)
                .HasConstraintName("FK_Components_UpdatedBy");
        });

        modelBuilder.Entity<ComponentConfig>(entity =>
        {
            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.ComponentConfigCreatedByNavigations)
                .HasConstraintName("FK_ComponentConfig_CreatedBy");

            entity
                .HasOne(d => d.Product)
                .WithMany(p => p.ComponentConfigs)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ComponentConfig_ProductID");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.ComponentConfigUpdatedByNavigations)
                .HasConstraintName("FK_ComponentConfig_UpdatedBy");
        });

        modelBuilder.Entity<CoverityFailure>(entity =>
        {
            entity
                .HasOne(d => d.CoverityResult)
                .WithMany(p => p.CoverityFailures)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_CoverityFailures_CoverityResults");
        });

        modelBuilder.Entity<CoverityResult>(entity =>
        {
            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.CoverityResults)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_CoverityResults_BuildRecords");
        });

        modelBuilder.Entity<DockerImage>(entity =>
        {
            entity.ToTable(tb =>
            {
                tb.HasTrigger("TR_DockerImages_DELETE");
                tb.HasTrigger("TR_DockerImages_INSERT");
                tb.HasTrigger("TR_DockerImages_UPDATE");
            });

            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getdate())");
            entity.Property(e => e.UpdatedOn).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.DockerImageCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_DockerImages_CreatedBy");

            entity
                .HasOne(d => d.NodeNavigation)
                .WithMany(p => p.DockerImages)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_DockerImages_DockerNodes");

            entity.HasOne(d => d.Product).WithMany(p => p.DockerImages).HasConstraintName("FK_DockerImages_Products");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.DockerImageUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_DockerImages_UpdatedBy");
        });

        modelBuilder.Entity<DockerImagesAuditLog>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_DockerImagesAutditLog_Id");

            entity.Property(e => e.DbUser).HasDefaultValueSql("(original_login())");
            entity.Property(e => e.Timestamp).HasDefaultValueSql("(getdate())");
        });

        modelBuilder.Entity<DockerLabel>(entity =>
        {
            entity.HasKey(e => new { e.DockerImageId, e.Label }).HasName("PK_DockerLabels_1");

            entity
                .HasOne(d => d.DockerImage)
                .WithMany(p => p.DockerLabels)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_DockerLabels_DockerImages");
        });

        modelBuilder.Entity<DockerNode>(entity =>
        {
            entity.ToTable(tb =>
            {
                tb.HasTrigger("TR_DockerNodes_DELETE");
                tb.HasTrigger("TR_DockerNodes_INSERT");
                tb.HasTrigger("TR_DockerNodes_UPDATE");
            });
        });

        modelBuilder.Entity<DockerNodesAuditLog>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_DockerNodesAutditLog_Id");

            entity.Property(e => e.DbUser).HasDefaultValueSql("(original_login())");
            entity.Property(e => e.Timestamp).HasDefaultValueSql("(getdate())");
        });

        modelBuilder.Entity<Domain>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_Domain_Id");

            entity.Property(e => e.Description).IsFixedLength();
            entity.Property(e => e.Name).IsFixedLength();
        });

        modelBuilder.Entity<EcmDependency>(entity =>
        {
            entity.Property(e => e.TimeStamp).HasDefaultValueSql("(getutcdate())");

            entity.HasOne(d => d.Bom).WithMany(p => p.EcmDependencies).HasConstraintName("FK_EcmDependencies_BOM");
        });

        modelBuilder.Entity<EcmMasterRecord>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_EcmMasterRecord_Id");

            entity
                .HasOne(d => d.Bom)
                .WithMany(p => p.EcmMasterRecords)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_EcmMasterRecord_BomId");
        });

        modelBuilder.Entity<Enumerate>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_Enumerate_Id");

            entity.Property(e => e.Description).IsFixedLength();
            entity.Property(e => e.Key).IsFixedLength();
            entity.Property(e => e.Text).IsFixedLength();

            entity
                .HasOne(d => d.Domain)
                .WithMany(p => p.Enumerates)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Enumerate_DomainId");
        });

        modelBuilder.Entity<GithubInstance>(entity =>
        {
            entity.Property(e => e.Proxy).HasDefaultValue("");
        });

        modelBuilder.Entity<Group>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_Group");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.GroupCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Groups_CreatedBy");

            entity.HasOne(d => d.UpdatedByNavigation).WithMany(p => p.GroupUpdatedByNavigations).HasConstraintName("FK_Groups_UpdatedBy");
        });

        modelBuilder.Entity<GroupPermission>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_GroupPermission");

            entity
                .HasOne(d => d.GrantedByNavigation)
                .WithMany(p => p.GroupPermissions)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_GroupPermissions_GrantedBy");

            entity
                .HasOne(d => d.Group)
                .WithMany(p => p.GroupPermissions)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_GroupPermission_Group");
        });

        modelBuilder.Entity<GroupUser>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_GroupUser");

            entity
                .HasOne(d => d.GrantedByNavigation)
                .WithMany(p => p.GroupUserGrantedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_GroupUser_Users1");

            entity
                .HasOne(d => d.Group)
                .WithMany(p => p.GroupUsers)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_GroupUser_Group");

            entity
                .HasOne(d => d.User)
                .WithMany(p => p.GroupUserUsers)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_GroupUser_Users");
        });

        modelBuilder.Entity<InterOpTestRecord>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_InteropTestRecord_Id");

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.InterOpTestRecords)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_InterOpTestRecord_BuildRecordId");
        });

        modelBuilder.Entity<InterOpTestSuite>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_InteropTestSuite_Id");

            entity
                .HasOne(d => d.InterOpTestRecord)
                .WithMany(p => p.InterOpTestSuites)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_InterOpTestSuite_TestRecord");
        });

        modelBuilder.Entity<JenkinsScriptRecord>(entity =>
        {
            entity.Property(e => e.Time).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.Script)
                .WithMany(p => p.JenkinsScriptRecords)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_JenkinsScripts");

            entity.HasOne(d => d.Server).WithMany(p => p.JenkinsScriptRecords).HasConstraintName("FK_JenkinsScriptRecords_Server");
        });

        modelBuilder.Entity<JiraDefect>(entity =>
        {
            entity.HasKey(e => e.JiraDefectId).HasName("PK_JiraDefect_Id");

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.JiraDefects)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_JiraDefect_BuildRecordId");
        });

        modelBuilder.Entity<JobTriggerConfig>(entity =>
        {
            entity
                .HasOne(d => d.BuildMilestone)
                .WithMany(p => p.JobTriggerConfigs)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_JobTriggerConfig_BuildMilestone");

            entity
                .HasOne(d => d.BuildSystemJob)
                .WithMany(p => p.JobTriggerConfigs)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_JobTriggerConfig_BuildSystemJob");

            entity
                .HasOne(d => d.ComponentConfig)
                .WithMany(p => p.JobTriggerConfigs)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_JobTriggerConfig_ComponentConfig");

            entity.HasOne(d => d.Component).WithMany(p => p.JobTriggerConfigs).HasConstraintName("FK_JobTriggerConfig_Component");
        });

        modelBuilder.Entity<JobTriggerParameter>(entity =>
        {
            entity
                .HasOne(d => d.JobTriggerConfig)
                .WithMany(p => p.JobTriggerParameters)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_JobTriggerParameter_JobTriggerConfig");
        });

        modelBuilder.Entity<JobTriggerParameterValue>(entity =>
        {
            entity
                .HasOne(d => d.JobParameterConfig)
                .WithMany(p => p.JobTriggerParameterValues)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_JobTriggerParameterValue_JobParameterConfig");

            entity
                .HasOne(d => d.JobTriggerParameter)
                .WithMany(p => p.JobTriggerParameterValues)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_JobTriggerParameterValue_JobTriggerParameter");
        });

        modelBuilder.Entity<LdappropertiesMapping>(entity =>
        {
            entity
                .HasOne(d => d.Ldapconfig)
                .WithMany(p => p.LdappropertiesMappings)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_LDAPConfig");
        });

        modelBuilder.Entity<MilestoneActionConfig>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_MilestoneActionConfig_Id");

            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getdate())");
            entity.Property(e => e.UpdatedOn).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.MilestoneActionConfigCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_MilestoneActionConfig_CreatedBy");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.MilestoneActionConfigUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_MilestoneActionConfig_UpdatedBy");
        });

        modelBuilder.Entity<Notification>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_Notification_Id");

            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getutcdate())");
            entity.Property(e => e.UpdatedOn).HasDefaultValueSql("(getutcdate())");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.NotificationCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Notification_CreatedBy");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.NotificationUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Notification_UpdatedBy");
        });

        modelBuilder.Entity<OrbitDependency>(entity =>
        {
            entity.Property(e => e.TimeStamp).HasDefaultValueSql("(getutcdate())");

            entity.HasOne(d => d.Bom).WithMany(p => p.OrbitDependencies).HasConstraintName("FK_OrbitDependencies_BOM");

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.OrbitDependencyBuildRecords)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_OrbitDependencies_BuildRecords");

            entity
                .HasOne(d => d.DependencyBuildRecord)
                .WithMany(p => p.OrbitDependencyDependencyBuildRecords)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_OrbitDependencies_BuildRecords1");
        });

        modelBuilder.Entity<Product>(entity =>
        {
            entity.Property(e => e.MaxVmsize).HasDefaultValue("small");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.ProductCreatedByNavigations)
                .HasConstraintName("FK_Products_CreatedBy");

            entity.HasOne(d => d.ServiceAccount).WithMany(p => p.ProductServiceAccounts).HasConstraintName("FK_ServiceAccount_User");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.ProductUpdatedByNavigations)
                .HasConstraintName("FK_Products_UpdatedBy");
        });

        modelBuilder.Entity<ProductGroup>(entity =>
        {
            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.ProductGroupCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ProductGroups_CreatedBy");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.ProductGroupUpdatedByNavigations)
                .HasConstraintName("FK_ProductGroups_UpdatedBy");
        });

        modelBuilder.Entity<ProductGroupPermission>(entity =>
        {
            entity
                .HasOne(d => d.GrantedByNavigation)
                .WithMany(p => p.ProductGroupPermissions)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ProductGroupPermissions_GrantedBy");

            entity
                .HasOne(d => d.ProductGroup)
                .WithMany(p => p.ProductGroupPermissions)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ProductGroupPermissions_ProductGroups");
        });

        modelBuilder.Entity<ProductGroupUser>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_ProductUser");

            entity
                .HasOne(d => d.GrantedByNavigation)
                .WithMany(p => p.ProductGroupUserGrantedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ProductUser_Users1");

            entity
                .HasOne(d => d.ProductGroup)
                .WithMany(p => p.ProductGroupUsers)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ProductUser_Group");

            entity
                .HasOne(d => d.Product)
                .WithMany(p => p.ProductGroupUsers)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ProductGroupUser_Product");

            entity
                .HasOne(d => d.User)
                .WithMany(p => p.ProductGroupUserUsers)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ProductUser_Users");
        });

        modelBuilder.Entity<ProtexResult>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_ProtextResult_Id");

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.ProtexResults)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ProtextResult_BuildRecordId");
        });

        modelBuilder.Entity<QwietAiScan>(entity =>
        {
            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.QwietAiScans)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_QwietAiScan_BuildRecordId");

            entity.HasOne(d => d.SourceCode).WithMany(p => p.QwietAiScans).HasConstraintName("FK_QwietSAican_SourceCodeId");
        });

        modelBuilder.Entity<ScannedArtifact>(entity =>
        {
            entity.Property(e => e.Checksum).IsFixedLength();

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.ScannedArtifacts)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_ScannedArtifacts_BuildRecords");
        });

        modelBuilder.Entity<Server>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_Servers_Id");

            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getdate())");
            entity.Property(e => e.UpdatedOn).HasDefaultValueSql("(getdate())");

            entity.HasOne(d => d.CreatedByNavigation).WithMany(p => p.ServerCreatedByNavigations).HasConstraintName("FK_Servers_CreatedBy");

            entity
                .HasOne(d => d.Product)
                .WithMany(p => p.Servers)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Servers_Product");

            entity
                .HasOne(d => d.StatusNavigation)
                .WithMany(p => p.Servers)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Servers_Status");

            entity.HasOne(d => d.UpdatedByNavigation).WithMany(p => p.ServerUpdatedByNavigations).HasConstraintName("FK_Servers_UpdatedBy");
        });

        modelBuilder.Entity<ServerLogging>(entity =>
        {
            entity.HasKey(e => e.ServerLogId).HasName("PK_ServerLogging_Id");

            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getdate())");

            entity.HasOne(d => d.IdNavigation).WithMany(p => p.ServerLoggings).HasConstraintName("FK_ServerLoggings_Server");
        });

        modelBuilder.Entity<ServerStatus>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_ServerStatus_Id");
        });

        modelBuilder.Entity<SigningService>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_SigningService_Id");

            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getdate())");
            entity.Property(e => e.UpdatedOn).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.SigningServiceCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_SigningService_CreatedBy");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.SigningServiceUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_SigningService_UpdatedBy");
        });

        modelBuilder.Entity<SigningType>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_SigningType_Id");

            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getdate())");
            entity.Property(e => e.UpdatedOn).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.SigningTypeCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_SigningType_CreatedBy");

            entity
                .HasOne(d => d.SigningService)
                .WithMany(p => p.SigningTypes)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_SigningType_SigningService");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.SigningTypeUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_SigningType_UpdatedBy");
        });

        modelBuilder.Entity<SigningTypeConfig>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_SigningTypeConfig_Id");

            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getdate())");
            entity.Property(e => e.UpdatedOn).HasDefaultValueSql("(getdate())");

            entity
                .HasOne(d => d.Certificate)
                .WithMany(p => p.SigningTypeConfigs)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_SignConfig_Cert");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.SigningTypeConfigCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_SigningTypeConfig_CreatedBy");

            entity
                .HasOne(d => d.SigningType)
                .WithMany(p => p.SigningTypeConfigs)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_SignConfig_Type");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.SigningTypeConfigUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_SigningTypeConfig_UpdatedBy");
        });

        modelBuilder.Entity<SourceCode>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_SourceCode_Id");

            entity
                .HasOne(d => d.GithubInstance)
                .WithMany(p => p.SourceCodes)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_SourceCode_GithubInstanceId");
        });

        modelBuilder.Entity<Subscription>(entity =>
        {
            entity.HasKey(e => new { e.NotificationId, e.ProductId }).HasName("PK_Subscription_Id");

            entity.Property(e => e.CreatedOn).HasDefaultValueSql("(getutcdate())");
            entity.Property(e => e.UpdatedOn).HasDefaultValueSql("(getutcdate())");

            entity
                .HasOne(d => d.CreatedByNavigation)
                .WithMany(p => p.SubscriptionCreatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Subscription_CreatedBy");

            entity
                .HasOne(d => d.Notification)
                .WithMany(p => p.Subscriptions)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Subscription_NotificationId");

            entity
                .HasOne(d => d.Product)
                .WithMany(p => p.Subscriptions)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Subscription_ProductId");

            entity
                .HasOne(d => d.UpdatedByNavigation)
                .WithMany(p => p.SubscriptionUpdatedByNavigations)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_Subscription_UpdatedBy");
        });

        modelBuilder.Entity<SymbolTransaction>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_SymbolTransaction_Id");

            entity
                .HasOne(d => d.Bom)
                .WithMany(p => p.SymbolTransactions)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_SymbolTransaction_BomId");
        });

        modelBuilder.Entity<TestCaseResult>(entity =>
        {
            entity.HasKey(e => e.TestResultId).HasName("PK_TestResults");

            entity
                .HasOne(d => d.TestSuite)
                .WithMany(p => p.TestCaseResults)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_TestCaseResults_TestSuites");
        });

        modelBuilder.Entity<TestRecord>(entity =>
        {
            entity.HasKey(e => e.TestRecordId).HasName("PK_TestData");

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.TestRecords)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_TestData_BuildResults");
        });

        modelBuilder.Entity<TestSuite>(entity =>
        {
            entity
                .HasOne(d => d.TestRecord)
                .WithMany(p => p.TestSuites)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_TestSuites_TestRecords");
        });

        modelBuilder.Entity<User>(entity =>
        {
            entity.HasKey(e => e.Id).HasName("PK_Users_Id");

            entity
                .HasIndex(e => e.BuildSystemLogin, "IX_Users_BuildSystemLogin_Unique")
                .IsUnique()
                .HasFilter("([BuildSystemLogin] IS NOT NULL)");

            entity.HasIndex(e => e.Email, "IX_Users_Email_Unique").IsUnique().HasFilter("([Email] IS NOT NULL)");

            entity.HasIndex(e => e.Wwid, "IX_Users_Wwid").IsUnique().HasFilter("([WWID] IS NOT NULL)");
        });

        modelBuilder.Entity<VBuildMilestonesWithComponentIdInfo>(entity =>
        {
            entity.ToView("V_BuildMilestonesWithComponentIdInfo");
        });

        modelBuilder.Entity<VBuildRecordWithComponentAndMilestoneInfo>(entity =>
        {
            entity.ToView("V_BuildRecordWithComponentAndMilestoneInfo");

            entity.Property(e => e.KickOffComment).IsFixedLength();
            entity.Property(e => e.UserInfo).IsFixedLength();
        });

        modelBuilder.Entity<VHighLevelBuildReportsForComponent>(entity =>
        {
            entity.ToView("V_HighLevelBuildReportsForComponent");
        });

        modelBuilder.Entity<VUniqueDockerLabel>(entity =>
        {
            entity.ToView("V_UniqueDockerLabels");
        });

        modelBuilder.Entity<VUniqueProductDockerLabel>(entity =>
        {
            entity.ToView("V_UniqueProductDockerLabels");
        });

        modelBuilder.Entity<VerDirFailure>(entity =>
        {
            entity.HasKey(e => e.VerDirFailureId).HasName("PK_VerDirFailure");

            entity
                .HasOne(d => d.VerDir)
                .WithMany(p => p.VerDirFailures)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_VerDirFailure_VerDir");
        });

        modelBuilder.Entity<VerDirResult>(entity =>
        {
            entity.HasKey(e => e.VerDirId).HasName("PK_VerDir");

            entity
                .HasOne(d => d.BuildRecord)
                .WithMany(p => p.VerDirResults)
                .OnDelete(DeleteBehavior.ClientSetNull)
                .HasConstraintName("FK_VerDir_VerDir");
        });

        modelBuilder.Entity<Favorite>(entity =>
        {
            entity.HasOne(f => f.User).WithMany(u => u.Favorites).OnDelete(DeleteBehavior.Restrict);
            entity.HasOne(f => f.Product).WithMany(u => u.Favorites).OnDelete(DeleteBehavior.Restrict);
        });

        modelBuilder.Entity<ComponentConfig>().HasMany(c => c.WhitelistingExclusions).WithOne().HasForeignKey("ComponentConfigId");

        modelBuilder.Entity<ComponentConfig>().Navigation(c => c.WhitelistingExclusions);

        OnModelCreatingPartial(modelBuilder);
    }

    partial void OnModelCreatingPartial(ModelBuilder modelBuilder);
}

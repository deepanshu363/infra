using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("BuildMilestone", Name = "IX_BuildRecords_BuildMilestone")]
[Index("ComponentId", Name = "IX_BuildRecords_Component")]
[Index("BuildNumber", "ComponentId", "PackageNumber", Name = "IX_BuildRecords_BuildNumber_ComponentId")]
public partial class BuildRecord
{
    [Key]
    [Column("BuildRecordID")]
    public int BuildRecordId { get; set; }

    [Column("ProductID")]
    public int ProductId { get; set; }

    [Column("ComponentID")]
    public int ComponentId { get; set; }

    public int BuildNumber { get; set; }

    public int BuildMilestone { get; set; }

    [StringLength(500)]
    public string? Branch { get; set; }

    [StringLength(50)]
    public string TimeStamp { get; set; } = null!;

    [Column("BuildURL")]
    [StringLength(500)]
    public string BuildUrl { get; set; } = null!;

    [StringLength(500)]
    public string? BuildResult { get; set; }

    public string? BuildComment { get; set; }

    public int? OpenProjectDefects { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    [StringLength(250)]
    public string? KickOffComment { get; set; }

    [StringLength(100)]
    public string? UserInfo { get; set; }

    public int? RetainPermanently { get; set; }

    [StringLength(500)]
    public string? BugTrackingProjectName { get; set; }

    [StringLength(500)]
    public string? BugTrackingProjectVersion { get; set; }

    [StringLength(1500)]
    public string? BugTrackingComponents { get; set; }

    public int? CleanUpComplete { get; set; }

    [StringLength(100)]
    public string? Type { get; set; }

    public int? PackageNumber { get; set; }

    [StringLength(500)]
    public string? PackageType { get; set; }

    public int? BuildSystemNumber { get; set; }

    [StringLength(255)]
    public string? BuildSystemJobName { get; set; }

    public int? WhitelistingStatus { get; set; }

    public int? CreatedBy { get; set; }

    [Column("GUID")]
    [StringLength(36)]
    public string? Guid { get; set; }

    [Column("S3Copied")]
    public byte S3copied { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? UpdatedOn { get; set; }

    public int? UpdatedBy { get; set; }

    [StringLength(50)]
    public string? AvScanDatVersion { get; set; }

    [StringLength(30)]
    public string? AvScanStatus { get; set; }

    [StringLength(100)]
    public string? AvScanJobId { get; set; }

    public string? AvScanError { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? ScannedOn { get; set; }

    [InverseProperty("BuildRecord")]
    public virtual ICollection<Bom> Boms { get; set; } = new List<Bom>();

    [InverseProperty("BuildRecord")]
    public virtual BuildArtifactArtifactory? BuildArtifactArtifactory { get; set; }

    [InverseProperty("BuildRecord")]
    public virtual BuildArtifactFileshare? BuildArtifactFileshare { get; set; }

    [InverseProperty("BuildRecord")]
    public virtual ICollection<BuildLog> BuildLogs { get; set; } = new List<BuildLog>();

    [ForeignKey("BuildMilestone")]
    [InverseProperty("BuildRecords")]
    public virtual BuildMilestone BuildMilestoneNavigation { get; set; } = null!;

    [InverseProperty("BuildRecord")]
    public virtual ICollection<BuildMilestonesAction> BuildMilestonesActions { get; set; } = new List<BuildMilestonesAction>();

    [InverseProperty("BuildRecord")]
    public virtual ICollection<BuildMilestonesRecord> BuildMilestonesRecords { get; set; } = new List<BuildMilestonesRecord>();

    [InverseProperty("BuildRecord")]
    public virtual ICollection<BuildNode> BuildNodes { get; set; } = new List<BuildNode>();

    [InverseProperty("BuildRecord")]
    public virtual ICollection<BuildParameter> BuildParameters { get; set; } = new List<BuildParameter>();

    [InverseProperty("BuildRecord")]
    public virtual ICollection<BuildSigning> BuildSignings { get; set; } = new List<BuildSigning>();

    [InverseProperty("BuildRecord")]
    public virtual ICollection<BuildStep> BuildSteps { get; set; } = new List<BuildStep>();

    [InverseProperty("BuildRecord")]
    public virtual ICollection<CodeCoverageResult> CodeCoverageResults { get; set; } = new List<CodeCoverageResult>();

    [ForeignKey("ComponentId")]
    [InverseProperty("BuildRecords")]
    public virtual Component Component { get; set; } = null!;

    [InverseProperty("BuildRecord")]
    public virtual ICollection<CoverityResult> CoverityResults { get; set; } = new List<CoverityResult>();

    [ForeignKey("CreatedBy")]
    [InverseProperty("BuildRecordCreatedByNavigations")]
    public virtual User? CreatedByNavigation { get; set; }

    [InverseProperty("BuildRecord")]
    public virtual ICollection<InterOpTestRecord> InterOpTestRecords { get; set; } = new List<InterOpTestRecord>();

    [InverseProperty("BuildRecord")]
    public virtual ICollection<JiraDefect> JiraDefects { get; set; } = new List<JiraDefect>();

    [InverseProperty("BuildRecord")]
    public virtual ICollection<OrbitDependency> OrbitDependencyBuildRecords { get; set; } = new List<OrbitDependency>();

    [InverseProperty("DependencyBuildRecord")]
    public virtual ICollection<OrbitDependency> OrbitDependencyDependencyBuildRecords { get; set; } = new List<OrbitDependency>();

    [ForeignKey("ProductId")]
    [InverseProperty("BuildRecords")]
    public virtual Product Product { get; set; } = null!;

    [InverseProperty("BuildRecord")]
    public virtual ICollection<ProtexResult> ProtexResults { get; set; } = new List<ProtexResult>();

    [InverseProperty("BuildRecord")]
    public virtual ICollection<QwietAiScan> QwietAiScans { get; set; } = new List<QwietAiScan>();

    [InverseProperty("BuildRecord")]
    public virtual ICollection<ScannedArtifact> ScannedArtifacts { get; set; } = new List<ScannedArtifact>();

    [InverseProperty("BuildRecord")]
    public virtual ICollection<TestRecord> TestRecords { get; set; } = new List<TestRecord>();

    [ForeignKey("UpdatedBy")]
    [InverseProperty("BuildRecordUpdatedByNavigations")]
    public virtual User? UpdatedByNavigation { get; set; }

    [InverseProperty("BuildRecord")]
    public virtual ICollection<VerDirResult> VerDirResults { get; set; } = new List<VerDirResult>();

    [ForeignKey("WhitelistingStatus")]
    [InverseProperty("BuildRecords")]
    public virtual WhitelistingStatus? WhitelistingStatusNavigation { get; set; }
}

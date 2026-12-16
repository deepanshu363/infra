using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BuildSystemJob")]
[Index("Name", Name = "IX_BuildSystemJob_Name")]
[Index("ComponentConfigId", "Name", Name = "IX_BuildSystemJob_ShortNameProduct", IsUnique = true)]
public partial class BuildSystemJob
{
    [Key]
    public int Id { get; set; }

    [StringLength(255)]
    public string Name { get; set; } = null!;

    [StringLength(20)]
    public string Type { get; set; } = null!;

    public int? ComponentConfigId { get; set; }

    [StringLength(6)]
    public string? ScmProvider { get; set; }

    [StringLength(512)]
    public string? ScmIncludes { get; set; }

    [StringLength(1024)]
    public string? ScmScriptPath { get; set; }

    [StringLength(512)]
    public string? ScmExcludes { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? CreatedOn { get; set; }

    public int? CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? UpdatedOn { get; set; }

    public int? UpdatedBy { get; set; }

    public int? Active { get; set; }

    [StringLength(12)]
    public string? BuildForkTrust { get; set; }

    [Column("BuildOriginPRHead")]
    public bool BuildOriginPrhead { get; set; }

    [Column("BuildOriginPRMerge")]
    public bool BuildOriginPrmerge { get; set; }

    [Column("BuildForkPRHead")]
    public bool BuildForkPrhead { get; set; }

    [Column("BuildForkPRMerge")]
    public bool BuildForkPrmerge { get; set; }

    [StringLength(100)]
    public string RepoName { get; set; } = null!;

    [StringLength(40)]
    public string RepoOwner { get; set; } = null!;

    [StringLength(20)]
    public string? RemoteAuthToken { get; set; }

    [StringLength(1024)]
    public string? NoScmTriggerBranch { get; set; }

    public int GithubInstanceId { get; set; }

    [StringLength(8)]
    [Unicode(false)]
    public string ScmDiscovery { get; set; } = null!;

    [StringLength(50)]
    public string BranchBuildStrategy { get; set; } = null!;

    [ForeignKey("ComponentConfigId")]
    [InverseProperty("BuildSystemJobs")]
    public virtual ComponentConfig? ComponentConfig { get; set; }

    [ForeignKey("CreatedBy")]
    [InverseProperty("BuildSystemJobCreatedByNavigations")]
    public virtual User? CreatedByNavigation { get; set; }

    [ForeignKey("GithubInstanceId")]
    [InverseProperty("BuildSystemJobs")]
    public virtual GithubInstance GithubInstance { get; set; } = null!;

    [InverseProperty("BuildSystemJob")]
    public virtual ICollection<JobTriggerConfig> JobTriggerConfigs { get; set; } = new List<JobTriggerConfig>();

    [ForeignKey("UpdatedBy")]
    [InverseProperty("BuildSystemJobUpdatedByNavigations")]
    public virtual User? UpdatedByNavigation { get; set; }
}

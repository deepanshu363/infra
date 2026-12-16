using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class BuildMilestone
{
    [Key]
    public int BuildMilestoneId { get; set; }

    [StringLength(500)]
    public string BuildMilestoneName { get; set; } = null!;

    public int BuildMilestoneLevel { get; set; }

    public int PromotionState { get; set; }

    public int Searchable { get; set; }

    public int Active { get; set; }

    public int? CanRepeatMilestoneLevel { get; set; }

    [InverseProperty("NewBuildMilestone")]
    public virtual ICollection<BuildMilestonesRecord> BuildMilestonesRecordNewBuildMilestones { get; set; } =
        new List<BuildMilestonesRecord>();

    [InverseProperty("PreviousBuildMilestone")]
    public virtual ICollection<BuildMilestonesRecord> BuildMilestonesRecordPreviousBuildMilestones { get; set; } =
        new List<BuildMilestonesRecord>();

    [InverseProperty("BuildMilestoneNavigation")]
    public virtual ICollection<BuildRecord> BuildRecords { get; set; } = new List<BuildRecord>();

    [InverseProperty("BuildMilestone")]
    public virtual ICollection<JobTriggerConfig> JobTriggerConfigs { get; set; } = new List<JobTriggerConfig>();
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BuildMilestonesRecord")]
[Index("BuildRecordId", Name = "IX_BuildMilestoneRecord_BuildRecordId")]
[Index("CreatedOn", Name = "IX_BuildMilestonesRecord_CreatedOn")]
public partial class BuildMilestonesRecord
{
    [Key]
    public int BuildMilestonesRecordId { get; set; }

    public int BuildRecordId { get; set; }

    public int PreviousBuildMilestoneId { get; set; }

    public int NewBuildMilestoneId { get; set; }

    [StringLength(50)]
    public string Username { get; set; } = null!;

    public string? Comment { get; set; }

    [StringLength(50)]
    public string? Timestamp { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? CreatedOn { get; set; }

    [InverseProperty("BuildMilestonesRecord")]
    public virtual ICollection<BuildMilestonesAction> BuildMilestonesActions { get; set; } = new List<BuildMilestonesAction>();

    [ForeignKey("BuildRecordId")]
    [InverseProperty("BuildMilestonesRecords")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [ForeignKey("NewBuildMilestoneId")]
    [InverseProperty("BuildMilestonesRecordNewBuildMilestones")]
    public virtual BuildMilestone NewBuildMilestone { get; set; } = null!;

    [ForeignKey("PreviousBuildMilestoneId")]
    [InverseProperty("BuildMilestonesRecordPreviousBuildMilestones")]
    public virtual BuildMilestone PreviousBuildMilestone { get; set; } = null!;
}

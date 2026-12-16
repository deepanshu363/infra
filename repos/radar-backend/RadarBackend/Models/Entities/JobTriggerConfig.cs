using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("JobTriggerConfig")]
public partial class JobTriggerConfig
{
    [Key]
    public int Id { get; set; }

    [StringLength(100)]
    public string Name { get; set; } = null!;

    public int BuildMilestoneId { get; set; }

    public int? ComponentId { get; set; }

    public int BuildSystemJobId { get; set; }

    [StringLength(512)]
    public string? Branch { get; set; }

    public int ComponentConfigId { get; set; }

    [ForeignKey("BuildMilestoneId")]
    [InverseProperty("JobTriggerConfigs")]
    public virtual BuildMilestone BuildMilestone { get; set; } = null!;

    [ForeignKey("BuildSystemJobId")]
    [InverseProperty("JobTriggerConfigs")]
    public virtual BuildSystemJob BuildSystemJob { get; set; } = null!;

    [ForeignKey("ComponentId")]
    [InverseProperty("JobTriggerConfigs")]
    public virtual Component? Component { get; set; }

    [ForeignKey("ComponentConfigId")]
    [InverseProperty("JobTriggerConfigs")]
    public virtual ComponentConfig ComponentConfig { get; set; } = null!;

    [InverseProperty("JobTriggerConfig")]
    public virtual ICollection<JobTriggerParameter> JobTriggerParameters { get; set; } = new List<JobTriggerParameter>();
}

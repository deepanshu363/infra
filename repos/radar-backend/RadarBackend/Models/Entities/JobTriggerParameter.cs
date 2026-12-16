using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("JobTriggerParameter")]
public partial class JobTriggerParameter
{
    [Key]
    public int Id { get; set; }

    [StringLength(50)]
    public string Key { get; set; } = null!;

    public int JobTriggerConfigId { get; set; }

    [ForeignKey("JobTriggerConfigId")]
    [InverseProperty("JobTriggerParameters")]
    public virtual JobTriggerConfig JobTriggerConfig { get; set; } = null!;

    [InverseProperty("JobTriggerParameter")]
    public virtual ICollection<JobTriggerParameterValue> JobTriggerParameterValues { get; set; } = new List<JobTriggerParameterValue>();
}

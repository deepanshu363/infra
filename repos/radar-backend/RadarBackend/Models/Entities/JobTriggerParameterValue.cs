using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("JobTriggerParameterValue")]
public partial class JobTriggerParameterValue
{
    [Key]
    public int Id { get; set; }

    public int JobTriggerParameterId { get; set; }

    public int Seq { get; set; }

    [StringLength(255)]
    public string? Value { get; set; }

    public int JobParameterConfigId { get; set; }

    [ForeignKey("JobParameterConfigId")]
    [InverseProperty("JobTriggerParameterValues")]
    public virtual JobTriggerParameterConfig JobParameterConfig { get; set; } = null!;

    [ForeignKey("JobTriggerParameterId")]
    [InverseProperty("JobTriggerParameterValues")]
    public virtual JobTriggerParameter JobTriggerParameter { get; set; } = null!;
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("JobTriggerParameterConfig")]
public partial class JobTriggerParameterConfig
{
    [Key]
    public int Id { get; set; }

    [StringLength(50)]
    public string Name { get; set; } = null!;

    [StringLength(255)]
    public string Description { get; set; } = null!;

    [StringLength(20)]
    public string Type { get; set; } = null!;

    [StringLength(100)]
    public string? ColumnName { get; set; }

    [InverseProperty("JobParameterConfig")]
    public virtual ICollection<JobTriggerParameterValue> JobTriggerParameterValues { get; set; } = new List<JobTriggerParameterValue>();
}

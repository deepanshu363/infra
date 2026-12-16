using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class BuildStep
{
    [Key]
    public int BuildStepId { get; set; }

    public int BuildRecordId { get; set; }

    [StringLength(500)]
    [Unicode(false)]
    public string StepName { get; set; } = null!;

    [StringLength(500)]
    [Unicode(false)]
    public string StepResult { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime TimeStamp { get; set; }

    [ForeignKey("BuildRecordId")]
    [InverseProperty("BuildSteps")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;
}

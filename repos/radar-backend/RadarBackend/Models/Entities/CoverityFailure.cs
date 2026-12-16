using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("CoverityResultId", Name = "IX_CoverityFailures_ResultId")]
public partial class CoverityFailure
{
    [Key]
    public int CoverityFailureId { get; set; }

    public int CoverityResultId { get; set; }

    public int Cid { get; set; }

    [StringLength(500)]
    public string Severity { get; set; } = null!;

    [StringLength(500)]
    public string Classification { get; set; } = null!;

    [StringLength(500)]
    public string Impact { get; set; } = null!;

    public string File { get; set; } = null!;

    [StringLength(500)]
    public string Category { get; set; } = null!;

    [StringLength(1000)]
    public string Type { get; set; } = null!;

    [ForeignKey("CoverityResultId")]
    [InverseProperty("CoverityFailures")]
    public virtual CoverityResult CoverityResult { get; set; } = null!;
}

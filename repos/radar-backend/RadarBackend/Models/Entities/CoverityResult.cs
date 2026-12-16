using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("BuildRecordId", Name = "IX_CoverityResults_BuildRecordId")]
public partial class CoverityResult
{
    [Key]
    public int CoverityResultId { get; set; }

    public int BuildRecordId { get; set; }

    public int FilesAnalyzed { get; set; }

    [Column("TotalLOCAnalyzed")]
    public int TotalLocanalyzed { get; set; }

    public int FunctionsAnalyzed { get; set; }

    public int PathsAnalyzed { get; set; }

    [StringLength(50)]
    public string Duration { get; set; } = null!;

    [Column("URL")]
    [StringLength(500)]
    public string? Url { get; set; }

    public int NewDefectsFound { get; set; }

    public int? OutstandingDefects { get; set; }

    [StringLength(255)]
    public string BuildTarget { get; set; } = null!;

    [ForeignKey("BuildRecordId")]
    [InverseProperty("CoverityResults")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [InverseProperty("CoverityResult")]
    public virtual ICollection<CoverityFailure> CoverityFailures { get; set; } = new List<CoverityFailure>();
}

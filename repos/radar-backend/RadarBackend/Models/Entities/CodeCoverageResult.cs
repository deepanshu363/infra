using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("BuildRecordId", Name = "IX_CodeCoverageResults_BuildRecordId")]
public partial class CodeCoverageResult
{
    [Key]
    public int CodeCoverageResultId { get; set; }

    public int BuildRecordId { get; set; }

    [Column(TypeName = "decimal(6, 2)")]
    public decimal FunctionCoverage { get; set; }

    public int UncoveredFunctions { get; set; }

    [Column(TypeName = "decimal(6, 2)")]
    public decimal DecisionCoverage { get; set; }

    public int UncoveredDecision { get; set; }

    [StringLength(100)]
    public string CoverageType { get; set; } = null!;

    public int CoverageToolId { get; set; }

    [StringLength(20)]
    public string CoverageToolVersion { get; set; } = null!;

    [Column("URL")]
    [StringLength(1000)]
    public string? Url { get; set; }

    [ForeignKey("BuildRecordId")]
    [InverseProperty("CodeCoverageResults")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [ForeignKey("CoverageToolId")]
    [InverseProperty("CodeCoverageResults")]
    public virtual CodeCoverageTool CoverageTool { get; set; } = null!;
}

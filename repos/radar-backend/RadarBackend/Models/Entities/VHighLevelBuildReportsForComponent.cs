using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Keyless]
public partial class VHighLevelBuildReportsForComponent
{
    [Column("BuildRecordID")]
    public int BuildRecordId { get; set; }

    [Column(TypeName = "decimal(25, 6)")]
    public decimal Number { get; set; }

    [StringLength(100)]
    public string? Type { get; set; }

    [StringLength(500)]
    public string? Branch { get; set; }

    [Column("ComponentID")]
    public int ComponentId { get; set; }

    [StringLength(500)]
    public string Milestone { get; set; } = null!;

    [StringLength(500)]
    public string? Status { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime Created { get; set; }

    public int? OpenDefects { get; set; }

    [StringLength(255)]
    public string? JobName { get; set; }

    [StringLength(100)]
    public string? ComponentVersion { get; set; }

    [Column("ComponentConfigID")]
    public int ComponentConfigId { get; set; }

    public int? CoverityDefects { get; set; }

    public int? VerdirFailures { get; set; }

    public int? CoverageScans { get; set; }

    public int? ProtexScans { get; set; }

    [StringLength(50)]
    public string? TestResult { get; set; }

    [StringLength(50)]
    public string? InteropResult { get; set; }

    public int? QwietAiScans { get; set; }
}

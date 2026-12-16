using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class ProtexResult
{
    [Key]
    [Column("ID")]
    public int Id { get; set; }

    [Column("BuildRecordID")]
    public int BuildRecordId { get; set; }

    public int FilesAnalyzed { get; set; }

    public int FilesSkipped { get; set; }

    [Column("ProjectID")]
    [StringLength(255)]
    public string ProjectId { get; set; } = null!;

    [Column("PendingID")]
    public int PendingId { get; set; }

    [Column("URL")]
    [StringLength(255)]
    public string Url { get; set; } = null!;

    public int NoDiscoveries { get; set; }

    [StringLength(255)]
    public string RepoScanned { get; set; } = null!;

    public int DiscoveredComponents { get; set; }

    public int TotalComponents { get; set; }

    public int TotalLicenses { get; set; }

    public int PendingReview { get; set; }

    public int LicenseViolations { get; set; }

    [ForeignKey("BuildRecordId")]
    [InverseProperty("ProtexResults")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;
}

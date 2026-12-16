using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Keyless]
public partial class VBuildRecordWithComponentAndMilestoneInfo
{
    [Column("BuildRecordID")]
    public int BuildRecordId { get; set; }

    [Column("ProductID")]
    public int ProductId { get; set; }

    [Column("ComponentID")]
    public int ComponentId { get; set; }

    [StringLength(26)]
    public string ComponentName { get; set; } = null!;

    [StringLength(100)]
    public string? ComponentVersion { get; set; }

    public int BuildNumber { get; set; }

    [StringLength(100)]
    public string? Type { get; set; }

    public int? PackageNumber { get; set; }

    [StringLength(500)]
    public string? PackageType { get; set; }

    public int? BuildSystemNumber { get; set; }

    [StringLength(500)]
    public string BuildMilestoneName { get; set; } = null!;

    public int BuildMilestoneId { get; set; }

    public int PromotionState { get; set; }

    [StringLength(500)]
    public string? Branch { get; set; }

    [StringLength(50)]
    public string TimeStamp { get; set; } = null!;

    [Column("BuildURL")]
    [StringLength(500)]
    public string BuildUrl { get; set; } = null!;

    [Column("ArtifactoryURL")]
    public string? ArtifactoryUrl { get; set; }

    [StringLength(500)]
    public string? BuildResult { get; set; }

    public string? BuildComment { get; set; }

    public int? OpenProjectDefects { get; set; }

    [StringLength(250)]
    public string? KickOffComment { get; set; }

    [StringLength(50)]
    public string? UserInfo { get; set; }

    public int? RetainPermanently { get; set; }

    public int? WhitelistingStatus { get; set; }

    [Column("S3Copied")]
    public byte S3copied { get; set; }

    public int? WhitelistingPromotionState { get; set; }

    [Column("S3PromotionState")]
    public int? S3promotionState { get; set; }
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BuildArtifactArtifactory")]
public partial class BuildArtifactArtifactory
{
    [Key]
    [Column("BuildRecordID")]
    public int BuildRecordId { get; set; }

    [Column("ArtifactoryURL")]
    public string? ArtifactoryUrl { get; set; }

    [Column("ArtifactoryBuildURL")]
    public string ArtifactoryBuildUrl { get; set; } = null!;

    public string ArtifactsRoot { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int CreatedBy { get; set; }

    public int ArtifactoryInstanceId { get; set; }

    [ForeignKey("ArtifactoryInstanceId")]
    [InverseProperty("BuildArtifactArtifactories")]
    public virtual ArtifactoryInstance ArtifactoryInstance { get; set; } = null!;

    [ForeignKey("BuildRecordId")]
    [InverseProperty("BuildArtifactArtifactory")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [ForeignKey("CreatedBy")]
    [InverseProperty("BuildArtifactArtifactories")]
    public virtual User CreatedByNavigation { get; set; } = null!;
}

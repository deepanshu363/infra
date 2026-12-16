using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("ArtifactoryDependency")]
public partial class ArtifactoryDependency
{
    [Key]
    public int Id { get; set; }

    public int BomId { get; set; }

    public string Root { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime Timestamp { get; set; }

    public int ArtifactoryInstanceId { get; set; }

    [InverseProperty("ArtifactoryDependency")]
    public virtual ICollection<ArtifactoryDependencyFile> ArtifactoryDependencyFiles { get; set; } = new List<ArtifactoryDependencyFile>();

    [ForeignKey("ArtifactoryInstanceId")]
    [InverseProperty("ArtifactoryDependencies")]
    public virtual ArtifactoryInstance ArtifactoryInstance { get; set; } = null!;

    [ForeignKey("BomId")]
    [InverseProperty("ArtifactoryDependencies")]
    public virtual Bom Bom { get; set; } = null!;
}

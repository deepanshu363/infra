using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("ArtifactoryDependencyFile")]
public partial class ArtifactoryDependencyFile
{
    [Key]
    public int Id { get; set; }

    public int ArtifactoryDependencyId { get; set; }

    public string Name { get; set; } = null!;

    [ForeignKey("ArtifactoryDependencyId")]
    [InverseProperty("ArtifactoryDependencyFiles")]
    public virtual ArtifactoryDependency ArtifactoryDependency { get; set; } = null!;
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("ArtifactoryInstance")]
public partial class ArtifactoryInstance
{
    [Key]
    public int Id { get; set; }

    [StringLength(20)]
    public string Name { get; set; } = null!;

    [StringLength(100)]
    public string Url { get; set; } = null!;

    [StringLength(35)]
    public string CredentialId { get; set; } = null!;

    public bool Active { get; set; }

    [StringLength(100)]
    public string Domain { get; set; } = null!;

    [StringLength(100)]
    public string BuildUrlFormat { get; set; } = null!;

    [InverseProperty("ArtifactoryInstance")]
    public virtual ICollection<ArtifactoryDependency> ArtifactoryDependencies { get; set; } = new List<ArtifactoryDependency>();

    [InverseProperty("ArtifactoryInstance")]
    public virtual ICollection<BuildArtifactArtifactory> BuildArtifactArtifactories { get; set; } = new List<BuildArtifactArtifactory>();

    [InverseProperty("LfsArtifactoryInstanceNavigation")]
    public virtual ICollection<CodeExport> CodeExports { get; set; } = new List<CodeExport>();
}

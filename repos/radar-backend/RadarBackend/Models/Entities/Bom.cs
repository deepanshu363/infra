using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BOM")]
public partial class Bom
{
    [Key]
    public int BomId { get; set; }

    public int BuildRecordId { get; set; }

    [StringLength(200)]
    public string BomType { get; set; } = null!;

    [StringLength(50)]
    public string BuildSystem { get; set; } = null!;

    [StringLength(50)]
    public string BuildSystemVersion { get; set; } = null!;

    [StringLength(50)]
    public string? AntiVirusDatVer { get; set; }

    public int? BomLocked { get; set; }

    public int? EcmMockMasterRecordId { get; set; }

    public int? OriginalIdentifier { get; set; }

    [InverseProperty("Bom")]
    public virtual ICollection<ArtifactoryDependency> ArtifactoryDependencies { get; set; } = new List<ArtifactoryDependency>();

    [ForeignKey("BuildRecordId")]
    [InverseProperty("Boms")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [InverseProperty("Bom")]
    public virtual ICollection<CodeExport> CodeExports { get; set; } = new List<CodeExport>();

    [InverseProperty("Bom")]
    public virtual ICollection<EcmDependency> EcmDependencies { get; set; } = new List<EcmDependency>();

    [InverseProperty("Bom")]
    public virtual ICollection<EcmMasterRecord> EcmMasterRecords { get; set; } = new List<EcmMasterRecord>();

    [InverseProperty("Bom")]
    public virtual ICollection<OrbitDependency> OrbitDependencies { get; set; } = new List<OrbitDependency>();

    [InverseProperty("Bom")]
    public virtual ICollection<SymbolTransaction> SymbolTransactions { get; set; } = new List<SymbolTransaction>();
}

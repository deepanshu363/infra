using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class CodeExport
{
    [Key]
    public int CodeExportId { get; set; }

    public int? BomId { get; set; }

    [StringLength(200)]
    public string BomType { get; set; } = null!;

    [StringLength(50)]
    public string ScmType { get; set; } = null!;

    [StringLength(50)]
    public string ScmVersion { get; set; } = null!;

    [StringLength(50)]
    public string ScmProtocol { get; set; } = null!;

    public string ScmServer { get; set; } = null!;

    [StringLength(100)]
    public string Credential { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime TimeStamp { get; set; }

    [StringLength(200)]
    public string? LfsRepository { get; set; }

    public int? LfsArtifactoryInstance { get; set; }

    public int SourceCodeId { get; set; }

    [StringLength(255)]
    public string? ScmBranch { get; set; }

    [ForeignKey("BomId")]
    [InverseProperty("CodeExports")]
    public virtual Bom? Bom { get; set; }

    [ForeignKey("LfsArtifactoryInstance")]
    [InverseProperty("CodeExports")]
    public virtual ArtifactoryInstance? LfsArtifactoryInstanceNavigation { get; set; }

    [ForeignKey("SourceCodeId")]
    [InverseProperty("CodeExports")]
    public virtual SourceCode SourceCode { get; set; } = null!;
}

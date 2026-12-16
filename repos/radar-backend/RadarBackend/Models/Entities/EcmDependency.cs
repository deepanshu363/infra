using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class EcmDependency
{
    [Key]
    public int EcmDependencyId { get; set; }

    public int? BomId { get; set; }

    [StringLength(200)]
    public string BomType { get; set; } = null!;

    [StringLength(50)]
    public string EcmMasterId { get; set; } = null!;

    [StringLength(200)]
    public string EcmProjectName { get; set; } = null!;

    public int EcmBuildNumber { get; set; }

    public int? EcmPackageNumber { get; set; }

    [StringLength(50)]
    public string EcmVersion { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime TimeStamp { get; set; }

    [ForeignKey("BomId")]
    [InverseProperty("EcmDependencies")]
    public virtual Bom? Bom { get; set; }
}

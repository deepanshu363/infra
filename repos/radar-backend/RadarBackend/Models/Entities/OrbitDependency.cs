using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class OrbitDependency
{
    [Key]
    public int OrbitDependencyId { get; set; }

    public int? BomId { get; set; }

    public int BuildRecordId { get; set; }

    [StringLength(200)]
    public string BomType { get; set; } = null!;

    public int DependencyBuildRecordId { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime TimeStamp { get; set; }

    [ForeignKey("BomId")]
    [InverseProperty("OrbitDependencies")]
    public virtual Bom? Bom { get; set; }

    [ForeignKey("BuildRecordId")]
    [InverseProperty("OrbitDependencyBuildRecords")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [ForeignKey("DependencyBuildRecordId")]
    [InverseProperty("OrbitDependencyDependencyBuildRecords")]
    public virtual BuildRecord DependencyBuildRecord { get; set; } = null!;
}

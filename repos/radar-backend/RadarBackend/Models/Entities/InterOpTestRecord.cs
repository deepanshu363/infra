using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("InterOpTestRecord")]
[Index("BuildRecordId", Name = "IX_InterOpTestRecord_BuildRecord")]
public partial class InterOpTestRecord
{
    [Key]
    public int Id { get; set; }

    public int BuildRecordId { get; set; }

    [StringLength(50)]
    public string Platform { get; set; } = null!;

    [StringLength(50)]
    public string Architecture { get; set; } = null!;

    [Column("URL")]
    [StringLength(1000)]
    public string Url { get; set; } = null!;

    [StringLength(50)]
    public string Result { get; set; } = null!;

    [StringLength(100)]
    public string Type { get; set; } = null!;

    [ForeignKey("BuildRecordId")]
    [InverseProperty("InterOpTestRecords")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [InverseProperty("InterOpTestRecord")]
    public virtual ICollection<InterOpTestSuite> InterOpTestSuites { get; set; } = new List<InterOpTestSuite>();
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("InterOpTestSuite")]
public partial class InterOpTestSuite
{
    [Key]
    public int Id { get; set; }

    public int InterOpTestRecordId { get; set; }

    [StringLength(500)]
    public string Name { get; set; } = null!;

    public int TotalNumberOfTests { get; set; }

    public int Passed { get; set; }

    public int Failed { get; set; }

    [StringLength(50)]
    public string Result { get; set; } = null!;

    [ForeignKey("InterOpTestRecordId")]
    [InverseProperty("InterOpTestSuites")]
    public virtual InterOpTestRecord InterOpTestRecord { get; set; } = null!;
}

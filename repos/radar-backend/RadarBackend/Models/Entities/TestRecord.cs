using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("BuildRecordId", Name = "IX_TestRecords_BuildRecordId")]
public partial class TestRecord
{
    [Key]
    public int TestRecordId { get; set; }

    public int BuildRecordId { get; set; }

    [StringLength(100)]
    public string TestType { get; set; } = null!;

    [StringLength(50)]
    public string? Platform { get; set; }

    [StringLength(50)]
    public string? Architecture { get; set; }

    [Column("URL")]
    [StringLength(1000)]
    public string? Url { get; set; }

    [StringLength(50)]
    public string? Result { get; set; }

    [ForeignKey("BuildRecordId")]
    [InverseProperty("TestRecords")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [InverseProperty("TestRecord")]
    public virtual ICollection<TestSuite> TestSuites { get; set; } = new List<TestSuite>();
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("TestRecordId", Name = "IX_TestSuites", AllDescending = true)]
public partial class TestSuite
{
    [Key]
    public int TestSuiteId { get; set; }

    public int TestRecordId { get; set; }

    [StringLength(500)]
    public string TestSuiteName { get; set; } = null!;

    public int TotalNumberOfTests { get; set; }

    [InverseProperty("TestSuite")]
    public virtual ICollection<TestCaseResult> TestCaseResults { get; set; } = new List<TestCaseResult>();

    [ForeignKey("TestRecordId")]
    [InverseProperty("TestSuites")]
    public virtual TestRecord TestRecord { get; set; } = null!;
}

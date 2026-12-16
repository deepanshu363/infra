using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("TestSuiteId", Name = "IX_TestCaseResults", AllDescending = true)]
public partial class TestCaseResult
{
    [Key]
    public int TestResultId { get; set; }

    public int TestSuiteId { get; set; }

    [StringLength(1000)]
    public string Name { get; set; } = null!;

    [StringLength(100)]
    public string Result { get; set; } = null!;

    [ForeignKey("TestSuiteId")]
    [InverseProperty("TestCaseResults")]
    public virtual TestSuite TestSuite { get; set; } = null!;
}

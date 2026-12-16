using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("CodeCoverageToolName", Name = "IX_CodeCoverageTools_Name", IsUnique = true)]
public partial class CodeCoverageTool
{
    [Key]
    public int CodeCoverageToolId { get; set; }

    [StringLength(20)]
    public string CodeCoverageToolName { get; set; } = null!;

    [Column("isActive")]
    public int IsActive { get; set; }

    [InverseProperty("CoverageTool")]
    public virtual ICollection<CodeCoverageResult> CodeCoverageResults { get; set; } = new List<CodeCoverageResult>();
}

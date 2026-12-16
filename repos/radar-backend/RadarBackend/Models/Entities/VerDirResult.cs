using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("BuildRecordId", Name = "IX_VerDirResults_BuildRecordId")]
public partial class VerDirResult
{
    [Key]
    public int VerDirId { get; set; }

    public int BuildRecordId { get; set; }

    public int BuildNumber { get; set; }

    public int FileAnalyzed { get; set; }

    public int FailureCount { get; set; }

    [StringLength(50)]
    public string Status { get; set; } = null!;

    [ForeignKey("BuildRecordId")]
    [InverseProperty("VerDirResults")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [InverseProperty("VerDir")]
    public virtual ICollection<VerDirFailure> VerDirFailures { get; set; } = new List<VerDirFailure>();
}

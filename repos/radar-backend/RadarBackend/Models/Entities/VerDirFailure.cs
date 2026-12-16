using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class VerDirFailure
{
    [Key]
    public int VerDirFailureId { get; set; }

    public int VerDirId { get; set; }

    [StringLength(2000)]
    public string FilePath { get; set; } = null!;

    [StringLength(1000)]
    public string Error { get; set; } = null!;

    [ForeignKey("VerDirId")]
    [InverseProperty("VerDirFailures")]
    public virtual VerDirResult VerDir { get; set; } = null!;
}

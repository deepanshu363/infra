using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class JiraDefect
{
    [Key]
    public int JiraDefectId { get; set; }

    [StringLength(50)]
    public string JiraKey { get; set; } = null!;

    public int BuildRecordId { get; set; }

    [StringLength(255)]
    public string Title { get; set; } = null!;

    [StringLength(500)]
    public string? Components { get; set; }

    [StringLength(50)]
    public string? Priority { get; set; }

    [StringLength(255)]
    public string? Status { get; set; }

    [StringLength(500)]
    public string? Link { get; set; }

    [ForeignKey("BuildRecordId")]
    [InverseProperty("JiraDefects")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;
}

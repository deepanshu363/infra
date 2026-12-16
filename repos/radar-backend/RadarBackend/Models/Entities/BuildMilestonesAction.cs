using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BuildMilestonesAction")]
public partial class BuildMilestonesAction
{
    [Key]
    public int Id { get; set; }

    public int BuildMilestonesRecordId { get; set; }

    public int? BuildRecordId { get; set; }

    [StringLength(100)]
    public string Name { get; set; } = null!;

    [StringLength(10)]
    public string Type { get; set; } = null!;

    public string Message { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime Timestamp { get; set; }

    [ForeignKey("BuildMilestonesRecordId")]
    [InverseProperty("BuildMilestonesActions")]
    public virtual BuildMilestonesRecord BuildMilestonesRecord { get; set; } = null!;

    [ForeignKey("BuildRecordId")]
    [InverseProperty("BuildMilestonesActions")]
    public virtual BuildRecord? BuildRecord { get; set; }
}

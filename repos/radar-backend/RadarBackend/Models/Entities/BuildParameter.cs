using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("BuildRecordId", Name = "IX_BuildParameters_BuildRecord")]
[Index("BuildRecordId", "Name", Name = "IX_BuildParameters_Unique", IsUnique = true)]
public partial class BuildParameter
{
    [Key]
    public int Id { get; set; }

    public int BuildRecordId { get; set; }

    [StringLength(100)]
    public string Name { get; set; } = null!;

    public string? Value { get; set; }

    [ForeignKey("BuildRecordId")]
    [InverseProperty("BuildParameters")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;
}

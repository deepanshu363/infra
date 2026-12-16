using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BuildConfigurationValuesAuditLog")]
public partial class BuildConfigurationValuesAuditLog
{
    [Key]
    public int Id { get; set; }

    public int ValueId { get; set; }

    [StringLength(50)]
    public string Key { get; set; } = null!;

    [StringLength(1000)]
    public string? Value { get; set; }

    [StringLength(100)]
    public string Description { get; set; } = null!;

    public int CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedAt { get; set; }

    public int UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedAt { get; set; }

    [StringLength(6)]
    public string Action { get; set; } = null!;

    [StringLength(128)]
    public string DbUser { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime Timestamp { get; set; }
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BuildConfigurationGroupValueAuditLog")]
public partial class BuildConfigurationGroupValueAuditLog
{
    [Key]
    public int Id { get; set; }

    public int GroupValueId { get; set; }

    public int GroupId { get; set; }

    public int ValueId { get; set; }

    [StringLength(6)]
    public string Action { get; set; } = null!;

    [StringLength(128)]
    public string DbUser { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime Timestamp { get; set; }
}

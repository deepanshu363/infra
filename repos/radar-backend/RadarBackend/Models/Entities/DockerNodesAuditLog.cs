using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("DockerNodesAuditLog")]
public partial class DockerNodesAuditLog
{
    [Key]
    public int Id { get; set; }

    public int DockerNodesId { get; set; }

    [StringLength(10)]
    [Unicode(false)]
    public string Key { get; set; } = null!;

    [StringLength(100)]
    [Unicode(false)]
    public string Name { get; set; } = null!;

    [Unicode(false)]
    public string Description { get; set; } = null!;

    [StringLength(6)]
    public string Action { get; set; } = null!;

    [StringLength(128)]
    public string DbUser { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime Timestamp { get; set; }
}

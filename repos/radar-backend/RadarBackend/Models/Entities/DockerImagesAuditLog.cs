using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("DockerImagesAuditLog")]
public partial class DockerImagesAuditLog
{
    [Key]
    public int Id { get; set; }

    public int DockerImagesId { get; set; }

    public int? ProductId { get; set; }

    [StringLength(200)]
    public string Image { get; set; } = null!;

    public int Node { get; set; }

    public bool Is64Bit { get; set; }

    public int CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedOn { get; set; }

    [StringLength(6)]
    public string Action { get; set; } = null!;

    [StringLength(128)]
    public string DbUser { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime Timestamp { get; set; }
}

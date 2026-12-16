using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BuildSigning")]
public partial class BuildSigning
{
    [Key]
    public int Id { get; set; }

    public string FileName { get; set; } = null!;

    [Column("BuildRecordID")]
    public int BuildRecordId { get; set; }

    [StringLength(100)]
    public string CertificateIdentity { get; set; } = null!;

    [StringLength(50)]
    public string Tool { get; set; } = null!;

    [StringLength(10)]
    public string Status { get; set; } = null!;

    public string? Message { get; set; }

    [StringLength(100)]
    public string? TimestampServer { get; set; }

    public int BuildNode { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime Timestamp { get; set; }

    [ForeignKey("BuildNode")]
    [InverseProperty("BuildSignings")]
    public virtual BuildNode BuildNodeNavigation { get; set; } = null!;

    [ForeignKey("BuildRecordId")]
    [InverseProperty("BuildSignings")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;
}

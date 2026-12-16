using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BuildNode")]
[Index("BuildRecordId", "Name", "Seq", Name = "IX_BuildNode_BuildNameSeq", IsUnique = true)]
[Index("BuildRecordId", Name = "IX_BuildNode_BuildRecordId")]
public partial class BuildNode
{
    [Key]
    public int Id { get; set; }

    [StringLength(255)]
    public string Name { get; set; } = null!;

    public int BuildRecordId { get; set; }

    [StringLength(50)]
    public string? AntiVirusDatVer { get; set; }

    [Column("AVScanStatus")]
    [StringLength(20)]
    public string? AvscanStatus { get; set; }

    public int? Seq { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? CreatedOn { get; set; }

    public int? CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? UpdatedOn { get; set; }

    public int? UpdatedBy { get; set; }

    [Column("jobGuid")]
    [StringLength(36)]
    public string? JobGuid { get; set; }

    [StringLength(50)]
    public string? NodeLabel { get; set; }

    [StringLength(50)]
    public string? GuestNodeLabel { get; set; }

    [StringLength(255)]
    public string? GuestImage { get; set; }

    [ForeignKey("BuildRecordId")]
    [InverseProperty("BuildNodes")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [InverseProperty("BuildNodeNavigation")]
    public virtual ICollection<BuildSigning> BuildSignings { get; set; } = new List<BuildSigning>();

    [ForeignKey("CreatedBy")]
    [InverseProperty("BuildNodeCreatedByNavigations")]
    public virtual User? CreatedByNavigation { get; set; }

    [ForeignKey("UpdatedBy")]
    [InverseProperty("BuildNodeUpdatedByNavigations")]
    public virtual User? UpdatedByNavigation { get; set; }
}

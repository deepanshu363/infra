using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BuildArtifactFileshare")]
public partial class BuildArtifactFileshare
{
    [Key]
    [Column("BuildRecordID")]
    public int BuildRecordId { get; set; }

    [StringLength(250)]
    public string Server { get; set; } = null!;

    public string RelativePath { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int CreatedBy { get; set; }

    [ForeignKey("BuildRecordId")]
    [InverseProperty("BuildArtifactFileshare")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;

    [ForeignKey("CreatedBy")]
    [InverseProperty("BuildArtifactFileshares")]
    public virtual User CreatedByNavigation { get; set; } = null!;
}

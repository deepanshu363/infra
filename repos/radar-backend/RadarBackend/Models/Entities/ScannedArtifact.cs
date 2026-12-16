using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("BuildRecordId", Name = "IX_ScannedArtifacts_BuildRecordId")]
public partial class ScannedArtifact
{
    [Key]
    public int Id { get; set; }

    public int BuildRecordId { get; set; }

    public string Path { get; set; } = null!;

    [StringLength(64)]
    [Unicode(false)]
    public string Checksum { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedOn { get; set; }

    [ForeignKey("BuildRecordId")]
    [InverseProperty("ScannedArtifacts")]
    public virtual BuildRecord BuildRecord { get; set; } = null!;
}

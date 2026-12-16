using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("Name", Name = "UQ_BuildSystem_Name", IsUnique = true)]
public partial class BuildSystem
{
    [Key]
    public int Id { get; set; }

    [StringLength(50)]
    public string Name { get; set; } = null!;

    [StringLength(100)]
    public string Description { get; set; } = null!;

    public int CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedAt { get; set; }

    public int UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedAt { get; set; }

    [InverseProperty("BuildSystem")]
    public virtual ICollection<BuildSystemsMapping> BuildSystemsMappings { get; set; } = new List<BuildSystemsMapping>();

    [ForeignKey("CreatedBy")]
    [InverseProperty("BuildSystemCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [ForeignKey("UpdatedBy")]
    [InverseProperty("BuildSystemUpdatedByNavigations")]
    public virtual User UpdatedByNavigation { get; set; } = null!;
}

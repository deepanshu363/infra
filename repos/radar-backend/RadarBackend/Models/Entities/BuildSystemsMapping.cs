using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class BuildSystemsMapping
{
    [Key]
    public int Id { get; set; }

    [StringLength(50)]
    public string Value { get; set; } = null!;

    [StringLength(50)]
    public string ProductName { get; set; } = null!;

    [StringLength(50)]
    public string ComponentName { get; set; } = null!;

    [StringLength(100)]
    public string? Description { get; set; }

    [Column("BuildSystemID")]
    public int BuildSystemId { get; set; }

    public int CreatedBy { get; set; }

    public DateOnly CreatedAt { get; set; }

    public int UpdatedBy { get; set; }

    public DateOnly UpdatedAt { get; set; }

    [ForeignKey("BuildSystemId")]
    [InverseProperty("BuildSystemsMappings")]
    public virtual BuildSystem BuildSystem { get; set; } = null!;

    [ForeignKey("CreatedBy")]
    [InverseProperty("BuildSystemsMappingCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [ForeignKey("UpdatedBy")]
    [InverseProperty("BuildSystemsMappingUpdatedByNavigations")]
    public virtual User UpdatedByNavigation { get; set; } = null!;
}

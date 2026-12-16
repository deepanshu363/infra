using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("Key", Name = "IX_BuildConfigurationValues_Key", IsUnique = true)]
public partial class BuildConfigurationValue
{
    [Key]
    public int Id { get; set; }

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

    [InverseProperty("ValueNavigation")]
    public virtual ICollection<BuildConfigurationGroupValue> BuildConfigurationGroupValues { get; set; } =
        new List<BuildConfigurationGroupValue>();

    [ForeignKey("CreatedBy")]
    [InverseProperty("BuildConfigurationValueCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [ForeignKey("UpdatedBy")]
    [InverseProperty("BuildConfigurationValueUpdatedByNavigations")]
    public virtual User UpdatedByNavigation { get; set; } = null!;
}

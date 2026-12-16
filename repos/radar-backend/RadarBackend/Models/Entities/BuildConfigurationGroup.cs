using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("Name", Name = "IX_BuildConfigurationGroups_Name", IsUnique = true)]
public partial class BuildConfigurationGroup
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

    [InverseProperty("GroupNavigation")]
    public virtual ICollection<BuildConfigurationGroupValue> BuildConfigurationGroupValues { get; set; } =
        new List<BuildConfigurationGroupValue>();

    [ForeignKey("CreatedBy")]
    [InverseProperty("BuildConfigurationGroupCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [ForeignKey("UpdatedBy")]
    [InverseProperty("BuildConfigurationGroupUpdatedByNavigations")]
    public virtual User UpdatedByNavigation { get; set; } = null!;
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("MilestoneActionConfig")]
[Index("Name", Name = "UC_MilestoneAction_Name", IsUnique = true)]
public partial class MilestoneActionConfig
{
    [Key]
    public int Id { get; set; }

    [StringLength(30)]
    public string Name { get; set; } = null!;

    [StringLength(100)]
    public string Description { get; set; } = null!;

    [StringLength(100)]
    public string ClassInfo { get; set; } = null!;

    public int MinPromotionState { get; set; }

    public int CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedOn { get; set; }

    [ForeignKey("CreatedBy")]
    [InverseProperty("MilestoneActionConfigCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [ForeignKey("UpdatedBy")]
    [InverseProperty("MilestoneActionConfigUpdatedByNavigations")]
    public virtual User UpdatedByNavigation { get; set; } = null!;
}

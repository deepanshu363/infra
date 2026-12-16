using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class Component
{
    [Key]
    [Column("ComponentID")]
    public int ComponentId { get; set; }

    [StringLength(100)]
    public string ComponentVersion { get; set; } = null!;

    [Column("ProductID")]
    public int ProductId { get; set; }

    public int? Active { get; set; }

    public int? CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? CreatedOn { get; set; }

    public int? UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? UpdatedOn { get; set; }

    public int ComponentConfigId { get; set; }

    public int? NextBuildNumber { get; set; }

    [InverseProperty("Component")]
    public virtual ICollection<BuildRecord> BuildRecords { get; set; } = new List<BuildRecord>();

    [ForeignKey("ComponentConfigId")]
    [InverseProperty("Components")]
    public virtual ComponentConfig ComponentConfig { get; set; } = null!;

    [ForeignKey("CreatedBy")]
    [InverseProperty("ComponentCreatedByNavigations")]
    public virtual User? CreatedByNavigation { get; set; }

    [InverseProperty("Component")]
    public virtual ICollection<JobTriggerConfig> JobTriggerConfigs { get; set; } = new List<JobTriggerConfig>();

    [ForeignKey("ProductId")]
    [InverseProperty("Components")]
    public virtual Product Product { get; set; } = null!;

    [ForeignKey("UpdatedBy")]
    [InverseProperty("ComponentUpdatedByNavigations")]
    public virtual User? UpdatedByNavigation { get; set; }
}

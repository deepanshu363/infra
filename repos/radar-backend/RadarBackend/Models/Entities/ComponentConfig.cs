using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("ComponentConfig")]
[Index("LongName", Name = "IX_ComponentConfig_LongName")]
[Index("ProductId", Name = "IX_ComponentConfig_ProductId")]
[Index("ShortName", Name = "IX_ComponentConfig_ShortName")]
[Index("ShortName", "ProductId", Name = "IX_ComponentConfig_ShortNameProduct", IsUnique = true)]
public partial class ComponentConfig
{
    [Key]
    public int Id { get; set; }

    [StringLength(255)]
    public string ShortName { get; set; } = null!;

    [StringLength(255)]
    public string LongName { get; set; } = null!;

    public int ProductId { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? CreatedOn { get; set; }

    public int? CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? UpdatedOn { get; set; }

    public int? UpdatedBy { get; set; }

    public bool Active { get; set; }

    public int? WhitelistingPromotionState { get; set; }
    public IEnumerable<ComponentConfigWhitelistingExclusions>? WhitelistingExclusions { get; set; } =
        new List<ComponentConfigWhitelistingExclusions>();

    [InverseProperty("ComponentConfig")]
    public virtual ICollection<BuildSystemJob> BuildSystemJobs { get; set; } = new List<BuildSystemJob>();

    [InverseProperty("ComponentConfig")]
    public virtual ICollection<Component> Components { get; set; } = new List<Component>();

    [ForeignKey("CreatedBy")]
    [InverseProperty("ComponentConfigCreatedByNavigations")]
    public virtual User? CreatedByNavigation { get; set; }

    [InverseProperty("ComponentConfig")]
    public virtual ICollection<JobTriggerConfig> JobTriggerConfigs { get; set; } = new List<JobTriggerConfig>();

    [ForeignKey("ProductId")]
    [InverseProperty("ComponentConfigs")]
    public virtual Product Product { get; set; } = null!;

    [ForeignKey("UpdatedBy")]
    [InverseProperty("ComponentConfigUpdatedByNavigations")]
    public virtual User? UpdatedByNavigation { get; set; }
}

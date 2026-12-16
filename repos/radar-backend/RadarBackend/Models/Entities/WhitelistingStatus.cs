using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("WhitelistingStatus")]
public partial class WhitelistingStatus
{
    [Key]
    public int Id { get; set; }

    [StringLength(50)]
    public string Name { get; set; } = null!;

    public int PromotionState { get; set; }

    public int NextMaxPromotionState { get; set; }

    [InverseProperty("WhitelistingStatusNavigation")]
    public virtual ICollection<BuildRecord> BuildRecords { get; set; } = new List<BuildRecord>();
}

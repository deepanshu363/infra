using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("SigningType")]
[Index("Name", Name = "UC_Type_Name", IsUnique = true)]
public partial class SigningType
{
    [Key]
    public int Id { get; set; }

    [StringLength(20)]
    public string Name { get; set; } = null!;

    [StringLength(500)]
    public string Description { get; set; } = null!;

    [StringLength(20)]
    public string HostedOn { get; set; } = null!;

    public bool FileDifference { get; set; }

    public int SigningServiceId { get; set; }

    public int CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedOn { get; set; }

    [ForeignKey("CreatedBy")]
    [InverseProperty("SigningTypeCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [ForeignKey("SigningServiceId")]
    [InverseProperty("SigningTypes")]
    public virtual SigningService SigningService { get; set; } = null!;

    [InverseProperty("SigningType")]
    public virtual ICollection<SigningTypeConfig> SigningTypeConfigs { get; set; } = new List<SigningTypeConfig>();

    [ForeignKey("UpdatedBy")]
    [InverseProperty("SigningTypeUpdatedByNavigations")]
    public virtual User UpdatedByNavigation { get; set; } = null!;
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("SigningService")]
[Index("Name", Name = "UC_Service_Name", IsUnique = true)]
public partial class SigningService
{
    [Key]
    public int Id { get; set; }

    [StringLength(20)]
    public string Name { get; set; } = null!;

    [StringLength(100)]
    public string Url { get; set; } = null!;

    [StringLength(500)]
    public string Description { get; set; } = null!;

    public int CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedOn { get; set; }

    public bool IsCloud { get; set; }

    [ForeignKey("CreatedBy")]
    [InverseProperty("SigningServiceCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [InverseProperty("SigningService")]
    public virtual ICollection<SigningType> SigningTypes { get; set; } = new List<SigningType>();

    [ForeignKey("UpdatedBy")]
    [InverseProperty("SigningServiceUpdatedByNavigations")]
    public virtual User UpdatedByNavigation { get; set; } = null!;
}

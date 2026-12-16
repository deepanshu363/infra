using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("SigningTypeConfig")]
[Index("Name", "CustomCert", "SigningTypeId", Name = "UC_SignConfig_NameTypeCustomCert", IsUnique = true)]
public partial class SigningTypeConfig
{
    [Key]
    public int Id { get; set; }

    [StringLength(30)]
    public string Name { get; set; } = null!;

    [StringLength(30)]
    public string CustomCert { get; set; } = null!;

    public int SigningTypeId { get; set; }

    public int CertificateId { get; set; }

    public int CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedOn { get; set; }

    [ForeignKey("CertificateId")]
    [InverseProperty("SigningTypeConfigs")]
    public virtual Certificate Certificate { get; set; } = null!;

    [ForeignKey("CreatedBy")]
    [InverseProperty("SigningTypeConfigCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [ForeignKey("SigningTypeId")]
    [InverseProperty("SigningTypeConfigs")]
    public virtual SigningType SigningType { get; set; } = null!;

    [ForeignKey("UpdatedBy")]
    [InverseProperty("SigningTypeConfigUpdatedByNavigations")]
    public virtual User UpdatedByNavigation { get; set; } = null!;
}

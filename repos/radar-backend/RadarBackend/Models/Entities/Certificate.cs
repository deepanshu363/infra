using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("Certificate")]
[Index("Name", Name = "UC_Certificate_Name", IsUnique = true)]
public partial class Certificate
{
    [Key]
    public int Id { get; set; }

    [StringLength(30)]
    public string Name { get; set; } = null!;

    [StringLength(50)]
    public string PublicCert { get; set; } = null!;

    [StringLength(100)]
    public string KeyContainer { get; set; } = null!;

    [StringLength(50)]
    public string Hash { get; set; } = null!;

    [StringLength(500)]
    public string Description { get; set; } = null!;

    [StringLength(50)]
    public string DescriptionUrl { get; set; } = null!;

    public DateOnly ExpirationDate { get; set; }

    public bool SelfSigned { get; set; }

    public int CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedOn { get; set; }

    [ForeignKey("CreatedBy")]
    [InverseProperty("CertificateCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [InverseProperty("Certificate")]
    public virtual ICollection<SigningTypeConfig> SigningTypeConfigs { get; set; } = new List<SigningTypeConfig>();

    [ForeignKey("UpdatedBy")]
    [InverseProperty("CertificateUpdatedByNavigations")]
    public virtual User UpdatedByNavigation { get; set; } = null!;
}

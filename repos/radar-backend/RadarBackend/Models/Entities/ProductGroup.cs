using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class ProductGroup
{
    [Key]
    public int Id { get; set; }

    [StringLength(50)]
    public string Name { get; set; } = null!;

    public bool IsRestricted { get; set; }

    public int CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int? UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? UpdatedOn { get; set; }

    [ForeignKey("CreatedBy")]
    [InverseProperty("ProductGroupCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [InverseProperty("ProductGroup")]
    public virtual ICollection<ProductGroupPermission> ProductGroupPermissions { get; set; } = new List<ProductGroupPermission>();

    [InverseProperty("ProductGroup")]
    public virtual ICollection<ProductGroupUser> ProductGroupUsers { get; set; } = new List<ProductGroupUser>();

    [ForeignKey("UpdatedBy")]
    [InverseProperty("ProductGroupUpdatedByNavigations")]
    public virtual User? UpdatedByNavigation { get; set; }
}

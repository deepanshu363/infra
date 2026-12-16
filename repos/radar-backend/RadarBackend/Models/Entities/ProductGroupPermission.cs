using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("ProductGroupId", "Permission", Name = "IX_UniqueProductGroupPermission", IsUnique = true)]
public partial class ProductGroupPermission
{
    [Key]
    public int Id { get; set; }

    public int ProductGroupId { get; set; }

    [StringLength(500)]
    public string Permission { get; set; } = null!;

    public int GrantedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime GrantedOn { get; set; }

    [ForeignKey("GrantedBy")]
    [InverseProperty("ProductGroupPermissions")]
    public virtual User GrantedByNavigation { get; set; } = null!;

    [ForeignKey("ProductGroupId")]
    [InverseProperty("ProductGroupPermissions")]
    public virtual ProductGroup ProductGroup { get; set; } = null!;
}

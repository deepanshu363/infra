using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("ProductId", "ProductGroupId", "UserId", Name = "UQ_ProductGroupUsers", IsUnique = true)]
public partial class ProductGroupUser
{
    [Key]
    public int Id { get; set; }

    public int ProductId { get; set; }

    public int UserId { get; set; }

    public int ProductGroupId { get; set; }

    public int GrantedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime GrantedOn { get; set; }

    [ForeignKey("GrantedBy")]
    [InverseProperty("ProductGroupUserGrantedByNavigations")]
    public virtual User GrantedByNavigation { get; set; } = null!;

    [ForeignKey("ProductId")]
    [InverseProperty("ProductGroupUsers")]
    public virtual Product Product { get; set; } = null!;

    [ForeignKey("ProductGroupId")]
    [InverseProperty("ProductGroupUsers")]
    public virtual ProductGroup ProductGroup { get; set; } = null!;

    [ForeignKey("UserId")]
    [InverseProperty("ProductGroupUserUsers")]
    public virtual User User { get; set; } = null!;
}

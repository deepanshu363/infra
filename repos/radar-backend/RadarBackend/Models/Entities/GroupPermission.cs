using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("GroupId", "Permission", Name = "IX_UniqueGroupPermission", IsUnique = true)]
public partial class GroupPermission
{
    [Key]
    public int Id { get; set; }

    public int GroupId { get; set; }

    [StringLength(500)]
    public string Permission { get; set; } = null!;

    public int GrantedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime GrantedOn { get; set; }

    [ForeignKey("GrantedBy")]
    [InverseProperty("GroupPermissions")]
    public virtual User GrantedByNavigation { get; set; } = null!;

    [ForeignKey("GroupId")]
    [InverseProperty("GroupPermissions")]
    public virtual Group Group { get; set; } = null!;
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("GroupId", "UserId", Name = "UQ_GroupUsers", IsUnique = true)]
public partial class GroupUser
{
    [Key]
    public int Id { get; set; }

    public int GroupId { get; set; }

    public int UserId { get; set; }

    public int GrantedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime GrantedOn { get; set; }

    [ForeignKey("GrantedBy")]
    [InverseProperty("GroupUserGrantedByNavigations")]
    public virtual User GrantedByNavigation { get; set; } = null!;

    [ForeignKey("GroupId")]
    [InverseProperty("GroupUsers")]
    public virtual Group Group { get; set; } = null!;

    [ForeignKey("UserId")]
    [InverseProperty("GroupUserUsers")]
    public virtual User User { get; set; } = null!;
}

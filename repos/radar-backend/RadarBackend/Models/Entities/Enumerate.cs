using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("Enumerate")]
[Index("DomainId", Name = "IX_Enumerate_Domain")]
[Index("DomainId", "Text", Name = "IX_Enumerate_Domain_Text")]
public partial class Enumerate
{
    [Key]
    public int Id { get; set; }

    public int DomainId { get; set; }

    [StringLength(50)]
    public string Key { get; set; } = null!;

    [StringLength(80)]
    public string Text { get; set; } = null!;

    [StringLength(150)]
    public string Description { get; set; } = null!;

    public int? PromotionState { get; set; }

    [ForeignKey("DomainId")]
    [InverseProperty("Enumerates")]
    public virtual Domain Domain { get; set; } = null!;
}

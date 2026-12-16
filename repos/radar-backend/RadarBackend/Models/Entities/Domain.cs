using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("Domain")]
[Index("Name", Name = "IX_Domain_Name")]
public partial class Domain
{
    [Key]
    public int Id { get; set; }

    [StringLength(50)]
    public string Name { get; set; } = null!;

    [StringLength(150)]
    public string Description { get; set; } = null!;

    [InverseProperty("Domain")]
    public virtual ICollection<Enumerate> Enumerates { get; set; } = new List<Enumerate>();
}

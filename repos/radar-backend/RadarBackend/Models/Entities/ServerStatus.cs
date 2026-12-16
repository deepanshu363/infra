using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("ServerStatus")]
public partial class ServerStatus
{
    [Key]
    public int Id { get; set; }

    [StringLength(45)]
    public string Status { get; set; } = null!;

    [InverseProperty("StatusNavigation")]
    public virtual ICollection<Server> Servers { get; set; } = new List<Server>();
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("ServerLogging")]
public partial class ServerLogging
{
    [Key]
    public int ServerLogId { get; set; }

    public int Id { get; set; }

    public string Message { get; set; } = null!;

    [StringLength(45)]
    public string Operation { get; set; } = null!;

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    [StringLength(5)]
    public string Type { get; set; } = null!;

    [ForeignKey("Id")]
    [InverseProperty("ServerLoggings")]
    public virtual Server IdNavigation { get; set; } = null!;
}

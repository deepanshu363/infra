using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("CredentialConfig")]
public partial class CredentialConfig
{
    [Key]
    [StringLength(255)]
    public string Id { get; set; } = null!;

    [StringLength(50)]
    [Unicode(false)]
    public string Type { get; set; } = null!;

    public string Description { get; set; } = null!;

    public string Access { get; set; } = null!;

    public bool Optional { get; set; }

    public bool Active { get; set; }
}

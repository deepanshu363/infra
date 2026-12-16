using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Keyless]
public partial class VUniqueDockerLabel
{
    [StringLength(50)]
    public string Label { get; set; } = null!;

    public int Uniq { get; set; }

    [Column("COUNT")]
    public long? Count { get; set; }
}

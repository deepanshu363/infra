using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Keyless]
public partial class VBuildMilestonesWithComponentIdInfo
{
    public int BuildMilestoneId { get; set; }

    [StringLength(500)]
    public string BuildMilestoneName { get; set; } = null!;

    public int? ComponentId { get; set; }
}

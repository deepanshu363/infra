using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[PrimaryKey("DockerImageId", "Label")]
public partial class DockerLabel
{
    [Key]
    public int DockerImageId { get; set; }

    [Key]
    [StringLength(50)]
    public string Label { get; set; } = null!;

    [ForeignKey("DockerImageId")]
    [InverseProperty("DockerLabels")]
    public virtual DockerImage DockerImage { get; set; } = null!;
}

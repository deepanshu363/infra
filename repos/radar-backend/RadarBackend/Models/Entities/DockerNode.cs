using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("Key", Name = "AK_Node", IsUnique = true)]
public partial class DockerNode
{
    [Key]
    public int Id { get; set; }

    [StringLength(10)]
    [Unicode(false)]
    public string Key { get; set; } = null!;

    [StringLength(100)]
    [Unicode(false)]
    public string Name { get; set; } = null!;

    [Unicode(false)]
    public string Description { get; set; } = null!;

    [InverseProperty("NodeNavigation")]
    public virtual ICollection<DockerImage> DockerImages { get; set; } = new List<DockerImage>();
}

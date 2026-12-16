using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class DockerImage
{
    [Key]
    public int Id { get; set; }

    public int? ProductId { get; set; }

    [StringLength(200)]
    public string Image { get; set; } = null!;

    public int Node { get; set; }

    public bool Is64Bit { get; set; }

    public int CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedOn { get; set; }

    [ForeignKey("CreatedBy")]
    [InverseProperty("DockerImageCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [InverseProperty("DockerImage")]
    public virtual ICollection<DockerLabel> DockerLabels { get; set; } = new List<DockerLabel>();

    [ForeignKey("Node")]
    [InverseProperty("DockerImages")]
    public virtual DockerNode NodeNavigation { get; set; } = null!;

    [ForeignKey("ProductId")]
    [InverseProperty("DockerImages")]
    public virtual Product? Product { get; set; }

    [ForeignKey("UpdatedBy")]
    [InverseProperty("DockerImageUpdatedByNavigations")]
    public virtual User UpdatedByNavigation { get; set; } = null!;
}

using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class Product
{
    [Key]
    [Column("ProductID")]
    public int ProductId { get; set; }

    [StringLength(500)]
    public string ProductLongName { get; set; } = null!;

    [StringLength(500)]
    public string ProductShortName { get; set; } = null!;

    public int? Active { get; set; }

    public int? CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? CreatedOn { get; set; }

    public int? UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? UpdatedOn { get; set; }

    [Column("excludeFromStats")]
    public bool ExcludeFromStats { get; set; }

    [Column("MaxVMSize")]
    [StringLength(6)]
    public string MaxVmsize { get; set; } = null!;

    [Column("S3PromotionState")]
    public int? S3promotionState { get; set; }

    public int? ServiceAccountId { get; set; }

    public bool CanKeepNodeOnFailure { get; set; }

    [StringLength(256)]
    public string? CostCenter { get; set; }

    [StringLength(256)]
    public string? BusinessUnit { get; set; }

    [StringLength(256)]
    public string? BusinessGroup { get; set; }

    [InverseProperty("Product")]
    public virtual ICollection<BuildRecord> BuildRecords { get; set; } = new List<BuildRecord>();

    [InverseProperty("Product")]
    public virtual ICollection<ComponentConfig> ComponentConfigs { get; set; } = new List<ComponentConfig>();

    [InverseProperty("Product")]
    public virtual ICollection<Component> Components { get; set; } = new List<Component>();

    [ForeignKey("CreatedBy")]
    [InverseProperty("ProductCreatedByNavigations")]
    public virtual User? CreatedByNavigation { get; set; }

    [InverseProperty("Product")]
    public virtual ICollection<DockerImage> DockerImages { get; set; } = new List<DockerImage>();

    [InverseProperty("Product")]
    public virtual ICollection<ProductGroupUser> ProductGroupUsers { get; set; } = new List<ProductGroupUser>();

    [InverseProperty("Product")]
    public virtual ICollection<Server> Servers { get; set; } = new List<Server>();

    [ForeignKey("ServiceAccountId")]
    [InverseProperty("ProductServiceAccounts")]
    public virtual User? ServiceAccount { get; set; }

    [InverseProperty("Product")]
    public virtual ICollection<Subscription> Subscriptions { get; set; } = new List<Subscription>();

    [ForeignKey("UpdatedBy")]
    [InverseProperty("ProductUpdatedByNavigations")]
    public virtual User? UpdatedByNavigation { get; set; }

    [InverseProperty("Product")]
    public virtual ICollection<Favorite> Favorites { get; set; } = new List<Favorite>();
}
